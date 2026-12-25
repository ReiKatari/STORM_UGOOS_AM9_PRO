#!/usr/bin/env python3
"""Generate custom cinematic 1280x720 24fps STORM TV bootanimation.zip (ZIP_STORED)."""
import io
import math
import os
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

WORK = Path(__file__).resolve().parent.parent
OUT_ZIP = WORK / "build" / "bootanimation.zip"
PREVIEW_DIR = WORK / "build" / "tmp" / "bootanim_preview"

W, H, FPS = 1280, 720, 24
SCALE = W / 1280.0
P0_FRAMES = 30   # 1.25s intro
P1_FRAMES = 32   # 1.33s seamless loop (32 * 1280 * 720 * 4 = 112.50 MiB < 120 MiB)
P2_FRAMES = 12   # 0.50s clean fade-out


def _resolve_font(env_var: str, candidates: list[str]) -> str:
    env_val = os.environ.get(env_var, "").strip()
    if env_val and Path(env_val).is_file():
        return env_val
    for cand in candidates:
        if cand and Path(cand).is_file():
            return cand
    raise FileNotFoundError(f"Font not found for {env_var}; checked: {candidates}")


_WIN_FONTS = Path(os.environ.get("WINDIR", "")) / "Fonts" if os.environ.get("WINDIR") else None
FONT_BOLD = _resolve_font("STORM_FONT_BOLD", [
    str(_WIN_FONTS / "seguibl.ttf") if _WIN_FONTS else "",
    str(_WIN_FONTS / "arialbd.ttf") if _WIN_FONTS else "",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    "/usr/share/fonts/truetype/noto/NotoSans-Bold.ttf",
])
FONT_SUB = _resolve_font("STORM_FONT_SUB", [
    str(_WIN_FONTS / "bahnschrift.ttf") if _WIN_FONTS else "",
    str(_WIN_FONTS / "segoeui.ttf") if _WIN_FONTS else "",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf",
    "/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf",
    "/usr/share/fonts/truetype/noto/NotoSans-Regular.ttf",
])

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
    t = np.clip((r - 0.62) / (0.98 - 0.62), 0.0, 1.0)
    mask = 1.0 - (t * t * (3.0 - 2.0 * t))
    return mask[..., None]


def render_ink_crop(text: str, font: ImageFont.FreeTypeFont) -> Image.Image:
    """Render text to an L-mode mask and crop tightly to actual rendered ink bbox."""
    tmp = Image.new("L", (W, H), 0)
    ImageDraw.Draw(tmp).text((120, 160), text, fill=255, font=font)
    bb = tmp.getbbox()
    assert bb is not None, f"Empty ink bbox for {text!r}"
    return tmp.crop(bb)


def build_logo_layers():
    """Pre-render crisp STORM + [TV] badge wordmark, glow mask, and AM9 PRO subtitle."""
    f_storm = ImageFont.truetype(FONT_BOLD, round(108 * SCALE))
    f_tv = ImageFont.truetype(FONT_BOLD, round(66 * SCALE))
    f_sub = ImageFont.truetype(FONT_SUB, round(26 * SCALE))

    # 1. Measure actual rendered ink for STORM and TV
    storm_crop = render_ink_crop("STORM", f_storm)
    sw, sh = storm_crop.size
    tv_crop = render_ink_crop("TV", f_tv)
    tw, th = tv_crop.size

    badge_pad_x = round(26 * SCALE)
    badge_pad_y = round(18 * SCALE)
    bw = tw + badge_pad_x * 2
    bh = th + badge_pad_y * 2
    gap = round(22 * SCALE)
    total_w = sw + gap + bw

    x_start = (W - total_w) // 2
    cy_logo = H // 2 - round(28 * SCALE)

    sx0 = x_start
    sy0 = round(cy_logo - sh * 0.5)
    storm_cy = sy0 + sh * 0.5

    bx0 = x_start + sw + gap
    by0 = round(storm_cy - bh * 0.5)

    # STORM alpha mask placed by exact ink bbox
    storm_mask = Image.new("L", (W, H), 0)
    storm_mask.paste(storm_crop, (sx0, sy0))

    # Metallic vertical gradient inside STORM (straight color field)
    yy = np.linspace(0.0, 1.0, H, dtype=np.float32)[:, None]
    y_top = sy0 / float(H)
    y_bot = (sy0 + sh) / float(H)
    t_grad = np.clip((yy - y_top) / max(1e-5, (y_bot - y_top)), 0.0, 1.0)
    storm_rgb = np.zeros((H, W, 3), dtype=np.float32)
    storm_rgb[..., 0] = 250.0 * (1.0 - 0.28 * t_grad)
    storm_rgb[..., 1] = 253.0 * (1.0 - 0.06 * t_grad)
    storm_rgb[..., 2] = 255.0
    storm_alpha = (np.array(storm_mask, dtype=np.float32) / 255.0)[..., None]

    # 2. TV badge pill mask (4x supersampled for crisp anti-aliased rounded corners)
    ss = 4
    badge_hi = Image.new("L", (bw * ss, bh * ss), 0)
    ImageDraw.Draw(badge_hi).rounded_rectangle(
        [0, 0, bw * ss - 1, bh * ss - 1],
        radius=round(18 * SCALE) * ss,
        fill=255,
    )
    badge_crop = badge_hi.resize((bw, bh), Image.Resampling.BOX)
    badge_mask = Image.new("L", (W, H), 0)
    badge_mask.paste(badge_crop, (bx0, by0))

    # TV letters centered strictly inside pill by ink bbox (|L-R| == 0, |T-B| == 0)
    tv_mask = Image.new("L", (W, H), 0)
    tv_mask.paste(tv_crop, (bx0 + badge_pad_x, by0 + badge_pad_y))

    xx = np.linspace(0.0, 1.0, W, dtype=np.float32)[None, :]
    t_badge = np.clip((xx - bx0 / float(W)) / max(1e-5, bw / float(W)), 0.0, 1.0)
    badge_rgb = np.zeros((H, W, 3), dtype=np.float32)
    # Cyan (#00D8FF) -> Electric Violet (#6D3BFF)
    badge_rgb[..., 0] = 109.0 * t_badge
    badge_rgb[..., 1] = 216.0 * (1.0 - 0.72 * t_badge)
    badge_rgb[..., 2] = 255.0

    # Top gloss rim inside badge
    y_norm = np.clip((yy - by0 / float(H)) / max(1e-5, bh / float(H)), 0.0, 1.0)
    gloss = np.clip(1.0 - y_norm * 2.3, 0.0, 1.0) * 65.0
    badge_rgb = np.clip(badge_rgb + gloss[..., None], 0.0, 255.0)

    badge_a = (np.array(badge_mask, dtype=np.float32) / 255.0)[..., None]
    tv_a = (np.array(tv_mask, dtype=np.float32) / 255.0)[..., None]
    dark_tv = np.array([10.0, 16.0, 32.0], dtype=np.float32)
    badge_comp_rgb = badge_rgb * (1.0 - tv_a) + dark_tv * tv_a

    # Straight (un-premultiplied) combined wordmark color + alpha
    yy_px, xx_px = np.mgrid[0:H, 0:W].astype(np.float32)
    split_x = float(sx0 + sw + gap * 0.5)
    logo_alpha = np.clip(storm_alpha + badge_a, 0.0, 1.0)
    logo_rgb = np.where((xx_px < split_x)[..., None], storm_rgb, badge_comp_rgb)

    # Outer cyan/violet neon halo
    halo_img = Image.new("RGB", (W, H), (0, 0, 0))
    halo_storm = Image.new("RGB", (W, H), (0, 195, 255))
    halo_img.paste(halo_storm, (0, 0), storm_mask)
    halo_badge = Image.new("RGB", (W, H), (90, 130, 255))
    halo_img.paste(halo_badge, (0, 0), badge_mask)
    halo_blur = halo_img.filter(ImageFilter.GaussianBlur(radius=round(22 * SCALE)))
    halo_arr = np.array(halo_blur, dtype=np.float32) * 0.95

    # Diagonal sheen coordinate field (u in [0..1] along wordmark width)
    diag = (xx_px - x_start + 0.45 * (yy_px - storm_cy)) / max(1.0, float(total_w))

    # 3. AM9 PRO subtitle: common baseline (anchor='ls'), consistent letter/word tracking, ink-centered
    letter_track = round(14 * SCALE)
    word_gap = round(32 * SCALE)  # 2.29x letter_track (target 2.0-2.5x)
    sub_text = "AM9 PRO"
    tmp_sub = Image.new("L", (W, 240), 0)
    base_y = 140
    pen_x = 120
    for ch in sub_text:
        if ch == " ":
            pen_x += word_gap - letter_track
            continue
        scratch = Image.new("L", (160, 160), 0)
        ImageDraw.Draw(scratch).text((40, 110), ch, fill=255, font=f_sub, anchor="ls")
        gbb = scratch.getbbox()
        assert gbb is not None, f"Empty subtitle glyph {ch!r}"
        gcrop = scratch.crop(gbb)
        gx = pen_x
        gy = base_y + (gbb[1] - 110)
        tmp_sub.paste(gcrop, (gx, gy), gcrop)
        pen_x += gcrop.width + letter_track

    sub_tmp_bb = tmp_sub.getbbox()
    assert sub_tmp_bb is not None
    sub_crop = tmp_sub.crop(sub_tmp_bb)
    sub_x0 = (W - sub_crop.width) // 2
    sub_y0 = H // 2 + round(76 * SCALE)
    sub_img = Image.new("L", (W, H), 0)
    sub_img.paste(sub_crop, (sub_x0, sub_y0))
    sub_alpha = (np.array(sub_img, dtype=np.float32) / 255.0)[..., None]

    # Exact geometry measurements for verification
    storm_bb = storm_mask.getbbox()
    badge_bb = badge_mask.getbbox()
    tv_bb = tv_mask.getbbox()
    sub_bb = sub_img.getbbox()
    assert storm_bb and badge_bb and tv_bb and sub_bb

    word_bb = (
        min(storm_bb[0], badge_bb[0]),
        min(storm_bb[1], badge_bb[1]),
        max(storm_bb[2], badge_bb[2]),
        max(storm_bb[3], badge_bb[3]),
    )
    tv_margins = {
        "L": tv_bb[0] - badge_bb[0],
        "R": badge_bb[2] - tv_bb[2],
        "T": tv_bb[1] - badge_bb[1],
        "B": badge_bb[3] - tv_bb[3],
    }
    storm_ink_cy = (storm_bb[1] + storm_bb[3]) * 0.5
    pill_ink_cy = (badge_bb[1] + badge_bb[3]) * 0.5
    word_ink_cx = (word_bb[0] + word_bb[2]) * 0.5
    word_margins = {"L": word_bb[0], "R": W - word_bb[2]}
    sub_ink_cx = (sub_bb[0] + sub_bb[2]) * 0.5
    sub_margins = {"L": sub_bb[0], "R": W - sub_bb[2]}

    # Measure subtitle inter-glyph ink gaps directly from rendered mask columns
    sub_arr = np.array(sub_img)
    col_has_ink = np.any(sub_arr > 0, axis=0)
    runs = []
    in_run = False
    r0 = 0
    for x in range(W):
        if col_has_ink[x] and not in_run:
            r0 = x
            in_run = True
        elif not col_has_ink[x] and in_run:
            runs.append((r0, x))
            in_run = False
    if in_run:
        runs.append((r0, W))
    sub_gaps = [runs[k + 1][0] - runs[k][1] for k in range(len(runs) - 1)]

    # Geometry asserts
    assert abs(tv_margins["L"] - tv_margins["R"]) <= 1, f"TV horizontal off-center: {tv_margins}"
    assert abs(tv_margins["T"] - tv_margins["B"]) <= 1, f"TV vertical off-center: {tv_margins}"
    assert abs(pill_ink_cy - storm_ink_cy) <= 1.0, f"Pill cy {pill_ink_cy} vs STORM cy {storm_ink_cy}"
    assert abs(word_ink_cx - W * 0.5) <= 1.0, f"Wordmark cx {word_ink_cx} vs W/2 {W * 0.5}"
    assert abs(word_margins["L"] - word_margins["R"]) <= 1, f"Wordmark margins: {word_margins}"
    assert abs(sub_ink_cx - W * 0.5) <= 1.0, f"Subtitle cx {sub_ink_cx} vs W/2 {W * 0.5}"
    assert len(sub_gaps) == 5, f"Expected 5 subtitle gaps for AM9 PRO, got {sub_gaps}"
    letter_gaps = [sub_gaps[0], sub_gaps[1], sub_gaps[3], sub_gaps[4]]
    space_gap = sub_gaps[2]
    ratio = space_gap / (sum(letter_gaps) / len(letter_gaps))
    assert 2.0 <= ratio <= 2.5, f"Word space ratio {ratio:.2f} outside [2.0, 2.5] (gaps={sub_gaps})"

    # Exclusion rect keeping particles clear of wordmark, plasma bar, and subtitle
    excl_rect = (
        min(word_bb[0], sub_bb[0]) - round(32 * SCALE),
        min(word_bb[1], sub_bb[1]) - round(32 * SCALE),
        max(word_bb[2], sub_bb[2]) + round(32 * SCALE),
        max(word_bb[3], sub_bb[3]) + round(32 * SCALE),
    )

    # Spatially-tuned ordered Bayer dither amplitude map (0 on TV knockout, smooth on pill & glow)
    pill_grad_a = badge_a * (1.0 - tv_a)
    text_a = np.clip(storm_alpha + sub_alpha, 0.0, 1.0)
    bg_a = np.clip(1.0 - np.clip(logo_alpha + sub_alpha, 0.0, 1.0), 0.0, 1.0)
    dither_scale_map = (5.6 * bg_a + 4.8 * pill_grad_a + 2.2 * text_a) * (1.0 - tv_a)

    metrics = {
        "tv_margins": tv_margins,
        "storm_cy": storm_ink_cy,
        "pill_cy": pill_ink_cy,
        "word_bb": word_bb,
        "word_cx": word_ink_cx,
        "word_margins": word_margins,
        "sub_bb": sub_bb,
        "sub_cx": sub_ink_cx,
        "sub_margins": sub_margins,
        "sub_gaps": sub_gaps,
        "sub_space_ratio": ratio,
    }

    return {
        "logo_rgb": logo_rgb,
        "logo_alpha": logo_alpha,
        "tv_alpha": tv_a,
        "tv_mask_bool": (np.array(tv_mask) >= 200),
        "pill_grad_bool": ((np.array(badge_mask) >= 128) & (np.array(tv_mask) < 64)),
        "storm_sub_bool": ((np.array(storm_mask) >= 64) | (np.array(sub_img) >= 64)),
        "halo_arr": halo_arr,
        "diag": diag,
        "sub_alpha": sub_alpha,
        "dither_scale_map": dither_scale_map.astype(np.float32),
        "xx": xx_px,
        "yy": yy_px,
        "excl_rect": excl_rect,
        "badge_bb": badge_bb,
        "word_bb": word_bb,
        "metrics": metrics,
    }


def make_particles(excl_rect):
    """Seed volumetric bokeh particles strictly outside central logo/subtitle exclusion zone."""
    rng = np.random.default_rng(2026)
    ex0, ey0, ex1, ey1 = excl_rect
    drift_x = 12.0 * SCALE
    drift_y = 8.0 * SCALE
    pts = []
    attempts = 0
    while len(pts) < 26 and attempts < 5000:
        attempts += 1
        rad = float(rng.uniform(3.2 * SCALE, 6.8 * SCALE))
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
            (float(rng.uniform(20.0, 120.0)), float(rng.uniform(170.0, 255.0)), 255.0),
            float(rng.uniform(0.18, 0.48)),
        ))
    assert len(pts) == 26, f"Only placed {len(pts)} particles"
    return pts


def scale_float_image(arr: np.ndarray, scale: float) -> np.ndarray:
    """Scale a 2D or 3D float32 image around canvas center using Pillow BILINEAR."""
    nw = max(2, int(round(W * scale)))
    nh = max(2, int(round(H * scale)))
    if arr.ndim == 2:
        im = Image.fromarray(arr.astype(np.float32), mode="F").resize((nw, nh), Image.Resampling.BILINEAR)
        scaled = np.array(im, dtype=np.float32)
        if nw >= W and nh >= H:
            dx0 = (nw - W) // 2
            dy0 = (nh - H) // 2
            return scaled[dy0:dy0 + H, dx0:dx0 + W]
        out = np.zeros((H, W), dtype=np.float32)
        ox, oy = (W - nw) // 2, (H - nh) // 2
        out[oy:oy + nh, ox:ox + nw] = scaled
        return out

    out = np.zeros((H, W, arr.shape[2]), dtype=np.float32)
    for c in range(arr.shape[2]):
        out[..., c] = scale_float_image(arr[..., c], scale)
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
    bar_half_w,
    bar_glow,
    comet_x,
    comet_amp,
    sub_op,
    p_phase,
    master_fade,
) -> np.ndarray:
    """Render linear float32 RGB canvas in [0..255]."""
    canvas = bg_base * (0.90 + 0.10 * math.sin(p_phase))

    # Volumetric particles with smooth periodic drift (local ROI evaluation)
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

    # Horizon plasma bar at y = H//2 + 44*SCALE
    if bar_half_w > 2.0 and bar_glow > 1e-4:
        bar_y = H * 0.5 + 44.0 * SCALE
        by0 = max(0, int(bar_y - 52.0 * SCALE))
        by1 = min(H, int(bar_y + 52.0 * SCALE) + 1)
        xx_b = xx[by0:by1, :]
        yy_b = yy[by0:by1, :]
        half_w = bar_half_w
        dx = np.abs(xx_b - W * 0.5)
        horiz_mask = np.clip((half_w - dx) / (28.0 * SCALE), 0.0, 1.0)
        dy = np.abs(yy_b - bar_y)
        core = np.exp(-((dy / (1.8 * SCALE)) ** 2)) * horiz_mask * bar_glow
        aura = np.exp(-((dy / (11.0 * SCALE)) ** 2)) * horiz_mask * bar_glow * 0.45

        t_x = np.clip((xx_b - (W * 0.5 - half_w)) / max(1.0, 2.0 * half_w), 0.0, 1.0)
        b_r = 25.0 + 145.0 * t_x
        b_g = 225.0 * (1.0 - 0.55 * t_x) + 40.0
        b_b = 255.0

        canvas[by0:by1, :, 0] += core * 240.0 + aura * b_r
        canvas[by0:by1, :, 1] += core * 248.0 + aura * b_g
        canvas[by0:by1, :, 2] += (core + aura) * b_b

        if comet_x is not None and comet_amp > 1e-4:
            cd2 = ((xx_b - comet_x) / (44.0 * SCALE)) ** 2 + ((yy_b - bar_y) / (6.0 * SCALE)) ** 2
            comet = np.exp(-np.minimum(cd2, 20.0)) * horiz_mask * bar_glow * comet_amp
            canvas[by0:by1, :, 0] += comet * 220.0
            canvas[by0:by1, :, 1] += comet * 245.0
            canvas[by0:by1, :, 2] += comet * 255.0

    # Logo + Halo (straight alpha compositing; sheen masked off TV knockout letters)
    if logo_op > 0.005:
        logo_rgb = layers["logo_rgb"]
        logo_alpha = layers["logo_alpha"]
        halo_arr = layers["halo_arr"]

        if sheen_pos is not None and sheen_amp > 1e-3:
            sheen = np.exp(-(((layers["diag"] - sheen_pos) / 0.11) ** 2)) * sheen_amp
            lit_rgb = np.clip(logo_rgb + sheen[..., None] * (1.0 - layers["tv_alpha"]), 0.0, 255.0)
        else:
            lit_rgb = logo_rgb

        if abs(logo_scale - 1.0) > 1e-3:
            lit_rgb = scale_float_image(lit_rgb, logo_scale)
            halo_cur = scale_float_image(halo_arr, logo_scale)
            la_2d = np.clip(scale_float_image(logo_alpha[..., 0], logo_scale), 0.0, 1.0)[..., None]
        else:
            halo_cur = halo_arr
            la_2d = logo_alpha

        canvas += halo_cur * logo_op
        a = la_2d * logo_op
        canvas = canvas * (1.0 - a) + lit_rgb * a

    # Subtitle AM9 PRO
    if sub_op > 0.005:
        sa = layers["sub_alpha"] * sub_op
        sub_col = np.array([188.0, 222.0, 255.0], dtype=np.float32)
        canvas = canvas * (1.0 - sa) + sub_col * sa

    canvas *= (vignette * master_fade)
    return np.clip(canvas, 0.0, 255.0)


def extract_colors_from_pixels(pixels_nx3: np.ndarray, count: int) -> list:
    """Run MEDIANCUT on a 1D list of RGB pixels reshaped into a 2D strip."""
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
    """Deduplicate RGB tuples, pin (0,0,0) at index 0, sort 1..255 by luminance."""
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


def build_loop_palette(layers, bg_base, vignette, particles, full_bar_hw: float) -> Image.Image:
    """Build region-budgeted, temporally fixed 256-color palette for settled/loop frames."""
    pill_samples = []
    text_samples = []
    bar_samples = []
    bg_samples = []

    bar_y = int(round(H * 0.5 + 44.0 * SCALE))
    bar_y0, bar_y1 = max(0, bar_y - 18), min(H, bar_y + 19)
    bar_x0 = max(0, int(round(W * 0.5 - full_bar_hw - 10)))
    bar_x1 = min(W, int(round(W * 0.5 + full_bar_hw + 10)))

    specs = [
        (0.0, None, 0.0, None, 0.0),
        (math.pi * 0.5, 0.38, 95.0, W * 0.35, 0.85),
        (math.pi, 0.82, 95.0, W * 0.50, 1.00),
        (math.pi * 1.5, None, 0.0, W * 0.70, 0.75),
    ]
    pill_mask = layers["pill_grad_bool"]
    text_mask = layers["storm_sub_bool"]

    for ph, sp, sa, cx, ca in specs:
        f = render_canvas_float(
            layers, bg_base, vignette, particles,
            logo_scale=1.0, logo_op=1.0, sheen_pos=sp, sheen_amp=sa,
            bar_half_w=full_bar_hw, bar_glow=0.92 + 0.14 * math.sin(ph),
            comet_x=cx, comet_amp=ca, sub_op=1.0, p_phase=ph, master_fade=1.0,
        )
        u8 = np.rint(f).astype(np.uint8)
        pill_samples.append(u8[pill_mask])
        text_samples.append(u8[text_mask])
        bar_samples.append(u8[bar_y0:bar_y1, bar_x0:bar_x1].reshape(-1, 3))
        bg_samples.append(u8[::4, ::4].reshape(-1, 3))

    # Dedicated budgets: 52 TV pill, 36 STORM+sub, 28 plasma bar+comet, 138 ambient dark glow, 2 pinned
    colors = [(0, 0, 0), (10, 16, 32)]
    colors += extract_colors_from_pixels(np.vstack(pill_samples), 52)
    colors += extract_colors_from_pixels(np.vstack(text_samples), 36)
    colors += extract_colors_from_pixels(np.vstack(bar_samples), 28)
    colors += extract_colors_from_pixels(np.vstack(bg_samples), 150)
    return make_sorted_palette_image(colors)


def build_frame_palette(canvas_f32: np.ndarray, layers) -> Image.Image:
    """Build a per-frame region-budgeted 256-color palette for intro/exit fade frames."""
    u8 = np.rint(canvas_f32).astype(np.uint8)
    wx0, wy0, wx1, wy1 = layers["word_bb"]
    pad = round(24 * SCALE)
    hero = u8[max(0, wy0 - pad):min(H, wy1 + round(105 * SCALE)), max(0, wx0 - pad):min(W, wx1 + pad)]
    bx0, by0, bx1, by1 = layers["badge_bb"]
    pill = u8[max(0, by0 - 8):min(H, by1 + 8), max(0, bx0 - 8):min(W, bx1 + 8)]
    colors = [(0, 0, 0)]
    colors += extract_colors_from_pixels(pill.reshape(-1, 3), 48)
    colors += extract_colors_from_pixels(hero.reshape(-1, 3), 72)
    colors += extract_colors_from_pixels(u8[::4, ::4].reshape(-1, 3), 160)
    return make_sorted_palette_image(colors)


def quantize_and_encode_png(
    canvas_f32: np.ndarray,
    dither_bayer: np.ndarray,
    dither_scale_map: np.ndarray,
    pal_im: Image.Image,
) -> tuple:
    """Apply temporally stable ordered Bayer dithering + rint, quantize to P256, encode PNG."""
    dithered = np.rint(np.clip(canvas_f32 + dither_bayer * dither_scale_map, 0.0, 255.0))
    black_mask = np.all(canvas_f32 <= 0.05, axis=-1)
    u8 = np.clip(dithered, 0.0, 255.0).astype(np.uint8)
    u8[black_mask] = 0

    im_p = Image.fromarray(u8, mode="RGB").quantize(palette=pal_im, dither=Image.Dither.NONE)
    buf = io.BytesIO()
    im_p.save(buf, format="PNG", compress_level=6)
    rgb_final = np.array(im_p.convert("RGB"), dtype=np.uint8)
    return buf.getvalue(), im_p, rgb_final


def main():
    layers = build_logo_layers()
    particles = make_particles(layers["excl_rect"])
    vignette = make_edge_vignette(W, H)
    dither = make_bayer_dither(W, H, size=8)
    d_scale_loop = layers["dither_scale_map"]
    d_scale_fade = np.full((H, W, 1), 4.5, dtype=np.float32)

    # Prebuild static ambient backdrop: deep obsidian + wide cobalt & violet glows
    bg_base = np.full((H, W, 3), np.array([2.0, 5.0, 14.0], dtype=np.float32))
    bg_base += make_radial_glow(W, H, W * 0.44, H * 0.46, 560.0 * SCALE, 300.0 * SCALE, (0.0, 62.0, 118.0))
    bg_base += make_radial_glow(W, H, W * 0.62, H * 0.52, 460.0 * SCALE, 270.0 * SCALE, (54.0, 24.0, 108.0))

    PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
    for old_png in PREVIEW_DIR.glob("*.png"):
        old_png.unlink()
    OUT_ZIP.parent.mkdir(parents=True, exist_ok=True)

    full_bar_hw = 340.0 * SCALE
    comet_margin = 130.0 * SCALE
    pal_loop = build_loop_palette(layers, bg_base, vignette, particles, full_bar_hw)

    p0_last_rgb = None
    p1_frames_rgb = []
    p2_first_rgb = None
    p1_mid_quant_err = None

    p0_mid_idx = P0_FRAMES // 2
    p0_last_idx = P0_FRAMES - 1
    p1_mid_idx = P1_FRAMES // 2
    p2_mid_idx = P2_FRAMES // 2

    with zipfile.ZipFile(OUT_ZIP, "w", compression=zipfile.ZIP_STORED) as zf:
        desc = f"{W} {H} {FPS}\nc 1 0 p0\np 0 0 p1\nc 1 0 p2\n"
        zf.writestr("desc.txt", desc.encode("ascii"))

        # Part 0: Intro (settled tail frames >= 24 share pal_loop for seamless p0->p1 junction)
        for i in range(P0_FRAMES):
            p_phase = 2.0 * math.pi * ((i - P0_FRAMES) / P1_FRAMES)
            t_bg = ease_out_cubic(i / 12.0)
            t_bar = ease_out_cubic((i - 3) / 14.0)
            t_logo = ease_out_cubic((i - 5) / 15.0)
            t_sub = ease_in_out_sine((i - 13) / 11.0)
            if 12 <= i <= 25:
                u = (i - 12) / 13.0
                sheen_pos = -0.45 + 1.90 * ease_in_out_sine(u)
                sheen_amp = 90.0 * (math.sin(math.pi * u) ** 0.5)
            else:
                sheen_pos, sheen_amp = None, 0.0

            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=0.88 + 0.12 * t_logo,
                logo_op=t_logo,
                sheen_pos=sheen_pos,
                sheen_amp=sheen_amp,
                bar_half_w=full_bar_hw * t_bar,
                bar_glow=(0.92 + 0.14 * math.sin(p_phase)) * t_bar,
                comet_x=None,
                comet_amp=0.0,
                sub_op=t_sub,
                p_phase=p_phase,
                master_fade=0.15 + 0.85 * t_bg,
            )
            if i >= 24:
                pal_cur, dmap_cur = pal_loop, d_scale_loop
            else:
                pal_cur, dmap_cur = build_frame_palette(cf, layers), d_scale_fade
            png_bytes, im_p, rgb_arr = quantize_and_encode_png(cf, dither, dmap_cur, pal_cur)
            zf.writestr(f"p0/{i:05d}.png", png_bytes)
            if i == p0_mid_idx:
                im_p.save(PREVIEW_DIR / f"p0_{i:03d}.png", format="PNG", compress_level=6)
            if i == p0_last_idx:
                p0_last_rgb = rgb_arr
                im_p.save(PREVIEW_DIR / f"p0_{i:03d}.png", format="PNG", compress_level=6)

        # Part 1: Seamless periodic loop (fixed pal_loop across all 32 frames)
        for i in range(P1_FRAMES):
            phase = 2.0 * math.pi * (i / P1_FRAMES)
            if 2 <= i <= 25:
                u = (i - 2) / 23.0
                sheen_pos = -0.45 + 1.90 * ease_in_out_sine(u)
                sheen_amp = 95.0 * (math.sin(math.pi * u) ** 0.5)
            else:
                sheen_pos, sheen_amp = None, 0.0

            comet_t = i / P1_FRAMES
            comet_x = (W * 0.5 - full_bar_hw - comet_margin) + (2.0 * full_bar_hw + 2.0 * comet_margin) * comet_t
            comet_amp = math.sin(math.pi * comet_t) ** 0.75

            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=1.0,
                logo_op=1.0,
                sheen_pos=sheen_pos,
                sheen_amp=sheen_amp,
                bar_half_w=full_bar_hw,
                bar_glow=0.92 + 0.14 * math.sin(phase),
                comet_x=comet_x,
                comet_amp=comet_amp,
                sub_op=1.0,
                p_phase=phase,
                master_fade=1.0,
            )
            png_bytes, im_p, rgb_arr = quantize_and_encode_png(cf, dither, d_scale_loop, pal_loop)
            p1_frames_rgb.append(rgb_arr)
            zf.writestr(f"p1/{i:05d}.png", png_bytes)
            if i in (0, p1_mid_idx):
                im_p.save(PREVIEW_DIR / f"p1_{i:03d}.png", format="PNG", compress_level=6)
            if i == p1_mid_idx:
                qdiff = np.abs(rgb_arr.astype(np.float32) - cf)
                p1_mid_quant_err = (float(qdiff.mean()), float(np.percentile(qdiff, 99)), float(qdiff.max()))

        # Part 2: Smooth exit starting from exact p1 frame-0 state (per-frame palette for i >= 1)
        for i in range(P2_FRAMES):
            t = i / (P2_FRAMES - 1)
            fade = max(0.0, 1.0 - ease_in_out_sine(t))
            p_phase = 2.0 * math.pi * (i / P1_FRAMES)
            cf = render_canvas_float(
                layers, bg_base, vignette, particles,
                logo_scale=1.0 + 0.05 * ease_in_out_sine(t),
                logo_op=fade,
                sheen_pos=None,
                sheen_amp=0.0,
                bar_half_w=full_bar_hw * (1.0 - 0.35 * t),
                bar_glow=(0.92 + 0.14 * math.sin(p_phase)) * fade,
                comet_x=None,
                comet_amp=0.0,
                sub_op=fade,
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
            if i == p2_mid_idx:
                im_p.save(PREVIEW_DIR / f"p2_{i:03d}.png", format="PNG", compress_level=6)

    # Seam & TV knockout measurements on final decoded RGB output
    def frame_diff_stats(a: np.ndarray, b: np.ndarray):
        d = np.abs(a.astype(np.int16) - b.astype(np.int16))
        return int(d.max()), float(d.mean())

    seam_p0_p1_max, seam_p0_p1_mean = frame_diff_stats(p0_last_rgb, p1_frames_rgb[0])
    seam_p1_wrap_max, seam_p1_wrap_mean = frame_diff_stats(p1_frames_rgb[-1], p1_frames_rgb[0])
    seam_p1_p2_max, seam_p1_p2_mean = frame_diff_stats(p1_frames_rgb[0], p2_first_rgb)

    p1_interior_maxes = []
    p1_interior_means = []
    for k in range(P1_FRAMES - 1):
        mx, mn = frame_diff_stats(p1_frames_rgb[k], p1_frames_rgb[k + 1])
        p1_interior_maxes.append(mx)
        p1_interior_means.append(mn)
    p1_med_max = float(np.median(p1_interior_maxes))
    p1_max_max = int(np.max(p1_interior_maxes))
    p1_min_max = int(np.min(p1_interior_maxes))
    p1_med_mean = float(np.median(p1_interior_means))

    # Verify TV knockout letters stay dark across all p1 frames (including peak sheen)
    tv_bool = layers["tv_mask_bool"]
    tv_p1_0_med = np.median(p1_frames_rgb[0][tv_bool], axis=0).tolist()
    tv_p1_mid_med = np.median(p1_frames_rgb[p1_mid_idx][tv_bool], axis=0).tolist()
    tv_max_med = np.max([np.median(fr[tv_bool], axis=0) for fr in p1_frames_rgb], axis=0).tolist()
    assert tv_max_med[0] <= 20 and tv_max_med[1] <= 26 and tv_max_med[2] <= 42, f"TV knockout washed out: {tv_max_med}"

    # Verify seam continuity
    assert seam_p0_p1_max <= max(24, int(p1_med_max * 1.5)), f"p0->p1 seam jump too large: {seam_p0_p1_max}"
    assert seam_p1_wrap_max <= max(24, int(p1_med_max * 1.5)), f"p1 wrap seam jump too large: {seam_p1_wrap_max}"
    assert seam_p1_p2_max == 0, f"p2/00000 differs from p1/00000 by {seam_p1_p2_max}"

    # Self-verify ZIP_STORED invariant, desc.txt, size, loop RAM, dimensions, and pure black edges
    zip_bytes = OUT_ZIP.stat().st_size
    loop_ram_bytes = P1_FRAMES * W * H * 4
    with zipfile.ZipFile(OUT_ZIP, "r") as zf:
        infos = zf.infolist()
        assert all(inf.compress_type == zipfile.ZIP_STORED for inf in infos), "All entries must be ZIP_STORED"
        assert "desc.txt" in zf.namelist()
        desc_txt = zf.read("desc.txt").decode("ascii")
        expected_desc = f"{W} {H} {FPS}\nc 1 0 p0\np 0 0 p1\nc 1 0 p2\n"
        assert desc_txt == expected_desc, f"Bad desc.txt: {desc_txt!r}"
        assert len(infos) - 1 == P0_FRAMES + P1_FRAMES + P2_FRAMES
        sample = Image.open(io.BytesIO(zf.read(f"p1/{p1_mid_idx:05d}.png"))).convert("RGB")
        assert sample.size == (W, H), f"Bad frame size: {sample.size}"
        for pt in [(0, 0), (W - 1, 0), (0, H - 1), (W - 1, H - 1), (W // 2, 0), (W // 2, H - 1), (0, H // 2), (W - 1, H // 2)]:
            assert sample.getpixel(pt) == (0, 0, 0), f"Border pixel {pt} not black: {sample.getpixel(pt)}"

    m = layers["metrics"]
    print(f"ZIP: {OUT_ZIP} = {zip_bytes:,} B ({zip_bytes / (1024 * 1024):.2f} MiB)")
    print(f"FORMAT: {W}x{H} @ {FPS}fps | p0={P0_FRAMES} p1={P1_FRAMES} p2={P2_FRAMES} (total={P0_FRAMES + P1_FRAMES + P2_FRAMES})")
    print(f"LOOP_RAM: {loop_ram_bytes:,} B ({loop_ram_bytes / (1024 * 1024):.2f} MiB)")
    print(
        f"SEAMS: p0_last->p1_0 max={seam_p0_p1_max} mean={seam_p0_p1_mean:.3f} | "
        f"p1_last->p1_0 max={seam_p1_wrap_max} mean={seam_p1_wrap_mean:.3f} | "
        f"p1_0->p2_0 max={seam_p1_p2_max} | "
        f"p1_interior max(min/med/max)={p1_min_max}/{p1_med_max:.1f}/{p1_max_max} mean_med={p1_med_mean:.3f}"
    )
    print(
        f"TV_PILL: L={m['tv_margins']['L']} R={m['tv_margins']['R']} T={m['tv_margins']['T']} B={m['tv_margins']['B']} | "
        f"storm_cy={m['storm_cy']:.1f} pill_cy={m['pill_cy']:.1f} (dy={abs(m['pill_cy'] - m['storm_cy']):.1f})"
    )
    print(
        f"WORDMARK: bb={m['word_bb']} cx={m['word_cx']:.1f} (W/2={W * 0.5:.1f}) L={m['word_margins']['L']} R={m['word_margins']['R']}"
    )
    print(
        f"SUBTITLE: bb={m['sub_bb']} cx={m['sub_cx']:.1f} L={m['sub_margins']['L']} R={m['sub_margins']['R']} "
        f"gaps={m['sub_gaps']} space_ratio={m['sub_space_ratio']:.2f}x"
    )
    print(f"TV_RGB_MEDIAN: p1_0={tv_p1_0_med} p1_mid={tv_p1_mid_med} p1_peak_max={tv_max_med}")
    print(f"QUANT_ERR_P1_MID: mean={p1_mid_quant_err[0]:.2f} p99={p1_mid_quant_err[1]:.1f} max={p1_mid_quant_err[2]:.1f}")

    assert zip_bytes < MAX_ZIP_BYTES, f"ZIP too large: {zip_bytes / (1024 * 1024):.2f} MiB >= 8.00 MiB"
    assert loop_ram_bytes < MAX_LOOP_RAM_BYTES, f"Loop RAM too large: {loop_ram_bytes / (1024 * 1024):.2f} MiB >= 120.00 MiB"
    print("ALL ASSERTS PASSED")


if __name__ == "__main__":
    main()
