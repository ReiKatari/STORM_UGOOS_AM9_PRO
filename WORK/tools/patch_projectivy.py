#!/usr/bin/env python3
"""Reproducibly patch ProjectivyLauncher.apk (4.74, versionCode 101) statusbar for AM9 PRO (Build 25).

1. Convert the unused battery slot (MainTitleView.v) into a permanent Android Settings icon button
   sitting next to Projectivy Settings (w) and left of the Clock (u). The Android robot card icon
   is wrapped in a 1.2x scaled drawable so it matches the full-bleed 24dp statusbar glyphs.
2. Keep the Wi-Fi / connectivity icon (MainTitleView.y) visible even when offline so users can
   always open Wi-Fi Settings (android.settings.WIFI_SETTINGS).
3. Convert the notifications slot (MainTitleView.x) into an AndroidTVBox Updater icon with a live
   update counter synced via content://com.storm.atvupdater.provider/updates and
   com.storm.atvupdater.ACTION_UPDATE_COUNT. The Projectivy statusbar toggles keep working:
   "Notifications" shows/hides the Updater icon, "Autohide notifications" hides it while the
   counter is 0. The counter text is shown only when updates are available.
4. Seed /product/etc/storm_projectivy_prefs.xml on first launch (PTApplication.attachBaseContext).

Environment overrides: STORM_WORK, ANDROID_SDK_ROOT / ANDROID_HOME, STORM_BUILD_TOOLS,
STORM_KS_PASS, STORM_DOCKER_IMAGE.
"""
import os
import re
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_config as cfg  # noqa: E402

WORK = Path(os.environ.get("STORM_WORK") or Path(__file__).resolve().parents[1])


def _resolve_sdk() -> Path:
    for key in ("ANDROID_SDK_ROOT", "ANDROID_HOME"):
        val = os.environ.get(key)
        if val and Path(val).is_dir():
            return Path(val)
    local = os.environ.get("LOCALAPPDATA")
    if local and (Path(local) / "Android" / "Sdk").is_dir():
        return Path(local) / "Android" / "Sdk"
    raise FileNotFoundError("Android SDK not found: set ANDROID_SDK_ROOT")


def _resolve_build_tools(sdk: Path) -> str:
    wanted = os.environ.get("STORM_BUILD_TOOLS", "34.0.0")
    bt_root = sdk / "build-tools"
    if (bt_root / wanted / "aapt2.exe").is_file() or (bt_root / wanted / "aapt2").is_file():
        return wanted
    versions = sorted(
        (d.name for d in bt_root.iterdir() if d.is_dir() and re.match(r"^\d+\.\d+\.\d+$", d.name)),
        key=lambda s: tuple(int(x) for x in s.split(".")),
    )
    if not versions:
        raise FileNotFoundError(f"No build-tools in {bt_root}")
    return versions[-1]


def _resolve_platform(sdk: Path) -> str:
    wanted = os.environ.get("STORM_COMPILE_SDK", "android-34")
    if (sdk / "platforms" / wanted / "android.jar").is_file():
        return wanted
    for cand in ("android-34", "android-35", "android-36"):
        if (sdk / "platforms" / cand / "android.jar").is_file():
            return cand
    raise FileNotFoundError(f"No android.jar found in {sdk / 'platforms'}")


SDK = _resolve_sdk()
BT_VER = _resolve_build_tools(SDK)
PLAT_VER = _resolve_platform(SDK)
EXE = ".exe" if os.name == "nt" else ""
AAPT2 = str(SDK / "build-tools" / BT_VER / f"aapt2{EXE}")
ZIPALIGN = str(SDK / "build-tools" / BT_VER / f"zipalign{EXE}")
DEXDUMP = str(SDK / "build-tools" / BT_VER / f"dexdump{EXE}")
DOCKER_IMAGE = os.environ.get("STORM_DOCKER_IMAGE", "am9pro-tools:v2")
DOCKER_LIMITS = cfg.docker_limits()
KS_PASS = None  # resolved lazily at sign time

SRC_APK = WORK / "apks" / "ProjectivyLauncher.apk"
PATCH_DIR = WORK / "build" / "tmp" / "proj_patch"
SMALI_DIR = PATCH_DIR / "smali"
JAVA_DIR = PATCH_DIR / "java_src"
OUT_APK = WORK / "build" / "apks" / "ProjectivyLauncher_storm.apk"
VIEW_SMALI = SMALI_DIR / "com" / "spocky" / "projengmenu" / "ui" / "home" / "view"

EXPECTED_VERSION_CODE = "101"
EXPECTED_VERSION_NAME = "4.74"
EXPECTED_RESOURCES = {
    "0x7f0800de": "drawable/ic_action_ap_update",
    "0x7f0800ec": "drawable/ic_action_se_and_menu",
    "0x7f080170": "drawable/ic_sb_connection_wifi_no_internet",
    "0x7f0b007a": "id/battery_view",
    "0x7f0b00b0": "id/connectivity_view",
    "0x7f0b022c": "id/notifications_view",
    "0x7f0b02a6": "id/settings_view",
}

HELPER = "Lcom/spocky/projengmenu/ui/home/view/StormStatusBarHelper;"
MTV = "Lcom/spocky/projengmenu/ui/home/view/MainTitleView;"
MB = "Lcom/google/android/material/button/MaterialButton;"

STUB_MATERIAL_BUTTON_JAVA = """\
package com.google.android.material.button;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.widget.Button;

public class MaterialButton extends Button {
    public MaterialButton(Context context) {
        super(context);
    }

    public void setIcon(Drawable icon) {}

    public void setIconResource(int id) {}

    public void setIconPadding(int iconPadding) {}

    public void setIconGravity(int iconGravity) {}

    @Override
    public void setTextSize(int unit, float size) {}
}
"""

STUB_MAIN_TITLE_VIEW_JAVA = """\
package com.spocky.projengmenu.ui.home.view;

import android.content.Context;
import android.widget.FrameLayout;

public class MainTitleView extends FrameLayout {
    public MainTitleView(Context context) {
        super(context);
    }
}
"""

STORM_STATUSBAR_HELPER_JAVA = """\
package com.spocky.projengmenu.ui.home.view;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.net.Uri;
import android.os.Build;
import android.util.Log;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

public final class StormStatusBarHelper {
    private static final String TAG = "StormStatusBar";
    public static final String UPDATER_PKG = "com.storm.atvupdater";
    public static final String UPDATER_ACTIVITY = "com.storm.atvupdater.MainActivity";
    public static final String ACTION_UPDATE_COUNT = "com.storm.atvupdater.ACTION_UPDATE_COUNT";
    public static final String ACTION_REFRESH_NOW = "com.storm.atvupdater.ACTION_REFRESH_NOW";
    public static final String PROVIDER_URI = "content://com.storm.atvupdater.provider/updates";
    public static final int ICON_AP_UPDATE = 0x7f0800de;
    public static final int ICON_ANDROID_SETTINGS = 0x7f0800ec;
    private static final float CARD_ICON_UPSCALE = 1.2f;
    private static final long SYNC_STALE_MS = 3600000L;
    private static final long SYNC_RETRY_COOLDOWN_MS = 120000L;
    private static final String PREF_SHOW_UPDATER = "appearance_statusbar_maincontainer_show_notifications";
    private static final String PREF_AUTOHIDE_UPDATER = "appearance_statusbar_maincontainer_autohide_notifications";

    private static final WeakHashMap<MainTitleView, BroadcastReceiver> RECEIVERS = new WeakHashMap<>();
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable r) {
            Thread t = new Thread(r, "StormBadgeQuery");
            t.setDaemon(true);
            return t;
        }
    });
    private static volatile long sLastSyncRequestMs = 0L;
    private static volatile int sLastCount = 0;

    private StormStatusBarHelper() {
    }

    /** Wraps 90dp card vectors (inner group scale 0.8) so they match full-bleed 24dp statusbar glyphs. */
    static final class ScaledIconDrawable extends DrawableWrapper {
        private final float scale;

        ScaledIconDrawable(Drawable inner, float scale) {
            super(inner);
            this.scale = scale;
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int save = canvas.save();
            canvas.scale(scale, scale, b.exactCenterX(), b.exactCenterY());
            super.draw(canvas);
            canvas.restoreToCount(save);
        }
    }

    private static Drawable scaledIcon(Context ctx, int resId) {
        try {
            Drawable d = ctx.getDrawable(resId);
            if (d == null) return null;
            return new ScaledIconDrawable(d.mutate(), CARD_ICON_UPSCALE);
        } catch (Throwable t) {
            Log.w(TAG, "scaledIcon failed for 0x" + Integer.toHexString(resId), t);
            return null;
        }
    }

    private static void applyIcon(MaterialButton btn, int resId) {
        Drawable d = scaledIcon(btn.getContext(), resId);
        if (d != null) {
            btn.setIcon(d);
        } else {
            btn.setIconResource(resId);
        }
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(ctx.getPackageName() + "_preferences", Context.MODE_PRIVATE);
    }

    private static boolean prefBool(Context ctx, String key, boolean def) {
        try {
            return prefs(ctx).getBoolean(key, def);
        } catch (Throwable t) {
            Log.w(TAG, "prefBool failed for " + key, t);
            return def;
        }
    }

    public static void initAndroidSettingsButton(MainTitleView titleView, MaterialButton btn) {
        if (btn == null) return;
        btn.setText("");
        btn.setIconPadding(0);
        applyIcon(btn, ICON_ANDROID_SETTINGS);
        btn.setContentDescription((java.util.Locale.getDefault().getLanguage().equals("ru") ? "Настройки Android" : "Android Settings"));
        btn.setVisibility(View.VISIBLE);
    }

    public static View.OnClickListener createAndroidSettingsClick(final Context ctx) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent("android.settings.SETTINGS");
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    return;
                } catch (Throwable t) {
                    Log.w(TAG, "android.settings.SETTINGS failed, trying TvSettings", t);
                }
                try {
                    Intent i = new Intent();
                    i.setComponent(new ComponentName("com.android.tv.settings", "com.android.tv.settings.MainSettings"));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                } catch (Throwable t) {
                    Log.w(TAG, "TvSettings launch failed", t);
                }
            }
        };
    }

    public static void initUpdaterButton(MainTitleView titleView, MaterialButton btn) {
        if (btn == null) return;
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(true);
        btn.setClickable(true);
        applyIcon(btn, ICON_AP_UPDATE);
        btn.setIconGravity(2);
        btn.setIconPadding(dpToPx(btn, 4));
        btn.setContentDescription((java.util.Locale.getDefault().getLanguage().equals("ru") ? "Обновления приложений" : "STORM Updates"));
        applyCount(btn, sLastCount);
    }

    public static void styleUpdaterButton(MainTitleView titleView, MaterialButton btn, MaterialButton settingsBtn, int iconSizePx) {
        if (btn == null) return;
        btn.setIconGravity(2);
        btn.setIconPadding(dpToPx(btn, 4));
        float textPx = iconSizePx > 0 ? Math.max(12f, iconSizePx * 0.64f) : dpToPx(btn, 14);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_PX, textPx);
        int hPad = dpToPx(btn, 8);
        btn.setPadding(Math.max(hPad, btn.getPaddingLeft()), btn.getPaddingTop(),
                Math.max(hPad, btn.getPaddingRight()), btn.getPaddingBottom());
        ViewGroup.LayoutParams lp = btn.getLayoutParams();
        if (lp != null && lp.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            btn.setLayoutParams(lp);
        }
        applyCount(btn, sLastCount);
    }

    /** Text only when updates exist; visibility follows the Projectivy "Notifications" toggles. */
    static void applyCount(MaterialButton btn, int count) {
        if (btn == null) return;
        int safe = Math.max(0, count);
        sLastCount = safe;
        btn.setText(safe > 0 ? String.valueOf(safe) : "");
        Context ctx = btn.getContext();
        boolean show = prefBool(ctx, PREF_SHOW_UPDATER, true);
        boolean autohide = prefBool(ctx, PREF_AUTOHIDE_UPDATER, false);
        btn.setVisibility(show && !(autohide && safe == 0) ? View.VISIBLE : View.GONE);
    }

    private static void postCount(WeakReference<MaterialButton> ref, final int count) {
        final MaterialButton btn = ref.get();
        if (btn == null) return;
        btn.post(new Runnable() {
            @Override
            public void run() {
                applyCount(btn, count);
            }
        });
    }

    private static void requestRefresh(Context ctx) {
        Intent b = new Intent(ACTION_REFRESH_NOW);
        b.setPackage(UPDATER_PKG);
        b.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
        ctx.sendBroadcast(b);
    }

    public static View.OnClickListener createUpdaterClick(final Context ctx) {
        return new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent();
                    i.setComponent(new ComponentName(UPDATER_PKG, UPDATER_ACTIVITY));
                    i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    ctx.startActivity(i);
                    return;
                } catch (Throwable t) {
                    Log.w(TAG, "Updater direct launch failed", t);
                }
                try {
                    Intent launch = ctx.getPackageManager().getLaunchIntentForPackage(UPDATER_PKG);
                    if (launch != null) {
                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        ctx.startActivity(launch);
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "Updater launch intent failed", t);
                }
            }
        };
    }

    public static View.OnLongClickListener createUpdaterLongClick(final Context ctx) {
        return new View.OnLongClickListener() {
            @Override
            public boolean onLongClick(View v) {
                try {
                    sLastSyncRequestMs = System.currentTimeMillis();
                    requestRefresh(ctx);
                    Toast.makeText(ctx, "Проверка обновлений...", Toast.LENGTH_SHORT).show();
                } catch (Throwable t) {
                    Log.w(TAG, "Manual refresh failed", t);
                }
                return true;
            }
        };
    }

    public static void attach(final MainTitleView titleView, final MaterialButton btn) {
        if (titleView == null || btn == null) return;
        detach(titleView);
        final Context appCtx = titleView.getContext().getApplicationContext();
        final WeakReference<MaterialButton> ref = new WeakReference<>(btn);
        BroadcastReceiver rx = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null) return;
                postCount(ref, Math.max(0, intent.getIntExtra("count", 0)));
            }
        };
        try {
            IntentFilter filter = new IntentFilter(ACTION_UPDATE_COUNT);
            if (Build.VERSION.SDK_INT >= 33) {
                appCtx.registerReceiver(rx, filter, Context.RECEIVER_EXPORTED);
            } else {
                appCtx.registerReceiver(rx, filter);
            }
            synchronized (RECEIVERS) {
                RECEIVERS.put(titleView, rx);
            }
        } catch (Throwable t) {
            Log.w(TAG, "registerReceiver failed", t);
        }
        refreshAsync(titleView, btn);
    }

    public static void detach(MainTitleView titleView) {
        if (titleView == null) return;
        BroadcastReceiver rx;
        synchronized (RECEIVERS) {
            rx = RECEIVERS.remove(titleView);
        }
        if (rx != null) {
            try {
                titleView.getContext().getApplicationContext().unregisterReceiver(rx);
            } catch (Throwable t) {
                Log.w(TAG, "unregisterReceiver failed", t);
            }
        }
    }

    public static void refreshAsync(final MainTitleView titleView, final MaterialButton btn) {
        if (titleView == null || btn == null) return;
        final Context appCtx = titleView.getContext().getApplicationContext();
        final WeakReference<MaterialButton> ref = new WeakReference<>(btn);
        try {
            EXECUTOR.execute(new Runnable() {
                @Override
                public void run() {
                    queryAndSync(appCtx, ref);
                }
            });
        } catch (Throwable t) {
            Log.w(TAG, "refreshAsync rejected", t);
        }
    }

    private static void queryAndSync(Context appCtx, WeakReference<MaterialButton> ref) {
        int count = sLastCount;
        long updatedAt = 0L;
        boolean providerOk = false;
        Cursor c = null;
        try {
            c = appCtx.getContentResolver().query(
                    Uri.parse(PROVIDER_URI),
                    new String[] { "count", "installed", "updated_at" },
                    null, null, null);
            if (c != null && c.moveToFirst()) {
                count = Math.max(0, c.getInt(0));
                if (c.getColumnCount() >= 3) {
                    updatedAt = c.getLong(2);
                }
                providerOk = true;
            }
        } catch (Throwable t) {
            Log.w(TAG, "Update provider query failed", t);
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Throwable ignored) {
                }
            }
        }
        if (providerOk) {
            postCount(ref, count);
        }
        long now = System.currentTimeMillis();
        boolean stale = updatedAt == 0L || (now - updatedAt) > SYNC_STALE_MS;
        if (stale && (now - sLastSyncRequestMs) > SYNC_RETRY_COOLDOWN_MS) {
            sLastSyncRequestMs = now;
            try {
                requestRefresh(appCtx);
            } catch (Throwable t) {
                Log.w(TAG, "Refresh broadcast failed", t);
            }
        }
    }

    private static int dpToPx(View v, int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, v.getResources().getDisplayMetrics()));
    }

    private static void copyFile(File src, File dst, byte[] buf) throws java.io.IOException {
        FileInputStream in = new FileInputStream(src);
        try {
            FileOutputStream out = new FileOutputStream(dst);
            try {
                int n;
                while ((n = in.read(buf)) > 0) {
                    out.write(buf, 0, n);
                }
                out.flush();
                out.getFD().sync();
            } finally {
                out.close();
            }
        } finally {
            in.close();
        }
    }

    public static void seedDefaultPrefs(Context ctx) {
        if (ctx == null) return;
        try {
            File dataDir = ctx.getDataDir();
            if (dataDir == null) return;
            File prefsDir = new File(dataDir, "shared_prefs");
            File dst = new File(prefsDir, ctx.getPackageName() + "_preferences.xml");
            if (dst.exists() && dst.length() >= 64L) {
                return;
            }
            File src = new File("/product/etc/storm_projectivy_prefs.xml");
            if (!src.isFile() || !src.canRead()) {
                return;
            }
            prefsDir.mkdirs();
            byte[] buf = new byte[8192];
            File tmp = new File(prefsDir, "storm_seed.tmp");
            copyFile(src, tmp, buf);
            if (!tmp.renameTo(dst)) {
                copyFile(src, dst, buf);
                tmp.delete();
            }
        } catch (Throwable t) {
            Log.w(TAG, "seedDefaultPrefs failed", t);
        }
    }
}
"""


def run(cmd):
    print("+", " ".join(str(c) for c in cmd), flush=True)
    p = subprocess.run([str(c) for c in cmd], capture_output=True, text=True, errors="replace")
    if p.stdout.strip():
        print(p.stdout.strip()[-4000:], flush=True)
    if p.stderr.strip():
        print(p.stderr.strip()[-4000:], flush=True)
    if p.returncode != 0:
        raise RuntimeError(f"Command failed rc={p.returncode}: {cmd[0]}")
    return p


def docker(script, mount_sdk=False, env_vars=None):
    cmd = ["docker", "run", "--rm", *DOCKER_LIMITS, "-v", f"{WORK}:/work"]
    if mount_sdk:
        cmd += ["-v", f"{SDK}:/sdk:ro"]
    run_env = None
    if env_vars:
        run_env = os.environ.copy()
        for k, v in env_vars.items():
            cmd += ["-e", k]
            run_env[k] = v
    cmd += [DOCKER_IMAGE, "bash", "-c", script]
    p = subprocess.run([str(c) for c in cmd], capture_output=True, text=True, errors="replace", env=run_env)
    if p.stdout.strip():
        print(p.stdout.strip()[-4000:], flush=True)
    if p.stderr.strip():
        print(p.stderr.strip()[-4000:], flush=True)
    if p.returncode != 0:
        raise RuntimeError(f"Command failed rc={p.returncode}: {cmd[0]}")
    return p


def validate_source_apk():
    """Fail fast if Projectivy was updated: smali anchors and resource IDs are version-specific."""
    p = run([AAPT2, "dump", "badging", str(SRC_APK)])
    m = re.search(r"versionCode='(\d+)' versionName='([^']+)'", p.stdout)
    if not m or m.group(1) != EXPECTED_VERSION_CODE or m.group(2) != EXPECTED_VERSION_NAME:
        raise RuntimeError(f"Unexpected Projectivy version {m.groups() if m else None}, "
                           f"expected {EXPECTED_VERSION_NAME} ({EXPECTED_VERSION_CODE})")
    res = subprocess.run([AAPT2, "dump", "resources", str(SRC_APK)], capture_output=True, text=True, errors="replace").stdout
    for rid, name in EXPECTED_RESOURCES.items():
        if not re.search(rf"resource {rid} {re.escape(name)}\b", res):
            raise RuntimeError(f"Resource {rid} is not {name} in {SRC_APK.name}")
    print(f"Source APK validated: {EXPECTED_VERSION_NAME} ({EXPECTED_VERSION_CODE}), {len(EXPECTED_RESOURCES)} resource IDs")


def build_helper_smali():
    """Compile StormStatusBarHelper.java into DEX and disassemble ONLY its classes into SMALI_DIR."""
    src_root = JAVA_DIR / "src"
    out_smali = JAVA_DIR / "smali"
    for d in (src_root, JAVA_DIR / "cls", JAVA_DIR / "dex", out_smali):
        shutil.rmtree(d, ignore_errors=True)
        d.mkdir(parents=True, exist_ok=True)

    view_pkg = src_root / "com" / "spocky" / "projengmenu" / "ui" / "home" / "view"
    files = [
        (src_root / "com" / "google" / "android" / "material" / "button" / "MaterialButton.java", STUB_MATERIAL_BUTTON_JAVA),
        (view_pkg / "MainTitleView.java", STUB_MAIN_TITLE_VIEW_JAVA),
        (view_pkg / "StormStatusBarHelper.java", STORM_STATUSBAR_HELPER_JAVA),
    ]
    for f, content in files:
        f.parent.mkdir(parents=True, exist_ok=True)
        f.write_text(content, encoding="utf-8", newline="\n")

    rel = lambda p: "/work/" + p.relative_to(WORK).as_posix()
    compile_sh = (
        "set -e\n"
        "CORE_STUBS=$(ls /sdk/build-tools/*/core-lambda-stubs.jar | head -n 1)\n"
        "javac -source 8 -target 8 -encoding UTF-8 -Xlint:-options "
        f"-bootclasspath /sdk/platforms/{PLAT_VER}/android.jar:$CORE_STUBS "
        f"-d {rel(JAVA_DIR / 'cls')} " + " ".join(rel(f) for f, _ in files) + "\n"
        f"HELPERS=$(find {rel(JAVA_DIR / 'cls')}/com/spocky/projengmenu/ui/home/view -name 'StormStatusBarHelper*.class')\n"
        f"java -Xmx1g -cp /sdk/build-tools/{BT_VER}/lib/d8.jar com.android.tools.r8.D8 "
        f"--min-api 28 --lib /sdk/platforms/{PLAT_VER}/android.jar --classpath {rel(JAVA_DIR / 'cls')} "
        f"--output {rel(JAVA_DIR / 'dex')} $HELPERS\n"
        f"java -Xmx1g -jar /work/tools/baksmali.jar d {rel(JAVA_DIR / 'dex' / 'classes.dex')} -o {rel(out_smali)}\n"
    )
    docker(compile_sh, mount_sdk=True)

    generated = list((out_smali / "com" / "spocky" / "projengmenu" / "ui" / "home" / "view").glob("StormStatusBarHelper*.smali"))
    if not generated:
        raise RuntimeError("No StormStatusBarHelper smali files generated")
    for f in generated:
        shutil.copy2(f, VIEW_SMALI / f.name)
    print(f"Compiled helper smali classes: {sorted(f.name for f in generated)}")


def replace_once(txt, target, repl, what):
    n = txt.count(target)
    if n != 1:
        raise RuntimeError(f"Unexpected count of {what}: {n}")
    return txt.replace(target, repl, 1)


def patch_main_title_view(smali_path: Path):
    txt = smali_path.read_text(encoding="utf-8")

    # 1. Before f(): Android Settings button (v7 = this.v), offline connectivity icon (v4 = this.y),
    #    AndroidTVBox Updater button (v5 = this.x). v9 = 0, v10 = 1 at this point.
    target_init = f"    invoke-virtual {{p0}}, {MTV}->f()V\n"
    repl_init = (
        "    invoke-virtual {v7, v10}, Landroid/view/View;->setFocusable(Z)V\n\n"
        "    invoke-virtual {v7, v10}, Landroid/view/View;->setFocusableInTouchMode(Z)V\n\n"
        "    invoke-virtual {v7, v10}, Landroid/view/View;->setClickable(Z)V\n\n"
        f"    invoke-static {{p0, v7}}, {HELPER}->initAndroidSettingsButton({MTV}{MB})V\n\n"
        "    const v0, 0x7f080170\n\n"
        f"    invoke-virtual {{v4, v0}}, {MB}->setIconResource(I)V\n\n"
        f"    iput v0, p0, {MTV}->C:I\n\n"
        "    invoke-virtual {v4, v9}, Landroid/view/View;->setVisibility(I)V\n\n"
        f"    invoke-static {{p0, v5}}, {HELPER}->initUpdaterButton({MTV}{MB})V\n\n"
        + target_init
    )
    txt = replace_once(txt, target_init, repl_init, "f() call in MainTitleView constructor")

    # 2. Notifications click/long-click (v5 = this.x) -> AndroidTVBox Updater
    target_v5_clicks = (
        "    new-instance p2, Lbr2;\n\n"
        f"    invoke-direct {{p2, p0, v10}}, Lbr2;-><init>({MTV}B)V\n\n"
        "    invoke-virtual {v5, p2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n\n"
        "    new-instance p2, Lar2;\n\n"
        f"    invoke-direct {{p2, v5, v10}}, Lar2;-><init>({MB}B)V\n\n"
        "    invoke-virtual {v5, p2}, Landroid/view/View;->setOnLongClickListener(Landroid/view/View$OnLongClickListener;)V\n"
    )
    repl_v5_clicks = (
        f"    invoke-static {{p1}}, {HELPER}->createUpdaterClick(Landroid/content/Context;)Landroid/view/View$OnClickListener;\n\n"
        "    move-result-object p2\n\n"
        "    invoke-virtual {v5, p2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n\n"
        f"    invoke-static {{p1}}, {HELPER}->createUpdaterLongClick(Landroid/content/Context;)Landroid/view/View$OnLongClickListener;\n\n"
        "    move-result-object p2\n\n"
        "    invoke-virtual {v5, p2}, Landroid/view/View;->setOnLongClickListener(Landroid/view/View$OnLongClickListener;)V\n"
    )
    txt = replace_once(txt, target_v5_clicks, repl_v5_clicks, "v5 click listeners")

    # 3. Android Settings click on v7 (opens android.settings.SETTINGS directly, TvSettings fallback)
    target_end_init = (
        "    invoke-virtual {p3, p2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n\n"
        "    :cond_139\n"
        "    return-void"
    )
    repl_end_init = (
        "    invoke-virtual {p3, p2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n\n"
        f"    invoke-static {{p1}}, {HELPER}->createAndroidSettingsClick(Landroid/content/Context;)Landroid/view/View$OnClickListener;\n\n"
        "    move-result-object p2\n\n"
        "    invoke-virtual {v7, p2}, Landroid/view/View;->setOnClickListener(Landroid/view/View$OnClickListener;)V\n\n"
        "    :cond_139\n"
        "    return-void"
    )
    txt = replace_once(txt, target_end_init, repl_end_init, "end of MainTitleView constructor")

    # 4. Mirror Projectivy Settings visibility (w) onto Android Settings button (v) in f()
    target_f = (
        f"    iget-object v0, p0, {MTV}->w:{MB}\n\n"
        "    invoke-virtual {v0, v3}, Landroid/view/View;->setVisibility(I)V\n"
    )
    repl_f = (
        target_f + "\n"
        f"    iget-object v0, p0, {MTV}->v:{MB}\n\n"
        "    invoke-virtual {v0, v3}, Landroid/view/View;->setVisibility(I)V\n"
    )
    txt = replace_once(txt, target_f, repl_f, "w.setVisibility in MainTitleView.f")

    # 5. Restyle Updater button (x) after stock f() button-group formatting
    target_f_end = (
        "    :cond_b1\n"
        f"    invoke-virtual {{p0}}, {MTV}->i()V\n"
    )
    repl_f_end = (
        "    :cond_b1\n"
        f"    iget-object v0, p0, {MTV}->x:{MB}\n\n"
        f"    iget-object v2, p0, {MTV}->w:{MB}\n\n"
        f"    invoke-static {{p0, v0, v2, v1}}, {HELPER}->styleUpdaterButton({MTV}{MB}{MB}I)V\n\n"
        f"    invoke-virtual {{p0}}, {MTV}->i()V\n"
    )
    txt = replace_once(txt, target_f_end, repl_f_end, ":cond_b1 in MainTitleView.f")

    # 6. Replace MainTitleView.h() body (stock: hid x for Android notifications) with Updater badge query
    marker_h_start = ".method public final h()V\n"
    marker_h_end = "\n.end method\n\n.method public final hasOverlappingRendering()Z"
    h_start = txt.find(marker_h_start)
    h_end = txt.find(marker_h_end, h_start) if h_start >= 0 else -1
    if h_start < 0 or h_end < 0:
        raise RuntimeError("Could not locate MainTitleView.h()V block")
    new_h = (
        ".method public final h()V\n"
        "    .registers 2\n\n"
        f"    iget-object v0, p0, {MTV}->x:{MB}\n\n"
        f"    invoke-static {{p0, v0}}, {HELPER}->refreshAsync({MTV}{MB})V\n\n"
        "    return-void\n"
        ".end method"
    )
    txt = txt[:h_start] + new_h + txt[h_end + len("\n.end method"):]

    # 7. onAttachedToWindow / onDetachedFromWindow hooks for live ACTION_UPDATE_COUNT updates
    target_attach = (
        "    :cond_2c\n"
        "    return-void\n"
        ".end method\n\n"
        ".method public final onDestroy(Lui2;)V"
    )
    repl_attach = (
        "    :cond_2c\n"
        f"    iget-object v0, p0, {MTV}->x:{MB}\n\n"
        f"    invoke-static {{p0, v0}}, {HELPER}->attach({MTV}{MB})V\n\n"
        "    return-void\n"
        ".end method\n\n"
        ".method public final onDestroy(Lui2;)V"
    )
    txt = replace_once(txt, target_attach, repl_attach, "onAttachedToWindow end")

    target_detach = (
        ".method public final onDetachedFromWindow()V\n"
        "    .registers 2\n"
    )
    repl_detach = target_detach + "\n" + f"    invoke-static {{p0}}, {HELPER}->detach({MTV})V\n"
    txt = replace_once(txt, target_detach, repl_detach, "onDetachedFromWindow")

    smali_path.write_text(txt, encoding="utf-8", newline="\n")
    print("Patched MainTitleView.smali successfully.")


def _labels_defined(block):
    return set(re.findall(r"^\s*(:[A-Za-z0-9_]+)\s*$", block, re.M))


def patch_dr2(smali_path: Path):
    txt = smali_path.read_text(encoding="utf-8")

    # 1. Neutralize battery branch (:pswitch_58) so MainTitleView.v stays the Android Settings button,
    #    and strip the now-unreachable battery bytecode (stock lines :pswitch_58 .. :goto_de).
    start_marker = "    :pswitch_58\n    check-cast p1, Ljava/lang/Number;\n"
    end_marker = "    :pswitch_df\n    check-cast p1, Landroid/net/NetworkCapabilities;\n"
    if txt.count(start_marker) != 1 or txt.count(end_marker) != 1:
        raise RuntimeError(
            f"Unexpected :pswitch_58 ({txt.count(start_marker)}) / :pswitch_df ({txt.count(end_marker)}) in dr2.smali"
        )
    s = txt.index(start_marker)
    e = txt.index(end_marker)
    if e <= s:
        raise RuntimeError(":pswitch_df precedes :pswitch_58 in dr2.smali")
    removed = txt[s:e]
    if "return-object v6" not in removed.split(":goto_de")[-1]:
        raise RuntimeError("Battery branch does not end with :goto_de / return-object v6")
    txt = txt[:s] + "    :pswitch_58\n    return-object v6\n\n" + txt[e:]
    dangling = sorted(lbl for lbl in _labels_defined(removed) - {":pswitch_58"} if lbl in txt)
    if dangling:
        raise RuntimeError(f"Removed battery block labels still referenced: {dangling}")

    # 2. Keep connectivity icon (y) visible offline whenever show_connectivity (R1) is true
    target_conn = (
        "    if-eqz p1, :cond_1a0\n\n"
        "    sget-object v10, Ldm3;->a:Ldm3;\n\n"
        "    sget-object v10, Ldm3;->R1:Luk3;\n\n"
        "    invoke-virtual {v10, v3}, Luk3;->b(Ljava/lang/Object;)Ljava/lang/Object;\n\n"
        "    move-result-object v10\n\n"
        "    check-cast v10, Ljava/lang/Boolean;\n\n"
        "    invoke-virtual {v10}, Ljava/lang/Boolean;->booleanValue()Z\n\n"
        "    move-result v10\n\n"
        "    if-eqz v10, :cond_1a0\n"
    )
    repl_conn = target_conn.replace("    if-eqz p1, :cond_1a0\n\n", "", 1) + "\n    if-eqz p1, :storm_offline_conn\n"
    txt = replace_once(txt, target_conn, repl_conn, "connectivity check")

    target_tail = (
        "    :cond_1a0\n"
        "    invoke-virtual {v9, v7}, Landroid/view/View;->setVisibility(I)V\n\n"
        "    invoke-virtual {p2, v7}, Landroid/view/View;->setVisibility(I)V\n"
    )
    repl_tail = (
        "    :storm_offline_conn\n"
        "    const v1, 0x7f080170\n\n"
        f"    iget v2, p0, {MTV}->C:I\n\n"
        "    if-eq v1, v2, :storm_offline_vis\n\n"
        f"    invoke-virtual {{v9, v1}}, {MB}->setIconResource(I)V\n\n"
        f"    iput v1, p0, {MTV}->C:I\n\n"
        "    :storm_offline_vis\n"
        "    invoke-virtual {v9, v8}, Landroid/view/View;->setVisibility(I)V\n\n"
        "    invoke-virtual {p2, v7}, Landroid/view/View;->setVisibility(I)V\n\n"
        "    goto :goto_1a6\n\n"
        + target_tail
    )
    txt = replace_once(txt, target_tail, repl_tail, ":cond_1a0")

    smali_path.write_text(txt, encoding="utf-8", newline="\n")
    print(f"Patched dr2.smali successfully (stripped {removed.count(chr(10))} dead battery lines).")


def patch_pt_application(smali_path: Path):
    txt = smali_path.read_text(encoding="utf-8")
    target = "    invoke-super {p0, p1}, Landroid/app/Application;->attachBaseContext(Landroid/content/Context;)V\n"
    repl = target + "\n" + f"    invoke-static {{p0}}, {HELPER}->seedDefaultPrefs(Landroid/content/Context;)V\n"
    txt = replace_once(txt, target, repl, "attachBaseContext super call in PTApplication")
    smali_path.write_text(txt, encoding="utf-8", newline="\n")
    print("Patched PTApplication.smali successfully.")


def main():
    cfg.set_low_priority()
    if not SRC_APK.is_file():
        raise FileNotFoundError(SRC_APK)
    print(f"WORK={WORK} SDK={SDK} build-tools={BT_VER} platform={PLAT_VER}")
    validate_source_apk()
    shutil.rmtree(PATCH_DIR, ignore_errors=True)
    PATCH_DIR.mkdir(parents=True, exist_ok=True)
    with zipfile.ZipFile(SRC_APK, "r") as zf:
        (PATCH_DIR / "classes_orig.dex").write_bytes(zf.read("classes.dex"))

    # 1. Disassemble via baksmali inside Docker (debug-info off keeps clean anchors without .line churn)
    docker("java -Xmx2g -jar /work/tools/baksmali.jar d --debug-info false /work/build/tmp/proj_patch/classes_orig.dex "
           "-o /work/build/tmp/proj_patch/smali -j 4")

    # 2. Compile Java helper & apply smali patches
    build_helper_smali()
    patch_main_title_view(VIEW_SMALI / "MainTitleView.smali")
    patch_dr2(SMALI_DIR / "dr2.smali")
    patch_pt_application(SMALI_DIR / "com" / "spocky" / "projengmenu" / "PTApplication.smali")

    # 3. Reassemble via smali inside Docker
    dex_out = PATCH_DIR / "classes.dex"
    docker("java -Xmx2g -jar /work/tools/smali.jar a /work/build/tmp/proj_patch/smali "
           "-o /work/build/tmp/proj_patch/classes.dex -j 4")
    print(f"Reassembled classes.dex: {dex_out.stat().st_size} B")

    # 4. Verify DEX bytecode with dexdump
    p = subprocess.run([DEXDUMP, "-d", str(dex_out)], capture_output=True, text=True, errors="replace")
    if p.returncode != 0:
        raise RuntimeError(f"dexdump failed rc={p.returncode}: {p.stderr[:500]}")
    for marker in [
        HELPER,
        "createAndroidSettingsClick",
        "initAndroidSettingsButton",
        "ScaledIconDrawable",
        "7f0800de",
        "7f0800ec",
        "7f080170",
        "android.settings.SETTINGS",
        "com.storm.atvupdater.provider",
        "com.storm.atvupdater.ACTION_UPDATE_COUNT",
        "seedDefaultPrefs",
        "/product/etc/storm_projectivy_prefs.xml",
    ]:
        if marker not in p.stdout:
            raise RuntimeError(f"Missing {marker} in reassembled classes.dex")
    print("dexdump verification passed.")

    # 5. Repack APK preserving original compression types (resources.arsc / libs remain STORED)
    unaligned = PATCH_DIR / "unaligned.apk"
    aligned = PATCH_DIR / "aligned.apk"
    dex_bytes = dex_out.read_bytes()
    with zipfile.ZipFile(SRC_APK, "r") as zin, zipfile.ZipFile(unaligned, "w") as zout:
        for info in zin.infolist():
            name = info.filename
            if name.startswith("META-INF/") and (
                name.endswith((".SF", ".RSA", ".DSA", ".EC")) or name == "META-INF/MANIFEST.MF"
            ):
                continue
            new_info = zipfile.ZipInfo(filename=name, date_time=info.date_time)
            new_info.compress_type = info.compress_type
            new_info.external_attr = info.external_attr
            data = dex_bytes if name == "classes.dex" else zin.read(name)
            zout.writestr(new_info, data, compress_type=info.compress_type)

    run([ZIPALIGN, "-f", "-p", "4", str(unaligned), str(aligned)])
    OUT_APK.parent.mkdir(parents=True, exist_ok=True)
    apksigner = f"/sdk/build-tools/{BT_VER}/lib/apksigner.jar"
    docker(
        "set -e\n"
        f"java -jar {apksigner} sign "
        "--ks /work/keys/storm_am9pro.p12 --ks-pass env:STORM_KS_PASS --ks-key-alias storm --key-pass env:STORM_KS_PASS "
        "--v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true "
        "--out /work/build/apks/ProjectivyLauncher_storm.apk /work/build/tmp/proj_patch/aligned.apk\n"
        f"java -jar {apksigner} verify --verbose --print-certs /work/build/apks/ProjectivyLauncher_storm.apk\n",
        mount_sdk=True,
        env_vars={"STORM_KS_PASS": cfg.keystore_password()},
    )
    run([AAPT2, "dump", "badging", str(OUT_APK)])
    print(f"DONE: {OUT_APK} ({OUT_APK.stat().st_size} B)")


if __name__ == "__main__":
    main()
