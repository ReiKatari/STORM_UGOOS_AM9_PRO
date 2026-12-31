package com.storm.atvupdater;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Exported read-only ContentProvider exposing:
 * - /updates: cached update count for the Projectivy statusbar badge
 * - /profile: STORM MONOLITH (4.0.0) ecosystem profile for cross-UID sync with StormTvKeyboard
 */
public class UpdateCountProvider extends ContentProvider {
    public static final String AUTHORITY = "com.storm.atvupdater.provider";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/updates");
    public static final Uri PROFILE_URI = Uri.parse("content://" + AUTHORITY + "/profile");
    private static final String[] UPDATE_COLUMNS = new String[] { "count", "installed", "updated_at" };
    private static final String[] PROFILE_COLUMNS = new String[] {
            "theme", "accent", "font", "language", "design_system_version",
            "structure", "icon_pack", "view_mode", "appearance_rev"
    };
    private static final AtomicBoolean COLD_INIT_STARTED = new AtomicBoolean(false);

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context ctx = getContext();
        if (uri != null && "/profile".equals(uri.getPath())) {
            EcosystemProfileStore.Profile prof = (ctx != null)
                    ? EcosystemProfileStore.load(ctx)
                    : new EcosystemProfileStore.Profile(
                            StormHyperVelvetTheme.DEFAULT_THEME_KEY,
                            StormHyperVelvetTheme.DEFAULT_ACCENT_HEX,
                            StormHyperVelvetTheme.DEFAULT_FONT,
                            "auto");
            MatrixCursor pmc = new MatrixCursor(PROFILE_COLUMNS, 1);
            pmc.addRow(new Object[] {
                    prof.theme, prof.accent, prof.font, prof.language,
                    StormHyperVelvetTheme.DESIGN_SYSTEM_VERSION,
                    prof.structure, prof.iconPack, prof.viewMode, prof.appearanceRev
            });
            if (ctx != null) {
                pmc.setNotificationUri(ctx.getContentResolver(), PROFILE_URI);
            }
            return pmc;
        }

        int count = 0;
        int installed = 0;
        long updatedAt = 0L;
        if (ctx != null) {
            updatedAt = UpdateStore.getSavedTimestamp(ctx);
            count = UpdateStore.getSavedCount(ctx);
            installed = UpdateStore.getSavedInstalled(ctx);
            if (updatedAt == 0L && COLD_INIT_STARTED.compareAndSet(false, true)) {
                final Context appCtx = ctx.getApplicationContext();
                Thread t = new Thread(() -> {
                    try {
                        UpdateStore.computeAndPublish(appCtx, false);
                        UpdateStore.scheduleJobs(appCtx);
                        UpdateStore.computeAndPublish(appCtx, true);
                    } catch (Throwable err) {
                        android.util.Log.w("StormUpdInit", "Cold init failed: " + err.getMessage());
                        COLD_INIT_STARTED.set(false);
                    }
                }, "StormUpdInit");
                t.setDaemon(true);
                try {
                    t.start();
                } catch (Throwable err) {
                    android.util.Log.w("StormUpdInit", "Cold init thread start failed: " + err.getMessage());
                    COLD_INIT_STARTED.set(false);
                }
            }
        }

        String[] cols;
        Object[] row;
        if (projection == null || projection.length == 0) {
            cols = UPDATE_COLUMNS;
            row = new Object[] { count, installed, updatedAt };
        } else {
            List<String> outCols = new ArrayList<>(projection.length);
            List<Object> outVals = new ArrayList<>(projection.length);
            for (String col : projection) {
                if ("count".equals(col)) {
                    outCols.add("count");
                    outVals.add(count);
                } else if ("installed".equals(col)) {
                    outCols.add("installed");
                    outVals.add(installed);
                } else if ("updated_at".equals(col)) {
                    outCols.add("updated_at");
                    outVals.add(updatedAt);
                }
            }
            cols = outCols.toArray(new String[0]);
            row = outVals.toArray(new Object[0]);
        }

        MatrixCursor mc = new MatrixCursor(cols, 1);
        mc.addRow(row);
        if (ctx != null) {
            mc.setNotificationUri(ctx.getContentResolver(), CONTENT_URI);
        }
        return mc;
    }

    @Override
    public String getType(Uri uri) {
        if (uri != null && "/profile".equals(uri.getPath())) {
            return "vnd.android.cursor.item/vnd.com.storm.atvupdater.profile";
        }
        return "vnd.android.cursor.item/vnd.com.storm.atvupdater.updates";
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
