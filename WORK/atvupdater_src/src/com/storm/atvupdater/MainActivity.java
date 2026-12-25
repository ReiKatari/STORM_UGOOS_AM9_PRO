package com.storm.atvupdater;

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

public class MainActivity extends Activity {
    private static final int TAB_UPDATES = 0;
    private static final int TAB_ALL = 1;
    private static final int TAB_VIDEO = 2;
    private static final int TAB_SYSTEM = 3;
    private static final int TAB_TV = 4;

    private static final long BUSY_WATCHDOG_MS = 210000L; // > 180s batch install latch

    private static final int BG_DARK = Color.parseColor("#0B1220");
    private static final int SURFACE = Color.parseColor("#131C31");
    private static final int ACCENT = Color.parseColor("#38BDF8");
    private static final int TEXT_PRIMARY = Color.parseColor("#F1F5F9");
    private static final int TEXT_SECONDARY = Color.parseColor("#94A3B8");
    private static final int SUCCESS = Color.parseColor("#22C55E");
    private static final int WARNING = Color.parseColor("#F59E0B");
    private static final int DANGER = Color.parseColor("#EF4444");

    private static final String STATE_TAB = "active_tab";
    private static final String STATE_USER_TAB = "user_selected_tab";
    private static final String STATE_QUERY = "search_query";

    private final ExecutorService catalogExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormCatalog");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService actionExecutor = Executors.newSingleThreadExecutor(r -> {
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
    private boolean isBusy = false;
    private Drawable fallbackIcon;

    private TextView statusText;
    private Button btnTabUpdates, btnTabAll, btnTabVideo, btnTabSystem, btnTabTv;
    private Button btnQuickSettings, btnRefresh, btnUpdateAll, btnSearch;
    private ListView listView;
    private AppAdapter adapter;

    private final Runnable notifyAdapterRunnable = () -> {
        if (adapter != null) adapter.notifyDataSetChanged();
    };
    private final Runnable busyWatchdogRunnable = () -> {
        if (isBusy) {
            setBusy(false, "Операция завершена по таймауту (можно повторить)");
        }
    };

    private final BroadcastReceiver uiReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            Intent confirm = intent.getParcelableExtra("confirmIntent", Intent.class);
            if (confirm != null) {
                setBusy(false, "Требуется подтверждение установки...");
                try {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(confirm);
                } catch (Throwable ignored) {
                }
                return;
            }
            boolean ok = intent.getBooleanExtra("ok", false);
            String msg = intent.getStringExtra("message");
            setBusy(false, msg != null ? msg : (ok ? "Готово" : "Ошибка"));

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
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            activeTab = savedInstanceState.getInt(STATE_TAB, TAB_ALL);
            userSelectedTab = savedInstanceState.getBoolean(STATE_USER_TAB, false);
            searchQuery = savedInstanceState.getString(STATE_QUERY, "");
        }
        fallbackIcon = getDrawable(R.drawable.ic_launcher);
        buildUi();
        registerReceiver(uiReceiver, new IntentFilter(InstallResultReceiver.ACTION_UI_EVENT), Context.RECEIVER_NOT_EXPORTED);

        setStatus("Загрузка каталога androidtvbox.ru...");
        loadInitialCatalogAsync();
        refreshCatalogOnline();
        UpdateStore.scheduleJobs(this);
        actionExecutor.execute(() -> ApkInstaller.cleanupStaleDownloads(getApplicationContext()));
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
            Toast.makeText(this, "Поиск сброшен", Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            unregisterReceiver(uiReceiver);
        } catch (Exception ignored) {
        }
        mainHandler.removeCallbacksAndMessages(null);
        catalogExecutor.shutdownNow();
        actionExecutor.shutdownNow();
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
        title.setText("STORM Обновления");
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setSingleLine(true);
        title.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.rightMargin = dp(12);
        header.addView(title, tlp);

        btnQuickSettings = makeButton("Настройки STORM");
        btnQuickSettings.setOnClickListener(v -> startActivity(new Intent(this, QuickSettingsActivity.class)));
        header.addView(btnQuickSettings, marginEnd(dp(8)));

        btnUpdateAll = makeButton("Обновить все");
        btnUpdateAll.setOnClickListener(v -> updateAll());
        header.addView(btnUpdateAll, marginEnd(dp(8)));

        btnSearch = makeButton("Поиск");
        btnSearch.setOnClickListener(v -> showSearchDialog());
        header.addView(btnSearch, marginEnd(dp(8)));

        btnRefresh = makeButton("Обновить");
        btnRefresh.setOnClickListener(v -> refreshCatalogOnline());
        header.addView(btnRefresh);

        root.addView(header);

        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams tabRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabRowLp.topMargin = dp(12);
        tabRowLp.bottomMargin = dp(8);

        btnTabUpdates = makeTabButton("Обновления", TAB_UPDATES);
        btnTabAll = makeTabButton("Все", TAB_ALL);
        btnTabVideo = makeTabButton("Кино и Видео", TAB_VIDEO);
        btnTabSystem = makeTabButton("Системные", TAB_SYSTEM);
        btnTabTv = makeTabButton("ТВ и Радио", TAB_TV);

        tabs.addView(btnTabUpdates, marginEnd(dp(8)));
        tabs.addView(btnTabAll, marginEnd(dp(8)));
        tabs.addView(btnTabVideo, marginEnd(dp(8)));
        tabs.addView(btnTabSystem, marginEnd(dp(8)));
        tabs.addView(btnTabTv);
        root.addView(tabs, tabRowLp);

        statusText = new TextView(this);
        statusText.setTextColor(TEXT_SECONDARY);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        statusText.setSingleLine(true);
        statusText.setEllipsize(TextUtils.TruncateAt.END);
        statusText.setPadding(dp(4), 0, dp(4), dp(10));
        root.addView(statusText);

        listView = new ListView(this);
        listView.setDivider(new ColorDrawable(Color.TRANSPARENT));
        listView.setDividerHeight(dp(8));
        listView.setSelector(R.drawable.list_selector);
        listView.setDrawSelectorOnTop(true);
        listView.setItemsCanFocus(false);
        adapter = new AppAdapter();
        listView.setAdapter(adapter);
        listView.setOnItemClickListener((parent, view, pos, id) -> {
            if (pos >= 0 && pos < shownEntries.size()) {
                onEntrySelected(shownEntries.get(pos));
            }
        });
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
        b.setPadding(dp(16), dp(8), dp(16), dp(8));
        b.setMinimumHeight(dp(40));
        b.setMinHeight(dp(40));
        b.setBackgroundResource(R.drawable.item_bg);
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
        target.requestFocus();
    }

    private AlertDialog.Builder darkDialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
    }

    private LinearLayout.LayoutParams marginEnd(int px) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = px;
        return lp;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            statusText.setText(msg);
            if (isBusy) {
                mainHandler.removeCallbacks(busyWatchdogRunnable);
                mainHandler.postDelayed(busyWatchdogRunnable, BUSY_WATCHDOG_MS);
            }
        });
    }

    private void setBusy(boolean busy, String msg) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            isBusy = busy;
            mainHandler.removeCallbacks(busyWatchdogRunnable);
            if (busy) {
                mainHandler.postDelayed(busyWatchdogRunnable, BUSY_WATCHDOG_MS);
            }
            btnRefresh.setAlpha(busy ? 0.55f : 1.0f);
            btnUpdateAll.setAlpha(busy ? 0.55f : 1.0f);
            if (msg != null) statusText.setText(msg);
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
                } catch (Throwable ignored) {
                }
            });
        }
    }

    private void loadInitialCatalogAsync() {
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            String cached = CatalogParser.readCachedJson(appCtx);
            if (cached != null) {
                parseAndDisplayOnCatalogThread(appCtx, cached, "Загружен кэш каталога. Синхронизация с androidtvbox.ru...");
            } else {
                String seed = CatalogParser.readBundledSeedJson(appCtx);
                if (seed != null) {
                    parseAndDisplayOnCatalogThread(appCtx, seed, "Показан встроенный каталог. Синхронизация с androidtvbox.ru...");
                }
            }
        });
    }

    private void refreshCatalogOnline() {
        if (isBusy) {
            Toast.makeText(this, "Дождитесь завершения текущей операции", Toast.LENGTH_SHORT).show();
            return;
        }
        setStatus(allEntries.isEmpty()
                ? "Загрузка каталога с androidtvbox.ru..."
                : "Синхронизация с androidtvbox.ru (в списке " + allEntries.size() + " приложений)...");
        final Context appCtx = getApplicationContext();
        catalogExecutor.execute(() -> {
            try {
                String raw = CatalogParser.fetchAndCacheRawJson(appCtx);
                parseAndDisplayOnCatalogThread(appCtx, raw, null);
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    String prefix = allEntries.isEmpty()
                            ? "Нет связи с androidtvbox.ru: "
                            : ("Показан локальный каталог (" + allEntries.size() + " шт.). Нет сети: ");
                    statusText.setText(prefix + e.getMessage());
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
            setStatus("Ошибка разбора каталога: " + e.getMessage());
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

        btnTabUpdates.setText("Обновления (" + updatesCount + ")");
        btnTabUpdates.setTextColor(updatesCount > 0 ? WARNING : TEXT_PRIMARY);
        btnTabAll.setText("Все (" + allEntries.size() + ")");
        btnTabVideo.setText("Кино и Видео (" + videoCount + ")");
        btnTabSystem.setText("Системные (" + systemCount + ")");
        btnTabTv.setText("ТВ и Радио (" + tvCount + ")");

        if (updatesCount > 0) {
            btnUpdateAll.setText("Обновить все (" + updatesCount + ")");
            btnUpdateAll.setTextColor(WARNING);
        } else {
            btnUpdateAll.setText("Обновить все");
            btnUpdateAll.setTextColor(TEXT_SECONDARY);
        }

        shownEntries.sort((a, b) -> {
            int upd = Boolean.compare(b.hasUpdate, a.hasUpdate);
            if (upd != 0) return upd;
            int inst = Boolean.compare(b.isInstalled, a.isInstalled);
            if (inst != 0) return inst;
            return b.modified.compareTo(a.modified);
        });

        adapter.notifyDataSetChanged();
        if (q.isEmpty()) {
            UpdateStore.publish(this, updatesCount, installedCount);
        }
        if (overrideStatus != null) {
            statusText.setText(overrideStatus);
        } else {
            String qSuffix = q.isEmpty() ? "" : (" | Поиск: '" + searchQuery + "' (Назад - сброс)");
            statusText.setText("Приложений: " + allEntries.size() + " | Установлено: " + installedCount
                    + " | Обновлений: " + updatesCount + qSuffix);
        }
    }

    private void showSearchDialog() {
        final EditText input = new EditText(this);
        input.setText(searchQuery);
        input.setHint("Название или пакет (пусто - сброс)");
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
                .setTitle("Поиск в каталоге androidtvbox.ru")
                .setView(box)
                .setPositiveButton("Найти", (d, w) -> applySearchQuery(input.getText().toString()))
                .setNegativeButton("Сброс", (d, w) -> {
                    searchQuery = "";
                    applyFilter(null);
                })
                .create();

        input.setOnEditorActionListener((v, actionId, event) -> {
            boolean isEnter = event != null && event.getAction() == KeyEvent.ACTION_DOWN
                    && (event.getKeyCode() == KeyEvent.KEYCODE_ENTER || event.getKeyCode() == KeyEvent.KEYCODE_DPAD_CENTER);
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
                    entry.title + " управляется прошивкой STORM и обновляется вместе с прошивкой",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (isBusy) {
            Toast.makeText(this, "Дождитесь завершения текущей установки", Toast.LENGTH_SHORT).show();
            return;
        }
        if (entry.variants.isEmpty()) {
            setBusy(true, "Загрузка ссылок APK для " + entry.title + "...");
            actionExecutor.execute(() -> {
                try {
                    List<Model.ApkVariant> fetched = CatalogParser.fetchVariantsForEntry(entry);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        setBusy(false, null);
                        if (fetched.isEmpty()) {
                            applyFilter(null);
                            darkDialog()
                                    .setTitle(entry.title)
                                    .setMessage("На странице androidtvbox.ru пока нет прямой ссылки на APK (приложение устанавливается из RuStore / Google Play).\n\nСсылка: " + entry.postUrl)
                                    .setPositiveButton("ОК", null)
                                    .show();
                        } else {
                            entry.variants = fetched;
                            entry.bestVariant = CatalogParser.pickBestVariant(fetched);
                            entry.hasUpdate = CatalogParser.checkHasUpdate(entry);
                            applyFilter(null);
                            showVariantDialog(entry);
                        }
                    });
                } catch (Exception ex) {
                    setBusy(false, "Не удалось загрузить ссылки: " + ex.getMessage());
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
            labels[i] = (v == entry.bestVariant ? "[Рекомендуется] " : "") + v.label;
        }
        darkDialog()
                .setTitle(entry.title + " - выбор APK")
                .setItems(labels, (d, idx) -> confirmAndInstall(entry, entry.variants.get(idx)))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void confirmAndInstall(Model.AppEntry entry, Model.ApkVariant variant) {
        String action = entry.isInstalled ? "Обновить / переустановить" : "Установить";
        String info = "Пакет: " + (entry.resolvedPackage.isEmpty() ? entry.hintPackage : entry.resolvedPackage)
                + "\nФайл: " + variant.label
                + (entry.isInstalled ? ("\nУстановлено сейчас: " + entry.installedVersionName) : "");
        darkDialog()
                .setTitle(action + ": " + entry.title)
                .setMessage(info)
                .setPositiveButton(action, (d, w) -> startInstall(entry, variant))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void showDowngradeDialog(String pkg, String installedVer, String siteVer, String fallbackMsg) {
        if (isFinishing() || isDestroyed()) return;
        String detail;
        if (installedVer != null && !installedVer.isEmpty() && siteVer != null && !siteVer.isEmpty()) {
            detail = "На устройстве уже установлена более новая версия (" + installedVer + ") пакета "
                    + (pkg != null ? pkg : "") + ", чем выложена на сайте (" + siteVer + ").\n\n"
                    + "Откат версии отменён, настройки приложения сохранены.";
        } else {
            detail = fallbackMsg != null ? fallbackMsg : "Установлена более новая версия приложения.";
        }
        darkDialog()
                .setTitle("Установлена более новая версия")
                .setMessage(detail)
                .setPositiveButton("ОК", null)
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
                .setTitle("Несовместимая подпись APK")
                .setMessage("Установленная версия «" + pkg + "» подписана другим ключом и не может быть обновлена поверх (целевая: " + ver + ").\n\nУдалить старую версию и установить новую? Настройки этого приложения будут сброшены.")
                .setPositiveButton("Заменить (удалить и установить)", (d, w) -> {
                    setBusy(true, "Замена " + pkg + "...");
                    actionExecutor.execute(() -> {
                        try {
                            ApkInstaller.uninstallAndInstallCached(
                                    MainActivity.this, cachePath, postId, pkg, mod, ver, url, this::setStatus);
                        } catch (Throwable e) {
                            setBusy(false, "Ошибка замены: " + e.getMessage());
                            runOnUiThread(() -> Toast.makeText(
                                    MainActivity.this, "Ошибка замены: " + e.getMessage(), Toast.LENGTH_LONG).show());
                        }
                    });
                })
                .setNegativeButton("Отмена", (d, w) -> deleteFileQuietly(cachePath))
                .setOnCancelListener(d -> deleteFileQuietly(cachePath))
                .show();
    }

    private static void deleteFileQuietly(String path) {
        if (path == null || path.isEmpty()) return;
        try {
            new java.io.File(path).delete();
        } catch (Throwable ignored) {
        }
    }

    private void startInstall(Model.AppEntry entry, Model.ApkVariant variant) {
        setBusy(true, "Подготовка установки " + entry.title + "...");
        actionExecutor.execute(() -> {
            try {
                ApkInstaller.downloadAndInstall(this, entry, variant, this::setStatus);
            } catch (Throwable e) {
                setBusy(false, "Ошибка: " + e.getMessage());
                runOnUiThread(() -> Toast.makeText(this, "Ошибка: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void updateAll() {
        if (isBusy) {
            Toast.makeText(this, "Дождитесь завершения текущей установки", Toast.LENGTH_SHORT).show();
            return;
        }
        List<Model.AppEntry> toUpdate = new ArrayList<>();
        for (Model.AppEntry e : allEntries) {
            if (e.hasUpdate && e.bestVariant != null && !e.isStormManaged) toUpdate.add(e);
        }
        if (toUpdate.isEmpty()) {
            Toast.makeText(this, "Все отслеживаемые приложения уже актуальны", Toast.LENGTH_SHORT).show();
            return;
        }
        setBusy(true, "Пакетное обновление: " + toUpdate.size() + " шт...");
        actionExecutor.execute(() -> {
            int okCount = 0;
            for (int i = 0; i < toUpdate.size(); i++) {
                Model.AppEntry item = toUpdate.get(i);
                final int idx = i + 1;
                try {
                    boolean ok = ApkInstaller.downloadAndInstallAndWait(this, item, item.bestVariant,
                            msg -> setStatus("[" + idx + "/" + toUpdate.size() + "] " + msg));
                    if (ok) okCount++;
                } catch (Exception ex) {
                    setStatus("Пропуск " + item.title + ": " + ex.getMessage());
                }
            }
            final int finalOk = okCount;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                setBusy(false, "Пакетное обновление завершено: " + finalOk + " / " + toUpdate.size());
                Toast.makeText(MainActivity.this,
                        "Обновлено: " + finalOk + " из " + toUpdate.size(), Toast.LENGTH_LONG).show();
                reloadCatalogFromCache();
            });
        });
    }

    private GradientDrawable makeCardBackground() {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(SURFACE);
        gd.setStroke(dp(1), Color.parseColor("#24344D"));
        gd.setCornerRadius(dp(10));
        return gd;
    }

    private GradientDrawable makePillBackground(int strokeColor) {
        GradientDrawable gd = new GradientDrawable();
        gd.setShape(GradientDrawable.RECTANGLE);
        gd.setColor(Color.parseColor("#18253E"));
        gd.setStroke(dp(1), strokeColor);
        gd.setCornerRadius(dp(8));
        return gd;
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
                ilp.rightMargin = dp(14);
                row.addView(ivIcon, ilp);

                LinearLayout left = new LinearLayout(MainActivity.this);
                left.setOrientation(LinearLayout.VERTICAL);

                tvTitle = new TextView(MainActivity.this);
                tvTitle.setTextColor(TEXT_PRIMARY);
                tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
                tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
                tvTitle.setSingleLine(true);
                tvTitle.setEllipsize(TextUtils.TruncateAt.END);
                left.addView(tvTitle);

                tvSub = new TextView(MainActivity.this);
                tvSub.setTextColor(TEXT_SECONDARY);
                tvSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tvSub.setSingleLine(true);
                tvSub.setEllipsize(TextUtils.TruncateAt.END);
                tvSub.setPadding(0, dp(2), 0, 0);
                left.addView(tvSub);

                LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                llp.rightMargin = dp(12);
                row.addView(left, llp);

                tvBadge = new TextView(MainActivity.this);
                tvBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
                tvBadge.setTypeface(Typeface.DEFAULT_BOLD);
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
            String leftVer = verShow.isEmpty() ? (e.variants.isEmpty() ? "Страница сайта" : "APK на сайте") : ("На сайте: " + verShow);
            tvSub.setText(leftVer + sizeStr + dateStr
                    + (pkgShow.isEmpty() ? "" : (" | " + pkgShow))
                    + (e.variants.size() > 1 ? (" | Вариантов: " + e.variants.size()) : ""));

            int badgeColor;
            if (e.isStormManaged) {
                tvBadge.setText("ПРОШИВКА STORM (" + e.installedVersionName + ")");
                badgeColor = ACCENT;
            } else if (e.hasUpdate) {
                tvBadge.setText("ОБНОВИТЬ (" + e.installedVersionName + " -> " + verShow + ")");
                badgeColor = WARNING;
            } else if (e.isInstalled) {
                tvBadge.setText("УСТАНОВЛЕНО (" + e.installedVersionName + ")");
                badgeColor = SUCCESS;
            } else if (e.variants.isEmpty()) {
                tvBadge.setText("ОТКРЫТЬ");
                badgeColor = TEXT_SECONDARY;
            } else {
                tvBadge.setText("УСТАНОВИТЬ");
                badgeColor = ACCENT;
            }
            tvBadge.setTextColor(badgeColor);
            tvBadge.setBackground(makePillBackground(badgeColor));
            return row;
        }
    }
}
