#!/usr/bin/env python3
"""Verify preinstalled APKs in WORK/apks/ against WORK/apks/apks_audit.json.

Checks exact file SHA-256, package name, versionCode, apksigner v1/v2/v3 validity,
and certificate SHA-256 pinning (plus explicit approved_exception policy) without
hardcoding host paths or destroying the apks_audit.json schema.

Usage:
  python WORK/tools/fetch_and_audit_apks.py --verify
"""
import hashlib
import json
import re
import shlex
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

WORK = cfg.WORK
APKS_DIR = WORK / "apks"
AUDIT_JSON = APKS_DIR / "apks_audit.json"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        while chunk := f.read(4 * 1024 * 1024):
            h.update(chunk)
    return h.hexdigest()


def inspect_aapt2(aapt2: Path, apk: Path) -> tuple[str, int, str]:
    r = subprocess.run([str(aapt2), "dump", "badging", str(apk)], capture_output=True, text=True, errors="replace")
    if r.returncode != 0:
        raise RuntimeError(f"aapt2 failed on {apk.name}: {r.stderr.strip()}")
    pkg = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", r.stdout)
    if not pkg:
        raise RuntimeError(f"Could not parse package header for {apk.name}")
    return pkg.group(1), int(pkg.group(2)), pkg.group(3)


def inspect_apksigner_docker(apk_rel: str) -> tuple[str, str]:
    sdk = cfg.resolve_android_sdk()
    cmd = (
        f"java -jar /sdk/build-tools/{cfg.BUILD_TOOLS}/lib/apksigner.jar verify "
        f"--verbose --print-certs {shlex.quote('/work/' + apk_rel)}"
    )
    r = subprocess.run(
        [
            "docker", "run", "--rm", *cfg.docker_limits(),
            "-v", f"{cfg.HOST_WORK}:/work:ro",
            "-v", f"{sdk}:/sdk:ro",
            cfg.DOCKER_IMAGE, "bash", "-lc", cmd,
        ],
        capture_output=True,
        text=True,
        errors="replace",
    )
    if r.returncode != 0:
        raise RuntimeError(f"apksigner failed on {apk_rel}: {(r.stdout + r.stderr).strip()}")
    dn_m = re.search(r"Signer #1 certificate DN:\s*(.+)", r.stdout)
    sha_m = re.search(r"Signer #1 certificate SHA-256 digest:\s*([0-9a-fA-F]{64})", r.stdout)
    if not dn_m or not sha_m:
        raise RuntimeError(f"Missing signer info for {apk_rel}")
    return dn_m.group(1).strip(), sha_m.group(1).lower()


def verify_all() -> None:
    cfg.set_low_priority()
    if not AUDIT_JSON.is_file():
        raise FileNotFoundError(AUDIT_JSON)
    audit = json.loads(AUDIT_JSON.read_text(encoding="utf-8"))
    if not isinstance(audit, dict) or not audit:
        raise RuntimeError("apks_audit.json must be a non-empty JSON object keyed by APK filename")

    sdk = cfg.resolve_android_sdk()
    aapt2 = sdk / "build-tools" / cfg.BUILD_TOOLS / ("aapt2.exe" if sys.platform == "win32" else "aapt2")
    if not aapt2.is_file():
        raise FileNotFoundError(aapt2)

    disk_apks = sorted(p.name for p in APKS_DIR.glob("*.apk"))
    if sorted(audit.keys()) != disk_apks:
        raise RuntimeError(f"APK set drift: audit={sorted(audit.keys())} vs disk={disk_apks}")

    for name in disk_apks:
        rec = audit[name]
        apk = APKS_DIR / name
        got_sha = sha256_file(apk)
        if rec.get("sha256") and rec["sha256"].lower() != got_sha:
            raise RuntimeError(f"{name}: file SHA-256 mismatch ({got_sha} != {rec['sha256']})")
        pkg, vc, vn = inspect_aapt2(aapt2, apk)
        if rec.get("package") and rec["package"] != pkg:
            raise RuntimeError(f"{name}: package mismatch ({pkg} != {rec['package']})")
        if rec.get("versionCode") is not None and int(rec["versionCode"]) != vc:
            raise RuntimeError(f"{name}: versionCode mismatch ({vc} != {rec['versionCode']})")
        dn, cert_sha = inspect_apksigner_docker(f"apks/{name}")
        if rec.get("cert_sha256", "").lower() != cert_sha:
            raise RuntimeError(f"{name}: cert SHA-256 mismatch ({cert_sha} != {rec.get('cert_sha256')})")
        trust = rec.get("signature_trust")
        if trust not in ("official", "approved_exception"):
            raise RuntimeError(f"{name}: invalid signature_trust={trust!r}")
        if "CN=Android Debug" in dn and not rec.get("allow_debug_signer", False):
            raise RuntimeError(f"{name}: Android Debug signer forbidden without allow_debug_signer=true")
        print(f"  [OK] {name:24s} pkg={pkg} vc={vc} vn={vn} trust={trust} cert={cert_sha[:12]}...")

    print(f"APK_AUDIT_VERIFY_OK: {len(disk_apks)}/{len(disk_apks)} APKs verified against apks_audit.json")


if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] not in ("--verify",):
        raise SystemExit("Usage: python fetch_and_audit_apks.py [--verify]")
    verify_all()
