package com.storm.atvupdater;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.os.Bundle;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 10-foot STORM HYPER VELVET 2.0.0 TV UI for checking, downloading, verifying, and installing
 * STORM Virtual A/B OTA updates over the air, via custom HTTPS mirror, or offline from USB/storage.
 */
public class FirmwareUpdateActivity extends Activity {
    private EcosystemProfileStore.Profile profile;
    private StormHyperVelvetTheme.ThemePalette palette;
    private StormHyperVelvetTheme.AccentSpec accent;

    private TextView txtHeadline;
    private TextView txtMeta;
    private TextView txtChangelog;
    private TextView txtStatus;
    private ProgressBar progressBar;
    private Button btnPrimary;
    private Button btnSecondary;
    private Button btnSkip;
    private LinearLayout bypassRow;
    private Button btnLocalOta;
    private Button btnMirror;
    private Button btnDiag;

    private final ExecutorService bgExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "StormFwUiBg");
        th.setDaemon(true);
        return th;
    });
    private String appliedSig = "";
    private FirmwareOtaManager.ProgressListener activeProgressListener = null;
    private FirmwareOtaManager.FirmwareManifest activeManifest;
    private boolean readyReboot = false;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(StormHyperVelvetTheme.wrapLocaleContext(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        profile = EcosystemProfileStore.load(this);
        appliedSig = profile.signature();
        palette = profile.palette();
        accent = profile.accentSpec();
        buildUi();
        if (FirmwareOtaManager.isInstallRunning()) {
            attachRunningInstallUi();
        } else {
            loadState(true);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!EcosystemProfileStore.load(this).signature().equals(appliedSig)) {
            recreate();
        }
    }

    @Override
    protected void onDestroy() {
        FirmwareOtaManager.detachActiveListener(activeProgressListener);
        activeProgressListener = null;
        bgExecutor.shutdownNow();
        super.onDestroy();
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
        scroll.setBackgroundColor(palette.bg);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(56), dp(32), dp(56), dp(32));

        TextView title = new TextView(this);
        title.setText(R.string.fw_update_title);
        title.setTextColor(palette.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        title.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        root.addView(title);

        txtMeta = new TextView(this);
        txtMeta.setTextColor(accent.readableAccentText(palette));
        txtMeta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtMeta.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        txtMeta.setPadding(0, dp(8), 0, dp(16));
        root.addView(txtMeta);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(StormHyperVelvetTheme.makeFacetCardStatic(this, palette, 8));
        card.setPadding(dp(24), dp(18), dp(24), dp(18));

        txtHeadline = new TextView(this);
        txtHeadline.setTextColor(palette.text);
        txtHeadline.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        txtHeadline.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        card.addView(txtHeadline);

        txtChangelog = new TextView(this);
        txtChangelog.setTextColor(palette.muted);
        txtChangelog.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtChangelog.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, false));
        txtChangelog.setLineSpacing(dp(3), 1.0f);
        txtChangelog.setPadding(0, dp(10), 0, dp(10));
        card.addView(txtChangelog);

        TextView safety = new TextView(this);
        safety.setText(getString(R.string.fw_safety_note, FirmwareOtaManager.getTargetSlot()));
        safety.setTextColor(palette.successColor());
        safety.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        safety.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        card.addView(safety);

        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(12));
        pbLp.topMargin = dp(18);
        root.addView(progressBar, pbLp);

        txtStatus = new TextView(this);
        txtStatus.setTextColor(palette.muted);
        txtStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        txtStatus.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        txtStatus.setPadding(0, dp(12), 0, dp(16));
        root.addView(txtStatus);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        btnRow.setGravity(Gravity.START);

        btnPrimary = makeJewelBtn(getString(R.string.fw_btn_check_now), accent.btnTop, accent.btnBot);
        btnSecondary = makeNeutralBtn(getString(R.string.fw_btn_later));
        btnSkip = makeNeutralBtn(getString(R.string.fw_btn_skip));

        btnRow.addView(btnPrimary, marginEnd(dp(12)));
        btnRow.addView(btnSecondary, marginEnd(dp(12)));
        btnRow.addView(btnSkip);
        root.addView(btnRow);

        bypassRow = new LinearLayout(this);
        bypassRow.setOrientation(LinearLayout.HORIZONTAL);
        bypassRow.setGravity(Gravity.START);
        LinearLayout.LayoutParams brLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        brLp.topMargin = dp(14);

        btnLocalOta = makeNeutralBtn(getString(R.string.fw_btn_local_ota));
        btnLocalOta.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            openLocalOtaDialog();
        });
        btnMirror = makeNeutralBtn(getString(R.string.fw_btn_mirror));
        btnMirror.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            openMirrorDialog();
        });
        btnDiag = makeNeutralBtn(getString(R.string.fw_btn_diag));
        btnDiag.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            openDiagnosticsDialog();
        });

        bypassRow.addView(btnLocalOta, marginEnd(dp(12)));
        bypassRow.addView(btnMirror, marginEnd(dp(12)));
        bypassRow.addView(btnDiag);
        root.addView(bypassRow, brLp);

        scroll.addView(root);
        setContentView(scroll);
    }

    private void setBypassControlsEnabled(boolean enabled) {
        if (bypassRow != null) {
            bypassRow.setVisibility(enabled ? View.VISIBLE : View.GONE);
        }
    }

    private void attachRunningInstallUi() {
        String curVer = FirmwareOtaManager.getCurrentVersion();
        String curSlot = FirmwareOtaManager.getCurrentSlot();
        int curBuild = FirmwareOtaManager.getCurrentBuildNum();
        txtMeta.setText(getString(R.string.fw_meta_installed, curVer, curBuild, curSlot));
        FirmwareOtaManager.FirmwareManifest cached = FirmwareOtaManager.getCachedManifest(this);
        activeManifest = cached;
        if (cached != null) {
            double sizeMb = cached.payloadSize / 1_048_576.0;
            txtHeadline.setText(getString(R.string.fw_headline_available, cached.version, sizeMb));
            txtChangelog.setText(cached.getLocalizedChangelog());
        } else {
            txtHeadline.setText(R.string.fw_update_title);
            txtChangelog.setText(R.string.fw_default_changelog);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        progressBar.setVisibility(View.VISIBLE);
        setBypassControlsEnabled(false);
        btnPrimary.setVisibility(View.GONE);
        btnSkip.setVisibility(View.GONE);
        btnSecondary.setVisibility(View.VISIBLE);
        styleDangerBtn(btnSecondary);
        btnSecondary.setText(R.string.common_cancel);
        btnSecondary.setEnabled(true);
        btnSecondary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            btnSecondary.setEnabled(false);
            final android.content.Context appCtx = getApplicationContext();
            bgExecutor.execute(() -> FirmwareOtaManager.requestCancel(appCtx));
        });
        btnSecondary.requestFocus();
        FirmwareOtaManager.attachActiveListener(makeProgressListener(cached, null));
    }

    private void loadState(boolean checkOnline) {
        String curVer = FirmwareOtaManager.getCurrentVersion();
        String curSlot = FirmwareOtaManager.getCurrentSlot();
        int curBuild = FirmwareOtaManager.getCurrentBuildNum();
        boolean hasCert = FirmwareOtaManager.hasStormOtaCert();
        txtMeta.setText(getString(R.string.fw_meta_installed, curVer, curBuild, curSlot));
        setBypassControlsEnabled(true);

        FirmwareOtaManager.OtaStatus existing = FirmwareOtaManager.readStatus(this);
        if (existing != null && "ready_reboot".equals(existing.phase)) {
            readyReboot = true;
            showReadyReboot(getString(R.string.fw_ready_reboot_status, existing.slotTarget));
            return;
        }

        if (!hasCert) {
            showUsbRequired(curVer, curBuild, 25);
            return;
        }

        FirmwareOtaManager.FirmwareManifest cached = FirmwareOtaManager.getCachedManifest(this);
        if (cached != null && curBuild < cached.minBuildNum) {
            showUsbRequired(curVer, curBuild, cached.minBuildNum);
        } else if (cached != null && cached.buildNum > curBuild) {
            showUpdateAvailable(cached);
            if (existing != null && "error".equals(existing.phase)
                    && existing.error != null && !existing.error.isEmpty()) {
                txtStatus.setText(existing.error);
                txtStatus.setTextColor(palette.dangerColor());
            }
        } else if (existing != null && "error".equals(existing.phase)
                && existing.error != null && !existing.error.isEmpty()) {
            showUpToDate(existing.error, true);
        } else {
            showUpToDate(checkOnline ? getString(R.string.fw_status_checking) : null, false);
        }

        if (checkOnline && !FirmwareOtaManager.isInstallRunning()) {
            bgExecutor.execute(() -> {
                final FirmwareOtaManager.FirmwareManifest latest =
                        FirmwareOtaManager.checkSilently(getApplicationContext(), false);
                final String netErr = FirmwareOtaManager.getLastNetworkError();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed() || FirmwareOtaManager.isInstallRunning() || readyReboot) return;
                    if (latest != null && curBuild < latest.minBuildNum) {
                        showUsbRequired(curVer, curBuild, latest.minBuildNum);
                    } else if (latest != null && latest.buildNum > curBuild) {
                        showUpdateAvailable(latest);
                    } else if (latest != null) {
                        showUpToDate(getString(R.string.fw_status_latest, curVer, curSlot), false);
                    } else {
                        String msg = (netErr != null && !netErr.isEmpty())
                                ? getString(R.string.fw_status_unreachable_detail, netErr)
                                : getString(R.string.fw_status_unreachable);
                        showUpToDate(msg, true);
                    }
                });
            });
        }
    }

    private void showUsbRequired(String curVer, int curBuild, int minBuild) {
        activeManifest = null;
        progressBar.setVisibility(View.GONE);
        setBypassControlsEnabled(true);
        txtHeadline.setText(R.string.fw_headline_usb_required);
        txtChangelog.setText(getString(R.string.fw_desc_usb_required, curVer, curBuild, minBuild));
        txtStatus.setText(R.string.fw_status_usb_required);
        txtStatus.setTextColor(palette.warningColor());

        stylePrimaryBtn(btnPrimary);
        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_diag);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> openDiagnosticsDialog());

        styleNeutralBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_close);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.GONE);
        btnPrimary.requestFocus();
    }

    private void showUpToDate(String status, boolean isError) {
        activeManifest = null;
        progressBar.setVisibility(View.GONE);
        setBypassControlsEnabled(true);
        txtHeadline.setText(R.string.fw_headline_none);
        txtChangelog.setText(getString(R.string.fw_desc_none, FirmwareOtaManager.getCurrentVersion()));
        txtStatus.setText(status != null ? status : getString(R.string.fw_status_up_to_date));
        txtStatus.setTextColor(isError ? palette.dangerColor() : palette.successColor());

        stylePrimaryBtn(btnPrimary);
        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_check_again);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            loadState(true);
        });

        styleNeutralBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_close);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.GONE);
        btnPrimary.requestFocus();
    }

    private void showUpdateAvailable(final FirmwareOtaManager.FirmwareManifest m) {
        activeManifest = m;
        progressBar.setVisibility(View.GONE);
        setBypassControlsEnabled(true);
        double sizeMb = m.payloadSize / 1_048_576.0;
        txtHeadline.setText(getString(R.string.fw_headline_available, m.version, sizeMb));
        String datePart = (m.releasedAt != null && !m.releasedAt.isEmpty())
                ? getString(R.string.fw_date_prefix, m.releasedAt)
                : "";
        String localizedChangelog = m.getLocalizedChangelog();
        String rawLog = datePart + (localizedChangelog.isEmpty()
                ? getString(R.string.fw_default_changelog)
                : localizedChangelog);
        txtChangelog.setText(formatChangelogMarkdown(rawLog));
        txtStatus.setText(getString(R.string.fw_status_ready_dl, FirmwareOtaManager.getTargetSlot()));
        txtStatus.setTextColor(accent.readableAccentText(palette));

        styleEmeraldBtn(btnPrimary);
        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_update_now);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, true);
            beginInstall(m);
        });

        styleNeutralBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.fw_btn_later);
        btnSecondary.setOnClickListener(v -> finish());

        styleNeutralBtn(btnSkip);
        btnSkip.setVisibility(View.VISIBLE);
        btnSkip.setText(R.string.fw_btn_skip);
        btnSkip.setOnClickListener(v -> {
            FirmwareOtaManager.skipBuild(getApplicationContext(), m.buildNum);
            Toast.makeText(this, getString(R.string.fw_toast_skipped, m.version), Toast.LENGTH_SHORT).show();
            finish();
        });
        btnPrimary.requestFocus();
    }

    private void openLocalOtaDialog() {
        if (!FirmwareOtaManager.hasStormOtaCert()) {
            showUsbRequired(FirmwareOtaManager.getCurrentVersion(), FirmwareOtaManager.getCurrentBuildNum(), 25);
            return;
        }
        AlertDialog scanning = StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.fw_local_title)
                .setMessage(R.string.fw_local_scanning)
                .setCancelable(false)
                .show();
        bgExecutor.execute(() -> {
            final List<FirmwareOtaManager.LocalOtaCandidate> list =
                    FirmwareOtaManager.scanLocalOta(getApplicationContext());
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    try { if (scanning.isShowing()) scanning.dismiss(); } catch (Throwable err) { android.util.Log.d("StormFwUi", "dismiss: " + err.getMessage()); }
                    return;
                }
                try { if (scanning.isShowing()) scanning.dismiss(); } catch (Throwable err) { android.util.Log.d("StormFwUi", "dismiss: " + err.getMessage()); }
                if (list.isEmpty()) {
                    AlertDialog emptyDlg = StormHyperVelvetTheme.themedDialog(this, palette)
                            .setTitle(R.string.fw_local_title)
                            .setMessage(R.string.fw_local_none)
                            .setPositiveButton(R.string.fw_local_btn_rescan, (d, w) -> openLocalOtaDialog())
                            .setNegativeButton(R.string.common_close, null)
                            .show();
                    StormHyperVelvetTheme.stylePrismDialog(emptyDlg, palette);
                    return;
                }
                String[] labels = new String[list.size()];
                for (int i = 0; i < list.size(); i++) {
                    FirmwareOtaManager.LocalOtaCandidate c = list.get(i);
                    labels[i] = getString(R.string.fw_local_item, c.name, c.size / 1_048_576.0, c.parts);
                }
                AlertDialog pickDlg = StormHyperVelvetTheme.themedDialog(this, palette)
                        .setTitle(R.string.fw_local_title)
                        .setItems(labels, (d, which) -> confirmLocalInstall(list.get(which)))
                        .setNeutralButton(R.string.fw_local_btn_rescan, (d, w) -> openLocalOtaDialog())
                        .setNegativeButton(R.string.common_cancel, null)
                        .show();
                StormHyperVelvetTheme.stylePrismDialog(pickDlg, palette);
            });
        });
    }

    private void confirmLocalInstall(final FirmwareOtaManager.LocalOtaCandidate cand) {
        StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.fw_local_title)
                .setMessage(getString(R.string.fw_local_confirm, cand.name, FirmwareOtaManager.getTargetSlot()))
                .setPositiveButton(R.string.fw_local_btn_install, (d, w) -> beginLocalInstall(cand))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void beginLocalInstall(final FirmwareOtaManager.LocalOtaCandidate cand) {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setBypassControlsEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(2);
        txtHeadline.setText(cand.name);
        txtStatus.setTextColor(palette.warningColor());
        txtStatus.setText(getString(R.string.ota_op_staging_local, 2));

        btnPrimary.setVisibility(View.GONE);
        btnSkip.setVisibility(View.GONE);
        styleDangerBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_cancel);
        btnSecondary.setEnabled(true);
        btnSecondary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            btnSecondary.setEnabled(false);
            final android.content.Context appCtx = getApplicationContext();
            bgExecutor.execute(() -> FirmwareOtaManager.requestCancel(appCtx));
        });
        btnSecondary.requestFocus();

        FirmwareOtaManager.startLocalApply(getApplicationContext(), cand, makeProgressListener(null, cand));
    }

    private void openMirrorDialog() {
        final String[] modes = {
                FirmwareOtaManager.MIRROR_AUTO,
                FirmwareOtaManager.MIRROR_GITHUB_FIRST,
                FirmwareOtaManager.MIRROR_SGW_ONLY,
                FirmwareOtaManager.MIRROR_GITHUB_ONLY
        };
        final String[] labels = {
                getString(R.string.fw_mirror_auto),
                getString(R.string.fw_mirror_github),
                getString(R.string.fw_mirror_sgw_only),
                getString(R.string.fw_mirror_gh_only)
        };
        String cur = FirmwareOtaManager.getMirrorMode(this);
        int checked = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i].equals(cur)) checked = i;
        }
        StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.fw_mirror_title)
                .setSingleChoiceItems(labels, checked, (d, which) -> {
                    FirmwareOtaManager.setMirrorMode(getApplicationContext(), modes[which]);
                    d.dismiss();
                    Toast.makeText(this, R.string.fw_mirror_saved, Toast.LENGTH_SHORT).show();
                    loadState(true);
                })
                .setNeutralButton(R.string.fw_mirror_custom_btn, (d, w) -> openCustomUrlDialog())
                .setNegativeButton(R.string.common_close, null)
                .show();
    }

    private void openCustomUrlDialog() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        input.setHint(R.string.fw_mirror_custom_hint);
        input.setText(FirmwareOtaManager.getCustomManifestUrl(this));
        StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.fw_mirror_custom_btn)
                .setView(input)
                .setPositiveButton(android.R.string.ok, (d, w) -> {
                    String val = input.getText() != null ? input.getText().toString().trim() : "";
                    if (!FirmwareOtaManager.setCustomManifestUrl(getApplicationContext(), val)) {
                        Toast.makeText(this, R.string.fw_mirror_bad_url, Toast.LENGTH_LONG).show();
                        return;
                    }
                    Toast.makeText(this, R.string.fw_mirror_saved, Toast.LENGTH_SHORT).show();
                    loadState(true);
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void openDiagnosticsDialog() {
        final android.content.Context appCtx = getApplicationContext();
        final AlertDialog loading = StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.fw_diag_title)
                .setMessage(R.string.common_loading)
                .setCancelable(true)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(loading, palette);
        bgExecutor.execute(() -> {
            FirmwareOtaManager.requestDiagRefresh(appCtx);
            try {
                Thread.sleep(450L);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            final String info = FirmwareOtaManager.getDiagnosticsText(appCtx);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    try { if (loading.isShowing()) loading.dismiss(); } catch (Throwable err) { android.util.Log.d("StormFwUi", "dismiss: " + err.getMessage()); }
                    return;
                }
                try { if (loading.isShowing()) loading.dismiss(); } catch (Throwable err) { android.util.Log.d("StormFwUi", "dismiss: " + err.getMessage()); }
                AlertDialog dlg = StormHyperVelvetTheme.themedDialog(this, palette)
                        .setTitle(R.string.fw_diag_title)
                        .setMessage(info)
                        .setNeutralButton(R.string.qs_card_service_reboot, (d, w) -> openServiceRebootDialog())
                        .setPositiveButton(R.string.common_close, null)
                        .show();
                StormHyperVelvetTheme.stylePrismDialog(dlg, palette);
            });
        });
    }

    private void openServiceRebootDialog() {
        final String[] labels = {
                getString(R.string.qs_reboot_normal),
                getString(R.string.qs_reboot_usb_burn),
                getString(R.string.qs_reboot_recovery)
        };
        AlertDialog dlg = StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.qs_dlg_reboot_title)
                .setItems(labels, (d, which) -> confirmServiceReboot(which))
                .setNegativeButton(R.string.common_cancel, null)
                .show();
        StormHyperVelvetTheme.stylePrismDialog(dlg, palette);
    }

    private void confirmServiceReboot(final int mode) {
        int msgRes = mode == 1 ? R.string.qs_reboot_confirm_usb
                : (mode == 2 ? R.string.qs_reboot_confirm_recovery : R.string.qs_reboot_confirm_normal);
        AlertDialog dlg = StormHyperVelvetTheme.themedDialog(this, palette)
                .setTitle(R.string.qs_dlg_reboot_title)
                .setMessage(msgRes)
                .setPositiveButton(R.string.qs_btn_reboot_go, (d, w) -> {
                    final android.content.Context appCtx = getApplicationContext();
                    bgExecutor.execute(() -> {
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
        StormHyperVelvetTheme.stylePrismDialog(dlg, palette);
    }

    private FirmwareOtaManager.ProgressListener makeProgressListener(
            final FirmwareOtaManager.FirmwareManifest m,
            final FirmwareOtaManager.LocalOtaCandidate localCand) {
        FirmwareOtaManager.ProgressListener l = (pct, msg, done, ok, isReadyReboot) ->
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    progressBar.setProgress(Math.max(0, Math.min(100, pct)));
                    txtStatus.setText(msg);
                    if (!done) {
                        txtStatus.setTextColor(palette.warningColor());
                        return;
                    }
                    getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    btnSecondary.setEnabled(true);
                    if (ok && isReadyReboot) {
                        readyReboot = true;
                        showReadyReboot(msg);
                    } else {
                        setBypassControlsEnabled(true);
                        txtStatus.setTextColor(palette.dangerColor());
                        stylePrimaryBtn(btnPrimary);
                        btnPrimary.setVisibility(View.VISIBLE);
                        btnPrimary.setText(R.string.common_retry);
                        btnPrimary.setEnabled(true);
                        btnPrimary.setOnClickListener(v -> {
                            if (localCand != null) beginLocalInstall(localCand);
                            else if (m != null) beginInstall(m);
                            else loadState(true);
                        });
                        styleNeutralBtn(btnSecondary);
                        btnSecondary.setText(R.string.common_close);
                        btnSecondary.setOnClickListener(v -> finish());
                        btnPrimary.requestFocus();
                    }
                });
        activeProgressListener = l;
        return l;
    }

    private void beginInstall(final FirmwareOtaManager.FirmwareManifest m) {
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setBypassControlsEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(1);
        txtStatus.setTextColor(palette.warningColor());
        txtStatus.setText(R.string.fw_status_preparing);

        btnPrimary.setVisibility(View.GONE);
        btnSkip.setVisibility(View.GONE);
        styleDangerBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.common_cancel);
        btnSecondary.setEnabled(true);
        btnSecondary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            btnSecondary.setEnabled(false);
            final android.content.Context appCtx = getApplicationContext();
            bgExecutor.execute(() -> FirmwareOtaManager.requestCancel(appCtx));
        });
        btnSecondary.requestFocus();

        FirmwareOtaManager.startDownloadAndApply(getApplicationContext(), m, makeProgressListener(m, null));
    }

    private void showReadyReboot(String msg) {
        setBypassControlsEnabled(false);
        progressBar.setVisibility(View.VISIBLE);
        progressBar.setProgress(100);
        txtHeadline.setText(R.string.fw_headline_installed);
        txtStatus.setText(msg);
        txtStatus.setTextColor(palette.successColor());

        styleEmeraldBtn(btnPrimary);
        btnPrimary.setVisibility(View.VISIBLE);
        btnPrimary.setText(R.string.fw_btn_reboot_now);
        btnPrimary.setEnabled(true);
        btnPrimary.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, true);
            btnPrimary.setEnabled(false);
            txtStatus.setText(getString(R.string.fw_status_rebooting, FirmwareOtaManager.getTargetSlot()));
            final android.content.Context appCtx = getApplicationContext();
            bgExecutor.execute(() -> {
                final boolean sent = FirmwareOtaManager.requestReboot(appCtx);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        if (!sent) btnPrimary.setEnabled(true);
                        Toast.makeText(appCtx, sent ? R.string.qs_toast_rebooting : R.string.ota_err_ipc, Toast.LENGTH_SHORT).show();
                    }
                });
            });
        });

        styleNeutralBtn(btnSecondary);
        btnSecondary.setVisibility(View.VISIBLE);
        btnSecondary.setText(R.string.fw_btn_reboot_later);
        btnSecondary.setOnClickListener(v -> finish());

        btnSkip.setVisibility(View.GONE);
        btnPrimary.requestFocus();
    }

    private Button makeJewelBtn(String text, int topColor, int botColor) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        b.setPadding(dp(20), dp(12), dp(20), dp(12));
        b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(this, palette, topColor, botColor, 6));
        b.setFocusable(true);
        return b;
    }

    private Button makeNeutralBtn(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(palette.text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        b.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        b.setPadding(dp(20), dp(12), dp(20), dp(12));
        b.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, palette, accent, 6));
        b.setFocusable(true);
        return b;
    }

    private void stylePrimaryBtn(Button b) {
        b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(this, palette, accent.btnTop, accent.btnBot, 6));
    }

    private void styleEmeraldBtn(Button b) {
        b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(
                this, palette, StormHyperVelvetTheme.SEM_EMERALD_TOP, StormHyperVelvetTheme.SEM_EMERALD_BOT, 6));
    }

    private void styleDangerBtn(Button b) {
        b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(
                this, palette, StormHyperVelvetTheme.SEM_DANGER_TOP, StormHyperVelvetTheme.SEM_DANGER_BOT, 6));
    }

    private static CharSequence formatChangelogMarkdown(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String[] lines = raw.split("\\r?\\n");
        StringBuilder html = new StringBuilder();
        for (String ln : lines) {
            String esc = android.text.TextUtils.htmlEncode(ln.trim());
            if (esc.isEmpty()) {
                html.append("<br/>");
            } else if (esc.startsWith("#")) {
                html.append("<b>").append(esc.replaceFirst("^#+\\s*", "")).append("</b><br/>");
            } else if (esc.startsWith("- ")) {
                html.append("&#8226; ").append(esc.substring(2)).append("<br/>");
            } else {
                html.append(esc).append("<br/>");
            }
        }
        return android.text.Html.fromHtml(html.toString(), android.text.Html.FROM_HTML_MODE_COMPACT);
    }

    private void styleNeutralBtn(Button b) {
        b.setTextColor(palette.text);
        b.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, palette, accent, 6));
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
}
