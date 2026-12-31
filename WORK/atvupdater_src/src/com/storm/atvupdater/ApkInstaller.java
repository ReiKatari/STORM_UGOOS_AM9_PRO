package com.storm.atvupdater;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public class ApkInstaller {
    private static final long STALE_DOWNLOAD_MAX_AGE_MS = 10L * 60L * 1000L;
    private static final AtomicInteger NEXT_REQ_CODE = new AtomicInteger(10000);

    public interface Listener {
        void onProgress(String msg);
    }

    public static void cleanupStaleDownloads(Context ctx) {
        if (ctx == null) return;
        try {
            File cacheDir = ctx.getCacheDir();
            if (cacheDir == null || !cacheDir.isDirectory()) return;
            File[] files = cacheDir.listFiles();
            if (files == null) return;
            long cutoff = System.currentTimeMillis() - STALE_DOWNLOAD_MAX_AGE_MS;
            for (File f : files) {
                if (f != null && f.isFile()) {
                    String name = f.getName();
                    if (name.startsWith("dl_") && name.endsWith(".apk") && f.lastModified() < cutoff) {
                        try {
                            f.delete();
                        } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                    }
                }
            }
        } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    public static void downloadAndInstall(Context ctx, Model.AppEntry entry, Model.ApkVariant variant, Listener listener) throws Exception {
        downloadAndInstallInternal(ctx, entry, variant, listener, false);
    }

    public static boolean downloadAndInstallAndWait(Context ctx, Model.AppEntry entry, Model.ApkVariant variant, Listener listener) throws Exception {
        return downloadAndInstallInternal(ctx, entry, variant, listener, true);
    }

    public static void uninstallAndInstallCached(
            Context ctx,
            String cachePath,
            int postId,
            String pkg,
            String mod,
            String verStr,
            String url,
            Listener listener) throws Exception {
        if (cachePath == null || cachePath.isEmpty()) {
            throw new Exception(ctx.getString(R.string.apk_err_cache_missing));
        }
        File cacheApk = new File(cachePath);
        if (!cacheApk.isFile()) {
            throw new Exception(ctx.getString(R.string.apk_err_cache_deleted));
        }
        if (InstallResultReceiver.isSystemPackage(ctx, pkg)) {
            throw new Exception(ctx.getString(R.string.apk_err_cannot_uninstall_sys, pkg));
        }

        PackageManager pm = ctx.getPackageManager();
        PackageInstaller pi = pm.getPackageInstaller();
        InstallResultReceiver.BatchWaiter waiter = InstallResultReceiver.registerUninstallWaiter(pkg);
        boolean success = false;
        try {
            listener.onProgress(ctx.getString(R.string.apk_prog_removing_old_sig, pkg));
            Intent intent = new Intent(InstallResultReceiver.ACTION_UNINSTALL_RESULT);
            intent.setClass(ctx, InstallResultReceiver.class);
            intent.setPackage(ctx.getPackageName());
            intent.putExtra("pkg", pkg);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
            int reqCode = NEXT_REQ_CODE.incrementAndGet();
            PendingIntent piIntent = PendingIntent.getBroadcast(ctx, reqCode, intent, flags);
            pi.uninstall(pkg, piIntent.getIntentSender());

            waiter.latch.await(30, TimeUnit.SECONDS);
            boolean stillInstalled = true;
            try {
                pm.getPackageInfo(pkg, 0);
            } catch (PackageManager.NameNotFoundException ignored) {
                stillInstalled = false;
            }
            if (!waiter.ok && stillInstalled) {
                throw new Exception(ctx.getString(R.string.apk_err_uninstall_failed, pkg));
            }
            success = commitCachedApk(ctx, cacheApk, postId, pkg, mod, verStr, url, false, listener);
        } finally {
            InstallResultReceiver.clearUninstallWaiter(pkg);
            if (!success && cacheApk.exists()) {
                try {
                    cacheApk.delete();
                } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
        }
    }

    private static boolean downloadAndInstallInternal(
            Context ctx,
            Model.AppEntry entry,
            Model.ApkVariant variant,
            Listener listener,
            boolean await) throws Exception {
        listener.onProgress(ctx.getString(R.string.apk_prog_downloading_title, entry.title));
        File cacheApk = new File(ctx.getCacheDir(),
                "dl_" + entry.postId + "_" + NEXT_REQ_CODE.incrementAndGet() + ".apk");
        boolean committed = false;
        boolean keepCacheForReplace = false;

        try {
            downloadFile(ctx, variant.url, cacheApk, listener);
            if (!verifyZipMagic(cacheApk)) {
                throw new Exception(ctx.getString(R.string.apk_err_not_zip));
            }

            PackageManager pm = ctx.getPackageManager();
            PackageInfo arch = pm.getPackageArchiveInfo(
                    cacheApk.getAbsolutePath(), PackageManager.GET_SIGNING_CERTIFICATES);
            if (arch == null || arch.packageName == null || arch.packageName.isEmpty()) {
                throw new Exception(ctx.getString(R.string.apk_err_invalid_apk));
            }

            Set<String> archSigners = extractSignerDigests(arch.signingInfo);
            if (archSigners.isEmpty()) {
                throw new Exception(ctx.getString(R.string.apk_err_no_signature));
            }

            if (entry.hintPackage != null && !entry.hintPackage.isEmpty()
                    && !entry.hintPackage.equals(arch.packageName)) {
                throw new Exception(ctx.getString(R.string.apk_err_pkg_mismatch, arch.packageName, entry.hintPackage));
            }

            PackageInfo curInfo = null;
            try {
                curInfo = pm.getPackageInfo(arch.packageName, PackageManager.GET_SIGNING_CERTIFICATES);
            } catch (PackageManager.NameNotFoundException ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }

            String verRaw = arch.versionName != null ? arch.versionName : (variant.version != null ? variant.version : "");
            String verStr = CatalogParser.stripVersionPrefix(verRaw);

            if (curInfo != null) {
                Set<String> curSigners = extractSignerDigests(curInfo.signingInfo);
                if (!curSigners.isEmpty() && Collections.disjoint(curSigners, archSigners)) {
                    boolean sysPkg = InstallResultReceiver.isSystemPackage(ctx, arch.packageName);
                    if (await || sysPkg) {
                        throw new Exception(ctx.getString(R.string.apk_err_sig_mismatch, arch.packageName));
                    }
                    String conflictMsg = ctx.getString(R.string.inst_res_sig_conflict, arch.packageName);
                    listener.onProgress(conflictMsg);
                    keepCacheForReplace = true;
                    Intent ui = new Intent(InstallResultReceiver.ACTION_UI_EVENT);
                    ui.setPackage(ctx.getPackageName());
                    ui.putExtra("ok", false);
                    ui.putExtra("message", conflictMsg);
                    ui.putExtra("signatureConflict", true);
                    ui.putExtra("pkg", arch.packageName);
                    ui.putExtra("ver", verStr);
                    ui.putExtra("postId", entry.postId);
                    ui.putExtra("mod", entry.modified != null ? entry.modified : "");
                    ui.putExtra("url", variant.url != null ? variant.url : "");
                    ui.putExtra("cachePath", cacheApk.getAbsolutePath());
                    ctx.sendBroadcast(ui);
                    return false;
                }
            }

            if (curInfo != null && curInfo.getLongVersionCode() > arch.getLongVersionCode()) {
                String installedVer = curInfo.versionName != null && !curInfo.versionName.isEmpty()
                        ? CatalogParser.stripVersionPrefix(curInfo.versionName)
                        : String.valueOf(curInfo.getLongVersionCode());
                String msg = ctx.getString(R.string.apk_msg_newer_installed, installedVer, verStr);
                listener.onProgress(msg);
                if (!await) {
                    Intent ui = new Intent(InstallResultReceiver.ACTION_UI_EVENT);
                    ui.setPackage(ctx.getPackageName());
                    ui.putExtra("ok", false);
                    ui.putExtra("message", msg);
                    ui.putExtra(InstallResultReceiver.EXTRA_DOWNGRADE, true);
                    ui.putExtra(InstallResultReceiver.EXTRA_INSTALLED_VER, installedVer);
                    ui.putExtra("pkg", arch.packageName);
                    ui.putExtra("ver", verStr);
                    ctx.sendBroadcast(ui);
                }
                return false;
            }
            if (curInfo != null && curInfo.getLongVersionCode() == arch.getLongVersionCode()) {
                String curVn = curInfo.versionName != null ? curInfo.versionName : "";
                String newVn = arch.versionName != null ? arch.versionName : "";
                if (curVn.equals(newVn)) {
                    CatalogParser.recordInstalledMapping(ctx, entry.postId, arch.packageName, entry.modified, verStr, variant.url);
                    UpdateStore.computeAndPublish(ctx, false);
                    String msg = ctx.getString(R.string.apk_msg_same_version, verStr);
                    listener.onProgress(msg);
                    if (!await) {
                        Intent ui = new Intent(InstallResultReceiver.ACTION_UI_EVENT);
                        ui.setPackage(ctx.getPackageName());
                        ui.putExtra("ok", true);
                        ui.putExtra("message", msg);
                        ctx.sendBroadcast(ui);
                    }
                    return true;
                }
            }

            committed = commitCachedApk(ctx, cacheApk, entry.postId, arch.packageName, entry.modified, verStr, variant.url, await, listener);
            return committed;
        } finally {
            if (!committed && !keepCacheForReplace && cacheApk.exists()) {
                try {
                    cacheApk.delete();
                } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
        }
    }

    private static Set<String> extractSignerDigests(SigningInfo signingInfo) {
        Set<String> out = new HashSet<>();
        if (signingInfo == null) return out;
        Signature[] sigs = signingInfo.hasMultipleSigners()
                ? signingInfo.getApkContentsSigners()
                : signingInfo.getSigningCertificateHistory();
        if (sigs == null) return out;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (Signature s : sigs) {
                if (s == null) continue;
                md.reset();
                byte[] d = md.digest(s.toByteArray());
                StringBuilder sb = new StringBuilder(64);
                for (byte b : d) {
                    sb.append(String.format(Locale.US, "%02x", b & 0xFF));
                }
                out.add(sb.toString());
            }
        } catch (Throwable ignored) {
            return Collections.emptySet();
        }
        return out;
    }

    private static boolean commitCachedApk(
            Context ctx,
            File cacheApk,
            int postId,
            String pkg,
            String mod,
            String verStr,
            String url,
            boolean await,
            Listener listener) throws Exception {
        int sessionId = -1;
        boolean sessionCommitted = false;
        PackageInstaller pi = null;
        InstallResultReceiver.BatchWaiter waiter = null;
        try {
            String cleanVer = CatalogParser.stripVersionPrefix(verStr);
            listener.onProgress(ctx.getString(R.string.apk_prog_installing, pkg, cleanVer));
            pi = ctx.getPackageManager().getPackageInstaller();
            PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(pkg);
            if (Build.VERSION.SDK_INT >= 34) {
                params.setRequestUpdateOwnership(false);
            }

            sessionId = pi.createSession(params);
            if (await) {
                waiter = InstallResultReceiver.registerBatchWaiter(sessionId);
            }

            try (PackageInstaller.Session session = pi.openSession(sessionId)) {
                long total = cacheApk.length();
                try (InputStream in = new FileInputStream(cacheApk);
                     OutputStream out = session.openWrite("base.apk", 0, total)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        if (Thread.currentThread().isInterrupted()) {
                            throw new InterruptedException(ctx.getString(R.string.apk_err_install_cancelled));
                        }
                        out.write(buf, 0, n);
                    }
                    session.fsync(out);
                }

                Intent intent = new Intent(InstallResultReceiver.ACTION_INSTALL_RESULT);
                intent.setClass(ctx, InstallResultReceiver.class);
                intent.setPackage(ctx.getPackageName());
                intent.putExtra("sessionId", sessionId);
                intent.putExtra("postId", postId);
                intent.putExtra("pkg", pkg);
                intent.putExtra("mod", mod);
                intent.putExtra("ver", cleanVer);
                intent.putExtra("url", url);
                intent.putExtra("cachePath", cacheApk.getAbsolutePath());
                intent.putExtra("isBatch", await);

                int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
                PendingIntent piIntent = PendingIntent.getBroadcast(ctx, sessionId, intent, flags);
                session.commit(piIntent.getIntentSender());
                sessionCommitted = true;
            }

            if (waiter != null) {
                waiter.latch.await(180, TimeUnit.SECONDS);
                return waiter.ok;
            }
            return true;
        } finally {
            if (pi != null && sessionId >= 0 && !sessionCommitted) {
                try {
                    pi.abandonSession(sessionId);
                } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
            if (sessionId >= 0 && await) {
                InstallResultReceiver.clearBatchWaiter(sessionId);
            }
        }
    }

    private static boolean verifyZipMagic(File file) {
        if (!file.isFile() || file.length() < 4) return false;
        byte[] sig = new byte[4];
        try (FileInputStream fis = new FileInputStream(file)) {
            if (fis.read(sig) != 4) return false;
        } catch (Throwable t) {
            return false;
        }
        return sig[0] == 0x50 && sig[1] == 0x4B && sig[2] == 0x03 && sig[3] == 0x04;
    }

    private static String upgradeSiteHttp(String urlStr) {
        if (urlStr != null && urlStr.regionMatches(true, 0, "http://androidtvbox.ru/", 0, 23)) {
            return "https://" + urlStr.substring(7);
        }
        return urlStr;
    }

    private static boolean isAllowedApkHost(String host, String originHost) {
        if (host == null || host.isEmpty()) return false;
        String h = host.toLowerCase(Locale.ROOT);
        String clean = (h.startsWith("[") && h.endsWith("]")) ? h.substring(1, h.length() - 1) : h;
        boolean isIpv6 = clean.contains(":");
        if (clean.equals("localhost") || clean.equals("0.0.0.0") || clean.startsWith("127.") || clean.startsWith("10.")
                || clean.startsWith("192.168.") || clean.startsWith("169.254.") || clean.equals("::1")
                || clean.startsWith("::ffff:127.") || clean.startsWith("fe80:")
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
            android.util.Log.w("StormApkInst", "APK host resolution blocked for " + clean + ": " + err.getMessage());
            return false;
        }
        if (originHost != null && !originHost.isEmpty() && h.equals(originHost.toLowerCase(Locale.ROOT))) {
            return true;
        }
        return h.equals("androidtvbox.ru") || h.endsWith(".androidtvbox.ru")
                || h.equals("stormgamesworld.ru") || h.endsWith(".stormgamesworld.ru")
                || h.equals("github.com") || h.endsWith(".github.com")
                || h.equals("githubusercontent.com") || h.endsWith(".githubusercontent.com")
                || h.equals("cdn.jsdelivr.net")
                || h.equals("gitlab.com") || h.endsWith(".gitlab.com")
                || h.equals("f-droid.org") || h.endsWith(".f-droid.org")
                || h.endsWith(".googleusercontent.com")
                || h.endsWith(".dropboxusercontent.com")
                || h.equals("t.me") || h.endsWith(".telegram.org")
                || h.equals("4pda.to") || h.endsWith(".4pda.to");
    }

    private static void downloadFile(Context ctx, String urlStr, File dst, Listener listener) throws Exception {
        String curr = upgradeSiteHttp(urlStr.replace(" ", "%20"));
        String originHost = new URL(curr).getHost();
        for (int hop = 0; hop < 6; hop++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException(ctx.getString(R.string.apk_err_dl_cancelled));
            }
            URL url = new URL(curr);
            if (!"https".equalsIgnoreCase(url.getProtocol()) || !isAllowedApkHost(url.getHost(), originHost)) {
                throw new Exception(ctx.getString(R.string.apk_err_https_required));
            }
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(120000);
            conn.setRequestProperty("Accept", "*/*");
            conn.setRequestProperty("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.8");
            conn.setRequestProperty("User-Agent", CatalogParser.UA_CHROME);
            int code;
            try {
                code = conn.getResponseCode();
            } catch (Exception e) {
                conn.disconnect();
                throw e;
            }
            if (code >= 300 && code < 400) {
                String loc = conn.getHeaderField("Location");
                conn.disconnect();
                if (loc == null || loc.trim().isEmpty()) {
                    throw new Exception(ctx.getString(R.string.apk_err_empty_redirect));
                }
                curr = upgradeSiteHttp(new URL(url, loc.trim().replace(" ", "%20")).toString().replace(" ", "%20"));
                if (!"https".equalsIgnoreCase(new URL(curr).getProtocol())) {
                    throw new Exception(ctx.getString(R.string.apk_err_https_required));
                }
                continue;
            }
            if (code != 200) {
                conn.disconnect();
                throw new Exception(ctx.getString(R.string.apk_err_http_code, code));
            }
            long total = conn.getContentLengthLong();
            boolean ok = false;
            try (InputStream in = conn.getInputStream();
                 FileOutputStream fos = new FileOutputStream(dst)) {
                byte[] buf = new byte[65536];
                long got = 0;
                int n;
                long lastUi = 0;
                while ((n = in.read(buf)) != -1) {
                    if (Thread.currentThread().isInterrupted()) {
                        throw new InterruptedException(ctx.getString(R.string.apk_err_dl_cancelled));
                    }
                    fos.write(buf, 0, n);
                    got += n;
                    long now = System.currentTimeMillis();
                    if (now - lastUi > 400) {
                        lastUi = now;
                        if (total > 0) {
                            int pct = (int) Math.min(100L, (got * 100L) / total);
                            if (total >= 1024L * 1024L) {
                                listener.onProgress(ctx.getString(R.string.apk_prog_dl_pct_mb,
                                        pct, got / (1024.0 * 1024.0), total / (1024.0 * 1024.0)));
                            } else {
                                listener.onProgress(ctx.getString(R.string.apk_prog_dl_pct_kb,
                                        pct, got / 1024.0, total / 1024.0));
                            }
                        } else {
                            if (got >= 1024L * 1024L) {
                                listener.onProgress(ctx.getString(R.string.apk_prog_dl_mb,
                                        got / (1024.0 * 1024.0)));
                            } else {
                                listener.onProgress(ctx.getString(R.string.apk_prog_dl_kb,
                                        got / 1024.0));
                            }
                        }
                    }
                }
                ok = true;
            } finally {
                conn.disconnect();
                if (!ok && dst.exists()) {
                    try {
                        dst.delete();
                    } catch (Throwable ignored) { android.util.Log.d("StormApkInst", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
            }
            return;
        }
        throw new Exception(ctx.getString(R.string.apk_err_too_many_redirects));
    }
}
