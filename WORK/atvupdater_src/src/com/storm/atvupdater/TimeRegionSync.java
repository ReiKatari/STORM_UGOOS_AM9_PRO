package com.storm.atvupdater;

import android.app.AlarmManager;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletionService;
import java.util.concurrent.ExecutorCompletionService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Parallel UTC time (SNTP + HTTP Date + HTTPS JSON) and current-region IANA timezone sync.
 * Uses NET_CAPABILITY_INTERNET without NET_CAPABILITY_VALIDATED so clock-skew captive-portal
 * failures never deadlock initial sync after flashing.
 */
public final class TimeRegionSync {
    public static final String TAG = "StormTimeSync";
    public static final String ACTION_SYNC_TIME = "com.storm.atvupdater.ACTION_SYNC_TIME";
    public static final int JOB_ID_TIME_ONESHOT = 9003;
    public static final int JOB_ID_TIME_PERIODIC = 9004;

    private static final long PERIODIC_INTERVAL_MS = 6L * 60L * 60L * 1000L;
    private static final long STALE_INTERVAL_MS = 30L * 60L * 1000L;
    private static final long RECENT_GUARD_MS = 60L * 1000L;
    private static final long WAIT_IN_FLIGHT_MS = 12_000L;
    private static final long PHASE1_DEADLINE_MS = 3000L;
    private static final long PHASE2_DEADLINE_MS = 2500L;
    private static final long FALLBACK_DEADLINE_MS = 2000L;
    private static final long MIN_VALID_EPOCH_MS = 1735689600000L; // 2025-01-01T00:00:00Z
    private static final long MAX_VALID_EPOCH_MS = 4102444800000L; // 2100-01-01T00:00:00Z
    private static final long OFFSET_1900_TO_1970 = 2208988800L;
    private static final int NTP_PORT = 123;
    private static final int NTP_PACKET_SIZE = 48;
    private static final int SNTP_TIMEOUT_MS = 1800;
    private static final int HTTP_CONNECT_TIMEOUT_MS = 1800;
    private static final int HTTP_READ_TIMEOUT_MS = 2000;
    private static final int MAX_ONESHOT_RETRIES = 5;

    private static final String PREF_LAST_TIME_SYNC_MS = "last_time_sync_ms";
    private static final String PREF_LAST_TIME_SOURCE = "last_time_source";
    private static final String PREF_LAST_TZ_SYNC_ID = "last_tz_sync_id";
    private static final String PREF_LAST_TZ_SOURCE = "last_tz_source";

    private static final String[] SNTP_HOSTS = new String[] {
            "ntp1.vniiftri.ru",
            "ntp2.vniiftri.ru",
            "ru.pool.ntp.org",
            "0.ru.pool.ntp.org",
            "pool.ntp.org",
            "ntp.msk-ix.ru",
            "time.cloudflare.com"
    };

    private static final Object SYNC_LOCK = new Object();
    private static boolean syncInFlight = false;
    private static boolean currentPassForced = false;
    private static boolean pendingForce = false;
    private static long completedGeneration = 0L;
    private static boolean lastPassResult = false;
    private static final AtomicInteger ONESHOT_RETRIES = new AtomicInteger(0);
    private static volatile long lastSuccessfulElapsedMs = -1L;
    private static volatile Set<String> cachedValidTzIds = null;

    private TimeRegionSync() {
    }

    public static boolean isSyncInFlight() {
        synchronized (SYNC_LOCK) {
            return syncInFlight;
        }
    }

    private static final class HttpResult {
        final String body;
        final long dateMs;

        HttpResult(String body, long dateMs) {
            this.body = body;
            this.dateMs = dateMs;
        }
    }

    private static final class ProbeResult {
        final String source;
        final long utcMs;
        final String tzId;
        final boolean isIpApi;

        ProbeResult(String source, long utcMs, String tzId, boolean isIpApi) {
            this.source = source;
            this.utcMs = utcMs;
            this.tzId = tzId;
            this.isIpApi = isIpApi;
        }
    }

    public static boolean isVpnActive(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getApplicationContext()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network[] all = cm.getAllNetworks();
            if (all != null) {
                for (Network net : all) {
                    NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                    if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        return true;
                    }
                }
            }
            Network active = cm.getActiveNetwork();
            if (active != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                    return true;
                }
            }
        } catch (Throwable err) {
            android.util.Log.w(TAG, "isVpnActive check failed: " + err.getMessage());
        }
        return false;
    }

    public static boolean isNetworkAvailable(Context ctx) {
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getApplicationContext()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network net = cm.getActiveNetwork();
            if (net != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(net);
                if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isAutoTimeEnabled(Context ctx) {
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AUTO_TIME, 1) != 0;
        } catch (Throwable t) {
            return true;
        }
    }

    public static boolean isAutoTimeZoneEnabled(Context ctx) {
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.AUTO_TIME_ZONE, 1) != 0;
        } catch (Throwable t) {
            return true;
        }
    }

    public static boolean consumeOneshotRetry() {
        return ONESHOT_RETRIES.incrementAndGet() <= MAX_ONESHOT_RETRIES;
    }

    public static void resetOneshotRetries() {
        ONESHOT_RETRIES.set(0);
    }

    public static String getStatusSummary(Context ctx) {
        DateFormat fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault());
        String nowStr = fmt.format(new Date(System.currentTimeMillis()));
        String tzId = TimeZone.getDefault().getID();
        SharedPreferences prefs = ctx.getApplicationContext()
                .getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
        String tSrc = prefs.getString(PREF_LAST_TIME_SOURCE, "");
        String tzSrc = prefs.getString(PREF_LAST_TZ_SOURCE, "");
        StringBuilder sb = new StringBuilder();
        sb.append(nowStr).append(" | ").append(tzId);
        if (!tSrc.isEmpty() || !tzSrc.isEmpty()) {
            sb.append(" [");
            if (!tSrc.isEmpty()) sb.append(tSrc);
            if (!tSrc.isEmpty() && !tzSrc.isEmpty()) sb.append(", ");
            if (!tzSrc.isEmpty()) sb.append("geo:").append(tzSrc);
            sb.append("]");
        }
        return sb.toString();
    }

    public static void syncIfStale(Context ctx) {
        long last = lastSuccessfulElapsedMs;
        if (last < 0L || (SystemClock.elapsedRealtime() - last) > STALE_INTERVAL_MS) {
            triggerOnEvent(ctx, false);
        }
    }

    public static void triggerOnEvent(Context ctx, boolean force) {
        Context appCtx = ctx.getApplicationContext();
        boolean ok = syncNow(appCtx, force);
        scheduleJobs(appCtx, !ok);
    }

    public static void ensurePeriodicJob(Context ctx) {
        try {
            Context appCtx = ctx.getApplicationContext();
            JobScheduler js = (JobScheduler) appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            ComponentName svc = new ComponentName(appCtx, TimeSyncJobService.class);
            NetworkRequest netReq = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();
            if (js.getPendingJob(JOB_ID_TIME_PERIODIC) == null) {
                JobInfo periodic = new JobInfo.Builder(JOB_ID_TIME_PERIODIC, svc)
                        .setRequiredNetwork(netReq)
                        .setPeriodic(PERIODIC_INTERVAL_MS)
                        .setPersisted(true)
                        .build();
                js.schedule(periodic);
            }
        } catch (Throwable ignored) { android.util.Log.d("StormTimeSync", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    public static void scheduleJobs(Context ctx, boolean needOneshot) {
        try {
            Context appCtx = ctx.getApplicationContext();
            JobScheduler js = (JobScheduler) appCtx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            ComponentName svc = new ComponentName(appCtx, TimeSyncJobService.class);

            NetworkRequest netReq = new NetworkRequest.Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build();

            if (js.getPendingJob(JOB_ID_TIME_PERIODIC) == null) {
                JobInfo periodic = new JobInfo.Builder(JOB_ID_TIME_PERIODIC, svc)
                        .setRequiredNetwork(netReq)
                        .setPeriodic(PERIODIC_INTERVAL_MS)
                        .setPersisted(true)
                        .build();
                js.schedule(periodic);
            }

            if (needOneshot) {
                JobInfo oneshot = new JobInfo.Builder(JOB_ID_TIME_ONESHOT, svc)
                        .setRequiredNetwork(netReq)
                        .setBackoffCriteria(15_000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
                        .build();
                js.schedule(oneshot);
            } else {
                js.cancel(JOB_ID_TIME_ONESHOT);
            }
        } catch (Throwable t) {
            Log.w(TAG, "scheduleJobs failed: " + t.getMessage());
        }
    }

    public static boolean syncNow(Context ctx, boolean force) {
        final Context appCtx = ctx.getApplicationContext();
        if (!force && lastSuccessfulElapsedMs > 0L
                && (SystemClock.elapsedRealtime() - lastSuccessfulElapsedMs) < RECENT_GUARD_MS) {
            return true;
        }
        synchronized (SYNC_LOCK) {
            if (!syncInFlight) {
                syncInFlight = true;
                currentPassForced = force;
                pendingForce = false;
            } else {
                if (!force) {
                    return false;
                }
                if (!currentPassForced) {
                    pendingForce = true;
                }
                long startGen = completedGeneration;
                long deadlineMs = SystemClock.elapsedRealtime() + WAIT_IN_FLIGHT_MS;
                while (syncInFlight && completedGeneration == startGen) {
                    long rem = deadlineMs - SystemClock.elapsedRealtime();
                    if (rem <= 0L) {
                        return false;
                    }
                    try {
                        SYNC_LOCK.wait(rem);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        return false;
                    }
                }
                return lastPassResult;
            }
        }

        boolean doForce = force;
        boolean finishedNormally = false;
        boolean spawnFollowUp = false;
        boolean[] skippedGuard = new boolean[1];
        try {
            while (true) {
                skippedGuard[0] = false;
                boolean ok = runSyncPass(appCtx, doForce, skippedGuard);
                boolean interrupted = Thread.currentThread().isInterrupted();
                synchronized (SYNC_LOCK) {
                    if (pendingForce && (!ok || skippedGuard[0])) {
                        pendingForce = false;
                        if (!interrupted) {
                            doForce = true;
                            currentPassForced = true;
                            continue;
                        }
                        spawnFollowUp = true;
                    } else {
                        pendingForce = false;
                    }
                    lastPassResult = ok;
                    completedGeneration++;
                    syncInFlight = false;
                    currentPassForced = false;
                    finishedNormally = true;
                    SYNC_LOCK.notifyAll();
                    return ok;
                }
            }
        } finally {
            if (!finishedNormally) {
                synchronized (SYNC_LOCK) {
                    spawnFollowUp = pendingForce;
                    pendingForce = false;
                    lastPassResult = false;
                    completedGeneration++;
                    syncInFlight = false;
                    currentPassForced = false;
                    SYNC_LOCK.notifyAll();
                }
            }
            if (spawnFollowUp) {
                Thread followUp = new Thread(() -> triggerOnEvent(appCtx, true), "StormTimeFollow");
                followUp.setDaemon(true);
                followUp.start();
            }
        }
    }

    private static boolean runSyncPass(Context appCtx, boolean force, boolean[] skippedGuardOut) {
        if (!force && lastSuccessfulElapsedMs > 0L
                && (SystemClock.elapsedRealtime() - lastSuccessfulElapsedMs) < RECENT_GUARD_MS) {
            if (skippedGuardOut != null && skippedGuardOut.length > 0) {
                skippedGuardOut[0] = true;
            }
            return true;
        }

        boolean autoTime = isAutoTimeEnabled(appCtx);
        boolean autoTz = isAutoTimeZoneEnabled(appCtx) && !isVpnActive(appCtx);
        if (!autoTime && !autoTz) {
            return true;
        }
        if (!isNetworkAvailable(appCtx)) {
            return false;
        }

        AlarmManager alarmManager = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return false;
        }

        long syncedUtcMs = -1L;
        String timeSource = null;
        boolean timeApplied = !autoTime;
        String syncedTz = null;
        String tzSource = null;
        boolean tzApplied = !autoTz;

        final AtomicInteger poolSeq = new AtomicInteger(1);
        ExecutorService pool = Executors.newFixedThreadPool(10, r -> {
            Thread t = new Thread(r, "StormTimeProbe-" + poolSeq.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
        try {
            // Phase 1: Strictly prefer TLS-authenticated HTTPS Date probes.
            // Unauthenticated UDP/123 SNTP is ONLY allowed as a cold-boot bootstrap when the device
            // clock is uninitialized (< 2025-01-01) AND >=2 independent SNTP hosts agree within 5s.
            final boolean coldBootClock = System.currentTimeMillis() < 1_735_689_600_000L;
            List<Callable<ProbeResult>> phase1 = new ArrayList<Callable<ProbeResult>>();
            if (autoTime) {
                phase1.add(() -> {
                    HttpResult res = fetchHttp("https://connectivitycheck.gstatic.com/generate_204", "HEAD", false);
                    long d = res != null ? res.dateMs : -1L;
                    return new ProbeResult("https_date:gstatic", d, null, false);
                });
                phase1.add(() -> {
                    HttpResult res = fetchHttp("https://detectportal.firefox.com/canonical.html", "HEAD", false);
                    long d = res != null ? res.dateMs : -1L;
                    return new ProbeResult("https_date:firefox", d, null, false);
                });
                phase1.add(() -> {
                    HttpResult res = fetchHttp("https://www.google.com/generate_204", "HEAD", false);
                    long d = res != null ? res.dateMs : -1L;
                    return new ProbeResult("https_date:google", d, null, false);
                });
                phase1.add(() -> new ProbeResult("https_date:yandex", fetchYandexTimeMs(), null, false));
                if (coldBootClock) {
                    for (int i = 0; i < 4; i++) {
                        final String host = SNTP_HOSTS[i];
                        phase1.add(() -> new ProbeResult("sntp:" + host, querySntp(host), null, false));
                    }
                }
            }
            if (autoTz) {
                phase1.add(() -> {
                    String tz = fetchGeoJsonTimezone("https://get.geojs.io/v1/ip/geo.json", "timezone", null);
                    return new ProbeResult("get.geojs.io", -1L, tz, true);
                });
            }

            CompletionService<ProbeResult> ecs1 = new ExecutorCompletionService<ProbeResult>(pool);
            List<Future<ProbeResult>> futs1 = new ArrayList<Future<ProbeResult>>(phase1.size());
            for (Callable<ProbeResult> c : phase1) {
                futs1.add(ecs1.submit(c));
            }

            long p1Deadline = SystemClock.elapsedRealtime() + PHASE1_DEADLINE_MS;
            boolean ipApiDone = !autoTz;
            boolean httpsTimeApplied = false;
            List<Long> sntpSamplesMs = new ArrayList<Long>();
            String sntpQuorumSrc = null;
            int pending1 = futs1.size();
            while (pending1 > 0) {
                boolean timeDone = httpsTimeApplied || !autoTime;
                boolean tzDone = tzApplied || ipApiDone;
                if (timeDone && tzDone) {
                    break;
                }
                long rem = p1Deadline - SystemClock.elapsedRealtime();
                if (rem <= 0L) {
                    break;
                }
                long waitMs = (timeDone && autoTz && !ipApiDone) ? Math.min(rem, 600L) : rem;
                Future<ProbeResult> done = ecs1.poll(waitMs, TimeUnit.MILLISECONDS);
                if (done == null) {
                    break;
                }
                pending1--;
                try {
                    ProbeResult pr = done.get();
                    if (pr != null) {
                        if (pr.isIpApi) {
                            ipApiDone = true;
                        }
                        if (autoTime && isValidEpochMs(pr.utcMs)) {
                            boolean isHttps = pr.source != null && pr.source.startsWith("https_date:");
                            if (isHttps && !httpsTimeApplied) {
                                if (applyUtcTimeIfNeeded(alarmManager, pr.utcMs, pr.source)) {
                                    syncedUtcMs = pr.utcMs;
                                    timeSource = pr.source;
                                    timeApplied = true;
                                    httpsTimeApplied = true;
                                }
                            } else if (!isHttps && coldBootClock) {
                                sntpSamplesMs.add(pr.utcMs);
                                if (sntpQuorumSrc == null) sntpQuorumSrc = pr.source;
                            }
                        }
                        if (autoTz && !tzApplied && isValidIanaTimeZone(pr.tzId)) {
                            if (applyTimeZoneIfNeeded(alarmManager, pr.tzId, pr.source)) {
                                syncedTz = pr.tzId;
                                tzSource = pr.source;
                                tzApplied = true;
                            }
                        }
                    }
                } catch (Throwable ignored) { android.util.Log.d("StormTimeSync", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
            // Only apply SNTP bootstrap on cold boot when >=2 independent hosts agree within 5 seconds
            if (autoTime && !timeApplied && coldBootClock && sntpSamplesMs.size() >= 2) {
                long quorumMs = -1L;
                for (int i = 0; i < sntpSamplesMs.size() && quorumMs < 0L; i++) {
                    for (int j = i + 1; j < sntpSamplesMs.size(); j++) {
                        if (Math.abs(sntpSamplesMs.get(i) - sntpSamplesMs.get(j)) <= 5_000L) {
                            quorumMs = (sntpSamplesMs.get(i) + sntpSamplesMs.get(j)) / 2L;
                            break;
                        }
                    }
                }
                if (isValidEpochMs(quorumMs) && applyUtcTimeIfNeeded(alarmManager, quorumMs, "sntp_quorum:" + sntpQuorumSrc)) {
                    syncedUtcMs = quorumMs;
                    timeSource = "sntp_quorum";
                    timeApplied = true;
                }
            }
            cancelAll(futs1);

            // Phase 2: Parallel Geo-IP race if timezone still not detected from ip-api.com
            if (autoTz && !tzApplied && !Thread.currentThread().isInterrupted()) {
                final boolean needTimeToo = autoTime && !timeApplied;
                List<Callable<ProbeResult>> phase2 = new ArrayList<Callable<ProbeResult>>();
                phase2.add(() -> new ProbeResult("get.geojs.io", -1L,
                        fetchGeoJsonTimezone("https://get.geojs.io/v1/ip/geo.json", "timezone", null), false));
                phase2.add(() -> new ProbeResult("ipwho.is", -1L, fetchIpWhoIsTimezone(), false));
                phase2.add(() -> {
                    HttpResult wt = fetchHttp("https://worldtimeapi.org/api/ip", "GET", true);
                    if (wt == null || wt.body == null) return new ProbeResult("worldtimeapi.org", -1L, null, false);
                    try {
                        JSONObject obj = new JSONObject(wt.body);
                        String tz = obj.optString("timezone", null);
                        long ut = needTimeToo ? obj.optLong("unixtime", 0L) * 1000L : -1L;
                        return new ProbeResult("worldtimeapi.org", ut, tz, false);
                    } catch (Throwable t) {
                        return new ProbeResult("worldtimeapi.org", -1L, null, false);
                    }
                });
                phase2.add(() -> new ProbeResult("ipinfo.io", -1L,
                        fetchGeoJsonTimezone("https://ipinfo.io/json", "timezone", null), false));
                phase2.add(() -> new ProbeResult("timeapi.io", -1L,
                        fetchGeoJsonTimezone("https://timeapi.io/api/Time/current/ip", "timeZone", null), false));

                CompletionService<ProbeResult> ecs2 = new ExecutorCompletionService<ProbeResult>(pool);
                List<Future<ProbeResult>> futs2 = new ArrayList<Future<ProbeResult>>(phase2.size());
                for (Callable<ProbeResult> c : phase2) {
                    futs2.add(ecs2.submit(c));
                }
                long p2Deadline = SystemClock.elapsedRealtime() + PHASE2_DEADLINE_MS;
                int pending2 = futs2.size();
                while (pending2 > 0) {
                    if (tzApplied && timeApplied) break;
                    long rem = p2Deadline - SystemClock.elapsedRealtime();
                    if (rem <= 0L) break;
                    Future<ProbeResult> done = ecs2.poll(rem, TimeUnit.MILLISECONDS);
                    if (done == null) break;
                    pending2--;
                    try {
                        ProbeResult pr = done.get();
                        if (pr != null) {
                            if (autoTime && !timeApplied && isValidEpochMs(pr.utcMs)) {
                                if (applyUtcTimeIfNeeded(alarmManager, pr.utcMs, pr.source)) {
                                    syncedUtcMs = pr.utcMs;
                                    timeSource = pr.source;
                                    timeApplied = true;
                                }
                            }
                            if (!tzApplied && isValidIanaTimeZone(pr.tzId)) {
                                if (applyTimeZoneIfNeeded(alarmManager, pr.tzId, pr.source)) {
                                    syncedTz = pr.tzId;
                                    tzSource = pr.source;
                                    tzApplied = true;
                                }
                            }
                        }
                    } catch (Throwable ignored) { android.util.Log.d("StormTimeSync", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
                cancelAll(futs2);
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        } finally {
            pool.shutdownNow();
        }

        boolean timeOk = !autoTime || (timeApplied && isValidEpochMs(syncedUtcMs));
        boolean tzOk = !autoTz || (tzApplied && isValidIanaTimeZone(syncedTz));
        if (isValidEpochMs(syncedUtcMs) || isValidIanaTimeZone(syncedTz)) {
            saveDiagnostics(appCtx, syncedUtcMs, timeSource, syncedTz, tzSource);
        }
        if (timeOk && tzOk) {
            lastSuccessfulElapsedMs = SystemClock.elapsedRealtime();
            ONESHOT_RETRIES.set(0);
            return true;
        }
        return false;
    }

    private static void cancelAll(List<Future<ProbeResult>> futures) {
        for (Future<ProbeResult> f : futures) {
            if (!f.isDone()) {
                f.cancel(true);
            }
        }
    }

    private static boolean applyUtcTimeIfNeeded(AlarmManager am, long utcMs, String source) {
        try {
            long driftMs = Math.abs(utcMs - System.currentTimeMillis());
            if (driftMs > 2000L) {
                am.setTime(utcMs);
                Log.i(TAG, "Updated UTC time via " + source + " (drift=" + driftMs + "ms)");
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "AlarmManager.setTime failed (" + source + "): " + t.getMessage());
            return false;
        }
    }

    private static boolean applyTimeZoneIfNeeded(AlarmManager am, String tzId, String source) {
        try {
            String curTz = TimeZone.getDefault().getID();
            if (!tzId.equals(curTz)) {
                am.setTimeZone(tzId);
                Log.i(TAG, "Updated timezone " + curTz + " -> " + tzId + " via " + source);
            }
            return true;
        } catch (Throwable t) {
            Log.w(TAG, "AlarmManager.setTimeZone failed (" + tzId + ", " + source + "): " + t.getMessage());
            return false;
        }
    }

    private static void saveDiagnostics(Context ctx, long utcMs, String timeSource, String tzId, String tzSource) {
        try {
            SharedPreferences prefs = ctx.getSharedPreferences(CatalogParser.PREFS_NAME, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = prefs.edit();
            if (isValidEpochMs(utcMs) && timeSource != null) {
                ed.putLong(PREF_LAST_TIME_SYNC_MS, utcMs);
                ed.putString(PREF_LAST_TIME_SOURCE, timeSource);
            }
            if (isValidIanaTimeZone(tzId) && tzSource != null) {
                ed.putString(PREF_LAST_TZ_SYNC_ID, tzId);
                ed.putString(PREF_LAST_TZ_SOURCE, tzSource);
            }
            ed.apply();
        } catch (Throwable ignored) { android.util.Log.d("StormTimeSync", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private static long querySntp(String host) {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(SNTP_TIMEOUT_MS);
            InetAddress addr = InetAddress.getByName(host);
            byte[] buf = new byte[NTP_PACKET_SIZE];
            buf[0] = 0x1B;

            long requestTimeMs = System.currentTimeMillis();
            long requestTicks = SystemClock.elapsedRealtime();
            writeNtpTimestamp(buf, 40, requestTimeMs);

            DatagramPacket req = new DatagramPacket(buf, buf.length, addr, NTP_PORT);
            socket.send(req);

            DatagramPacket resp = new DatagramPacket(buf, buf.length);
            socket.receive(resp);
            long responseTicks = SystemClock.elapsedRealtime();

            if (resp.getLength() < NTP_PACKET_SIZE) {
                return -1L;
            }
            int leap = (buf[0] >> 6) & 0x3;
            int mode = buf[0] & 0x7;
            int stratum = buf[1] & 0xFF;
            if (leap == 3 || (mode != 4 && mode != 5) || stratum < 1 || stratum > 15) {
                return -1L;
            }

            long roundTripMs = responseTicks - requestTicks;
            if (roundTripMs < 0L || roundTripMs > 5000L) {
                return -1L;
            }

            long receiveTimeMs = readNtpTimestamp(buf, 32);
            long transmitTimeMs = readNtpTimestamp(buf, 40);
            if (!isValidEpochMs(receiveTimeMs) || !isValidEpochMs(transmitTimeMs)) {
                return -1L;
            }

            long clockOffsetMs = (transmitTimeMs - receiveTimeMs + roundTripMs) / 2L;
            long utcMs = receiveTimeMs + clockOffsetMs;
            return isValidEpochMs(utcMs) ? utcMs : -1L;
        } catch (Throwable t) {
            return -1L;
        }
    }

    private static void writeNtpTimestamp(byte[] buf, int offset, long epochMs) {
        if (epochMs <= 0L) return;
        long sec = (epochMs / 1000L) + OFFSET_1900_TO_1970;
        long frac = ((epochMs % 1000L) << 32) / 1000L;
        write32(buf, offset, sec);
        write32(buf, offset + 4, frac);
    }

    private static void write32(byte[] buf, int offset, long val) {
        buf[offset] = (byte) ((val >> 24) & 0xFF);
        buf[offset + 1] = (byte) ((val >> 16) & 0xFF);
        buf[offset + 2] = (byte) ((val >> 8) & 0xFF);
        buf[offset + 3] = (byte) (val & 0xFF);
    }

    private static long readNtpTimestamp(byte[] buf, int offset) {
        long seconds = read32(buf, offset);
        long fraction = read32(buf, offset + 4);
        if (seconds == 0L && fraction == 0L) {
            return -1L;
        }
        long unixSeconds = (seconds >= OFFSET_1900_TO_1970)
                ? (seconds - OFFSET_1900_TO_1970)
                : (seconds + 0x100000000L - OFFSET_1900_TO_1970);
        return (unixSeconds * 1000L) + ((fraction * 1000L) >>> 32);
    }

    private static long read32(byte[] buf, int offset) {
        return ((buf[offset] & 0xFFL) << 24)
                | ((buf[offset + 1] & 0xFFL) << 16)
                | ((buf[offset + 2] & 0xFFL) << 8)
                | (buf[offset + 3] & 0xFFL);
    }

    private static HttpResult fetchHttp(String urlStr, String method, boolean readBody) {
        if (urlStr == null || !urlStr.regionMatches(true, 0, "https://", 0, 8)) {
            return null;
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL(urlStr);
            if (!"https".equalsIgnoreCase(url.getProtocol())) {
                return null;
            }
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setConnectTimeout(HTTP_CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(HTTP_READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", CatalogParser.UA_CHROME);
            conn.setRequestProperty("Accept", "application/json,*/*");

            int code = conn.getResponseCode();
            long dateMs = conn.getDate();
            if (code < 200 || code >= 400) {
                return null;
            }
            String body = null;
            if (readBody) {
                try (InputStream is = conn.getInputStream()) {
                    body = readUtf8Limited(is, 65536);
                }
            }
            return new HttpResult(body, dateMs);
        } catch (Throwable t) {
            return null;
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readUtf8Limited(InputStream is, int maxBytes) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] tmp = new byte[2048];
        int total = 0;
        int n;
        while ((n = is.read(tmp)) != -1) {
            int take = Math.min(n, maxBytes - total);
            if (take > 0) {
                out.write(tmp, 0, take);
                total += take;
            }
            if (total >= maxBytes) break;
        }
        return new String(out.toByteArray(), StandardCharsets.UTF_8);
    }

    private static long fetchYandexTimeMs() {
        HttpResult res = fetchHttp("https://yandex.ru/time/sync.json", "GET", true);
        if (res == null || res.body == null) return -1L;
        try {
            JSONObject obj = new JSONObject(res.body);
            long t = obj.optLong("time", -1L);
            if (isValidEpochMs(t)) return t;
        } catch (Throwable ignored) { android.util.Log.d("StormTimeSync", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return isValidEpochMs(res.dateMs) ? res.dateMs : -1L;
    }

    private static String parseIpApiTimezone(String body) {
        if (body == null || body.isEmpty()) return null;
        try {
            JSONObject obj = new JSONObject(body);
            if (!"success".equalsIgnoreCase(obj.optString("status", ""))) {
                return null;
            }
            return obj.optString("timezone", null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String fetchGeoJsonTimezone(String url, String key, String nestedObjKey) {
        HttpResult res = fetchHttp(url, "GET", true);
        if (res == null || res.body == null) return null;
        try {
            JSONObject obj = new JSONObject(res.body);
            if (nestedObjKey != null) {
                obj = obj.optJSONObject(nestedObjKey);
                if (obj == null) return null;
            }
            return obj.optString(key, null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String fetchIpWhoIsTimezone() {
        HttpResult res = fetchHttp("https://ipwho.is/", "GET", true);
        if (res == null || res.body == null) return null;
        try {
            JSONObject obj = new JSONObject(res.body);
            if (!obj.optBoolean("success", false)) {
                return null;
            }
            JSONObject tz = obj.optJSONObject("timezone");
            return tz != null ? tz.optString("id", null) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static boolean isValidEpochMs(long epochMs) {
        return epochMs >= MIN_VALID_EPOCH_MS && epochMs <= MAX_VALID_EPOCH_MS;
    }

    private static Set<String> getValidTzIds() {
        Set<String> ids = cachedValidTzIds;
        if (ids == null) {
            String[] raw = TimeZone.getAvailableIDs();
            HashSet<String> set = new HashSet<String>(raw.length);
            Collections.addAll(set, raw);
            cachedValidTzIds = set;
            ids = set;
        }
        return ids;
    }

    private static boolean isValidIanaTimeZone(String tzId) {
        if (tzId == null || tzId.isEmpty() || tzId.indexOf('/') <= 0) {
            return false;
        }
        return getValidTzIds().contains(tzId);
    }
}
