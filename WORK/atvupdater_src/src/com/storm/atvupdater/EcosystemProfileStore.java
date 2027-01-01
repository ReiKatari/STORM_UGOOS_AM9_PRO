package com.storm.atvupdater;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;

import org.json.JSONObject;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Unified STORM PRISM (5.0.0) Ecosystem Profile Store (ecosystem_profile.json).
 * Enforces DEF-013 explicit-only appearance writes (change_source="user_appearance", monotonic
 * appearance_rev), defaults to STORM MIDNIGHT (DEF-038) + studio_3d (STORM MONOLITH 5 packs, DEF-043 / Law 89),
 * persists JSON asynchronously off the UI thread (zero main-thread fsync stalls), and notifies
 * UpdateCountProvider (/profile) for cross-UID sync with StormTvKeyboard.
 */
public final class EcosystemProfileStore {
    public static final String PREFS_NAME = "storm_ecosystem_profile";
    public static final String KEY_THEME = "theme";
    public static final String KEY_ACCENT = "accent";
    public static final String KEY_FONT = "font";
    public static final String KEY_LANGUAGE = "language";
    public static final String KEY_STRUCTURE = "structure";
    public static final String KEY_ICON_PACK = "icon_pack";
    public static final String KEY_VIEW_MODE = "view_mode";
    public static final String KEY_APPEARANCE_REV = "appearance_rev";
    public static final String KEY_CHANGE_SOURCE = "change_source";
    public static final String CHANGE_SOURCE_USER = "user_appearance";
    public static final String PROFILE_FILE_NAME = "ecosystem_profile.json";
    public static final Uri PROFILE_URI = Uri.parse("content://" + UpdateCountProvider.AUTHORITY + "/profile");

    private static final ExecutorService PROFILE_IO_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "storm-profile-io");
        t.setDaemon(true);
        return t;
    });

    public static final class Profile {
        public final String theme;
        public final String accent;
        public final String font;
        public final String language;
        public final String structure;
        public final String iconPack;
        public final String viewMode;
        public final long appearanceRev;

        public Profile(String theme, String accent, String font, String language) {
            this(theme, accent, font, language, "s1", StormHyperVelvetTheme.DEFAULT_ICON_PACK, "flagship", 0L);
        }

        public Profile(
                String theme, String accent, String font, String language,
                String structure, String iconPack, String viewMode, long appearanceRev) {
            this.theme = theme;
            this.accent = accent;
            this.font = font;
            this.language = language;
            this.structure = structure;
            this.iconPack = iconPack;
            this.viewMode = viewMode;
            this.appearanceRev = appearanceRev;
        }

        public StormHyperVelvetTheme.ThemePalette palette() {
            return StormHyperVelvetTheme.getTheme(theme);
        }

        public StormHyperVelvetTheme.AccentSpec accentSpec() {
            return StormHyperVelvetTheme.getAccent(accent);
        }

        public String signature() {
            return theme + "|" + accent + "|" + font + "|" + language + "|" + iconPack + "|" + structure + "|" + appearanceRev;
        }
    }

    private EcosystemProfileStore() {
    }

    public static Profile load(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String rawTheme = sp.getString(KEY_THEME, StormHyperVelvetTheme.DEFAULT_THEME_KEY);
        String normTheme = StormHyperVelvetTheme.getTheme(rawTheme).key;
        String accent = StormHyperVelvetTheme.getAccent(
                sp.getString(KEY_ACCENT, StormHyperVelvetTheme.DEFAULT_ACCENT_HEX)).hex;
        String font = sp.getString(KEY_FONT, StormHyperVelvetTheme.DEFAULT_FONT);
        String lang = sp.getString(KEY_LANGUAGE, "auto");
        String structure = sp.getString(KEY_STRUCTURE, "s1");
        String rawPack = sp.getString(KEY_ICON_PACK, StormHyperVelvetTheme.DEFAULT_ICON_PACK);
        String iconPack = StormHyperVelvetTheme.normalizeIconPack(rawPack);
        String viewMode = sp.getString(KEY_VIEW_MODE, "flagship");
        long rev = sp.getLong(KEY_APPEARANCE_REV, 0L);
        return new Profile(
                normTheme,
                accent,
                font != null && !font.trim().isEmpty() ? font : StormHyperVelvetTheme.DEFAULT_FONT,
                lang != null && !lang.trim().isEmpty() ? lang : "auto",
                structure != null && !structure.trim().isEmpty() ? structure : "s1",
                iconPack,
                viewMode != null && !viewMode.trim().isEmpty() ? viewMode : "flagship",
                rev);
    }

    /**
     * Explicit user appearance write (DEF-013): rejects non-user background overwrites.
     */
    public static void save(Context ctx, String themeKey, String accentHex, String fontName, String languageCode) {
        Profile cur = load(ctx);
        saveExplicit(ctx, themeKey, accentHex, fontName, languageCode, cur.structure, cur.iconPack, cur.viewMode, CHANGE_SOURCE_USER);
    }

    public static void saveExplicit(
            Context ctx,
            String themeKey,
            String accentHex,
            String fontName,
            String languageCode,
            String structure,
            String iconPack,
            String viewMode,
            String changeSource) {
        if (!CHANGE_SOURCE_USER.equals(changeSource)) {
            return; // DEF-013 guard: ignore background/non-user overwrites
        }
        final Context appCtx = ctx.getApplicationContext();
        final SharedPreferences sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        final long nextRev = sp.getLong(KEY_APPEARANCE_REV, 0L) + 1L;
        final String normTheme = StormHyperVelvetTheme.getTheme(themeKey).key;
        final String normAccent = StormHyperVelvetTheme.getAccent(accentHex).hex;
        final String normFont = (fontName != null && !fontName.trim().isEmpty())
                ? fontName.trim() : StormHyperVelvetTheme.DEFAULT_FONT;
        final String normLang = (languageCode != null && !languageCode.trim().isEmpty())
                ? languageCode.trim() : "auto";
        final String normStruct = (structure != null && !structure.trim().isEmpty()) ? structure.trim() : "s1";
        final String normPack = StormHyperVelvetTheme.normalizeIconPack(iconPack);
        final String normView = (viewMode != null && !viewMode.trim().isEmpty()) ? viewMode.trim() : "flagship";

        sp.edit()
                .putString(KEY_THEME, normTheme)
                .putString(KEY_ACCENT, normAccent)
                .putString(KEY_FONT, normFont)
                .putString(KEY_LANGUAGE, normLang)
                .putString(KEY_STRUCTURE, normStruct)
                .putString(KEY_ICON_PACK, normPack)
                .putString(KEY_VIEW_MODE, normView)
                .putLong(KEY_APPEARANCE_REV, nextRev)
                .putString(KEY_CHANGE_SOURCE, CHANGE_SOURCE_USER)
                .apply();

        // Offload fsync/JSON write off UI thread to prevent ANR/jank during theme switching
        PROFILE_IO_EXECUTOR.execute(() -> {
            writeProfileJson(appCtx, normTheme, normAccent, normFont, normLang, normStruct, normPack, normView, nextRev);
            try {
                appCtx.getContentResolver().notifyChange(PROFILE_URI, null);
            } catch (Throwable err) {
                android.util.Log.w("StormProfile", "notifyChange failed: " + err.getMessage());
            }
        });
    }

    public static void setTheme(Context ctx, String themeKey) {
        Profile p = load(ctx);
        saveExplicit(ctx, themeKey, p.accent, p.font, p.language, p.structure, p.iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    public static void setAccent(Context ctx, String accentHex) {
        Profile p = load(ctx);
        saveExplicit(ctx, p.theme, accentHex, p.font, p.language, p.structure, p.iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    public static void setFont(Context ctx, String fontName) {
        Profile p = load(ctx);
        saveExplicit(ctx, p.theme, p.accent, fontName, p.language, p.structure, p.iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    public static void setLanguage(Context ctx, String languageCode) {
        Profile p = load(ctx);
        saveExplicit(ctx, p.theme, p.accent, p.font, languageCode, p.structure, p.iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    public static void setStructure(Context ctx, String structure) {
        Profile p = load(ctx);
        saveExplicit(ctx, p.theme, p.accent, p.font, p.language, structure, p.iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    public static void setIconPack(Context ctx, String iconPack) {
        Profile p = load(ctx);
        saveExplicit(ctx, p.theme, p.accent, p.font, p.language, p.structure, iconPack, p.viewMode, CHANGE_SOURCE_USER);
    }

    private static void writeProfileJson(
            Context appCtx, String theme, String accent, String font, String lang,
            String structure, String iconPack, String viewMode, long rev) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("schema", "storm.ecosystem.profile/5");
            obj.put("design_system_version", StormHyperVelvetTheme.DESIGN_SYSTEM_VERSION);
            obj.put("preset", StormHyperVelvetTheme.APPROVED_PRESET);
            obj.put("theme", theme);
            obj.put("accent", accent);
            obj.put("font", font);
            obj.put("language", lang);
            obj.put("structure", structure);
            obj.put("icon_pack", iconPack);
            obj.put("view_mode", viewMode);
            obj.put("appearance_rev", rev);
            obj.put("change_source", CHANGE_SOURCE_USER);
            byte[] bytes = (obj.toString(2) + "\n").getBytes(StandardCharsets.UTF_8);
            StormHyperVelvetTheme.writeAtomically(new File(appCtx.getFilesDir(), PROFILE_FILE_NAME), bytes);
        } catch (Throwable err) {
            android.util.Log.w("StormProfile", "writeProfileJson failed: " + err.getMessage());
        }
    }
}
