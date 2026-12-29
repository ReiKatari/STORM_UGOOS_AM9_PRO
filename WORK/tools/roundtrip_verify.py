#!/usr/bin/env python3
"""End-to-end roundtrip verification of the final Amlogic Burn 2 .img (current build (SSOT build_config.BUILD_NUM)).

Runs inside Docker (with /work and /sdk mounted) or auto-reinvokes itself inside Docker.
Verifies:
1. Burn 2 header, item bounds/alignment, non-overlap, all 10 VERIFY SHA-1s, and full CRC32.
2. odm_ext_a ext4 fsck, hash parity, pq_default.ini and pq.db calibration.
3. super.PARTITION sparse->raw conversion, liblp 10.2 geometry (primary+backup) and all 6 slots,
   plus _b slot 0-byte invariant.
4. All 8 Group A EROFS partitions: fsck.erofs, UUID, capabilities, root metadata, ALL DELETE_PATHS
   absent, ALL ADD_DIRS/ADD_FILES modes/uid/gid/SELinux xattrs, ALL surviving stock inodes parity,
   byte-for-byte content match of every injected & replaced file (including all 14 Vosk files and
   bootanimation.zip), XML/JSON validity, shell syntax (`sh -n`) on all 7 `storm_*.sh`,
   current build (SSOT build_config.BUILD_NUM) script/config/vendor invariants (no false-green stock assertions),
   and `apksigner verify` + cert SHA-256 pinning & explicit exception policy (`WORK/apks/apks_audit.json`).
"""
import hashlib
import json
import re
import shutil
import sqlite3
import struct
import subprocess
import sys
import uuid
import xml.etree.ElementTree as ET
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402


def sha256_file(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        while True:
            b = f.read(4 * 1024 * 1024)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


def strip_sh_comments(text: str) -> str:
    """Return shell script lines with `#` comment lines removed so explanatory comments do not false-fail."""
    return "\n".join(ln for ln in text.splitlines() if not ln.lstrip().startswith("#"))


def load_apk_audit(work: Path) -> dict:
    """Load expected APK audit records (cert_sha256, signature_trust, exceptions) from WORK/apks/apks_audit.json."""
    audit_p = work / "apks" / "apks_audit.json"
    if not audit_p.is_file():
        raise RuntimeError(f"Missing APK audit file (fail-closed): {audit_p}")
    data = json.loads(audit_p.read_text(encoding="utf-8"))
    if not isinstance(data, dict):
        raise RuntimeError("Invalid apks_audit.json root format")
    items = data.get("apks", data.get("files", data))
    records = {}
    if isinstance(items, dict):
        for k, v in items.items():
            if isinstance(v, dict):
                pin = v.get("cert_sha256") or v.get("signer_sha256") or v.get("signer_cert_sha256")
                if pin:
                    rec = dict(v)
                    rec["cert_sha256"] = pin.lower()
                    records[Path(k).name] = rec
    elif isinstance(items, list):
        for row in items:
            if isinstance(row, dict):
                fn = row.get("file") or row.get("apk") or row.get("name")
                pin = row.get("cert_sha256") or row.get("signer_sha256") or row.get("signer_cert_sha256")
                if fn and pin:
                    rec = dict(row)
                    rec["cert_sha256"] = pin.lower()
                    records[Path(fn).name] = rec
    return records


def verify_apk_signature(apk_path: Path, apksigner_jar: Path, audit_rec: dict = None, require_audit: bool = False):
    r = subprocess.run(
        ["java", "-jar", str(apksigner_jar), "verify", "--verbose", "--print-certs", str(apk_path)],
        capture_output=True, text=True, errors="replace",
    )
    if r.returncode != 0:
        raise RuntimeError(f"apksigner verify failed for {apk_path.name}: {r.stdout} {r.stderr}")
    m = re.search(r"Signer #1 certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", r.stdout)
    if not m:
        raise RuntimeError(f"Could not parse signer SHA-256 for {apk_path.name}")
    got_pin = m.group(1).lower()
    dn_m = re.search(r"Signer #1 certificate DN:\s*(.+)", r.stdout)
    got_dn = dn_m.group(1).strip() if dn_m else ""

    if require_audit and audit_rec is None:
        raise RuntimeError(f"Unpinned preinstall APK in apks_audit.json (fail-closed): {apk_path.name}")
    if audit_rec is not None:
        expected_pin = audit_rec["cert_sha256"].lower()
        if got_pin != expected_pin:
            raise RuntimeError(f"Signer cert pin mismatch for {apk_path.name}: got {got_pin}, expected {expected_pin}")
        trust = audit_rec.get("signature_trust", "")
        if "CN=Android Debug" in got_dn:
            if trust != "approved_exception" or not audit_rec.get("allow_debug_signer") or not audit_rec.get("exception_reason"):
                raise RuntimeError(f"Unapproved Android Debug signer on {apk_path.name}: {got_dn}")
        if any(tok in got_dn for tok in ("rockz5555", "CN=Anatole")):
            if trust != "approved_exception" or not audit_rec.get("exception_reason"):
                raise RuntimeError(f"Unapproved third-party repack signer on {apk_path.name}: {got_dn}")
    return got_pin


def main():
    if "--inside-docker" not in sys.argv and not cfg.IN_DOCKER:
        cfg.set_low_priority()
        sdk = cfg.resolve_android_sdk()
        p = subprocess.run([
            "docker", "run", "--rm", *cfg.docker_limits(),
            "-v", f"{cfg.HOST_WORK}:/work",
            "-v", f"{sdk}:/sdk:ro",
            cfg.DOCKER_IMAGE,
            "python3", "/work/tools/roundtrip_verify.py", "--inside-docker",
        ])
        raise SystemExit(p.returncode)

    import build_custom_firmware as bcf
    import erofs_meta
    import lp_tool
    import pack_img

    work = cfg.WORK
    img = work / "output" / cfg.OUT_IMG_NAME
    hdr = json.loads((work / "analysis" / "img_header.json").read_text(encoding="utf-8"))
    item_sz = hdr["item_sz"]
    add_dirs, add_files = bcf.build_add_maps(work)
    apk_audit = load_apk_audit(work)
    apksigner_jar = Path(f"/sdk/build-tools/{cfg.BUILD_TOOLS}/lib/apksigner.jar")
    if not apksigner_jar.is_file():
        raise RuntimeError(f"Missing apksigner.jar inside container: {apksigner_jar} (mount SDK at /sdk:ro)")

    # 0. Verify Burn 2 container CRC32, item bounds, alignment, and all 10 VERIFY SHA-1s
    burn_info = pack_img.verify_burn_img(img)
    if burn_info["verify_ok"] != 10:
        raise RuntimeError(f"Expected 10 VERIFY items, got {burn_info['verify_ok']}")

    # 1. Verify odm_ext_a directly from final .img (ext4 fsck + pq_default.ini + pq.db)
    odm_ext_item = next(it for it in hdr["items"] if it["main_type"] == "PARTITION" and it["sub_type"] == "odm_ext_a")
    with open(img, "rb") as f:
        f.seek(64 + odm_ext_item["index"] * item_sz + 16)
        oe_off, oe_sz = struct.unpack("<QQ", f.read(16))
        print(f"odm_ext_a.PARTITION in img: off=0x{oe_off:x} size={oe_sz:,}", flush=True)
        f.seek(oe_off)
        Path("/tmp/rt_odm_ext.img").write_bytes(f.read(oe_sz))
    odm_ext_sha = sha256_file("/tmp/rt_odm_ext.img")
    if odm_ext_sha != sha256_file(work / "build" / "odm_ext_a.PARTITION"):
        raise RuntimeError("odm_ext_a hash mismatch against WORK/build/odm_ext_a.PARTITION")
    r_oe = subprocess.run(["e2fsck", "-fn", "/tmp/rt_odm_ext.img"], capture_output=True, text=True)
    if r_oe.returncode != 0:
        raise RuntimeError(f"odm_ext_a e2fsck failed: {r_oe.stdout} {r_oe.stderr}")
    subprocess.run(["debugfs", "-R", "dump etc/tvconfig/pq/pq_default.ini /tmp/rt_pq.ini", "/tmp/rt_odm_ext.img"], check=True, capture_output=True)
    subprocess.run(["debugfs", "-R", "dump etc/tvconfig/pq/pq.db /tmp/rt_pq.db", "/tmp/rt_odm_ext.img"], check=True, capture_output=True)
    pq_ini = Path("/tmp/rt_pq.ini").read_text(encoding="utf-8")
    for req in ("pq.aicolor.en = enable", "pq.AisrMode.def = 2", "pq.DeblockMode.def = 1", "pq.DemoSquitoMode.def = 1"):
        if req not in pq_ini:
            raise RuntimeError(f"Missing {req} in pq_default.ini")
    con = sqlite3.connect("/tmp/rt_pq.db")
    if con.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
        raise RuntimeError("pq.db SQLite integrity_check failed")
    r504c = [r[0] for r in con.execute("SELECT RegValue FROM PI_X2 WHERE RegAddr=20556 ORDER BY Level")]
    if r504c != [0x200, 0x180, 0x120, 0x90]:
        raise RuntimeError(f"Unexpected PI_X2 0x504c: {r504c}")
    con.close()
    for tmpf in ("/tmp/rt_odm_ext.img", "/tmp/rt_pq.ini", "/tmp/rt_pq.db"):
        Path(tmpf).unlink(missing_ok=True)
    print(f"  OK odm_ext_a: e2fsck=0, pq_default.ini & pq.db calibrated, sha256={odm_ext_sha}", flush=True)

    # 2. Extract super.PARTITION, validate liblp (primary+backup geom + all 6 slots), unpack all partitions
    sup = next(it for it in hdr["items"] if it["main_type"] == "PARTITION" and it["sub_type"] == "super")
    with open(img, "rb") as f:
        f.seek(64 + sup["index"] * item_sz + 16)
        off, sz = struct.unpack("<QQ", f.read(16))
        print(f"super.PARTITION in img: off=0x{off:x} size={sz:,}", flush=True)
        f.seek(off)
        with open("/tmp/rt.sparse", "wb") as o:
            rem = sz
            while rem:
                b = f.read(min(8 << 20, rem))
                if not b:
                    raise EOFError("Truncated super.PARTITION in final .img")
                o.write(b)
                rem -= len(b)
    if sha256_file("/tmp/rt.sparse") != sha256_file(work / "build" / "super.PARTITION"):
        raise RuntimeError("super.PARTITION hash mismatch against WORK/build/super.PARTITION")
    subprocess.run(["simg2img", "/tmp/rt.sparse", "/tmp/rt.raw"], check=True)
    Path("/tmp/rt.sparse").unlink()

    meta = lp_tool.parse_super("/tmp/rt.raw", verify_all_slots=True)
    print(
        f"liblp {meta['header']['major_version']}.{meta['header']['minor_version']} "
        f"parts={len(meta['partitions'])} slots={meta['geometry']['metadata_slot_count'] * 2} ALL OK",
        flush=True,
    )
    # Enforce _b partitions are 0-byte empty placeholders matching clean-flash layout
    b_parts = [p for p in meta["partitions"] if p["name"].endswith("_b")]
    if len(b_parts) != 8 or any(p["size_bytes"] != 0 or p["num_extents"] != 0 for p in b_parts):
        raise RuntimeError(f"Unexpected _b slot state: {[(p['name'], p['size_bytes']) for p in b_parts]}")

    out = Path("/tmp/rt_parts")
    shutil.rmtree(out, ignore_errors=True)
    out.mkdir()
    lp_tool.unpack_super("/tmp/rt.raw", str(out))
    Path("/tmp/rt.raw").unlink()

    stock_dir = work / "unpacked" / "super_raw" / "parts"
    ok = 0
    rows = []
    apk_pins_seen = {}

    for p in meta["partitions"]:
        name = p["name"]
        if not name.endswith("_a") or p["size_bytes"] == 0:
            continue
        f = out / f"{name}.img"
        r = subprocess.run(["fsck.erofs", str(f)], capture_output=True, text=True)
        part_sha = sha256_file(f)
        rows.append((name, f.stat().st_size, part_sha, r.returncode))
        if r.returncode != 0:
            raise RuntimeError(f"fsck.erofs failed on {name}: {r.stderr[-500:]}")

        if name in cfg.REBUILT_PARTS:
            # 3a. EROFS inode / mode / UID / GID / SELinux / capability / symlink audit directly on extracted image
            tmp_stock = Path(f"/tmp/rt_stock_{name}.img")
            shutil.copyfile(stock_dir / f"{name}.img", tmp_stock)
            sb0, vis0, _, caps0 = erofs_meta.walk_img(str(tmp_stock))
            sb1, vis1, _, caps1 = erofs_meta.walk_img(str(f))
            tmp_stock.unlink(missing_ok=True)
            if sb0["uuid"] != sb1["uuid"]:
                raise RuntimeError(f"{name}: UUID mismatch")
            if caps0 != caps1:
                raise RuntimeError(f"{name}: capabilities mismatch")
            if vis0["/"]["xattrs"] != vis1["/"]["xattrs"]:
                raise RuntimeError(f"{name}: root xattr mismatch")
            for d in bcf.DELETE_PATHS[name]:
                if d in vis1:
                    raise RuntimeError(f"{name}: deleted path still present: {d}")
            for rel, (mode, uid, gid, xattrs) in add_dirs[name].items():
                v = vis1.get(rel)
                if not v or (v["mode"] & 0o7777) != mode or v["uid"] != uid or v["gid"] != gid or v["xattrs"] != xattrs:
                    raise RuntimeError(f"{name}: dir metadata mismatch at {rel}: {v}")
            for rel, _, mode, uid, gid, xattrs, _ in add_files[name]:
                v = vis1.get(rel)
                if not v or (v["mode"] & 0o7777) != mode or v["uid"] != uid or v["gid"] != gid or v["xattrs"] != xattrs:
                    raise RuntimeError(f"{name}: file metadata mismatch at {rel}: {v}")
            overridden = set(add_dirs[name].keys()) | {r for r, *_ in add_files[name]}
            for rel in set(vis0.keys()) & set(vis1.keys()):
                if rel in overridden:
                    continue
                v0, v1 = vis0[rel], vis1[rel]
                if (v0["mode"] & 0o177777) != (v1["mode"] & 0o177777) or v0["uid"] != v1["uid"] or v0["gid"] != v1["gid"] or v0["xattrs"] != v1["xattrs"]:
                    raise RuntimeError(f"{name}: surviving inode metadata drift at {rel}")
            print(f"  OK {name}: EROFS metadata/xattrs/modes/caps + {len(bcf.DELETE_PATHS[name])} deletions verified", flush=True)

            # 3b. Extract and byte-verify EVERY added & replaced file + APK signatures + script syntax
            ext = Path(f"/tmp/rt_ext_{name}")
            shutil.rmtree(ext, ignore_errors=True)
            subprocess.run(["fsck.erofs", f"--extract={ext}", "--overwrite", str(f)], check=True, capture_output=True)

            for rel, src_rel, _, _, _, _, force_lf in add_files[name]:
                a = ext / rel.lstrip("/")
                if not a.is_file():
                    raise RuntimeError(f"Missing extracted file {name}{rel}")
                src_b = bcf.render_added_file_bytes(rel, (work / src_rel).read_bytes(), force_lf)
                if a.read_bytes() != src_b:
                    raise RuntimeError(f"Content mismatch {name}{rel}")
                if rel.endswith(".xml"):
                    ET.fromstring(a.read_bytes())
                elif rel.endswith(".json"):
                    json.loads(a.read_text(encoding="utf-8"))
                elif rel.endswith(".sh"):
                    sh_chk = subprocess.run(["sh", "-n", str(a)], capture_output=True, text=True)
                    if sh_chk.returncode != 0:
                        raise RuntimeError(f"sh -n failed on {name}{rel}: {sh_chk.stderr}")
                    sh_txt = a.read_text(encoding="utf-8")
                    for li, ln in enumerate(sh_txt.splitlines(), 1):
                        if ln.lstrip().startswith("#"):
                            continue
                        for m_pe in re.finditer(r"\$\{[^}]+\}", ln):
                            expr = m_pe.group(0)
                            if any(op in expr for op in ("#", "%", "/")) and any(ch in expr for ch in ("|", "(", ")")):
                                raise RuntimeError(
                                    f"mksh extglob hazard in {name}{rel}:{li}: unquoted metachar in {expr}"
                                )
                elif rel.endswith(".apk"):
                    is_preinstall = (name == "product_a" and rel.startswith("/preinstall/"))
                    apk_name = Path(src_rel).name
                    rec = apk_audit.get(apk_name)
                    if is_preinstall and rec and rec.get("sha256"):
                        got_apk_sha = hashlib.sha256(a.read_bytes()).hexdigest()
                        if got_apk_sha != rec["sha256"].lower():
                            raise RuntimeError(f"Preinstall APK file SHA-256 drift for {apk_name}: {got_apk_sha} != {rec['sha256']}")
                    pin = verify_apk_signature(
                        a,
                        apksigner_jar,
                        rec,
                        require_audit=is_preinstall,
                    )
                    apk_pins_seen[apk_name] = pin
            for rel, src_rel, force_lf in bcf.REPLACE_FILES[name]:
                a = ext / rel.lstrip("/")
                if not a.is_file():
                    raise RuntimeError(f"Missing replaced file {name}{rel}")
                src_b = (work / src_rel).read_bytes()
                if force_lf:
                    src_b = src_b.replace(b"\r\n", b"\n")
                if a.read_bytes() != src_b:
                    raise RuntimeError(f"Replaced content mismatch {name}{rel}")
            print(
                f"  OK {name}: {len(add_files[name])} added + {len(bcf.REPLACE_FILES[name])} replaced files byte-verified",
                flush=True,
            )

            # 3c. Partition-specific Build 26+ invariants (every check asserts a real delta vs stock)
            if name == "product_a":
                if (ext / "etc/storm_atvsearch_prefs.xml").exists():
                    raise RuntimeError("Obsolete storm_atvsearch_prefs.xml still present in product_a")
                if (ext / "app/ProjectivyLauncher").exists():
                    raise RuntimeError("ProjectivyLauncher must live in /product/preinstall (TryRoom Mod), not /product/app")
                if not (ext / "preinstall/ProjectivyLauncher/ProjectivyLauncher.apk").is_file():
                    raise RuntimeError("Missing /product/preinstall/ProjectivyLauncher/ProjectivyLauncher.apk")
                if (ext / "bin/nfqws").exists():
                    raise RuntimeError("Legacy nfqws v1 still present in product_a; expected /product/bin/nfqws2")
                if not (ext / "bin/nfqws2").is_file():
                    raise RuntimeError("Missing /product/bin/nfqws2")
                if not (ext / "etc/storm_common.sh").is_file():
                    raise RuntimeError("Missing /product/etc/storm_common.sh")
                cmn = (ext / "etc/storm_common.sh").read_text(encoding="utf-8")
                for req in (
                    "storm_fix_app_ctx",
                    "storm_ensure_ctl_dir",
                    "storm_merge_a11y",
                    "storm_tune_net_ifaces",
                    "rps_sock_flow_entries",
                    "stat -L -c '%C'",
                ):
                    if req not in cmn:
                        raise RuntimeError(f"Missing in storm_common.sh: {req!r}")
                z_txt = (ext / "bin/storm_zapret.sh").read_text(encoding="utf-8")
                if "persist.adb.tcp.port 5555" in z_txt:
                    raise RuntimeError("Session-only ADB policy violated in storm_zapret.sh")
                pbp = (ext / "etc/build.prop").read_text(encoding="utf-8").splitlines()
                for p_req in (
                    "ro.dalvik.vm.enable_uffd_gc=true",
                    "ro.hwui.texture_cache_size=96",
                    "persist.sys.timezone=Europe/Moscow",
                    "persist.sys.mouse_right=1",
                    "persist.sys.pointer_timeout=0",
                    "ro.config.density_override=240",
                    f"ro.storm.build_num={cfg.BUILD_NUM}",
                    f"ro.storm.fw_version={cfg.FW_VERSION}",
                ):
                    if p_req not in pbp:
                        raise RuntimeError(f"Missing product_a prop: {p_req}")
                if "persist.adb.tls_server.enable=1" in pbp:
                    raise RuntimeError("ADB over Wi-Fi should not be forced on by default in product_a/etc/build.prop")

                fb = (ext / "bin/storm_firstboot.sh").read_text(encoding="utf-8")
                for req in (
                    f"persist.storm.setup_ver {cfg.BUILD_NUM}",
                    "proj_tryroom_migrated",
                    "/product/preinstall/ProjectivyLauncher/ProjectivyLauncher.apk",
                    "storm_atvsearch_settings.xml",
                    "storm_smarttube_tweaks.txt",
                    "io.lift.torrent.plugin",
                    "ubootenv.var.1080p_w 1882",
                    "ubootenv.var.2160p_w 3764",
                    "StormMicKeyService",
                    "-136033184",
                ):
                    if req not in fb:
                        raise RuntimeError(f"Missing in storm_firstboot.sh: {req!r}")
                fb_code = strip_sh_comments(fb)
                if "storm_atvsearch_prefs.xml" in fb_code or "ProxyPrefs.xml" in fb_code:
                    raise RuntimeError("Obsolete ProxyPrefs/storm_atvsearch_prefs reference in storm_firstboot.sh")
                if "persist.storm.opt_rev" in fb_code or "persist.storm.setup_done" in fb_code:
                    raise RuntimeError("Dead opt_rev/setup_done property still present in storm_firstboot.sh")

                dl = (ext / "bin/storm_delayed.sh").read_text(encoding="utf-8")
                for req in (
                    f"persist.storm.perms_ver {cfg.BUILD_NUM}",
                    f"persist.storm.pos_ver {cfg.BUILD_NUM}",
                    "service call display_control 2",
                    "4096",
                    "need_foreground",
                ):
                    if req not in dl:
                        raise RuntimeError(f"Missing in storm_delayed.sh: {req!r}")
                dl_code = strip_sh_comments(dl)
                if "storm_atvsearch_prefs.xml" in dl_code or "ProxyPrefs.xml" in dl_code:
                    raise RuntimeError("Obsolete ProxyPrefs/storm_atvsearch_prefs reference in storm_delayed.sh")

                tn = (ext / "bin/storm_tune.sh").read_text(encoding="utf-8")
                if f'"{cfg.BUILD_NUM}"' not in tn and f" {cfg.BUILD_NUM}" not in tn:
                    raise RuntimeError(f"Missing Build {cfg.BUILD_NUM} version reference in storm_tune.sh")
                for req in (
                    "ACTION_SYNC_TIME",
                    "sys.storm.run_delayed 1",
                    "storm_tune_net_ifaces",
                    "vm/swappiness",
                    "zram*/queue",
                    "clear-user-preferred-display-mode",
                    "persist.storm.a11y_ver",
                ):
                    if req not in tn:
                        raise RuntimeError(f"Missing in storm_tune.sh: {req!r}")

                aot = (ext / "bin/storm_aot.sh").read_text(encoding="utf-8")
                if f"persist.storm.aot_ver {cfg.BUILD_NUM}" not in aot or "org.smarttube.stable" not in aot or "speed-profile" not in aot:
                    raise RuntimeError(f"Missing Build {cfg.BUILD_NUM} AOT checks in storm_aot.sh")

                ota = (ext / "bin/storm_ota.sh").read_text(encoding="utf-8")
                for req in (
                    "validate_headers",
                    "compute_crau_headers",
                    "scan_local",
                    "apply_local",
                    "FILE_HASH=",
                    "FILE_SIZE=",
                    "METADATA_HASH=",
                    "METADATA_SIZE=",
                    "/dev/storm_ota.cancel",
                    "$LOCK_DIR/pid",
                    "update_engine_client",
                    "--update",
                    "--reset_status",
                    "cleanup_payload",
                    "StormOta",
                    "MERGE_TIMEOUT_S",
                    "is_regular_nolink",
                    "boot_id",
                    "stat -L -c '%C'",
                    "ota_debug.log",
                    "IFS='|' read -r STATUS_OK ERR_MSG",
                    "reboot_update",
                    "reboot_recovery",
                    "dump_slot_diag",
                    "get-active-boot-slot",
                    "SLOT_NOT_SWITCHED",
                    "ota_sys_diag.txt",
                ):
                    if req not in ota:
                        raise RuntimeError(f"Missing in storm_ota.sh: {req!r}")
                if "${RES%%|*}" in ota or "${RES#*|}" in ota:
                    raise RuntimeError("Forbidden mksh unquoted '|' expansion in storm_ota.sh")
                for sname in ("storm_ota.sh", "storm_zapret.sh", "storm_firstboot.sh", "storm_delayed.sh"):
                    stxt = (ext / f"bin/{sname}").read_text(encoding="utf-8")
                    if "chcon --reference" in stxt:
                        raise RuntimeError(f"Forbidden GNU chcon --reference found in {sname} (unsupported by Android 14 toybox)")

                rc = (ext / "etc/init/storm_defaults.rc").read_text(encoding="utf-8")
                if (
                    "start storm_zapret" not in rc
                    or "setprop vendor.ota.allow_merge 1" not in rc
                    or f"sys.boot_completed=1 && property:persist.storm.run_aot=1 && property:persist.storm.setup_ver={cfg.BUILD_NUM}" not in rc
                    or f".storm_pq_{cfg.PQ_EPOCH}" not in rc
                ):
                    raise RuntimeError("storm_defaults.rc missing zapret, vendor.ota.allow_merge=1, boot+setup-gated AOT trigger, or PQ epoch")

                zp = (ext / "bin/storm_zapret.sh").read_text(encoding="utf-8")
                for req in (
                    "/product/bin/nfqws2",
                    "--fwmark=$FWMARK",
                    "collect_vpn_bypass_uids",
                    "is_external_vpn_up",
                    "STORM_ZAPRET_OUT",
                    "paused_vpn",
                    "GooglevideoWS",
                    "DomainQuic",
                    "quic_upgrade",
                    "wssize:wsize=1:scale=6",
                    "-o tun+ -j RETURN",
                    "-o wg+ -j RETURN",
                    "-o awg+ -j RETURN",
                    "-o ppp+ -j RETURN",
                    "STORM_ZAPRET_NOQUIC -o tun+ -j RETURN",
                    "torrserve_req",
                    "torrserve_status",
                    "handle_game_mode_request",
                    "check_game_mode_thermal",
                    "/dev/storm_gm_orig_gpu_gov",
                    "handle_hdr_request",
                    "handle_hdmi_awake_request",
                    "handle_cec_vol_request",
                    "handle_adb_wifi_request",
                    "handle_ota_request",
                    "reboot_update|reboot_recovery|status|diag",
                    "PREROUTING",
                ):
                    if req not in zp:
                        raise RuntimeError(f"Missing in storm_zapret.sh: {req!r}")

                vp = (ext / "etc/storm_vimu_prefs.xml").read_text(encoding="utf-8")
                if 'name="prefere_spdif" value="true"' not in vp:
                    raise RuntimeError("storm_vimu_prefs.xml must have prefere_spdif=true")

                zg = (ext / "etc/zapret/lists/list-google.txt").read_text(encoding="utf-8")
                for host in ("googlevideo.com", "youtubei.googleapis.com", "www.googleapis.com"):
                    if host not in zg:
                        raise RuntimeError(f"Missing host in list-google.txt: {host}")
                zgen = (ext / "etc/zapret/lists/list-general.txt").read_text(encoding="utf-8")
                for host in ("sponsor.ajay.app", "releases.yourok.ru", "release-assets.githubusercontent.com"):
                    if host not in zgen:
                        raise RuntimeError(f"Missing host in list-general.txt: {host}")
                zex = (ext / "etc/zapret/lists/list-exclude.txt").read_text(encoding="utf-8")
                for host in ("stormgamesworld.ru", "androidtvbox.ru", "kws2.web.telegram.org"):
                    if host not in zex:
                        raise RuntimeError(f"Missing host in list-exclude.txt: {host}")
                zipex = (ext / "etc/zapret/lists/ipset-exclude.txt").read_text(encoding="utf-8")
                if "149.154.167.220/32" not in zipex or "192.168.0.0/16" not in zipex:
                    raise RuntimeError("ipset-exclude.txt missing Telegram WS IP 149.154.167.220/32 or RFC1918")
                for lua_req in ("zapret-lib.lua", "zapret-antidpi.lua", "quic-upgrade.lua"):
                    if not (ext / f"etc/zapret/lua/{lua_req}").is_file():
                        raise RuntimeError(f"Missing Zapret 2 Lua script: {lua_req}")

                pj = (ext / "etc/storm_projectivy_prefs.xml").read_text(encoding="utf-8")
                for req in ("1079417633", "-251142712", "-629022960", "-136033184", "general_check_updates"):
                    if req not in pj:
                        raise RuntimeError(f"Missing in storm_projectivy_prefs.xml: {req}")
                if "584048261" in pj:
                    raise RuntimeError("Stale hiddenItem 584048261 still in storm_projectivy_prefs.xml")

                atv_s = (ext / "etc/storm_atvsearch_settings.xml").read_text(encoding="utf-8")
                if "assistant_prompt_shown" not in atv_s or "app_language" not in atv_s:
                    raise RuntimeError("storm_atvsearch_settings.xml missing assistant_prompt_shown/app_language")

                dp_apps = (ext / "etc/default-permissions/default-permissions-storm-apps.xml").read_text(encoding="utf-8")
                if "BLUETOOTH_CONNECT" not in dp_apps or "com.storm.atvupdater" not in dp_apps:
                    raise RuntimeError("default-permissions-storm-apps.xml missing atvupdater BLUETOOTH_CONNECT")

                st_tw = (ext / "etc/storm_smarttube_tweaks.txt").read_text(encoding="utf-8").strip()
                if not st_tw.endswith("%OB%1") or len(st_tw.split("%OB%")) != 27:
                    raise RuntimeError("Invalid storm_smarttube_tweaks.txt format")

                print(f"  OK product_a: Build {cfg.BUILD_NUM} scripts/props/configs/zapret-VPN/TorrServe-IPC verified", flush=True)

            elif name == "system_ext_a":
                if (ext / "priv-app/StormTvKeyboard/lib").exists():
                    raise RuntimeError("Duplicate pre-extracted StormTvKeyboard/lib still present in system_ext_a")
                if (ext / "etc/default-permissions/default-permissions-storm-tvkeyboard.xml").exists():
                    raise RuntimeError("Duplicate default-permissions-storm-tvkeyboard.xml still present in system_ext_a")
                pa_upd = (ext / "etc/permissions/privapp-permissions-storm-atvupdater.xml").read_text(encoding="utf-8")
                if "android.permission.SET_TIME" not in pa_upd or "android.permission.SET_TIME_ZONE" not in pa_upd:
                    raise RuntimeError("AndroidTvBoxUpdater missing SET_TIME/SET_TIME_ZONE privapp permissions")
                atv_pref = (ext / "etc/preferred-apps/storm_atvsearch.xml").read_text(encoding="utf-8")
                if "android.intent.action.WEB_SEARCH" not in atv_pref:
                    raise RuntimeError("storm_atvsearch.xml missing android.intent.action.WEB_SEARCH")
                print(f"  OK system_ext_a: Build {cfg.BUILD_NUM} Updater/Keyboard(deduped)/Vosk(14/14)/PreferredApps verified", flush=True)

            elif name == "system_a":
                sbp = (ext / "system/build.prop").read_text(encoding="utf-8").splitlines()
                for req in (
                    "ro.product.locale=ru-RU",
                    "persist.traced.enable=0",
                    "dalvik.vm.usap_pool_enabled=true",
                    "dalvik.vm.minidebuginfo=false",
                    "pm.dexopt.post-boot=speed-profile",
                    "dalvik.vm.dex2oat-Xms=128m",
                    "ro.config.nocheckin=1",
                    "persist.logd.size=256K",
                ):
                    if req not in sbp:
                        raise RuntimeError(f"Missing system_a prop: {req}")
                if not (ext / "system/priv-app/AtvRemoteService/AtvRemoteService.apk").is_file():
                    raise RuntimeError("AtvRemoteService missing from system_a")
                if "key 582  SEARCH" not in (ext / "system/usr/keylayout/Vendor_1d5a_Product_c081.kl").read_text(encoding="utf-8"):
                    raise RuntimeError("Vendor_1d5a_Product_c081.kl not patched")
                if "key 217   SEARCH" not in (ext / "system/usr/keylayout/Vendor_1d5a_Product_c082.kl").read_text(encoding="utf-8"):
                    raise RuntimeError("Vendor_1d5a_Product_c082.kl not patched")
                gkl = (ext / "system/usr/keylayout/Generic.kl").read_text(encoding="utf-8")
                if "key 582   SEARCH" not in gkl or "key 583   SEARCH" not in gkl:
                    raise RuntimeError("Generic.kl not patched")
                import zipfile as _zf
                with _zf.ZipFile(ext / "system/etc/security/otacerts.zip", "r") as zf:
                    certs = set(zf.namelist())
                if "testkey.x509.pem" in certs:
                    raise RuntimeError(f"Forbidden AOSP testkey.x509.pem found in otacerts.zip: {certs}")
                if certs != {"storm_ota.x509.pem"}:
                    raise RuntimeError(f"otacerts.zip must contain only storm_ota.x509.pem, got: {certs}")
                print(f"  OK system_a: Build {cfg.BUILD_NUM} props/AtvRemoteService/keylayouts/otacerts(STORM-only) verified", flush=True)

            elif name == "vendor_a":
                bp = (ext / "build.prop").read_text(encoding="utf-8").splitlines()
                for req in (
                    "persist.sys.locale=ru-RU",
                    "ro.hwui.use_vulkan=true",
                    "graphics.gpu.profiler.support=false",
                    "dalvik.vm.heapstartsize=16m",
                    "dalvik.vm.heapgrowthlimit=384m",
                    "dalvik.vm.heapsize=512m",
                    "dalvik.vm.heapminfree=2m",
                    "dalvik.vm.heapmaxfree=16m",
                    # Stock VSync offsets (app 2 ms <= sf 4 ms) preserved since Build 23
                    "ro.surface_flinger.vsync_event_phase_offset_ns=2000000",
                    "ro.surface_flinger.vsync_sf_event_phase_offset_ns=4000000",
                    "persist.vendor.mouse_touch_input=1",
                    "persist.vendor.filter.non16_9=false",
                    "vendor.media.amplayer.dolbyvision.play.enable=1",
                    "ro.surface_flinger.max_graphics_width=3840",
                    "ro.surface_flinger.max_graphics_height=2160",
                    "audio.offload.min.duration.secs=2",
                    "ro.vendor.media.audio.ms12.dynamic_sleep=false",
                    "aaudio.hw_burst_min_usec=2000",
                    "ro.lmk.psi_partial_stall_ms=70",
                    "ro.lmk.psi_complete_stall_ms=700",
                    "ro.lmk.swap_free_low_percentage=20",
                    "ro.lmk.thrashing_limit=50",
                    "ro.surface_flinger.use_content_detection_for_refresh_rate=false",
                    "ro.sf.lcd_density=240",
                    "vendor.tv.hdmi.device_volume_behavior=0",
                    "persist.sys.hdmi.keep_awake=true",
                ):
                    if req not in bp:
                        raise RuntimeError(f"Missing vendor_a prop: {req}")
                if "ro.sf.lcd_density=320" in bp:
                    raise RuntimeError("Stock ro.sf.lcd_density=320 still present in vendor_a")
                if "ro.product.ota.host=http://ota.ugoos.com" in bp:
                    raise RuntimeError("Uncommented stock http://ota.ugoos.com still present in vendor_a/build.prop")
                vpc = (ext / "etc/selinux/vendor_property_contexts").read_text(encoding="utf-8")
                if "persist.vendor.mouse_touch_input" not in vpc or "persist.vendor.filter.non16_9" not in vpc:
                    raise RuntimeError("Missing vendor_property_contexts entries")
                wifi_rc = (ext / "etc/init/hw/init.amlogic.wifi.rc").read_text(encoding="utf-8")
                if "-O/data/vendor/wifi/wpa/sockets -dd" in wifi_rc:
                    raise RuntimeError("wpa_supplicant -dd verbose flag still present in init.amlogic.wifi.rc")
                if "# start fulldump" not in (ext / "etc/init/hw/init.amlogic.fulldump.rc").read_text(encoding="utf-8"):
                    raise RuntimeError("fulldump still enabled")
                if "# start miracast_hdcp2" not in (ext / "etc/init/miracast_hdcp2.rc").read_text(encoding="utf-8"):
                    raise RuntimeError("miracast_hdcp2 still enabled")
                wfl = (ext / "etc/init/init.amlogic.wifi.fw.log.rc").read_text(encoding="utf-8")
                if "# start wifi_fw_log" not in wfl or "# exec /system/bin/sleep 10" not in wfl:
                    raise RuntimeError("wifi_fw_log still enabled")
                hwc_rc = (ext / "etc/init/android.hardware.graphics.composer@3.2-service.droidlogic.rc").read_text(encoding="utf-8")
                if "task_profiles HighPerformance" not in hwc_rc or "/dev/cpuset/foreground/tasks" not in hwc_rc:
                    raise RuntimeError("hwcomposer-3 cpuset/profile not promoted to foreground/HighPerformance")
                afr_list = (ext / "etc/default_afr_apps_list").read_text(encoding="utf-8")
                if "net.gtvbox.videoplayer" in afr_list or "net.gtvbox.vimuhd" in afr_list:
                    raise RuntimeError("Vimu still blocklisted in default_afr_apps_list")
                if "org.smarttube.stable" not in afr_list:
                    raise RuntimeError("org.smarttube.stable missing from default_afr_apps_list")
                if "wait,zramsize=60%" not in (ext / "etc/fstab.amlogic").read_text(encoding="utf-8"):
                    raise RuntimeError("zramsize=60% missing in fstab.amlogic")
                th = json.loads((ext / "etc/thermal_info_config.json").read_text(encoding="utf-8"))
                if th["Sensors"][0]["HotThreshold"][1:3] != [72.0, 82.0]:
                    raise RuntimeError("thermal_info_config.json HotThreshold mismatch")
                ph = json.loads((ext / "etc/powerhint.json").read_text(encoding="utf-8"))
                ph_hints = {a["PowerHint"] for a in ph["Actions"]}
                for req_h in ("INTERACTION", "FIXED_PERFORMANCE", "INTERACTIVE"):
                    if req_h not in ph_hints:
                        raise RuntimeError(f"powerhint.json missing {req_h}")
                for dead_h in ("EXPENSIVE_RENDERING", "SUSTAINED_PERFORMANCE", "DISPLAY_UPDATE_IMMINENT"):
                    if dead_h in ph_hints:
                        raise RuntimeError(f"powerhint.json still has unsupported {dead_h}")
                brd_rc = (ext / "etc/init/hw/init.amlogic.board.rc").read_text(encoding="utf-8")
                if "system-background/cpus 0-1" not in brd_rc or "rmem_max 16777216" not in brd_rc:
                    raise RuntimeError("init.amlogic.board.rc missing cpuset/net tunables")
                aml_rc = (ext / "etc/init/hw/init.amlogic.rc").read_text(encoding="utf-8")
                if "swappiness 60" not in aml_rc or "watermark_scale_factor 125" not in aml_rc or "watermark_scale_factor 80" in aml_rc or "top-app/cpu.uclamp.min 35" not in aml_rc or "foreground/cpu.uclamp.min 15" not in aml_rc:
                    raise RuntimeError("init.amlogic.rc missing swappiness/watermark/uclamp tunables")
                if "BtSnoopSaveLog=false" not in (ext / "etc/bluetooth/rtkbt.conf").read_text(encoding="utf-8"):
                    raise RuntimeError("BtSnoopSaveLog still true")
                med_rc = (ext / "etc/init/hw/init.amlogic.media.rc").read_text(encoding="utf-8")
                if "sched_energy_aware 1" in med_rc or "fd000000.valhall/dvfs_period 50" not in med_rc:
                    raise RuntimeError("init.amlogic.media.rc missing Valhall dvfs_period or still has sched_energy_aware 1")
                aac = json.loads((ext / "etc/aml_audio_config.json").read_text(encoding="utf-8"))
                if aac.get("Passthrough_Audio_Config") != 1 or aac.get("Dolby_DRC_Audio_Config") != 1:
                    raise RuntimeError("aml_audio_config.json patch missing")
                da_ini = (ext / "etc/audio_config/droidaudio.ini").read_text(encoding="utf-8")
                if "db_key_am_audio_config_dolby_audio_drc_mode = 1" not in da_ini or "db_key_am_audio_config_dts_x_audio_drc_mode = 0" not in da_ini:
                    raise RuntimeError("droidaudio.ini DRC patch missing")
                apc = (ext / "etc/audio_policy_configuration.xml").read_text(encoding="utf-8")
                ET.fromstring(apc.encode("utf-8"))
                if "AUDIO_FORMAT_MAT" not in apc or "AUDIO_FORMAT_AC4" not in apc or "AUDIO_FORMAT_DTS_UHD_P2" not in apc or "192000" not in apc:
                    raise RuntimeError("audio_policy_configuration.xml missing expected audio formats/rates")
                if "AUDIO_FORMAT_DSD" in apc:
                    raise RuntimeError("Invalid AUDIO_FORMAT_DSD still present in audio_policy_configuration.xml")
                if "key 582   SEARCH" not in (ext / "usr/keylayout/Vendor_0001_Product_0001.kl").read_text(encoding="utf-8"):
                    raise RuntimeError("Vendor_0001_Product_0001.kl not patched")
                if "key 217   SEARCH" not in (ext / "usr/keylayout/Vendor_0508_Product_0110.kl").read_text(encoding="utf-8"):
                    raise RuntimeError("Vendor_0508_Product_0110.kl not patched")
                ur02_kl = (ext / "usr/keylayout/Vendor_0508_Product_1980.kl").read_text(encoding="utf-8")
                if "BACK" not in ur02_kl or "SEARCH" not in ur02_kl:
                    raise RuntimeError("Vendor_0508_Product_1980.kl missing BACK/SEARCH mappings")
                if "audio.mic = 1" not in (ext / "usr/idc/Vendor_0508_Product_1980.idc").read_text(encoding="utf-8"):
                    raise RuntimeError("Vendor_0508_Product_1980.idc missing audio.mic = 1")
                print(f"  OK vendor_a: Build {cfg.BUILD_NUM} props/VSync/AFR/HWC-fg/Audio-MAT/DRC/Miracast-off/KL/UR02 verified", flush=True)

            shutil.rmtree(ext, ignore_errors=True)

        f.unlink()
        ok += 1

    shutil.rmtree(out, ignore_errors=True)
    print(f"\nVerified {len(apk_pins_seen)} APK signatures inside final .img (audit records={len(apk_audit)})")
    for k in sorted(apk_pins_seen):
        print(f"  APK_CERT {k:32s} {apk_pins_seen[k]}")
    print("\n| partition | bytes | sha256 | fsck |")
    for r in rows:
        print(f"| {r[0]} | {r[1]:,} | {r[2]} | {r[3]} |")
    print(f"ROUNDTRIP {ok}/{len(rows)} + odm_ext_a + Burn2 OK (Build {cfg.BUILD_NUM})")


if __name__ == "__main__":
    main()
