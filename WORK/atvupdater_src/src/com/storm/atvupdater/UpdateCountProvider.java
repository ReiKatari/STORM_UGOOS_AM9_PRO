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
 * Exported read-only ContentProvider exposing cached update count for the Projectivy statusbar badge.
 * Never performs heavy catalog parsing on the Binder thread.
 */
public class UpdateCountProvider extends ContentProvider {
    public static final String AUTHORITY = "com.storm.atvupdater.provider";
    public static final Uri CONTENT_URI = Uri.parse("content://" + AUTHORITY + "/updates");
    private static final String[] COLUMNS = new String[] { "count", "installed", "updated_at" };
    private static final AtomicBoolean COLD_INIT_STARTED = new AtomicBoolean(false);

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        Context ctx = getContext();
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
                    } catch (Throwable ignored) {
                        COLD_INIT_STARTED.set(false);
                    }
                }, "StormUpdInit");
                t.setDaemon(true);
                try {
                    t.start();
                } catch (Throwable ignored) {
                    COLD_INIT_STARTED.set(false);
                }
            }
        }

        String[] cols;
        Object[] row;
        if (projection == null || projection.length == 0) {
            cols = COLUMNS;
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
