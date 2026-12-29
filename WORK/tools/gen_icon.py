#!/usr/bin/env python3
"""Sync and validate the 1024x1024 STORM UGOOS AM9 PRO brand icon from the reference-locked
Nano Banana master render WORK/build/art/icon_master.png (zero procedural SVG/PIL synthesis)."""
import shutil
from pathlib import Path
import numpy as np
from PIL import Image

WORK = Path(__file__).resolve().parent.parent
ROOT = WORK.parent
MASTER_ICON = WORK / "build" / "art" / "icon_master.png"
OUT_ICON = ROOT / "docs" / "images" / "icon.png"


def main():
    if not MASTER_ICON.is_file():
        raise FileNotFoundError(
            f"Missing Nano Banana icon master: {MASTER_ICON}. "
            "Procedural SVG/PIL icon synthesis is forbidden (K55)."
        )
    im = Image.open(MASTER_ICON).convert("RGBA")
    if im.size != (1024, 1024):
        im = im.resize((1024, 1024), Image.Resampling.LANCZOS)
    arr = np.array(im, dtype=np.uint8)
    # Enforce K59 zero RGB bleed on transparent pixels
    arr[arr[..., 3] == 0, :3] = 0
    OUT_ICON.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(arr, mode="RGBA").save(OUT_ICON, format="PNG", optimize=True)
    bleed = int(np.sum((arr[..., 3] == 0) & (arr[..., :3].max(axis=2) > 20)))
    assert bleed == 0, f"K59 alpha RGB bleed detected: {bleed} pixels"
    print(f"OK: synced Nano Banana icon -> {OUT_ICON} ({OUT_ICON.stat().st_size:,} B, K59_bleed=0)")


if __name__ == "__main__":
    main()
