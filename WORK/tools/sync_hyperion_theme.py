#!/usr/bin/env python3
"""Single-SSOT generator for native Android STORM PRISM (5.0.0) theme engine.
Reads F:/STORM TEAM/standards/design_system_manifest.json (with embedded fallback) and
generates identical StormHyperVelvetTheme.java for both StormUpdater and StormTvKeyboard."""
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
MANIFEST_PATH = Path(r"F:\STORM TEAM\standards\design_system_manifest.json")

TARGETS = [
    ("com.storm.atvupdater", ROOT / "WORK" / "atvupdater_src" / "src" / "com" / "storm" / "atvupdater" / "StormHyperVelvetTheme.java"),
    ("com.storm.tvkeyboard", ROOT / "WORK" / "tvkeyboard_src" / "src" / "com" / "storm" / "tvkeyboard" / "StormHyperVelvetTheme.java"),
]

LIGHT_THEMES = {"day", "dream", "elements", "city"}

ACCENTS = [
    ("#8b5cf6", "Violet", "#7c3aed", "#6d28d9", "#ffffff"),
    ("#06b6d4", "Cyan", "#0e7490", "#155e75", "#ffffff"),
    ("#3b82f6", "Blue", "#2563eb", "#1d4ed8", "#ffffff"),
    ("#6366f1", "Indigo", "#4f46e5", "#4338ca", "#ffffff"),
    ("#14b8a6", "Teal", "#0f766e", "#115e59", "#ffffff"),
    ("#10b981", "Emerald", "#047857", "#065f46", "#ffffff"),
    ("#84cc16", "Lime", "#4d7c0f", "#3f6212", "#ffffff"),
    ("#f59e0b", "Amber", "#b45309", "#92400e", "#ffffff"),
    ("#f97316", "Orange", "#c2410c", "#9a3412", "#ffffff"),
    ("#ef4444", "Crimson", "#dc2626", "#b91c1c", "#ffffff"),
    ("#f43f5e", "Rose", "#e11d48", "#be123c", "#ffffff"),
    ("#ec4899", "Pink", "#db2777", "#be185d", "#ffffff"),
    ("#e2e8f0", "Platinum", "#475569", "#334155", "#ffffff"),
]

FALLBACK_THEMES = {
    "day": {"display_name": "STORM DAY", "tokens": {"--bg": "#f8fafd", "--bg-2": "#edf2f8", "--surface-solid": "#ffffff", "--hover": "#e6edf7", "--text": "#000000", "--muted": "#000000", "--f-top": "#ffffff", "--f-left": "#f8fafc", "--f-right": "rgba(15, 23, 42, 0.24)", "--f-bot": "rgba(15, 23, 42, 0.36)", "--f-outer": "rgba(15, 23, 42, 0.16)"}},
    "night": {"display_name": "STORM NIGHT", "tokens": {"--bg": "#06070a", "--bg-2": "#0d1016", "--surface-solid": "#12161f", "--hover": "#242c3d", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(255, 255, 255, 0.28)", "--f-left": "rgba(255, 255, 255, 0.20)", "--f-outer": "rgba(255, 255, 255, 0.12)"}},
    "midnight": {"display_name": "STORM MIDNIGHT", "tokens": {"--bg": "#0a091c", "--bg-2": "#121030", "--surface-solid": "#18163e", "--hover": "#2d296b", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(186, 198, 255, 0.30)", "--f-left": "rgba(186, 198, 255, 0.22)", "--f-outer": "rgba(186, 198, 255, 0.14)"}},
    "dream": {"display_name": "STORM DREAM", "tokens": {"--bg": "#e4d2fc", "--bg-2": "#d6bcf9", "--surface-solid": "#f7eeff", "--hover": "#e0c8f8", "--text": "#000000", "--muted": "#000000", "--f-top": "#ffffff", "--f-left": "#f7eeff", "--f-outer": "rgba(124, 58, 237, 0.26)"}},
    "elements": {"display_name": "STORM ELEMENTS", "tokens": {"--bg": "#efede4", "--bg-2": "#e4e1d5", "--surface-solid": "#fcfbf7", "--hover": "#e3dfd2", "--text": "#000000", "--muted": "#000000", "--f-top": "#ffffff", "--f-left": "#fcfbf7", "--f-outer": "rgba(45, 62, 48, 0.22)"}},
    "gothic": {"display_name": "STORM GOTHIC", "tokens": {"--bg": "#100b14", "--bg-2": "#1a1221", "--surface-solid": "#21172b", "--hover": "#39284a", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(216, 180, 254, 0.28)", "--f-left": "rgba(216, 180, 254, 0.20)", "--f-outer": "rgba(216, 180, 254, 0.14)"}},
    "energy": {"display_name": "STORM ENERGY", "tokens": {"--bg": "#09121e", "--bg-2": "#101e30", "--surface-solid": "#15273e", "--hover": "#26456c", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(56, 189, 248, 0.34)", "--f-left": "rgba(56, 189, 248, 0.24)", "--f-outer": "rgba(14, 165, 233, 0.16)"}},
    "blade": {"display_name": "STORM BLADE", "tokens": {"--bg": "#0f1216", "--bg-2": "#181c22", "--surface-solid": "#1f252d", "--hover": "#343e4b", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(203, 213, 225, 0.26)", "--f-left": "rgba(203, 213, 225, 0.19)", "--f-outer": "rgba(203, 213, 225, 0.12)"}},
    "electro": {"display_name": "STORM ELECTRO", "tokens": {"--bg": "#061522", "--bg-2": "#0b2236", "--surface-solid": "#102d47", "--hover": "#1f4f78", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(34, 211, 238, 0.34)", "--f-left": "rgba(34, 211, 238, 0.24)", "--f-outer": "rgba(34, 211, 238, 0.16)"}},
    "fantasy": {"display_name": "STORM FANTASY", "tokens": {"--bg": "#130e24", "--bg-2": "#1d1636", "--surface-solid": "#251c45", "--hover": "#3e3070", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(234, 197, 114, 0.34)", "--f-left": "rgba(234, 197, 114, 0.24)", "--f-outer": "rgba(212, 175, 55, 0.16)"}},
    "cyberpunk_2077": {"display_name": "STORM CYBERPUNK 2077", "tokens": {"--bg": "#08070c", "--bg-2": "#14080e", "--surface-solid": "#1d0c14", "--hover": "#361524", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(252, 238, 10, 0.48)", "--f-left": "rgba(0, 240, 255, 0.38)", "--f-outer": "rgba(255, 0, 60, 0.24)"}},
    "warhammer_40k": {"display_name": "STORM WARHAMMER 40K", "tokens": {"--bg": "#0b0908", "--bg-2": "#16100e", "--surface-solid": "#1f1613", "--hover": "#382520", "--text": "#ffffff", "--muted": "#ffffff", "--f-top": "rgba(212, 175, 55, 0.48)", "--f-left": "rgba(185, 28, 28, 0.36)", "--f-outer": "rgba(212, 175, 55, 0.20)"}},
    "city": {"display_name": "STORM CITY", "tokens": {"--bg": "#b9c3d1", "--bg-2": "#a8b4c5", "--surface-solid": "#d3dce7", "--hover": "#b8c5d6", "--text": "#000000", "--muted": "#000000", "--f-top": "#e2e8f0", "--f-left": "#d3dce7", "--f-outer": "rgba(30, 41, 59, 0.34)"}},
}

FALLBACK_ICO_DARK = ["#c084fc", "#818cf8", "#38bdf8", "#22d3ee", "#2dd4bf", "#34d399", "#a3e635", "#fbbf24", "#fb923c", "#fb7185", "#f472b6"]
FALLBACK_ICO_DAY = ["#6d28d9", "#4338ca", "#0369a1", "#0e7490", "#0f766e", "#047857", "#3f6212", "#b45309", "#c2410c", "#be123c", "#be185d"]
ICO_KEYS = ["--ico-violet", "--ico-indigo", "--ico-sky", "--ico-cyan", "--ico-teal", "--ico-emerald", "--ico-lime", "--ico-amber", "--ico-orange", "--ico-rose", "--ico-pink"]


def css_to_argb_hex(val: str, default_hex: str) -> str:
    if not val:
        return default_hex
    s = val.strip()
    if s.startswith("#"):
        h = s[1:]
        if len(h) == 6:
            return "#FF" + h.upper()
        if len(h) == 8:
            return "#" + h.upper()
    m = re.match(r"rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*(?:,\s*([0-9.]+)\s*)?\)", s, re.I)
    if m:
        r, g, b = int(m.group(1)), int(m.group(2)), int(m.group(3))
        a = float(m.group(4)) if m.group(4) is not None else 1.0
        ai = max(0, min(255, int(round(a * 255.0))))
        return f"#{ai:02X}{r:02X}{g:02X}{b:02X}"
    return default_hex


def load_spec():
    if MANIFEST_PATH.is_file():
        m = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
        themes = m["themes"]
        ico_dark = [m["icon_palette_dark"][k] for k in ICO_KEYS]
        ico_day = [m["icon_palette_day"][k] for k in ICO_KEYS]
        fonts = m["fonts"]
        ver = m.get("design_system_version", "5.0.0")
        preset = m.get("approved_preset", "STORM PRISM")
        return ver, preset, themes, ico_dark, ico_day, fonts
    return (
        "5.0.0",
        "STORM PRISM",
        FALLBACK_THEMES,
        FALLBACK_ICO_DARK,
        FALLBACK_ICO_DAY,
        ["Century Gothic", "Inter Variable", "Plus Jakarta Sans", "Geist Sans", "Manrope", "Outfit", "Montserrat", "Rubik", "Orbitron", "JetBrains Mono", "Fira Code"],
    )


def render_java(package_name: str, version: str, preset: str, themes: dict, ico_dark: list, ico_day: list, fonts: list) -> str:
    theme_entries = []
    for k, meta in themes.items():
        tok = meta["tokens"]
        is_light = k in LIGHT_THEMES
        disp = meta["display_name"].replace("STORM ", "")
        f_right_def = "#420F172A" if is_light else "#B805030E"
        f_bot_def = "#5C0F172A" if is_light else "#D604020C"
        f_top = css_to_argb_hex(tok.get("--f-top"), "#FFFFFFFF" if is_light else "#47FFFFFF")
        f_left = css_to_argb_hex(tok.get("--f-left"), "#FFF8FAFC" if is_light else "#33FFFFFF")
        f_right = css_to_argb_hex(tok.get("--f-right"), f_right_def)
        f_bot = css_to_argb_hex(tok.get("--f-bot"), f_bot_def)
        f_outer = css_to_argb_hex(tok.get("--f-outer"), "#290F172A" if is_light else "#24FFFFFF")
        theme_entries.append(
            f'        new ThemePalette("{k}", "{disp}", {"true" if is_light else "false"},\n'
            f'            "{tok["--bg"]}", "{tok["--bg-2"]}", "{tok["--surface-solid"]}", "{tok["--hover"]}",\n'
            f'            "{tok["--text"]}", "{tok["--muted"]}",\n'
            f'            "{f_top}", "{f_left}", "{f_right}", "{f_bot}", "{f_outer}")'
        )

    accent_entries = [
        f'        new AccentSpec("{hx}", "{name}", "{top}", "{bot}", "{fg}")'
        for hx, name, top, bot, fg in ACCENTS
    ]
    ico_dark_str = ", ".join(f'Color.parseColor("{c}")' for c in ico_dark)
    ico_day_str = ", ".join(f'Color.parseColor("{c}")' for c in ico_day)
    fonts_str = ", ".join(f'"{f}"' for f in fonts)

    return f"""// GENERATED BY WORK/tools/sync_hyperion_theme.py - DO NOT EDIT BY HAND
package {package_name};

import android.app.AlertDialog;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Locale;

/**
 * Native Android STORM PRISM (5.0.0) Design Engine (STORM TORRENT parity).
 * Canonical Single-SSOT generated 1:1 from F:/STORM TEAM/standards/design_system_manifest.json:
 * - 13 canonical ALL CAPS themes (STORM MIDNIGHT default per DEF-038, pure #000000 light / #ffffff dark contrast)
 * - Automatic legacy v2.0.0/v3.0.0/v4.0.0 theme key & icon pack migration
 * - 13 WCAG AA accents, <=6dp controls / <=8dp panels (DEF-010/DEF-036), soft 12% focus/selection fill
 * - 5 restored STORM MONOLITH icon packs (studio_3d default, minimal, neo_enamel, vector_ink, duotone_pro, DEF-043 / Law 89)
 * - 11 Law-61 multi-color semantic --ico-* tokens (Dark + WCAG AA Light palettes)
 * - Machined angular switches (40x20dp, 5dp housing), 16x16dp 4dp checkboxes, fader SeekBars
 * - Law 80 90%x90% blurred/dimmed dialogs (API 34+ Window blur), smooth GPU focus motion, zero silent catches.
 */
public final class StormHyperVelvetTheme {{
    private static final String TAG = "StormPrism";
    public static final String DESIGN_SYSTEM_VERSION = "{version}";
    public static final String APPROVED_PRESET = "{preset}";
    public static final String DEFAULT_THEME_KEY = "midnight";
    public static final String DEFAULT_ICON_PACK = "studio_3d";
    public static final String[] ICON_PACK_IDS = new String[] {{
        "minimal",
        "studio_3d",
        "neo_enamel",
        "vector_ink",
        "duotone_pro"
    }};
    public static final String[] ICON_PACK_LABELS = new String[] {{
        "1. Простой минимал",
        "2. Цветной объем (Деталь 3D)",
        "3. Цветной бейдж (Стекло)",
        "4. Цветной вектор (Контур)",
        "5. Архитектурный дуотон"
    }};
    public static String normalizeIconPack(String raw) {{
        if (raw == null) return DEFAULT_ICON_PACK;
        String k = raw.trim().toLowerCase();
        for (String id : ICON_PACK_IDS) {{
            if (id.equals(k)) return id;
        }}
        return DEFAULT_ICON_PACK;
    }}
    public static final String DEFAULT_ACCENT_HEX = "#8b5cf6";
    public static final String DEFAULT_FONT = "Century Gothic";
    public static final int MAX_CONTROL_RADIUS_DP = 6;
    public static final int MAX_PANEL_RADIUS_DP = 8;

    public static final int BTN_FG_WHITE = Color.parseColor("#FFFFFF");
    public static final int SEM_EMERALD_TOP = Color.parseColor("#047857");
    public static final int SEM_EMERALD_BOT = Color.parseColor("#065f46");
    public static final int SEM_AMBER_TOP = Color.parseColor("#b45309");
    public static final int SEM_AMBER_BOT = Color.parseColor("#92400e");
    public static final int SEM_DANGER_TOP = Color.parseColor("#dc2626");
    public static final int SEM_DANGER_BOT = Color.parseColor("#b91c1c");

    public static final int ICO_VIOLET = 0;
    public static final int ICO_INDIGO = 1;
    public static final int ICO_SKY = 2;
    public static final int ICO_CYAN = 3;
    public static final int ICO_TEAL = 4;
    public static final int ICO_EMERALD = 5;
    public static final int ICO_LIME = 6;
    public static final int ICO_AMBER = 7;
    public static final int ICO_ORANGE = 8;
    public static final int ICO_ROSE = 9;
    public static final int ICO_PINK = 10;

    private static final int[] ICO_DARK = new int[] {{ {ico_dark_str} }};
    private static final int[] ICO_DAY = new int[] {{ {ico_day_str} }};

    public static final String[] FONT_FAMILIES = new String[] {{ {fonts_str} }};

    public static final class ThemePalette {{
        public final String key;
        public final String displayName;
        public final boolean isDay;
        public final String bgHex;
        public final String bg2Hex;
        public final String surfaceHex;
        public final String hoverHex;
        public final String textHex;
        public final String mutedHex;
        public final int bg;
        public final int bg2;
        public final int surfaceSolid;
        public final int hover;
        public final int text;
        public final int muted;
        public final int facetTop;
        public final int facetLeft;
        public final int facetRight;
        public final int facetBot;
        public final int facetOuter;

        ThemePalette(
                String key, String displayName, boolean isDay,
                String bgHex, String bg2Hex, String surfaceHex, String hoverHex,
                String textHex, String mutedHex,
                String fTop, String fLeft, String fRight, String fBot, String fOuter) {{
            this.key = key;
            this.displayName = displayName;
            this.isDay = isDay;
            this.bgHex = bgHex;
            this.bg2Hex = bg2Hex;
            this.surfaceHex = surfaceHex;
            this.hoverHex = hoverHex;
            this.textHex = textHex;
            this.mutedHex = mutedHex;
            this.bg = Color.parseColor(bgHex);
            this.bg2 = Color.parseColor(bg2Hex);
            this.surfaceSolid = Color.parseColor(surfaceHex);
            this.hover = Color.parseColor(hoverHex);
            this.text = Color.parseColor(textHex);
            this.muted = Color.parseColor(mutedHex);
            this.facetTop = Color.parseColor(fTop);
            this.facetLeft = Color.parseColor(fLeft);
            this.facetRight = Color.parseColor(fRight);
            this.facetBot = Color.parseColor(fBot);
            this.facetOuter = Color.parseColor(fOuter);
        }}

        public int iconColor(int tokenIndex) {{
            int idx = (tokenIndex >= 0 && tokenIndex < ICO_DARK.length) ? tokenIndex : ICO_VIOLET;
            return isDay ? ICO_DAY[idx] : ICO_DARK[idx];
        }}

        public int successColor() {{
            return iconColor(ICO_EMERALD);
        }}

        public int warningColor() {{
            if ("city".equals(key)) return Color.parseColor("#78350F");
            return iconColor(ICO_AMBER);
        }}

        public int dangerColor() {{
            return iconColor(ICO_ROSE);
        }}

        public int statusTextColor(int darkColor, int dayColor) {{
            return isDay ? dayColor : darkColor;
        }}
    }}

    public static final class AccentSpec {{
        public final String hex;
        public final String name;
        public final String btnTopHex;
        public final String btnBotHex;
        public final int color;
        public final int btnTop;
        public final int btnBot;
        public final int btnFg;

        AccentSpec(String hex, String name, String btnTopHex, String btnBotHex, String btnFgHex) {{
            this.hex = hex;
            this.name = name;
            this.btnTopHex = btnTopHex;
            this.btnBotHex = btnBotHex;
            this.color = Color.parseColor(hex);
            this.btnTop = Color.parseColor(btnTopHex);
            this.btnBot = Color.parseColor(btnBotHex);
            this.btnFg = Color.parseColor(btnFgHex);
        }}

        public int readableAccentText(ThemePalette p) {{
            return p.isDay ? btnTop : color;
        }}
    }}

    public static final ThemePalette[] THEMES = new ThemePalette[] {{
{",\n".join(theme_entries)}
    }};

    public static final AccentSpec[] ACCENTS = new AccentSpec[] {{
{",\n".join(accent_entries)}
    }};

    private StormHyperVelvetTheme() {{
    }}

    /**
     * Normalize legacy theme keys to STORM MONOLITH (4.0.0) canonical keys.
     */
    public static String migrateThemeKey(String raw) {{
        if (raw == null) return DEFAULT_THEME_KEY;
        String k = raw.trim().toLowerCase();
        if ("dark".equals(k)) return "night";
        if ("elemental".equals(k)) return "elements";
        if ("storm".equals(k)) return "day";
        if ("cyberpunk".equals(k)) return "cyberpunk_2077";
        if ("warhammer".equals(k)) return "warhammer_40k";
        for (ThemePalette t : THEMES) {{
            if (t.key.equals(k)) return t.key;
        }}
        return DEFAULT_THEME_KEY;
    }}

    public static ThemePalette getTheme(String key) {{
        String norm = migrateThemeKey(key);
        for (ThemePalette t : THEMES) {{
            if (t.key.equals(norm)) {{
                return t;
            }}
        }}
        return THEMES[0];
    }}

    public static AccentSpec getAccent(String hex) {{
        if (hex != null) {{
            String trim = hex.trim();
            for (AccentSpec a : ACCENTS) {{
                if (a.hex.equalsIgnoreCase(trim)) {{
                    return a;
                }}
            }}
        }}
        return ACCENTS[0];
    }}

    public static String[] getThemeDisplayNames() {{
        String[] out = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++) {{
            out[i] = THEMES[i].displayName;
        }}
        return out;
    }}

    public static String[] getAccentDisplayNames() {{
        String[] out = new String[ACCENTS.length];
        for (int i = 0; i < ACCENTS.length; i++) {{
            out[i] = ACCENTS[i].name + " (" + ACCENTS[i].hex.toUpperCase() + ")";
        }}
        return out;
    }}

    public static int getThemeIndex(String key) {{
        String norm = migrateThemeKey(key);
        for (int i = 0; i < THEMES.length; i++) {{
            if (THEMES[i].key.equals(norm)) return i;
        }}
        return 0;
    }}

    public static int getAccentIndex(String hex) {{
        if (hex != null) {{
            for (int i = 0; i < ACCENTS.length; i++) {{
                if (ACCENTS[i].hex.equalsIgnoreCase(hex.trim())) return i;
            }}
        }}
        return 0;
    }}

    public static int getDialogThemeRes(ThemePalette p) {{
        return (p != null && p.isDay)
                ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Dialog_Alert;
    }}

    public static AlertDialog.Builder themedDialog(Context ctx, ThemePalette p) {{
        return new AlertDialog.Builder(ctx, getDialogThemeRes(p));
    }}

    /**
     * Law 80 (DEF-030) + Law 88 (DEF-042): Apply 90% x 90% proportional sizing, dim behind, specular rim,
     * and API 31+/34+ blur (>= 10px floor).
     */
    public static void stylePrismDialog(AlertDialog dialog, ThemePalette p) {{
        if (dialog == null) return;
        Window w = dialog.getWindow();
        if (w == null) return;
        Context ctx = dialog.getContext();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int targetW = Math.round(dm.widthPixels * 0.90f);
        int targetH = Math.round(dm.heightPixels * 0.90f);
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        WindowManager.LayoutParams lp = w.getAttributes();
        lp.dimAmount = (p != null && p.isDay) ? 0.34f : 0.68f;
        lp.width = Math.max(dp(ctx, 320), targetW);
        lp.height = WindowManager.LayoutParams.WRAP_CONTENT;
        lp.gravity = Gravity.CENTER;
        w.setAttributes(lp);
        if (p != null) {{
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.RECTANGLE);
            bg.setCornerRadius(dp(ctx, MAX_PANEL_RADIUS_DP));
            bg.setColor(withAlpha(p.surfaceSolid, p.isDay ? 236 : 226));
            bg.setStroke(dp(ctx, 1), p.isDay ? withAlpha(Color.parseColor("#0F172A"), 46) : withAlpha(Color.WHITE, 56));
            w.setBackgroundDrawable(bg);
        }} else {{
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        }}
        if (Build.VERSION.SDK_INT >= 31) {{
            try {{
                int blurPx = Math.max(dp(ctx, 12), dp(ctx, 22));
                w.setBackgroundBlurRadius(blurPx);
                w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
                lp.setBlurBehindRadius(blurPx);
                w.setAttributes(lp);
            }} catch (Throwable err) {{
                Log.w(TAG, "Dialog blur unavailable: " + err.getMessage());
            }}
        }}
        View decor = w.getDecorView();
        if (decor != null) {{
            decor.setMinimumHeight(Math.min(dp(ctx, 240), targetH));
        }}
    }}

    public static void styleMonolithDialog(AlertDialog dialog, ThemePalette p) {{
        stylePrismDialog(dialog, p);
    }}

    private static final DecelerateInterpolator FOCUS_INTERPOLATOR = new DecelerateInterpolator();

    /**
     * Smooth GPU-only focus animation (120ms scale + elevation) for TV D-pad ergonomics (Law 85 / Law 88).
     */
    public static void attachFocusMotion(final View v, final boolean reducedMotion) {{
        if (v == null || reducedMotion) return;
        final View.OnFocusChangeListener prev = v.getOnFocusChangeListener();
        final float liftPx = dp(v.getContext(), 4);
        v.setOnFocusChangeListener((view, hasFocus) -> {{
            if (prev != null) prev.onFocusChange(view, hasFocus);
            view.animate().cancel();
            view.animate()
                    .scaleX(hasFocus ? 1.03f : 1.0f)
                    .scaleY(hasFocus ? 1.03f : 1.0f)
                    .translationZ(hasFocus ? liftPx : 0f)
                    .setDuration(120L)
                    .setInterpolator(FOCUS_INTERPOLATOR)
                    .start();
        }});
    }}

    private static final Locale INITIAL_OS_LOCALE = Locale.getDefault();

    /**
     * Apply explicit STORM ecosystem language preference (when not "auto") to an Activity base Context.
     * Reads SharedPreferences first (written synchronously) so recreate() immediately sees new language.
     */
    public static Context wrapLocaleContext(Context base) {{
        if (base == null) return null;
        try {{
            String lang = "";
            try {{
                android.content.SharedPreferences sp = base.getSharedPreferences("storm_ecosystem_profile", Context.MODE_PRIVATE);
                if (sp != null) {{
                    String pLang = sp.getString("language", "");
                    if (pLang != null) lang = pLang.trim();
                }}
            }} catch (Throwable spErr) {{
                Log.w(TAG, "wrapLocaleContext prefs fallback: " + spErr.getMessage());
            }}
            if (lang.isEmpty()) {{
                File profileFile = new File(base.getFilesDir(), "ecosystem_profile.json");
                if (profileFile.isFile()) {{
                    byte[] buf = new byte[(int) Math.min(profileFile.length(), 4096L)];
                    try (java.io.FileInputStream fis = new java.io.FileInputStream(profileFile)) {{
                        int n = fis.read(buf);
                        if (n > 0) {{
                            String raw = new String(buf, 0, n, java.nio.charset.StandardCharsets.UTF_8);
                            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\\"language\\\"\\\\s*:\\\\s*\\\"([^\\\"]+)\\\"").matcher(raw);
                            if (m.find()) lang = m.group(1).trim();
                        }}
                    }}
                }}
            }}
            Locale loc;
            if (lang.isEmpty() || "auto".equalsIgnoreCase(lang)) {{
                loc = INITIAL_OS_LOCALE != null ? INITIAL_OS_LOCALE : Locale.getDefault();
                Locale.setDefault(loc);
                if (lang.isEmpty() || "auto".equalsIgnoreCase(lang)) {{
                    Configuration cfgAuto = new Configuration(base.getResources().getConfiguration());
                    cfgAuto.setLocale(loc);
                    cfgAuto.setLayoutDirection(loc);
                    return base.createConfigurationContext(cfgAuto);
                }}
            }}
            loc = Locale.forLanguageTag(lang);
            if (loc == null || loc.getLanguage().isEmpty()) return base;
            Locale.setDefault(loc);
            Configuration cfg = new Configuration(base.getResources().getConfiguration());
            cfg.setLocale(loc);
            cfg.setLayoutDirection(loc);
            return base.createConfigurationContext(cfg);
        }} catch (Throwable err) {{
            Log.w(TAG, "wrapLocaleContext fallback: " + err.getMessage());
            return base;
        }}
    }}

    /**
     * Adapt icon well styling across the 5 restored STORM MONOLITH icon packs (DEF-043 / Law 89).
     */
    public static GradientDrawable stylePrismIconWell(Context ctx, ThemePalette p, String iconPack, int icoColor, int radiusDp) {{
        int r = dp(ctx, clampControlRadiusDp(radiusDp));
        String pk = normalizeIconPack(iconPack);
        int topAlpha = p.isDay ? 52 : 76;
        int botAlpha = p.isDay ? 18 : 26;
        int strokeAlpha = p.isDay ? 120 : 145;
        int topColor = withAlpha(icoColor, topAlpha);
        int botColor = withAlpha(icoColor, botAlpha);
        int strokeColor = withAlpha(icoColor, strokeAlpha);
        GradientDrawable.Orientation orient = GradientDrawable.Orientation.TL_BR;
        if ("minimal".equals(pk)) {{
            topColor = p.isDay ? withAlpha(Color.parseColor("#0F172A"), 14) : withAlpha(Color.WHITE, 18);
            botColor = topColor;
            strokeColor = p.isDay ? withAlpha(Color.parseColor("#0F172A"), 42) : withAlpha(Color.WHITE, 46);
        }} else if ("neo_enamel".equals(pk)) {{
            orient = GradientDrawable.Orientation.TOP_BOTTOM;
            topColor = withAlpha(Color.WHITE, p.isDay ? 175 : 78);
            botColor = withAlpha(icoColor, p.isDay ? 68 : 112);
            strokeColor = withAlpha(Color.WHITE, p.isDay ? 190 : 132);
        }} else if ("vector_ink".equals(pk)) {{
            topColor = Color.TRANSPARENT;
            botColor = Color.TRANSPARENT;
            strokeColor = withAlpha(icoColor, 200);
        }} else if ("duotone_pro".equals(pk)) {{
            topColor = withAlpha(Color.parseColor("#94A3B8"), p.isDay ? 44 : 52);
            botColor = withAlpha(Color.parseColor("#475569"), p.isDay ? 22 : 34);
            strokeColor = withAlpha(Color.parseColor("#94A3B8"), 120);
        }}
        GradientDrawable gd = new GradientDrawable(orient, new int[] {{ topColor, botColor }});
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(r);
        gd.setStroke(Math.max(1, dp(ctx, "vector_ink".equals(pk) ? 2 : 1)), strokeColor);
        return gd;
    }}

    /**
     * Dynamically adapt Android icon rendering across the 5 restored STORM MONOLITH packs:
     * - minimal: clean monochrome semantic tint (matches progMinimal; used with negative-space min_qs_* drawables)
     * - duotone_pro: zero-offset desaturated blend toward icoColor (preserves dark bezels and crisp white highlights)
     * - studio_3d / neo_enamel / vector_ink: full vibrant multi-layer STORM MONOLITH colors
     */
    public static void applyIconPackFilter(
            android.widget.ImageView iv, ThemePalette p, String iconPack, int icoColor) {{
        if (iv == null) return;
        String pk = normalizeIconPack(iconPack);
        if ("minimal".equals(pk)) {{
            int tint = (p != null && p.isDay) ? withAlpha(icoColor, 255) : icoColor;
            iv.setColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_IN);
        }} else if ("duotone_pro".equals(pk)) {{
            float r = Color.red(icoColor) / 255.0f;
            float g = Color.green(icoColor) / 255.0f;
            float b = Color.blue(icoColor) / 255.0f;
            float k = (p != null && p.isDay) ? 0.42f : 0.36f;
            android.graphics.ColorMatrix desat = new android.graphics.ColorMatrix();
            desat.setSaturation(0.24f);
            android.graphics.ColorMatrix tint = new android.graphics.ColorMatrix(new float[] {{
                1f - k + k * (0.45f + 0.55f * r), 0f, 0f, 0f, 0f,
                0f, 1f - k + k * (0.45f + 0.55f * g), 0f, 0f, 0f,
                0f, 0f, 1f - k + k * (0.45f + 0.55f * b), 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            }});
            desat.postConcat(tint);
            iv.setColorFilter(new android.graphics.ColorMatrixColorFilter(desat));
        }} else {{
            iv.clearColorFilter();
        }}
    }}

    public static boolean isReducedMotion(Context ctx) {{
        try {{
            float scale = Settings.Global.getFloat(
                    ctx.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
            return scale <= 0.0f;
        }} catch (Throwable err) {{
            Log.w(TAG, "isReducedMotion failed: " + err.getMessage());
            return false;
        }}
    }}

    public static void performHaptic(View v, boolean confirm) {{
        if (v == null) return;
        try {{
            v.performHapticFeedback(
                    confirm ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.VIRTUAL_KEY);
        }} catch (Throwable err) {{
            Log.w(TAG, "performHaptic failed: " + err.getMessage());
        }}
    }}

    public static int withAlpha(int color, int alpha) {{
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }}

    public static int dp(Context ctx, int v) {{
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }}

    public static int clampControlRadiusDp(int radiusDp) {{
        return Math.max(0, Math.min(MAX_CONTROL_RADIUS_DP, radiusDp));
    }}

    public static int clampPanelRadiusDp(int radiusDp) {{
        return Math.max(0, Math.min(MAX_PANEL_RADIUS_DP, radiusDp));
    }}

    public static Typeface resolveTypeface(String fontName, boolean bold) {{
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        if (fontName != null) {{
            String f = fontName.toLowerCase();
            if (f.contains("mono") || f.contains("code")) {{
                return Typeface.create(Typeface.MONOSPACE, style);
            }}
        }}
        return Typeface.create(Typeface.SANS_SERIF, style);
    }}

    /**
     * Atomic file write helper shared across StormUpdater / StormTvKeyboard.
     */
    public static void writeAtomically(File target, byte[] data) throws IOException {{
        File parent = target.getParentFile();
        if (parent != null && !parent.isDirectory()) {{
            parent.mkdirs();
        }}
        File tmp = new File(parent, target.getName() + ".tmp");
        try (FileOutputStream fos = new FileOutputStream(tmp)) {{
            fos.write(data);
            fos.flush();
            try {{
                fos.getFD().sync();
            }} catch (Throwable err) {{
                Log.w(TAG, "fsync skipped for " + tmp.getName() + ": " + err.getMessage());
            }}
        }}
        if (!tmp.renameTo(target)) {{
            try (FileOutputStream fos = new FileOutputStream(target)) {{
                fos.write(data);
                fos.flush();
            }}
            tmp.delete();
        }}
    }}

    /**
     * Thin 1dp visible faceted bevel panel (clamped <=8dp per DEF-010, zero glare overlay).
     */
    public static Drawable makeFacetCardStatic(Context ctx, ThemePalette p, int radiusDp) {{
        int r = dp(ctx, clampPanelRadiusDp(radiusDp));
        int px1 = Math.max(1, dp(ctx, 1));

        GradientDrawable outerShadow = new GradientDrawable();
        outerShadow.setShape(GradientDrawable.RECTANGLE);
        outerShadow.setCornerRadius(r);
        outerShadow.setColor(p.facetBot);

        GradientDrawable topBevel = new GradientDrawable();
        topBevel.setShape(GradientDrawable.RECTANGLE);
        topBevel.setCornerRadius(r);
        topBevel.setColor(p.facetTop);

        GradientDrawable body = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] {{ p.surfaceSolid, p.bg2 }});
        body.setShape(GradientDrawable.RECTANGLE);
        body.setCornerRadius(Math.max(1, r - px1));
        body.setStroke(px1, p.facetOuter);

        LayerDrawable ld = new LayerDrawable(new Drawable[] {{ outerShadow, topBevel, body }});
        ld.setLayerInset(0, px1, px1, 0, 0);
        ld.setLayerInset(1, 0, 0, px1, px1);
        ld.setLayerInset(2, px1, px1, px1, px1);
        return ld;
    }}

    /**
     * Interactive STORM HYPERION 2026 field/button (<=6dp radius, soft ~13% translucent active fill).
     */
    public static StateListDrawable makeVelvetFieldDrawable(Context ctx, ThemePalette p, AccentSpec a, int radiusDp) {{
        int clamped = clampControlRadiusDp(radiusDp);
        int r = dp(ctx, clamped);
        int px1 = Math.max(1, dp(ctx, 1));
        int focusStroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setCornerRadius(r);
        pressed.setColor(withAlpha(a.color, p.isDay ? 44 : 56));
        pressed.setStroke(focusStroke, a.readableAccentText(p));

        GradientDrawable focused = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] {{ p.hover, p.surfaceSolid }});
        focused.setCornerRadius(r);
        focused.setStroke(focusStroke, a.readableAccentText(p));

        GradientDrawable selected = new GradientDrawable();
        selected.setCornerRadius(r);
        selected.setColor(withAlpha(a.color, p.isDay ? 32 : 36));
        selected.setStroke(Math.max(px1, dp(ctx, 2)), a.readableAccentText(p));

        Drawable normal = makeFacetCardStatic(ctx, p, clamped);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] {{ android.R.attr.state_pressed }}, pressed);
        sld.addState(new int[] {{ android.R.attr.state_focused }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_activated }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_hovered }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_selected }}, selected);
        sld.addState(new int[] {{}}, normal);
        return sld;
    }}

    /**
     * Harmonized jewel CTA button (<=6dp radius, strictly paired with #FFFFFF text).
     */
    public static StateListDrawable makeJewelButtonDrawable(
            Context ctx, ThemePalette p, int topColor, int botColor, int radiusDp) {{
        int r = dp(ctx, clampControlRadiusDp(radiusDp));
        int px1 = Math.max(1, dp(ctx, 1));
        int focusStroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {{ botColor, topColor }});
        pressed.setCornerRadius(r);
        pressed.setStroke(focusStroke, Color.WHITE);

        GradientDrawable focused = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {{ topColor, botColor }});
        focused.setCornerRadius(r);
        focused.setStroke(focusStroke, p.isDay ? p.text : Color.WHITE);

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {{ topColor, botColor }});
        normal.setCornerRadius(r);
        normal.setStroke(px1, withAlpha(Color.WHITE, 64));

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] {{ android.R.attr.state_pressed }}, pressed);
        sld.addState(new int[] {{ android.R.attr.state_focused }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_activated }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_hovered }}, focused);
        sld.addState(new int[] {{}}, normal);
        return sld;
    }}

    public static StateListDrawable makeListSelectorDrawable(Context ctx, ThemePalette p, AccentSpec a, int radiusDp) {{
        int r = dp(ctx, clampControlRadiusDp(radiusDp));
        int stroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setCornerRadius(r);
        pressed.setColor(withAlpha(a.color, 44));
        pressed.setStroke(stroke, a.readableAccentText(p));

        GradientDrawable focused = new GradientDrawable();
        focused.setCornerRadius(r);
        focused.setColor(withAlpha(a.color, p.isDay ? 28 : 36));
        focused.setStroke(stroke, a.readableAccentText(p));

        GradientDrawable transparent = new GradientDrawable();
        transparent.setColor(Color.TRANSPARENT);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] {{ android.R.attr.state_pressed }}, pressed);
        sld.addState(new int[] {{ android.R.attr.state_focused }}, focused);
        sld.addState(new int[] {{ android.R.attr.state_selected }}, focused);
        sld.addState(new int[] {{}}, transparent);
        return sld;
    }}

    public static GradientDrawable makeIconWellDrawable(Context ctx, ThemePalette p, int icoColor, int radiusDp) {{
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, clampControlRadiusDp(radiusDp)));
        gd.setColor(withAlpha(icoColor, p.isDay ? 32 : 42));
        gd.setStroke(Math.max(1, dp(ctx, 1)), withAlpha(icoColor, p.isDay ? 120 : 145));
        return gd;
    }}

    public static GradientDrawable makeMonolithInputDrawable(Context ctx, ThemePalette p, int radiusDp) {{
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, clampControlRadiusDp(radiusDp)));
        gd.setColor(p.isDay ? Color.parseColor("#FFFFFF") : Color.parseColor("#E606090F"));
        gd.setStroke(Math.max(1, dp(ctx, 1)), p.facetOuter);
        return gd;
    }}

    public static GradientDrawable makeMonolithSwitchTrack(Context ctx, ThemePalette p, AccentSpec a, boolean on) {{
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, 5));
        if (on) {{
            gd.setColor(withAlpha(a.color, 210));
            gd.setStroke(Math.max(1, dp(ctx, 1)), a.color);
        }} else {{
            gd.setColor(p.isDay ? Color.parseColor("#240F172A") : Color.parseColor("#E606090F"));
            gd.setStroke(Math.max(1, dp(ctx, 1)), p.facetOuter);
        }}
        return gd;
    }}

    public static GradientDrawable makePillDrawable(Context ctx, ThemePalette p, int accentColor, int radiusDp) {{
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, clampControlRadiusDp(radiusDp)));
        gd.setColor(withAlpha(accentColor, p.isDay ? 28 : 36));
        gd.setStroke(Math.max(1, dp(ctx, 1)), accentColor);
        return gd;
    }}
}}
"""


def main():
    check_only = "--check" in sys.argv
    ver, preset, themes, ico_dark, ico_day, fonts = load_spec()
    drift = []
    for pkg, out_path in TARGETS:
        src = render_java(pkg, ver, preset, themes, ico_dark, ico_day, fonts)
        if check_only:
            cur = out_path.read_text(encoding="utf-8") if out_path.is_file() else ""
            if cur != src:
                drift.append(str(out_path))
        else:
            out_path.parent.mkdir(parents=True, exist_ok=True)
            out_path.write_text(src, encoding="utf-8")
            print(f"OK generated {out_path} ({len(src):,} B, v{ver}, {preset}, {len(themes)} themes)")
    if check_only:
        if drift:
            print("DRIFT detected in:", drift, file=sys.stderr)
            sys.exit(1)
        print(f"OK SSOT check PASS ({len(TARGETS)} files match v{ver}, {preset}, {len(themes)} themes)")


if __name__ == "__main__":
    main()
