package com.storm.atvupdater;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class ApkInstaller {
    private static final long STALE_DOWNLOAD_MAX_AGE_MS = 10L * 60L * 1000L;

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
                        } catch (Throwable ignored) {
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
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
            throw new Exception("Кэшированный APK не найден");
        }
        File cacheApk = new File(cachePath);
        if (!cacheApk.isFile()) {
            throw new Exception("Файл кэша APK уже удален");
        }
        if (InstallResultReceiver.isSystemPackage(ctx, pkg)) {
            throw new Exception("Нельзя удалять системное приложение (" + pkg + ")");
        }

        PackageManager pm = ctx.getPackageManager();
        PackageInstaller pi = pm.getPackageInstaller();
        InstallResultReceiver.BatchWaiter waiter = InstallResultReceiver.registerUninstallWaiter(pkg);
        boolean success = false;
        try {
            listener.onProgress("Удаление старой подписи " + pkg + "...");
            Intent intent = new Intent(InstallResultReceiver.ACTION_UNINSTALL_RESULT);
            intent.setClass(ctx, InstallResultReceiver.class);
            intent.setPackage(ctx.getPackageName());
            intent.putExtra("pkg", pkg);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE;
            PendingIntent piIntent = PendingIntent.getBroadcast(ctx, pkg.hashCode(), intent, flags);
            pi.uninstall(pkg, piIntent.getIntentSender());

            waiter.latch.await(30, TimeUnit.SECONDS);
            boolean stillInstalled = true;
            try {
                pm.getPackageInfo(pkg, 0);
            } catch (PackageManager.NameNotFoundException ignored) {
                stillInstalled = false;
            }
            if (!waiter.ok && stillInstalled) {
                throw new Exception("Не удалось удалить старую версию " + pkg);
            }
            success = commitCachedApk(ctx, cacheApk, postId, pkg, mod, verStr, url, false, listener);
        } finally {
            InstallResultReceiver.clearUninstallWaiter(pkg);
            if (!success && cacheApk.exists()) {
                try {
                    cacheApk.delete();
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private static boolean downloadAndInstallInternal(Context ctx, Model.AppEntry entry, Model.ApkVariant variant, Listener listener, boolean await) throws Exception {
        listener.onProgress("Скачивание: " + entry.title + "...");
        File cacheApk = new File(ctx.getCacheDir(), "dl_" + entry.postId + ".apk");
        boolean committed = false;

        try {
            downloadFile(variant.url, cacheApk, listener);
            if (!verifyZipMagic(cacheApk)) {
                throw new Exception("Скачанный файл поврежден или не является APK (не ZIP)");
            }

            PackageManager pm = ctx.getPackageManager();
            PackageInfo arch = pm.getPackageArchiveInfo(cacheApk.getAbsolutePath(), 0);
            if (arch == null || arch.packageName == null || arch.packageName.isEmpty()) {
                throw new Exception("Скачанный файл не является корректным APK");
            }

            PackageInfo curInfo = null;
            try {
                curInfo = pm.getPackageInfo(arch.packageName, 0);
            } catch (PackageManager.NameNotFoundException ignored) {
            }

            String verRaw = arch.versionName != null ? arch.versionName : (variant.version != null ? variant.version : "");
            String verStr = CatalogParser.stripVersionPrefix(verRaw);
            if (curInfo != null && curInfo.getLongVersionCode() > arch.getLongVersionCode()) {
                String installedVer = curInfo.versionName != null && !curInfo.versionName.isEmpty()
                        ? CatalogParser.stripVersionPrefix(curInfo.versionName)
                        : String.valueOf(curInfo.getLongVersionCode());
                String msg = "Установлена более новая версия " + installedVer + " (на сайте " + verStr + ")";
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
                    String msg = "На сайте выложена та же версия (" + verStr + ") - отмечено как актуальное";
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
            if (!committed && cacheApk.exists()) {
                try {
                    cacheApk.delete();
                } catch (Throwable ignored) {
                }
            }
        }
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
            listener.onProgress("Установка " + pkg + " (" + cleanVer + ")...");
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
                            throw new InterruptedException("Установка отменена");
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
                } catch (Throwable ignored) {
                }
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

    private static void downloadFile(String urlStr, File dst, Listener listener) throws Exception {
        String curr = urlStr.replace(" ", "%20");
        for (int hop = 0; hop < 6; hop++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Скачивание отменено");
            }
            URL url = new URL(curr);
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
                if (loc == null || loc.trim().isEmpty()) throw new Exception("Пустой редирект");
                curr = new URL(url, loc.trim().replace(" ", "%20")).toString().replace(" ", "%20");
                continue;
            }
            if (code != 200) {
                conn.disconnect();
                throw new Exception("HTTP " + code + " при скачивании APK");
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
                        throw new InterruptedException("Скачивание отменено");
                    }
                    fos.write(buf, 0, n);
                    got += n;
                    long now = System.currentTimeMillis();
                    if (now - lastUi > 400) {
                        lastUi = now;
                        if (total > 0) {
                            int pct = (int) Math.min(100L, (got * 100L) / total);
                            if (total >= 1024L * 1024L) {
                                listener.onProgress(String.format(Locale.US,
                                        "Скачивание: %d%% (%.1f / %.1f МБ)",
                                        pct, got / (1024.0 * 1024.0), total / (1024.0 * 1024.0)));
                            } else {
                                listener.onProgress(String.format(Locale.US,
                                        "Скачивание: %d%% (%.1f / %.1f КБ)",
                                        pct, got / 1024.0, total / 1024.0));
                            }
                        } else {
                            if (got >= 1024L * 1024L) {
                                listener.onProgress(String.format(Locale.US,
                                        "Скачивание: %.1f МБ", got / (1024.0 * 1024.0)));
                            } else {
                                listener.onProgress(String.format(Locale.US,
                                        "Скачивание: %.1f КБ", got / 1024.0));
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
                    } catch (Throwable ignored) {
                    }
                }
            }
            return;
        }
        throw new Exception("Слишком много редиректов при скачивании");
    }
}
