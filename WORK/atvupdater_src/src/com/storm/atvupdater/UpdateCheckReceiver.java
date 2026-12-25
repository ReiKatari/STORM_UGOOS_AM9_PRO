package com.storm.atvupdater;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Triggers time/region sync, offline seed computation, and periodic jobs on boot, package replace, or explicit refresh.
 */
public class UpdateCheckReceiver extends BroadcastReceiver {
    private static final long REFRESH_RATE_LIMIT_MS = 60_000L;
    private static final AtomicLong LAST_EXPLICIT_REFRESH_ELAPSED_MS = new AtomicLong(Long.MIN_VALUE);

    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent != null ? intent.getAction() : null;
        final boolean isBoot = Intent.ACTION_BOOT_COMPLETED.equals(action);
        final boolean isPkgReplaced = Intent.ACTION_MY_PACKAGE_REPLACED.equals(action);
        final boolean explicit = UpdateStore.ACTION_REFRESH_NOW.equals(action);
        final boolean timeOnly = TimeRegionSync.ACTION_SYNC_TIME.equals(action);

        if (!isBoot && !isPkgReplaced && !explicit && !timeOnly) {
            return;
        }

        if (explicit) {
            long now = SystemClock.elapsedRealtime();
            long prev = LAST_EXPLICIT_REFRESH_ELAPSED_MS.get();
            if (prev != Long.MIN_VALUE && (now - prev) < REFRESH_RATE_LIMIT_MS) {
                return;
            }
            if (!LAST_EXPLICIT_REFRESH_ELAPSED_MS.compareAndSet(prev, now)) {
                return;
            }
        }

        final PendingResult pr = goAsync();
        final Context appCtx = context.getApplicationContext();

        Thread t = new Thread(() -> {
            try {
                if (timeOnly) {
                    TimeRegionSync.triggerOnEvent(appCtx, true);
                } else {
                    TimeRegionSync.triggerOnEvent(appCtx, explicit);
                    UpdateStore.computeAndPublish(appCtx, explicit);
                    UpdateStore.scheduleJobs(appCtx);
                }
            } finally {
                pr.finish();
            }
        }, "StormUpdRx");
        t.setDaemon(true);
        try {
            t.start();
        } catch (Throwable ignored) {
            pr.finish();
        }
    }
}
