package com.storm.atvupdater;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.hardware.display.DisplayManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * STORM Quick Settings Panel for AM9 Pro: grouped TV 10-foot cards for Video/Display,
 * Network/YouTube DPI bypass, Gaming/Torrents, and System/Remote.
 */
public class QuickSettingsActivity extends Activity {
    private static final int BG_DARK = Color.parseColor("#0B1220");
    private static final int SURFACE = Color.parseColor("#131C31");
    private static final int ACCENT = Color.parseColor("#38BDF8");
    private static final int TEXT_PRIMARY = Color.parseColor("#F1F5F9");
    private static final int TEXT_SECONDARY = Color.parseColor("#94A3B8");
    private static final int SUCCESS = Color.parseColor("#22C55E");
    private static final int WARNING = Color.parseColor("#F59E0B");
    private static final int DANGER = Color.parseColor("#EF4444");

    private static final String FILE_ZAPRET_PROFILE = "zapret_profile";
    private static final String FILE_ZAPRET_STATUS = "zapret_status";
    private static final String FILE_AFR_REQ = "afr_req";
    private static final String FILE_DPI_REQ = "dpi_req";
    private static final String FILE_GAME_REQ = "game_mode_req";
    private static final String FILE_GAME_STATUS = "game_mode_status";
    private static final String FILE_TORRSERVE_REQ = "torrserve_req";

    private static final String[] DPI_KEYS = { "reset", "213", "192", "160", "280" };
    private static final String[] DPI_LABELS = {
            "240 dpi - Стандарт ТВ 100% (рекомендуется)",
            "213 dpi - Компактный TVDPI (больше места на экране)",
            "192 dpi - Уменьшенный (для мобильных приложений)",
            "160 dpi - 1:1 (максимум рабочего поля 1920x1080 dp)",
            "280 dpi - Крупный шрифт и элементы"
    };

    private static final String[] AFR_KEYS = { "0", "1", "2" };
    private static final String[] AFR_LABELS = {
            "Выкл",
            "Только частота кадров (рекомендуется)",
            "Частота кадров и разрешение"
    };

    private static final String[] ZAPRET_KEYS = { "1", "2", "3", "4", "5", "off" };
    private static final String[] ZAPRET_SHORT = {
            "Профиль 1 (Авто - Fake+Multisplit)",
            "Профиль 2 (Multisplit SNI - МТС / Билайн)",
            "Профиль 3 (Badsum - Ростелеком / Дом.ру)",
            "Профиль 4 (Fakedsplit + QUIC UDP 443)",
            "Профиль 5 (Hostfakesplit TCP)",
            "Выкл"
    };
    private static final String[] ZAPRET_LABELS = {
            "Профиль 1 (Авто - Fake+Multisplit TCP, без QUIC)",
            "Профиль 2 (Чистый Multisplit SNI - МТС / Билайн)",
            "Профиль 3 (Fake+Multidisorder badsum - Ростелеком / Дом.ру)",
            "Профиль 4 (Fakedsplit + AutoTTL + QUIC UDP 443)",
            "Профиль 5 (Hostfakesplit TCP - резерв при жёстком ТСПУ)",
            "Выкл (отключить DPI-обход)"
    };

    private final ExecutorService executor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "StormQuickSettings");
        t.setDaemon(true);
        return t;
    });
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final AtomicBoolean zapretBusy = new AtomicBoolean(false);
    private final AtomicBoolean gameBusy = new AtomicBoolean(false);
    private final AtomicBoolean afrBusy = new AtomicBoolean(false);
    private final AtomicBoolean dpiBusy = new AtomicBoolean(false);
    private final AtomicBoolean timeBusy = new AtomicBoolean(false);
    private final AtomicBoolean torrBusy = new AtomicBoolean(false);

    private TextView diagText;
    private SettingCard cardResolution, cardAfr, cardDpi, cardAiColor;
    private SettingCard cardZapret;
    private SettingCard cardGameMode, cardTorrServe;
    private SettingCard cardSyncTime, cardBtPair, cardBack;

    private static final class SettingCard {
        final LinearLayout root;
        final TextView titleView;
        final TextView valueView;

        SettingCard(LinearLayout root, TextView titleView, TextView valueView) {
            this.root = root;
            this.titleView = titleView;
            this.valueView = valueView;
        }

        void setValue(String text, int color) {
            valueView.setText(text);
            valueView.setTextColor(color);
        }
    }

    private static final class ZapretStatus {
        final String profile;
        final String state;
        final String pid;

        ZapretStatus(String profile, String state, String pid) {
            this.profile = profile;
            this.state = state;
            this.pid = pid;
        }
    }

    private static final class StateSnapshot {
        String timeSummary;
        String modeStr;
        String ipStr;
        String desiredProf;
        ZapretStatus zapretStatus;
        boolean gameOn;
        String afrEn;
        String afrMult;
        int curDpi;
        boolean torrRunning;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        refreshStateAsync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshStateAsync();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_DARK);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(28), dp(48), dp(28));

        TextView title = new TextView(this);
        title.setText("STORM - Быстрые настройки");
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        diagText = new TextView(this);
        diagText.setText("Загрузка состояния системы...");
        diagText.setTextColor(TEXT_SECONDARY);
        diagText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        diagText.setPadding(0, dp(6), 0, dp(14));
        root.addView(diagText);

        // Section 1: Video & Display
        addSectionHeader(root, "Видео и экран");
        cardResolution = addCard(root, "Разрешение и частота (Гц)", "Загрузка...", v -> openDisplaySoundSettings(null));
        cardAfr = addCard(root, "Авточастота кадров (AFR)", "Загрузка...", v -> showAfrDialog());
        cardDpi = addCard(root, "Масштаб интерфейса (DPI)", "Загрузка...", v -> showDpiDialog());
        cardAiColor = addCard(root, "ИИ-цветокоррекция (AI-Color)", "Настройка аппаратной цветокоррекции NPU",
                v -> startActivity(new Intent(this, AiColorActivity.class)));

        // Section 2: Network & YouTube
        addSectionHeader(root, "Сеть и YouTube");
        cardZapret = addCard(root, "YouTube DPI-обход (SmartTube)", "Загрузка...", v -> showZapretDialog());

        // Section 3: Games & Torrents
        addSectionHeader(root, "Игры и торренты");
        cardGameMode = addCard(root, "Игровой режим (PS1 / PS2 / Wii)", "Загрузка...", v -> toggleGameMode());
        cardTorrServe = addCard(root, "Веб-интерфейс TorrServe (:8090)", "Загрузка...", v -> openTorrServeWebUi());

        // Section 4: System & Remote
        addSectionHeader(root, "Система и пульт");
        cardSyncTime = addCard(root, "Синхронизация времени и региона", "Загрузка...", v -> syncTimeNow());
        cardBtPair = addCard(root, "Сопряжение BT-пульта UR02", "Мастер подключения Bluetooth-устройств", v -> openBtPairing());
        cardBack = addCard(root, "Назад", "Закрыть быстрые настройки", v -> finish());

        scroll.addView(root);
        setContentView(scroll);
        cardResolution.root.requestFocus();
    }

    private void addSectionHeader(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text.toUpperCase(Locale.ROOT));
        tv.setTextColor(ACCENT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(6);
        parent.addView(tv, lp);
    }

    private SettingCard addCard(LinearLayout parent, String title, String subtitle, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackgroundResource(R.drawable.item_bg);
        card.setPadding(dp(20), dp(14), dp(20), dp(14));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(click);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(Typeface.DEFAULT_BOLD);
        tvTitle.setSingleLine(true);
        tvTitle.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(tvTitle);

        TextView tvVal = new TextView(this);
        tvVal.setText(subtitle);
        tvVal.setTextColor(TEXT_SECONDARY);
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvVal.setSingleLine(true);
        tvVal.setEllipsize(TextUtils.TruncateAt.END);
        tvVal.setPadding(0, dp(3), 0, 0);
        card.addView(tvVal);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        parent.addView(card, lp);
        return new SettingCard(card, tvTitle, tvVal);
    }

    private void refreshStateAsync() {
        final Context appCtx = getApplicationContext();
        executor.execute(() -> {
            final StateSnapshot snap = collectSnapshot(appCtx);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                applySnapshot(snap);
            });
        });
    }

    private StateSnapshot collectSnapshot(Context appCtx) {
        StateSnapshot s = new StateSnapshot();
        s.timeSummary = TimeRegionSync.getStatusSummary(appCtx);
        s.modeStr = getDisplayModeString();
        s.ipStr = getLanIpAddress();
        s.desiredProf = readZapretProfile();
        s.zapretStatus = parseZapretStatus(readInternalText(FILE_ZAPRET_STATUS));
        s.gameOn = isGameModeActive();
        s.afrEn = SystemControlHal.getSysProp("persist.sys.afr_enable", "0");
        s.afrMult = SystemControlHal.getSysProp("persist.sys.afr_multiple", "1");
        s.curDpi = getResources().getDisplayMetrics().densityDpi;
        s.torrRunning = isLocalPortOpen(8090, 250);
        return s;
    }

    private void applySnapshot(StateSnapshot s) {
        String adbInfo = s.ipStr != null ? ("ADB Wi-Fi: " + s.ipStr + ":5555") : "ADB Wi-Fi: сеть не подключена";
        diagText.setText("Время: " + s.timeSummary + "  |  " + adbInfo);

        cardResolution.setValue(s.modeStr, TEXT_SECONDARY);

        if (!afrBusy.get()) {
            String afrLabel = afrModeSummary(s.afrEn, s.afrMult);
            boolean afrOn = !"0".equals(s.afrEn) && !s.afrEn.isEmpty();
            cardAfr.setValue(afrLabel, afrOn ? SUCCESS : TEXT_SECONDARY);
        }

        if (!dpiBusy.get()) {
            cardDpi.setValue(s.curDpi + " dpi (" + dpiLabelForValue(s.curDpi) + ")", TEXT_SECONDARY);
        }

        if (!zapretBusy.get()) {
            String zState = formatZapretState(s.desiredProf, s.zapretStatus);
            int zColor = TEXT_SECONDARY;
            if ("running".equals(s.zapretStatus.state) && s.desiredProf.equals(s.zapretStatus.profile)) {
                zColor = SUCCESS;
            } else if ("failed".equals(s.zapretStatus.state)) {
                zColor = DANGER;
            } else if (!"off".equals(s.desiredProf)) {
                zColor = WARNING;
            }
            cardZapret.setValue(zapretShortLabel(s.desiredProf) + " - " + zState, zColor);
        }

        if (!gameBusy.get()) {
            cardGameMode.setValue(
                    s.gameOn ? "ВКЛ - CPU/GPU max, TorrServe на паузе" : "ВЫКЛ - обычный режим",
                    s.gameOn ? WARNING : TEXT_SECONDARY);
        }

        if (!torrBusy.get()) {
            String tsUrl = "http://" + (s.ipStr != null ? s.ipStr : "127.0.0.1") + ":8090";
            String tsState = s.torrRunning ? "активен" : "остановлен (запустится при открытии)";
            cardTorrServe.setValue(tsUrl + " - " + tsState, s.torrRunning ? SUCCESS : TEXT_SECONDARY);
        }

        if (!timeBusy.get()) {
            cardSyncTime.setValue(s.timeSummary, TEXT_SECONDARY);
        }
    }

    private static String afrModeSummary(String afrEn, String afrMult) {
        if ("0".equals(afrEn) || afrEn.isEmpty()) {
            return "ВЫКЛ";
        }
        String modeDesc = "2".equals(afrEn) ? "Частота и разрешение" : "Только частота";
        String multDesc;
        if ("1".equals(afrMult)) {
            multDesc = "удвоение ВКЛ";
        } else if ("2".equals(afrMult)) {
            multDesc = "точное совпадение";
        } else {
            multDesc = "без переключения кратных";
        }
        return "ВКЛ - " + modeDesc + " (" + multDesc + ")";
    }

    private AlertDialog.Builder darkDialog() {
        return new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
    }

    private void showZapretDialog() {
        if (zapretBusy.get()) {
            Toast.makeText(this, "Применяется профиль DPI-обхода...", Toast.LENGTH_SHORT).show();
            return;
        }
        String cur = readZapretProfile();
        int checked = 0;
        for (int i = 0; i < ZAPRET_KEYS.length; i++) {
            if (ZAPRET_KEYS[i].equals(cur)) {
                checked = i;
                break;
            }
        }
        darkDialog()
                .setTitle("YouTube DPI-обход (zapret / SmartTube)")
                .setSingleChoiceItems(ZAPRET_LABELS, checked, (dialog, which) -> {
                    final String key = ZAPRET_KEYS[which];
                    dialog.dismiss();
                    applyZapretProfileAsync(key);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void applyZapretProfileAsync(final String key) {
        if (!zapretBusy.compareAndSet(false, true)) return;
        cardZapret.setValue("Применение: " + zapretShortLabel(key) + "...", WARNING);
        executor.execute(() -> {
            boolean saved = writeInternalText(FILE_ZAPRET_PROFILE, key);
            if (!saved) {
                zapretBusy.set(false);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Не удалось сохранить профиль DPI-обхода", Toast.LENGTH_LONG).show();
                    refreshStateAsync();
                });
                return;
            }
            ZapretStatus matched = null;
            long deadline = System.currentTimeMillis() + 6500L;
            while (System.currentTimeMillis() < deadline) {
                sleepQuietly(400L);
                ZapretStatus st = parseZapretStatus(readInternalText(FILE_ZAPRET_STATUS));
                if ("off".equals(key)) {
                    if ("off".equals(st.profile) && "stopped".equals(st.state)) {
                        matched = st;
                        break;
                    }
                } else if (key.equals(st.profile) && ("running".equals(st.state) || "failed".equals(st.state))) {
                    matched = st;
                    break;
                }
            }
            final ZapretStatus finalSt = matched;
            zapretBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (finalSt == null) {
                    Toast.makeText(this, "Профиль сохранён, демон применяет изменения...", Toast.LENGTH_SHORT).show();
                } else if ("failed".equals(finalSt.state)) {
                    Toast.makeText(this, "Ошибка запуска nfqws для " + zapretShortLabel(key), Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, "Применено: " + zapretShortLabel(key), Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void showAfrDialog() {
        if (afrBusy.get()) {
            Toast.makeText(this, "Применяется настройка AFR...", Toast.LENGTH_SHORT).show();
            return;
        }
        String cur = SystemControlHal.getSysProp("persist.sys.afr_enable", "0");
        int checked = 0;
        for (int i = 0; i < AFR_KEYS.length; i++) {
            if (AFR_KEYS[i].equals(cur)) {
                checked = i;
                break;
            }
        }
        darkDialog()
                .setTitle("Авточастота кадров (AFR)")
                .setSingleChoiceItems(AFR_LABELS, checked, (dialog, which) -> {
                    final String target = AFR_KEYS[which];
                    final String label = AFR_LABELS[which];
                    dialog.dismiss();
                    applyAfrAsync(target, label);
                })
                .setNeutralButton("Настройки ТВ", (d, w) -> openDisplaySoundSettings("Откройте «Автоматическая подстройка частоты»"))
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void applyAfrAsync(final String target, final String label) {
        if (!afrBusy.compareAndSet(false, true)) return;
        cardAfr.setValue("Применение: " + label + "...", WARNING);
        executor.execute(() -> {
            SystemControlHal.setProperty("persist.sys.afr_enable", target);
            String after = SystemControlHal.getSysProp("persist.sys.afr_enable", "");
            if (!target.equals(after)) {
                writeInternalText(FILE_AFR_REQ, target);
                long deadline = System.currentTimeMillis() + 5000L;
                while (System.currentTimeMillis() < deadline) {
                    sleepQuietly(350L);
                    after = SystemControlHal.getSysProp("persist.sys.afr_enable", "");
                    if (target.equals(after)) break;
                }
            }
            final boolean verified = target.equals(after);
            afrBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (verified) {
                    Toast.makeText(this, "AFR: " + label, Toast.LENGTH_SHORT).show();
                } else {
                    openDisplaySoundSettings("Откройте «Автоматическая подстройка частоты»");
                }
            });
        });
    }

    private void toggleGameMode() {
        if (!gameBusy.compareAndSet(false, true)) {
            Toast.makeText(this, "Переключение Игрового режима...", Toast.LENGTH_SHORT).show();
            return;
        }
        final boolean targetOn = !isGameModeActive();
        final String reqVal = targetOn ? "on" : "off";
        final String expectToken = targetOn ? "state=on" : "state=off";
        cardGameMode.setValue(targetOn ? "Включение (CPU/GPU max)..." : "Выключение...", WARNING);

        executor.execute(() -> {
            if (!writeInternalText(FILE_GAME_REQ, reqVal)) {
                gameBusy.set(false);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Не удалось переключить Игровой режим", Toast.LENGTH_LONG).show();
                    refreshStateAsync();
                });
                return;
            }
            boolean applied = false;
            long deadline = System.currentTimeMillis() + 5500L;
            while (System.currentTimeMillis() < deadline) {
                sleepQuietly(350L);
                if (!internalFileExists(FILE_GAME_REQ) && readInternalText(FILE_GAME_STATUS).contains(expectToken)) {
                    applied = true;
                    break;
                }
            }
            final boolean ok = applied;
            gameBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (ok) {
                    Toast.makeText(this,
                            targetOn ? "Игровой режим ВКЛ (CPU/GPU max)" : "Игровой режим ВЫКЛ",
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, "Служба управления не ответила на переключение Игрового режима", Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private void showDpiDialog() {
        if (dpiBusy.get()) {
            Toast.makeText(this, "Применяется масштаб интерфейса...", Toast.LENGTH_SHORT).show();
            return;
        }
        int curDpi = getResources().getDisplayMetrics().densityDpi;
        int checked = 0;
        String curStr = Integer.toString(curDpi);
        for (int i = 1; i < DPI_KEYS.length; i++) {
            if (DPI_KEYS[i].equals(curStr)) {
                checked = i;
                break;
            }
        }
        darkDialog()
                .setTitle("Масштаб интерфейса (текущий: " + curDpi + " dpi)")
                .setSingleChoiceItems(DPI_LABELS, checked, (dialog, which) -> {
                    final String key = DPI_KEYS[which];
                    final String label = DPI_LABELS[which];
                    dialog.dismiss();
                    applyDpiAsync(key, label);
                })
                .setNegativeButton("Отмена", null)
                .show();
    }

    private void applyDpiAsync(final String key, final String label) {
        if (!dpiBusy.compareAndSet(false, true)) return;
        cardDpi.setValue("Применение: " + label + "...", WARNING);
        executor.execute(() -> {
            if (!writeInternalText(FILE_DPI_REQ, key)) {
                dpiBusy.set(false);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, "Не удалось сохранить настройку DPI", Toast.LENGTH_LONG).show();
                    refreshStateAsync();
                });
                return;
            }
            boolean consumed = false;
            long deadline = System.currentTimeMillis() + 5000L;
            while (System.currentTimeMillis() < deadline) {
                sleepQuietly(350L);
                if (!internalFileExists(FILE_DPI_REQ)) {
                    consumed = true;
                    break;
                }
            }
            final boolean ok = consumed;
            dpiBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                Toast.makeText(this,
                        ok ? ("Масштаб применён: " + label) : "Служба управления не применила DPI",
                        Toast.LENGTH_SHORT).show();
            });
        });
    }

    private void openTorrServeWebUi() {
        if (!torrBusy.compareAndSet(false, true)) {
            Toast.makeText(this, "Запуск TorrServe...", Toast.LENGTH_SHORT).show();
            return;
        }
        cardTorrServe.setValue("Проверка сервера :8090...", WARNING);
        executor.execute(() -> {
            boolean reachable = isLocalPortOpen(8090, 350);
            if (!reachable) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        cardTorrServe.setValue("Запуск службы TorrServe...", WARNING);
                    }
                });
                writeInternalText(FILE_TORRSERVE_REQ, "start");
                long deadline = System.currentTimeMillis() + 3000L;
                while (System.currentTimeMillis() < deadline) {
                    sleepQuietly(300L);
                    if (isLocalPortOpen(8090, 250)) {
                        reachable = true;
                        break;
                    }
                }
            }
            final boolean ready = reachable;
            torrBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (ready) {
                    openBrowserUri(Uri.parse("http://127.0.0.1:8090"));
                } else {
                    launchTorrServeAppFallback();
                }
            });
        });
    }

    private void openBrowserUri(Uri uri) {
        Intent via = new Intent(Intent.ACTION_VIEW, uri);
        via.setPackage("mark.via");
        try {
            startActivity(via);
            return;
        } catch (Throwable ignored) {
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Throwable t) {
            Toast.makeText(this, "Не найден браузер для открытия :8090", Toast.LENGTH_LONG).show();
        }
    }

    private void launchTorrServeAppFallback() {
        PackageManager pm = getPackageManager();
        Intent launch = pm.getLeanbackLaunchIntentForPackage("ru.yourok.torrserve");
        if (launch == null) {
            launch = pm.getLaunchIntentForPackage("ru.yourok.torrserve");
        }
        if (launch != null) {
            try {
                startActivity(launch);
                Toast.makeText(this, "Сервер :8090 запускается - открыто приложение TorrServe", Toast.LENGTH_LONG).show();
                return;
            } catch (Throwable ignored) {
            }
        }
        Toast.makeText(this, "Сервер TorrServe (:8090) не отвечает. Запустите TorrServe вручную.", Toast.LENGTH_LONG).show();
    }

    private void syncTimeNow() {
        if (!timeBusy.compareAndSet(false, true)) {
            Toast.makeText(this, "Синхронизация уже выполняется...", Toast.LENGTH_SHORT).show();
            return;
        }
        cardSyncTime.setValue("Синхронизация времени и часового пояса...", WARNING);
        final Context appCtx = getApplicationContext();
        executor.execute(() -> {
            boolean ok = TimeRegionSync.syncNow(appCtx, true);
            TimeRegionSync.scheduleJobs(appCtx, !ok);
            final String summary = TimeRegionSync.getStatusSummary(appCtx);
            timeBusy.set(false);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                Toast.makeText(this,
                        (ok ? "Синхронизировано: " : "Нет доступа к сети/серверам: ") + summary,
                        Toast.LENGTH_LONG).show();
            });
        });
    }

    private void openDisplaySoundSettings(String toastMsg) {
        try {
            Intent it = new Intent();
            it.setComponent(new ComponentName("com.android.tv.settings",
                    "com.android.tv.settings.device.displaysound.DisplaySoundActivity"));
            startActivity(it);
            if (toastMsg != null) {
                Toast.makeText(this, toastMsg, Toast.LENGTH_LONG).show();
            }
        } catch (Throwable t) {
            Toast.makeText(this, "Не удалось открыть настройки экрана", Toast.LENGTH_LONG).show();
        }
    }

    private void openBtPairing() {
        try {
            Intent it = new Intent("com.google.android.intent.action.CONNECT_INPUT");
            it.putExtra("no_input_mode", true);
            startActivity(it);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent bt = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            startActivity(bt);
            Toast.makeText(this, "Открыты настройки Bluetooth для сопряжения пульта UR02", Toast.LENGTH_LONG).show();
            return;
        } catch (Throwable ignored) {
        }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            Toast.makeText(this, "Откройте раздел «Пульты и аксессуары»", Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, "Мастер BT-пульта недоступен", Toast.LENGTH_LONG).show();
        }
    }

    private String readZapretProfile() {
        String raw = readInternalText(FILE_ZAPRET_PROFILE).trim();
        for (String k : ZAPRET_KEYS) {
            if (k.equals(raw)) return k;
        }
        return "1";
    }

    private static String zapretShortLabel(String key) {
        for (int i = 0; i < ZAPRET_KEYS.length; i++) {
            if (ZAPRET_KEYS[i].equals(key)) {
                return ZAPRET_SHORT[i];
            }
        }
        return ZAPRET_SHORT[0];
    }

    private static ZapretStatus parseZapretStatus(String statusRaw) {
        String stProf = "";
        String stState = "";
        String stPid = "";
        if (statusRaw != null && !statusRaw.trim().isEmpty()) {
            for (String part : statusRaw.trim().split("\\|")) {
                if (part.startsWith("profile=")) {
                    stProf = part.substring(8);
                } else if (part.startsWith("state=")) {
                    stState = part.substring(6);
                } else if (part.startsWith("pid=")) {
                    stPid = part.substring(4);
                }
            }
        }
        return new ZapretStatus(stProf, stState, stPid);
    }

    private static String formatZapretState(String desiredProf, ZapretStatus st) {
        if ("off".equals(desiredProf) && (st.state.isEmpty() || "stopped".equals(st.state))) {
            return "выкл";
        }
        if (!st.profile.isEmpty() && !desiredProf.equals(st.profile)) {
            return "переключение...";
        }
        if ("running".equals(st.state)) {
            return "активен" + (!st.pid.isEmpty() && !"0".equals(st.pid) ? (" (PID " + st.pid + ")") : "");
        }
        if ("stopped".equals(st.state)) {
            return "выкл";
        }
        if ("failed".equals(st.state)) {
            return "ошибка запуска";
        }
        return "запускается...";
    }

    private boolean isGameModeActive() {
        return readInternalText(FILE_GAME_STATUS).trim().contains("state=on");
    }

    private boolean internalFileExists(String name) {
        return new File(getFilesDir(), name).exists();
    }

    private String readInternalText(String name) {
        try (FileInputStream fis = openFileInput(name);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[256];
            int n;
            while ((n = fis.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Throwable ignored) {
            return "";
        }
    }

    private boolean writeInternalText(String name, String text) {
        try (FileOutputStream fos = openFileOutput(name, Context.MODE_PRIVATE)) {
            fos.write(text.getBytes(StandardCharsets.UTF_8));
            fos.flush();
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isLocalPortOpen(int port, int timeoutMs) {
        try (Socket sock = new Socket()) {
            sock.connect(new InetSocketAddress("127.0.0.1", port), timeoutMs);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void sleepQuietly(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private static String dpiLabelForValue(int dpi) {
        if (dpi == 240) return "Стандарт 100%";
        if (dpi == 213) return "Компактный";
        if (dpi == 192) return "Уменьшенный";
        if (dpi == 160) return "1:1";
        if (dpi == 280) return "Крупный";
        return "Пользовательский";
    }

    private String getDisplayModeString() {
        try {
            DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            Display d = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
            Display.Mode m = d != null ? d.getMode() : null;
            if (m != null) {
                return String.format(Locale.US, "%dx%d @ %.2f Гц",
                        m.getPhysicalWidth(), m.getPhysicalHeight(), m.getRefreshRate());
            }
        } catch (Throwable ignored) {
        }
        return "неизвестно";
    }

    private static String getLanIpAddress() {
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
