package com.storm.atvupdater;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;

import java.io.File;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;

public class InstallResultReceiver extends BroadcastReceiver {
    public static final String ACTION_INSTALL_RESULT = "com.storm.atvupdater.INSTALL_RESULT";
    public static final String ACTION_UNINSTALL_RESULT = "com.storm.atvupdater.UNINSTALL_RESULT";
    public static final String ACTION_UI_EVENT = "com.storm.atvupdater.UI_EVENT";
    public static final String EXTRA_DOWNGRADE = "downgrade";
    public static final String EXTRA_INSTALLED_VER = "installedVer";

    public static final class BatchWaiter {
        public final CountDownLatch latch = new CountDownLatch(1);
        public volatile boolean ok = false;
    }

    private static final ConcurrentHashMap<Integer, BatchWaiter> BATCH_WAITERS = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, BatchWaiter> UNINSTALL_WAITERS = new ConcurrentHashMap<>();

    public static BatchWaiter registerBatchWaiter(int sessionId) {
        BatchWaiter waiter = new BatchWaiter();
        BATCH_WAITERS.put(sessionId, waiter);
        return waiter;
    }

    public static void clearBatchWaiter(int sessionId) {
        BATCH_WAITERS.remove(sessionId);
    }

    public static BatchWaiter registerUninstallWaiter(String pkg) {
        BatchWaiter waiter = new BatchWaiter();
        UNINSTALL_WAITERS.put(pkg, waiter);
        return waiter;
    }

    public static void clearUninstallWaiter(String pkg) {
        UNINSTALL_WAITERS.remove(pkg);
    }

    public static boolean isSystemPackage(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return false;
        try {
            ApplicationInfo ai = ctx.getPackageManager().getApplicationInfo(pkg, 0);
            int sysMask = ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP;
            return (ai.flags & sysMask) != 0;
        } catch (PackageManager.NameNotFoundException ignored) {
            return false;
        } catch (Throwable ignored) {
            return true;
        }
    }

    private static boolean isVersionDowngrade(String msg) {
        return msg != null && msg.contains("INSTALL_FAILED_VERSION_DOWNGRADE");
    }

    private static boolean isSignatureConflict(int status, String msg) {
        if (isVersionDowngrade(msg)) {
            return false;
        }
        if (msg != null && msg.contains("INSTALL_FAILED_UPDATE_INCOMPATIBLE")) {
            return true;
        }
        return status == PackageInstaller.STATUS_FAILURE_CONFLICT;
    }

    private static String getInstalledVersionName(Context ctx, String pkg) {
        if (pkg == null || pkg.isEmpty()) return "";
        try {
            PackageInfo pi = ctx.getPackageManager().getPackageInfo(pkg, 0);
            if (pi.versionName != null && !pi.versionName.isEmpty()) {
                return CatalogParser.stripVersionPrefix(pi.versionName);
            }
            return String.valueOf(pi.getLongVersionCode());
        } catch (Throwable ignored) {
            return "";
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (!ACTION_INSTALL_RESULT.equals(action) && !ACTION_UNINSTALL_RESULT.equals(action)) {
            return;
        }
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        String msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);

        if (ACTION_UNINSTALL_RESULT.equals(action)) {
            if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
                if (confirm != null) {
                    try {
                        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        context.startActivity(confirm);
                        return;
                    } catch (Throwable ignored) { android.util.Log.d("StormInstallRx", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                }
            }
            String pkg = intent.getStringExtra("pkg");
            if (pkg != null) {
                BatchWaiter uw = UNINSTALL_WAITERS.remove(pkg);
                if (uw != null) {
                    uw.ok = (status == PackageInstaller.STATUS_SUCCESS);
                    uw.latch.countDown();
                }
            }
            return;
        }

        int sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,
                intent.getIntExtra("sessionId", -1));
        boolean isBatch = intent.getBooleanExtra("isBatch", false);

        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent.class);
            boolean launched = false;
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                try {
                    context.startActivity(confirm);
                    launched = true;
                } catch (Throwable ignored) { android.util.Log.d("StormInstallRx", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            }
            if (!launched) {
                if (confirm != null) {
                    Intent ui = new Intent(ACTION_UI_EVENT);
                    ui.setPackage(context.getPackageName());
                    ui.putExtra("confirmIntent", confirm);
                    ui.putExtra("ok", false);
                    ui.putExtra("message", context.getString(R.string.inst_res_need_confirm));
                    context.sendBroadcast(ui);
                }
                if (isBatch && sessionId >= 0) {
                    BatchWaiter waiter = BATCH_WAITERS.remove(sessionId);
                    if (waiter != null) {
                        waiter.ok = false;
                        waiter.latch.countDown();
                    }
                }
            }
            return;
        }

        int postId = intent.getIntExtra("postId", 0);
        String pkg = intent.getStringExtra("pkg");
        String mod = intent.getStringExtra("mod");
        String ver = intent.getStringExtra("ver");
        String url = intent.getStringExtra("url");
        String cachePath = intent.getStringExtra("cachePath");
        if (pkg == null) pkg = "";
        ver = ver != null ? CatalogParser.stripVersionPrefix(ver) : "";
        if (url == null) url = "";

        boolean ok = (status == PackageInstaller.STATUS_SUCCESS);
        boolean downgrade = !ok && isVersionDowngrade(msg);
        boolean conflict = !ok && !downgrade && isSignatureConflict(status, msg);
        boolean canOfferReplace = conflict && !isBatch
                && cachePath != null && !cachePath.isEmpty() && new File(cachePath).isFile()
                && !isSystemPackage(context, pkg);

        if (!canOfferReplace && cachePath != null && !cachePath.isEmpty()) {
            try {
                new File(cachePath).delete();
            } catch (Exception ignored) { android.util.Log.d("StormInstallRx", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }

        String installedVer = downgrade ? getInstalledVersionName(context, pkg) : "";
        String outText;
        if (ok) {
            CatalogParser.recordInstalledMapping(context, postId, pkg, mod, ver, url);
            final PendingResult pr = goAsync();
            final Context appCtx = context.getApplicationContext();
            Thread t = new Thread(() -> {
                try {
                    UpdateStore.computeAndPublish(appCtx, false);
                } finally {
                    pr.finish();
                }
            }, "StormInstUpd");
            t.setDaemon(true);
            try {
                t.start();
            } catch (Throwable ignored) {
                pr.finish();
            }
            outText = context.getString(R.string.inst_res_installed, pkg, ver);
        } else if (downgrade) {
            outText = installedVer.isEmpty()
                    ? context.getString(R.string.inst_res_newer_simple, ver)
                    : context.getString(R.string.inst_res_newer_detail, installedVer, ver);
        } else if (conflict) {
            outText = context.getString(R.string.inst_res_sig_conflict, pkg);
        } else {
            outText = context.getString(R.string.inst_res_error, status,
                    msg != null ? msg : context.getString(R.string.common_unknown));
        }

        if (isBatch) {
            BatchWaiter waiter = (sessionId >= 0) ? BATCH_WAITERS.remove(sessionId) : null;
            if (waiter != null) {
                waiter.ok = ok;
                waiter.latch.countDown();
            }
            return;
        }

        Intent ui = new Intent(ACTION_UI_EVENT);
        ui.setPackage(context.getPackageName());
        ui.putExtra("ok", ok);
        ui.putExtra("message", outText);
        if (downgrade) {
            ui.putExtra(EXTRA_DOWNGRADE, true);
            ui.putExtra(EXTRA_INSTALLED_VER, installedVer);
            ui.putExtra("pkg", pkg);
            ui.putExtra("ver", ver);
        } else if (canOfferReplace) {
            ui.putExtra("signatureConflict", true);
            ui.putExtra("pkg", pkg);
            ui.putExtra("ver", ver);
            ui.putExtra("postId", postId);
            ui.putExtra("mod", mod != null ? mod : "");
            ui.putExtra("url", url);
            ui.putExtra("cachePath", cachePath);
        }
        context.sendBroadcast(ui);
    }
}
