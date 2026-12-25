"""Generate STORM UGOOS AM9 PRO official icon in unified STORM neon ecosystem style.

Matches the visual language of STORM DS, STORM NES, STORM SATURN, STORM LIMITS,
STORM ARCHIVATOR, STORM TORRENT, STORM READER, and STORM SWITCH BOX:
- Zero text, transparent outer corners, dark midnight squircle with cyan-to-magenta rim.
- Three radial ambient glows + neon vertical gradient wireframe + inner core highlight.
- Widescreen 16:9 Smart TV display, twin external Ugoos AM9 Pro Wi-Fi antennas with signal
  waves, beveled set-top TV box chassis, and centered electric cyan STORM lightning bolt.
"""

from __future__ import annotations

import os
from io import BytesIO
from pathlib import Path

from PIL import Image
from playwright.sync_api import sync_playwright

ROOT = Path(__file__).resolve().parent.parent.parent
OUT_ICON = ROOT / "docs" / "images" / "icon.png"


def build_svg() -> str:
    """Build 1024x1024 SVG icon (zero text, symmetrical around x=512)."""
    rect_x, rect_y, rect_size, rect_rx = 36, 36, 952, 190
    rim_stroke = 4.5

    # Central electric cyan STORM lightning bolt centered inside TV screen (cy=389)
    bolt_points = "552,259 438,412 508,412 472,520 586,366 516,366"

    # Faint cinema scanlines inside TV screen for subtle texture (masked around bolt)
    scanlines = "".join(
        f'<line x1="280" y1="{y}" x2="744" y2="{y}" '
        f'stroke="url(#neonVertGrad)" stroke-width="2" opacity="0.14"/>'
        for y in range(282, 504, 22)
    )

    return f"""<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 1024 1024" width="1024" height="1024">
  <defs>
    <radialGradient id="topCyanGlow" cx="50%" cy="24%" r="48%">
      <stop offset="0%" stop-color="#00F0FF" stop-opacity="0.26"/>
      <stop offset="46%" stop-color="#0284C7" stop-opacity="0.11"/>
      <stop offset="100%" stop-color="#060918" stop-opacity="0"/>
    </radialGradient>

    <radialGradient id="midBlueGlow" cx="50%" cy="52%" r="46%">
      <stop offset="0%" stop-color="#3B82F6" stop-opacity="0.24"/>
      <stop offset="56%" stop-color="#1D4ED8" stop-opacity="0.09"/>
      <stop offset="100%" stop-color="#060918" stop-opacity="0"/>
    </radialGradient>

    <radialGradient id="bottomPurpleGlow" cx="50%" cy="78%" r="48%">
      <stop offset="0%" stop-color="#DF3BFF" stop-opacity="0.26"/>
      <stop offset="46%" stop-color="#7E22CE" stop-opacity="0.12"/>
      <stop offset="100%" stop-color="#060918" stop-opacity="0"/>
    </radialGradient>

    <linearGradient id="neonVertGrad" gradientUnits="userSpaceOnUse" x1="512" y1="146" x2="512" y2="820">
      <stop offset="0%" stop-color="#00F0FF"/>
      <stop offset="28%" stop-color="#0EA5E9"/>
      <stop offset="52%" stop-color="#6366F1"/>
      <stop offset="76%" stop-color="#9333EA"/>
      <stop offset="100%" stop-color="#DF3BFF"/>
    </linearGradient>

    <linearGradient id="neonCoreGrad" gradientUnits="userSpaceOnUse" x1="512" y1="146" x2="512" y2="820">
      <stop offset="0%" stop-color="#C8FFFF"/>
      <stop offset="50%" stop-color="#A5C9FF"/>
      <stop offset="100%" stop-color="#F7C2FF"/>
    </linearGradient>

    <linearGradient id="faceTopGrad" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#0E2E5A" stop-opacity="0.72"/>
      <stop offset="100%" stop-color="#1E1B4B" stop-opacity="0.62"/>
    </linearGradient>

    <linearGradient id="faceBoxGrad" x1="0%" y1="0%" x2="100%" y2="100%">
      <stop offset="0%" stop-color="#0A183B" stop-opacity="0.80"/>
      <stop offset="100%" stop-color="#2D124B" stop-opacity="0.84"/>
    </linearGradient>

    <linearGradient id="rimGrad" x1="0%" y1="0%" x2="0%" y2="100%">
      <stop offset="0%" stop-color="#00F0FF" stop-opacity="0.65"/>
      <stop offset="50%" stop-color="#3B82F6" stop-opacity="0.45"/>
      <stop offset="100%" stop-color="#DF3BFF" stop-opacity="0.65"/>
    </linearGradient>

    <linearGradient id="boltCyanGrad" x1="25%" y1="0%" x2="75%" y2="100%">
      <stop offset="0%" stop-color="#C8FFFF"/>
      <stop offset="42%" stop-color="#22F8FF"/>
      <stop offset="100%" stop-color="#00C8FF"/>
    </linearGradient>

    <filter id="squircleShadow" x="-10%" y="-10%" width="120%" height="120%">
      <feDropShadow dx="0" dy="3" stdDeviation="6" flood-color="#000000" flood-opacity="0.60"/>
    </filter>

    <filter id="rimGlow" x="-8%" y="-8%" width="116%" height="116%">
      <feGaussianBlur in="SourceGraphic" stdDeviation="4" result="b"/>
      <feMerge>
        <feMergeNode in="b"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <filter id="neonGlow" x="-35%" y="-35%" width="170%" height="170%">
      <feGaussianBlur in="SourceGraphic" stdDeviation="18" result="gOuter"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="7" result="gMid"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="2.2" result="gTight"/>
      <feMerge>
        <feMergeNode in="gOuter"/>
        <feMergeNode in="gMid"/>
        <feMergeNode in="gTight"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <filter id="ledGlow" x="-80%" y="-120%" width="260%" height="340%">
      <feGaussianBlur in="SourceGraphic" stdDeviation="12" result="lOuter"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="4" result="lMid"/>
      <feMerge>
        <feMergeNode in="lOuter"/>
        <feMergeNode in="lMid"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <filter id="boltGlow" x="-60%" y="-60%" width="220%" height="220%">
      <feGaussianBlur in="SourceGraphic" stdDeviation="24" result="bOuter"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="9" result="bMid"/>
      <feGaussianBlur in="SourceGraphic" stdDeviation="3" result="bInner"/>
      <feMerge>
        <feMergeNode in="bOuter"/>
        <feMergeNode in="bMid"/>
        <feMergeNode in="bInner"/>
        <feMergeNode in="SourceGraphic"/>
      </feMerge>
    </filter>

    <mask id="boltCutoutMask">
      <rect x="0" y="0" width="1024" height="1024" fill="#FFFFFF"/>
      <polygon points="{bolt_points}" fill="#000000" stroke="#000000" stroke-width="28" stroke-linejoin="round"/>
    </mask>

    <clipPath id="squircleClip">
      <rect x="{rect_x}" y="{rect_y}" width="{rect_size}" height="{rect_size}" rx="{rect_rx}" ry="{rect_rx}"/>
    </clipPath>
  </defs>

  <g filter="url(#squircleShadow)">
    <rect x="{rect_x}" y="{rect_y}" width="{rect_size}" height="{rect_size}" rx="{rect_rx}" ry="{rect_rx}" fill="#060918"/>
  </g>

  <g clip-path="url(#squircleClip)">
    <rect x="0" y="0" width="1024" height="1024" fill="url(#midBlueGlow)"/>
    <rect x="0" y="0" width="1024" height="1024" fill="url(#topCyanGlow)"/>
    <rect x="0" y="0" width="1024" height="1024" fill="url(#bottomPurpleGlow)"/>

    <!-- Optically centered emblem group (top ~190, bottom ~830, midpoint ~510) -->
    <g transform="translate(0, 38)">
    <!-- Translucent dark glass interior fills -->
    <rect x="264" y="260" width="496" height="258" rx="16" ry="16" fill="url(#faceTopGrad)"/>
    <rect x="236" y="614" width="552" height="160" rx="32" ry="32" fill="url(#faceBoxGrad)"/>

    <g filter="url(#neonGlow)" mask="url(#boltCutoutMask)">
      <!-- Upper halo arcs -->
      <path d="M 218 220 A 355 355 0 0 1 394 146" fill="none" stroke="url(#neonVertGrad)" stroke-width="7.5" stroke-linecap="round" opacity="0.62"/>
      <path d="M 630 146 A 355 355 0 0 1 806 220" fill="none" stroke="url(#neonVertGrad)" stroke-width="7.5" stroke-linecap="round" opacity="0.62"/>

      <!-- Left and right signal wave ticks near antenna upper tips (x within 112..912) -->
      <path d="M 143 320 A 28 28 0 0 0 143 352" fill="none" stroke="url(#neonVertGrad)" stroke-width="5.5" stroke-linecap="round" opacity="0.78"/>
      <path d="M 127 306 A 48 48 0 0 0 127 366" fill="none" stroke="url(#neonVertGrad)" stroke-width="4.5" stroke-linecap="round" opacity="0.52"/>
      <path d="M 881 320 A 28 28 0 0 1 881 352" fill="none" stroke="url(#neonVertGrad)" stroke-width="5.5" stroke-linecap="round" opacity="0.78"/>
      <path d="M 897 306 A 48 48 0 0 1 897 366" fill="none" stroke="url(#neonVertGrad)" stroke-width="4.5" stroke-linecap="round" opacity="0.52"/>

      <!-- Twin external Ugoos AM9 Pro Wi-Fi antennas (outside TV bezel x=236..788) -->
      <path d="M 236 694 L 176 694 Q 166 694 166 684 L 166 328" fill="none" stroke="url(#neonVertGrad)" stroke-width="13" stroke-linecap="round" stroke-linejoin="round"/>
      <path d="M 236 694 L 176 694 Q 166 694 166 684 L 166 328" fill="none" stroke="url(#neonCoreGrad)" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round" opacity="0.5"/>
      <path d="M 788 694 L 848 694 Q 858 694 858 684 L 858 328" fill="none" stroke="url(#neonVertGrad)" stroke-width="13" stroke-linecap="round" stroke-linejoin="round"/>
      <path d="M 788 694 L 848 694 Q 858 694 858 684 L 858 328" fill="none" stroke="url(#neonCoreGrad)" stroke-width="3.2" stroke-linecap="round" stroke-linejoin="round" opacity="0.5"/>
      <!-- Hinged knuckle caps at antenna elbows -->
      <circle cx="166" cy="694" r="10" fill="#060918" stroke="url(#neonVertGrad)" stroke-width="6"/>
      <circle cx="858" cy="694" r="10" fill="#060918" stroke="url(#neonVertGrad)" stroke-width="6"/>

      <!-- Widescreen 16:9 Smart TV display -->
      <rect x="236" y="232" width="552" height="314" rx="34" ry="34" fill="none" stroke="url(#neonVertGrad)" stroke-width="14"/>
      <rect x="236" y="232" width="552" height="314" rx="34" ry="34" fill="none" stroke="url(#neonCoreGrad)" stroke-width="3.4" opacity="0.5"/>
      <rect x="264" y="260" width="496" height="258" rx="16" ry="16" fill="none" stroke="url(#neonVertGrad)" stroke-width="4.5" opacity="0.72"/>
      {scanlines}
      <!-- Subtle cinema framing brackets inside screen corners -->
      <path d="M 286 308 L 286 282 L 312 282" fill="none" stroke="#C8FFFF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" opacity="0.45"/>
      <path d="M 738 308 L 738 282 L 712 282" fill="none" stroke="#C8FFFF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" opacity="0.45"/>
      <path d="M 286 470 L 286 496 L 312 496" fill="none" stroke="#E8B8FF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" opacity="0.42"/>
      <path d="M 738 470 L 738 496 L 712 496" fill="none" stroke="#E8B8FF" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" opacity="0.42"/>

      <!-- Dual neon signal bridge connecting TV and AM9 Pro box -->
      <line x1="462" y1="546" x2="462" y2="614" stroke="url(#neonVertGrad)" stroke-width="10" stroke-linecap="round"/>
      <line x1="462" y1="546" x2="462" y2="614" stroke="url(#neonCoreGrad)" stroke-width="2.6" stroke-linecap="round" opacity="0.48"/>
      <line x1="562" y1="546" x2="562" y2="614" stroke="url(#neonVertGrad)" stroke-width="10" stroke-linecap="round"/>
      <line x1="562" y1="546" x2="562" y2="614" stroke="url(#neonCoreGrad)" stroke-width="2.6" stroke-linecap="round" opacity="0.48"/>

      <!-- Ugoos AM9 Pro TV Box chassis -->
      <rect x="236" y="614" width="552" height="160" rx="32" ry="32" fill="none" stroke="url(#neonVertGrad)" stroke-width="14"/>
      <rect x="236" y="614" width="552" height="160" rx="32" ry="32" fill="none" stroke="url(#neonCoreGrad)" stroke-width="3.4" opacity="0.5"/>
      <!-- Subtle top chamfer sheen inside chassis -->
      <line x1="274" y1="636" x2="750" y2="636" stroke="#C8FFFF" stroke-width="2.4" stroke-linecap="round" opacity="0.22"/>

      <!-- Front panel: center 3 minimal vent/media bars -->
      <line x1="434" y1="674" x2="590" y2="674" stroke="url(#neonVertGrad)" stroke-width="7" stroke-linecap="round" opacity="0.82"/>
      <line x1="434" y1="694" x2="590" y2="694" stroke="url(#neonVertGrad)" stroke-width="7" stroke-linecap="round" opacity="0.82"/>
      <line x1="434" y1="714" x2="590" y2="714" stroke="url(#neonVertGrad)" stroke-width="7" stroke-linecap="round" opacity="0.82"/>

      <!-- Front panel: right 2 minimal port/IR circles -->
      <circle cx="674" cy="694" r="12" fill="none" stroke="url(#neonVertGrad)" stroke-width="6.5" opacity="0.88"/>
      <circle cx="718" cy="694" r="12" fill="none" stroke="url(#neonVertGrad)" stroke-width="6.5" opacity="0.88"/>

      <!-- Recessed bottom feet -->
      <path d="M 288 774 L 292 788 Q 294 792 300 792 L 344 792 Q 350 792 352 788 L 356 774" fill="none" stroke="url(#neonVertGrad)" stroke-width="8" stroke-linejoin="round"/>
      <path d="M 668 774 L 672 788 Q 674 792 680 792 L 724 792 Q 730 792 732 788 L 736 774" fill="none" stroke="url(#neonVertGrad)" stroke-width="8" stroke-linejoin="round"/>
    </g>

    <!-- Left glowing cyan power LED pill -->
    <g filter="url(#ledGlow)">
      <rect x="284" y="683" width="68" height="22" rx="11" ry="11" fill="#00E5FF"/>
      <rect x="289" y="687" width="58" height="14" rx="7" ry="7" fill="#C8FFFF" opacity="0.65"/>
    </g>

    <!-- Central electric cyan STORM lightning bolt -->
    <g filter="url(#boltGlow)">
      <polygon points="{bolt_points}" fill="#00E5FF"/>
      <polygon points="{bolt_points}" fill="url(#boltCyanGrad)"/>
    </g>
    <polygon points="{bolt_points}" fill="none" stroke="#C8FFFF" stroke-width="2.6" stroke-linejoin="round" opacity="0.90"/>
    </g>

    <!-- Subtle neon squircle rim -->
    <rect x="{rect_x + rim_stroke / 2:.2f}" y="{rect_y + rim_stroke / 2:.2f}"
          width="{rect_size - rim_stroke:.2f}" height="{rect_size - rim_stroke:.2f}"
          rx="{rect_rx - rim_stroke / 2:.2f}" ry="{rect_rx - rim_stroke / 2:.2f}"
          fill="none" stroke="url(#rimGrad)" stroke-width="{rim_stroke}" filter="url(#rimGlow)"/>
  </g>
</svg>
"""


def render_svg(svg: str) -> Image.Image:
    html = (
        "<!DOCTYPE html><html><head><meta charset='utf-8'>"
        "<style>html,body{margin:0;padding:0;background:transparent;overflow:hidden;}"
        "svg{display:block;width:2048px;height:2048px;}</style></head>"
        f"<body>{svg}</body></html>"
    )
    os.environ.setdefault("STORM_QA_SILENT_BG", "1")
    with sync_playwright() as p:
        try:
            browser = p.chromium.launch(channel="msedge", headless=True)
        except Exception:
            browser = p.chromium.launch(headless=True)
        page = browser.new_page(viewport={"width": 2048, "height": 2048}, device_scale_factor=1)
        page.set_content(html)
        png_bytes = page.screenshot(type="png", omit_background=True)
        browser.close()
    return Image.open(BytesIO(png_bytes)).convert("RGBA")


def main() -> None:
    OUT_ICON.parent.mkdir(parents=True, exist_ok=True)
    hi_res = render_svg(build_svg())
    icon_1024 = hi_res.resize((1024, 1024), Image.Resampling.LANCZOS)
    icon_1024.save(OUT_ICON, format="PNG", optimize=True)
    corner = icon_1024.getpixel((0, 0))
    print(f"WROTE {OUT_ICON} | size={icon_1024.size} | mode={icon_1024.mode} | bytes={OUT_ICON.stat().st_size:,} | corner00={corner}")


if __name__ == "__main__":
    main()
