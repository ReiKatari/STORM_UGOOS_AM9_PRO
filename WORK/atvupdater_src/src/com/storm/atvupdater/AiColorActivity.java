package com.storm.atvupdater;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Native hardware AI-Color control dialog styled with STORM PRISM (5.0.0).
 * Launched from TvSettings -> Picture -> Expert or STORM Quick Settings.
 */
public class AiColorActivity extends Activity {
    private final ExecutorService halExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormAiColorHal");
        t.setDaemon(true);
        return t;
    });
    private final AtomicBoolean applyBusy = new AtomicBoolean(false);

    private EcosystemProfileStore.Profile profile;
    private String appliedSig = "";
    private StormHyperVelvetTheme.ThemePalette palette;
    private StormHyperVelvetTheme.AccentSpec accent;

    private String[] modeLabels;
    private TextView statusTv;
    private final Button[] modeButtons = new Button[4];
    private int currentMode = -1;
    private boolean userInteracted = false;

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

        modeLabels = new String[] {
                getString(R.string.ai_color_mode_0),
                getString(R.string.ai_color_mode_1),
                getString(R.string.ai_color_mode_2),
                getString(R.string.ai_color_mode_3)
        };

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(palette.bg);
        root.setPadding(dp(28), dp(24), dp(28), dp(24));
        root.setMinimumWidth(dp(520));

        TextView title = new TextView(this);
        title.setText(R.string.ai_color_title);
        title.setTextColor(palette.text);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        root.addView(title);

        statusTv = new TextView(this);
        statusTv.setText(R.string.ai_color_status_loading);
        statusTv.setTextColor(palette.muted);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusTv.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        statusTv.setPadding(0, dp(8), 0, dp(16));
        root.addView(statusTv);

        for (int i = 0; i < modeLabels.length; i++) {
            final int mode = i;
            Button b = new Button(this);
            b.setText(modeLabels[i]);
            b.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_radio_off, 0, 0, 0);
            b.setCompoundDrawablePadding(dp(12));
            b.setAllCaps(false);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            b.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
            b.setTextColor(palette.text);
            b.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, palette, accent, 6));
            b.setPadding(dp(20), dp(14), dp(20), dp(14));
            b.setFocusable(true);
            b.setClickable(true);
            b.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && mode != 0) userInteracted = true;
            });
            b.setOnClickListener(v -> {
                StormHyperVelvetTheme.performHaptic(v, true);
                userInteracted = true;
                applyMode(mode);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(10);
            root.addView(b, lp);
            modeButtons[i] = b;
        }

        Button closeBtn = new Button(this);
        closeBtn.setText(R.string.common_close);
        closeBtn.setAllCaps(false);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        closeBtn.setTypeface(StormHyperVelvetTheme.resolveTypeface(profile.font, true));
        closeBtn.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
        closeBtn.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(
                this, palette, accent.btnTop, accent.btnBot, 6));
        closeBtn.setPadding(dp(18), dp(12), dp(18), dp(12));
        closeBtn.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) userInteracted = true;
        });
        closeBtn.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            finish();
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(6);
        root.addView(closeBtn, clp);

        setContentView(root);
        modeButtons[0].requestFocus();
        refreshStateAsync();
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
        halExecutor.shutdownNow();
        super.onDestroy();
    }

    private void refreshStateAsync() {
        halExecutor.execute(() -> {
            final boolean supported = SystemControlHal.hasAiColorFunc();
            final int cur = SystemControlHal.getAiColor();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                applyStateUi(supported, cur, !userInteracted);
            });
        });
    }

    private void applyStateUi(boolean supported, int cur, boolean moveFocus) {
        if (cur >= 0 && cur < modeLabels.length) {
            currentMode = cur;
            statusTv.setTextColor(palette.muted);
            statusTv.setText(supported
                    ? getString(R.string.ai_color_status_npu, modeLabels[currentMode])
                    : getString(R.string.ai_color_status_hal, modeLabels[currentMode]));
        } else {
            currentMode = -1;
            statusTv.setTextColor(palette.dangerColor());
            statusTv.setText(R.string.ai_color_status_error);
        }
        int activeTextColor = accent.readableAccentText(palette);
        for (int i = 0; i < modeButtons.length; i++) {
            boolean active = (i == currentMode);
            modeButtons[i].setSelected(active);
            modeButtons[i].setText(modeLabels[i]);
            modeButtons[i].setCompoundDrawablesRelativeWithIntrinsicBounds(
                    active ? R.drawable.ic_radio_on : R.drawable.ic_radio_off, 0, 0, 0);
            modeButtons[i].setTextColor(active ? activeTextColor : palette.text);
        }
        if (moveFocus && currentMode >= 0 && currentMode < modeButtons.length) {
            modeButtons[currentMode].requestFocus();
        }
    }

    private void applyMode(final int mode) {
        if (!applyBusy.compareAndSet(false, true)) {
            return;
        }
        halExecutor.execute(() -> {
            try {
                final boolean ok = SystemControlHal.setAiColor(mode);
                final boolean supported = ok && SystemControlHal.hasAiColorFunc();
                final int cur = ok ? SystemControlHal.getAiColor() : -1;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (ok) {
                        int resolved = (cur >= 0 && cur < modeLabels.length) ? cur : mode;
                        applyStateUi(supported, resolved, false);
                        Toast.makeText(AiColorActivity.this,
                                getString(R.string.ai_color_toast_set, modeLabels[resolved]),
                                Toast.LENGTH_SHORT).show();
                    } else {
                        statusTv.setTextColor(palette.dangerColor());
                        statusTv.setText(R.string.ai_color_apply_error);
                        Toast.makeText(AiColorActivity.this,
                                R.string.ai_color_apply_toast_error, Toast.LENGTH_LONG).show();
                    }
                });
            } finally {
                applyBusy.set(false);
            }
        });
    }

    private int dp(int v) {
        return StormHyperVelvetTheme.dp(this, v);
    }
}
