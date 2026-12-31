#!/usr/bin/env python3
"""Sync and validate all STORM UGOOS AM9 PRO & STORM TV Keyboard pbr_miniature_3d (Var 3)
app and repository icons from Nano Banana master renders (K55 / K59 zero bleed)."""
from pathlib import Path
import numpy as np
from PIL import Image

WORK = Path(__file__).resolve().parent.parent
ROOT = WORK.parent

UPDATER_MASTER = WORK / "build" / "art" / "icon_master.png"
KEYBOARD_MASTER = WORK / "build" / "art" / "keyboard_icon_master.png"

DENSITIES = {
    "mdpi": 48,
    "hdpi": 72,
    "xhdpi": 96,
    "xxhdpi": 144,
    "xxxhdpi": 192,
}


def save_clean_png(im: Image.Image, out_path: Path, size: int) -> None:
    resized = im.resize((size, size), Image.Resampling.LANCZOS) if im.size != (size, size) else im
    arr = np.array(resized.convert("RGBA"), dtype=np.uint8)
    # Enforce K59 zero RGB bleed on transparent pixels
    arr[arr[..., 3] == 0, :3] = 0
    out_path.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(arr, mode="RGBA").save(out_path, format="PNG", optimize=True)
    bleed = int(np.sum((arr[..., 3] == 0) & (arr[..., :3].max(axis=2) > 20)))
    assert bleed == 0, f"K59 alpha RGB bleed detected in {out_path}: {bleed} pixels"


def main() -> None:
    for master in (UPDATER_MASTER, KEYBOARD_MASTER):
        if not master.is_file():
            raise FileNotFoundError(
                f"Missing Nano Banana icon master: {master}. "
                "Procedural SVG/PIL icon synthesis is forbidden (K55)."
            )

    upd_im = Image.open(UPDATER_MASTER).convert("RGBA")
    kbd_im = Image.open(KEYBOARD_MASTER).convert("RGBA")

    targets = [
        (upd_im, ROOT / "docs" / "images" / "icon.png", 1024),
        (upd_im, ROOT / "assets" / "icon.png", 1024),
        (upd_im, ROOT / "assets" / "icon_128.png", 128),
    ]
    for dens, px in DENSITIES.items():
        targets.append((upd_im, WORK / "atvupdater_src" / "res" / f"mipmap-{dens}" / "ic_launcher.png", px))
        targets.append((kbd_im, WORK / "tvkeyboard_src" / "res" / f"mipmap-{dens}" / "ic_keyboard_app.png", px))

    for im, path, px in targets:
        save_clean_png(im, path, px)
        print(f"OK: {path.relative_to(ROOT)} ({px}x{px}, {path.stat().st_size:,} B, K59_bleed=0)")

    print(f"TOTAL_ICONS_SYNCED={len(targets)}")


if __name__ == "__main__":
    main()
