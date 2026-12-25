#!/usr/bin/env python3
"""Inspect EROFS dir layouts, shared/inline xattrs, and verify fsck.erofs --xattrs on system_a."""
from collections import deque
import os
import struct
import subprocess


def read_sb(f):
    f.seek(1024)
    sb = f.read(128)
    (
        magic, csum, feat_compat, blkszbits, sb_extslots, root_nid,
        inos, btime, btime_ns, blocks, meta_blkaddr, xattr_blkaddr,
    ) = struct.unpack_from("<III BB H Q Q I I I I", sb, 0)
    if magic != 0xE0F5E1E2:
        raise RuntimeError(f"Invalid EROFS superblock magic: 0x{magic:08x}")
    uuid = sb[48:64]
    vol = sb[64:80].split(b"\x00", 1)[0].decode("ascii", "replace")
    (
        feat_incompat, avail_alg, extra_devs, devt_off,
        dirblkbits, xattr_pref_cnt, xattr_pref_start,
    ) = struct.unpack_from("<I H H H B B I", sb, 80)
    return {
        "blksz": 1 << blkszbits,
        "root_nid": root_nid,
        "inos": inos,
        "blocks": blocks,
        "meta_blkaddr": meta_blkaddr,
        "xattr_blkaddr": xattr_blkaddr,
        "uuid": uuid,
        "vol": vol,
        "feat_incompat": feat_incompat,
        "xattr_pref_cnt": xattr_pref_cnt,
        "xattr_pref_start": xattr_pref_start,
    }


PREFIXES = {
    1: "user.",
    2: "system.posix_acl_access",
    3: "system.posix_acl_default",
    4: "trusted.",
    5: "lustre.",
    6: "security.",
}


def parse_xattr_entry(buf, off):
    e_name_len, e_name_index, e_value_size = struct.unpack_from("<BBH", buf, off)
    name_bytes = buf[off + 4 : off + 4 + e_name_len]
    val_bytes = buf[off + 4 + e_name_len : off + 4 + e_name_len + e_value_size]
    if e_name_index & 0x80:
        pref = f"long_{e_name_index & 0x7f}."
    else:
        pref = PREFIXES.get(e_name_index, f"idx{e_name_index}.")
    full_name = pref + name_bytes.decode("utf-8", "replace")
    adv = ((4 + e_name_len + e_value_size) + 3) & ~3
    return full_name, val_bytes, off + adv


def walk_img(img_path):
    with open(img_path, "rb") as f:
        sb = read_sb(f)
        blksz = sb["blksz"]
        meta_off = sb["meta_blkaddr"] * blksz
        xattr_off = sb["xattr_blkaddr"] * blksz

        def read_shared_xattr(sid):
            off = xattr_off + sid * 4
            f.seek(off)
            hdr = f.read(4)
            if len(hdr) < 4:
                raise RuntimeError(f"Truncated shared xattr header at sid={sid}")
            e_name_len, _, e_value_size = struct.unpack_from("<BBH", hdr, 0)
            body = f.read(e_name_len + e_value_size)
            if len(body) < e_name_len + e_value_size:
                raise RuntimeError(f"Truncated shared xattr body at sid={sid}")
            k, v, _ = parse_xattr_entry(hdr + body, 0)
            return k, v

        def read_inode(nid):
            off = meta_off + nid * 32
            f.seek(off)
            fmt = struct.unpack_from("<H", f.read(2), 0)[0]
            f.seek(off)
            is_ext = (fmt & 1) != 0
            layout = (fmt >> 1) & 7
            isz = 64 if is_ext else 32
            raw = f.read(isz)
            if is_ext:
                # struct erofs_inode_extended (64 B):
                # u16 i_format, i_xattr_icount, i_mode, i_reserved;
                # u64 i_size; u32 i_u, i_ino, i_uid, i_gid; u64 i_mtime; u32 i_mtime_nsec, i_nlink;
                (
                    i_format, i_xattr_icount, i_mode, _, i_size, raw_u,
                    i_ino, i_uid, i_gid, _, _, i_nlink,
                ) = struct.unpack_from("<HHHHQIIIIQII", raw, 0)
            else:
                # struct erofs_inode_compact (32 B):
                # u16 i_format, i_xattr_icount, i_mode, i_nlink;
                # u32 i_size, i_reserved, i_u, i_ino; u16 i_uid, i_gid; u32 i_reserved2;
                (
                    i_format, i_xattr_icount, i_mode, i_nlink, i_size, _,
                    raw_u, i_ino, i_uid, i_gid, _,
                ) = struct.unpack_from("<HHHHIIIIHHI", raw, 0)
            xattr_sz = 0
            xattrs = {}
            if i_xattr_icount > 0:
                xattr_sz = 12 + (i_xattr_icount - 1) * 4
                f.seek(off + isz)
                xbuf = f.read(xattr_sz)
                _, h_shared_cnt = struct.unpack_from("<IB", xbuf, 0)
                pos = 12
                for _ in range(h_shared_cnt):
                    sid = struct.unpack_from("<I", xbuf, pos)[0]
                    pos += 4
                    k, v = read_shared_xattr(sid)
                    xattrs[k] = v
                while pos < len(xbuf):
                    k, v, pos = parse_xattr_entry(xbuf, pos)
                    xattrs[k] = v
            data_off = off + isz + xattr_sz
            return {
                "nid": nid,
                "is_ext": is_ext,
                "layout": layout,
                "mode": i_mode,
                "size": i_size,
                "raw_u": raw_u,
                "uid": i_uid,
                "gid": i_gid,
                "xattrs": xattrs,
                "data_off": data_off,
            }

        def read_dir(inode):
            if inode["layout"] not in (0, 2):
                raise RuntimeError(f"Unsupported compressed dir layout={inode['layout']}")
            sz = inode["size"]
            blocks = []
            if inode["layout"] == 0:
                start = inode["raw_u"] * blksz
                nblk = (sz + blksz - 1) // blksz
                for b in range(nblk):
                    f.seek(start + b * blksz)
                    chunk = min(blksz, sz - b * blksz)
                    blocks.append(f.read(chunk))
            else:
                nfull = sz // blksz
                tail = sz % blksz
                if nfull > 0:
                    start = inode["raw_u"] * blksz
                    for b in range(nfull):
                        f.seek(start + b * blksz)
                        blocks.append(f.read(blksz))
                if tail > 0:
                    f.seek(inode["data_off"])
                    blocks.append(f.read(tail))
            entries = []
            for blk in blocks:
                if len(blk) < 12:
                    continue
                first_nid, first_no, ft0, _ = struct.unpack_from("<QHBB", blk, 0)
                cnt = first_no // 12
                for i in range(cnt):
                    dnid, no, ft, _ = struct.unpack_from("<QHBB", blk, i * 12)
                    end = struct.unpack_from("<H", blk, (i + 1) * 12 + 8)[0] if i + 1 < cnt else len(blk)
                    nm = blk[no:end].split(b"\x00", 1)[0].decode("utf-8", "replace")
                    if nm not in (".", ".."):
                        entries.append((nm, dnid, ft))
            return entries

        visited = {}
        layouts = {}
        caps = []
        q = deque([("", sb["root_nid"])])
        seen_dirs = set()
        while q:
            path, nid = q.popleft()
            info = read_inode(nid)
            layouts[info["layout"]] = layouts.get(info["layout"], 0) + 1
            visited[path or "/"] = info
            if "security.capability" in info["xattrs"]:
                caps.append((path, info["xattrs"].get("security.capability"), info["xattrs"].get("security.selinux")))
            ft = (info["mode"] >> 12) & 0xF
            if ft == 4 and nid not in seen_dirs:
                seen_dirs.add(nid)
                for nm, cnid, cft in read_dir(info):
                    cp = f"{path}/{nm}" if path else f"/{nm}"
                    q.append((cp, cnid))
        return sb, visited, layouts, caps


if __name__ == "__main__":
    import io
    import tarfile
    import tempfile

    for part in ["product_a", "system_ext_a", "vendor_a", "system_a"]:
        p = f"/work/unpacked/super_raw/parts/{part}.img"
        sb, vis, lay, caps = walk_img(p)
        print(f"{part}: vol='{sb['vol']}' uuid={sb['uuid'].hex()} inodes={len(vis)} layouts={lay} caps={len(caps)}")
        for c in caps[:4]:
            print("  cap:", c[0], "cap_hex=", c[1].hex(), "selinux=", c[2])
        for sp in ["/etc/build.prop", "/system/bin/app_process64", "/system/etc/init", "/overlay/SystemUIOverlay.apk", "/bin/sh", "/system/bin/sh"]:
            if sp in vis:
                x = vis[sp]
                print(f"  sample {sp}: uid={x['uid']} gid={x['gid']} mode={oct(x['mode'])} xattrs={x['xattrs']}")
    with tempfile.TemporaryDirectory() as td:
        tp = os.path.join(td, "t.tar")
        ip = os.path.join(td, "t.erofs")
        with tarfile.open(tp, "w", format=tarfile.PAX_FORMAT) as tf:
            for nm, val in [("no_nul.txt", "u:object_r:system_file:s0"), ("with_nul.txt", "u:object_r:system_file:s0\x00")]:
                fi = tarfile.TarInfo(nm)
                fi.size = 1
                fi.mode = 0o644
                fi.pax_headers = {"SCHILY.xattr.security.selinux": val}
                tf.addfile(fi, io.BytesIO(b"a"))
        subprocess.run(["/usr/local/bin/mkfs.erofs", "--tar=f", "-T", "1230768000", "--all-time", ip, tp], check=True, capture_output=True)
        _, vis2, _, _ = walk_img(ip)
        for k in ["/no_nul.txt", "/with_nul.txt"]:
            print("PAX_TEST", k, "->", vis2[k]["xattrs"])
