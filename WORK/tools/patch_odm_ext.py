#!/usr/bin/env python3
"""Patch odm_ext_a.PARTITION (ext4, 16 MiB) with AI-Color unlock and calibrated 2.0.9-grade AI-SR tables."""
import hashlib
import re
import shutil
import sqlite3
import subprocess
from pathlib import Path

WORK = Path("/work")
ORIG_PART = WORK / "unpacked" / "img_parts" / "odm_ext_a.PARTITION"
OUT_PART = WORK / "build" / "odm_ext_a.PARTITION"
TMP_DIR = Path("/tmp/odm_ext_patch")


def blend_u32_bytes(a: int, b: int, mask: int, bias: int = 0, cap: int = 0x3C) -> int:
    """Blend 4 packed 6-bit LUT bytes (0..63) cleanly under RegMask."""
    out = 0
    for shift in (0, 8, 16, 24):
        m = (mask >> shift) & 0xFF
        if m == 0:
            continue
        ba = (a >> shift) & m
        bb = (b >> shift) & m
        val = (ba + bb + 1) // 2 + bias
        val = max(0, min(min(m, cap), val))
        out |= (val << shift)
    return out


def boost_u32_bytes(base: int, mask: int, delta_low: int, delta_high: int, cap: int = 0x3C) -> int:
    """Progressive high-detail LUT curve without flat 0x3f clipping."""
    out = 0
    for shift in (0, 8, 16, 24):
        m = (mask >> shift) & 0xFF
        if m == 0:
            continue
        b = (base >> shift) & m
        delta = delta_low if b < 0x24 else delta_high
        val = max(0, min(min(m, cap), b + delta))
        out |= (val << shift)
    return out


def patch_pq_db(db_path: Path) -> None:
    con = sqlite3.connect(str(db_path))
    cur = con.cursor()
    pi_tables = [r[0] for r in cur.execute("SELECT name FROM sqlite_master WHERE type='table' AND name GLOB 'PI_*' ORDER BY name")]
    assert len(pi_tables) == 10, f"Expected 10 PI_* tables, got {len(pi_tables)}"

    lut_addrs = set(range(0x5061, 0x5079))  # 0x5061..0x5078 (active 2D NNSR gain LUT)
    for t in pi_tables:
        rows = cur.execute(f'SELECT ID, Level, RegAddr, RegMask, RegValue FROM "{t}" ORDER BY Level, ID').fetchall()
        by_lvl = {}
        for rid, lvl, addr, mask, val in rows:
            by_lvl.setdefault(lvl, {})[addr] = (rid, mask, val)
        assert sorted(by_lvl.keys()) == [0, 1, 2, 3], f"Unexpected levels in {t}"

        updates = []
        for addr in by_lvl[0].keys():
            _, mask, v0 = by_lvl[0][addr]
            rid1, _, _ = by_lvl[1][addr]
            rid2, _, v2 = by_lvl[2][addr]
            rid3, _, _ = by_lvl[3][addr]

            # --- Level 1 (Low): replace stock dead/blurry Level 1 with clean gentle NNSR ---
            if addr == 0x504C:
                new1 = 0x180  # 384 clean noise floor
            elif addr in (0x5085, 0x5086):
                new1 = 0x20202020
            elif addr == 0x5087:
                new1 = 0x20
            elif addr == 0x5089:
                new1 = 0x2626
            elif addr == 0x507C:
                new1 = 0x30180C00
            elif addr == 0x5080:
                new1 = 0x1420283F
            elif addr == 0x5081:
                new1 = 0x08
            elif addr in lut_addrs:
                new1 = blend_u32_bytes(v0, v2, mask, bias=0, cap=0x38)
            else:
                new1 = None
            if new1 is not None:
                updates.append((new1, rid1))

            # --- Level 2 (Medium - DEFAULT): crisp balanced 2.0.9-class curve ---
            if addr == 0x504C:
                new2 = 0x120  # 288 cleaner noise floor than 0x100
            elif addr == 0x5089:
                new2 = 0x1C1C
            elif addr in lut_addrs:
                new2 = boost_u32_bytes(v2, mask, delta_low=0, delta_high=2, cap=0x3A)
            else:
                new2 = None
            if new2 is not None:
                updates.append((new2, rid2))

            # --- Level 3 (High): eliminate 0x4 noise threshold & flat 0x3f3f3f3f ringing ---
            if addr == 0x504C:
                new3 = 0x90   # 144 (36x cleaner than stock 0x4)
            elif addr == 0x5089:
                new3 = 0x1010 # coring 16 instead of 1
            elif addr in (0x5082, 0x5083):
                new3 = 0x3F3F3F3F # preserve clean overshoot guard from L2
            elif addr == 0x5084:
                new3 = 0x3F
            elif addr == 0x507F:
                new3 = 0x3F382408
            elif addr == 0x5080:
                new3 = 0x24343C3F
            elif addr == 0x5081:
                new3 = 0x14
            elif addr == 0x507C:
                new3 = 0x30241408
            elif addr in lut_addrs:
                new3 = boost_u32_bytes(v2, mask, delta_low=3, delta_high=5, cap=0x3C)
            else:
                new3 = None
            if new3 is not None:
                updates.append((new3, rid3))

        cur.executemany(f'UPDATE "{t}" SET RegValue = ? WHERE ID = ?', updates)

    con.commit()
    res = cur.execute("PRAGMA integrity_check").fetchone()[0]
    assert res == "ok", f"pq.db integrity_check failed: {res}"
    con.close()
    print(f"Patched pq.db: {len(pi_tables)} PI_* NNSR tables calibrated, integrity_check=ok")


def patch_pq_ini(ini_path: Path) -> None:
    text = ini_path.read_text(encoding="utf-8")
    repls = [
        ("pq.aicolor.en = disable", "pq.aicolor.en = enable"),
        ("pq.AisrMode.def = 1", "pq.AisrMode.def = 2"),
        ("pq.DeblockMode.def = 2", "pq.DeblockMode.def = 1"),
        ("pq.DemoSquitoMode.def = 2", "pq.DemoSquitoMode.def = 1"),
    ]
    for old, new in repls:
        cnt = text.count(old)
        assert cnt == 1, f"Expected count=1 for {old!r} in pq_default.ini, got {cnt}"
        text = text.replace(old, new)
    ini_path.write_bytes(text.replace("\r\n", "\n").encode("utf-8"))
    print("Patched pq_default.ini: aicolor=enable, AisrMode.def=2, Deblock=1, DemoSquito=1")


def get_selinux_xattr(img: Path, rel: str) -> str:
    r = subprocess.run(["debugfs", "-R", f"ea_get {rel} security.selinux", str(img)], capture_output=True, text=True, check=True)
    # debugfs ea_get outputs literal string or hex; fail-closed if missing or malformed
    txt = r.stdout.strip()
    m = re.search(r"u:object_r:[a-zA-Z0-9_]+:s0", txt)
    if not m:
        raise RuntimeError(f"Failed to read valid security.selinux xattr for {rel}: stdout={txt!r} stderr={r.stderr!r}")
    return m.group(0)


def check_ext4_headroom(img: Path) -> None:
    r = subprocess.run(["debugfs", "-R", "stats", str(img)], capture_output=True, text=True, check=True)
    fb = re.search(r"Free blocks:\s+(\d+)", r.stdout)
    fi = re.search(r"Free inodes:\s+(\d+)", r.stdout)
    free_blocks = int(fb.group(1)) if fb else 0
    free_inodes = int(fi.group(1)) if fi else 0
    if free_blocks < 32 or free_inodes < 16:
        raise RuntimeError(f"Insufficient ext4 headroom in {img.name}: free_blocks={free_blocks}, free_inodes={free_inodes}")
    print(f"odm_ext_a ext4 headroom OK: free_blocks={free_blocks}, free_inodes={free_inodes}")


def main() -> None:
    shutil.rmtree(TMP_DIR, ignore_errors=True)
    TMP_DIR.mkdir(parents=True, exist_ok=True)
    tmp_img = TMP_DIR / "odm_ext_a.PARTITION"
    shutil.copyfile(ORIG_PART, tmp_img)
    assert tmp_img.stat().st_size == 16777216

    ini_rel = "etc/tvconfig/pq/pq_default.ini"
    db_rel = "etc/tvconfig/pq/pq.db"
    ini_ctx = get_selinux_xattr(tmp_img, ini_rel)
    db_ctx = get_selinux_xattr(tmp_img, db_rel)
    print(f"Original SELinux xattrs: ini={ini_ctx}, db={db_ctx}")

    ini_local = TMP_DIR / "pq_default.ini"
    db_local = TMP_DIR / "pq.db"
    subprocess.run(["debugfs", "-R", f"dump {ini_rel} {ini_local}", str(tmp_img)], check=True)
    subprocess.run(["debugfs", "-R", f"dump {db_rel} {db_local}", str(tmp_img)], check=True)

    patch_pq_ini(ini_local)
    patch_pq_db(db_local)

    # Replace in-place via debugfs while restoring exact mode (0644), uid/gid (0:0), and security.selinux xattr
    cmds = "\n".join([
        f"rm {ini_rel}",
        f"write {ini_local} {ini_rel}",
        f"sif {ini_rel} mode 0100644",
        f"sif {ini_rel} uid 0",
        f"sif {ini_rel} gid 0",
        f'ea_set {ini_rel} security.selinux "{ini_ctx}\\000"',
        f"rm {db_rel}",
        f"write {db_local} {db_rel}",
        f"sif {db_rel} mode 0100644",
        f"sif {db_rel} uid 0",
        f"sif {db_rel} gid 0",
        f'ea_set {db_rel} security.selinux "{db_ctx}\\000"',
    ])
    r = subprocess.run(["debugfs", "-w", str(tmp_img)], input=cmds, text=True, capture_output=True)
    bad_stderr = [
        ln for ln in r.stderr.splitlines()
        if ln.strip() and not ln.strip().startswith("debugfs ")
    ]
    if r.returncode != 0 or bad_stderr:
        raise RuntimeError(f"debugfs failed (rc={r.returncode}): {r.stderr}")

    # Verify ext4 filesystem integrity cleanly
    chk = subprocess.run(["e2fsck", "-fn", str(tmp_img)], capture_output=True, text=True)
    print("e2fsck -fn rc=", chk.returncode, chk.stdout.strip().splitlines()[-1] if chk.stdout.strip() else "")
    assert chk.returncode == 0, f"e2fsck failed:\n{chk.stdout}\n{chk.stderr}"
    check_ext4_headroom(tmp_img)

    # Verify dumped xattrs & content match
    assert get_selinux_xattr(tmp_img, ini_rel) == ini_ctx
    assert get_selinux_xattr(tmp_img, db_rel) == db_ctx
    assert tmp_img.stat().st_size == 16777216

    OUT_PART.parent.mkdir(parents=True, exist_ok=True)
    tmp_out = OUT_PART.with_suffix(".PARTITION.tmp")
    shutil.copyfile(tmp_img, tmp_out)
    tmp_out.replace(OUT_PART)
    out_sha = hashlib.sha256(OUT_PART.read_bytes()).hexdigest()
    print(f"Wrote {OUT_PART} ({OUT_PART.stat().st_size:,} B, sha256={out_sha}) OK")


if __name__ == "__main__":
    main()
