package com.storm.atvupdater;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Computes, persists, schedules, and broadcasts available app update counts for the Projectivy statusbar badge.
 */
public final class UpdateStore {
    public static final String ACTION_UPDATE_COUNT = "com.storm.atvupdater.ACTION_UPDATE_COUNT";
    public static final String ACTION_REFRESH_NOW = "com.storm.atvupdater.ACTION_REFRESH_NOW";
    public static final String EXTRA_COUNT = "count";
    public static final String EXTRA_INSTALLED = "installed";
    public static final String EXTRA_UPDATED_AT = "updated_at";

    private static final String KEY_BADGE_COUNT = "badge_update_count";
    private static final String KEY_BADGE_INSTALLED = "badge_installed_count";
    private static final String KEY_BADGE_TS = "badge_updated_at";
    private static final String PROJECTIVY_PKG = "com.spocky.projengmenu";
    private static final String NOTIF_CHANNEL_UPDATES = "storm_app_updates";
    private static final int NOTIF_ID_UPDATES = 9103;

    public static final int JOB_ID_PERIODIC = 9001;
    public static final int JOB_ID_ONESHOT = 9002;
    private static final long PERIODIC_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final long PUBLISH_MIN_INTERVAL_MS = 5L * 60L * 1000L;

    private static final AtomicBoolean REFRESH_IN_FLIGHT = new AtomicBoolean(false);
    private static final AtomicBoolean PENDING_ONLINE_SYNC = new AtomicBoolean(false);

    private UpdateStore() {
    }

    public static int getSavedCount(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
        return Math.max(0, sp.getInt(KEY_BADGE_COUNT, 0));
    }

    public static int getSavedInstalled(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
        return Math.max(0, sp.getInt(KEY_BADGE_INSTALLED, 0));
    }

    public static long getSavedTimestamp(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
        return Math.max(0L, sp.getLong(KEY_BADGE_TS, 0L));
    }

    public static void publish(Context ctx, int updateCount, int installedCount) {
        int safeCount = Math.max(0, updateCount);
        int safeInstalled = Math.max(0, installedCount);
        long now = System.currentTimeMillis();

        SharedPreferences sp = ctx.getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
        long prevTs = sp.getLong(KEY_BADGE_TS, 0L);
        int prevCount = sp.getInt(KEY_BADGE_COUNT, -1);
        int prevInstalled = sp.getInt(KEY_BADGE_INSTALLED, -1);
        boolean unchanged = (prevTs > 0L) && (prevCount == safeCount) && (prevInstalled == safeInstalled);
        if (unchanged && now >= prevTs && (now - prevTs) < PUBLISH_MIN_INTERVAL_MS) {
            return;
        }

        sp.edit()
                .putInt(KEY_BADGE_COUNT, safeCount)
                .putInt(KEY_BADGE_INSTALLED, safeInstalled)
                .putLong(KEY_BADGE_TS, now)
                .apply();

        try {
            ctx.getContentResolver().notifyChange(UpdateCountProvider.CONTENT_URI, null);
        } catch (Throwable ignored) {
        }

        try {
            Intent intent = new Intent(ACTION_UPDATE_COUNT);
            intent.setPackage(PROJECTIVY_PKG);
            intent.putExtra(EXTRA_COUNT, safeCount);
            intent.putExtra(EXTRA_INSTALLED, safeInstalled);
            intent.putExtra(EXTRA_UPDATED_AT, now);
            ctx.sendBroadcast(intent);
        } catch (Throwable ignored) {
        }

        syncUpdateNotification(ctx, safeCount);
    }

    private static void syncUpdateNotification(Context ctx, int count) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (count <= 0) {
                nm.cancel(NOTIF_ID_UPDATES);
                return;
            }
            NotificationChannel ch = new NotificationChannel(
                    NOTIF_CHANNEL_UPDATES,
                    ctx.getString(R.string.app_name),
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(true);
            nm.createNotificationChannel(ch);
            Intent it = new Intent(ctx, MainActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(
                    ctx, NOTIF_ID_UPDATES, it,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(ctx, NOTIF_CHANNEL_UPDATES)
                    .setSmallIcon(R.drawable.ic_stat_storm)
                    .setContentTitle(ctx.getString(R.string.app_name))
                    .setContentText(ctx.getString(R.string.upd_notif_count, count))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIF_ID_UPDATES, n);
        } catch (Throwable ignored) {
        }
    }

    public static int computeAndPublish(Context ctx, boolean fetchNetwork) {
        if (!REFRESH_IN_FLIGHT.compareAndSet(false, true)) {
            if (fetchNetwork) {
                PENDING_ONLINE_SYNC.set(true);
            }
            return getSavedCount(ctx);
        }
        Context appCtx = ctx.getApplicationContext();
        boolean doNetwork = fetchNetwork;
        try {
            while (true) {
                String rawJson = null;
                if (doNetwork) {
                    try {
                        rawJson = CatalogParser.fetchAndCacheRawJson(appCtx);
                    } catch (Throwable ignored) {
                    }
                }
                if (rawJson == null) {
                    rawJson = CatalogParser.readCachedJson(appCtx);
                }
                if (rawJson == null) {
                    rawJson = CatalogParser.readBundledSeedJson(appCtx);
                }
                int result = getSavedCount(appCtx);
                if (rawJson != null) {
                    List<Model.AppEntry> parsed = CatalogParser.parseCatalog(appCtx, rawJson);
                    int updates = 0;
                    int installed = 0;
                    for (Model.AppEntry entry : parsed) {
                        if (entry.isInstalled) installed++;
                        if (entry.hasUpdate) updates++;
                    }
                    int fwAdd = FirmwareOtaManager.hasPendingFirmwareUpdate(appCtx) ? 1 : 0;
                    publish(appCtx, updates + fwAdd, installed);
                    result = updates + fwAdd;
                }
                if (PENDING_ONLINE_SYNC.compareAndSet(true, false)) {
                    doNetwork = true;
                    continue;
                }
                return result;
            }
        } catch (Throwable ignored) {
            return getSavedCount(appCtx);
        } finally {
            REFRESH_IN_FLIGHT.set(false);
            if (PENDING_ONLINE_SYNC.compareAndSet(true, false)) {
                Thread followUp = new Thread(() -> computeAndPublish(appCtx, true), "StormUpdFollow");
                followUp.setDaemon(true);
                followUp.start();
            }
        }
    }

    public static void scheduleJobs(Context ctx) {
        try {
            Context appCtx = ctx.getApplicationContext();
            JobScheduler js = (JobScheduler) appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            ComponentName svc = new ComponentName(appCtx, UpdateCheckJobService.class);

            if (js.getPendingJob(JOB_ID_PERIODIC) == null) {
                JobInfo periodic = new JobInfo.Builder(JOB_ID_PERIODIC, svc)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .setPeriodic(PERIODIC_INTERVAL_MS)
                        .setPersisted(true)
                        .build();
                js.schedule(periodic);
            }

            long ageMs = System.currentTimeMillis() - getSavedTimestamp(appCtx);
            if (getSavedTimestamp(appCtx) == 0L || ageMs > PERIODIC_INTERVAL_MS) {
                JobInfo oneshot = new JobInfo.Builder(JOB_ID_ONESHOT, svc)
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .build();
                js.schedule(oneshot);
            }
        } catch (Throwable ignored) {
        }
    }
}
