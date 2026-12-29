#!/usr/bin/env python3
"""Pack Amlogic Burn 2 .img preserving exact header/items layout and CRC32 formula."""
import hashlib
import json
import struct
import sys
import zlib
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

WORK = cfg.WORK


def compute_orig_verify(parts_dir, item):
    fn_map = {
        ("_aml_dtb", "PARTITION"): "_aml_dtb.PARTITION",
        ("_aml_dtb", "VERIFY"): "_aml_dtb.VERIFY",
        ("aml_sdc_burn", "UBOOT"): "UBOOT_aml_sdc_burn.bin",
        ("aml_sdc_burn", "ini"): "aml_sdc_burn.ini",
        ("boot_a", "PARTITION"): "boot_a.PARTITION",
        ("boot_a", "VERIFY"): "boot_a.VERIFY",
        ("bootloader", "PARTITION"): "bootloader.PARTITION",
        ("bootloader", "VERIFY"): "bootloader.VERIFY",
        ("bootloader_a", "PARTITION"): "bootloader_a.PARTITION",
        ("bootloader_a", "VERIFY"): "bootloader_a.VERIFY",
        ("dtbo_a", "PARTITION"): "dtbo_a.PARTITION",
        ("dtbo_a", "VERIFY"): "dtbo_a.VERIFY",
        ("gpt", "bin"): "bin_gpt.bin",
        ("init_boot_a", "PARTITION"): "init_boot_a.PARTITION",
        ("init_boot_a", "VERIFY"): "init_boot_a.VERIFY",
        ("logo", "PARTITION"): "logo.PARTITION",
        ("logo", "VERIFY"): "logo.VERIFY",
        ("meson1", "dtb"): "meson1.dtb",
        ("odm_ext_a", "PARTITION"): "odm_ext_a.PARTITION",
        ("odm_ext_a", "VERIFY"): "odm_ext_a.VERIFY",
        ("platform", "conf"): "platform.conf",
        ("super", "PARTITION"): "super.PARTITION",
        ("super", "VERIFY"): "super.VERIFY",
        ("usb_flow", "aml"): "aml_usb_flow.bin",
        ("vendor_boot_a", "PARTITION"): "vendor_boot_a.PARTITION",
        ("vendor_boot_a", "VERIFY"): "vendor_boot_a.VERIFY",
        ("DDR", "USB"): "USB_DDR.bin",
        ("DDR_ENC", "USB"): "USB_DDR_ENC.bin",
        ("UBOOT", "USB"): "USB_UBOOT.bin",
        ("UBOOT_ENC", "USB"): "USB_UBOOT_ENC.bin",
    }
    return parts_dir / fn_map[(item["sub_type"], item["main_type"])]


def derive_alias_indices(items):
    """Derive alias items (sharing exact offset+size with an earlier primary item) from img_header.json."""
    first_by_span = {}
    aliases = {}
    for it in items:
        idx = it["index"]
        key = (it["offset_in_image"], it["size"])
        if key in first_by_span:
            aliases[idx] = first_by_span[key]
        else:
            first_by_span[key] = idx
    return aliases


def sha1_file(path):
    h = hashlib.sha1()
    with open(path, "rb") as f:
        while True:
            b = f.read(8 * 1024 * 1024)
            if not b:
                break
            h.update(b)
    return h.hexdigest()


def pack_image(
    orig_img_path,
    header_json_path,
    parts_dir,
    super_part_path,
    out_img_path,
    check_only=False,
    allow_stock_odm_ext=False,
    custom_odm_ext_path=None,
):
    hdr_info = json.loads(Path(header_json_path).read_text(encoding="utf-8"))
    cnt = hdr_info["item_count"]
    align = hdr_info["item_align"]
    item_sz = hdr_info["item_sz"]
    hdr_total = 64 + cnt * item_sz  # 17344 bytes

    with open(orig_img_path, "rb") as orig:
        orig_hdr = bytearray(orig.read(hdr_total))

    items = hdr_info["items"]
    alias_indices = derive_alias_indices(items)

    # Resolve source payload for each primary item (plus generated super.VERIFY / odm_ext_a.VERIFY)
    payloads = {}
    new_super_verify = None
    new_odm_ext_verify = None
    if custom_odm_ext_path is not None:
        custom_odm_ext = Path(custom_odm_ext_path)
    else:
        custom_odm_ext = Path(super_part_path).parent / "odm_ext_a.PARTITION" if super_part_path else None
    if not check_only:
        if not Path(super_part_path).is_file():
            raise FileNotFoundError(f"Missing custom super image: {super_part_path}")
        if custom_odm_ext.is_file():
            print(f"odm_ext_a source: CUSTOM ({custom_odm_ext})", flush=True)
        elif allow_stock_odm_ext:
            print("WARNING: odm_ext_a source: STOCK (explicit --allow-stock-odm-ext)", flush=True)
        else:
            raise FileNotFoundError(
                f"Missing custom odm_ext_a image: {custom_odm_ext}. "
                "Run patch_odm_ext.py first or pass --allow-stock-odm-ext."
            )

    cur_off = hdr_total
    placements = []  # (idx, off, sz, source_type_or_path)

    for it in items:
        idx = it["index"]
        if idx in alias_indices:
            p_idx = alias_indices[idx]
            p_off, p_sz = payloads[p_idx]
            placements.append((idx, p_off, p_sz, None))
            continue

        if it["main_type"] != "VERIFY":
            cur_off = ((cur_off + align - 1) // align) * align

        if it["main_type"] == "PARTITION" and it["sub_type"] == "super" and not check_only:
            src_path = Path(super_part_path)
            sz = src_path.stat().st_size
            super_sha1 = sha1_file(src_path)
            new_super_verify = f"sha1sum {super_sha1}".encode("ascii")
            if len(new_super_verify) != 48:
                raise RuntimeError(f"Invalid super VERIFY length: {len(new_super_verify)}")
            src_obj = src_path
        elif it["main_type"] == "VERIFY" and it["sub_type"] == "super" and not check_only:
            if new_super_verify is None:
                raise RuntimeError("super VERIFY encountered before super PARTITION")
            sz = len(new_super_verify)
            src_obj = new_super_verify
        elif it["main_type"] == "PARTITION" and it["sub_type"] == "odm_ext_a" and not check_only and custom_odm_ext.is_file():
            src_path = custom_odm_ext
            sz = src_path.stat().st_size
            odm_ext_sha1 = sha1_file(src_path)
            new_odm_ext_verify = f"sha1sum {odm_ext_sha1}".encode("ascii")
            if len(new_odm_ext_verify) != 48:
                raise RuntimeError(f"Invalid odm_ext_a VERIFY length: {len(new_odm_ext_verify)}")
            src_obj = src_path
        elif it["main_type"] == "VERIFY" and it["sub_type"] == "odm_ext_a" and not check_only and new_odm_ext_verify is not None:
            sz = len(new_odm_ext_verify)
            src_obj = new_odm_ext_verify
        else:
            src_path = compute_orig_verify(Path(parts_dir), it)
            if not src_path.is_file():
                raise FileNotFoundError(f"Missing stock Burn 2 item payload: {src_path}")
            # Cryptographic immutability guard for ALL stock encrypted/bootloader/factory items
            if it["main_type"] in ("PARTITION", "USB", "UBOOT") and it["sub_type"] in (
                "boot_a", "vendor_boot_a", "init_boot_a", "dtbo_a", "logo", "_aml_dtb",
                "bootloader", "bootloader_a", "bootloader_up", "DDR", "DDR_ENC", "UBOOT", "UBOOT_ENC",
                "aml_sdc_burn", "factory", "param", "tee", "cri_data"
            ):
                exp_sha = it.get("sha256")
                if exp_sha:
                    act_sha = hashlib.sha256(src_path.read_bytes()).hexdigest()
                    if act_sha.lower() != exp_sha.lower():
                        raise RuntimeError(
                            f"IMMUTABLE PARTITION VIOLATION: {it['sub_type']} sha256 {act_sha} != stock {exp_sha}"
                        )
            sz = src_path.stat().st_size
            src_obj = src_path

        payloads[idx] = (cur_off, sz)
        placements.append((idx, cur_off, sz, src_obj))
        cur_off += sz

    total_size = cur_off

    # Build updated header buffer
    new_hdr = bytearray(orig_hdr)
    struct.pack_into("<Q", new_hdr, 0x0C, total_size)
    for idx, off, sz, _ in placements:
        b = 64 + idx * item_sz
        struct.pack_into("<QQ", new_hdr, b + 16, off, sz)  # offset_in_image at +16, size at +24

    if check_only:
        if new_hdr[4:] != orig_hdr[4:]:
            raise RuntimeError("Check-layout mismatch against original header bytes [4..hdr_total]")
        if total_size != hdr_info["declared_image_size"]:
            raise RuntimeError(f"Check-layout size mismatch: {total_size} != {hdr_info['declared_image_size']}")
        print(f"CHECK-LAYOUT PERFECT MATCH: total_size={total_size:,} bytes, header[4..{hdr_total}] identical!")
        return

    out_path = Path(out_img_path)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    tmp_path = out_path.with_name(out_path.name + ".tmp")
    crc = 0
    try:
        with open(tmp_path, "wb+") as out_f:
            out_f.write(b"\x00" * 4)
            out_f.write(new_hdr[4:])
            crc = zlib.crc32(new_hdr[4:], crc)
            pos = hdr_total

            for idx, off, sz, src_obj in placements:
                if src_obj is None:
                    continue  # Alias shares primary item bytes
                if off < pos:
                    raise RuntimeError(f"Item {idx} offset {off} < current pos {pos}")
                if off > pos:
                    pad = b"\x00" * (off - pos)
                    out_f.write(pad)
                    crc = zlib.crc32(pad, crc)
                    pos = off
                if isinstance(src_obj, (bytes, bytearray)):
                    out_f.write(src_obj)
                    crc = zlib.crc32(src_obj, crc)
                    pos += len(src_obj)
                else:
                    with open(src_obj, "rb") as sf:
                        while True:
                            chunk = sf.read(8 * 1024 * 1024)
                            if not chunk:
                                break
                            out_f.write(chunk)
                            crc = zlib.crc32(chunk, crc)
                            pos += len(chunk)

            if pos != total_size:
                raise RuntimeError(f"Written size mismatch: {pos} != {total_size}")
            final_crc = (crc & 0xFFFFFFFF) ^ 0xFFFFFFFF
            out_f.seek(0)
            out_f.write(struct.pack("<I", final_crc))

        verify_burn_img(tmp_path)
        tmp_path.replace(out_path)
    except Exception:
        if tmp_path.exists():
            tmp_path.unlink()
        raise

    print(f"Wrote {out_path} ({total_size:,} B = {total_size/(1024*1024):.2f} MiB), CRC32=0x{final_crc:08x}")


def verify_burn_img(img_path):
    p = Path(img_path)
    actual_sz = p.stat().st_size
    with open(p, "rb") as f:
        h = f.read(64)
        stored_crc, ver, magic, decl_sz, align, cnt = struct.unpack_from("<IIIQII", h, 0)
        if magic != 0x27B51956 or ver != 2 or decl_sz != actual_sz:
            raise RuntimeError(
                f"Invalid Burn 2 header: magic=0x{magic:08x} ver={ver} decl={decl_sz} actual={actual_sz}"
            )
        hdr_total = 64 + cnt * 576
        if hdr_total > actual_sz:
            raise RuntimeError(f"Burn 2 item table exceeds file size: {hdr_total} > {actual_sz}")
        f.seek(0x40)
        tbl = f.read(cnt * 576)

        items = {}
        verifies = {}
        uniq_spans = {}
        for i in range(cnt):
            b = i * 576
            _, _, _, off, sz = struct.unpack_from("<IIQQQ", tbl, b)
            mtype = tbl[b + 0x20 : b + 0x120].split(b"\x00", 1)[0].decode("ascii")
            stype = tbl[b + 0x120 : b + 0x220].split(b"\x00", 1)[0].decode("ascii")
            if off < hdr_total or off + sz > actual_sz:
                raise RuntimeError(f"Item {i} ({mtype}/{stype}) out of bounds: off={off} sz={sz} file={actual_sz}")
            if mtype != "VERIFY" and align > 0 and off % align != 0:
                raise RuntimeError(f"Item {i} ({mtype}/{stype}) offset 0x{off:x} not aligned to {align}")
            uniq_spans.setdefault((off, off + sz), []).append(f"{mtype}:{stype}")
            if mtype == "PARTITION":
                items[stype] = (off, sz)
            elif mtype == "VERIFY":
                f.seek(off)
                verifies[stype] = f.read(sz).decode("ascii").strip()

        # Check non-aliased spans do not partially overlap
        sorted_spans = sorted(uniq_spans.items())
        for (a_s, a_e), a_names in sorted_spans:
            for (b_s, b_e), b_names in sorted_spans:
                if b_s <= a_s:
                    continue
                if a_e > b_s:
                    raise RuntimeError(f"Overlapping Burn 2 items: {a_names} [{a_s}..{a_e}) and {b_names} [{b_s}..{b_e})")
                break

        if set(items.keys()) != set(verifies.keys()):
            raise RuntimeError(f"PARTITION/VERIFY key mismatch: parts={sorted(items)} verifies={sorted(verifies)}")

        # Verify all VERIFY SHA-1 checksums
        ok = 0
        for stype, vtxt in verifies.items():
            if not vtxt.startswith("sha1sum "):
                raise RuntimeError(f"Unexpected VERIFY format for {stype}: {vtxt!r}")
            expected_sha = vtxt.split()[1]
            poff, psz = items[stype]
            f.seek(poff)
            sha1 = hashlib.sha1()
            rem = psz
            while rem > 0:
                buf = f.read(min(8 * 1024 * 1024, rem))
                if not buf:
                    raise EOFError(f"Unexpected EOF hashing {stype}")
                sha1.update(buf)
                rem -= len(buf)
            got = sha1.hexdigest()
            if got != expected_sha:
                raise RuntimeError(f"SHA1 mismatch on {stype}: {got} != {expected_sha}")
            ok += 1

        # Verify full-file CRC32[4..EOF] ^ 0xFFFFFFFF
        f.seek(4)
        crc = 0
        while True:
            buf = f.read(8 * 1024 * 1024)
            if not buf:
                break
            crc = zlib.crc32(buf, crc)
        inv = (crc & 0xFFFFFFFF) ^ 0xFFFFFFFF
        if inv != stored_crc:
            raise RuntimeError(f"CRC32 mismatch: got 0x{inv:08x}, stored 0x{stored_crc:08x}")
        print(f"VERIFY PASS: {p.name} | size={actual_sz:,} | CRC32=0x{stored_crc:08x} | VERIFY SHA1 OK={ok}/{len(verifies)}")
        return {"size": actual_sz, "crc32": f"0x{stored_crc:08x}", "verify_ok": ok, "verify_total": len(verifies)}


if __name__ == "__main__":
    cfg.set_low_priority()
    orig = WORK / "orig" / cfg.ORIG_IMG_NAME
    hdr_j = WORK / "analysis" / "img_header.json"
    parts_d = WORK / "unpacked" / "img_parts"
    if "--check-layout" in sys.argv:
        pack_image(orig, hdr_j, parts_d, None, None, check_only=True)
    else:
        allow_stock = "--allow-stock-odm-ext" in sys.argv
        out = WORK / "output" / cfg.OUT_IMG_NAME
        super_p = WORK / "build" / "super.PARTITION"
        pack_image(orig, hdr_j, parts_d, super_p, out, check_only=False, allow_stock_odm_ext=allow_stock)
        verify_burn_img(out)
