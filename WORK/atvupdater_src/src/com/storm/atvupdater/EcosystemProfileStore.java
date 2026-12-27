package com.storm.atvupdater;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Unified STORM Ecosystem Profile Store (ecosystem_profile.json).
 * Persists selected STORM HYPER VELVET 2.0.0 theme, accent, font, and language,
 * and publishes updates via UpdateCountProvider (/profile) for cross-UID sync with StormTvKeyboard.
 */
public final class EcosystemProfileStore {
    public static final String PREFS_NAME = "storm_ecosystem_profile";
    public static final String KEY_THEME = "theme";
    public static final String KEY_ACCENT = "accent";
    public static final String KEY_FONT = "font";
    public static final String KEY_LANGUAGE = "language";
    public static final String PROFILE_FILE_NAME = "ecosystem_profile.json";
    public static final Uri PROFILE_URI = Uri.parse("content://" + UpdateCountProvider.AUTHORITY + "/profile");

    public static final class Profile {
        public final String theme;
        public final String accent;
        public final String font;
        public final String language;

        public Profile(String theme, String accent, String font, String language) {
            this.theme = theme;
            this.accent = accent;
            this.font = font;
            this.language = language;
        }

        public StormHyperVelvetTheme.ThemePalette palette() {
            return StormHyperVelvetTheme.getTheme(theme);
        }

        public StormHyperVelvetTheme.AccentSpec accentSpec() {
            return StormHyperVelvetTheme.getAccent(accent);
        }

        public String signature() {
            return theme + "|" + accent + "|" + font + "|" + language;
        }
    }

    private EcosystemProfileStore() {
    }

    public static Profile load(Context ctx) {
        SharedPreferences sp = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String theme = sp.getString(KEY_THEME, StormHyperVelvetTheme.DEFAULT_THEME_KEY);
        String accent = sp.getString(KEY_ACCENT, StormHyperVelvetTheme.DEFAULT_ACCENT_HEX);
        String font = sp.getString(KEY_FONT, StormHyperVelvetTheme.DEFAULT_FONT);
        String lang = sp.getString(KEY_LANGUAGE, "auto");
        return new Profile(
                StormHyperVelvetTheme.getTheme(theme).key,
                StormHyperVelvetTheme.getAccent(accent).hex,
                font != null && !font.trim().isEmpty() ? font : StormHyperVelvetTheme.DEFAULT_FONT,
                lang != null && !lang.trim().isEmpty() ? lang : "auto");
    }

    public static void save(Context ctx, String themeKey, String accentHex, String fontName, String languageCode) {
        Context appCtx = ctx.getApplicationContext();
        String normTheme = StormHyperVelvetTheme.getTheme(themeKey).key;
        String normAccent = StormHyperVelvetTheme.getAccent(accentHex).hex;
        String normFont = (fontName != null && !fontName.trim().isEmpty())
                ? fontName.trim() : StormHyperVelvetTheme.DEFAULT_FONT;
        String normLang = (languageCode != null && !languageCode.trim().isEmpty())
                ? languageCode.trim() : "auto";

        appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME, normTheme)
                .putString(KEY_ACCENT, normAccent)
                .putString(KEY_FONT, normFont)
                .putString(KEY_LANGUAGE, normLang)
                .apply();

        writeProfileJson(appCtx, normTheme, normAccent, normFont, normLang);
        try {
            appCtx.getContentResolver().notifyChange(PROFILE_URI, null);
        } catch (Throwable ignored) {
        }
    }

    public static void setTheme(Context ctx, String themeKey) {
        Profile p = load(ctx);
        save(ctx, themeKey, p.accent, p.font, p.language);
    }

    public static void setAccent(Context ctx, String accentHex) {
        Profile p = load(ctx);
        save(ctx, p.theme, accentHex, p.font, p.language);
    }

    private static void writeProfileJson(Context appCtx, String theme, String accent, String font, String lang) {
        try {
            JSONObject obj = new JSONObject();
            obj.put("schema", "storm.ecosystem.profile/2");
            obj.put("design_system_version", StormHyperVelvetTheme.DESIGN_SYSTEM_VERSION);
            obj.put("preset", "STORM HYPER VELVET");
            obj.put("theme", theme);
            obj.put("accent", accent);
            obj.put("font", font);
            obj.put("language", lang);
            byte[] bytes = (obj.toString(2) + "\n").getBytes(StandardCharsets.UTF_8);

            writeAtomically(new File(appCtx.getFilesDir(), PROFILE_FILE_NAME), bytes);

            // Best-effort mirror to canonical Android STORM folder (/storage/emulated/0/STORM AM9 PRO)
            try {
                File ext = Environment.getExternalStorageDirectory();
                if (ext != null && ext.isDirectory() && ext.canWrite()) {
                    File stormDir = new File(ext, "STORM AM9 PRO");
                    if (stormDir.isDirectory() || stormDir.mkdirs()) {
                        writeAtomically(new File(stormDir, PROFILE_FILE_NAME), bytes);
                    }
                }
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeAtomically(File target, byte[] data) {
        try {
            File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(data);
                fos.flush();
            }
            if (!tmp.renameTo(target)) {
                try (FileOutputStream fos = new FileOutputStream(target)) {
                    fos.write(data);
                    fos.flush();
                }
                tmp.delete();
            }
        } catch (Throwable ignored) {
        }
    }
}
