package com.storm.atvupdater;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.HapticFeedbackConstants;
import android.view.View;

/**
 * Native Android STORM HYPER VELVET 2.0.0 (STORM AURORA FLUID NEXT) Design Engine.
 * Canonical SSOT synchronized 1:1 with F:\STORM TEAM\standards\design_system_manifest.json:
 * - 9 ALL CAPS themes (MIDNIGHT default..STORM, including high-contrast DAY)
 * - 13 canonical accents with harmonized jewel button gradients (#FFFFFF foreground, WCAG AA >=4.5:1)
 * - Thin 1dp visible faceted bevels with zero glare overlays
 * - 11 Law-61 multi-color semantic --ico-* tokens (Dark + WCAG AA DAY palettes)
 * - 11 STORM font family identifiers (Century Gothic default)
 * - Native prefers-reduced-motion (ANIMATOR_DURATION_SCALE) and haptic feedback helpers
 */
public final class StormHyperVelvetTheme {
    public static final String DESIGN_SYSTEM_VERSION = "2.0.0";
    public static final String DEFAULT_THEME_KEY = "midnight";
    public static final String DEFAULT_ACCENT_HEX = "#8b5cf6";
    public static final String DEFAULT_FONT = "Century Gothic";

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

    private static final int[] ICO_DARK = new int[] { Color.parseColor("#c084fc"), Color.parseColor("#818cf8"), Color.parseColor("#38bdf8"), Color.parseColor("#22d3ee"), Color.parseColor("#2dd4bf"), Color.parseColor("#34d399"), Color.parseColor("#a3e635"), Color.parseColor("#fbbf24"), Color.parseColor("#fb923c"), Color.parseColor("#fb7185"), Color.parseColor("#f472b6") };
    private static final int[] ICO_DAY = new int[] { Color.parseColor("#6d28d9"), Color.parseColor("#4338ca"), Color.parseColor("#0369a1"), Color.parseColor("#0e7490"), Color.parseColor("#0f766e"), Color.parseColor("#047857"), Color.parseColor("#3f6212"), Color.parseColor("#b45309"), Color.parseColor("#c2410c"), Color.parseColor("#be123c"), Color.parseColor("#be185d") };

    public static final String[] FONT_FAMILIES = new String[] { "Century Gothic", "Inter Variable", "Plus Jakarta Sans", "Geist Sans", "Manrope", "Outfit", "Montserrat", "Rubik", "Orbitron", "JetBrains Mono", "Fira Code" };

    public static final class ThemePalette {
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
                String fTop, String fLeft, String fRight, String fBot, String fOuter) {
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
        }

        public int iconColor(int tokenIndex) {
            int idx = (tokenIndex >= 0 && tokenIndex < ICO_DARK.length) ? tokenIndex : ICO_VIOLET;
            return isDay ? ICO_DAY[idx] : ICO_DARK[idx];
        }

        public int successColor() {
            return iconColor(ICO_EMERALD);
        }

        public int warningColor() {
            return iconColor(ICO_AMBER);
        }

        public int dangerColor() {
            return iconColor(ICO_ROSE);
        }

        public int statusTextColor(int darkColor, int dayColor) {
            return isDay ? dayColor : darkColor;
        }
    }

    public static final class AccentSpec {
        public final String hex;
        public final String name;
        public final String btnTopHex;
        public final String btnBotHex;
        public final int color;
        public final int btnTop;
        public final int btnBot;
        public final int btnFg;

        AccentSpec(String hex, String name, String btnTopHex, String btnBotHex, String btnFgHex) {
            this.hex = hex;
            this.name = name;
            this.btnTopHex = btnTopHex;
            this.btnBotHex = btnBotHex;
            this.color = Color.parseColor(hex);
            this.btnTop = Color.parseColor(btnTopHex);
            this.btnBot = Color.parseColor(btnBotHex);
            this.btnFg = Color.parseColor(btnFgHex);
        }

        public int readableAccentText(ThemePalette p) {
            return p.isDay ? btnTop : color;
        }
    }

    public static final ThemePalette[] THEMES = new ThemePalette[] {

        new ThemePalette("midnight", "MIDNIGHT", false,
            "#0d0b18", "#141026", "#191330", "#2e2652",
            "#f8fafc", "#b5a9d8",
            "#4CDACEFF", "#38DACEFF",
            "#B805030E", "#D604020C",
            "#1FB4A6F5"),
        new ThemePalette("night", "NIGHT", false,
            "#040508", "#0a0d14", "#101520", "#1e283e",
            "#eef2fa", "#9aa7c2",
            "#47B0C6F0", "#33B0C6F0",
            "#B805030E", "#D604020C",
            "#1F9AB2E0"),
        new ThemePalette("dark", "DARK", false,
            "#111318", "#191c22", "#1d2028", "#2b303c",
            "#f4f4f6", "#a1a7b3",
            "#42DAE0EC", "#30DAE0EC",
            "#B805030E", "#D604020C",
            "#1CC8D0E0"),
        new ThemePalette("day", "DAY", true,
            "#f4f6fb", "#e9eef7", "#ffffff", "#e3e9f5",
            "#0f172a", "#334155",
            "#FFFFFFFF", "#FFF8FAFC",
            "#47334155", "#5C1E293B",
            "#240F172A"),
        new ThemePalette("fantasy", "FANTASY", false,
            "#0e1324", "#1a1530", "#1c1836", "#35295c",
            "#fef9c3", "#cbb8de",
            "#57EBC65C", "#3DEBC65C",
            "#B805030E", "#D604020C",
            "#24D4AF37"),
        new ThemePalette("cyberpunk", "CYBERPUNK", false,
            "#0b0a10", "#151026", "#180f2c", "#2a1847",
            "#f8fafc", "#7dd3fc",
            "#5C00F0FF", "#3D00F0FF",
            "#B805030E", "#D604020C",
            "#24FCEE09"),
        new ThemePalette("warhammer", "WARHAMMER 40K", false,
            "#0c0a08", "#191410", "#211a16", "#382c24",
            "#fef3c7", "#bda98c",
            "#57DAA53A", "#38DAA53A",
            "#B805030E", "#D604020C",
            "#24CA8A04"),
        new ThemePalette("elemental", "ELEMENTAL", false,
            "#091318", "#102028", "#11242d", "#1b3846",
            "#effafd", "#8fc1cf",
            "#5738BDF8", "#3D2DD4BF",
            "#B805030E", "#D604020C",
            "#240EA5E9"),
        new ThemePalette("storm", "STORM", false,
            "#070b1a", "#101936", "#111e40", "#1d3162",
            "#f1f5ff", "#9eb4e4",
            "#575EEAFF", "#47A78BFA",
            "#B805030E", "#D604020C",
            "#2622D3EE")
    };

    public static final AccentSpec[] ACCENTS = new AccentSpec[] {

        new AccentSpec("#8b5cf6", "Violet", "#7c3aed", "#6d28d9", "#ffffff"),
        new AccentSpec("#06b6d4", "Cyan", "#0e7490", "#155e75", "#ffffff"),
        new AccentSpec("#3b82f6", "Blue", "#2563eb", "#1d4ed8", "#ffffff"),
        new AccentSpec("#6366f1", "Indigo", "#4f46e5", "#4338ca", "#ffffff"),
        new AccentSpec("#14b8a6", "Teal", "#0f766e", "#115e59", "#ffffff"),
        new AccentSpec("#10b981", "Emerald", "#047857", "#065f46", "#ffffff"),
        new AccentSpec("#84cc16", "Lime", "#4d7c0f", "#3f6212", "#ffffff"),
        new AccentSpec("#f59e0b", "Amber", "#b45309", "#92400e", "#ffffff"),
        new AccentSpec("#f97316", "Orange", "#c2410c", "#9a3412", "#ffffff"),
        new AccentSpec("#ef4444", "Crimson", "#dc2626", "#b91c1c", "#ffffff"),
        new AccentSpec("#f43f5e", "Rose", "#e11d48", "#be123c", "#ffffff"),
        new AccentSpec("#ec4899", "Pink", "#db2777", "#be185d", "#ffffff"),
        new AccentSpec("#e2e8f0", "Platinum", "#475569", "#334155", "#ffffff")
    };

    private StormHyperVelvetTheme() {
    }

    public static ThemePalette getTheme(String key) {
        if (key != null) {
            for (ThemePalette t : THEMES) {
                if (t.key.equalsIgnoreCase(key.trim())) {
                    return t;
                }
            }
        }
        return THEMES[0];
    }

    public static AccentSpec getAccent(String hex) {
        if (hex != null) {
            for (AccentSpec a : ACCENTS) {
                if (a.hex.equalsIgnoreCase(hex.trim())) {
                    return a;
                }
            }
        }
        return ACCENTS[0];
    }

    public static String[] getThemeDisplayNames() {
        String[] out = new String[THEMES.length];
        for (int i = 0; i < THEMES.length; i++) {
            out[i] = THEMES[i].displayName;
        }
        return out;
    }

    public static String[] getAccentDisplayNames() {
        String[] out = new String[ACCENTS.length];
        for (int i = 0; i < ACCENTS.length; i++) {
            out[i] = ACCENTS[i].name + " (" + ACCENTS[i].hex.toUpperCase() + ")";
        }
        return out;
    }

    public static int getThemeIndex(String key) {
        for (int i = 0; i < THEMES.length; i++) {
            if (THEMES[i].key.equalsIgnoreCase(key)) return i;
        }
        return 0;
    }

    public static int getAccentIndex(String hex) {
        for (int i = 0; i < ACCENTS.length; i++) {
            if (ACCENTS[i].hex.equalsIgnoreCase(hex)) return i;
        }
        return 0;
    }

    public static int getDialogThemeRes(ThemePalette p) {
        return p.isDay
                ? android.R.style.Theme_DeviceDefault_Light_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Dialog_Alert;
    }

    public static boolean isReducedMotion(Context ctx) {
        try {
            float scale = Settings.Global.getFloat(
                    ctx.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f);
            return scale <= 0.0f;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void performHaptic(View v, boolean confirm) {
        if (v == null) return;
        try {
            v.performHapticFeedback(
                    confirm ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.VIRTUAL_KEY,
                    HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING);
        } catch (Throwable ignored) {
        }
    }

    public static int withAlpha(int color, int alpha) {
        return Color.argb(Math.max(0, Math.min(255, alpha)), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }

    public static Typeface resolveTypeface(String fontName, boolean bold) {
        int style = bold ? Typeface.BOLD : Typeface.NORMAL;
        if (fontName != null) {
            String f = fontName.toLowerCase();
            if (f.contains("mono") || f.contains("code")) {
                return Typeface.create(Typeface.MONOSPACE, style);
            }
        }
        return Typeface.create(Typeface.SANS_SERIF, style);
    }

    /**
     * Thin 1dp visible faceted bevel card/field without any white-glare overlay.
     */
    public static Drawable makeFacetCardStatic(Context ctx, ThemePalette p, int radiusDp) {
        int r = dp(ctx, radiusDp);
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
                new int[] { p.surfaceSolid, p.bg2 });
        body.setShape(GradientDrawable.RECTANGLE);
        body.setCornerRadius(Math.max(1, r - px1));
        body.setStroke(px1, p.facetOuter);

        LayerDrawable ld = new LayerDrawable(new Drawable[] { outerShadow, topBevel, body });
        ld.setLayerInset(0, px1, px1, 0, 0);
        ld.setLayerInset(1, 0, 0, px1, px1);
        ld.setLayerInset(2, px1, px1, px1, px1);
        return ld;
    }

    /**
     * Interactive STORM HYPER VELVET 2.0.0 card / neutral button with 1dp bevel and velvet accent focus.
     */
    public static StateListDrawable makeVelvetFieldDrawable(Context ctx, ThemePalette p, AccentSpec a, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int px1 = Math.max(1, dp(ctx, 1));
        int focusStroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { a.btnTop, a.btnBot });
        pressed.setCornerRadius(r);
        pressed.setStroke(focusStroke, p.isDay ? a.btnBot : Color.WHITE);

        GradientDrawable focused = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { p.hover, p.surfaceSolid });
        focused.setCornerRadius(r);
        focused.setStroke(focusStroke, a.readableAccentText(p));

        GradientDrawable selected = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[] { withAlpha(a.color, p.isDay ? 38 : 48), p.surfaceSolid });
        selected.setCornerRadius(r);
        selected.setStroke(Math.max(px1, dp(ctx, 2)), a.readableAccentText(p));

        Drawable normal = makeFacetCardStatic(ctx, p, radiusDp);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] { android.R.attr.state_pressed }, pressed);
        sld.addState(new int[] { android.R.attr.state_focused }, focused);
        sld.addState(new int[] { android.R.attr.state_activated }, focused);
        sld.addState(new int[] { android.R.attr.state_hovered }, focused);
        sld.addState(new int[] { android.R.attr.state_selected }, selected);
        sld.addState(new int[] {}, normal);
        return sld;
    }

    /**
     * Harmonized jewel CTA button (Primary / Emerald / Amber / Danger) strictly paired with #FFFFFF text.
     */
    public static StateListDrawable makeJewelButtonDrawable(
            Context ctx, ThemePalette p, int topColor, int botColor, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int px1 = Math.max(1, dp(ctx, 1));
        int focusStroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { botColor, topColor });
        pressed.setCornerRadius(r);
        pressed.setStroke(focusStroke, Color.WHITE);

        GradientDrawable focused = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { topColor, botColor });
        focused.setCornerRadius(r);
        focused.setStroke(focusStroke, p.isDay ? p.text : Color.WHITE);

        GradientDrawable normal = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] { topColor, botColor });
        normal.setCornerRadius(r);
        normal.setStroke(px1, withAlpha(Color.WHITE, 64));

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] { android.R.attr.state_pressed }, pressed);
        sld.addState(new int[] { android.R.attr.state_focused }, focused);
        sld.addState(new int[] { android.R.attr.state_activated }, focused);
        sld.addState(new int[] { android.R.attr.state_hovered }, focused);
        sld.addState(new int[] {}, normal);
        return sld;
    }

    public static StateListDrawable makeListSelectorDrawable(Context ctx, ThemePalette p, AccentSpec a, int radiusDp) {
        int r = dp(ctx, radiusDp);
        int stroke = dp(ctx, 2);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setCornerRadius(r);
        pressed.setColor(withAlpha(a.color, 52));
        pressed.setStroke(stroke, Color.WHITE);

        GradientDrawable focused = new GradientDrawable();
        focused.setCornerRadius(r);
        focused.setColor(withAlpha(a.color, p.isDay ? 28 : 40));
        focused.setStroke(stroke, a.readableAccentText(p));

        GradientDrawable transparent = new GradientDrawable();
        transparent.setColor(Color.TRANSPARENT);

        StateListDrawable sld = new StateListDrawable();
        sld.addState(new int[] { android.R.attr.state_pressed }, pressed);
        sld.addState(new int[] { android.R.attr.state_focused }, focused);
        sld.addState(new int[] { android.R.attr.state_selected }, focused);
        sld.addState(new int[] {}, transparent);
        return sld;
    }

    public static GradientDrawable makeIconWellDrawable(Context ctx, ThemePalette p, int icoColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(withAlpha(icoColor, p.isDay ? 34 : 46));
        gd.setStroke(Math.max(1, dp(ctx, 1)), withAlpha(icoColor, p.isDay ? 120 : 145));
        return gd;
    }

    public static GradientDrawable makePillDrawable(Context ctx, ThemePalette p, int accentColor, int radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setCornerRadius(dp(ctx, radiusDp));
        gd.setColor(withAlpha(accentColor, p.isDay ? 28 : 42));
        gd.setStroke(Math.max(1, dp(ctx, 1)), accentColor);
        return gd;
    }
}
