package com.storm.atvupdater;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Permission-protected receiver for system-triggered time and timezone sync broadcasts.
 * Delegates immediately to TimeSyncJobService via JobScheduler to stay strictly within
 * BroadcastReceiver execution budgets (zero ANR risk on slow or offline networks).
 */
public class TimeSyncReceiver extends BroadcastReceiver {
    private static final long SYNC_RATE_LIMIT_MS = 25_000L;
    private static final AtomicLong LAST_SYNC_ELAPSED_MS = new AtomicLong(Long.MIN_VALUE);

    @Override
    public void onReceive(Context context, Intent intent) {
        final String action = intent != null ? intent.getAction() : null;
        if (!TimeRegionSync.ACTION_SYNC_TIME.equals(action)) {
            return;
        }

        long now = SystemClock.elapsedRealtime();
        long prev = LAST_SYNC_ELAPSED_MS.get();
        if (prev != Long.MIN_VALUE && (now - prev) < SYNC_RATE_LIMIT_MS) {
            return;
        }
        if (!LAST_SYNC_ELAPSED_MS.compareAndSet(prev, now)) {
            return;
        }

        Context appCtx = context.getApplicationContext();
        TimeRegionSync.resetOneshotRetries();
        TimeRegionSync.scheduleJobs(appCtx, true);
    }
}
