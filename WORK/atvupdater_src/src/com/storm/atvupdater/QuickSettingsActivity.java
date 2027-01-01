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
    private EcosystemProfileStore.Profile hvProfile;
    private String hvAppliedSig = "";
    private StormHyperVelvetTheme.ThemePalette hvPalette;
    private StormHyperVelvetTheme.AccentSpec hvAccent;
    private int BG_DARK;
    private int ACCENT;
    private int TEXT_PRIMARY;
    private int TEXT_SECONDARY;
    private int SUCCESS;
    private int WARNING;
    private int DANGER;

    private void loadHvTheme() {
        hvProfile = EcosystemProfileStore.load(this);
        hvAppliedSig = hvProfile.signature();
        hvPalette = hvProfile.palette();
        hvAccent = hvProfile.accentSpec();
        BG_DARK = hvPalette.bg;
        ACCENT = hvAccent.readableAccentText(hvPalette);
        TEXT_PRIMARY = hvPalette.text;
        TEXT_SECONDARY = hvPalette.muted;
        SUCCESS = hvPalette.successColor();
        WARNING = hvPalette.warningColor();
        DANGER = hvPalette.dangerColor();
    }

    private static final String FILE_ZAPRET_PROFILE = "zapret_profile";
    private static final String FILE_ZAPRET_STATUS = "zapret_status";
    private static final String FILE_AFR_REQ = "afr_req";
    private static final String FILE_HDR_REQ = "hdr_req";
    private static final String FILE_HDMI_AWAKE_REQ = "hdmi_awake_req";
    private static final String FILE_CEC_VOL_REQ = "cec_vol_req";
    private static final String FILE_ADB_WIFI_REQ = "adb_wifi_req";
    private static final String FILE_DPI_REQ = "dpi_req";
    private static final String FILE_GAME_REQ = "game_mode_req";
    private static final String FILE_GAME_STATUS = "game_mode_status";
    private static final String FILE_TORRSERVE_REQ = "torrserve_req";

    private static final String[] DPI_KEYS = { "reset", "213", "192", "160", "280" };
    private static final String[] AFR_KEYS = { "smooth", "1", "2" };
    private static final String[] HDR_KEYS = { "adaptive", "always_hdr" };
    private static final String[] ZAPRET_KEYS = { "1", "2", "3", "4", "5", "off" };

    private final ExecutorService executor = Executors.newFixedThreadPool(3, r -> {
        Thread t = new Thread(r, "StormQuickSettings");
        t.setDaemon(true);
        return t;
    });
    private final ExecutorService snapshotExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormQsSnapshot");
        t.setDaemon(true);
        return t;
    });
    private boolean reducedMotionCached = false;
    private final Handler uiHandler = new Handler(Looper.getMainLooper());

    private final AtomicBoolean zapretBusy = new AtomicBoolean(false);
    private final AtomicBoolean gameBusy = new AtomicBoolean(false);
    private final AtomicBoolean afrBusy = new AtomicBoolean(false);
    private final AtomicBoolean hdrBusy = new AtomicBoolean(false);
    private final AtomicBoolean hdmiAwakeBusy = new AtomicBoolean(false);
    private final AtomicBoolean cecVolBusy = new AtomicBoolean(false);
    private final AtomicBoolean adbWifiBusy = new AtomicBoolean(false);
    private final AtomicBoolean dpiBusy = new AtomicBoolean(false);
    private final AtomicBoolean timeBusy = new AtomicBoolean(false);
    private final AtomicBoolean torrBusy = new AtomicBoolean(false);

    private TextView diagText;
    private SettingCard cardResolution, cardAfr, cardHdr, cardHdmiAwake, cardCecVol, cardDpi, cardAiColor;
    private SettingCard cardZapret, cardTgProxy;
    private SettingCard cardGameMode, cardTorrServe;
    private SettingCard cardTheme, cardAccent, cardIconPack, cardLanguage, cardFont, cardStructure, cardAdGuard, cardAbout;
    private SettingCard cardFirmware, cardSyncTime, cardAdbWifi, cardBtPair, cardServiceReboot, cardBack;

    private String[] getDpiLabels() {
        return new String[] {
                getString(R.string.qs_dpi_240),
                getString(R.string.qs_dpi_213),
                getString(R.string.qs_dpi_192),
                getString(R.string.qs_dpi_160),
                getString(R.string.qs_dpi_280)
        };
    }

    private String[] getAfrLabels() {
        return new String[] {
                getString(R.string.qs_afr_smooth),
                getString(R.string.qs_afr_rate),
                getString(R.string.qs_afr_rate_res)
        };
    }

    private String[] getHdrLabels() {
        return new String[] {
                getString(R.string.qs_hdr_adaptive),
                getString(R.string.qs_hdr_always)
        };
    }

    private String[] getZapretShortLabels() {
        return new String[] {
                getString(R.string.qs_zapret_short_1),
                getString(R.string.qs_zapret_short_2),
                getString(R.string.qs_zapret_short_3),
                getString(R.string.qs_zapret_short_4),
                getString(R.string.qs_zapret_short_5),
                getString(R.string.qs_zapret_short_off)
        };
    }

    private String[] getZapretLabels() {
        return new String[] {
                getString(R.string.qs_zapret_lbl_1),
                getString(R.string.qs_zapret_lbl_2),
                getString(R.string.qs_zapret_lbl_3),
                getString(R.string.qs_zapret_lbl_4),
                getString(R.string.qs_zapret_lbl_5),
                getString(R.string.qs_zapret_lbl_off)
        };
    }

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
        String qmsDetected;
        String hdrMode;
        String hdmiKeepAwake;
        boolean cecVolOn;
        boolean adbWifiOn;
        boolean fwUpdatePending;
        String fwVer;
        String fwSlot;
        int curDpi;
        boolean torrRunning;
        boolean tgProxyEnabled;
        boolean tgProxyRunning;
        int tgProxyConns;
        String tgProxyRoute;
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(StormHyperVelvetTheme.wrapLocaleContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loadHvTheme();
        buildUi();
        refreshStateAsync();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!EcosystemProfileStore.load(this).signature().equals(hvAppliedSig)) {
            recreate();
            return;
        }
        refreshStateAsync();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        uiHandler.removeCallbacksAndMessages(null);
        executor.shutdownNow();
        snapshotExecutor.shutdownNow();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_DARK);
        scroll.setFillViewport(true);
        scroll.setClipChildren(false);
        scroll.setClipToPadding(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(48), dp(28), dp(48), dp(28));
        root.setClipChildren(false);
        root.setClipToPadding(false);

        TextView title = new TextView(this);
        title.setText(R.string.qs_title);
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        root.addView(title);

        diagText = new TextView(this);
        diagText.setText(R.string.qs_loading_state);
        diagText.setTextColor(TEXT_SECONDARY);
        diagText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        diagText.setPadding(0, dp(6), 0, dp(14));
        root.addView(diagText);

        String loading = getString(R.string.common_loading);

        // Section 1: STORM PRISM 5.0.0 Appearance
        reducedMotionCached = StormHyperVelvetTheme.isReducedMotion(this);
        addSectionHeader(root, getString(R.string.qs_sec_appearance));
        cardTheme = addCard(root, StormHyperVelvetTheme.ICO_VIOLET, R.drawable.ic_qs_theme,
                getString(R.string.qs_card_theme),
                getString(R.string.qs_theme_val_fmt, hvPalette.displayName), v -> showThemeDialog());
        cardAccent = addCard(root, StormHyperVelvetTheme.ICO_PINK, R.drawable.ic_qs_accent,
                getString(R.string.qs_card_accent),
                getString(R.string.qs_accent_val_fmt, hvAccent.name, hvAccent.hex.toUpperCase(Locale.ROOT)), v -> showAccentDialog());
        cardIconPack = addCard(root, StormHyperVelvetTheme.ICO_CYAN, R.drawable.ic_qs_iconpack,
                getString(R.string.qs_card_icon_pack), hvProfile.iconPack, v -> showIconPackDialog());
        cardLanguage = addCard(root, StormHyperVelvetTheme.ICO_SKY, R.drawable.ic_qs_lang,
                getString(R.string.qs_card_language), hvProfile.language, v -> showLanguageDialog());
        cardFont = addCard(root, StormHyperVelvetTheme.ICO_INDIGO, R.drawable.ic_qs_font,
                getString(R.string.qs_card_font), hvProfile.font, v -> showFontDialog());
        cardStructure = addCard(root, StormHyperVelvetTheme.ICO_TEAL, R.drawable.ic_qs_structure,
                getString(R.string.qs_card_structure), hvProfile.structure.toUpperCase(Locale.ROOT), v -> showStructureDialog());

        // Section 2: Video & Display
        addSectionHeader(root, getString(R.string.qs_sec_video));
        cardResolution = addCard(root, StormHyperVelvetTheme.ICO_SKY, R.drawable.ic_qs_display,
                getString(R.string.qs_card_res), loading, v -> openDisplaySoundSettings(null));
        cardAfr = addCard(root, StormHyperVelvetTheme.ICO_CYAN, R.drawable.ic_qs_afr,
                getString(R.string.qs_card_afr), loading, v -> showAfrDialog());
        cardHdr = addCard(root, StormHyperVelvetTheme.ICO_AMBER, R.drawable.ic_qs_hdr,
                getString(R.string.qs_card_hdr), loading, v -> showHdrDialog());
        cardHdmiAwake = addCard(root, StormHyperVelvetTheme.ICO_EMERALD, R.drawable.ic_qs_display,
                getString(R.string.qs_card_hdmi_awake), loading, v -> toggleHdmiAwake());
        cardCecVol = addCard(root, StormHyperVelvetTheme.ICO_ORANGE, R.drawable.ic_qs_volume,
                getString(R.string.qs_card_cec_vol), loading, v -> toggleCecVol());
        cardDpi = addCard(root, StormHyperVelvetTheme.ICO_INDIGO, R.drawable.ic_qs_dpi,
                getString(R.string.qs_card_dpi), loading, v -> showDpiDialog());
        cardAiColor = addCard(root, StormHyperVelvetTheme.ICO_ROSE, R.drawable.ic_qs_aicolor,
                getString(R.string.ai_color_title), getString(R.string.qs_card_ai_color_sub),
                v -> startActivity(new Intent(this, AiColorActivity.class)));

        // Section 3: Network, YouTube & Telegram
        addSectionHeader(root, getString(R.string.qs_sec_network));
        cardZapret = addCard(root, StormHyperVelvetTheme.ICO_TEAL, R.drawable.ic_qs_zapret,
                getString(R.string.qs_card_zapret), loading, v -> showZapretDialog());
        cardTgProxy = addCard(root, StormHyperVelvetTheme.ICO_SKY, R.drawable.ic_qs_tg,
                getString(R.string.qs_card_tg_proxy), loading, v -> showTgProxyDialog());
        cardAdGuard = addCard(root, StormHyperVelvetTheme.ICO_EMERALD, R.drawable.ic_qs_dns,
                getString(R.string.qs_card_adguard), getString(R.string.qs_card_adguard_sub), v -> openAdGuardOrDns());

        // Section 4: Games & Torrents
        addSectionHeader(root, getString(R.string.qs_sec_games));
        cardGameMode = addCard(root, StormHyperVelvetTheme.ICO_LIME, R.drawable.ic_qs_game,
                getString(R.string.qs_card_game_mode), loading, v -> toggleGameMode());
        cardTorrServe = addCard(root, StormHyperVelvetTheme.ICO_CYAN, R.drawable.ic_qs_torrserve,
                getString(R.string.qs_card_torrserve), loading, v -> openTorrServeWebUi());

        // Section 5: System, Remote & About
        addSectionHeader(root, getString(R.string.qs_sec_system));
        cardFirmware = addCard(root, StormHyperVelvetTheme.ICO_EMERALD, R.drawable.ic_qs_ota,
                getString(R.string.qs_card_firmware), loading,
                v -> startActivity(new Intent(this, FirmwareUpdateActivity.class)));
        cardSyncTime = addCard(root, StormHyperVelvetTheme.ICO_SKY, R.drawable.ic_qs_time,
                getString(R.string.qs_card_sync_time), loading, v -> syncTimeNow());
        cardAdbWifi = addCard(root, StormHyperVelvetTheme.ICO_AMBER, R.drawable.ic_qs_adb,
                getString(R.string.qs_card_adb_wifi), loading, v -> toggleAdbWifi());
        cardBtPair = addCard(root, StormHyperVelvetTheme.ICO_INDIGO, R.drawable.ic_qs_bluetooth,
                getString(R.string.qs_card_bt_pair), getString(R.string.qs_card_bt_pair_sub), v -> openBtPairing());
        cardServiceReboot = addCard(root, StormHyperVelvetTheme.ICO_ORANGE, R.drawable.ic_qs_reboot,
                getString(R.string.qs_card_service_reboot), getString(R.string.qs_card_service_reboot_sub),
                v -> showServiceRebootDialog());
        cardAbout = addCard(root, StormHyperVelvetTheme.ICO_VIOLET, R.drawable.ic_qs_about,
                getString(R.string.qs_card_about), getString(R.string.qs_card_about_sub), v -> showAboutDialog());
        cardBack = addCard(root, StormHyperVelvetTheme.ICO_ROSE, R.drawable.ic_qs_back,
                getString(R.string.common_back), getString(R.string.qs_card_back_sub), v -> finish());

        scroll.addView(root);
        setContentView(scroll);
        cardTheme.root.requestFocus();
    }

    private void addSectionHeader(LinearLayout parent, String text) {
        TextView tv = new TextView(this);
        tv.setText(text.toUpperCase(Locale.getDefault()));
        tv.setTextColor(ACCENT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tv.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        lp.bottomMargin = dp(6);
        parent.addView(tv, lp);
    }

    private static int resolveMinimalIconRes(int iconRes) {
        if (iconRes == R.drawable.ic_qs_theme) return R.drawable.min_qs_theme;
        if (iconRes == R.drawable.ic_qs_accent) return R.drawable.min_qs_accent;
        if (iconRes == R.drawable.ic_qs_iconpack) return R.drawable.min_qs_iconpack;
        if (iconRes == R.drawable.ic_qs_lang) return R.drawable.min_qs_lang;
        if (iconRes == R.drawable.ic_qs_font) return R.drawable.min_qs_font;
        if (iconRes == R.drawable.ic_qs_structure) return R.drawable.min_qs_structure;
        if (iconRes == R.drawable.ic_qs_display) return R.drawable.min_qs_display;
        if (iconRes == R.drawable.ic_qs_afr) return R.drawable.min_qs_afr;
        if (iconRes == R.drawable.ic_qs_hdr) return R.drawable.min_qs_hdr;
        if (iconRes == R.drawable.ic_qs_aicolor) return R.drawable.min_qs_aicolor;
        if (iconRes == R.drawable.ic_qs_dpi) return R.drawable.min_qs_dpi;
        if (iconRes == R.drawable.ic_qs_volume) return R.drawable.min_qs_volume;
        if (iconRes == R.drawable.ic_qs_zapret) return R.drawable.min_qs_zapret;
        if (iconRes == R.drawable.ic_qs_tg) return R.drawable.min_qs_tg;
        if (iconRes == R.drawable.ic_qs_dns) return R.drawable.min_qs_dns;
        if (iconRes == R.drawable.ic_qs_game) return R.drawable.min_qs_game;
        if (iconRes == R.drawable.ic_qs_torrserve) return R.drawable.min_qs_torrserve;
        if (iconRes == R.drawable.ic_qs_ota) return R.drawable.min_qs_ota;
        if (iconRes == R.drawable.ic_qs_time) return R.drawable.min_qs_time;
        if (iconRes == R.drawable.ic_qs_adb) return R.drawable.min_qs_adb;
        if (iconRes == R.drawable.ic_qs_bluetooth) return R.drawable.min_qs_bluetooth;
        if (iconRes == R.drawable.ic_qs_reboot) return R.drawable.min_qs_reboot;
        if (iconRes == R.drawable.ic_qs_about) return R.drawable.min_qs_about;
        if (iconRes == R.drawable.ic_qs_back) return R.drawable.min_qs_back;
        return iconRes;
    }

    private SettingCard addCard(
            LinearLayout parent, int icoToken, int iconRes,
            String title, String subtitle, View.OnClickListener click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, hvPalette, hvAccent, 6));
        card.setPadding(dp(16), dp(12), dp(20), dp(12));
        card.setFocusable(true);
        card.setClickable(true);
        card.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            if (click != null) click.onClick(v);
        });

        int icoColor = hvPalette.iconColor(icoToken);
        android.widget.ImageView iconWell = new android.widget.ImageView(this);
        iconWell.setAdjustViewBounds(false);
        int resolvedIconRes = StormHyperVelvetTheme.normalizeIconPack(hvProfile.iconPack).equals("minimal")
                ? resolveMinimalIconRes(iconRes) : iconRes;
        iconWell.setImageResource(resolvedIconRes);
        StormHyperVelvetTheme.applyIconPackFilter(iconWell, hvPalette, hvProfile.iconPack, icoColor);
        iconWell.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        iconWell.setBackground(StormHyperVelvetTheme.stylePrismIconWell(this, hvPalette, hvProfile.iconPack, icoColor, 6));
        int ipad = dp(8);
        iconWell.setPadding(ipad, ipad, ipad, ipad);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(40), dp(40));
        ilp.gravity = Gravity.CENTER_VERTICAL;
        ilp.setMarginEnd(dp(14));
        card.addView(iconWell, ilp);

        LinearLayout textCol = new LinearLayout(this);
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(this);
        tvTitle.setText(title);
        tvTitle.setTextColor(TEXT_PRIMARY);
        tvTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tvTitle.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, true));
        tvTitle.setMaxLines(2);
        textCol.addView(tvTitle);

        TextView tvVal = new TextView(this);
        tvVal.setText(subtitle);
        tvVal.setTextColor(TEXT_SECONDARY);
        tvVal.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        tvVal.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvProfile.font, false));
        tvVal.setMaxLines(3);
        tvVal.setPadding(0, dp(3), 0, 0);
        textCol.addView(tvVal);

        card.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        parent.addView(card, lp);
        StormHyperVelvetTheme.attachFocusMotion(card, reducedMotionCached);
        return new SettingCard(card, tvTitle, tvVal);
    }

    private void showServiceRebootDialog() {
        if (FirmwareOtaManager.isInstallRunning()) {
            Toast.makeText(this, R.string.fw_toast_installing, Toast.LENGTH_SHORT).show();
            return;
        }
        final String[] labels = {
                getString(R.string.qs_reboot_normal),
                getString(R.string.qs_reboot_usb_burn),
                getString(R.string.qs_reboot_recovery)
        };
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_dlg_reboot_title)
                .setItems(labels, (dialog, which) -> confirmServiceReboot(which))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void confirmServiceReboot(final int mode) {
        if (FirmwareOtaManager.isInstallRunning()) {
            Toast.makeText(this, R.string.fw_toast_installing, Toast.LENGTH_SHORT).show();
            return;
        }
        int msgRes = mode == 1 ? R.string.qs_reboot_confirm_usb
                : (mode == 2 ? R.string.qs_reboot_confirm_recovery : R.string.qs_reboot_confirm_normal);
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_dlg_reboot_title)
                .setMessage(msgRes)
                .setPositiveButton(R.string.qs_btn_reboot_go, (dialog, which) -> {
                    final Context appCtx = getApplicationContext();
                    executor.execute(() -> {
                        boolean sent;
                        if (mode == 1) sent = FirmwareOtaManager.requestRebootToFlashMode(appCtx);
                        else if (mode == 2) sent = FirmwareOtaManager.requestRebootToRecovery(appCtx);
                        else sent = FirmwareOtaManager.requestReboot(appCtx);
                        final boolean ok = sent;
                        runOnUiThread(() -> {
                            if (!isFinishing() && !isDestroyed()) {
                                Toast.makeText(appCtx, ok ? R.string.qs_toast_rebooting : R.string.ota_err_ipc, Toast.LENGTH_SHORT).show();
                            }
                        });
                    });
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showThemeDialog() {
        final String[] names = StormHyperVelvetTheme.getThemeDisplayNames();
        int checked = StormHyperVelvetTheme.getThemeIndex(hvPalette.key);
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_dlg_theme_title)
                .setSingleChoiceItems(names, checked, (dialog, which) -> {
                    dialog.dismiss();
                    StormHyperVelvetTheme.ThemePalette chosen = StormHyperVelvetTheme.THEMES[which];
                    EcosystemProfileStore.setTheme(getApplicationContext(), chosen.key);
                    Toast.makeText(this, getString(R.string.qs_toast_theme_set, chosen.displayName), Toast.LENGTH_SHORT).show();
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showAccentDialog() {
        final String[] names = StormHyperVelvetTheme.getAccentDisplayNames();
        int checked = StormHyperVelvetTheme.getAccentIndex(hvAccent.hex);
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_dlg_accent_title)
                .setSingleChoiceItems(names, checked, (dialog, which) -> {
                    dialog.dismiss();
                    StormHyperVelvetTheme.AccentSpec chosen = StormHyperVelvetTheme.ACCENTS[which];
                    EcosystemProfileStore.setAccent(getApplicationContext(), chosen.hex);
                    Toast.makeText(this, getString(R.string.qs_toast_accent_set, chosen.name), Toast.LENGTH_SHORT).show();
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showIconPackDialog() {
        final String[] ids = StormHyperVelvetTheme.ICON_PACK_IDS;
        final String[] labels = StormHyperVelvetTheme.ICON_PACK_LABELS;
        int checked = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(hvProfile.iconPack)) { checked = i; break; }
        }
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_icon_pack)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    EcosystemProfileStore.setIconPack(getApplicationContext(), ids[which]);
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showLanguageDialog() {
        final String[] codes = {
                "auto", "de", "en", "es", "fr", "it", "pt-BR", "vi",
                "be", "ru", "uk", "ur", "ar", "hi", "bn", "ja", "zh"
        };
        final String[] labels = {
                "Auto (OS)", "Deutsch", "English", "Espanol", "Francais", "Italiano", "Portugues (Brasil)", "Tieng Viet",
                "Belaruskaya", "Russkiy", "Ukrainska", "Urdu (RTL)", "Arabic (RTL)", "Hindi", "Bengali", "Japanese", "Chinese"
        };
        int checked = 0;
        for (int i = 0; i < codes.length; i++) {
            if (codes[i].equalsIgnoreCase(hvProfile.language)) { checked = i; break; }
        }
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_language)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    EcosystemProfileStore.setLanguage(getApplicationContext(), codes[which]);
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showFontDialog() {
        final String[] fonts = StormHyperVelvetTheme.FONT_FAMILIES;
        int checked = 0;
        for (int i = 0; i < fonts.length; i++) {
            if (fonts[i].equalsIgnoreCase(hvProfile.font)) { checked = i; break; }
        }
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_font)
                .setSingleChoiceItems(fonts, checked, (dialog, which) -> {
                    dialog.dismiss();
                    EcosystemProfileStore.setFont(getApplicationContext(), fonts[which]);
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showStructureDialog() {
        final String[] ids = { "s1", "s2", "s3", "s4", "s5" };
        final String[] labels = { "S1 Sidebar", "S2 Header", "S3 Dock", "S4 Dual", "S5 Island" };
        int checked = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equalsIgnoreCase(hvProfile.structure)) { checked = i; break; }
        }
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_structure)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    EcosystemProfileStore.setStructure(getApplicationContext(), ids[which]);
                    recreate();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void openAdGuardOrDns() {
        try {
            Intent launch = getPackageManager().getLaunchIntentForPackage("com.adguard.android");
            if (launch != null) {
                startActivity(launch);
                return;
            }
        } catch (Throwable err) {
            android.util.Log.d("StormQs", "AdGuard launch: " + err.getMessage());
        }
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS));
        } catch (Throwable err) {
            android.util.Log.w("StormQs", "DNS settings launch failed: " + err.getMessage());
        }
    }

    private void showAboutDialog() {
        String body = getString(R.string.qs_about_body,
                FirmwareOtaManager.getCurrentVersion(),
                FirmwareOtaManager.getCurrentBuildNum(),
                FirmwareOtaManager.getCurrentSlot());
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_about)
                .setMessage(body)
                .setPositiveButton(R.string.common_ok, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void refreshStateAsync() {
        final Context appCtx = getApplicationContext();
        snapshotExecutor.execute(() -> {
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
        s.afrMult = SystemControlHal.getSysProp("persist.sys.afr_multiple", "0");
        s.qmsDetected = SystemControlHal.getSysProp("persist.storm.qms_detected", "0");
        s.hdrMode = SystemControlHal.getSysProp("persist.storm.hdr_mode", "adaptive");
        s.hdmiKeepAwake = SystemControlHal.getSysProp("persist.sys.hdmi.keep_awake", "true");
        s.cecVolOn = readCecVolumeEnabled(appCtx);
        s.adbWifiOn = readAdbWifiEnabled(appCtx);
        s.fwUpdatePending = FirmwareOtaManager.hasPendingFirmwareUpdate(appCtx);
        s.fwVer = FirmwareOtaManager.getCurrentVersion();
        s.fwSlot = FirmwareOtaManager.getCurrentSlot();
        s.curDpi = getResources().getDisplayMetrics().densityDpi;
        s.torrRunning = isLocalPortOpen(8090, 250);
        s.tgProxyEnabled = StormTgWsProxy.isEnabled(appCtx);
        s.tgProxyRunning = StormTgWsProxy.isRunning() || isLocalPortOpen(StormTgWsProxy.LISTEN_PORT, 150);
        s.tgProxyConns = StormTgWsProxy.getActiveConnections();
        s.tgProxyRoute = StormTgWsProxy.getLastRoute();
        return s;
    }

    private void applySnapshot(StateSnapshot s) {
        String adbInfo;
        if (s.ipStr == null) {
            adbInfo = getString(R.string.qs_adb_offline);
        } else if (s.adbWifiOn) {
            adbInfo = getString(R.string.qs_adb_online, s.ipStr);
        } else {
            adbInfo = getString(R.string.qs_lan_adb_off, s.ipStr);
        }
        diagText.setText(getString(R.string.qs_diag_fmt, s.timeSummary, adbInfo));

        cardResolution.setValue(s.modeStr, TEXT_SECONDARY);

        if (!afrBusy.get()) {
            String afrLabel = afrModeSummary(s.afrEn, s.qmsDetected);
            boolean smoothMode = "0".equals(s.afrEn) || s.afrEn.isEmpty();
            cardAfr.setValue(afrLabel, smoothMode ? SUCCESS : WARNING);
        }

        if (!hdrBusy.get()) {
            boolean alwaysHdr = "always_hdr".equals(s.hdrMode);
            cardHdr.setValue(
                    getString(alwaysHdr ? R.string.qs_hdr_state_always : R.string.qs_hdr_state_adaptive),
                    alwaysHdr ? SUCCESS : TEXT_SECONDARY);
        }

        if (!hdmiAwakeBusy.get()) {
            boolean awakeOn = !"false".equalsIgnoreCase(s.hdmiKeepAwake);
            cardHdmiAwake.setValue(
                    getString(awakeOn ? R.string.qs_hdmi_awake_on : R.string.qs_hdmi_awake_off),
                    awakeOn ? SUCCESS : TEXT_SECONDARY);
        }

        if (!cecVolBusy.get()) {
            cardCecVol.setValue(
                    getString(s.cecVolOn ? R.string.qs_cec_vol_on : R.string.qs_cec_vol_off),
                    s.cecVolOn ? SUCCESS : TEXT_SECONDARY);
        }

        if (!adbWifiBusy.get()) {
            String val = s.adbWifiOn
                    ? (s.ipStr != null ? getString(R.string.qs_adb_wifi_on_ip, s.ipStr) : getString(R.string.qs_adb_wifi_on))
                    : getString(R.string.qs_adb_wifi_off);
            cardAdbWifi.setValue(val, s.adbWifiOn ? WARNING : TEXT_SECONDARY);
        }

        if (!dpiBusy.get()) {
            cardDpi.setValue(getString(R.string.qs_dpi_val_fmt, s.curDpi, dpiLabelForValue(s.curDpi)), TEXT_SECONDARY);
        }

        if (!zapretBusy.get()) {
            String zState = formatZapretState(s.desiredProf, s.zapretStatus);
            int zColor = TEXT_SECONDARY;
            if ("running".equals(s.zapretStatus.state) && s.desiredProf.equals(s.zapretStatus.profile)) {
                zColor = SUCCESS;
            } else if ("paused_vpn".equals(s.zapretStatus.state)) {
                zColor = ACCENT;
            } else if ("failed".equals(s.zapretStatus.state)) {
                zColor = DANGER;
            } else if (!"off".equals(s.desiredProf)) {
                zColor = WARNING;
            }
            cardZapret.setValue(zapretShortLabel(s.desiredProf) + " - " + zState, zColor);
        }

        if (cardTgProxy != null) {
            if (!s.tgProxyEnabled) {
                cardTgProxy.setValue(getString(R.string.qs_tg_state_off), TEXT_SECONDARY);
            } else if (s.tgProxyRunning) {
                cardTgProxy.setValue(
                        getString(R.string.qs_tg_state_on, StormTgWsProxy.LISTEN_HOST, StormTgWsProxy.LISTEN_PORT, s.tgProxyConns),
                        SUCCESS);
            } else {
                cardTgProxy.setValue(getString(R.string.qs_tg_state_starting), WARNING);
            }
        }

        if (!gameBusy.get()) {
            cardGameMode.setValue(
                    getString(s.gameOn ? R.string.qs_gm_state_on : R.string.qs_gm_state_off),
                    s.gameOn ? WARNING : TEXT_SECONDARY);
        }

        if (!torrBusy.get()) {
            String tsUrl = "http://" + (s.ipStr != null ? s.ipStr : "127.0.0.1") + ":8090";
            String tsState = getString(s.torrRunning ? R.string.qs_torr_active : R.string.qs_torr_stopped);
            cardTorrServe.setValue(tsUrl + " - " + tsState, s.torrRunning ? SUCCESS : TEXT_SECONDARY);
        }

        if (!timeBusy.get()) {
            cardSyncTime.setValue(s.timeSummary, TEXT_SECONDARY);
        }

        if (s.fwUpdatePending) {
            FirmwareOtaManager.FirmwareManifest fm = FirmwareOtaManager.getCachedManifest(getApplicationContext());
            String newVer = fm != null ? fm.version : "";
            cardFirmware.setValue(getString(R.string.qs_fw_available, newVer), ACCENT);
        } else {
            cardFirmware.setValue(getString(R.string.qs_fw_current, s.fwVer, s.fwSlot), SUCCESS);
        }
    }

    private String afrModeSummary(String afrEn, String qmsDetected) {
        if ("0".equals(afrEn) || afrEn.isEmpty()) {
            if ("1".equals(qmsDetected)) {
                return getString(R.string.qs_afr_sum_qms);
            }
            return getString(R.string.qs_afr_sum_smooth);
        }
        String modeDesc = getString("2".equals(afrEn) ? R.string.qs_afr_mode_rate_res : R.string.qs_afr_mode_rate);
        return getString(R.string.qs_afr_sum_cinema, modeDesc);
    }

    private AlertDialog.Builder darkDialog() {
        return new AlertDialog.Builder(this, StormHyperVelvetTheme.getDialogThemeRes(hvPalette));
    }

    private void showZapretDialog() {
        if (zapretBusy.get()) {
            Toast.makeText(this, R.string.qs_toast_zapret_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        snapshotExecutor.execute(() -> {
            final String cur = readZapretProfile();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                int checked = 0;
                for (int i = 0; i < ZAPRET_KEYS.length; i++) {
                    if (ZAPRET_KEYS[i].equals(cur)) {
                        checked = i;
                        break;
                    }
                }
                AlertDialog dlg = darkDialog()
                        .setTitle(R.string.qs_dlg_zapret_title)
                        .setSingleChoiceItems(getZapretLabels(), checked, (dialog, which) -> {
                            final String key = ZAPRET_KEYS[which];
                            dialog.dismiss();
                            applyZapretProfileAsync(key);
                        })
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
                StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
            });
        });
    }

    private void applyZapretProfileAsync(final String key) {
        if (!zapretBusy.compareAndSet(false, true)) return;
        cardZapret.setValue(getString(R.string.qs_applying_fmt, zapretShortLabel(key)), WARNING);
        executor.execute(() -> {
            try {
            boolean saved = writeInternalText(FILE_ZAPRET_PROFILE, key);
            if (!saved) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.qs_toast_zapret_save_err, Toast.LENGTH_LONG).show();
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
                } else if (key.equals(st.profile) && ("running".equals(st.state) || "paused_vpn".equals(st.state) || "failed".equals(st.state))) {
                    matched = st;
                    break;
                }
            }
            final ZapretStatus finalSt = matched;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (finalSt == null) {
                    Toast.makeText(this, R.string.qs_toast_zapret_pending, Toast.LENGTH_SHORT).show();
                } else if ("failed".equals(finalSt.state)) {
                    Toast.makeText(this, getString(R.string.qs_toast_zapret_err, zapretShortLabel(key)), Toast.LENGTH_LONG).show();
                } else {
                    Toast.makeText(this, getString(R.string.qs_toast_applied_fmt, zapretShortLabel(key)), Toast.LENGTH_SHORT).show();
                }
            });
            } finally {
                zapretBusy.set(false);
            }
        });
    }

    private void showTgProxyDialog() {
        final Context appCtx = getApplicationContext();
        final boolean enabled = StormTgWsProxy.isEnabled(appCtx);
        final boolean running = StormTgWsProxy.isRunning();
        final String secret = "dd" + StormTgWsProxy.getSecretHex(appCtx);
        String stateStr = !enabled
                ? getString(R.string.qs_tg_state_off)
                : (running
                    ? getString(R.string.qs_tg_state_on, StormTgWsProxy.LISTEN_HOST, StormTgWsProxy.LISTEN_PORT, StormTgWsProxy.getActiveConnections())
                    : getString(R.string.qs_tg_state_starting));
        String msg = getString(
                R.string.qs_tg_dlg_body,
                stateStr,
                StormTgWsProxy.LISTEN_HOST,
                StormTgWsProxy.LISTEN_PORT,
                secret,
                StormTgWsProxy.getLastRoute());
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_tg_proxy)
                .setMessage(msg)
                .setPositiveButton(R.string.qs_tg_btn_connect, (d, w) -> {
                    if (!StormTgWsProxy.isEnabled(appCtx)) {
                        StormTgWsProxy.setEnabled(appCtx, true);
                    }
                    TgProxyService.startServiceSafe(appCtx);
                    executor.execute(() -> {
                        long deadline = System.currentTimeMillis() + 1500L;
                        while (System.currentTimeMillis() < deadline && !StormTgWsProxy.isRunning()) {
                            sleepQuietly(100L);
                        }
                        runOnUiThread(() -> {
                            if (isFinishing() || isDestroyed()) return;
                            try {
                                Intent it = new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(StormTgWsProxy.getTgProxyUri(appCtx)));
                                it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                                startActivity(it);
                            } catch (Throwable err) {
                                Toast.makeText(this, R.string.qs_tg_no_app, Toast.LENGTH_LONG).show();
                            }
                            refreshStateAsync();
                        });
                    });
                })
                .setNeutralButton(enabled ? R.string.qs_tg_btn_disable : R.string.qs_tg_btn_enable, (d, w) -> {
                    boolean next = !enabled;
                    StormTgWsProxy.setEnabled(appCtx, next);
                    TgProxyService.ensureSynced(appCtx);
                    Toast.makeText(this, next ? R.string.qs_tg_toast_on : R.string.qs_tg_toast_off, Toast.LENGTH_SHORT).show();
                    uiHandler.postDelayed(this::refreshStateAsync, 400L);
                })
                .setNegativeButton(R.string.common_close, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void showAfrDialog() {
        if (afrBusy.get()) {
            Toast.makeText(this, R.string.qs_toast_afr_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        String cur = SystemControlHal.getSysProp("persist.sys.afr_enable", "0");
        String curKey = ("1".equals(cur) || "2".equals(cur)) ? cur : "smooth";
        int checked = 0;
        for (int i = 0; i < AFR_KEYS.length; i++) {
            if (AFR_KEYS[i].equals(curKey)) {
                checked = i;
                break;
            }
        }
        String[] labels = getAfrLabels();
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_card_afr)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    final String target = AFR_KEYS[which];
                    final String label = labels[which];
                    dialog.dismiss();
                    applyAfrAsync(target, label);
                })
                .setNeutralButton(R.string.qs_btn_tv_settings,
                        (d, w) -> openDisplaySoundSettings(getString(R.string.qs_toast_open_afr_hint)))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void applyAfrAsync(final String targetKey, final String label) {
        if (!afrBusy.compareAndSet(false, true)) return;
        final String expectedProp = "smooth".equals(targetKey) ? "0" : targetKey;
        cardAfr.setValue(getString(R.string.qs_applying_fmt, label), WARNING);
        executor.execute(() -> {
            try {
            writeInternalText(FILE_AFR_REQ, targetKey);
            SystemControlHal.setProperty("persist.sys.afr_enable", expectedProp);
            SystemControlHal.setProperty("persist.storm.afr_user_override", "1");
            String after = SystemControlHal.getSysProp("persist.sys.afr_enable", "");
            long deadline = System.currentTimeMillis() + 5000L;
            while (System.currentTimeMillis() < deadline && !expectedProp.equals(after)) {
                sleepQuietly(350L);
                after = SystemControlHal.getSysProp("persist.sys.afr_enable", "");
            }
            final boolean verified = expectedProp.equals(after);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (verified) {
                    Toast.makeText(this, getString(R.string.qs_toast_applied_fmt, label), Toast.LENGTH_SHORT).show();
                } else {
                    openDisplaySoundSettings(getString(R.string.qs_toast_open_afr_hint));
                }
            });
            } finally {
                afrBusy.set(false);
            }
        });
    }

    private void showHdrDialog() {
        if (hdrBusy.get()) {
            Toast.makeText(this, R.string.qs_toast_hdr_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        String cur = SystemControlHal.getSysProp("persist.storm.hdr_mode", "adaptive");
        int checked = "always_hdr".equals(cur) ? 1 : 0;
        String[] labels = getHdrLabels();
        AlertDialog dlg = darkDialog()
                .setTitle(R.string.qs_dlg_hdr_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    final String key = HDR_KEYS[which];
                    final String label = labels[which];
                    dialog.dismiss();
                    applyHdrAsync(key, label);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void applyHdrAsync(final String key, final String label) {
        if (!hdrBusy.compareAndSet(false, true)) return;
        cardHdr.setValue(getString(R.string.qs_applying_hdr), WARNING);
        executor.execute(() -> {
            try {
            writeInternalText(FILE_HDR_REQ, key);
            long deadline = System.currentTimeMillis() + 5000L;
            String after = "";
            while (System.currentTimeMillis() < deadline) {
                sleepQuietly(350L);
                after = SystemControlHal.getSysProp("persist.storm.hdr_mode", "");
                if (key.equals(after)) break;
            }
            final boolean ok = key.equals(after);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                Toast.makeText(this,
                        getString(ok ? R.string.qs_toast_hdr_ok : R.string.qs_toast_hdr_sent, label),
                        Toast.LENGTH_SHORT).show();
            });
            } finally {
                hdrBusy.set(false);
            }
        });
    }

    private void toggleHdmiAwake() {
        if (!hdmiAwakeBusy.compareAndSet(false, true)) return;
        String cur = SystemControlHal.getSysProp("persist.sys.hdmi.keep_awake", "true");
        final String target = "false".equalsIgnoreCase(cur) ? "true" : "false";
        cardHdmiAwake.setValue(getString(R.string.qs_applying_hdmi_awake), WARNING);
        executor.execute(() -> {
            try {
            writeInternalText(FILE_HDMI_AWAKE_REQ, target);
            SystemControlHal.setProperty("persist.sys.hdmi.keep_awake", target);
            long deadline = System.currentTimeMillis() + 4500L;
            String after = SystemControlHal.getSysProp("persist.sys.hdmi.keep_awake", "");
            while (System.currentTimeMillis() < deadline && !target.equalsIgnoreCase(after)) {
                sleepQuietly(300L);
                after = SystemControlHal.getSysProp("persist.sys.hdmi.keep_awake", "");
            }
            final boolean ok = target.equalsIgnoreCase(after);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                String state = getString("true".equals(target) ? R.string.common_on : R.string.common_off);
                Toast.makeText(this,
                        ok ? getString(R.string.qs_toast_hdmi_awake, state) : getString(R.string.qs_toast_apply_err),
                        Toast.LENGTH_SHORT).show();
            });
            } finally {
                hdmiAwakeBusy.set(false);
            }
        });
    }

    private static boolean readCecVolumeEnabled(Context ctx) {
        try {
            return Settings.Global.getInt(ctx.getContentResolver(), "hdmi_control_volume_control_enabled", 0) != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean readAdbWifiEnabled(Context ctx) {
        try {
            String tcp = SystemControlHal.getSysProp("service.adb.tcp.port", "");
            if ("5555".equals(tcp)) return true;
            // Session-only ADB WiFi (service.adb.tcp.port resets cleanly on reboot)
            return Settings.Global.getInt(ctx.getContentResolver(), "adb_wifi_enabled", 0) != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void toggleCecVol() {
        if (!cecVolBusy.compareAndSet(false, true)) return;
        final Context appCtx = getApplicationContext();
        final boolean targetOn = !readCecVolumeEnabled(appCtx);
        cardCecVol.setValue(getString(R.string.qs_applying_cec_vol), WARNING);
        executor.execute(() -> {
            try {
            boolean saved = writeInternalText(FILE_CEC_VOL_REQ, targetOn ? "on" : "off");
            long deadline = System.currentTimeMillis() + 4500L;
            boolean after = readCecVolumeEnabled(appCtx);
            while (saved && System.currentTimeMillis() < deadline && after != targetOn) {
                sleepQuietly(300L);
                after = readCecVolumeEnabled(appCtx);
            }
            final boolean ok = saved && (after == targetOn);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                String state = getString(targetOn ? R.string.common_on : R.string.common_off);
                Toast.makeText(this,
                        ok ? getString(R.string.qs_toast_cec_vol, state) : getString(R.string.qs_toast_apply_err),
                        Toast.LENGTH_SHORT).show();
            });
            } finally {
                cecVolBusy.set(false);
            }
        });
    }

    private void toggleAdbWifi() {
        if (!adbWifiBusy.compareAndSet(false, true)) return;
        final Context appCtx = getApplicationContext();
        final boolean targetOn = !readAdbWifiEnabled(appCtx);
        cardAdbWifi.setValue(getString(R.string.qs_applying_adb_wifi), WARNING);
        executor.execute(() -> {
            try {
            boolean saved = writeInternalText(FILE_ADB_WIFI_REQ, targetOn ? "on" : "off");
            long deadline = System.currentTimeMillis() + 5000L;
            boolean after = readAdbWifiEnabled(appCtx);
            while (saved && System.currentTimeMillis() < deadline && after != targetOn) {
                sleepQuietly(350L);
                after = readAdbWifiEnabled(appCtx);
            }
            final boolean ok = saved && (after == targetOn);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                String state = getString(targetOn ? R.string.common_on : R.string.common_off);
                Toast.makeText(this,
                        ok ? getString(R.string.qs_toast_adb_wifi, state) : getString(R.string.qs_toast_apply_err),
                        Toast.LENGTH_SHORT).show();
            });
            } finally {
                adbWifiBusy.set(false);
            }
        });
    }

    private void toggleGameMode() {
        if (!gameBusy.compareAndSet(false, true)) {
            Toast.makeText(this, R.string.qs_toast_gm_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        executor.execute(() -> {
            final boolean targetOn = !isGameModeActive();
            final String reqVal = targetOn ? "on" : "off";
            final String expectToken = targetOn ? "state=on" : "state=off";
            runOnUiThread(() -> {
                if (!isFinishing() && !isDestroyed()) {
                    cardGameMode.setValue(getString(targetOn ? R.string.qs_gm_enabling : R.string.qs_gm_disabling), WARNING);
                }
            });
            try {
            if (!writeInternalText(FILE_GAME_REQ, reqVal)) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.qs_toast_gm_err, Toast.LENGTH_LONG).show();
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
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (ok) {
                    Toast.makeText(this,
                            targetOn ? R.string.qs_toast_gm_on : R.string.qs_toast_gm_off,
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(this, R.string.qs_toast_gm_timeout, Toast.LENGTH_LONG).show();
                }
            });
            } finally {
                gameBusy.set(false);
            }
        });
    }

    private void showDpiDialog() {
        if (dpiBusy.get()) {
            Toast.makeText(this, R.string.qs_toast_dpi_busy, Toast.LENGTH_SHORT).show();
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
        String[] labels = getDpiLabels();
        AlertDialog dlg = darkDialog()
                .setTitle(getString(R.string.qs_dlg_dpi_title, curDpi))
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    final String key = DPI_KEYS[which];
                    final String label = labels[which];
                    dialog.dismiss();
                    applyDpiAsync(key, label);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, hvPalette);
    }

    private void applyDpiAsync(final String key, final String label) {
        if (!dpiBusy.compareAndSet(false, true)) return;
        cardDpi.setValue(getString(R.string.qs_applying_fmt, label), WARNING);
        executor.execute(() -> {
            try {
            if (!writeInternalText(FILE_DPI_REQ, key)) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.qs_toast_dpi_save_err, Toast.LENGTH_LONG).show();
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
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                Toast.makeText(this,
                        ok ? getString(R.string.qs_toast_dpi_ok, label) : getString(R.string.qs_toast_dpi_timeout),
                        Toast.LENGTH_SHORT).show();
            });
            } finally {
                dpiBusy.set(false);
            }
        });
    }

    private void openTorrServeWebUi() {
        if (!torrBusy.compareAndSet(false, true)) {
            Toast.makeText(this, R.string.qs_toast_torr_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        cardTorrServe.setValue(getString(R.string.qs_torr_checking), WARNING);
        executor.execute(() -> {
            try {
            boolean reachable = isLocalPortOpen(8090, 350);
            if (!reachable) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        cardTorrServe.setValue(getString(R.string.qs_torr_starting), WARNING);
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
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                if (ready) {
                    openBrowserUri(Uri.parse("http://127.0.0.1:8090"));
                } else {
                    launchTorrServeAppFallback();
                }
            });
            } finally {
                torrBusy.set(false);
            }
        });
    }

    private void openBrowserUri(Uri uri) {
        Intent via = new Intent(Intent.ACTION_VIEW, uri);
        via.setPackage("mark.via");
        try {
            startActivity(via);
            return;
        } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.qs_toast_no_browser, Toast.LENGTH_LONG).show();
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
                Toast.makeText(this, R.string.qs_toast_torr_opened_app, Toast.LENGTH_LONG).show();
                return;
            } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
        Toast.makeText(this, R.string.qs_toast_torr_unreachable, Toast.LENGTH_LONG).show();
    }

    private void syncTimeNow() {
        if (!timeBusy.compareAndSet(false, true)) {
            Toast.makeText(this, R.string.qs_toast_time_busy, Toast.LENGTH_SHORT).show();
            return;
        }
        cardSyncTime.setValue(getString(R.string.qs_time_syncing), WARNING);
        final Context appCtx = getApplicationContext();
        executor.execute(() -> {
            try {
            boolean ok = TimeRegionSync.syncNow(appCtx, true);
            TimeRegionSync.scheduleJobs(appCtx, !ok);
            final String summary = TimeRegionSync.getStatusSummary(appCtx);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                refreshStateAsync();
                Toast.makeText(this,
                        getString(ok ? R.string.qs_toast_time_ok : R.string.qs_toast_time_err, summary),
                        Toast.LENGTH_LONG).show();
            });
            } finally {
                timeBusy.set(false);
            }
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
            Toast.makeText(this, R.string.qs_toast_display_err, Toast.LENGTH_LONG).show();
        }
    }

    private void openBtPairing() {
        try {
            Intent it = new Intent("com.google.android.intent.action.CONNECT_INPUT");
            it.putExtra("no_input_mode", true);
            startActivity(it);
            return;
        } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            Intent bt = new Intent(Settings.ACTION_BLUETOOTH_SETTINGS);
            startActivity(bt);
            Toast.makeText(this, R.string.qs_toast_bt_opened, Toast.LENGTH_LONG).show();
            return;
        } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        try {
            startActivity(new Intent(Settings.ACTION_SETTINGS));
            Toast.makeText(this, R.string.qs_toast_bt_settings_hint, Toast.LENGTH_LONG).show();
        } catch (Throwable t) {
            Toast.makeText(this, R.string.qs_toast_bt_unavailable, Toast.LENGTH_LONG).show();
        }
    }

    private String readZapretProfile() {
        String raw = readInternalText(FILE_ZAPRET_PROFILE).trim();
        for (String k : ZAPRET_KEYS) {
            if (k.equals(raw)) return k;
        }
        return "1";
    }

    private String zapretShortLabel(String key) {
        String[] shortLabels = getZapretShortLabels();
        for (int i = 0; i < ZAPRET_KEYS.length; i++) {
            if (ZAPRET_KEYS[i].equals(key)) {
                return shortLabels[i];
            }
        }
        return shortLabels[0];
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

    private String formatZapretState(String desiredProf, ZapretStatus st) {
        if ("off".equals(desiredProf) && (st.state.isEmpty() || "stopped".equals(st.state))) {
            return getString(R.string.qs_zapret_state_off);
        }
        if (!st.profile.isEmpty() && !desiredProf.equals(st.profile)) {
            return getString(R.string.qs_zapret_state_switching);
        }
        if ("running".equals(st.state)) {
            return (!st.pid.isEmpty() && !"0".equals(st.pid))
                    ? getString(R.string.qs_zapret_state_active_pid, st.pid)
                    : getString(R.string.qs_zapret_state_active);
        }
        if ("paused_vpn".equals(st.state)) {
            return getString(R.string.qs_zapret_state_paused_vpn);
        }
        if ("stopped".equals(st.state)) {
            return getString(R.string.qs_zapret_state_off);
        }
        if ("failed".equals(st.state)) {
            return getString(R.string.qs_zapret_state_failed);
        }
        return getString(R.string.qs_zapret_state_starting);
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
        try {
            File dir = getFilesDir();
            File tmp = new File(dir, name + ".tmp");
            File dst = new File(dir, name);
            try (FileOutputStream fos = new FileOutputStream(tmp)) {
                fos.write(text.getBytes(StandardCharsets.UTF_8));
                fos.flush();
            }
            if (!tmp.renameTo(dst)) {
                try (FileOutputStream fos = openFileOutput(name, Context.MODE_PRIVATE)) {
                    fos.write(text.getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                tmp.delete();
            }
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

    private String dpiLabelForValue(int dpi) {
        if (dpi == 240) return getString(R.string.qs_dpi_name_240);
        if (dpi == 213) return getString(R.string.qs_dpi_name_213);
        if (dpi == 192) return getString(R.string.qs_dpi_name_192);
        if (dpi == 160) return getString(R.string.qs_dpi_name_160);
        if (dpi == 280) return getString(R.string.qs_dpi_name_280);
        return getString(R.string.qs_dpi_name_custom);
    }

    private String getDisplayModeString() {
        try {
            DisplayManager dm = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
            Display d = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
            Display.Mode m = d != null ? d.getMode() : null;
            if (m != null) {
                return getString(R.string.qs_res_fmt,
                        m.getPhysicalWidth(), m.getPhysicalHeight(), m.getRefreshRate());
            }
        } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return getString(R.string.common_unknown);
    }

    private static String getLanIpAddress() {
        String vpnFallback = null;
        try {
            Enumeration<NetworkInterface> ifaces = NetworkInterface.getNetworkInterfaces();
            while (ifaces != null && ifaces.hasMoreElements()) {
                NetworkInterface nif = ifaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) continue;
                String name = nif.getName() != null ? nif.getName().toLowerCase(Locale.ROOT) : "";
                boolean isTunnel = name.startsWith("tun") || name.startsWith("wg")
                        || name.startsWith("awg") || name.startsWith("ppp") || name.startsWith("tap");
                Enumeration<InetAddress> addrs = nif.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress addr = addrs.nextElement();
                    if (!addr.isLoopbackAddress() && addr instanceof Inet4Address) {
                        if (!isTunnel) {
                            return addr.getHostAddress();
                        } else if (vpnFallback == null) {
                            vpnFallback = addr.getHostAddress();
                        }
                    }
                }
            }
        } catch (Throwable ignored) { android.util.Log.d("StormQs", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        return vpnFallback;
    }

    private int dp(int v) {
        return StormHyperVelvetTheme.dp(this, v);
    }
}
