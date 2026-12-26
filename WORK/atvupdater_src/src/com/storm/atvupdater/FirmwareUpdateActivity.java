package com.storm.atvupdater;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 10-foot Slate/Sky TV UI for checking, downloading, verifying, and installing STORM Virtual A/B OTA updates.
 */
public class FirmwareUpdateActivity extends Activity {
    private static final int BG_DARK = Color.parseColor("#0B1220");
    private static final int SURFACE = Color.parseColor("#131C31");
    private static final int ACCENT = Color.parseColor("#38BDF8");
    private static final int TEXT_PRIMARY = Color.parseColor("#F1F5F9");
    private static final int TEXT_SECONDARY = Color.parseColor("#94A3B8");
    private static final int SUCCESS = Color.parseColor("#22C55E");
    private static final int WARNING = Color.parseColor("#F59E0B");
    private static final int DANGER = Color.parseColor("#EF4444");

    private TextView txtHeadline;
    private TextView txtMeta;
    private TextView txtChangelog;
    private TextView txtStatus;
    private ProgressBar progressBar;
    private Button btnPrimary;
    private Button btnSecondary;
    private Button btnSkip;

    private FirmwareOtaManager.FirmwareManifest activeManifest;
    private boolean readyReboot = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        loadState(true);
    }

    @Override
    public void onBackPressed() {
        if (FirmwareOtaManager.isInstallRunning()) {
            Toast.makeText(this, R.string.fw_toast_installing, Toast.LENGTH_SHORT).show();
            return;
        }
        super.onBackPressed();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG_DARK);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(56), dp(36), dp(56), dp(36));

        TextView title = new TextView(this);
        title.setText(R.string.fw_update_title);
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        txtMeta = new TextView(this);
        txtMeta.setTextColor(ACCENT);
        txtMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtMeta.setPadding(0, dp(8), 0, dp(18));
        root.addView(txtMeta);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(SURFACE);
        cardBg.setCornerRadius(dp(12));
        cardBg.setStroke(dp(1), Color.parseColor("#1E293B"));
        card.setBackground(cardBg);
        card.setPadding(dp(24), dp(20), dp(24), dp(20));

        txtHeadline = new TextView(this);
        txtHeadline.setTextColor(TEXT_PRIMARY);
        txtHeadline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        txtHeadline.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(txtHeadline);

        txtChangelog = new TextView(this);
        txtChangelog.setTextColor(TEXT_SECONDARY);
        txtChangelog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtChangelog.setLineSpacing(dp(3), 1.0f);
        txtChangelog.setPadding(0, dp(12), 0, dp(12));
        card.addView(txtChangelog);

        TextView safety = new TextView(this);
        safety.setText(getString(R.string.fw_safety_note, FirmwareOtaManager.getTargetSlot()));
        safety.setTextColor(SUCCESS);
        safety.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        card.addView(safety);

        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        pbLp.topMargin = dp(20);
        root.addView(progressBar, pbLp);

        txtStatus = new TextView(this);
        txtStatus.setTextColor(TEXT_SECONDARY);
        txtStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtStatus.setPadding(0, dp(12), 0, dp(20));
        root.addView(txtStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.START);

        btnPrimary = makeBtn(getString(R.string.fw_btn_check_now), ACCENT);
        btnSecondary = makeBtn(getString(R.string.fw_btn_later), TEXT_PRIMARY);
        btnSkip = makeBtn(getString(R.string.fw_btn_skip), TEXT_SECONDARY);

        btnRow.addView(btnPrimary, marginEnd(dp(12)));
        btnRow.addView(btnSecondary, marginEnd(dp(12)));
        btnRow.addView(btnSkip);
        root.addView(btnRow);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void loadState(boolean checkOnline) {
        String curVer = FirmwareOtaManager.getCurrentVersion();
        String curSlot = FirmwareOtaManager.getCurrentSlot();
        int curBuild = FirmwareOtaManager.getCurrentBuildNum();
        txtMeta.setText(getString(R.string.fw_meta_installed, curVer, curBuild, curSlot));

        FirmwareOtaManager.OtaStatus existing = FirmwareOtaManager.readStatus(this);
        if (existing != null && "ready_reboot".equals(existing.phase)) {
            readyReboot = true;
            showReadyReboot(getString(R.string.fw_ready_reboot_status, existing.slotTarget));
            return;
        }

        FirmwareOtaManager.FirmwareManifest cached = FirmwareOtaManager.getCachedManifest(this);
        if (cached != null && cached.buildNum > curBuild && curBuild >= cached.minBuildNum) {
            showUpdateAvailable(cached);
        } else {
            showUpToDate(checkOnline ? getString(R.string.fw_status_checking) : null);
        }

        if (checkOnline && !FirmwareOtaManager.isInstallRunning()) {
            new Thread(() -> {
                final FirmwareOtaManager.FirmwareManifest latest = FirmwareOtaManager.checkSilently(getApplicationContext(), false);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || FirmwareOtaManager.isInstallRunning() || readyReboot) return;
                    if (latest != null && latest.buildNum > curBuild && curBuild >= latest.minBuildNum) {
                        showUpdateAvailable(latest);
                    } else if (latest != null) {
                        showUpToDate(getString(R.string.fw_status_latest, curVer, curSlot));
                    } else {
                        showUpToDate(getString(R.string.fw_status_unreachable));
                    }
                });
            }, "StormFwCheckUi").start();
        }
    }

    private void showUpToDate(String status) {
        activeManifest = null;
        progressBar.setVisibility(View.GONE);
        txtHeadline.setText(R.string.fw_headline_none);
        txtChangelog.setText(getString(R.string.fw_desc_none, FirmwareOtaManager.getCurrentVersion()));
        txtStatus.setText(status != null ? status : getString(R.string.fw_status_up_to_date));
        txtStatus.setTextColor(SUCCESS);

        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_check_again);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> loadState(true));

        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_close);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.GONE);
        btnPrimary.requestFocus();
    }

    private void showUpdateAvailable(final FirmwareOtaManager.FirmwareManifest m) {
        activeManifest = m;
        progressBar.setVisibility(View.GONE);
        double sizeMb = m.payloadSize / 1_048_576.0;
        txtHeadline.setText(getString(R.string.fw_headline_available, m.version, sizeMb));
        String datePart = (m.releasedAt != null && !m.releasedAt.isEmpty())
                ? getString(R.string.fw_date_prefix, m.releasedAt)
                : "";
        String localizedChangelog = m.getLocalizedChangelog();
        txtChangelog.setText(datePart + (localizedChangelog.isEmpty()
                ? getString(R.string.fw_default_changelog)
                : localizedChangelog));
        txtStatus.setText(getString(R.string.fw_status_ready_dl, FirmwareOtaManager.getTargetSlot()));
        txtStatus.setTextColor(ACCENT);

        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_update_now);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> beginInstall(m));

        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.fw_btn_later);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.VISIBLE);
        btnSkip.setText(R.string.fw_btn_skip);
        btnSkip.setOnClickListener(v -> {
            FirmwareOtaManager.skipBuild(getApplicationContext(), m.buildNum);
            Toast.makeText(this, getString(R.string.fw_toast_skipped, m.version), Toast.LENGTH_SHORT).show();
            finish();
        });
        btnPrimary.requestFocus();
    }

    private void beginInstall(final FirmwareOtaManager.FirmwareManifest m) {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(1);
        txtStatus.setTextColor(WARNING);
        txtStatus.setText(R.string.fw_status_preparing);

        btnPrimary.setVisibility(View.GONE);
        btnSkip.setVisibility(View.GONE);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_cancel);
        btnSecondary.setOnClickListener(v -> {
            btnSecondary.setEnabled(false);
            FirmwareOtaManager.requestCancel(getApplicationContext());
        });
        btnSecondary.requestFocus();

        FirmwareOtaManager.startDownloadAndApply(getApplicationContext(), m, (pct, msg, done, ok, isReadyReboot) ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    progressBar.setProgress(Math.max(0, Math.min(100, pct)));
                    txtStatus.setText(msg);
                    if (!done) {
                        txtStatus.setTextColor(WARNING);
                        return;
                    }
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    btnSecondary.setEnabled(true);
                    if (ok && isReadyReboot) {
                        readyReboot = true;
                        showReadyReboot(msg);
                    } else {
                        txtStatus.setTextColor(DANGER);
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText(R.string.common_retry);
                        btnPrimary.setEnabled(true);
                        btnPrimary.setOnClickListener(v -> beginInstall(m));
                        btnSecondary.setText(R.string.common_close);
                        btnSecondary.setOnClickListener(v -> finish());
                        btnPrimary.requestFocus();
                    }
                }));
    }

    private void showReadyReboot(String msg) {
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(100);
        txtHeadline.setText(R.string.fw_headline_installed);
        txtStatus.setText(msg);
        txtStatus.setTextColor(SUCCESS);

        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_reboot_now);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> {
            btnPrimary.setEnabled(false);
            txtStatus.setText(getString(R.string.fw_status_rebooting, FirmwareOtaManager.getTargetSlot()));
            FirmwareOtaManager.requestReboot(getApplicationContext());
        });

        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.fw_btn_reboot_later);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.GONE);
        btnPrimary.requestFocus();
    }

    private Button makeBtn(String text, int textColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setPadding(dp(22), dp(12), dp(22), dp(12));
        b.setBackgroundResource(R.drawable.item_bg);
        b.setFocusable(true);
        return b;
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
}
