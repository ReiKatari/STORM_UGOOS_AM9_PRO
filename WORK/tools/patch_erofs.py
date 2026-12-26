#!/usr/bin/env python3
"""Patch erofs-utils 1.8.10 to decode Amlogic eamfc compression ID 14 as standard ZSTD."""
import os
import sys

src_dir = sys.argv[1]


def patch_file(rel_path, old, new):
    fp = os.path.join(src_dir, rel_path)
    txt = open(fp, "r", encoding="utf-8").read()
    assert old in txt, f"Hunk not found in {rel_path}:\n{old}"
    assert txt.count(old) == 1, f"Hunk matched multiple times in {rel_path}"
    open(fp, "w", encoding="utf-8").write(txt.replace(old, new, 1))
    print(f"Patched {rel_path} cleanly.")


# 1. Allow algorithm bit 14 (0x4000) in Z_EROFS_ALL_COMPR_ALGS
patch_file(
    "include/erofs_fs.h",
    "#define Z_EROFS_ALL_COMPR_ALGS\t\t((1 << Z_EROFS_COMPRESSION_MAX) - 1)",
    "#define Z_EROFS_ALL_COMPR_ALGS\t\t(((1 << Z_EROFS_COMPRESSION_MAX) - 1) | (1U << 14))",
)

# 2. When bit 14 (eamfc) is present in available_compr_algs, enable ZSTD bit too
patch_file(
    "lib/decompress.c",
    "\t\telse if (alg == Z_EROFS_COMPRESSION_DEFLATE)\n"
    "\t\t\tret = z_erofs_load_deflate_config(sbi, dsb, data, size);",
    "\t\telse if (alg == Z_EROFS_COMPRESSION_DEFLATE)\n"
    "\t\t\tret = z_erofs_load_deflate_config(sbi, dsb, data, size);\n"
    "\t\telse if (alg == 14)\n"
    "\t\t\tsbi->available_compr_algs |= (1U << Z_EROFS_COMPRESSION_ZSTD);",
)

# 3. Map inode map_header h_algorithmtype 14 -> Z_EROFS_COMPRESSION_ZSTD
patch_file(
    "lib/zmap.c",
    "\tvi->z_algorithmtype[0] = h->h_algorithmtype & 15;\n"
    "\tvi->z_algorithmtype[1] = h->h_algorithmtype >> 4;",
    "\tvi->z_algorithmtype[0] = h->h_algorithmtype & 15;\n"
    "\tvi->z_algorithmtype[1] = h->h_algorithmtype >> 4;\n"
    "\tif (vi->z_algorithmtype[0] == 14)\n"
    "\t\tvi->z_algorithmtype[0] = Z_EROFS_COMPRESSION_ZSTD;\n"
    "\tif (vi->z_algorithmtype[1] == 14)\n"
    "\t\tvi->z_algorithmtype[1] = Z_EROFS_COMPRESSION_ZSTD;",
)
