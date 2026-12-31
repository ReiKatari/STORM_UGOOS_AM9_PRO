#!/usr/bin/env python3
"""Standalone PC-to-AM9Pro Virtual A/B OTA Pusher via ADB (keeps all user data & apps).

Works on STORM UGOOS AM9 PRO Build 25+ (2.2.25, 2.2.26, 2.2.27, 2.2.28+) over USB ADB or
ADB over Wi-Fi, bypassing StormUpdater networking and root IPC completely.

Usage:
  python push_ota_adb.py --input STORM_AM9PRO_OTA_2.2.28.bin.001 [--serial 192.168.1.50:5555] [--reboot]
  python push_ota_adb.py --input STORM_AM9PRO_OTA_2.2.28.bin [--serial ...]
  python push_ota_adb.py --self-check
"""
from __future__ import annotations

import argparse
import base64
import hashlib
import shlex
import shutil
import struct
import subprocess
import sys
import tempfile
import time
from pathlib import Path

OTA_REMOTE_PATH = "/data/ota_package/storm_ota.bin"
MIN_DATA_EXTRA_KB = 2_252_800  # 2.2 GiB free on /data after pushing payload


def compute_crau_headers(payload_path: Path) -> dict[str, str]:
    """Parse CrAU v2 header and compute exact update_engine payload_properties headers."""
    file_size = payload_path.stat().st_size
    if file_size < 64:
        raise ValueError(f"OTA payload too small: {file_size} B")

    with payload_path.open("rb") as f:
        header = f.read(24)
        if len(header) != 24 or header[:4] != b"CrAU":
            raise ValueError(f"Invalid CrAU magic: {header[:4]!r}")
        major_ver, manifest_len, _meta_sig_len = struct.unpack(">QQI", header[4:24])
        if major_ver != 2:
            raise ValueError(f"Unsupported CrAU major version: {major_ver}")
        meta_size = 24 + manifest_len
        if meta_size <= 24 or meta_size >= file_size:
            raise ValueError(f"Invalid metadata_size={meta_size} for file_size={file_size}")

        meta_hasher = hashlib.sha256()
        file_hasher = hashlib.sha256()
        meta_hasher.update(header)
        file_hasher.update(header)

        rem_meta = manifest_len
        while rem_meta > 0:
            chunk = f.read(min(1024 * 1024, rem_meta))
            if not chunk:
                raise ValueError("Unexpected EOF reading CrAU manifest")
            meta_hasher.update(chunk)
            file_hasher.update(chunk)
            rem_meta -= len(chunk)

        while True:
            chunk = f.read(4 * 1024 * 1024)
            if not chunk:
                break
            file_hasher.update(chunk)

    return {
        "FILE_HASH": base64.b64encode(file_hasher.digest()).decode("ascii"),
        "FILE_SIZE": str(file_size),
        "METADATA_HASH": base64.b64encode(meta_hasher.digest()).decode("ascii"),
        "METADATA_SIZE": str(meta_size),
    }


def collect_split_parts(first_part: Path) -> list[Path]:
    name = first_part.name
    if not name.endswith(".001"):
        return [first_part]
    prefix = str(first_part)[:-4]
    parts: list[Path] = []
    idx = 1
    while idx <= 64:
        p = Path(f"{prefix}.{idx:03d}")
        if p.is_file():
            parts.append(p)
            idx += 1
        else:
            break
    # Detect missing gap (e.g. .001, .002, missing .003, present .004)
    for gap_i in range(idx + 1, 65):
        if Path(f"{prefix}.{gap_i:03d}").is_file():
            raise FileNotFoundError(f"Missing OTA split part .{idx:03d} before .{gap_i:03d}")
    if not parts:
        raise FileNotFoundError(f"No split parts found starting at {first_part}")
    return parts


def assemble_if_needed(src: Path, tmp_dir: Path) -> Path:
    parts = collect_split_parts(src)
    if len(parts) == 1 and not src.name.endswith(".001"):
        return src
    assembled = tmp_dir / src.name[:-4]
    print(f"Assembling {len(parts)} split OTA parts into {assembled.name}...", flush=True)
    with assembled.open("wb") as out:
        for p in parts:
            print(f"  + {p.name} ({p.stat().st_size:,} B)", flush=True)
            with p.open("rb") as inp:
                shutil.copyfileobj(inp, out, 4 * 1024 * 1024)
    return assembled


def run_adb(adb_bin: str, serial: str | None, args: list[str], stream: bool = False) -> str:
    cmd = [adb_bin]
    if serial:
        cmd += ["-s", serial]
    cmd += args
    if stream:
        proc = subprocess.run(cmd)
        if proc.returncode != 0:
            raise RuntimeError(f"ADB command failed (rc={proc.returncode}): {' '.join(cmd)}")
        return ""
    proc = subprocess.run(cmd, capture_output=True, text=True, errors="replace")
    if proc.returncode != 0:
        raise RuntimeError(
            f"ADB command failed (rc={proc.returncode}): {' '.join(cmd)}\n"
            f"stdout: {proc.stdout}\nstderr: {proc.stderr}"
        )
    return proc.stdout.strip()


def ensure_adb_root_connected(adb_bin: str, serial: str | None) -> None:
    if serial and ":" in serial:
        print(f"Connecting to ADB {serial}...", flush=True)
        subprocess.run([adb_bin, "connect", serial], check=False)
    subprocess.run([adb_bin, *(["-s", serial] if serial else []), "root"], check=False)
    # After adb root, adbd restarts; reconnect Wi-Fi ADB or wait-for-device cleanly.
    for attempt in range(1, 7):
        if serial and ":" in serial:
            subprocess.run([adb_bin, "connect", serial], capture_output=True, check=False)
        else:
            subprocess.run([adb_bin, *(["-s", serial] if serial else []), "wait-for-device"], timeout=15, check=False)
        try:
            uid_out = run_adb(adb_bin, serial, ["shell", "id"])
            if "uid=0" in uid_out:
                return
        except Exception:
            pass
        time.sleep(1.5 * attempt)
    raise RuntimeError("Could not reconnect ADB as root after 'adb root'")


def get_remote_data_free_kb(adb_bin: str, serial: str | None) -> int:
    out = run_adb(adb_bin, serial, ["shell", "df -kP /data | tail -n 1"])
    cols = out.split()
    if len(cols) >= 6 and cols[3].isdigit():
        return int(cols[3])
    if len(cols) >= 5 and cols[2].isdigit():
        return int(cols[2])
    return 0


def self_check() -> int:
    with tempfile.TemporaryDirectory() as td:
        sample = Path(td) / "sample.bin"
        manifest = b"\x18\x80\x20" + b"\x00" * 61  # 64 B dummy manifest
        hdr = b"CrAU" + struct.pack(">QQI", 2, len(manifest), 0)
        body = b"TEST_PAYLOAD_BYTES" * 16
        sample.write_bytes(hdr + manifest + body)
        res = compute_crau_headers(sample)
        assert res["METADATA_SIZE"] == str(24 + len(manifest))
        assert res["FILE_SIZE"] == str(len(hdr) + len(manifest) + len(body))
        assert res["METADATA_HASH"] == base64.b64encode(hashlib.sha256(hdr + manifest).digest()).decode()
        assert res["FILE_HASH"] == base64.b64encode(hashlib.sha256(hdr + manifest + body).digest()).decode()
    print("PUSH_OTA_ADB_SELF_CHECK_OK")
    return 0


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description="Push and apply STORM AM9 Pro Virtual A/B OTA via ADB.")
    ap.add_argument("--input", type=Path, help="Path to STORM_AM9PRO_OTA_*.bin or .bin.001")
    ap.add_argument("--serial", default=None, help="Optional ADB serial (e.g. 192.168.1.50:5555)")
    ap.add_argument("--adb", default="adb", help="Path to adb executable (default: adb)")
    ap.add_argument("--reboot", action="store_true", help="Automatically reboot device after apply succeeds")
    ap.add_argument("--self-check", action="store_true", help="Run offline CrAU header self-check")
    args = ap.parse_args(argv)

    if args.self_check:
        return self_check()
    if not args.input or not args.input.is_file():
        ap.error("--input must point to an existing STORM_AM9PRO_OTA_*.bin or .bin.001 file")

    print("Checking device root & STORM OTA certificate...", flush=True)
    ensure_adb_root_connected(args.adb, args.serial)
    slot = run_adb(args.adb, args.serial, ["shell", "getprop", "ro.boot.slot_suffix"])
    cur_ver = run_adb(args.adb, args.serial, ["shell", "getprop", "ro.storm.fw_version"])
    cur_bld = run_adb(args.adb, args.serial, ["shell", "getprop", "ro.storm.build_num"])
    cert_check = run_adb(
        args.adb,
        args.serial,
        ["shell", "unzip -l /system/etc/security/otacerts.zip 2>/dev/null || ls -l /system/etc/security/otacerts.zip"],
    )
    print(f"Device: version={cur_ver or 'unknown'} build={cur_bld or 'unknown'} slot={slot or '_a'}", flush=True)
    if "storm_ota.x509.pem" not in cert_check:
        raise RuntimeError(
            "Device /system/etc/security/otacerts.zip lacks storm_ota.x509.pem (fail-closed). "
            "Flash STORM Build 25+ once via USB Burning Tool (uncheck Erase flash to keep data)."
        )

    with tempfile.TemporaryDirectory(prefix="storm_ota_adb_") as td:
        payload = assemble_if_needed(args.input.resolve(), Path(td))
        print("Computing CrAU v2 headers & SHA-256...", flush=True)
        headers = compute_crau_headers(payload)
        for k, v in headers.items():
            print(f"  {k}={v}", flush=True)

        payload_kb = (int(headers["FILE_SIZE"]) // 1024) + 1
        free_kb = get_remote_data_free_kb(args.adb, args.serial)
        need_kb = payload_kb + MIN_DATA_EXTRA_KB
        if free_kb > 0 and free_kb < need_kb:
            raise RuntimeError(
                f"Insufficient free space on /data: {free_kb // 1024} MB free, need {need_kb // 1024} MB"
            )

        pushed = False
        locked = False
        try:
            # Acquire dedicated non-clobbering ADB lock marker so storm_ota.sh status never race-deletes payload
            # and an existing on-device /dev/storm_ota.lock is never clobbered
            chk = run_adb(
                args.adb,
                args.serial,
                [
                    "shell",
                    "if [ -e /dev/storm_ota.lock ]; then echo BUSY_ON_DEVICE; "
                    "elif (set -C; : > /dev/storm_ota_adb.lock) 2>/dev/null; then echo ACQUIRED; "
                    "else echo BUSY_ADB; fi",
                ],
            )
            if "BUSY_ON_DEVICE" in chk:
                raise RuntimeError("On-device OTA operation is already running (/dev/storm_ota.lock exists)")
            if "ACQUIRED" not in chk:
                raise RuntimeError(f"Another push_ota_adb session holds /dev/storm_ota_adb.lock (status={chk!r})")
            locked = True
            print(f"Pushing {payload.name} ({int(headers['FILE_SIZE']):,} B) to {OTA_REMOTE_PATH}...", flush=True)
            run_adb(
                args.adb,
                args.serial,
                ["shell", "mkdir -p /data/ota_package && chown system:cache /data/ota_package && chmod 770 /data/ota_package && restorecon /data/ota_package"],
            )
            run_adb(args.adb, args.serial, ["push", str(payload), OTA_REMOTE_PATH], stream=True)
            pushed = True
            run_adb(
                args.adb,
                args.serial,
                ["shell", f"chown system:cache {OTA_REMOTE_PATH} && chmod 640 {OTA_REMOTE_PATH} && restorecon {OTA_REMOTE_PATH}"],
            )

            print("Preparing update_engine (merge + reset_status)...", flush=True)
            run_adb(args.adb, args.serial, ["shell", "setprop vendor.ota.allow_merge 1"])
            subprocess.run([args.adb, *(["-s", args.serial] if args.serial else []), "shell", "update_engine_client --merge"], timeout=180, check=False)
            subprocess.run([args.adb, *(["-s", args.serial] if args.serial else []), "shell", "update_engine_client --reset_status"], timeout=30, check=False)

            hdr_arg = (
                f"FILE_HASH={headers['FILE_HASH']}\n"
                f"FILE_SIZE={headers['FILE_SIZE']}\n"
                f"METADATA_HASH={headers['METADATA_HASH']}\n"
                f"METADATA_SIZE={headers['METADATA_SIZE']}"
            )
            ue_cmd = (
                f"update_engine_client --update "
                f"--payload=file://{OTA_REMOTE_PATH} "
                f"--offset=0 "
                f"--size={headers['FILE_SIZE']} "
                f"--headers={shlex.quote(hdr_arg)} "
                f"--follow"
            )
            print("Applying Virtual A/B OTA via update_engine_client (do not unplug power)...", flush=True)
            run_adb(args.adb, args.serial, ["shell", ue_cmd], stream=True)
            print("SUCCESS: Virtual A/B OTA applied to inactive slot!", flush=True)
            if args.reboot:
                print("Rebooting device into updated slot...", flush=True)
                run_adb(args.adb, args.serial, ["reboot"])
            else:
                print("Reboot the box (adb reboot or via menu) to boot into the updated slot.", flush=True)
        finally:
            if pushed:
                subprocess.run(
                    [args.adb, *(["-s", args.serial] if args.serial else []), "shell", f"rm -f {OTA_REMOTE_PATH}"],
                    capture_output=True,
                    check=False,
                )
            if locked:
                subprocess.run(
                    [args.adb, *(["-s", args.serial] if args.serial else []), "shell", "rm -f /dev/storm_ota_adb.lock"],
                    capture_output=True,
                    check=False,
                )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
