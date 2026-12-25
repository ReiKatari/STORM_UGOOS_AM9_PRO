package com.storm.atvupdater;

import android.app.Activity;
import android.graphics.Color;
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

/**
 * Native hardware AI-Color control dialog launched from TvSettings -> Picture -> Expert
 * or STORM Quick Settings. Uses shared SystemControlHal HIDL wrapper.
 */
public class AiColorActivity extends Activity {
    private static final int BG_DARK = Color.parseColor("#0B1220");
    private static final int TEXT_PRIMARY = Color.parseColor("#F1F5F9");
    private static final int TEXT_SECONDARY = Color.parseColor("#94A3B8");
    private static final int ACCENT = Color.parseColor("#38BDF8");
    private static final int DANGER = Color.parseColor("#EF4444");

    private final ExecutorService halExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "StormAiColorHal");
        t.setDaemon(true);
        return t;
    });

    private String[] modeLabels;
    private TextView statusTv;
    private final Button[] modeButtons = new Button[4];
    private int currentMode = -1;
    private boolean userInteracted = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        modeLabels = new String[] {
                getString(R.string.ai_color_mode_0),
                getString(R.string.ai_color_mode_1),
                getString(R.string.ai_color_mode_2),
                getString(R.string.ai_color_mode_3)
        };

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG_DARK);
        root.setPadding(dp(28), dp(24), dp(28), dp(24));
        root.setMinimumWidth(dp(500));

        TextView title = new TextView(this);
        title.setText(R.string.ai_color_title);
        title.setTextColor(TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        statusTv = new TextView(this);
        statusTv.setText(R.string.ai_color_status_loading);
        statusTv.setTextColor(TEXT_SECONDARY);
        statusTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusTv.setPadding(0, dp(8), 0, dp(16));
        root.addView(statusTv);

        for (int i = 0; i < modeLabels.length; i++) {
            final int mode = i;
            Button b = new Button(this);
            b.setText("○  " + modeLabels[i]);
            b.setAllCaps(false);
            b.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            b.setTextColor(TEXT_PRIMARY);
            b.setBackgroundResource(R.drawable.item_bg);
            b.setPadding(dp(20), dp(14), dp(20), dp(14));
            b.setFocusable(true);
            b.setClickable(true);
            b.setOnFocusChangeListener((v, hasFocus) -> {
                if (hasFocus && mode != 0) userInteracted = true;
            });
            b.setOnClickListener(v -> {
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
        closeBtn.setTextColor(TEXT_PRIMARY);
        closeBtn.setBackgroundResource(R.drawable.item_bg);
        closeBtn.setPadding(dp(18), dp(12), dp(18), dp(12));
        closeBtn.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) userInteracted = true;
        });
        closeBtn.setOnClickListener(v -> finish());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(6);
        root.addView(closeBtn, clp);

        setContentView(root);
        modeButtons[0].requestFocus();
        refreshStateAsync();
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
            statusTv.setTextColor(TEXT_SECONDARY);
            statusTv.setText(supported
                    ? getString(R.string.ai_color_status_npu, modeLabels[currentMode])
                    : getString(R.string.ai_color_status_hal, modeLabels[currentMode]));
        } else {
            currentMode = -1;
            statusTv.setTextColor(DANGER);
            statusTv.setText(R.string.ai_color_status_error);
        }
        for (int i = 0; i < modeButtons.length; i++) {
            boolean active = (i == currentMode);
            modeButtons[i].setSelected(active);
            modeButtons[i].setText((active ? "●  " : "○  ") + modeLabels[i]);
            modeButtons[i].setTextColor(active ? ACCENT : TEXT_PRIMARY);
        }
        if (moveFocus && currentMode >= 0 && currentMode < modeButtons.length) {
            modeButtons[currentMode].requestFocus();
        }
    }

    private void applyMode(final int mode) {
        halExecutor.execute(() -> {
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
                    statusTv.setTextColor(DANGER);
                    statusTv.setText(R.string.ai_color_apply_error);
                    Toast.makeText(AiColorActivity.this,
                            R.string.ai_color_apply_toast_error, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
