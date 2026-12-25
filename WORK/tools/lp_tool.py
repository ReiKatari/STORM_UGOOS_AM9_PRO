#!/usr/bin/env python3
"""Pure-Python Android liblp (super partition) dumper, validator, and unpacker."""
import hashlib
import json
import os
import struct
import sys

LP_GEOMETRY_MAGIC = 0x616C4467
LP_HEADER_MAGIC = 0x414C5030
SECTOR_SIZE = 512


def _verify_geometry_block(geom_raw: bytes, label: str):
    if len(geom_raw) < 52:
        raise ValueError(f"{label}: truncated geometry block ({len(geom_raw)} B)")
    magic, struct_sz, geom_cksum, meta_max_sz, meta_slot_cnt, lblock_sz = struct.unpack_from(
        "<II32sIII", geom_raw, 0
    )
    if magic != LP_GEOMETRY_MAGIC:
        raise ValueError(f"{label}: invalid LP geometry magic: 0x{magic:08x}")
    if struct_sz < 52 or struct_sz > len(geom_raw):
        raise ValueError(f"{label}: invalid LP geometry struct_size: {struct_sz}")
    geom_zero = bytearray(geom_raw[:struct_sz])
    geom_zero[8:40] = b"\x00" * 32
    if hashlib.sha256(geom_zero).digest() != geom_cksum:
        raise ValueError(f"{label}: LP geometry SHA-256 checksum mismatch")
    return meta_max_sz, meta_slot_cnt, lblock_sz


def _parse_slot_metadata(f, meta_off: int, meta_max_sz: int, label: str):
    f.seek(meta_off)
    hdr_peek = f.read(256)
    if len(hdr_peek) < 128:
        raise ValueError(f"{label}: truncated LP header")
    (
        h_magic,
        maj_v,
        min_v,
        hdr_sz,
        hdr_cksum,
        tbl_sz,
        tbl_cksum,
    ) = struct.unpack_from("<IHHI32sI32s", hdr_peek, 0)
    if h_magic != LP_HEADER_MAGIC:
        raise ValueError(f"{label}: invalid LP header magic: 0x{h_magic:08x}")
    if hdr_sz < 128 or hdr_sz + tbl_sz > meta_max_sz:
        raise ValueError(f"{label}: LP metadata bounds error hdr={hdr_sz} tbl={tbl_sz} max={meta_max_sz}")

    f.seek(meta_off)
    hdr_raw = f.read(hdr_sz)
    hdr_zero = bytearray(hdr_raw)
    hdr_zero[12:44] = b"\x00" * 32
    if hashlib.sha256(hdr_zero).digest() != hdr_cksum:
        raise ValueError(f"{label}: LP header SHA-256 checksum mismatch")

    f.seek(meta_off + hdr_sz)
    tbl_raw = f.read(tbl_sz)
    if len(tbl_raw) != tbl_sz:
        raise ValueError(f"{label}: truncated LP tables")
    if hashlib.sha256(tbl_raw).digest() != tbl_cksum:
        raise ValueError(f"{label}: LP tables SHA-256 checksum mismatch")
    return maj_v, min_v, hdr_sz, tbl_sz, hdr_raw, tbl_raw


def parse_super(img_path, verify_all_slots=True):
    file_size = os.path.getsize(img_path)
    with open(img_path, "rb") as f:
        f.seek(4096)
        geom_pri = f.read(4096)
        meta_max_sz, meta_slot_cnt, lblock_sz = _verify_geometry_block(geom_pri, "primary_geometry")

        f.seek(8192)
        geom_bak = f.read(4096)
        _verify_geometry_block(geom_bak, "backup_geometry")
        if geom_pri != geom_bak:
            raise ValueError("Backup LP geometry does not match primary geometry")

        meta_base = 4096 + 2 * 4096  # primary slot 0 at 0x3000
        maj_v, min_v, hdr_sz, tbl_sz, hdr_raw, tbl_raw = _parse_slot_metadata(
            f, meta_base, meta_max_sz, "slot_0"
        )

        if verify_all_slots:
            for slot in range(1, meta_slot_cnt * 2):
                s_off = meta_base + slot * meta_max_sz
                _parse_slot_metadata(f, s_off, meta_max_sz, f"slot_{slot}")

        # 4 descriptors starting at offset 80 (4+2+2+4+32+4+32 = 80)
        descs = []
        for i in range(4):
            off, cnt, esz = struct.unpack_from("<III", hdr_raw, 80 + i * 12)
            if off + cnt * esz > tbl_sz:
                raise ValueError(f"LP table {i} out of bounds: off={off} cnt={cnt} esz={esz} tbl={tbl_sz}")
            descs.append((off, cnt, esz))
        hdr_flags = struct.unpack_from("<I", hdr_raw, 128)[0] if hdr_sz >= 132 else 0

        def read_table(idx, fmt):
            off, cnt, esz = descs[idx]
            rows = []
            for i in range(cnt):
                base = off + i * esz
                rows.append(struct.unpack_from(fmt, tbl_raw, base))
            return rows

        parts_raw = read_table(0, "<36sIIII")
        extents_raw = read_table(1, "<QIQI")
        groups_raw = read_table(2, "<36sIQ")
        bdevs_raw = read_table(3, "<QIIQ36sI")

        groups = [
            {
                "index": idx,
                "name": g[0].split(b"\x00", 1)[0].decode("ascii", "replace"),
                "flags": g[1],
                "maximum_size": g[2],
            }
            for idx, g in enumerate(groups_raw)
        ]

        block_devices = [
            {
                "index": idx,
                "first_logical_sector": b[0],
                "alignment": b[1],
                "alignment_offset": b[2],
                "size": b[3],
                "partition_name": b[4].split(b"\x00", 1)[0].decode("ascii", "replace"),
                "flags": b[5],
            }
            for idx, b in enumerate(bdevs_raw)
        ]

        extents = [
            {
                "index": idx,
                "num_sectors": e[0],
                "target_type": "LINEAR" if e[1] == 0 else ("ZERO" if e[1] == 1 else f"UNKNOWN({e[1]})"),
                "target_type_id": e[1],
                "target_data": e[2],
                "target_source": e[3],
            }
            for idx, e in enumerate(extents_raw)
        ]

        partitions = []
        linear_spans = []
        for idx, p in enumerate(parts_raw):
            name = p[0].split(b"\x00", 1)[0].decode("ascii", "replace")
            attrs, first_ext, num_ext, grp_idx = p[1], p[2], p[3], p[4]
            if first_ext + num_ext > len(extents):
                raise ValueError(
                    f"Partition {name} extent range [{first_ext}..{first_ext + num_ext}) exceeds table size {len(extents)}"
                )
            p_exts = extents[first_ext : first_ext + num_ext]
            total_bytes = sum(e["num_sectors"] * SECTOR_SIZE for e in p_exts)
            for e in p_exts:
                if e["target_type"] == "LINEAR":
                    bdev = block_devices[e["target_source"]]
                    start_s = e["target_data"]
                    end_s = start_s + e["num_sectors"]
                    if start_s < bdev["first_logical_sector"]:
                        raise ValueError(f"Partition {name} extent starts before first_logical_sector: {start_s}")
                    if end_s * SECTOR_SIZE > bdev["size"] or end_s * SECTOR_SIZE > file_size:
                        raise ValueError(f"Partition {name} extent end {end_s * SECTOR_SIZE} exceeds super size")
                    linear_spans.append((start_s, end_s, name))
            partitions.append(
                {
                    "index": idx,
                    "name": name,
                    "attributes": attrs,
                    "readonly": bool(attrs & 1),
                    "slot_suffixed": bool(attrs & 2),
                    "first_extent_index": first_ext,
                    "num_extents": num_ext,
                    "group_index": grp_idx,
                    "group_name": groups[grp_idx]["name"] if grp_idx < len(groups) else str(grp_idx),
                    "size_bytes": total_bytes,
                    "extents": p_exts,
                }
            )

        linear_spans.sort()
        for a, b in zip(linear_spans, linear_spans[1:]):
            if a[1] > b[0]:
                raise ValueError(f"Overlapping LP extents: {a[2]} [{a[0]}..{a[1]}) overlaps {b[2]} [{b[0]}..{b[1]})")

        return {
            "geometry": {
                "metadata_max_size": meta_max_sz,
                "metadata_slot_count": meta_slot_cnt,
                "logical_block_size": lblock_sz,
            },
            "header": {
                "major_version": maj_v,
                "minor_version": min_v,
                "header_size": hdr_sz,
                "tables_size": tbl_sz,
                "flags": hdr_flags,
            },
            "block_devices": block_devices,
            "groups": groups,
            "partitions": partitions,
        }


def format_dump(meta):
    lines = []
    g = meta["geometry"]
    h = meta["header"]
    lines.append(f"Metadata version: {h['major_version']}.{h['minor_version']}")
    lines.append(f"Metadata size: {h['header_size'] + h['tables_size']} bytes (hdr={h['header_size']}, tbl={h['tables_size']})")
    lines.append(f"Metadata max size: {g['metadata_max_size']} bytes")
    lines.append(f"Metadata slot count: {g['metadata_slot_count']}")
    lines.append(f"Logical block size: {g['logical_block_size']} bytes")
    lines.append(f"Header flags: 0x{h['flags']:x}")
    lines.append("\nBlock device table:")
    for bd in meta["block_devices"]:
        lines.append(
            f"  [{bd['index']}] {bd['partition_name']}: size={bd['size']} bytes ({bd['size']/(1024**2):.2f} MiB), "
            f"first_sector={bd['first_logical_sector']}, align={bd['alignment']}, align_off={bd['alignment_offset']}, flags=0x{bd['flags']:x}"
        )
    lines.append("\nGroup table:")
    for grp in meta["groups"]:
        lines.append(
            f"  [{grp['index']}] {grp['name']}: max_size={grp['maximum_size']} bytes ({grp['maximum_size']/(1024**2):.2f} MiB), flags=0x{grp['flags']:x}"
        )
    lines.append("\nPartition table:")
    for p in meta["partitions"]:
        lines.append(
            f"  {p['name']:<20s} group={p['group_name']:<22s} size={p['size_bytes']:>11d} ({p['size_bytes']/(1024**2):8.2f} MiB) "
            f"attrs=0x{p['attributes']:x} ro={p['readonly']} extents={p['num_extents']}"
        )
        for e in p["extents"]:
            if e["target_type"] == "LINEAR":
                lines.append(
                    f"      extent: LINEAR sectors={e['num_sectors']} ({e['num_sectors']*512} B) @ super_sector={e['target_data']} (off=0x{e['target_data']*512:x})"
                )
            else:
                lines.append(f"      extent: {e['target_type']} sectors={e['num_sectors']}")
    return "\n".join(lines) + "\n"


def unpack_super(img_path, out_dir):
    meta = parse_super(img_path)
    os.makedirs(out_dir, exist_ok=True)
    chunk_sz = 8 * 1024 * 1024
    zero_buf = b"\x00" * chunk_sz
    extracted = []
    with open(img_path, "rb") as src:
        for p in meta["partitions"]:
            out_path = os.path.join(out_dir, f"{p['name']}.img")
            if p["num_extents"] == 0 or p["size_bytes"] == 0:
                open(out_path, "wb").close()
                extracted.append((p["name"], 0))
                continue
            with open(out_path, "wb") as dst:
                for ext in p["extents"]:
                    remaining = ext["num_sectors"] * SECTOR_SIZE
                    if ext["target_type"] == "LINEAR":
                        src.seek(ext["target_data"] * SECTOR_SIZE)
                        while remaining > 0:
                            buf = src.read(min(chunk_sz, remaining))
                            if not buf:
                                raise EOFError(f"Unexpected EOF unpacking {p['name']}")
                            dst.write(buf)
                            remaining -= len(buf)
                    elif ext["target_type"] == "ZERO":
                        while remaining > 0:
                            w = min(chunk_sz, remaining)
                            dst.write(zero_buf[:w])
                            remaining -= w
                    else:
                        raise ValueError(f"Unsupported extent type {ext['target_type']}")
            extracted.append((p["name"], p["size_bytes"]))
    return meta, extracted


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("Usage: lp_tool.py dump <super.raw.img> [json_out] | unpack <super.raw.img> <out_dir>")
        raise SystemExit(2)
    cmd = sys.argv[1]
    img = sys.argv[2]
    if cmd == "dump":
        meta = parse_super(img)
        print(format_dump(meta), end="")
        if len(sys.argv) >= 4:
            with open(sys.argv[3], "w", encoding="utf-8") as jf:
                json.dump(meta, jf, indent=2)
    elif cmd == "unpack":
        out_dir = sys.argv[3]
        meta, extracted = unpack_super(img, out_dir)
        for n, sz in extracted:
            print(f"Unpacked {n}.img ({sz} bytes)")
    else:
        raise SystemExit(f"Unknown cmd: {cmd}")
