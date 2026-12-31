package com.storm.atvupdater;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.SystemClock;

/**
 * Persistent low-priority foreground service hosting StormTgWsProxy (127.0.0.1:1443)
 * so Telegram MTProto-over-WebSocket stays alive across background/Doze transitions.
 */
public class TgProxyService extends Service {
    public static final String ACTION_START = "com.storm.atvupdater.ACTION_TG_PROXY_START";
    public static final String ACTION_STOP = "com.storm.atvupdater.ACTION_TG_PROXY_STOP";

    private static final String CHANNEL_ID = "storm_tg_proxy";
    private static final int NOTIF_ID = 9102;

    public static void ensureSynced(Context ctx) {
        if (ctx == null) return;
        Context app = ctx.getApplicationContext();
        if (StormTgWsProxy.isEnabled(app)) {
            startServiceSafe(app);
        } else {
            stopServiceSafe(app);
        }
    }

    public static void startServiceSafe(Context ctx) {
        Context app = ctx.getApplicationContext();
        Intent it = new Intent(app, TgProxyService.class);
        it.setAction(ACTION_START);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                app.startForegroundService(it);
            } else {
                app.startService(it);
            }
        } catch (Throwable ignored) {
            // Do not silently bind an unmanaged socket when Android restricts background FGS start
        }
    }

    public static void stopServiceSafe(Context ctx) {
        Context app = ctx.getApplicationContext();
        StormTgWsProxy.stop();
        try {
            app.stopService(new Intent(app, TgProxyService.class));
        } catch (Throwable ignored) { android.util.Log.d("StormTgSvc", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : ACTION_START;
        if (ACTION_STOP.equals(action) || !StormTgWsProxy.isEnabled(this)) {
            StormTgWsProxy.stop();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (!startForegroundQuiet()) {
            StormTgWsProxy.stop();
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        if (!StormTgWsProxy.start(getApplicationContext())) {
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf(startId);
            return START_NOT_STICKY;
        }
        return START_STICKY;
    }

    private void scheduleTimeoutRestart() {
        try {
            Context app = getApplicationContext();
            if (!StormTgWsProxy.isEnabled(app)) return;
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            if (am == null) return;
            Intent restart = new Intent(app, TgProxyService.class);
            restart.setAction(ACTION_START);
            PendingIntent pi = PendingIntent.getForegroundService(
                    app, NOTIF_ID + 1, restart,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            am.set(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + 5000L, pi);
        } catch (Throwable err) {
            android.util.Log.w("StormTgSvc", "scheduleTimeoutRestart failed: " + err.getMessage());
        }
    }

    /** Android 14 (API 34) FGS timeout hook. */
    @Override
    public void onTimeout(int startId) {
        StormTgWsProxy.stop();
        stopForeground(STOP_FOREGROUND_REMOVE);
        scheduleTimeoutRestart();
        stopSelf(startId);
    }

    /** Android 15+ (API 35) typed dataSync FGS timeout hook (dispatched dynamically at runtime). */
    public void onTimeout(int startId, int fgsType) {
        StormTgWsProxy.stop();
        stopForeground(STOP_FOREGROUND_REMOVE);
        scheduleTimeoutRestart();
        stopSelf(startId);
    }

    @Override
    public void onDestroy() {
        StormTgWsProxy.stop();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private boolean startForegroundQuiet() {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.qs_card_tg_proxy),
                        NotificationManager.IMPORTANCE_MIN);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            Intent openQs = new Intent(this, QuickSettingsActivity.class);
            openQs.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(
                    this, NOTIF_ID, openQs,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_storm)
                    .setContentTitle(getString(R.string.qs_card_tg_proxy))
                    .setContentText(StormTgWsProxy.LISTEN_HOST + ":" + StormTgWsProxy.LISTEN_PORT)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
            } else {
                startForeground(NOTIF_ID, n);
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
