package com.storm.atvupdater;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.StatFs;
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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import javax.net.ssl.SSLException;

/**
 * Silent Virtual A/B firmware OTA checker, multi-mirror resumable downloader, offline USB/storage
 * OTA orchestrator, and storm_ota.sh root-IPC client.
 */
public final class FirmwareOtaManager {
    private static final String PREFS_NAME = "storm_fw_ota";
    private static final String KEY_CACHED_MANIFEST = "cached_manifest_json";
    private static final String KEY_SKIPPED_BUILD = "skipped_build_num";
    private static final String KEY_PROMPTED_BOOT = "prompted_boot_count";
    private static final String KEY_LAST_CHECK_MS = "last_check_ms";
    private static final String KEY_MIRROR_MODE = "mirror_mode";
    private static final String KEY_CUSTOM_MANIFEST_URL = "custom_manifest_url";

    public static final String MIRROR_AUTO = "auto";
    public static final String MIRROR_GITHUB_FIRST = "github_first";
    public static final String MIRROR_SGW_ONLY = "sgw_only";
    public static final String MIRROR_GITHUB_ONLY = "github_only";

    private static final String URL_MANIFEST_SGW =
            "https://stormgamesworld.ru/api/programs/raw?repo=STORM_UGOOS_AM9_PRO&path=docs%2Fota_manifest.json";
    private static final String URL_MANIFEST_GH =
            "https://raw.githubusercontent.com/ReiKatari/STORM_UGOOS_AM9_PRO/main/docs/ota_manifest.json";
    private static final String URL_MANIFEST_CDN =
            "https://cdn.jsdelivr.net/gh/ReiKatari/STORM_UGOOS_AM9_PRO@main/docs/ota_manifest.json";

    private static final String FILE_OTA_REQ = "ota_req";
    private static final String FILE_OTA_HEADERS = "ota_headers.txt";
    private static final String FILE_OTA_STATUS = "ota_status.json";
    private static final String FILE_OTA_LOCAL_SRC = "ota_local_src";
    private static final String FILE_OTA_LOCAL_SCAN = "ota_local_scan.json";
    private static final String FILE_OTA_SYS_DIAG = "ota_sys_diag.txt";
    private static final String FILE_OTA_DEBUG_LOG = "ota_debug.log";
    private static final String STAGE_DIR_NAME = "ota_stage";
    private static final String STAGE_BIN_NAME = "storm_ota.bin";
    private static final String OTACERTS_PATH = "/system/etc/security/otacerts.zip";
    private static final String STORM_CERT_ENTRY = "storm_ota.x509.pem";
    private static final String NOTIF_CHANNEL_ID = "storm_fw_ota";
    private static final int NOTIF_ID_OTA = 9101;

    private static final long MIN_EXTRA_FREE_BYTES = 2_600_000_000L; // 2.6 GB buffer for Virtual A/B COW
    private static final int CONNECT_TIMEOUT_MS = 12_000;
    private static final int READ_TIMEOUT_MS = 25_000;
    private static final int MAX_TEXT_FILE_BYTES = 65536;
    private static final long IPC_STARTUP_TIMEOUT_MS = 45_000L;
    private static final long APPLY_POLL_TIMEOUT_MS = 25L * 60L * 1000L;
    private static final Pattern BUILD_VER_RE = Pattern.compile("\\d+\\.\\d+\\.(\\d{1,4})");

    private static final AtomicBoolean CHECK_IN_FLIGHT = new AtomicBoolean(false);
    private static final AtomicBoolean INSTALL_RUNNING = new AtomicBoolean(false);
    private static final AtomicBoolean CANCEL_REQUESTED = new AtomicBoolean(false);
    private static volatile ProgressListener ACTIVE_LISTENER = null;
    private static volatile int LAST_PCT = 0;
    private static volatile String LAST_MSG = "";
    private static volatile boolean LAST_DONE = false;
    private static volatile boolean LAST_OK = false;
    private static volatile boolean LAST_READY_REBOOT = false;
    private static volatile String LAST_NET_ERROR = "";
    private static volatile HttpURLConnection ACTIVE_CONN = null;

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

    public static final class LocalOtaCandidate {
        public final String kind;
        public final String path;
        public final String name;
        public final int parts;
        public final long size;

        LocalOtaCandidate(String kind, String path, String name, int parts, long size) {
            this.kind = kind;
            this.path = path;
            this.name = name;
            this.parts = parts;
            this.size = size;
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
        public final String bootId;

        OtaStatus(String phase, String op, int progress, String error,
                  String slotCur, String slotTarget, String bootId) {
            this.phase = phase;
            this.op = op;
            this.progress = progress;
            this.error = error;
            this.slotCur = slotCur;
            this.slotTarget = slotTarget;
            this.bootId = bootId;
        }
    }

    public interface ProgressListener {
        void onProgress(int percent, String statusText, boolean done, boolean ok, boolean readyReboot);
    }

    private FirmwareOtaManager() {
    }

    public static int getCurrentBuildNum() {
        String raw = SystemControlHal.getSysProp("ro.storm.build_num", "").trim();
        if (!raw.isEmpty()) {
            try {
                int v = Integer.parseInt(raw);
                if (v > 0) return v;
            } catch (NumberFormatException ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        String fwVer = SystemControlHal.getSysProp("ro.storm.fw_version", "").trim();
        int parsed = parseBuildFromVersion(fwVer);
        if (parsed > 0) return parsed;
        String disp = SystemControlHal.getSysProp("ro.build.display.id", "").trim();
        parsed = parseBuildFromVersion(disp);
        return Math.max(0, parsed);
    }

    private static int parseBuildFromVersion(String text) {
        if (text == null || text.isEmpty()) return 0;
        Matcher m = BUILD_VER_RE.matcher(text);
        if (m.find()) {
            try {
                return Integer.parseInt(m.group(1));
            } catch (NumberFormatException ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        return 0;
    }

    public static String getCurrentVersion() {
        String raw = SystemControlHal.getSysProp("ro.storm.fw_version", "").trim();
        if (raw.startsWith("v") || raw.startsWith("V")) {
            raw = raw.substring(1);
        }
        if (!raw.isEmpty()) return raw;
        int b = getCurrentBuildNum();
        return b > 0 ? ("2.2." + b) : "2.2.0";
    }

    public static boolean hasStormOtaCert() {
        File f = new File(OTACERTS_PATH);
        if (!f.isFile()) return false;
        try (ZipFile zf = new ZipFile(f)) {
            ZipEntry e = zf.getEntry(STORM_CERT_ENTRY);
            return e != null && e.getSize() > 128L;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static String getCurrentSlot() {
        String s = SystemControlHal.getSysProp("ro.boot.slot_suffix", "_a").trim();
        return ("_b".equals(s) || "_a".equals(s)) ? s : "_a";
    }

    public static String getTargetSlot() {
        return "_a".equals(getCurrentSlot()) ? "_b" : "_a";
    }

    public static String getKernelBootId() {
        try {
            File f = new File("/proc/sys/kernel/random/boot_id");
            if (f.isFile()) {
                return readTextFile(f).trim();
            }
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return "";
    }

    public static String getLastNetworkError() {
        return LAST_NET_ERROR != null ? LAST_NET_ERROR : "";
    }

    public static String getMirrorMode(Context ctx) {
        String m = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_MIRROR_MODE, MIRROR_AUTO);
        if (MIRROR_GITHUB_FIRST.equals(m) || MIRROR_SGW_ONLY.equals(m) || MIRROR_GITHUB_ONLY.equals(m)) {
            return m;
        }
        return MIRROR_AUTO;
    }

    public static void setMirrorMode(Context ctx, String mode) {
        String safe = (MIRROR_GITHUB_FIRST.equals(mode) || MIRROR_SGW_ONLY.equals(mode)
                || MIRROR_GITHUB_ONLY.equals(mode)) ? mode : MIRROR_AUTO;
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_MIRROR_MODE, safe)
                .apply();
    }

    public static String getCustomManifestUrl(Context ctx) {
        String u = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_CUSTOM_MANIFEST_URL, "");
        return u != null ? u.trim() : "";
    }

    public static boolean setCustomManifestUrl(Context ctx, String url) {
        String trimmed = url != null ? url.trim() : "";
        if (!trimmed.isEmpty()) {
            try {
                URL parsed = new URL(trimmed);
                if (!"https".equalsIgnoreCase(parsed.getProtocol())
                        || parsed.getHost() == null || parsed.getHost().isEmpty()) {
                    return false;
                }
            } catch (Throwable ignored) {
                return false;
            }
        }
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CUSTOM_MANIFEST_URL, trimmed)
                .apply();
        return true;
    }

    private static List<String> buildManifestUrls(Context ctx) {
        List<String> urls = new ArrayList<>();
        String custom = getCustomManifestUrl(ctx);
        if (!custom.isEmpty()) {
            urls.add(custom);
        }
        String mode = getMirrorMode(ctx);
        if (MIRROR_SGW_ONLY.equals(mode)) {
            urls.add(URL_MANIFEST_SGW);
        } else if (MIRROR_GITHUB_ONLY.equals(mode)) {
            urls.add(URL_MANIFEST_GH);
            urls.add(URL_MANIFEST_CDN);
        } else if (MIRROR_GITHUB_FIRST.equals(mode)) {
            urls.add(URL_MANIFEST_GH);
            urls.add(URL_MANIFEST_CDN);
            urls.add(URL_MANIFEST_SGW);
        } else {
            urls.add(URL_MANIFEST_SGW);
            urls.add(URL_MANIFEST_GH);
            urls.add(URL_MANIFEST_CDN);
        }
        return urls;
    }

    private static List<String> orderPartMirrors(Context ctx, List<String> rawUrls) {
        List<String> sgw = new ArrayList<>();
        List<String> gh = new ArrayList<>();
        List<String> other = new ArrayList<>();
        for (String u : rawUrls) {
            String low = u.toLowerCase(Locale.ROOT);
            if (low.contains("stormgamesworld.ru")) sgw.add(u);
            else if (low.contains("github.com") || low.contains("githubusercontent.com")) gh.add(u);
            else other.add(u);
        }
        String mode = getMirrorMode(ctx);
        List<String> out = new ArrayList<>();
        if (MIRROR_SGW_ONLY.equals(mode)) {
            out.addAll(sgw);
            out.addAll(other);
        } else if (MIRROR_GITHUB_ONLY.equals(mode)) {
            out.addAll(gh);
            out.addAll(other);
        } else if (MIRROR_GITHUB_FIRST.equals(mode)) {
            out.addAll(gh);
            out.addAll(other);
            out.addAll(sgw);
        } else {
            out.addAll(sgw);
            out.addAll(gh);
            out.addAll(other);
        }
        if (out.isEmpty()) out.addAll(rawUrls);
        return out;
    }

    public static boolean isInstallRunning() {
        return INSTALL_RUNNING.get();
    }

    public static void detachActiveListener(ProgressListener listener) {
        if (listener == null || ACTIVE_LISTENER == listener) {
            ACTIVE_LISTENER = null;
        }
    }

    public static void attachActiveListener(ProgressListener listener) {
        ACTIVE_LISTENER = listener;
        if (listener != null && (INSTALL_RUNNING.get() || (LAST_DONE && LAST_MSG != null && !LAST_MSG.isEmpty()))) {
            listener.onProgress(LAST_PCT, LAST_MSG != null ? LAST_MSG : "",
                    !INSTALL_RUNNING.get() && LAST_DONE, LAST_OK, LAST_READY_REBOOT);
        }
    }

    private static void emitProgress(int pct, String msg, boolean done, boolean ok, boolean readyReboot) {
        LAST_PCT = pct;
        LAST_MSG = msg != null ? msg : "";
        LAST_DONE = done;
        LAST_OK = ok;
        LAST_READY_REBOOT = readyReboot;
        ProgressListener l = ACTIVE_LISTENER;
        if (l != null) {
            try {
                l.onProgress(pct, LAST_MSG, done, ok, readyReboot);
            } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }

    public static FirmwareManifest getCachedManifest(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String raw = sp.getString(KEY_CACHED_MANIFEST, null);
        if (raw == null || raw.trim().isEmpty()) return null;
        String customHost = safeHost(getCustomManifestUrl(ctx));
        return parseManifest(raw, customHost);
    }

    public static boolean hasPendingFirmwareUpdate(Context ctx) {
        FirmwareManifest m = getCachedManifest(ctx);
        if (m == null) return false;
        int cur = getCurrentBuildNum();
        if (m.buildNum <= cur) return false;
        if (cur < m.minBuildNum || !hasStormOtaCert()) return false;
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
            String json = fetchManifestJson(appCtx);
            if (json == null) {
                return null;
            }
            String customUrl = getCustomManifestUrl(appCtx);
            String customHost = (customUrl != null && !customUrl.isEmpty()) ? safeHost(customUrl) : null;
            FirmwareManifest parsed = parseManifest(json, customHost);
            if (parsed == null) {
                LAST_NET_ERROR = "Invalid OTA manifest JSON";
                return null;
            }
            LAST_NET_ERROR = "";
            SharedPreferences sp = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            sp.edit()
                    .putString(KEY_CACHED_MANIFEST, json)
                    .putLong(KEY_LAST_CHECK_MS, System.currentTimeMillis())
                    .apply();

            int curBuild = getCurrentBuildNum();
            if (parsed.buildNum <= curBuild || curBuild < parsed.minBuildNum || !hasStormOtaCert()) {
                return parsed;
            }
            int skipped = sp.getInt(KEY_SKIPPED_BUILD, -1);
            if (mayPromptUser && skipped != parsed.buildNum && !INSTALL_RUNNING.get()) {
                OtaStatus st = readStatus(appCtx);
                boolean active = st != null && ("preparing".equals(st.phase) || "applying".equals(st.phase));
                int bootCount = readBootCount(appCtx);
                int lastPromptBoot = sp.getInt(KEY_PROMPTED_BOOT, -1);
                if (!active && lastPromptBoot != bootCount) {
                    Intent it = new Intent(appCtx, FirmwareUpdateActivity.class);
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                    it.putExtra("auto_prompt", true);
                    boolean launched = false;
                    try {
                        appCtx.startActivity(it);
                        launched = true;
                    } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    postUpdateNotification(appCtx, parsed);
                    if (launched) {
                        sp.edit().putInt(KEY_PROMPTED_BOOT, bootCount).apply();
                    }
                }
            }
            return parsed;
        } catch (Throwable err) {
            LAST_NET_ERROR = err.getClass().getSimpleName() + ": " + (err.getMessage() != null ? err.getMessage() : "");
            return null;
        } finally {
            CHECK_IN_FLIGHT.set(false);
        }
    }

    private static void postUpdateNotification(Context appCtx, FirmwareManifest m) {
        try {
            NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel ch = new NotificationChannel(
                    NOTIF_CHANNEL_ID,
                    appCtx.getString(R.string.fw_update_title),
                    NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
            Intent it = new Intent(appCtx, FirmwareUpdateActivity.class);
            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent pi = PendingIntent.getActivity(
                    appCtx, NOTIF_ID_OTA, it,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(appCtx, NOTIF_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_stat_storm)
                    .setContentTitle(appCtx.getString(R.string.fw_notif_title, m.version))
                    .setContentText(appCtx.getString(R.string.fw_notif_text, getTargetSlot()))
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIF_ID_OTA, n);
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    public static OtaStatus readStatus(Context ctx) {
        File f = new File(ctx.getFilesDir(), FILE_OTA_STATUS);
        if (!f.isFile()) return null;
        try {
            String raw = readTextFile(f);
            JSONObject obj = new JSONObject(raw);
            String phase = obj.optString("phase", "idle");
            String op = obj.optString("op", "UPDATE_STATUS_IDLE");
            int prog = obj.optInt("progress", 0);
            String err = obj.optString("error", "");
            String slotCur = obj.optString("slot_cur", getCurrentSlot());
            String slotTarget = obj.optString("slot_target", getTargetSlot());
            String statusBootId = obj.optString("boot_id", "").trim();
            String curBootId = getKernelBootId();
            if (!INSTALL_RUNNING.get()
                    && !statusBootId.isEmpty() && !curBootId.isEmpty()
                    && !statusBootId.equals(curBootId)) {
                phase = "idle";
                op = "UPDATE_STATUS_IDLE";
                prog = 0;
                err = "";
                slotCur = getCurrentSlot();
                slotTarget = getTargetSlot();
            } else if ("error".equals(phase) && "1|".equals(err.trim())) {
                // Backward-compatible self-heal for legacy 2.2.29/2.2.30 mksh RC parser false error
                phase = "ready_reboot";
                op = "UPDATED_NEED_REBOOT";
                prog = 100;
                err = "";
            }
            return new OtaStatus(
                    phase,
                    op,
                    prog,
                    err,
                    slotCur,
                    slotTarget,
                    statusBootId);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static void requestCancel(Context ctx) {
        CANCEL_REQUESTED.set(true);
        HttpURLConnection c = ACTIVE_CONN;
        if (c != null) {
            try {
                c.disconnect();
            } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        writeControlFile(ctx, FILE_OTA_REQ, "cancel");
    }

    public static boolean requestReboot(Context ctx) {
        return writeControlFile(ctx, FILE_OTA_REQ, "reboot");
    }

    public static boolean requestRebootToFlashMode(Context ctx) {
        return writeControlFile(ctx, FILE_OTA_REQ, "reboot_update");
    }

    public static boolean requestRebootToRecovery(Context ctx) {
        return writeControlFile(ctx, FILE_OTA_REQ, "reboot_recovery");
    }

    public static boolean requestDiagRefresh(Context ctx) {
        return writeControlFile(ctx, FILE_OTA_REQ, "diag");
    }

    /**
     * Trigger root-level USB/storage scan via storm_ota.sh scan_local and return discovered
     * CrAU v2 single .bin or split .bin.001..N OTA candidates.
     */
    public static List<LocalOtaCandidate> scanLocalOta(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        File scanFile = new File(appCtx.getFilesDir(), FILE_OTA_LOCAL_SCAN);
        scanFile.delete();
        if (!writeControlFile(appCtx, FILE_OTA_REQ, "scan_local")) {
            return new ArrayList<>();
        }
        long deadline = System.currentTimeMillis() + 12_000L;
        while (System.currentTimeMillis() < deadline) {
            if (scanFile.isFile() && scanFile.length() >= 2L) {
                break;
            }
            try {
                Thread.sleep(250L);
            } catch (InterruptedException ignored) {
                break;
            }
        }
        List<LocalOtaCandidate> out = new ArrayList<>();
        if (!scanFile.isFile()) return out;
        try {
            JSONArray arr = new JSONArray(readTextFile(scanFile));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                String kind = o.optString("kind", "single");
                String path = o.optString("path", "");
                String name = o.optString("name", "");
                int parts = o.optInt("parts", 1);
                long size = o.optLong("size", 0L);
                if (!path.isEmpty() && !name.isEmpty() && size > 0L) {
                    out.add(new LocalOtaCandidate(kind, path, name, parts, size));
                }
            }
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return out;
    }

    public static String getDiagnosticsText(Context ctx) {
        Context appCtx = ctx.getApplicationContext();
        StringBuilder sb = new StringBuilder();
        sb.append("Version: ").append(getCurrentVersion())
                .append(" (build ").append(getCurrentBuildNum()).append(")\n");
        sb.append("Slot: ").append(getCurrentSlot()).append(" -> ").append(getTargetSlot()).append("\n");
        sb.append("STORM OTA cert (otacerts.zip): ").append(hasStormOtaCert() ? "OK" : "MISSING").append("\n");
        long avail = getDataAvailableBytes(appCtx);
        sb.append("/data free: ").append(String.format(Locale.US, "%.2f GB", avail / 1_073_741_824.0)).append("\n");
        sb.append("Mirror mode: ").append(getMirrorMode(appCtx)).append("\n");
        String custom = getCustomManifestUrl(appCtx);
        if (!custom.isEmpty()) {
            sb.append("Custom URL: ").append(custom).append("\n");
        }
        sb.append("VPN active: ").append(TimeRegionSync.isVpnActive(appCtx) ? "YES" : "NO").append("\n");
        String writeBoot = SystemControlHal.getSysProp("ubootenv.var.write_boot", "").trim();
        String allowMerge = SystemControlHal.getSysProp("vendor.ota.allow_merge", "").trim();
        sb.append("write_boot: ").append(writeBoot.isEmpty() ? "unset" : writeBoot)
                .append(" | allow_merge: ").append(allowMerge.isEmpty() ? "unset" : allowMerge).append("\n");
        requestDiagRefresh(appCtx);
        if (LAST_NET_ERROR != null && !LAST_NET_ERROR.isEmpty()) {
            sb.append("Last network error: ").append(LAST_NET_ERROR).append("\n");
        }
        OtaStatus st = readStatus(appCtx);
        if (st != null) {
            sb.append("IPC status: phase=").append(st.phase)
                    .append(" op=").append(st.op)
                    .append(" progress=").append(st.progress).append("%");
            if (st.error != null && !st.error.isEmpty()) {
                sb.append("\nIPC error: ").append(st.error);
            }
            sb.append("\n");
        } else {
            sb.append("IPC status: none\n");
        }
        File sysDiag = new File(appCtx.getFilesDir(), FILE_OTA_SYS_DIAG);
        if (sysDiag.isFile() && sysDiag.canRead()) {
            try {
                String diagRaw = readTextFile(sysDiag, MAX_TEXT_FILE_BYTES).trim();
                if (!diagRaw.isEmpty()) {
                    sb.append("\n--- slot/bootctl diag ---\n").append(diagRaw).append('\n');
                }
            } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        File dbg = new File(appCtx.getFilesDir(), FILE_OTA_DEBUG_LOG);
        if (dbg.isFile() && dbg.canRead()) {
            try {
                String raw = readTextFileTail(dbg, MAX_TEXT_FILE_BYTES);
                String[] lines = raw.split("\n");
                int from = Math.max(0, lines.length - 14);
                sb.append("\n--- ota_debug.log (tail) ---\n");
                for (int i = from; i < lines.length; i++) {
                    sb.append(lines[i]).append('\n');
                }
            } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        return sb.toString().trim();
    }

    public static void startLocalApply(final Context ctx, final LocalOtaCandidate cand, final ProgressListener listener) {
        ACTIVE_LISTENER = listener;
        if (!INSTALL_RUNNING.compareAndSet(false, true)) {
            attachActiveListener(listener);
            return;
        }
        CANCEL_REQUESTED.set(false);
        LAST_PCT = 2;
        LAST_MSG = "";
        LAST_DONE = false;
        LAST_OK = false;
        LAST_READY_REBOOT = false;
        final ProgressListener cb = FirmwareOtaManager::emitProgress;
        final Context appCtx = ctx.getApplicationContext();

        Thread t = new Thread(() -> {
            try {
                if (cand == null || cand.path == null || cand.path.isEmpty()) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_bad_manifest), true, false, false);
                    return;
                }
                long avail = getDataAvailableBytes(appCtx);
                long need = cand.size + 2_350_000_000L;
                if (avail > 0L && avail < need) {
                    String msg = appCtx.getString(R.string.ota_err_low_space,
                            avail / 1_073_741_824.0, need / 1_073_741_824.0);
                    cb.onProgress(0, msg, true, false, false);
                    return;
                }
                new File(appCtx.getFilesDir(), FILE_OTA_STATUS).delete();
                if (!writeControlFile(appCtx, FILE_OTA_LOCAL_SRC, cand.path + "\n")
                        || !writeControlFile(appCtx, FILE_OTA_REQ, "apply_local")) {
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_ipc), true, false, false);
                    return;
                }
                pollRootApply(appCtx, null, true, cb);
            } catch (Throwable err) {
                String detail = err.getMessage() != null ? err.getMessage() : err.getClass().getSimpleName();
                cb.onProgress(0, appCtx.getString(R.string.ota_err_generic, detail), true, false, false);
            } finally {
                INSTALL_RUNNING.set(false);
            }
        }, "StormFwLocalOta");
        t.setDaemon(true);
        t.start();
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
        LAST_DONE = false;
        LAST_OK = false;
        LAST_READY_REBOOT = false;
        final ProgressListener cb = FirmwareOtaManager::emitProgress;
        final Context appCtx = ctx.getApplicationContext();

        Thread t = new Thread(() -> {
            File stageDir = new File(appCtx.getFilesDir(), STAGE_DIR_NAME);
            File stageBin = new File(stageDir, STAGE_BIN_NAME);
            File targetShaFile = new File(stageDir, "stage_target.sha256");
            boolean wipeAllStage = false;
            boolean keepAssembledBin = false;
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
                    } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
                if (!manifest.payloadSha256.equalsIgnoreCase(prevTargetSha)) {
                    cleanupStage(stageDir);
                    try (FileOutputStream tfos = new FileOutputStream(targetShaFile)) {
                        tfos.write(manifest.payloadSha256.getBytes(StandardCharsets.UTF_8));
                    }
                }

                // Fast-path: if already assembled & verified storm_ota.bin exists from prior IPC retry, reuse it!
                boolean reuseAssembled = stageBin.isFile()
                        && stageBin.length() == manifest.payloadSize
                        && manifest.payloadSha256.equalsIgnoreCase(sha256File(stageBin));

                if (!reuseAssembled) {
                    long cachedVerifiedBytes = 0L;
                    for (OtaPart p : manifest.parts) {
                        File okf = safeStageFile(stageDir, p.name + ".part.ok");
                        if (okf != null && okf.isFile() && okf.length() == p.size) {
                            cachedVerifiedBytes += p.size;
                        }
                    }

                    long avail = getDataAvailableBytes(appCtx);
                    long need = Math.max(0L, manifest.payloadSize - cachedVerifiedBytes) + MIN_EXTRA_FREE_BYTES;
                    if (avail > 0L && avail < need) {
                        String msg = appCtx.getString(R.string.ota_err_low_space,
                                avail / 1_073_741_824.0, need / 1_073_741_824.0);
                        cb.onProgress(0, msg, true, false, false);
                        return;
                    }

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

                        String partErr = downloadPartWithMirrors(appCtx, part, partFile, (got) -> {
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
                        if (partErr != null) {
                            LAST_NET_ERROR = partErr;
                            cb.onProgress(0, appCtx.getString(R.string.ota_err_dl_part_detail, partIdx, partCnt, partErr),
                                    true, false, false);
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

                        if (!partFile.renameTo(okFile)) {
                            copyFileOverwrite(partFile, okFile);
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
                } else {
                    cb.onProgress(50, appCtx.getString(R.string.ota_prog_verify_full), false, false, false);
                }

                // Hand off to privileged root storm_ota.sh via storm_zapret.sh IPC
                StringBuilder hdr = new StringBuilder();
                for (int i = 0; i < manifest.payloadHeaders.size(); i++) {
                    if (i > 0) hdr.append('\n');
                    hdr.append(manifest.payloadHeaders.get(i));
                }
                hdr.append('\n');
                new File(appCtx.getFilesDir(), FILE_OTA_STATUS).delete();
                if (!writeControlFile(appCtx, FILE_OTA_HEADERS, hdr.toString())
                        || !writeControlFile(appCtx, FILE_OTA_REQ, "apply")) {
                    keepAssembledBin = true;
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_ipc), true, false, false);
                    return;
                }

                int applyOutcome = pollRootApply(appCtx, manifest.version, false, cb);
                if (applyOutcome == 1 || applyOutcome == 2) {
                    // Only wipe staged payload after successful ready_reboot (1) or explicit cancel (2)
                    wipeAllStage = true;
                } else {
                    // Preserve verified 1.4 GB image on error (3) or timeout/unresponsive (0) so Retry skips re-download
                    keepAssembledBin = true;
                }
            } catch (Throwable err) {
                String detail = err.getMessage() != null ? err.getMessage() : err.getClass().getSimpleName();
                cb.onProgress(0, appCtx.getString(R.string.ota_err_generic, detail), true, false, false);
            } finally {
                if (wipeAllStage) {
                    cleanupStage(stageDir);
                } else if (!keepAssembledBin && stageBin.exists()) {
                    stageBin.delete();
                }
                INSTALL_RUNNING.set(false);
            }
        }, "StormFwOta");
        t.setDaemon(true);
        t.start();
    }

    /**
     * Poll storm_ota.sh status file until terminal phase. Returns true if root service responded.
     */
    private static int pollRootApply(
            Context appCtx, String versionOrNull, boolean isLocal, ProgressListener cb) {
        String targetSlot = getTargetSlot();
        int basePct = isLocal ? 5 : 51;
        cb.onProgress(basePct, appCtx.getString(R.string.ota_prog_starting_slot, targetSlot), false, false, false);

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
                    return 2;
                }
            }
            try {
                Thread.sleep(700L);
            } catch (InterruptedException ignored) {
                break;
            }
            OtaStatus st = readStatus(appCtx);
            if (st == null) {
                if (System.currentTimeMillis() - startMs > IPC_STARTUP_TIMEOUT_MS) {
                    writeControlFile(appCtx, FILE_OTA_REQ, "cancel");
                    cb.onProgress(0, appCtx.getString(R.string.ota_err_svc_unresponsive), true, false, false);
                    return 0;
                }
                continue;
            }
            sawFreshStatus = true;
            if ("ready_reboot".equals(st.phase)) {
                String doneMsg = (versionOrNull != null && !versionOrNull.isEmpty())
                        ? appCtx.getString(R.string.ota_msg_ready_reboot, versionOrNull, st.slotTarget)
                        : appCtx.getString(R.string.ota_msg_ready_reboot_local, st.slotTarget);
                cb.onProgress(100, doneMsg, true, true, true);
                return 1;
            }
            if ("cancelled".equals(st.phase)) {
                cb.onProgress(0, appCtx.getString(R.string.ota_msg_cancelled), true, false, false);
                return 2;
            }
            if ("error".equals(st.phase)) {
                String err = (st.error != null && !st.error.isEmpty())
                        ? st.error
                        : appCtx.getString(R.string.ota_err_apply_generic);
                cb.onProgress(0, err, true, false, false);
                return 3;
            }
            if (!CANCEL_REQUESTED.get()) {
                int uiPct = isLocal
                        ? Math.max(5, Math.min(99, st.progress))
                        : (51 + (int) Math.round(Math.max(0, Math.min(100, st.progress)) * 0.48));
                String label = formatApplyStatus(appCtx, st.op, st.progress, st.slotTarget);
                cb.onProgress(uiPct, label, false, false, false);
            }
        }

        writeControlFile(appCtx, FILE_OTA_REQ, "cancel");
        if (!sawFreshStatus) {
            cb.onProgress(0, appCtx.getString(R.string.ota_err_ue_timeout), true, false, false);
            return 0;
        } else {
            cb.onProgress(0, appCtx.getString(R.string.ota_err_apply_timeout), true, false, false);
            return 3;
        }
    }

    private interface BytesCallback {
        void onBytes(long bytesInPart);
    }

    /** Returns null on success, or concise diagnostic error string on failure. */
    private static String downloadPartWithMirrors(Context appCtx, OtaPart part, File dest, BytesCallback cb) {
        List<String> mirrors = orderPartMirrors(appCtx, part.urls);
        StringBuilder errs = new StringBuilder();
        boolean tlsSynced = false;
        for (int m = 0; m < mirrors.size(); m++) {
            String urlStr = mirrors.get(m);
            String host = safeHost(urlStr);
            if (m > 0 && dest.exists()) {
                // Never mix Range bytes from two different mirrors.
                dest.delete();
            }
            for (int attempt = 1; attempt <= 3; attempt++) {
                if (CANCEL_REQUESTED.get()) return "cancelled";
                DownloadResult res = downloadFileResumable(urlStr, dest, part.size, cb);
                if (res.code == 0) {
                    if (dest.length() == part.size) {
                        return null;
                    }
                    dest.delete();
                } else {
                    if (res.isTlsError && !tlsSynced) {
                        tlsSynced = true;
                        try {
                            TimeRegionSync.syncNow(appCtx, true);
                        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    }
                    if (errs.length() > 0) errs.append("; ");
                    errs.append(host).append(": ").append(res.detail);
                    if (res.code == 403 || res.code == 404 || res.code == 410) {
                        break;
                    }
                    if (res.code == 416 && dest.exists()) {
                        dest.delete();
                    }
                }
                try {
                    Thread.sleep(1500L * attempt);
                } catch (InterruptedException ignored) {
                    return "interrupted";
                }
            }
            // Keep partial file only when staying on last mirror; wipe before switching mirror
            if (m + 1 < mirrors.size() && dest.exists()) {
                dest.delete();
            }
        }
        return errs.length() > 0 ? errs.toString() : "network error";
    }

    private static final class DownloadResult {
        final int code;
        final String detail;
        final boolean isTlsError;

        DownloadResult(int code, String detail, boolean isTlsError) {
            this.code = code;
            this.detail = detail;
            this.isTlsError = isTlsError;
        }
    }

    private static DownloadResult downloadFileResumable(String urlStr, File dest, long expectedSize, BytesCallback cb) {
        HttpURLConnection conn = null;
        try {
            long existing = dest.exists() ? dest.length() : 0L;
            if (existing > expectedSize) {
                dest.delete();
                existing = 0L;
            }
            if (existing == expectedSize && expectedSize > 0L) {
                cb.onBytes(existing);
                return new DownloadResult(0, "ok", false);
            }

            conn = openRedirectingConnection(urlStr, existing, true);
            int code = conn.getResponseCode();
            boolean append = false;
            if (code == HttpURLConnection.HTTP_PARTIAL) {
                String cr = conn.getHeaderField("Content-Range");
                String expectedPrefix = "bytes " + existing + "-";
                if (existing > 0L && cr != null && cr.trim().toLowerCase(Locale.ROOT).startsWith(expectedPrefix)) {
                    append = true;
                } else {
                    // Reject misaligned 206 range response to prevent silent payload corruption
                    dest.delete();
                    return new DownloadResult(-1, "invalid Content-Range: " + cr, false);
                }
            } else if (code == HttpURLConnection.HTTP_OK) {
                if (existing > 0L) {
                    existing = 0L;
                    append = false;
                }
            } else {
                return new DownloadResult(code, "HTTP " + code, false);
            }

            long total = existing;
            long lastEmit = 0L;
            try (InputStream in = new BufferedInputStream(conn.getInputStream(), 65536);
                 FileOutputStream out = new FileOutputStream(dest, append)) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) >= 0) {
                    if (CANCEL_REQUESTED.get()) return new DownloadResult(-1, "cancelled", false);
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
            return total == expectedSize
                    ? new DownloadResult(0, "ok", false)
                    : new DownloadResult(-1, "short read " + total + "/" + expectedSize, false);
        } catch (Throwable err) {
            boolean isTls = (err instanceof SSLException)
                    || (err.getCause() instanceof SSLException);
            String msg = err.getClass().getSimpleName();
            if (err.getMessage() != null && !err.getMessage().isEmpty()) {
                msg += " (" + err.getMessage() + ")";
            }
            return new DownloadResult(-1, msg, isTls);
        } finally {
            if (ACTIVE_CONN == conn) ACTIVE_CONN = null;
            if (conn != null) conn.disconnect();
        }
    }

    private static final Pattern HDR_HASH_RE = Pattern.compile("^(?:FILE_HASH|METADATA_HASH)=[A-Za-z0-9+/=]{32,128}$");
    private static final Pattern HDR_SIZE_RE = Pattern.compile("^(?:FILE_SIZE|METADATA_SIZE)=[0-9]{1,12}$");

    private static boolean isPublicRoutableIp(String host) {
        if (host == null || host.isEmpty()) return false;
        String clean = host.trim().toLowerCase(Locale.ROOT);
        if (clean.startsWith("[") && clean.endsWith("]")) clean = clean.substring(1, clean.length() - 1);
        boolean isIpv6 = clean.contains(":");
        if (clean.equals("localhost") || clean.equals("0.0.0.0") || clean.equals("::1")
                || clean.startsWith("::ffff:127.") || clean.startsWith("127.")
                || clean.startsWith("10.") || clean.startsWith("192.168.")
                || clean.startsWith("169.254.") || clean.startsWith("fe80:")
                || (isIpv6 && (clean.startsWith("fc") || clean.startsWith("fd")))
                || clean.matches("^172\\.(1[6-9]|2[0-9]|3[01])\\..*")
                || clean.matches("^100\\.(6[4-9]|[7-9][0-9]|1[01][0-9]|12[0-7])\\..*")) {
            return false;
        }
        try {
            java.net.InetAddress[] addrs = java.net.InetAddress.getAllByName(clean);
            for (java.net.InetAddress a : addrs) {
                if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                        || a.isSiteLocalAddress() || a.isMulticastAddress()) {
                    return false;
                }
                byte[] b = a.getAddress();
                if (b.length == 4) {
                    int b0 = b[0] & 0xFF;
                    int b1 = b[1] & 0xFF;
                    if (b0 == 100 && b1 >= 64 && b1 <= 127) return false;
                } else if (b.length == 16 && (b[0] & 0xFE) == 0xFC) {
                    return false;
                }
            }
        } catch (Throwable err) {
            android.util.Log.w("StormOtaMgr", "DNS resolution check failed for " + clean + ": " + err.getMessage());
            return false;
        }
        return true;
    }

    private static boolean isAllowedOtaHost(String host, String extraAllowedHost) {
        if (host == null || host.isEmpty()) return false;
        String h = host.toLowerCase(Locale.ROOT);
        if (!isPublicRoutableIp(h)) return false;
        if (extraAllowedHost != null && !extraAllowedHost.isEmpty()
                && h.equals(extraAllowedHost.toLowerCase(Locale.ROOT))) {
            return true;
        }
        return h.equals("stormgamesworld.ru") || h.endsWith(".stormgamesworld.ru")
                || h.equals("github.com") || h.endsWith(".github.com")
                || h.equals("githubusercontent.com") || h.endsWith(".githubusercontent.com")
                || h.equals("cdn.jsdelivr.net");
    }

    private static boolean isValidOtaHttpsUrl(String urlStr, String extraAllowedHost) {
        if (urlStr == null || urlStr.trim().isEmpty()) return false;
        try {
            URL u = new URL(urlStr.trim());
            return "https".equalsIgnoreCase(u.getProtocol())
                    && isAllowedOtaHost(u.getHost(), extraAllowedHost);
        } catch (Throwable err) {
            android.util.Log.w("StormOtaMgr", "Invalid OTA URL rejected: " + err.getMessage());
            return false;
        }
    }

    private static HttpURLConnection openRedirectingConnection(String urlStr, long rangeStart) throws Exception {
        return openRedirectingConnection(urlStr, rangeStart, false);
    }

    private static HttpURLConnection openRedirectingConnection(String urlStr, long rangeStart, boolean trackActive) throws Exception {
        String current = urlStr;
        String initialHost = new URL(urlStr).getHost();
        for (int hops = 0; hops < 6; hops++) {
            if (trackActive && CANCEL_REQUESTED.get()) {
                throw new Exception("cancelled");
            }
            URL u = new URL(current);
            if (!"https".equalsIgnoreCase(u.getProtocol()) || !isAllowedOtaHost(u.getHost(), initialHost)) {
                throw new Exception("Blocked OTA host or non-HTTPS URL: " + current);
            }
            HttpURLConnection conn = (HttpURLConnection) u.openConnection();
            if (trackActive) ACTIVE_CONN = conn;
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", "STORM-AM9PRO-OTA/2.0");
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
                URL nextUrl = new URL(next);
                if (!"https".equalsIgnoreCase(nextUrl.getProtocol()) || !isAllowedOtaHost(nextUrl.getHost(), initialHost)) {
                    throw new Exception("Blocked insecure or disallowed redirect: " + next);
                }
                current = next;
                continue;
            }
            return conn;
        }
        throw new Exception("Too many redirects");
    }

    private static String fetchManifestJson(Context ctx) {
        List<String> urls = buildManifestUrls(ctx);
        StringBuilder errs = new StringBuilder();
        boolean tlsSynced = false;
        for (String urlStr : urls) {
            String host = safeHost(urlStr);
            for (int attempt = 1; attempt <= 2; attempt++) {
                HttpURLConnection conn = null;
                try {
                    conn = openRedirectingConnection(urlStr, 0L);
                    int code = conn.getResponseCode();
                    if (code != HttpURLConnection.HTTP_OK) {
                        appendErr(errs, host + " HTTP " + code);
                        if (code == 403 || code == 404 || code == 410) break;
                        continue;
                    }
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    try (InputStream in = conn.getInputStream()) {
                        byte[] buf = new byte[8192];
                        int n;
                        while ((n = in.read(buf)) >= 0) {
                            bos.write(buf, 0, n);
                            if (bos.size() > 262_144) {
                                appendErr(errs, host + " manifest too large");
                                bos = null;
                                break;
                            }
                        }
                    }
                    if (bos == null) break;
                    String text = new String(bos.toByteArray(), StandardCharsets.UTF_8);
                    if (parseManifest(text, host) != null) {
                        LAST_NET_ERROR = "";
                        return text;
                    }
                    appendErr(errs, host + " invalid JSON");
                    break;
                } catch (Throwable err) {
                    boolean isTls = (err instanceof SSLException)
                            || (err.getCause() instanceof SSLException);
                    appendErr(errs, host + " " + err.getClass().getSimpleName());
                    if (isTls && !tlsSynced) {
                        tlsSynced = true;
                        try {
                            TimeRegionSync.syncNow(ctx, true);
                        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    }
                    try {
                        Thread.sleep(800L * attempt);
                    } catch (InterruptedException ignored) {
                        break;
                    }
                } finally {
                    if (conn != null) conn.disconnect();
                }
            }
        }
        LAST_NET_ERROR = errs.toString();
        return null;
    }

    private static void appendErr(StringBuilder sb, String item) {
        if (sb.length() > 220) return;
        if (sb.length() > 0) sb.append("; ");
        sb.append(item);
    }

    private static String safeHost(String urlStr) {
        try {
            String h = new URL(urlStr).getHost();
            return (h != null && !h.isEmpty()) ? h : urlStr;
        } catch (Throwable ignored) {
            return urlStr;
        }
    }

    static FirmwareManifest parseManifest(String raw) {
        return parseManifest(raw, null);
    }

    static FirmwareManifest parseManifest(String raw, String extraAllowedHost) {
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
            boolean hasFh = false, hasFs = false, hasMh = false, hasMs = false;
            for (int i = 0; i < hdrArr.length(); i++) {
                String h = hdrArr.getString(i).trim();
                if (h.startsWith("FILE_HASH=") && HDR_HASH_RE.matcher(h).matches()) hasFh = true;
                else if (h.startsWith("FILE_SIZE=") && HDR_SIZE_RE.matcher(h).matches()) hasFs = true;
                else if (h.startsWith("METADATA_HASH=") && HDR_HASH_RE.matcher(h).matches()) hasMh = true;
                else if (h.startsWith("METADATA_SIZE=") && HDR_SIZE_RE.matcher(h).matches()) hasMs = true;
                else return null;
                headers.add(h);
            }
            if (!hasFh || !hasFs || !hasMh || !hasMs) return null;

            JSONArray partsArr = obj.getJSONArray("parts");
            List<OtaPart> parts = new ArrayList<>();
            long sumSize = 0L;
            for (int i = 0; i < partsArr.length(); i++) {
                JSONObject po = partsArr.getJSONObject(i);
                String name = po.getString("name");
                long sz = po.getLong("size");
                String sha = po.getString("sha256").trim().toLowerCase(Locale.ROOT);
                JSONArray urlArr = po.getJSONArray("urls");
                List<String> urls = new ArrayList<>();
                for (int j = 0; j < urlArr.length(); j++) {
                    String pu = urlArr.getString(j).trim();
                    if (isValidOtaHttpsUrl(pu, extraAllowedHost)) {
                        urls.add(pu);
                    }
                }
                if (!isSafePartName(name) || sz <= 0L || sha.length() != 64 || urls.isEmpty()) return null;
                sumSize += sz;
                parts.add(new OtaPart(name, sz, sha, urls));
            }
            if (parts.isEmpty() || sumSize != payloadSize) return null;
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
        if ("STAGING_LOCAL".equals(op)) {
            return ctx.getString(R.string.ota_op_staging_local, pct);
        }
        if ("COMPUTING_HEADERS".equals(op)) {
            return ctx.getString(R.string.ota_op_computing_headers);
        }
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

    public static long getDataAvailableBytes(Context ctx) {
        try {
            StatFs sf = new StatFs("/data");
            long b = sf.getAvailableBytes();
            if (b > 0L) return b;
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            if (ctx != null && ctx.getFilesDir() != null) {
                return ctx.getFilesDir().getUsableSpace();
            }
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return 0L;
    }

    private static String sha256File(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) {
                if (CANCEL_REQUESTED.get()) {
                    throw new InterruptedException("cancelled");
                }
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

    private static void copyFileOverwrite(File src, File dst) throws Exception {
        try (FileInputStream in = new FileInputStream(src);
             FileOutputStream out = new FileOutputStream(dst, false)) {
            byte[] buf = new byte[65536];
            int n;
            while ((n = in.read(buf)) >= 0) {
                out.write(buf, 0, n);
            }
            out.flush();
        }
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
        } catch (Throwable ignored) { android.util.Log.d("StormOtaMgr", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private static String readTextFile(File f) throws Exception {
        return readTextFile(f, MAX_TEXT_FILE_BYTES);
    }

    private static String readTextFile(File f, int maxBytes) throws Exception {
        int limit = Math.max(1, maxBytes);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] buf = new byte[4096];
            int remaining = limit;
            int n;
            while (remaining > 0 && (n = in.read(buf, 0, Math.min(buf.length, remaining))) >= 0) {
                bos.write(buf, 0, n);
                remaining -= n;
            }
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static String readTextFileTail(File f, int maxBytes) throws Exception {
        int limit = Math.max(1, maxBytes);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "r")) {
            long len = raf.length();
            long start = Math.max(0L, len - limit);
            if (start > 0L) raf.seek(start);
            byte[] buf = new byte[4096];
            int remaining = limit;
            int n;
            while (remaining > 0 && (n = raf.read(buf, 0, Math.min(buf.length, remaining))) >= 0) {
                bos.write(buf, 0, n);
                remaining -= n;
            }
        }
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    private static boolean writeControlFile(Context ctx, String name, String content) {
        try {
            File dir = ctx.getFilesDir();
            if (!dir.exists() && !dir.mkdirs()) return false;
            StormHyperVelvetTheme.writeAtomically(
                    new File(dir, name), content.getBytes(StandardCharsets.UTF_8));
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
