#!/usr/bin/env python3
"""Generate custom cinematic 1280x720 24fps STORM TV bootanimation.zip (ZIP_STORED)
strictly from the reference-locked Nano Banana master plate WORK/build/art/bootanim_logo_plate.png
(zero procedural TTF/PIL wordmark synthesis; compliant with STORM K55 / Team 125)."""
import io
import math
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image

WORK = Path(__file__).resolve().parent.parent
ROOT = WORK.parent
MASTER_PLATE = WORK / "build" / "art" / "bootanim_logo_plate.png"
OUT_ZIP = WORK / "build" / "bootanimation.zip"
DOCS_PREVIEW = ROOT / "docs" / "images" / "bootanimation.png"
PREVIEW_DIR = WORK / "build" / "tmp" / "bootanim_preview"

W, H, FPS = 1280, 720, 24
SCALE = W / 1280.0
P0_FRAMES = 30   # 1.25s intro
P1_FRAMES = 32   # 1.33s seamless loop (32 * 1280 * 720 * 4 = 112.50 MiB < 120 MiB)
P2_FRAMES = 12   # 0.50s clean fade-out

MAX_ZIP_BYTES = 8 * 1024 * 1024
MAX_LOOP_RAM_BYTES = 120 * 1024 * 1024


def ease_out_cubic(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 1.0 - (1.0 - t) ** 3


def ease_in_out_sine(t: float) -> float:
    t = max(0.0, min(1.0, t))
    return 0.5 - 0.5 * math.cos(math.pi * t)


def make_bayer_dither(w: int, h: int, size: int = 8) -> np.ndarray:
    """Deterministic, temporally static ordered Bayer matrix in (-0.5, +0.5)."""
    m = np.array([[0.0]], dtype=np.float32)
    while m.shape[0] < size:
        m = np.block([[4.0 * m, 4.0 * m + 2.0], [4.0 * m + 3.0, 4.0 * m + 1.0]])
    n2 = float(size * size)
    tile = (m + 0.5) / n2 - 0.5
    reps_y = (h + size - 1) // size
    reps_x = (w + size - 1) // size
    return np.tile(tile, (reps_y, reps_x))[:h, :w, None].astype(np.float32)


def make_radial_glow(w: int, h: int, cx: float, cy: float, rx: float, ry: float, color: tuple) -> np.ndarray:
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    dist2 = ((xx - cx) / rx) ** 2 + ((yy - cy) / ry) ** 2
    falloff = np.exp(-dist2 * 2.2)
    arr = np.zeros((h, w, 3), dtype=np.float32)
    arr[..., 0] = falloff * color[0]
    arr[..., 1] = falloff * color[1]
    arr[..., 2] = falloff * color[2]
    return arr


def make_edge_vignette(w: int, h: int) -> np.ndarray:
    """Smooth elliptical vignette fading all 4 screen borders to pure #000000."""
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    nx = (xx - (w - 1) * 0.5) / ((w - 1) * 0.5)
    ny = (yy - (h - 1) * 0.5) / ((h - 1) * 0.5)
    r = np.sqrt(nx * nx + ny * ny)
    t = np.clip((r - 0.65) / (0.98 - 0.65), 0.0, 1.0)
    mask = 1.0 - (t * t * (3.0 - 2.0 * t))
    return mask[..., None]


def load_master_plate_layers():
    """Load the reference-locked Nano Banana 1280x720 plate and extract geometry masks."""
    if not MASTER_PLATE.is_file():
        raise FileNotFoundError(
            f"Missing Nano Banana master plate: {MASTER_PLATE}. "
            "Procedural PIL/TTF logo synthesis is forbidden (K55)."
        )
    im = Image.open(MASTER_PLATE).convert("RGB")
    if im.size != (W, H):
        im = im.resize((W, H), Image.Resampling.LANCZOS)
    plate_rgb = np.array(im, dtype=np.float32)

    lum = plate_rgb.max(axis=2)
    ink_mask = lum > 28.0
    ys, xs = np.where(ink_mask)
    assert len(xs) > 0, "Master plate contains no visible pixels"
    word_bb = (int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max()))
    wx0, wy0, wx1, wy1 = word_bb

    # Locate the luminous horizon line y between the STORM wordmark and AM9 PRO subtitle
    band_y0 = int(round(H * 0.50))
    band_y1 = int(round(H * 0.66))
    row_energy = plate_rgb[band_y0:band_y1, wx0:wx1, :].mean(axis=(1, 2))
    bar_y = float(band_y0 + int(np.argmax(row_energy)))

    # Mask metallic STORM letters (bright neutral-white pixels above the horizon bar) for specular sheen
    yy_px, xx_px = np.mgrid[0:H, 0:W].astype(np.float32)
    is_neutral = (plate_rgb.max(axis=2) - plate_rgb.min(axis=2)) < 48.0
    metallic_mask = ((yy_px < (bar_y - 16.0)) & (lum > 110.0) & is_neutral).astype(np.float32)[..., None]

    # Diagonal sheen coordinate field along the hero wordmark width
    diag = (xx_px - wx0 + 0.42 * (yy_px - (wy0 + bar_y) * 0.5)) / max(1.0, float(wx1 - wx0))

    # Exclusion zone keeping bokeh particles cleanly outside the hero plate
    excl_rect = (
        max(0, wx0 - round(48 * SCALE)),
        max(0, wy0 - round(48 * SCALE)),
        min(W, wx1 + round(48 * SCALE)),
        min(H, wy1 + round(48 * SCALE)),
    )

    # Spatially-tuned Bayer dither amplitude (gentle on logo ink, smooth on dark obsidian glow)
    ink_f = np.clip((lum - 16.0) / 80.0, 0.0, 1.0)[..., None]
    dither_scale_map = (4.6 * (1.0 - ink_f) + 1.4 * ink_f).astype(np.float32)

    return {
        "plate_rgb": plate_rgb,
        "ink_bool": (lum > 36.0),
        "metallic_mask": metallic_mask,
        "diag": diag,
        "xx": xx_px,
        "yy": yy_px,
        "word_bb": word_bb,
        "bar_y": bar_y,
        "excl_rect": excl_rect,
        "dither_scale_map": dither_scale_map,
    }


def make_particles(excl_rect):
    """Seed volumetric bokeh particles strictly outside central Nano Banana plate exclusion zone."""
    rng = np.random.default_rng(2026)
    ex0, ey0, ex1, ey1 = excl_rect
    drift_x = 12.0 * SCALE
    drift_y = 8.0 * SCALE
    pts = []
    attempts = 0
    while len(pts) < 24 and attempts < 5000:
        attempts += 1
        rad = float(rng.uniform(3.0 * SCALE, 6.2 * SCALE))
        sigma = rad * math.sqrt(2.5)
        pad_x = drift_x + 2.8 * sigma
        pad_y = drift_y + 2.8 * sigma
        px0 = float(rng.uniform(95.0 * SCALE, W - 95.0 * SCALE))
        py0 = float(rng.uniform(70.0 * SCALE, H - 70.0 * SCALE))
        if (px0 + pad_x > ex0) and (px0 - pad_x < ex1) and (py0 + pad_y > ey0) and (py0 - pad_y < ey1):
            continue
        pts.append((
            px0,
            py0,
            rad,
            float(rng.uniform(0.0, 2.0 * math.pi)),
            (float(rng.uniform(24.0, 145.0)), float(rng.uniform(140.0, 240.0)), 255.0),
            float(rng.uniform(0.14, 0.36)),
        ))
    assert len(pts) == 24, f"Only placed {len(pts)} particles"
    return pts


def scale_float_rgb(arr: np.ndarray, scale: float) -> np.ndarray:
    """Scale an HxWx3 float32 image around canvas center using Pillow BILINEAR."""
    nw = max(2, int(round(W * scale)))
    nh = max(2, int(round(H * scale)))
    out = np.zeros((H, W, 3), dtype=np.float32)
    for c in range(3):
        im = Image.fromarray(arr[..., c].astype(np.float32), mode="F").resize((nw, nh), Image.Resampling.BILINEAR)
        scaled = np.array(im, dtype=np.float32)
        if nw >= W and nh >= H:
            dx0 = (nw - W) // 2
            dy0 = (nh - H) // 2
            out[..., c] = scaled[dy0:dy0 + H, dx0:dx0 + W]
        else:
            ox, oy = (W - nw) // 2, (H - nh) // 2
            out[oy:oy + nh, ox:ox + nw, c] = scaled
    return out


def render_canvas_float(
    layers,
    bg_base,
    vignette,
    particles,
    logo_scale,
    logo_op,
    sheen_pos,
    sheen_amp,
    comet_x,
    comet_amp,
    p_phase,
    master_fade,
) -> np.ndarray:
    """Composite ambient aura, bokeh particles, Nano Banana master plate, sheen, and horizon comet."""
    canvas = bg_base * (0.88 + 0.12 * math.sin(p_phase))

    xx, yy = layers["xx"], layers["yy"]
    for px0, py0, rad, ph, col, palpha in particles:
        px = px0 + (12.0 * SCALE) * math.sin(p_phase + ph)
        py = py0 + (8.0 * SCALE) * math.cos(p_phase + ph)
        amp = palpha * (0.55 + 0.45 * math.sin(p_phase + ph * 2.0))
        inv_denom = 1.0 / (rad * rad * 2.5)
        reach = int(math.ceil(rad * math.sqrt(2.5 * 14.0)))
        x0 = max(0, int(math.floor(px)) - reach)
        x1 = min(W, int(math.ceil(px)) + reach + 1)
        y0 = max(0, int(math.floor(py)) - reach)
        y1 = min(H, int(math.ceil(py)) + reach + 1)
        if x0 < x1 and y0 < y1:
            d2 = ((xx[y0:y1, x0:x1] - px) ** 2 + (yy[y0:y1, x0:x1] - py) ** 2) * inv_denom
            mask = np.exp(-np.minimum(d2, 20.0)) * amp
            canvas[y0:y1, x0:x1, 0] += mask * col[0]
            canvas[y0:y1, x0:x1, 1] += mask * col[1]
            canvas[y0:y1, x0:x1, 2] += mask * col[2]

    # Reference-locked Nano Banana hero plate (screen-blended cleanly onto dark obsidian aura)
    if logo_op > 0.004:
        plate = layers["plate_rgb"]
        if sheen_pos is not None and sheen_amp > 1e-3:
            sheen = np.exp(-(((layers["diag"] - sheen_pos) / 0.09) ** 2)) * sheen_amp
            plate = np.clip(plate + sheen[..., None] * layers["metallic_mask"], 0.0, 255.0)
        if abs(logo_scale - 1.0) > 1e-3:
            plate = scale_float_rgb(plate, logo_scale)
        p_scaled = plate * logo_op
        # Preserve authentic colors of the plate via screen blend over subtle obsidian background
        canvas = 255.0 - ((255.0 - canvas) * (255.0 - p_scaled) / 255.0)

    # Travelling plasma light comet gliding cleanly along the Nano Banana horizon bar
    if comet_x is not None and comet_amp > 1e-4 and logo_op > 0.25:
        bar_y = layers["bar_y"]
        wx0, _, wx1, _ = layers["word_bb"]
        half_w = (wx1 - wx0) * 0.50
        by0 = max(0, int(bar_y - 26.0 * SCALE))
        by1 = min(H, int(bar_y + 26.0 * SCALE) + 1)
        xx_b = xx[by0:by1, :]
        yy_b = yy[by0:by1, :]
        dx = np.abs(xx_b - W * 0.5)
        horiz_mask = np.clip((half_w - dx) / (36.0 * SCALE), 0.0, 1.0)
        cd2 = ((xx_b - comet_x) / (46.0 * SCALE)) ** 2 + ((yy_b - bar_y) / (4.5 * SCALE)) ** 2
        comet = np.exp(-np.minimum(cd2, 20.0)) * horiz_mask * comet_amp * logo_op
        canvas[by0:by1, :, 0] += comet * 170.0
        canvas[by0:by1, :, 1] += comet * 225.0
        canvas[by0:by1, :, 2] += comet * 255.0

    canvas *= (vignette * master_fade)
    return np.clip(canvas, 0.0, 255.0)


def extract_colors_from_pixels(pixels_nx3: np.ndarray, count: int) -> list:
    n = pixels_nx3.shape[0]
    if n == 0 or count <= 0:
        return []
    w = min(256, n)
    h = max(1, n // w)
    grid = pixels_nx3[:w * h].reshape(h, w, 3).astype(np.uint8)
    q = Image.fromarray(grid, mode="RGB").quantize(count, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
    raw = q.getpalette() or []
    n_col = min(count, len(raw) // 3)
    if n_col == 0:
        return []
    pal = np.array(raw[:n_col * 3], dtype=np.uint8).reshape(n_col, 3)
    return [tuple(int(v) for v in row) for row in pal]


def make_sorted_palette_image(raw_colors: list) -> Image.Image:
    seen = set()
    uniq = []
    for rgb in raw_colors:
        t = (int(rgb[0]), int(rgb[1]), int(rgb[2]))
        if t not in seen:
            seen.add(t)
            uniq.append(t)
    if (0, 0, 0) in uniq:
        uniq.remove((0, 0, 0))
    uniq = uniq[:255]
    while len(uniq) < 255:
        uniq.append((0, 0, 0))
    rest = sorted(uniq, key=lambda c: (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2], c[2], c[1], c[0]))
    final_pal = [(0, 0, 0)] + rest
    pal_im = Image.new("P", (1, 1))
    pal_im.putpalette([v for rgb in final_pal for v in rgb])
    return pal_im


def build_loop_palette(layers, bg_base, vignette, particles) -> Image.Image:
    """Build region-budgeted temporally fixed 256-color palette for settled/loop frames."""
    hero_samples = []
    bg_samples = []
    ink_bool = layers["ink_bool"]
    wx0, _, wx1, _ = layers["word_bb"]
    specs = [
        (0.0, None, 0.0, None, 0.0),
        (math.pi * 0.5, 0.35, 65.0, wx0 + (wx1 - wx0) * 0.35, 0.65),
        (math.pi, 0.78, 65.0, W * 0.50, 0.80),
        (math.pi * 1.5, None, 0.0, wx0 + (wx1 - wx0) * 0.72, 0.55),
    ]
    for ph, sp, sa, cx, ca in specs:
        f = render_canvas_float(
            layers, bg_base, vignette, particles,
            logo_scale=1.0, logo_op=1.0, sheen_pos=sp, sheen_amp=sa,
            comet_x=cx, comet_amp=ca, p_phase=ph, master_fade=1.0,
        )
        u8 = np.rint(f).astype(np.uint8)
        hero_samples.append(u8[ink_bool])
        bg_samples.append(u8[::4, ::4].reshape(-1, 3))

    colors = [(0, 0, 0)]
    colors += extract_colors_from_pixels(np.vstack(hero_samples), 156)
    colors += extract_colors_from_pixels(np.vstack(bg_samples), 110)
    return make_sorted_palette_image(colors)


def build_frame_palette(canvas_f32: np.ndarray, layers) -> Image.Image:
    u8 = np.rint(canvas_f32).astype(np.uint8)
    wx0, wy0, wx1, wy1 = layers["word_bb"]
    pad = round(24 * SCALE)
    hero = u8[max(0, wy0 - pad):min(H, wy1 + pad), max(0, wx0 - pad):min(W, wx1 + pad)]
    colors = [(0, 0, 0)]
    colors += extract_colors_from_pixels(hero.reshape(-1, 3), 132)
    colors += extract_colors_from_pixels(u8[::4, ::4].reshape(-1, 3), 130)
    return make_sorted_palette_image(colors)


def quantize_and_encode_png(
    canvas_f32: np.ndarray,
    dither_bayer: np.ndarray,
    dither_scale_map: np.ndarray,
    pal_im: Image.Image,
) -> tuple:
    dithered = np.rint(np.clip(canvas_f32 + dither_bayer * dither_scale_map, 0.0, 255.0))
    black_mask = np.all(canvas_f32 <= 0.15, axis=-1)
    u8 = np.clip(dithered, 0.0, 255.0).astype(np.uint8)
    u8[black_mask] = 0
    im_p = Image.fromarray(u8, mode="RGB").quantize(palette=pal_im, dither=Image.Dither.NONE)
    buf = io.BytesIO()
    im_p.save(buf, format="PNG", compress_level=6)
    rgb_final = np.array(im_p.convert("RGB"), dtype=np.uint8)
    return buf.getvalue(), im_p, rgb_final


def main():
    layers = load_master_plate_layers()
    particles = make_particles(layers["excl_rect"])
    vignette = make_edge_vignette(W, H)
    dither = make_bayer_dither(W, H, size=8)
    d_scale_loop = layers["dither_scale_map"]
    d_scale_fade = np.full((H, W, 1), 3.6, dtype=np.float32)

    # Restrained STORM HYPERION 2026 obsidian + subtle cyan/violet ambient backdrop
    bg_base = np.full((H, W, 3), np.array([1.5, 3.0, 8.0], dtype=np.float32))
    bg_base += make_radial_glow(W, H, W * 0.42, H * 0.46, 520.0 * SCALE, 280.0 * SCALE, (0.0, 38.0, 74.0))
    bg_base += make_radial_glow(W, H, W * 0.62, H * 0.52, 440.0 * SCALE, 260.0 * SCALE, (42.0, 16.0, 88.0))

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    for old_png in PREVIEW_DIR.glob("*.png"):
        old_png.unlink()
    OUT_ZIP.parent.mkdir(parents=True, exist_ok=True)

    wx0, _, wx1, _ = layers["word_bb"]
    comet_margin = 40.0 * SCALE
    pal_loop = build_loop_palette(layers, bg_base, vignette, particles)

    p0_last_rgb = None
    p1_frames_rgb = []
    p2_first_rgb = None
    p1_mid_idx = P1_FRAMES // 2

    with zipfile.ZipFile(OUT_ZIP, "w", compression=zipfile.ZIP_STORED) as zf:
        desc = f"{W} {H} {FPS}\nc 1 0 p0\np 0 0 p1\nc 1 0 p2\n"
        zf.writestr("desc.txt", desc.encode("ascii"))

        for i in range(P0_FRAMES):
            p_phase = 2.0 * math.pi * ((i - P0_FRAMES) / P1_FRAMES)
            t_bg = ease_out_cubic(i / 12.0)
            t_logo = ease_out_cubic((i - 3) / 18.0)
            if 12 <= i <= 25:
                u = (i - 12) / 13.0
                sheen_pos = -0.35 + 1.70 * ease_in_out_sine(u)
                sheen_amp = 65.0 * (math.sin(math.pi * u) ** 0.5)
            else:
                sheen_pos, sheen_amp = None, 0.0

            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=0.90 + 0.10 * t_logo,
                logo_op=t_logo,
                sheen_pos=sheen_pos,
                sheen_amp=sheen_amp,
                comet_x=None,
                comet_amp=0.0,
                p_phase=p_phase,
                master_fade=0.12 + 0.88 * t_bg,
            )
            if i >= 24:
                pal_cur, dmap_cur = pal_loop, d_scale_loop
            else:
                pal_cur, dmap_cur = build_frame_palette(cf, layers), d_scale_fade
            png_bytes, im_p, rgb_arr = quantize_and_encode_png(cf, dither, dmap_cur, pal_cur)
            zf.writestr(f"p0/{i:05d}.png", png_bytes)
            if i == P0_FRAMES - 1:
                p0_last_rgb = rgb_arr
                im_p.save(PREVIEW_DIR / f"p0_{i:03d}.png", format="PNG", compress_level=6)

        for i in range(P1_FRAMES):
            phase = 2.0 * math.pi * (i / P1_FRAMES)
            if 3 <= i <= 24:
                u = (i - 3) / 21.0
                sheen_pos = -0.35 + 1.70 * ease_in_out_sine(u)
                sheen_amp = 68.0 * (math.sin(math.pi * u) ** 0.5)
            else:
                sheen_pos, sheen_amp = None, 0.0
            comet_t = i / P1_FRAMES
            comet_x = (wx0 - comet_margin) + ((wx1 - wx0) + 2.0 * comet_margin) * comet_t
            comet_amp = (math.sin(math.pi * comet_t) ** 0.85) * 0.72

            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=1.0,
                logo_op=1.0,
                sheen_pos=sheen_pos,
                sheen_amp=sheen_amp,
                comet_x=comet_x,
                comet_amp=comet_amp,
                p_phase=phase,
                master_fade=1.0,
            )
            png_bytes, im_p, rgb_arr = quantize_and_encode_png(cf, dither, d_scale_loop, pal_loop)
            p1_frames_rgb.append(rgb_arr)
            zf.writestr(f"p1/{i:05d}.png", png_bytes)
            if i in (0, p1_mid_idx):
                im_p.save(PREVIEW_DIR / f"p1_{i:03d}.png", format="PNG", compress_level=6)
            if i == p1_mid_idx:
                im_p.convert("RGB").save(DOCS_PREVIEW, format="PNG", optimize=True)

        for i in range(P2_FRAMES):
            t = i / (P2_FRAMES - 1)
            fade = max(0.0, 1.0 - ease_in_out_sine(t))
            p_phase = 2.0 * math.pi * (i / P1_FRAMES)
            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=1.0 + 0.04 * ease_in_out_sine(t),
                logo_op=fade,
                sheen_pos=None,
                sheen_amp=0.0,
                comet_x=None,
                comet_amp=0.0,
                p_phase=p_phase,
                master_fade=fade,
            )
            if i == 0:
                pal_cur, dmap_cur = pal_loop, d_scale_loop
            else:
                pal_cur, dmap_cur = build_frame_palette(cf, layers), d_scale_fade
            png_bytes, im_p, rgb_arr = quantize_and_encode_png(cf, dither, dmap_cur, pal_cur)
            if i == 0:
                p2_first_rgb = rgb_arr
            zf.writestr(f"p2/{i:05d}.png", png_bytes)

    def frame_diff_stats(a: np.ndarray, b: np.ndarray):
        d = np.abs(a.astype(np.int16) - b.astype(np.int16))
        return int(d.max()), float(d.mean())

    seam_p0_p1_max, _ = frame_diff_stats(p0_last_rgb, p1_frames_rgb[0])
    seam_p1_wrap_max, _ = frame_diff_stats(p1_frames_rgb[-1], p1_frames_rgb[0])
    seam_p1_p2_max, _ = frame_diff_stats(p1_frames_rgb[0], p2_first_rgb)
    assert seam_p1_p2_max == 0, f"p2/00000 differs from p1/00000 by {seam_p1_p2_max}"

    zip_bytes = OUT_ZIP.stat().st_size
    loop_ram_bytes = P1_FRAMES * W * H * 4
    assert zip_bytes <= MAX_ZIP_BYTES, f"ZIP too large: {zip_bytes} > {MAX_ZIP_BYTES}"
    assert loop_ram_bytes <= MAX_LOOP_RAM_BYTES, f"Loop RAM too large: {loop_ram_bytes}"

    with zipfile.ZipFile(OUT_ZIP, "r") as zf:
        infos = zf.infolist()
        assert all(inf.compress_type == zipfile.ZIP_STORED for inf in infos), "All entries must be ZIP_STORED"
        assert zf.read("desc.txt").decode("ascii") == f"{W} {H} {FPS}\nc 1 0 p0\np 0 0 p1\nc 1 0 p2\n"
        assert len(infos) - 1 == P0_FRAMES + P1_FRAMES + P2_FRAMES
        sample = Image.open(io.BytesIO(zf.read(f"p1/{p1_mid_idx:05d}.png"))).convert("RGB")
        assert sample.size == (W, H)
        for pt in [(0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1)]:
            assert sample.getpixel(pt) == (0, 0, 0), f"Border pixel {pt} not black: {sample.getpixel(pt)}"

    print(f"ZIP: {OUT_ZIP} = {zip_bytes:,} B ({zip_bytes / (1024 * 1024):.2f} MiB)")
    print(f"DOCS_PREVIEW: {DOCS_PREVIEW} | FORMAT: {W}x{H} @ {FPS}fps | LOOP_RAM: {loop_ram_bytes / (1024 * 1024):.2f} MiB")
    print(f"SEAMS max diff: p0->p1={seam_p0_p1_max}, p1_wrap={seam_p1_wrap_max}, p1->p2={seam_p1_p2_max}")


if __name__ == "__main__":
    main()
