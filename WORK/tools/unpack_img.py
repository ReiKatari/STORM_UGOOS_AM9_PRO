import hashlib
import json
import os
import struct
import sys
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

header_json = cfg.WORK / "analysis" / "img_header.json"
out_dir = cfg.WORK / "unpacked" / "img_parts"
manifest_json = cfg.WORK / "analysis" / "img_manifest.json"

with open(header_json, "r", encoding="utf-8") as f:
    hdr = json.load(f)

img_path = Path(hdr["file"])
if not img_path.is_file():
    img_path = cfg.WORK / "orig" / cfg.ORIG_IMG_NAME
os.makedirs(out_dir, exist_ok=True)

items = hdr["items"]
manifest = []
verify_blobs = {}
extracted_files = {}

# Verify Amlogic Burn v2 full-file CRC32[4..EOF] ^ 0xFFFFFFFF before extraction
with open(img_path, "rb") as img:
    stored_crc = struct.unpack("<I", img.read(4))[0]
    crc = 0
    while True:
        buf = img.read(8 * 1024 * 1024)
        if not buf:
            break
        crc = zlib.crc32(buf, crc)
    computed_crc = (crc & 0xFFFFFFFF) ^ 0xFFFFFFFF
    if computed_crc != stored_crc:
        raise RuntimeError(f"Burn 2 CRC32 mismatch on {img_path}: got 0x{computed_crc:08x}, stored 0x{stored_crc:08x}")
    print(f"Burn 2 CRC32 OK: 0x{stored_crc:08x}")

with open(img_path, "rb") as img:
    for it in items:
        idx = it["index"]
        mtype = it["main_type"]
        stype = it["sub_type"]
        off = it["offset_in_image"]
        sz = it["size"]
        ftype = it["file_type"]
        tail_bytes = bytes.fromhex(it["tail_hex"])
        # Exact tail layout in Amlogic v2:
        # 0x00..0x04: verifyAlgorithm (4B) or isBackup/backupItemId? Let's dump decoded bytes cleanly:
        # Looking at previous run:
        # [02] UBOOT had ver=1 bkp=0/0 -> offset 0x224 had 0x0001 -> actually at 0x220..0x240:
        # Wait: let's record raw offset + tail_hex and compute sha1 of extracted payload!
        safe_main = "".join(c if c.isalnum() or c in "._-" else "_" for c in mtype)
        safe_sub = "".join(c if c.isalnum() or c in "._-" else "_" for c in stype)
        fname = f"{idx:02d}_{safe_main}__{safe_sub}"
        if mtype == "PARTITION":
            fname = f"{safe_sub}.PARTITION"
            if any(m["filename"] == fname for m in manifest):
                fname = f"{idx:02d}_{safe_sub}.PARTITION"
        elif mtype == "VERIFY":
            fname = f"{safe_sub}.VERIFY"
            if any(m["filename"] == fname for m in manifest):
                fname = f"{idx:02d}_{safe_sub}.VERIFY"
        elif mtype == "ini":
            fname = f"{safe_sub}.ini"
        elif mtype == "conf":
            fname = f"{safe_sub}.conf"
        elif mtype == "dtb":
            fname = f"{safe_sub}.dtb"
        else:
            fname = f"{safe_main}_{safe_sub}.bin"

        out_path = os.path.join(out_dir, fname)
        img.seek(off)
        sha1 = hashlib.sha1()
        sha256 = hashlib.sha256()
        remaining = sz
        with open(out_path, "wb") as out_f:
            while remaining > 0:
                chunk = img.read(min(8 * 1024 * 1024, remaining))
                if not chunk:
                    raise EOFError(f"Unexpected EOF reading item {idx} ({fname})")
                out_f.write(chunk)
                sha1.update(chunk)
                sha256.update(chunk)
                remaining -= len(chunk)

        entry = {
            "index": idx,
            "item_id": it["item_id"],
            "file_type": ftype,
            "offset_in_image": off,
            "size": sz,
            "main_type": mtype,
            "sub_type": stype,
            "tail_hex": it["tail_hex"],
            "filename": fname,
            "sha1": sha1.hexdigest(),
            "sha256": sha256.hexdigest(),
        }
        manifest.append(entry)

        if mtype == "VERIFY":
            with open(out_path, "rb") as vf:
                vtext = vf.read().decode("ascii", "replace").strip()
            verify_blobs[(stype, idx)] = (vtext, fname)
        elif mtype == "PARTITION":
            extracted_files[stype] = entry

# Verify every VERIFY item against its PARTITION item
print("=== VERIFYING SHA-1 CHECKSUMS ===")
verify_ok = 0
verify_fail = 0
for (stype, idx), (vtext, vfname) in verify_blobs.items():
    # Standard format: "sha1sum <hex40>"
    parts = vtext.split()
    expected = parts[-1].lower() if parts else ""
    target = extracted_files.get(stype)
    if not target:
        print(f"  [WARN] No matching PARTITION for {vfname}: {vtext!r}")
        verify_fail += 1
        continue
    actual = target["sha1"].lower()
    if expected == actual:
        print(f"  [OK] {stype:<16s} SHA1={actual}")
        verify_ok += 1
    else:
        print(f"  [FAIL] {stype:<16s} expected={expected} actual={actual}")
        verify_fail += 1

print(f"\nVerify summary: OK={verify_ok}, FAIL={verify_fail}")
with open(manifest_json, "w", encoding="utf-8") as f:
    json.dump({
        "source_img": str(img_path),
        "crc32": f"0x{stored_crc:08x}",
        "verify_ok": verify_ok,
        "verify_fail": verify_fail,
        "items": manifest,
    }, f, indent=2)
print(f"Saved {manifest_json}")
if verify_fail > 0:
    raise SystemExit(1)
