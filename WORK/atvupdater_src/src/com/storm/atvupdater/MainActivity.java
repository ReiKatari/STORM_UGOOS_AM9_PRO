package com.storm.atvupdater;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.LruCache;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class MainActivity extends Activity {
    private static final int TAB_UPDATES = 0;
    private static final int TAB_ALL = 1;
    private static final int TAB_VIDEO = 2;
    private static final int TAB_SYSTEM = 3;
    private static final int TAB_TV = 4;

    private static final long BUSY_WATCHDOG_MS = 210000L; // > 180s batch install latch

    private EcosystemProfileStore.Profile hvProfile;
    private StormHyperVelvetTheme.ThemePalette hvPalette;
    private StormHyperVelvetTheme.AccentSpec hvAccent;
    private String hvAppliedSig = "";
    private int BG_DARK;
    private int SURFACE;
    private int ACCENT;
    private int TEXT_PRIMARY;
    private int TEXT_SECONDARY;
    private int SUCCESS;
    private int WARNING;
    private int DANGER;
    private TextView emptyView;

    private void loadHvTheme() {
        hvProfile = EcosystemProfileStore.load(this);
        hvPalette = hvProfile.palette();
        hvAccent = hvProfile.accentSpec();
        hvAppliedSig = hvProfile.signature();
        BG_DARK = hvPalette.bg;
        SURFACE = hvPalette.surfaceSolid;
        ACCENT = hvAccent.readableAccentText(hvPalette);
        TEXT_PRIMARY = hvPalette.text;
        TEXT_SECONDARY = hvPalette.muted;
        SUCCESS = hvPalette.successColor();
        WARNING = hvPalette.warningColor();
        DANGER = hvPalette.dangerColor();
    }

    private static final String STATE_TAB = "active_tab";
    private static final String STATE_USER_TAB = "user_selected_tab";
    private static final String STATE_QUERY = "search_query";

    private final ExecutorService catalogExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormCatalog");
        t.setDaemon(true);
        return t;
    });
    private static final ExecutorService ACTION_EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormInstallAct");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService iconExecutor = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "StormIcons");
        t.setDaemon(true);
        return t;
    });
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LruCache<String, Drawable> iconCache = new LruCache<>(96);
    private final List<Model.AppEntry> allEntries = new ArrayList<>();
    private final List<Model.AppEntry> shownEntries = new ArrayList<>();

    private int activeTab = TAB_ALL;
    private boolean userSelectedTab = false;
    private String searchQuery = "";
    private final AtomicBoolean isBusy = APP_INSTALL_BUSY;
    private static final AtomicBoolean APP_INSTALL_BUSY = new AtomicBoolean(false);
    private static volatile String APP_INSTALL_STATUS = "";
    private static volatile java.lang.ref.WeakReference<MainActivity> ACTIVE_MAIN_REF = null;
    private final java.util.Map<Integer, GradientDrawable> pillDrawableCache = new java.util.HashMap<>();
    private boolean reducedMotionCached = false;
    private Drawable fallbackIcon;

    private TextView statusText;
    private Button btnFirmwareOta;
    private Button btnTabUpdates, btnTabAll, btnTabVideo, btnTabSystem, btnTabTv;
    private Button btnQuickSettings, btnRefresh, btnUpdateAll, btnSearch;
    private ListView listView;
    private AppAdapter adapter;

    private final Runnable notifyAdapterRunnable = () -> {
        if (adapter != null) adapter.notifyDataSetChanged();
    };
    private final Runnable busyWatchdogRunnable = () -> {
        if (isBusy.get()) {
            setBusy(false, getString(R.string.main_status_timeout));
        }
    };

    private final BroadcastReceiver uiReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Intent confirm = intent.getParcelableExtra("confirmIntent", Intent.class);
            if (confirm != null) {
                setBusy(false, getString(R.string.inst_res_need_confirm));
                try {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(confirm);
                } catch (Throwable ignored) { android.util.Log.d("StormMain", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
                return;
            }
            boolean ok = intent.getBooleanExtra("ok", false);
            String msg = intent.getStringExtra("message");
            setBusy(false, msg != null ? msg : getString(ok ? R.string.common_done : R.string.common_error));

            if (intent.getBooleanExtra(InstallResultReceiver.EXTRA_DOWNGRADE, false)) {
                String pkg = intent.getStringExtra("pkg");
                String ver = intent.getStringExtra("ver");
                String installedVer = intent.getStringExtra(InstallResultReceiver.EXTRA_INSTALLED_VER);
                showDowngradeDialog(pkg, installedVer, ver, msg);
                return;
            }
            if (intent.getBooleanExtra("signatureConflict", false)) {
                String pkg = intent.getStringExtra("pkg");
                String ver = intent.getStringExtra("ver");
                int postId = intent.getIntExtra("postId", 0);
                String mod = intent.getStringExtra("mod");
                String url = intent.getStringExtra("url");
                String cachePath = intent.getStringExtra("cachePath");
                showSignatureConflictDialog(pkg, ver, postId, mod, url, cachePath);
                return;
            }
            if (msg != null) Toast.makeText(MainActivity.this, msg, Toast.LENGTH_LONG).show();
            reloadCatalogFromCache();
        }
    };

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(StormHyperVelvetTheme.wrapLocaleContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_ALL);
            userSelectedTab = savedInstanceState.getBoolean(STATE_USER_TAB, false);
            searchQuery = savedInstanceState.getString(STATE_QUERY, "");
        }
        loadHvTheme();
        reducedMotionCached = StormHyperVelvetTheme.isReducedMotion(this);
        fallbackIcon = getDrawable(R.mipmap.ic_launcher);
        buildUi();
        ACTIVE_MAIN_REF = new java.lang.ref.WeakReference<>(this);
        if (APP_INSTALL_BUSY.get()) {
            setBusy(true, APP_INSTALL_STATUS.isEmpty() ? null : APP_INSTALL_STATUS);
        }
        registerReceiver(uiReceiver, new IntentFilter(InstallResultReceiver.ACTION_UI_EVENT), Context.RECEIVER_NOT_EXPORTED);

        setStatus(getString(R.string.main_status_loading_catalog));
        loadInitialCatalogAsync();
        refreshCatalogOnline();
        checkFirmwareBannerSilently();
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            try { requestPermissions(new String[] { Manifest.permission.POST_NOTIFICATIONS }, 1001); } catch (Throwable ignored) { android.util.Log.d("StormMain", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        UpdateStore.scheduleJobs(this);
        TgProxyService.ensureSynced(this);
        ACTION_EXECUTOR.execute(() -> ApkInstaller.cleanupStaleDownloads(getApplicationContext()));
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!EcosystemProfileStore.load(this).signature().equals(hvAppliedSig)) {
            recreate();
            return;
        }
        updateFirmwareBannerUi();
    }

    private void checkFirmwareBannerSilently() {
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            FirmwareOtaManager.checkSilently(appCtx, false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                updateFirmwareBannerUi();
            });
        });
    }

    private void updateFirmwareBannerUi() {
        if (btnFirmwareOta == null) return;
        if (FirmwareOtaManager.hasPendingFirmwareUpdate(this)) {
            FirmwareOtaManager.FirmwareManifest fm = FirmwareOtaManager.getCachedManifest(this);
            String ver = fm != null ? fm.version : "";
            btnFirmwareOta.setText(getString(R.string.main_fw_banner, ver));
            btnFirmwareOta.setVisibility(View.VISIBLE);
        } else {
            btnFirmwareOta.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, activeTab);
        outState.putBoolean(STATE_USER_TAB, userSelectedTab);
        outState.putString(STATE_QUERY, searchQuery);
    }

    @Override
    public void onBackPressed() {
        if (!searchQuery.isEmpty()) {
            searchQuery = "";
            applyFilter(null);
            Toast.makeText(this, R.string.main_toast_search_reset, Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (ACTIVE_MAIN_REF != null && ACTIVE_MAIN_REF.get() == this) {
            ACTIVE_MAIN_REF = null;
        }
        try {
            unregisterReceiver(uiReceiver);
        } catch (Exception ignored) { android.util.Log.d("StormMain", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        mainHandler.removeCallbacksAndMessages(null);
        catalogExecutor.shutdownNow();
        // ACTION_EXECUTOR is app-scoped so recreate() never aborts an active APK install
        iconExecutor.shutdownNow();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setPadding(dp(48), dp(26), dp(48), dp(24));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = new TextView(this);
        title.setText(getString(R.string.app_name) + " 1.0.27");
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginEnd(dp(12));
        header.addView(title, tlp);

        btnQuickSettings = makeJewelButton(getString(R.string.main_btn_settings), hvAccent.btnTop, hvAccent.btnBot);
        btnQuickSettings.setOnClickListener(v -> startActivity(new Intent(this, QuickSettingsActivity.class)));
        header.addView(btnQuickSettings, marginEnd(dp(8)));

        btnUpdateAll = makeButton(getString(R.string.main_btn_update_all));
        btnUpdateAll.setOnClickListener(v -> updateAll());
        header.addView(btnUpdateAll, marginEnd(dp(8)));

        btnSearch = makeButton(getString(R.string.main_btn_search));
        btnSearch.setOnClickListener(v -> showSearchDialog());
        header.addView(btnSearch, marginEnd(dp(8)));

        btnRefresh = makeButton(getString(R.string.main_btn_refresh));
        btnRefresh.setOnClickListener(v -> refreshCatalogOnline());
        header.addView(btnRefresh);

        root.addView(header);

        btnFirmwareOta = makeJewelButton("", StormHyperVelvetTheme.SEM_EMERALD_TOP, StormHyperVelvetTheme.SEM_EMERALD_BOT);
        btnFirmwareOta.setVisibility(View.GONE);
        btnFirmwareOta.setOnClickListener(v -> startActivity(new Intent(this, FirmwareUpdateActivity.class)));
        LinearLayout.LayoutParams fwLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fwLp.topMargin = dp(10);
        root.addView(btnFirmwareOta, fwLp);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tabRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabRowLp.topMargin = dp(12);
        tabRowLp.bottomMargin = dp(8);

        btnTabUpdates = makeTabButton(getString(R.string.main_tab_updates), TAB_UPDATES);
        btnTabAll = makeTabButton(getString(R.string.main_tab_all), TAB_ALL);
        btnTabVideo = makeTabButton(getString(R.string.main_tab_video), TAB_VIDEO);
        btnTabSystem = makeTabButton(getString(R.string.main_tab_system), TAB_SYSTEM);
        btnTabTv = makeTabButton(getString(R.string.main_tab_tv), TAB_TV);

        tabs.addView(btnTabUpdates, marginEnd(dp(8)));
        tabs.addView(btnTabAll, marginEnd(dp(8)));
        tabs.addView(btnTabVideo, marginEnd(dp(8)));
        tabs.addView(btnTabSystem, marginEnd(dp(8)));
        tabs.addView(btnTabTv);
        root.addView(tabs, tabRowLp);

        statusText = new TextView(this);
        statusText.setTextColor(TEXT_SECONDARY);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusText.setSingleLine(true);
        statusText.setEllipsize(TextUtils.TruncateAt.END);
        statusText.setPadding(dp(4), 0, dp(4), dp(10));
        root.addView(statusText);

        listView = new ListView(this);
        listView.setDivider(new ColorDrawable(Color.TRANSPARENT));
        listView.setDividerHeight(dp(8));
        listView.setSelector(StormHyperVelvetTheme.makeListSelectorDrawable(this, hvPalette, hvAccent, 8));
        listView.setDrawSelectorOnTop(true);
        listView.setItemsCanFocus(false);
        adapter = new AppAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos >= 0 && pos < shownEntries.size()) {
                onEntrySelected(shownEntries.get(pos));
            }
        });
        emptyView = new TextView(this);
        emptyView.setTextColor(TEXT_SECONDARY);
        emptyView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        emptyView.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        emptyView.setGravity(Gravity.CENTER);
        emptyView.setPadding(dp(28), dp(28), dp(28), dp(28));
        emptyView.setBackground(StormHyperVelvetTheme.makeFacetCardStatic(this, hvPalette, 8));
        emptyView.setVisibility(View.GONE);
        LinearLayout.LayoutParams evLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        evLp.topMargin = dp(8);
        root.addView(emptyView, evLp);
        root.addView(listView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
        updateTabVisuals();
        focusActiveTab();
    }

    private Button makeButton(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(TEXT_PRIMARY);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setMinimumHeight(dp(40));
        b.setMinHeight(dp(40));
        b.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, hvPalette, hvAccent, 6));
        b.setFocusable(true);
        return b;
    }

    private Button makeJewelButton(String text, int topColor, int botColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        b.setAllCaps(false);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setMinimumHeight(dp(40));
        b.setMinHeight(dp(40));
        b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(this, hvPalette, topColor, botColor, 6));
        b.setFocusable(true);
        return b;
    }

    private Button makeTabButton(String text, final int tabId) {
        Button b = makeButton(text);
        b.setOnClickListener(v -> {
            userSelectedTab = true;
            activeTab = tabId;
            updateTabVisuals();
            applyFilter(null);
        });
        return b;
    }

    private void updateTabVisuals() {
        btnTabUpdates.setSelected(activeTab == TAB_UPDATES);
        btnTabAll.setSelected(activeTab == TAB_ALL);
        btnTabVideo.setSelected(activeTab == TAB_VIDEO);
        btnTabSystem.setSelected(activeTab == TAB_SYSTEM);
        btnTabTv.setSelected(activeTab == TAB_TV);
    }

    private void focusActiveTab() {
        Button target = btnTabAll;
        if (activeTab == TAB_UPDATES) target = btnTabUpdates;
        else if (activeTab == TAB_VIDEO) target = btnTabVideo;
        else if (activeTab == TAB_SYSTEM) target = btnTabSystem;
        else if (activeTab == TAB_TV) target = btnTabTv;
        View cur = getCurrentFocus();
        if (cur == null || cur == listView) {
            target.requestFocus();
        }
    }

    private AlertDialog.Builder darkDialog() {
        return new AlertDialog.Builder(this, StormHyperVelvetTheme.getDialogThemeRes(hvPalette));
    }

    private LinearLayout.LayoutParams marginEnd(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(px);
        return lp;
    }

    private int dp(int v) {
        return StormHyperVelvetTheme.dp(this, v);
    }

    private void setStatus(String msg) {
        APP_INSTALL_STATUS = (msg != null) ? msg : "";
        MainActivity target = (ACTIVE_MAIN_REF != null) ? ACTIVE_MAIN_REF.get() : this;
        if (target == null) return;
        target.runOnUiThread(() -> {
            if (target.isFinishing() || target.isDestroyed()) return;
            if (target.statusText != null) target.statusText.setText(APP_INSTALL_STATUS);
            if (APP_INSTALL_BUSY.get()) {
                target.mainHandler.removeCallbacks(target.busyWatchdogRunnable);
                target.mainHandler.postDelayed(target.busyWatchdogRunnable, BUSY_WATCHDOG_MS);
            }
        });
    }

    private void setBusy(boolean busy, String msg) {
        APP_INSTALL_BUSY.set(busy);
        if (msg != null) APP_INSTALL_STATUS = msg;
        MainActivity target = (ACTIVE_MAIN_REF != null) ? ACTIVE_MAIN_REF.get() : this;
        if (target == null) return;
        target.runOnUiThread(() -> {
            if (target.isFinishing() || target.isDestroyed()) return;
            target.mainHandler.removeCallbacks(target.busyWatchdogRunnable);
            if (busy) {
                target.mainHandler.postDelayed(target.busyWatchdogRunnable, BUSY_WATCHDOG_MS);
            }
            if (target.btnRefresh != null) target.btnRefresh.setAlpha(busy ? 0.55f : 1.0f);
            if (target.btnUpdateAll != null) target.btnUpdateAll.setAlpha(busy ? 0.55f : 1.0f);
            if (msg != null && target.statusText != null) target.statusText.setText(msg);
        });
    }

    private void preloadInstalledIcons(List<Model.AppEntry> entries) {
        final PackageManager pm = getPackageManager();
        for (Model.AppEntry e : entries) {
            if (!e.isInstalled) continue;
            final String pkg = !e.resolvedPackage.isEmpty() ? e.resolvedPackage : e.hintPackage;
            if (pkg.isEmpty() || iconCache.get(pkg) != null) continue;
            iconExecutor.execute(() -> {
                try {
                    Drawable icon = pm.getApplicationIcon(pkg);
                    if (icon != null) {
                        iconCache.put(pkg, icon);
                        mainHandler.removeCallbacks(notifyAdapterRunnable);
                        mainHandler.postDelayed(notifyAdapterRunnable, 80L);
                    }
                } catch (Throwable ignored) { android.util.Log.d("StormMain", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            });
        }
    }

    private void loadInitialCatalogAsync() {
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            String cached = CatalogParser.readCachedJson(appCtx);
            if (cached != null) {
                parseAndDisplayOnCatalogThread(appCtx, cached, getString(R.string.main_status_cached_syncing));
            } else {
                String seed = CatalogParser.readBundledSeedJson(appCtx);
                if (seed != null) {
                    parseAndDisplayOnCatalogThread(appCtx, seed, getString(R.string.main_status_seed_syncing));
                }
            }
        });
    }

    private void refreshCatalogOnline() {
        if (isBusy.get()) {
            Toast.makeText(this, R.string.main_toast_wait_op, Toast.LENGTH_SHORT).show();
            return;
        }
        setStatus(allEntries.isEmpty()
                ? getString(R.string.main_status_loading_catalog)
                : getString(R.string.main_status_syncing_count, allEntries.size()));
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            try {
                String raw = CatalogParser.fetchAndCacheRawJson(appCtx);
                parseAndDisplayOnCatalogThread(appCtx, raw, null);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String msg = e.getMessage() != null ? e.getMessage() : "";
                    statusText.setText(allEntries.isEmpty()
                            ? getString(R.string.main_status_offline_empty, msg)
                            : getString(R.string.main_status_offline_cached, allEntries.size(), msg));
                });
            }
        });
    }

    private void reloadCatalogFromCache() {
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            String cached = CatalogParser.readCachedJson(appCtx);
            if (cached == null) cached = CatalogParser.readBundledSeedJson(appCtx);
            if (cached != null) {
                parseAndDisplayOnCatalogThread(appCtx, cached, null);
            }
        });
    }

    private void parseAndDisplayOnCatalogThread(Context appCtx, String rawJson, String overrideStatus) {
        try {
            List<Model.AppEntry> parsed = CatalogParser.parseCatalog(appCtx, rawJson);
            preloadInstalledIcons(parsed);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                allEntries.clear();
                allEntries.addAll(parsed);
                if (!userSelectedTab) {
                    int upd = 0;
                    for (Model.AppEntry e : allEntries) {
                        if (e.hasUpdate) upd++;
                    }
                    int newTab = (upd > 0) ? TAB_UPDATES : TAB_ALL;
                    boolean tabChanged = (newTab != activeTab);
                    activeTab = newTab;
                    updateTabVisuals();
                    if (tabChanged) {
                        focusActiveTab();
                    }
                }
                applyFilter(overrideStatus);
            });
        } catch (Exception e) {
            setStatus(getString(R.string.main_status_parse_error, e.getMessage() != null ? e.getMessage() : ""));
        }
    }

    private void applyFilter(String overrideStatus) {
        shownEntries.clear();
        int updatesCount = 0;
        int installedCount = 0;
        int videoCount = 0;
        int systemCount = 0;
        int tvCount = 0;
        String q = searchQuery.toLowerCase(Locale.ROOT).trim();

        for (Model.AppEntry e : allEntries) {
            if (e.isInstalled) installedCount++;
            if (e.hasUpdate) updatesCount++;
            if (e.categories.contains(1)) videoCount++;
            if (e.categories.contains(5)) systemCount++;
            if (e.categories.contains(4)) tvCount++;

            if (!q.isEmpty()) {
                String hay = (e.title + " " + e.slug + " " + e.resolvedPackage + " " + e.hintPackage).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }

            boolean matchTab = false;
            if (activeTab == TAB_UPDATES) matchTab = e.isInstalled;
            else if (activeTab == TAB_ALL) matchTab = true;
            else if (activeTab == TAB_VIDEO) matchTab = e.categories.contains(1);
            else if (activeTab == TAB_SYSTEM) matchTab = e.categories.contains(5);
            else if (activeTab == TAB_TV) matchTab = e.categories.contains(4);

            if (matchTab) shownEntries.add(e);
        }

        btnTabUpdates.setText(getString(R.string.main_tab_updates_count, updatesCount));
        btnTabUpdates.setTextColor(updatesCount > 0 ? WARNING : TEXT_PRIMARY);
        btnTabAll.setText(getString(R.string.main_tab_all_count, allEntries.size()));
        btnTabVideo.setText(getString(R.string.main_tab_video_count, videoCount));
        btnTabSystem.setText(getString(R.string.main_tab_system_count, systemCount));
        btnTabTv.setText(getString(R.string.main_tab_tv_count, tvCount));

        if (updatesCount > 0) {
            btnUpdateAll.setText(getString(R.string.main_btn_update_all_count, updatesCount));
            btnUpdateAll.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
            btnUpdateAll.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(
                    this, hvPalette, StormHyperVelvetTheme.SEM_AMBER_TOP, StormHyperVelvetTheme.SEM_AMBER_BOT, 8));
            btnUpdateAll.setEnabled(true);
            btnUpdateAll.setAlpha(1.0f);
        } else {
            btnUpdateAll.setText(R.string.main_btn_update_all);
            btnUpdateAll.setTextColor(TEXT_SECONDARY);
            btnUpdateAll.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, hvPalette, hvAccent, 6));
            btnUpdateAll.setEnabled(false);
            btnUpdateAll.setAlpha(0.75f);
        }

        shownEntries.sort((a, b) -> {
            int upd = Boolean.compare(b.hasUpdate, a.hasUpdate);
            if (upd != 0) return upd;
            int inst = Boolean.compare(b.isInstalled, a.isInstalled);
            if (inst != 0) return inst;
            return b.modified.compareTo(a.modified);
        });

        adapter.notifyDataSetChanged();
        if (emptyView != null) {
            if (shownEntries.isEmpty() && !allEntries.isEmpty()) {
                if (!searchQuery.isEmpty()) {
                    emptyView.setText(getString(R.string.main_empty_search, searchQuery));
                } else if (activeTab == TAB_UPDATES) {
                    emptyView.setText(R.string.main_empty_updates);
                } else {
                    emptyView.setText(R.string.main_empty_generic);
                }
                emptyView.setVisibility(View.VISIBLE);
                listView.setVisibility(View.GONE);
            } else {
                emptyView.setVisibility(View.GONE);
                listView.setVisibility(View.VISIBLE);
            }
        }
        if (q.isEmpty()) {
            int fwAdd = FirmwareOtaManager.hasPendingFirmwareUpdate(this) ? 1 : 0;
            UpdateStore.publish(this, updatesCount + fwAdd, installedCount);
        }
        if (overrideStatus != null) {
            statusText.setText(overrideStatus);
        } else {
            String qSuffix = q.isEmpty() ? "" : getString(R.string.main_status_search_suffix, searchQuery);
            statusText.setText(getString(R.string.main_status_summary,
                    allEntries.size(), installedCount, updatesCount, qSuffix));
        }
    }

    private void showSearchDialog() {
        final EditText input = new EditText(this);
        input.setText(searchQuery);
        input.setHint(R.string.main_search_hint);
        input.setTextColor(TEXT_PRIMARY);
        input.setHintTextColor(TEXT_SECONDARY);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        LinearLayout box = new LinearLayout(this);
        box.setPadding(dp(24), dp(12), dp(24), dp(4));
        box.addView(input, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        final AlertDialog dlg = darkDialog()
                .setTitle(R.string.main_search_title)
                .setView(box)
                .setPositiveButton(R.string.main_search_find, (d, w) -> applySearchQuery(input.getText().toString()))
                .setNegativeButton(R.string.main_search_reset, (d, w) -> {
                    searchQuery = "";
                    applyFilter(null);
                })
                .create();

        input.setOnEditorActionListener((v, actionId, event) -> {
            // Do NOT intercept KEYCODE_DPAD_CENTER here: pressing OK on EditText must open the on-screen keyboard.
            boolean isEnter = event != null && event.getAction() == KeyEvent.ACTION_DOWN
                    && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER || event.getKeyCode() == KeyEvent.KEYCODE_NUMPAD_ENTER);
            if (actionId == EditorInfo.IME_ACTION_SEARCH || actionId == EditorInfo.IME_ACTION_DONE || isEnter) {
                applySearchQuery(input.getText().toString());
                dlg.dismiss();
                return true;
            }
            return false;
        });
        dlg.show();
    }

    private void applySearchQuery(String query) {
        searchQuery = query != null ? query.trim() : "";
        userSelectedTab = true;
        if (!searchQuery.isEmpty()) activeTab = TAB_ALL;
        updateTabVisuals();
        applyFilter(null);
    }

    private void onEntrySelected(Model.AppEntry entry) {
        if (entry.isStormManaged) {
            Toast.makeText(this,
                    getString(R.string.main_toast_storm_managed, entry.title),
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (isBusy.get()) {
            Toast.makeText(this, R.string.main_toast_wait_install, Toast.LENGTH_SHORT).show();
            return;
        }
        if (entry.variants.isEmpty()) {
            final android.content.Context appCtx = getApplicationContext();
            setBusy(true, appCtx.getString(R.string.main_status_fetching_links, entry.title));
            ACTION_EXECUTOR.execute(() -> {
                try {
                    List<Model.ApkVariant> fetched = CatalogParser.fetchVariantsForEntry(entry);
                    setBusy(false, null);
                    MainActivity cur = (ACTIVE_MAIN_REF != null) ? ACTIVE_MAIN_REF.get() : this;
                    if (cur == null) return;
                    cur.runOnUiThread(() -> {
                        if (cur.isFinishing() || cur.isDestroyed()) return;
                        if (fetched.isEmpty()) {
                            cur.applyFilter(null);
                            cur.darkDialog()
                                    .setTitle(entry.title)
                                    .setMessage(cur.getString(R.string.main_dlg_no_apk, entry.postUrl))
                                    .setPositiveButton(R.string.common_ok, null)
                                    .show();
                        } else {
                            entry.variants = fetched;
                            entry.bestVariant = CatalogParser.pickBestVariant(fetched);
                            entry.hasUpdate = CatalogParser.checkHasUpdate(entry);
                            cur.applyFilter(null);
                            cur.showVariantDialog(entry);
                        }
                    });
                } catch (Exception ex) {
                    setBusy(false, appCtx.getString(R.string.main_status_links_failed,
                            ex.getMessage() != null ? ex.getMessage() : ""));
                }
            });
            return;
        }
        showVariantDialog(entry);
    }

    private void showVariantDialog(Model.AppEntry entry) {
        if (entry.variants.size() == 1) {
            confirmAndInstall(entry, entry.variants.get(0));
            return;
        }
        String[] labels = new String[entry.variants.size()];
        for (int i = 0; i < entry.variants.size(); i++) {
            Model.ApkVariant v = entry.variants.get(i);
            labels[i] = (v == entry.bestVariant ? getString(R.string.main_variant_recommended_prefix) : "") + v.label;
        }
        darkDialog()
                .setTitle(getString(R.string.main_dlg_pick_apk_title, entry.title))
                .setItems(labels, (d, idx) -> confirmAndInstall(entry, entry.variants.get(idx)))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void confirmAndInstall(Model.AppEntry entry, Model.ApkVariant variant) {
        String action = getString(entry.isInstalled ? R.string.main_action_reinstall : R.string.main_action_install);
        String pkg = entry.resolvedPackage.isEmpty() ? entry.hintPackage : entry.resolvedPackage;
        String info = getString(R.string.main_dlg_confirm_info, pkg, variant.label)
                + (entry.isInstalled ? getString(R.string.main_dlg_confirm_installed, entry.installedVersionName) : "");
        darkDialog()
                .setTitle(action + ": " + entry.title)
                .setMessage(info)
                .setPositiveButton(action, (d, w) -> startInstall(entry, variant))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void showDowngradeDialog(String pkg, String installedVer, String siteVer, String fallbackMsg) {
        if (isFinishing() || isDestroyed()) return;
        String detail;
        if (installedVer != null && !installedVer.isEmpty() && siteVer != null && !siteVer.isEmpty()) {
            detail = getString(R.string.main_dlg_downgrade_detail,
                    installedVer, pkg != null ? pkg : "", siteVer);
        } else {
            detail = fallbackMsg != null ? fallbackMsg : getString(R.string.main_dlg_downgrade_fallback);
        }
        darkDialog()
                .setTitle(R.string.main_dlg_downgrade_title)
                .setMessage(detail)
                .setPositiveButton(R.string.common_ok, null)
                .show();
    }

    private void showSignatureConflictDialog(
            final String pkg,
            final String ver,
            final int postId,
            final String mod,
            final String url,
            final String cachePath) {
        if (isFinishing() || isDestroyed()) {
            deleteFileQuietly(cachePath);
            return;
        }
        darkDialog()
                .setTitle(R.string.main_dlg_sig_title)
                .setMessage(getString(R.string.main_dlg_sig_msg, pkg, ver))
                .setPositiveButton(R.string.main_dlg_sig_replace, (d, w) -> {
                    final android.content.Context appCtx = getApplicationContext();
                    setBusy(true, getString(R.string.main_status_replacing, pkg));
                    ACTION_EXECUTOR.execute(() -> {
                        try {
                            ApkInstaller.uninstallAndInstallCached(
                                    appCtx, cachePath, postId, pkg, mod, ver, url, this::setStatus);
                        } catch (Throwable e) {
                            String errMsg = e.getMessage() != null ? e.getMessage() : "";
                            setBusy(false, appCtx.getString(R.string.main_status_replace_error, errMsg));
                            runOnUiThread(() -> {
                                if (!isFinishing() && !isDestroyed()) {
                                    Toast.makeText(
                                            appCtx,
                                            appCtx.getString(R.string.main_status_replace_error, errMsg),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                        }
                    });
                })
                .setNegativeButton(R.string.common_cancel, (d, w) -> deleteFileQuietly(cachePath))
                .setOnCancelListener(d -> deleteFileQuietly(cachePath))
                .show();
    }

    private static void deleteFileQuietly(String path) {
        if (path == null || path.isEmpty()) return;
        try {
            new java.io.File(path).delete();
        } catch (Throwable ignored) { android.util.Log.d("StormMain", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
    }

    private void startInstall(Model.AppEntry entry, Model.ApkVariant variant) {
        final android.content.Context appCtx = getApplicationContext();
        final String errPrefix = appCtx.getString(R.string.main_status_error_prefix, "");
        setBusy(true, appCtx.getString(R.string.main_status_preparing_install, entry.title));
        ACTION_EXECUTOR.execute(() -> {
            try {
                ApkInstaller.downloadAndInstall(appCtx, entry, variant, this::setStatus);
            } catch (Throwable e) {
                String errMsg = e.getMessage() != null ? e.getMessage() : "";
                String fullErr = appCtx.getString(R.string.main_status_error_prefix, errMsg);
                setBusy(false, fullErr);
                MainActivity cur = (ACTIVE_MAIN_REF != null) ? ACTIVE_MAIN_REF.get() : null;
                if (cur != null) {
                    cur.runOnUiThread(() -> {
                        if (!cur.isFinishing() && !cur.isDestroyed()) {
                            Toast.makeText(appCtx, fullErr, Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        });
    }

    private void updateAll() {
        if (APP_INSTALL_BUSY.get()) {
            Toast.makeText(this, R.string.main_toast_wait_install, Toast.LENGTH_SHORT).show();
            return;
        }
        List<Model.AppEntry> toUpdate = new ArrayList<>();
        for (Model.AppEntry e : allEntries) {
            if (e.hasUpdate && e.bestVariant != null && !e.isStormManaged) toUpdate.add(e);
        }
        if (toUpdate.isEmpty()) {
            Toast.makeText(this, R.string.main_toast_all_current, Toast.LENGTH_SHORT).show();
            return;
        }
        final android.content.Context appCtx = getApplicationContext();
        final int total = toUpdate.size();
        setBusy(true, appCtx.getString(R.string.main_status_batch_start, total));
        ACTION_EXECUTOR.execute(() -> {
            int okCount = 0;
            for (int i = 0; i < total; i++) {
                Model.AppEntry item = toUpdate.get(i);
                final int idx = i + 1;
                try {
                    boolean ok = ApkInstaller.downloadAndInstallAndWait(appCtx, item, item.bestVariant,
                            msg -> setStatus("[" + idx + "/" + total + "] " + msg));
                    if (ok) okCount++;
                } catch (Exception ex) {
                    setStatus(appCtx.getString(R.string.main_status_batch_skip,
                            item.title, ex.getMessage() != null ? ex.getMessage() : ""));
                }
            }
            final int finalOk = okCount;
            setBusy(false, appCtx.getString(R.string.main_status_batch_done, finalOk, total));
            MainActivity cur = (ACTIVE_MAIN_REF != null) ? ACTIVE_MAIN_REF.get() : null;
            if (cur != null) {
                cur.runOnUiThread(() -> {
                    if (cur.isFinishing() || cur.isDestroyed()) return;
                    Toast.makeText(appCtx,
                            appCtx.getString(R.string.main_toast_batch_done, finalOk, total),
                            Toast.LENGTH_LONG).show();
                    cur.reloadCatalogFromCache();
                });
            }
        });
    }

    private Drawable makeCardBackground() {
        return StormHyperVelvetTheme.makeFacetCardStatic(this, hvPalette, 8);
    }

    private GradientDrawable makePillBackground(int strokeColor) {
        GradientDrawable cached = pillDrawableCache.get(strokeColor);
        if (cached != null) {
            Drawable.ConstantState cs = cached.getConstantState();
            if (cs != null) {
                Drawable clone = cs.newDrawable(getResources()).mutate();
                if (clone instanceof GradientDrawable) return (GradientDrawable) clone;
            }
            return StormHyperVelvetTheme.makePillDrawable(this, hvPalette, strokeColor, 6);
        }
        GradientDrawable created = StormHyperVelvetTheme.makePillDrawable(this, hvPalette, strokeColor, 6);
        pillDrawableCache.put(strokeColor, created);
        Drawable.ConstantState cs = created.getConstantState();
        if (cs != null) {
            Drawable clone = cs.newDrawable(getResources()).mutate();
            if (clone instanceof GradientDrawable) return (GradientDrawable) clone;
        }
        return created;
    }

    private class AppAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shownEntries.size();
        }

        @Override
        public Object getItem(int position) {
            return shownEntries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return shownEntries.get(position).postId;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            LinearLayout row;
            ImageView ivIcon;
            TextView tvTitle, tvSub, tvBadge;
            if (convertView == null) {
                row = new LinearLayout(MainActivity.this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setBackground(makeCardBackground());
                row.setPadding(dp(16), dp(12), dp(18), dp(12));

                ivIcon = new ImageView(MainActivity.this);
                ivIcon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(40), dp(40));
                ilp.gravity = Gravity.CENTER_VERTICAL;
                ilp.setMarginEnd(dp(14));
                row.addView(ivIcon, ilp);

                LinearLayout left = new LinearLayout(MainActivity.this);
                left.setOrientation(LinearLayout.VERTICAL);

                tvTitle = new TextView(MainActivity.this);
                tvTitle.setTextColor(TEXT_PRIMARY);
                tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                tvTitle.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
                tvTitle.setSingleLine(true);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                left.addView(tvTitle);

                tvSub = new TextView(MainActivity.this);
                tvSub.setTextColor(TEXT_SECONDARY);
                tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tvSub.setSingleLine(true);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                tvSub.setPadding(0, dp(2), 0, 0);
                left.addView(tvSub);

                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                llp.setMarginEnd(dp(12));
                row.addView(left, llp);

                tvBadge = new TextView(MainActivity.this);
                tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
                tvBadge.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
                tvBadge.setSingleLine(true);
                tvBadge.setEllipsize(TextUtils.TruncateAt.END);
                tvBadge.setMaxWidth(dp(300));
                tvBadge.setPadding(dp(12), dp(6), dp(12), dp(6));
                row.addView(tvBadge);

                row.setTag(new View[] { ivIcon, tvTitle, tvSub, tvBadge });
            } else {
                row = (LinearLayout) convertView;
                View[] refs = (View[]) row.getTag();
                ivIcon = (ImageView) refs[0];
                tvTitle = (TextView) refs[1];
                tvSub = (TextView) refs[2];
                tvBadge = (TextView) refs[3];
            }

            Model.AppEntry e = shownEntries.get(position);
            tvTitle.setText(e.title);

            String pkgShow = !e.resolvedPackage.isEmpty() ? e.resolvedPackage : e.hintPackage;
            Drawable cachedIcon = (!pkgShow.isEmpty() && e.isInstalled) ? iconCache.get(pkgShow) : null;
            if (cachedIcon != null) {
                ivIcon.setImageDrawable(cachedIcon);
                ivIcon.setAlpha(1.0f);
            } else {
                ivIcon.setImageDrawable(fallbackIcon);
                ivIcon.setAlpha(e.isInstalled ? 0.85f : 0.45f);
            }

            String remoteVer = e.bestVariant != null ? e.bestVariant.version : "";
            String sizeStr = e.bestVariant != null && !e.bestVariant.sizeLabel.isEmpty() ? (" | " + e.bestVariant.sizeLabel) : "";
            String dateStr = e.modified.length() >= 10 ? (" | " + e.modified.substring(0, 10)) : "";
            String verShow = CatalogParser.cleanVer(remoteVer);
            String leftVer = verShow.isEmpty()
                    ? getString(e.variants.isEmpty() ? R.string.main_row_site_page : R.string.main_row_site_apk)
                    : getString(R.string.main_row_site_ver, verShow);
            tvSub.setText(leftVer + sizeStr + dateStr
                    + (pkgShow.isEmpty() ? "" : (" | " + pkgShow))
                    + (e.variants.size() > 1 ? getString(R.string.main_row_variants, e.variants.size()) : ""));

            int badgeColor;
            if (e.isStormManaged) {
                tvBadge.setText(getString(R.string.main_badge_storm, e.installedVersionName));
                badgeColor = ACCENT;
            } else if (e.hasUpdate) {
                tvBadge.setText(getString(R.string.main_badge_update, e.installedVersionName, verShow));
                badgeColor = WARNING;
            } else if (e.isInstalled) {
                tvBadge.setText(getString(R.string.main_badge_installed, e.installedVersionName));
                badgeColor = SUCCESS;
            } else if (e.variants.isEmpty()) {
                tvBadge.setText(R.string.main_badge_open);
                badgeColor = TEXT_SECONDARY;
            } else {
                tvBadge.setText(R.string.main_badge_install);
                badgeColor = ACCENT;
            }
            tvBadge.setTextColor(badgeColor);
            tvBadge.setBackground(makePillBackground(badgeColor));
            return row;
        }
    }
}
