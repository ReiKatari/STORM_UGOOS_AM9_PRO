package com.storm.atvupdater;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.StatFs;
import android.os.SystemClock;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Silent Virtual A/B firmware OTA checker, chunked resumable downloader, and storm_ota.sh IPC client.
 * Mirrors: STORM GAMES WORLD first, GitHub fallback. Strictly silent when no newer build exists.
 */
public final class FirmwareOtaManager {
    private static final String PREFS_NAME = "storm_fw_ota";
    private static final String KEY_CACHED_MANIFEST = "cached_manifest_json";
    private static final String KEY_SKIPPED_BUILD = "skipped_build_num";
    private static final String KEY_PROMPTED_BOOT = "prompted_boot_count";
    private static final String KEY_LAST_CHECK_MS = "last_check_ms";

    private static final String[] MANIFEST_URLS = {
            "https://stormgamesworld.ru/api/programs/raw?repo=STORM_UGOOS_AM9_PRO&path=docs%2Fota_manifest.json",
            "https://raw.githubusercontent.com/ReiKatari/STORM_UGOOS_AM9_PRO/main/docs/ota_manifest.json"
    };

    private static final String FILE_OTA_REQ = "ota_req";
    private static final String FILE_OTA_HEADERS = "ota_headers.txt";
    private static final String FILE_OTA_STATUS = "ota_status.json";
    private static final String STAGE_DIR_NAME = "ota_stage";
    private static final String STAGE_BIN_NAME = "storm_ota.bin";

    private static final long MIN_EXTRA_FREE_BYTES = 2_600_000_000L; // 2.6 GB buffer for Virtual A/B COW
    private static final int CONNECT_TIMEOUT_MS = 12_000;
    private static final int READ_TIMEOUT_MS = 25_000;
    private static final long APPLY_POLL_TIMEOUT_MS = 25L * 60L * 1000L;

    private static final AtomicBoolean CHECK_IN_FLIGHT = new AtomicBoolean(false);
    private static final AtomicBoolean INSTALL_RUNNING = new AtomicBoolean(false);
    private static final AtomicBoolean CANCEL_REQUESTED = new AtomicBoolean(false);
    private static volatile ProgressListener ACTIVE_LISTENER = null;
    private static volatile int LAST_PCT = 0;
    private static volatile String LAST_MSG = "";

    public static final class OtaPart {
        public final String name;
        public final long size;
        public final String sha256;
        public final List<String> urls;

        OtaPart(String name, long size, String sha256, List<String> urls) {
            this.name = name;
            this.size = size;
            this.sha256 = sha256;
            this.urls = urls;
        }
    }

    public static final class FirmwareManifest {
        public final int schema;
        public final String device;
        public final String version;
        public final int buildNum;
        public final int minBuildNum;
        public final String releasedAt;
        public final String changelogRu;
        public final String changelogEn;
        public final long payloadSize;
        public final String payloadSha256;
        public final List<String> payloadHeaders;
        public final List<OtaPart> parts;

        FirmwareManifest(
                int schema, String device, String version, int buildNum, int minBuildNum,
                String releasedAt, String changelogRu, String changelogEn, long payloadSize, String payloadSha256,
                List<String> payloadHeaders, List<OtaPart> parts) {
            this.schema = schema;
            this.device = device;
            this.version = version;
            this.buildNum = buildNum;
            this.minBuildNum = minBuildNum;
            this.releasedAt = releasedAt;
            this.changelogRu = changelogRu;
            this.changelogEn = changelogEn;
            this.payloadSize = payloadSize;
            this.payloadSha256 = payloadSha256;
            this.payloadHeaders = payloadHeaders;
            this.parts = parts;
        }

        public String getLocalizedChangelog() {
            String lang = Locale.getDefault() != null ? Locale.getDefault().getLanguage() : "ru";
            if (!"ru".equalsIgnoreCase(lang) && changelogEn != null && !changelogEn.isEmpty()) {
                return changelogEn;
            }
            if (changelogRu != null && !changelogRu.isEmpty()) {
                return changelogRu;
            }
            return changelogEn != null ? changelogEn : "";
        }
    }

    public static final class OtaStatus {
        public final String phase;
        public final String op;
        public final int progress;
        public final String error;
        public final String slotCur;
        public final String slotTarget;

        OtaStatus(String phase, String op, int progress, String error, String slotCur, String slotTarget) {
            this.phase = phase;
            this.op = op;
            this.progress = progress;
            this.error = error;
            this.slotCur = slotCur;
            this.slotTarget = slotTarget;
        }
    }

    public interface ProgressListener {
        void onProgress(int percent, String statusText, boolean done, boolean ok, boolean readyReboot);
    }

    private FirmwareOtaManager() {
    }

    public static int getCurrentBuildNum() {
        String raw = SystemControlHal.getSysProp("ro.storm.build_num", "25").trim();
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException ignored) {
            return 25;
        }
    }

    public static String getCurrentVersion() {
        String raw = SystemControlHal.getSysProp("ro.storm.fw_version", "2.2.25").trim();
        if (raw.startsWith("v") || raw.startsWith("V")) {
            raw = raw.substring(1);
        }
        return raw.isEmpty() ? ("2.2." + getCurrentBuildNum()) : raw;
    }

    public static String getCurrentSlot() {
        String s = SystemControlHal.getSysProp("ro.boot.slot_suffix", "_a").trim();
        return ("_b".equals(s) || "_a".equals(s)) ? s : "_a";
    }

    public static String getTargetSlot() {
        return "_a".equals(getCurrentSlot()) ? "_b" : "_a";
    }

    public static boolean isInstallRunning() {
        return INSTALL_RUNNING.get();
    }

    public static void attachActiveListener(ProgressListener listener) {
        ACTIVE_LISTENER = listener;
        if (listener != null && INSTALL_RUNNING.get()) {
            listener.onProgress(LAST_PCT, LAST_MSG != null ? LAST_MSG : "", false, false, false);
        }
    }

    private static void emitProgress(int pct, String msg, boolean done, boolean ok, boolean readyReboot) {
        LAST_PCT = pct;
        LAST_MSG = msg != null ? msg : "";
        ProgressListener l = ACTIVE_LISTENER;
        if (l != null) {
            try {
                l.onProgress(pct, LAST_MSG, done, ok, readyReboot);
            } catch (Throwable ignored) {
            }
        }
    }

    public static FirmwareManifest getCachedManifest(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_CACHED_MANIFEST, null);
        if (raw == null || raw.trim().isEmpty()) return null;
        return parseManifest(raw);
    }

    public static boolean hasPendingFirmwareUpdate(Context ctx) {
        FirmwareManifest m = getCachedManifest(ctx);
        if (m == null) return false;
        if (m.buildNum <= getCurrentBuildNum()) return false;
        if (getCurrentBuildNum() < m.minBuildNum) return false;
        int skipped = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_SKIPPED_BUILD, -1);
        return skipped != m.buildNum;
    }

    public static void skipBuild(Context ctx, int buildNum) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SKIPPED_BUILD, buildNum)
                .apply();
    }

    public static void clearSkipped(Context ctx) {
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_SKIPPED_BUILD)
                .apply();
    }

    public static FirmwareManifest checkSilently(Context ctx, boolean mayPromptUser) {
        if (!CHECK_IN_FLIGHT.compareAndSet(false, true)) {
            return getCachedManifest(ctx);
        }
        Context appCtx = ctx.getApplicationContext();
        try {
            String json = fetchManifestJson();
            if (json == null) {
                return getCachedManifest(appCtx);
            }
            FirmwareManifest parsed = parseManifest(json);
            if (parsed == null) {
                return getCachedManifest(appCtx);
            }
            SharedPreferences sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            sp.edit()
                    .putString(KEY_CACHED_MANIFEST, json)
                    .putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis())
                    .apply();

            int curBuild = getCurrentBuildNum();
            if (parsed.buildNum <= curBuild || curBuild < parsed.minBuildNum) {
                // Strictly silent when up to date!
                return parsed;
            }
            int skipped = sp.getInt(KEY_SKIPPED_BUILD, -1);
            if (mayPromptUser && skipped != parsed.buildNum && !INSTALL_RUNNING.get()) {
                OtaStatus st = readStatus(appCtx);
                boolean active = st != null && ("preparing".equals(st.phase) || "applying".equals(st.phase));
                int bootCount = readBootCount(appCtx);
                int lastPromptBoot = sp.getInt(KEY_PROMPTED_BOOT, -1);
                if (!active && lastPromptBoot != bootCount) {
                    sp.edit().putInt(KEY_PROMPTED_BOOT, bootCount).apply();
                    try {
                        Intent it = new Intent(appCtx, FirmwareUpdateActivity.class);
                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                        it.putExtra("auto_prompt", true);
                        appCtx.startActivity(it);
                    } catch (Throwable ignored) {
                    }
                }
            }
            return parsed;
        } catch (Throwable ignored) {
            return getCachedManifest(appCtx);
        } finally {
            CHECK_IN_FLIGHT.set(false);
        }
    }

    public static OtaStatus readStatus(Context ctx) {
        File f = new File(ctx.getFilesDir(), FILE_OTA_STATUS);
        if (!f.isFile()) return null;
        try {
            String raw = readTextFile(f);
            JSONObject obj = new JSONObject(raw);
            String phase = obj.optString("phase", "idle");
            long tsSec = obj.optLong("ts", 0L);
            long bootEpochSec = (System.currentTimeMillis() - SystemClock.elapsedRealtime()) / 1000L;
            if (("preparing".equals(phase) || "applying".equals(phase))
                    && tsSec > 0L && bootEpochSec > 1_700_000_000L
                    && tsSec < (bootEpochSec - 120L) && !INSTALL_RUNNING.get()) {
                phase = "idle";
            }
            return new OtaStatus(
                    phase,
                    obj.optString("op", "UPDATE_STATUS_IDLE"),
                    obj.optInt("progress", 0),
                    obj.optString("error", ""),
                    obj.optString("slot_cur", getCurrentSlot()),
                    obj.optString("slot_target", getTargetSlot()));
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void requestCancel(Context ctx) {
        CANCEL_REQUESTED.set(true);
        writeControlFile(ctx, FILE_OTA_REQ, "cancel");
    }

    public static void requestReboot(Context ctx) {
        writeControlFile(ctx, FILE_OTA_REQ, "reboot");
    }

    public static void startDownloadAndApply(final Context ctx, final FirmwareManifest manifest, final ProgressListener listener) {
        ACTIVE_LISTENER = listener;
        if (!INSTALL_RUNNING.compareAndSet(false, true)) {
            attachActiveListener(listener);
            return;
        }
        CANCEL_REQUESTED.set(false);
        LAST_PCT = 1;
        LAST_MSG = "";
        final ProgressListener cb = FirmwareOtaManager::emitProgress;
        final Context appCtx = ctx.getApplicationContext();

        Thread t = new Thread(() -> {
            File stageDir = new File(appCtx.getFilesDir(), STAGE_DIR_NAME);
            File stageBin = new File(stageDir, STAGE_BIN_NAME);
            File targetShaFile = new File(stageDir, "stage_target.sha256");
            boolean wipeAllStage = false;
            try {
                if (manifest == null || manifest.parts.isEmpty() || manifest.payloadSize <= 0L) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_bad_manifest), true, false, false);
                    return;
                }
                if (!stageDir.exists() && !stageDir.mkdirs()) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_stage_dir), true, false, false);
                    return;
                }

                // Bind cached verified chunks strictly to current manifest payload SHA-256
                String prevTargetSha = "";
                if (targetShaFile.isFile()) {
                    try {
                        prevTargetSha = readTextFile(targetShaFile).trim();
                    } catch (Throwable ignored) {
                    }
                }
                if (!manifest.payloadSha256.equalsIgnoreCase(prevTargetSha)) {
                    cleanupStage(stageDir);
                    try (FileOutputStream tfos = new FileOutputStream(targetShaFile)) {
                        tfos.write(manifest.payloadSha256.getBytes(StandardCharsets.UTF_8));
                    }
                }

                long cachedVerifiedBytes = 0L;
                for (OtaPart p : manifest.parts) {
                    File okf = safeStageFile(stageDir, p.name + ".part.ok");
                    if (okf != null && okf.isFile() && okf.length() == p.size) {
                        cachedVerifiedBytes += p.size;
                    }
                }

                long avail = getDataAvailableBytes();
                long need = Math.max(0L, manifest.payloadSize - cachedVerifiedBytes) + MIN_EXTRA_FREE_BYTES;
                if (avail > 0L && avail < need) {
                    String msg = appCtx.getString(R.string.ota_err_low_space,
                            avail / 1_073_741_824.0, need / 1_073_741_824.0);
                    cb.onProgress(0, msg, true, false, false);
                    return;
                }

                // Clean stale partial assembled payload before reassembly (keep verified *.part.ok chunks!)
                if (stageBin.exists()) stageBin.delete();

                long totalBytes = manifest.payloadSize;
                long downloadedSoFar = 0L;
                List<File> verifiedParts = new ArrayList<>();

                for (int i = 0; i < manifest.parts.size(); i++) {
                    if (CANCEL_REQUESTED.get()) {
                        wipeAllStage = true;
                        cb.onProgress(0, appCtx.getString(R.string.ota_msg_cancelled), true, false, false);
                        return;
                    }
                    OtaPart part = manifest.parts.get(i);
                    File partFile = safeStageFile(stageDir, part.name + ".part");
                    File okFile = safeStageFile(stageDir, part.name + ".part.ok");
                    if (partFile == null || okFile == null) {
                        wipeAllStage = true;
                        cb.onProgress(0, appCtx.getString(R.string.ota_err_bad_manifest), true, false, false);
                        return;
                    }
                    final int partIdx = i + 1;
                    final int partCnt = manifest.parts.size();
                    final long baseDone = downloadedSoFar;

                    if (okFile.isFile() && okFile.length() == part.size
                            && part.sha256.equalsIgnoreCase(sha256File(okFile))) {
                        downloadedSoFar += part.size;
                        verifiedParts.add(okFile);
                        int pct = (int) Math.min(49L, (downloadedSoFar * 48L) / Math.max(1L, totalBytes));
                        cb.onProgress(pct, appCtx.getString(R.string.ota_prog_verify_part, partIdx, partCnt),
                                false, false, false);
                        continue;
                    }
                    if (okFile.exists()) okFile.delete();

                    boolean partOk = downloadPartWithMirrors(part, partFile, (got) -> {
                        int pct = (int) Math.min(48L, ((baseDone + got) * 48L) / Math.max(1L, totalBytes));
                        String msg = appCtx.getString(R.string.ota_prog_downloading,
                                partIdx, partCnt,
                                (baseDone + got) / 1_048_576.0,
                                totalBytes / 1_048_576.0);
                        cb.onProgress(pct, msg, false, false, false);
                    });

                    if (CANCEL_REQUESTED.get()) {
                        wipeAllStage = true;
                        cb.onProgress(0, appCtx.getString(R.string.ota_msg_cancelled), true, false, false);
                        return;
                    }
                    if (!partOk) {
                        cb.onProgress(0, appCtx.getString(R.string.ota_err_dl_part, partIdx, partCnt), true, false, false);
                        return;
                    }

                    cb.onProgress(
                            (int) Math.min(49L, ((baseDone + part.size) * 48L) / Math.max(1L, totalBytes)),
                            appCtx.getString(R.string.ota_prog_verify_part, partIdx, partCnt),
                            false, false, false);

                    String partSha = sha256File(partFile);
                    if (!part.sha256.equalsIgnoreCase(partSha)) {
                        partFile.delete();
                        cb.onProgress(0, appCtx.getString(R.string.ota_err_part_sha, partIdx), true, false, false);
                        return;
                    }

                    // Keep verified chunk as .part.ok so retries resume cleanly without re-downloading prior chunks
                    if (!partFile.renameTo(okFile)) {
                        appendFile(partFile, okFile);
                        partFile.delete();
                    }
                    verifiedParts.add(okFile);
                    downloadedSoFar += part.size;
                }

                cb.onProgress(50, appCtx.getString(R.string.ota_prog_verify_full), false, false, false);
                for (File okf : verifiedParts) {
                    appendFile(okf, stageBin);
                    okf.delete();
                }
                if (stageBin.length() != manifest.payloadSize) {
                    wipeAllStage = true;
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_bad_size), true, false, false);
                    return;
                }
                String fullSha = sha256File(stageBin);
                if (!manifest.payloadSha256.equalsIgnoreCase(fullSha)) {
                    wipeAllStage = true;
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_full_sha), true, false, false);
                    return;
                }
                wipeAllStage = true;

                // Hand off to privileged root storm_ota.sh via storm_zapret.sh IPC
                StringBuilder hdr = new StringBuilder();
                for (int i = 0; i < manifest.payloadHeaders.size(); i++) {
                    if (i > 0) hdr.append('\n');
                    hdr.append(manifest.payloadHeaders.get(i));
                }
                hdr.append('\n');
                // Remove old status file before issuing apply so polling waits for fresh status
                new File(appCtx.getFilesDir(), FILE_OTA_STATUS).delete();
                if (!writeControlFile(appCtx, FILE_OTA_HEADERS, hdr.toString())
                        || !writeControlFile(appCtx, FILE_OTA_REQ, "apply")) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_ipc), true, false, false);
                    return;
                }

                String targetSlot = getTargetSlot();
                cb.onProgress(51, appCtx.getString(R.string.ota_prog_starting_slot, targetSlot), false, false, false);

                long startMs = System.currentTimeMillis();
                long deadlineMs = startMs + APPLY_POLL_TIMEOUT_MS;
                boolean sawFreshStatus = false;
                boolean cancelNotified = false;
                boolean cancelReissued = false;
                long cancelStartedAt = 0L;

                while (System.currentTimeMillis() < deadlineMs) {
                    if (CANCEL_REQUESTED.get()) {
                        long nowMs = System.currentTimeMillis();
                        if (!cancelNotified) {
                            cancelNotified = true;
                            cancelStartedAt = nowMs;
                            cb.onProgress(0, appCtx.getString(R.string.ota_prog_cancelling), false, false, false);
                        } else if (!cancelReissued && (nowMs - cancelStartedAt) > 15_000L) {
                            cancelReissued = true;
                            writeControlFile(appCtx, FILE_OTA_REQ, "cancel");
                        } else if ((nowMs - cancelStartedAt) > 25_000L) {
                            cb.onProgress(0, appCtx.getString(R.string.ota_msg_cancelled), true, false, false);
                            return;
                        }
                    }
                    try {
                        Thread.sleep(700L);
                    } catch (InterruptedException ignored) {
                        break;
                    }
                    OtaStatus st = readStatus(appCtx);
                    if (st == null) {
                        if (System.currentTimeMillis() - startMs > 25_000L) {
                            cb.onProgress(0, appCtx.getString(R.string.ota_err_svc_unresponsive), true, false, false);
                            return;
                        }
                        continue;
                    }
                    sawFreshStatus = true;
                    if ("ready_reboot".equals(st.phase)) {
                        cb.onProgress(100,
                                appCtx.getString(R.string.ota_msg_ready_reboot, manifest.version, st.slotTarget),
                                true, true, true);
                        return;
                    }
                    if ("cancelled".equals(st.phase)) {
                        cb.onProgress(0, appCtx.getString(R.string.ota_msg_cancelled), true, false, false);
                        return;
                    }
                    if ("error".equals(st.phase)) {
                        String err = (st.error != null && !st.error.isEmpty())
                                ? st.error
                                : appCtx.getString(R.string.ota_err_apply_generic);
                        cb.onProgress(0, err, true, false, false);
                        return;
                    }
                    if (!CANCEL_REQUESTED.get()) {
                        int uiPct = 51 + (int) Math.round(Math.max(0, Math.min(100, st.progress)) * 0.48);
                        String label = formatApplyStatus(appCtx, st.op, st.progress, st.slotTarget);
                        cb.onProgress(uiPct, label, false, false, false);
                    }
                }

                writeControlFile(appCtx, FILE_OTA_REQ, "cancel");
                if (!sawFreshStatus) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_ue_timeout), true, false, false);
                } else {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_apply_timeout), true, false, false);
                }
            } catch (Throwable err) {
                String detail = err.getMessage() != null ? err.getMessage() : err.getClass().getSimpleName();
                cb.onProgress(0, appCtx.getString(R.string.ota_err_generic, detail), true, false, false);
            } finally {
                if (wipeAllStage) {
                    cleanupStage(stageDir);
                } else if (stageBin.exists()) {
                    stageBin.delete();
                }
                INSTALL_RUNNING.set(false);
            }
        }, "StormFwOta");
        t.setDaemon(true);
        t.start();
    }

    private interface BytesCallback {
        void onBytes(long bytesInPart);
    }

    private static boolean downloadPartWithMirrors(OtaPart part, File dest, BytesCallback cb) {
        for (int m = 0; m < part.urls.size(); m++) {
            String urlStr = part.urls.get(m);
            if (m > 0 && dest.exists()) {
                // Never mix Range bytes from two different mirrors.
                dest.delete();
            }
            for (int attempt = 1; attempt <= 3; attempt++) {
                if (CANCEL_REQUESTED.get()) return false;
                int rc = downloadFileResumable(urlStr, dest, part.size, cb);
                if (rc == 0) {
                    if (dest.length() == part.size) {
                        return true;
                    }
                    dest.delete();
                } else if (rc == 403 || rc == 404 || rc == 410) {
                    break;
                } else if (rc == 416 && dest.exists()) {
                    dest.delete();
                }
                try {
                    Thread.sleep(1500L * attempt);
                } catch (InterruptedException ignored) {
                    return false;
                }
            }
            if (dest.exists()) {
                dest.delete();
            }
        }
        return false;
    }

    private static int downloadFileResumable(String urlStr, File dest, long expectedSize, BytesCallback cb) {
        HttpURLConnection conn = null;
        try {
            long existing = dest.exists() ? dest.length() : 0L;
            if (existing > expectedSize) {
                dest.delete();
                existing = 0L;
            }
            if (existing == expectedSize && expectedSize > 0L) {
                cb.onBytes(existing);
                return 0;
            }

            conn = openRedirectingConnection(urlStr, existing);
            int code = conn.getResponseCode();
            boolean append = (existing > 0L && code == HttpURLConnection.HTTP_PARTIAL);
            if (code == HttpURLConnection.HTTP_OK && existing > 0L) {
                existing = 0L;
                append = false;
            } else if (code != HttpURLConnection.HTTP_OK && code != HttpURLConnection.HTTP_PARTIAL) {
                return code;
            }

            long total = existing;
            long lastEmit = 0L;
            try (InputStream in = new BufferedInputStream(conn.getInputStream(), 65536);
                 FileOutputStream out = new FileOutputStream(dest, append)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    if (CANCEL_REQUESTED.get()) return -1;
                    out.write(buf, 0, n);
                    total += n;
                    long now = System.currentTimeMillis();
                    if (now - lastEmit >= 250L) {
                        lastEmit = now;
                        cb.onBytes(total);
                    }
                }
                out.flush();
            }
            cb.onBytes(total);
            return total == expectedSize ? 0 : -1;
        } catch (Throwable ignored) {
            return -1;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static HttpURLConnection openRedirectingConnection(String urlStr, long rangeStart) throws Exception {
        String current = urlStr;
        for (int hops = 0; hops < 6; hops++) {
            URL u = new URL(current);
            if (!"https".equalsIgnoreCase(u.getProtocol())) {
                throw new Exception("HTTPS required: " + current);
            }
            HttpURLConnection conn = (HttpURLConnection) u.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "STORM-AM9PRO-OTA/1.0");
            conn.setRequestProperty("Cache-Control", "no-cache");
            if (rangeStart > 0L) {
                conn.setRequestProperty("Range", "bytes=" + rangeStart + "-");
            }
            int code = conn.getResponseCode();
            if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.isEmpty()) throw new Exception("Empty redirect");
                String next = new URL(u, loc).toString();
                if (!"https".equalsIgnoreCase(new URL(next).getProtocol())) {
                    throw new Exception("Blocked insecure redirect: " + next);
                }
                current = next;
                continue;
            }
            return conn;
        }
        throw new Exception("Too many redirects");
    }

    private static String fetchManifestJson() {
        for (String urlStr : MANIFEST_URLS) {
            HttpURLConnection conn = null;
            try {
                conn = openRedirectingConnection(urlStr, 0L);
                if (conn.getResponseCode() != HttpURLConnection.HTTP_OK) continue;
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                try (InputStream in = conn.getInputStream()) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        bos.write(buf, 0, n);
                        if (bos.size() > 262_144) return null;
                    }
                }
                String text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                if (parseManifest(text) != null) return text;
            } catch (Throwable ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return null;
    }

    static FirmwareManifest parseManifest(String raw) {
        try {
            JSONObject obj = new JSONObject(raw);
            int schema = obj.optInt("schema", 0);
            String device = obj.optString("device", "");
            if (schema != 1 || !"AM9PRO".equals(device)) return null;
            String ver = obj.optString("version", "").trim();
            if (ver.startsWith("v") || ver.startsWith("V")) ver = ver.substring(1);
            int buildNum = obj.optInt("build_num", 0);
            int minBuild = obj.optInt("min_build_num", 0);
            long payloadSize = obj.optLong("payload_size", 0L);
            String payloadSha = obj.optString("payload_sha256", "").trim().toLowerCase(Locale.ROOT);
            if (ver.isEmpty() || buildNum <= 0 || payloadSize <= 0L || payloadSha.length() != 64) {
                return null;
            }
            JSONArray hdrArr = obj.getJSONArray("payload_headers");
            List<String> headers = new ArrayList<>();
            for (int i = 0; i < hdrArr.length(); i++) {
                headers.add(hdrArr.getString(i));
            }
            if (headers.size() < 4) return null;

            JSONArray partsArr = obj.getJSONArray("parts");
            List<OtaPart> parts = new ArrayList<>();
            for (int i = 0; i < partsArr.length(); i++) {
                JSONObject po = partsArr.getJSONObject(i);
                String name = po.getString("name");
                long sz = po.getLong("size");
                String sha = po.getString("sha256").trim().toLowerCase(Locale.ROOT);
                JSONArray urlArr = po.getJSONArray("urls");
                List<String> urls = new ArrayList<>();
                for (int j = 0; j < urlArr.length(); j++) {
                    urls.add(urlArr.getString(j));
                }
                if (!isSafePartName(name) || sz <= 0L || sha.length() != 64 || urls.isEmpty()) return null;
                parts.add(new OtaPart(name, sz, sha, urls));
            }
            if (parts.isEmpty()) return null;
            return new FirmwareManifest(
                    schema, device, ver, buildNum, minBuild,
                    obj.optString("released_at", ""),
                    obj.optString("changelog_ru", ""),
                    obj.optString("changelog_en", ""),
                    payloadSize, payloadSha, headers, parts);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean isSafePartName(String name) {
        if (name == null || name.isEmpty() || name.length() > 128) return false;
        if (name.contains("..") || name.contains("/") || name.contains("\\")) return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            boolean ok = (c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z')
                    || (c >= '0' && c <= '9') || c == '.' || c == '_' || c == '-';
            if (!ok) return false;
        }
        return true;
    }

    private static File safeStageFile(File stageDir, String fileName) {
        if (!isSafePartName(fileName)) return null;
        try {
            File base = stageDir.getCanonicalFile();
            File f = new File(base, fileName).getCanonicalFile();
            if (!base.equals(f.getParentFile())) return null;
            return f;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static String formatApplyStatus(Context ctx, String op, int pct, String slotTarget) {
        if ("WAIT_MERGE".equals(op)) {
            return ctx.getString(R.string.ota_op_wait_merge);
        }
        if ("MOVING_PAYLOAD".equals(op)) {
            return ctx.getString(R.string.ota_op_moving_payload);
        }
        if ("UPDATE_STATUS_VERIFYING".equals(op)) {
            return ctx.getString(R.string.ota_op_verifying, pct);
        }
        if ("UPDATE_STATUS_FINALIZING".equals(op)) {
            return ctx.getString(R.string.ota_op_finalizing, slotTarget, pct);
        }
        return ctx.getString(R.string.ota_op_writing, slotTarget, pct);
    }

    private static int readBootCount(Context ctx) {
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), Settings.Global.BOOT_COUNT, 0);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private static long getDataAvailableBytes() {
        try {
            StatFs sf = new StatFs("/data");
            return sf.getAvailableBytes();
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) {
                md.update(buf, 0, n);
            }
        }
        byte[] d = md.digest();
        StringBuilder sb = new StringBuilder(64);
        for (byte b : d) {
            sb.append(String.format(Locale.US, "%02x", b & 0xFF));
        }
        return sb.toString();
    }

    private static void appendFile(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst, true)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
    }

    private static void cleanupStage(File stageDir) {
        try {
            File[] files = stageDir.listFiles();
            if (files != null) {
                for (File f : files) f.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private static String readTextFile(File f) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) >= 0) {
                bos.write(buf, 0, n);
            }
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static boolean writeControlFile(Context ctx, String name, String content) {
        try {
            File dir = ctx.getFilesDir();
            if (!dir.exists() && !dir.mkdirs()) return false;
            File tmp = new File(dir, name + ".tmp");
            File target = new File(dir, name);
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(tmp), StandardCharsets.UTF_8)) {
                w.write(content);
                w.flush();
            }
            if (!tmp.renameTo(target)) {
                try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(target), StandardCharsets.UTF_8)) {
                    w.write(content);
                    w.flush();
                }
                tmp.delete();
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
