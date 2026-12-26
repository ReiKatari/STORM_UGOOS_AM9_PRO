#!/usr/bin/env python3
"""Pack dynamic partitions into Android liblp 10.2 super.raw.img matching Ugoos AM9 Pro geometry."""
import hashlib
import struct
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

SECTOR_SIZE = cfg.SECTOR_SIZE
SUPER_SIZE = cfg.SUPER_SIZE
GROUP_MAX_SIZE = cfg.GROUP_MAX_SIZE
META_MAX_SIZE = cfg.META_MAX_SIZE
META_SLOT_COUNT = cfg.META_SLOT_COUNT
LOGICAL_BLOCK_SIZE = cfg.LOGICAL_BLOCK_SIZE
ALIGN_BYTES = cfg.SUPER_ALIGN_BYTES
FIRST_SECTOR = cfg.SUPER_FIRST_SECTOR

PART_ORDER = [
    ("system_a", 1, 1), ("system_b", 1, 2),
    ("vendor_a", 1, 1), ("vendor_b", 1, 2),
    ("product_a", 1, 1), ("product_b", 1, 2),
    ("odm_a", 1, 1), ("odm_b", 1, 2),
    ("system_ext_a", 1, 1), ("system_ext_b", 1, 2),
    ("vendor_dlkm_a", 1, 1), ("vendor_dlkm_b", 1, 2),
    ("system_dlkm_a", 1, 1), ("system_dlkm_b", 1, 2),
    ("odm_dlkm_a", 1, 1), ("odm_dlkm_b", 1, 2),
]


def pack_name36(s: str) -> bytes:
    b = s.encode("ascii")
    if len(b) > 36:
        raise ValueError(f"Partition/group name exceeds 36 bytes: {s!r}")
    return b + b"\x00" * (36 - len(b))


def _emit_raw_file_chunks(sf, fpath, psz, max_chunk_blks=16384):
    """Stream an entire partition file as contiguous CHUNK_TYPE_RAW (0xCAC1) chunks."""
    if psz % LOGICAL_BLOCK_SIZE != 0:
        raise ValueError(f"{fpath} size {psz} not aligned to {LOGICAL_BLOCK_SIZE}")
    total_blks = psz // LOGICAL_BLOCK_SIZE
    chunks = 0
    with open(fpath, "rb") as src:
        rem_blks = total_blks
        while rem_blks > 0:
            take = min(rem_blks, max_chunk_blks)
            nbytes = take * LOGICAL_BLOCK_SIZE
            sf.write(struct.pack("<HHII", 0xCAC1, 0, take, 12 + nbytes))
            rem_bytes = nbytes
            while rem_bytes > 0:
                buf = src.read(min(8 * 1024 * 1024, rem_bytes))
                if not buf:
                    raise EOFError(f"Unexpected EOF reading {fpath}")
                sf.write(buf)
                rem_bytes -= len(buf)
            chunks += 1
            rem_blks -= take
    return chunks, total_blks


def build_super(img_map, out_raw_img, out_sparse_img=None):
    # Allocate extents with 1 MiB (2048 sector) alignment
    cur_sector = FIRST_SECTOR
    extents = []
    parts_meta = []
    payload_writes = []
    total_a_bytes = 0

    for name, attrs, grp_idx in PART_ORDER:
        if name.endswith("_a"):
            fpath = Path(img_map[name])
            if not fpath.is_file():
                raise FileNotFoundError(f"Missing partition image for {name}: {fpath}")
            sz = fpath.stat().st_size
            if sz % SECTOR_SIZE != 0 or sz % LOGICAL_BLOCK_SIZE != 0:
                raise RuntimeError(f"{name} size {sz} is not 4K/sector aligned")
            num_sectors = sz // SECTOR_SIZE
            first_ext = len(extents)
            extents.append((num_sectors, 0, cur_sector, 0))
            parts_meta.append((name, attrs, first_ext, 1, grp_idx))
            payload_writes.append((cur_sector * SECTOR_SIZE, fpath, sz, name))
            total_a_bytes += sz
            align_secs = ALIGN_BYTES // SECTOR_SIZE
            end_sec = cur_sector + num_sectors
            cur_sector = ((end_sec + align_secs - 1) // align_secs) * align_secs
        else:
            parts_meta.append((name, attrs, len(extents), 0, grp_idx))

    sizes_a = [psz for _, _, psz, _ in payload_writes]
    aligned_a = cfg.aligned_group_bytes(sizes_a)
    if total_a_bytes > GROUP_MAX_SIZE:
        raise RuntimeError(f"Group A overflow: {total_a_bytes} > {GROUP_MAX_SIZE}")
    if aligned_a > GROUP_MAX_SIZE:
        raise RuntimeError(f"Aligned Group A overflow: {aligned_a} > {GROUP_MAX_SIZE}")
    headroom_bytes = GROUP_MAX_SIZE - aligned_a
    if headroom_bytes < cfg.VAB_MIN_HEADROOM_BYTES:
        raise RuntimeError(
            f"Virtual A/B headroom too low: {headroom_bytes / (1024*1024):.2f} MiB "
            f"< {cfg.VAB_MIN_HEADROOM_BYTES / (1024*1024):.2f} MiB"
        )
    if cur_sector * SECTOR_SIZE > SUPER_SIZE:
        raise RuntimeError(f"Super overflow: {cur_sector * SECTOR_SIZE} > {SUPER_SIZE}")
    if FIRST_SECTOR * SECTOR_SIZE + aligned_a != cur_sector * SECTOR_SIZE:
        raise RuntimeError(
            f"Aligned layout drift: {FIRST_SECTOR * SECTOR_SIZE + aligned_a} != {cur_sector * SECTOR_SIZE}"
        )

    # Build tables: partitions, extents, groups, block_devices
    parts_buf = bytearray()
    for name, attrs, first_ext, num_ext, grp_idx in parts_meta:
        parts_buf += struct.pack("<36sIIII", pack_name36(name), attrs, first_ext, num_ext, grp_idx)

    extents_buf = bytearray()
    for num_sec, ttype, tdata, tsrc in extents:
        extents_buf += struct.pack("<QIQI", num_sec, ttype, tdata, tsrc)

    groups_meta = [
        ("default", 0, 0),
        ("amlogic_dynamic_partitions_a", 0, GROUP_MAX_SIZE),
        ("amlogic_dynamic_partitions_b", 0, GROUP_MAX_SIZE),
    ]
    groups_buf = bytearray()
    for gname, gflags, gmax in groups_meta:
        groups_buf += struct.pack("<36sIQ", pack_name36(gname), gflags, gmax)

    bdevs_buf = struct.pack("<QIIQ36sI", FIRST_SECTOR, ALIGN_BYTES, 0, SUPER_SIZE, pack_name36("super"), 0)

    tbl_raw = bytes(parts_buf + extents_buf + groups_buf + bdevs_buf)
    tbl_cksum = hashlib.sha256(tbl_raw).digest()

    off_parts = 0
    off_exts = off_parts + len(parts_buf)
    off_groups = off_exts + len(extents_buf)
    off_bdevs = off_groups + len(groups_buf)

    hdr = bytearray(256)
    struct.pack_into("<IHHI32sI32s", hdr, 0, 0x414C5030, 10, 2, 256, b"\x00" * 32, len(tbl_raw), tbl_cksum)
    struct.pack_into(
        "<12I", hdr, 80,
        off_parts, len(parts_meta), 52,
        off_exts, len(extents), 24,
        off_groups, len(groups_meta), 48,
        off_bdevs, 1, 64,
    )
    struct.pack_into("<I", hdr, 128, 1)  # Preserved flags=1 from stock header
    hdr[12:44] = hashlib.sha256(hdr).digest()

    geom = bytearray(4096)
    struct.pack_into("<II32sIII", geom, 0, 0x616C4467, 52, b"\x00" * 32, META_MAX_SIZE, META_SLOT_COUNT, LOGICAL_BLOCK_SIZE)
    geom[8:40] = hashlib.sha256(geom[:52]).digest()

    meta_blob = bytes(hdr) + tbl_raw
    if len(meta_blob) > META_MAX_SIZE:
        raise RuntimeError(f"LP metadata blob exceeds META_MAX_SIZE: {len(meta_blob)} > {META_MAX_SIZE}")

    meta_region_len = 2 * 4096 + META_SLOT_COUNT * 2 * META_MAX_SIZE
    if 4096 + meta_region_len > FIRST_SECTOR * SECTOR_SIZE:
        raise RuntimeError(f"LP metadata region overlaps FIRST_SECTOR payload: {4096 + meta_region_len}")

    out_path = Path(out_raw_img)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    with open(out_path, "wb") as f:
        f.truncate(SUPER_SIZE)
        f.seek(4096)
        f.write(geom)
        f.seek(8192)
        f.write(geom)
        for slot in range(META_SLOT_COUNT * 2):  # 3 primary + 3 backup slots
            f.seek(4096 + 2 * 4096 + slot * META_MAX_SIZE)
            f.write(meta_blob)
        for byte_off, ppath, psz, pname in payload_writes:
            f.seek(byte_off)
            with open(ppath, "rb") as src:
                while True:
                    buf = src.read(8 * 1024 * 1024)
                    if not buf:
                        break
                    f.write(buf)
            print(f"  Placed {pname:15s}: {psz / (1024*1024):8.2f} MiB @ off=0x{byte_off:x}")

    print(
        f"Packed {out_path} ({SUPER_SIZE/(1024*1024):.2f} MiB, "
        f"group_a used={total_a_bytes/(1024*1024):.2f}/{GROUP_MAX_SIZE/(1024*1024):.2f} MiB, "
        f"aligned_end={cur_sector * SECTOR_SIZE / (1024*1024):.2f} MiB)"
    )

    if out_sparse_img is not None:
        sparse_path = Path(out_sparse_img)
        sparse_path.parent.mkdir(parents=True, exist_ok=True)
        total_blks = SUPER_SIZE // LOGICAL_BLOCK_SIZE
        chunks_cnt = 0
        with open(sparse_path, "wb") as sf:
            sf.write(b"\x00" * 28)
            # blk 0: primary super block 0 (zero-filled)
            sf.write(struct.pack("<HHIII", 0xCAC2, 0, 1, 16, 0))
            chunks_cnt += 1
            cur_blk = 1

            # geom x2 + 6 padded metadata slots
            meta_region = bytearray(meta_region_len)
            meta_region[0:4096] = geom
            meta_region[4096:8192] = geom
            for slot in range(META_SLOT_COUNT * 2):
                s_off = 2 * 4096 + slot * META_MAX_SIZE
                meta_region[s_off : s_off + len(meta_blob)] = meta_blob
            if len(meta_region) % LOGICAL_BLOCK_SIZE != 0:
                raise RuntimeError(f"LP metadata region not block aligned: {len(meta_region)}")
            meta_blks = len(meta_region) // LOGICAL_BLOCK_SIZE
            sf.write(struct.pack("<HHII", 0xCAC1, 0, meta_blks, 12 + len(meta_region)))
            sf.write(meta_region)
            chunks_cnt += 1
            cur_blk += meta_blks

            for byte_off, ppath, psz, pname in payload_writes:
                if byte_off % LOGICAL_BLOCK_SIZE != 0:
                    raise RuntimeError(f"{pname} offset not 4K aligned: {byte_off}")
                target_blk = byte_off // LOGICAL_BLOCK_SIZE
                if target_blk < cur_blk:
                    raise RuntimeError(f"{pname} overlaps previous block {target_blk} < {cur_blk}")
                if target_blk > cur_blk:
                    gap = target_blk - cur_blk
                    sf.write(struct.pack("<HHII", 0xCAC3, 0, gap, 12))
                    chunks_cnt += 1
                    cur_blk = target_blk
                c_added, p_blks = _emit_raw_file_chunks(sf, ppath, psz)
                chunks_cnt += c_added
                cur_blk += p_blks

            if total_blks > cur_blk:
                sf.write(struct.pack("<HHII", 0xCAC3, 0, total_blks - cur_blk, 12))
                chunks_cnt += 1
                cur_blk = total_blks
            if cur_blk != total_blks:
                raise RuntimeError(f"Sparse block count mismatch: {cur_blk} != {total_blks}")

            sf.seek(0)
            sf.write(struct.pack("<IHHHHIIII", 0xED26FF3A, 1, 0, 28, 12, LOGICAL_BLOCK_SIZE, total_blks, chunks_cnt, 0))
        print(f"Packed sparse {sparse_path} ({sparse_path.stat().st_size:,} B, chunks={chunks_cnt}, blks={total_blks})")
        verify_sparse_matches_raw(sparse_path, out_path)


def verify_sparse_matches_raw(sparse_path: Path, raw_path: Path) -> None:
    """Verify sparse Android image expands block-for-block to super.raw.img."""
    with open(sparse_path, "rb") as sf, open(raw_path, "rb") as rf:
        hdr = sf.read(28)
        magic, maj, minv, fh_sz, ch_sz, blk_sz, total_blks, total_chunks, _ = struct.unpack("<IHHHHIIII", hdr)
        if magic != 0xED26FF3A or maj != 1 or fh_sz != 28 or ch_sz != 12 or blk_sz != LOGICAL_BLOCK_SIZE:
            raise RuntimeError(f"Invalid sparse header in {sparse_path}")
        if total_blks * blk_sz != raw_path.stat().st_size:
            raise RuntimeError(f"Sparse expanded size mismatch: {total_blks * blk_sz} != {raw_path.stat().st_size}")
        cur_blk = 0
        for ci in range(total_chunks):
            ctype, _res, cblks, ctot = struct.unpack("<HHII", sf.read(12))
            data_sz = ctot - 12
            if ctype == 0xCAC1:
                if data_sz != cblks * blk_sz:
                    raise RuntimeError(f"Sparse RAW chunk {ci} size mismatch")
                rf.seek(cur_blk * blk_sz)
                rem = data_sz
                while rem > 0:
                    take = min(4 * 1024 * 1024, rem)
                    if sf.read(take) != rf.read(take):
                        raise RuntimeError(f"Sparse RAW chunk {ci} data mismatch at blk {cur_blk}")
                    rem -= take
            elif ctype == 0xCAC2:
                fill = sf.read(4)
                rf.seek(cur_blk * blk_sz)
                expected = fill * (blk_sz // 4)
                for _ in range(cblks):
                    if rf.read(blk_sz) != expected:
                        raise RuntimeError(f"Sparse FILL chunk {ci} mismatch at blk {cur_blk}")
            elif ctype == 0xCAC3:
                if data_sz != 0:
                    raise RuntimeError(f"Sparse DONT_CARE chunk {ci} has payload")
            else:
                raise RuntimeError(f"Unsupported sparse chunk type 0x{ctype:x}")
            cur_blk += cblks
        if cur_blk != total_blks:
            raise RuntimeError(f"Sparse chunk block sum mismatch: {cur_blk} != {total_blks}")
    print(f"Sparse verify OK: {sparse_path.name} matches {raw_path.name} block-for-block ({total_chunks} chunks)")


if __name__ == "__main__":
    cfg.set_low_priority()
    work = cfg.WORK
    parts_orig = work / "unpacked" / "super_raw" / "parts"
    parts_new = work / "build" / "erofs"
    img_map = {}
    for p in cfg.REBUILT_PARTS:
        img_map[p] = str(parts_new / f"{p}.img")
    for p in cfg.STOCK_PARTS:
        img_map[p] = str(parts_orig / f"{p}.img")
    out_super = work / "build" / "super.raw.img"
    out_sparse = work / "build" / "super.PARTITION"
    build_super(img_map, out_super, out_sparse_img=out_sparse)

    import lp_tool
    parsed = lp_tool.parse_super(str(out_super), verify_all_slots=True)
    print(
        f"lp_tool verify OK: version={parsed['header']['major_version']}.{parsed['header']['minor_version']}, "
        f"parts={len(parsed['partitions'])}, all {parsed['geometry']['metadata_slot_count'] * 2} slots verified"
    )
