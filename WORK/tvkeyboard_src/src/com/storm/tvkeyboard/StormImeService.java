package com.storm.tvkeyboard;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentCallbacks2;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.inputmethodservice.InputMethodService;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ReplacementSpan;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.ExtractedTextRequest;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.Locale;

public class StormImeService extends InputMethodService {
    private static final int MODE_RU = 0;
    private static final int MODE_EN = 1;
    private static final int MODE_SYM = 2;
    private static final int KEY_STYLE_NORMAL = 0;
    private static final int KEY_STYLE_ACTION = 1;
    private static final int KEY_STYLE_ACCENT = 2;

    private static final int SHIFT_LOWER = 0;
    private static final int SHIFT_ONCE = 1;
    private static final int SHIFT_CAPS = 2;

    private static final Locale LOCALE_RU = new Locale("ru");
    private static final Locale LOCALE_EN = Locale.US;

    private static final Uri PROFILE_PROVIDER_URI = Uri.parse("content://com.storm.atvupdater.provider/profile");
    private StormHyperVelvetTheme.ThemePalette hvPalette = StormHyperVelvetTheme.getTheme(StormHyperVelvetTheme.DEFAULT_THEME_KEY);
    private StormHyperVelvetTheme.AccentSpec hvAccent = StormHyperVelvetTheme.getAccent(StormHyperVelvetTheme.DEFAULT_ACCENT_HEX);
    private String hvFont = StormHyperVelvetTheme.DEFAULT_FONT;
    private String hvAppliedSig = "";

    private int COLOR_BG = Color.parseColor("#F20D0B18");
    private int COLOR_TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private int COLOR_TEXT_SECONDARY = Color.parseColor("#B5A9D8");
    private int COLOR_TEXT_QUICK = Color.parseColor("#E9E4FA");
    private int COLOR_ACCENT = Color.parseColor("#8B5CF6");
    private int COLOR_SUCCESS = Color.parseColor("#34D399");
    private int COLOR_WARNING = Color.parseColor("#FBBF24");

    private final ExecutorService profileExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread th = new Thread(r, "StormImeProfile");
        th.setDaemon(true);
        return th;
    });
    private volatile String cachedThemeKey = StormHyperVelvetTheme.DEFAULT_THEME_KEY;
    private volatile String cachedAccentHex = StormHyperVelvetTheme.DEFAULT_ACCENT_HEX;
    private volatile String cachedFontName = StormHyperVelvetTheme.DEFAULT_FONT;
    private volatile long cachedAppearanceRev = -1L;
    private ContentObserver profileObserver = null;

    private void registerProfileObserver() {
        if (profileObserver != null) return;
        profileObserver = new ContentObserver(handler) {
            @Override
            public void onChange(boolean selfChange) {
                refreshEcosystemProfileAsync();
            }
        };
        try {
            android.content.SharedPreferences sp = getSharedPreferences("storm_kbd_theme_cache", MODE_PRIVATE);
            cachedThemeKey = StormHyperVelvetTheme.migrateThemeKey(
                    sp.getString("theme", cachedThemeKey));
            cachedAccentHex = sp.getString("accent", cachedAccentHex);
            cachedFontName = sp.getString("font", cachedFontName);
            cachedAppearanceRev = sp.getLong("rev", cachedAppearanceRev);
        } catch (Throwable err) {
            Log.w(TAG, "load cached theme prefs failed: " + err.getMessage());
        }
        try {
            getContentResolver().registerContentObserver(PROFILE_PROVIDER_URI, false, profileObserver);
        } catch (Throwable err) {
            Log.w(TAG, "registerContentObserver failed: " + err.getMessage());
        }
        refreshEcosystemProfileAsync();
    }

    private void refreshEcosystemProfileAsync() {
        profileExecutor.execute(() -> {
            String themeKey = cachedThemeKey;
            String accentHex = cachedAccentHex;
            String fontName = cachedFontName;
            long rev = cachedAppearanceRev;
            Cursor c = null;
            try {
                c = getContentResolver().query(PROFILE_PROVIDER_URI, null, null, null, null);
                if (c != null && c.moveToFirst()) {
                    int iT = c.getColumnIndex("theme");
                    int iA = c.getColumnIndex("accent");
                    int iF = c.getColumnIndex("font");
                    int iR = c.getColumnIndex("appearance_rev");
                    if (iT >= 0 && c.getString(iT) != null) themeKey = c.getString(iT);
                    if (iA >= 0 && c.getString(iA) != null) accentHex = c.getString(iA);
                    if (iF >= 0 && c.getString(iF) != null) fontName = c.getString(iF);
                    if (iR >= 0) rev = c.getLong(iR);
                }
            } catch (Throwable err) {
                Log.w(TAG, "profile query failed: " + err.getMessage());
            } finally {
                if (c != null) {
                    try { c.close(); } catch (Throwable err) { Log.w(TAG, "cursor close: " + err.getMessage()); }
                }
            }
            cachedThemeKey = StormHyperVelvetTheme.migrateThemeKey(themeKey);
            cachedAccentHex = accentHex;
            cachedFontName = fontName;
            cachedAppearanceRev = rev;
            try {
                getSharedPreferences("storm_kbd_theme_cache", MODE_PRIVATE).edit()
                        .putString("theme", cachedThemeKey)
                        .putString("accent", cachedAccentHex)
                        .putString("font", cachedFontName)
                        .putLong("rev", cachedAppearanceRev)
                        .apply();
            } catch (Throwable err) {
                Log.w(TAG, "save cached theme prefs failed: " + err.getMessage());
            }
            handler.post(() -> {
                if (applyCachedEcosystemTheme() && keysContainer != null && sInputViewVisible && keysContainer.isAttachedToWindow()) {
                    rebuildKeyboard(true);
                }
            });
        });
    }

    private boolean applyCachedEcosystemTheme() {
        String themeKey = cachedThemeKey;
        String accentHex = cachedAccentHex;
        String fontName = cachedFontName;
        String sig = themeKey + "|" + accentHex + "|" + fontName + "|" + cachedAppearanceRev;
        boolean changed = !sig.equals(hvAppliedSig);
        hvAppliedSig = sig;
        hvPalette = StormHyperVelvetTheme.getTheme(themeKey);
        hvAccent = StormHyperVelvetTheme.getAccent(accentHex);
        hvFont = fontName;
        COLOR_BG = StormHyperVelvetTheme.withAlpha(hvPalette.bg, hvPalette.isDay ? 248 : 242);
        COLOR_TEXT_PRIMARY = hvPalette.text;
        COLOR_TEXT_SECONDARY = hvPalette.muted;
        COLOR_TEXT_QUICK = hvPalette.text;
        COLOR_ACCENT = hvAccent.readableAccentText(hvPalette);
        COLOR_SUCCESS = hvPalette.successColor();
        COLOR_WARNING = hvPalette.warningColor();
        if (rootView != null) {
            rootView.setBackgroundColor(COLOR_BG);
        }
        if (statusView != null) {
            statusView.setTextColor(COLOR_TEXT_PRIMARY);
            statusView.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvFont, true));
        }
        return changed;
    }

    private boolean syncEcosystemTheme() {
        refreshEcosystemProfileAsync();
        return applyCachedEcosystemTheme();
    }

    private String[] getQuickRowTokens() {
        return new String[] {
                currentLang == MODE_EN ? ".com" : ".ru",
                currentLang == MODE_EN ? ".org" : ".com",
                "4K", "HDR",
                getString(R.string.kbd_quick_season),
                getString(R.string.kbd_quick_movie),
                "https://", "192.168."
        };
    }

    private static final String[] DIGITS_ROW = {
            "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "⌫"
    };

    private static final String[][] RU_ROWS = {
            {"й", "ц", "у", "к", "е", "н", "г", "ш", "щ", "з", "х", "ъ"},
            {"ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э", "ё"},
            {"я", "ч", "с", "м", "и", "т", "ь", "б", "ю", ".", ",", "-"}
    };

    private static final String[][] EN_ROWS = {
            {"q", "w", "e", "r", "t", "y", "u", "i", "o", "p"},
            {"a", "s", "d", "f", "g", "h", "j", "k", "l", "'"},
            {"z", "x", "c", "v", "b", "n", "m", ".", ",", "-"}
    };

    private static final String[][] SYM_ROWS = {
            {"@", "#", "$", "%", "&", "*", "-", "_", "+", "=", "(", ")"},
            {"/", "\\", ":", ";", "\"", "'", "?", "!", "~", "`", "<", ">"},
            {"[", "]", "{", "}", "|", "^", "№", "€", "₽", "http://"}
    };

    private int currentLang = MODE_RU;
    private int currentMode = MODE_RU;
    private int builtMode = -1;
    private int shiftState = SHIFT_LOWER;
    private boolean numericInput = false;

    private static final class CachedLayout {
        final LinearLayout container;
        final List<List<Button>> rows;
        final List<Button> letters;
        final Button btnShift, btnSym, btnLang, btnVoice, btnSubmit;
        CachedLayout(LinearLayout container, List<List<Button>> rows, List<Button> letters,
                     Button btnShift, Button btnSym, Button btnLang, Button btnVoice, Button btnSubmit) {
            this.container = container;
            this.rows = rows;
            this.letters = letters;
            this.btnShift = btnShift;
            this.btnSym = btnSym;
            this.btnLang = btnLang;
            this.btnVoice = btnVoice;
            this.btnSubmit = btnSubmit;
        }
    }

    private final CachedLayout[] modeCache = new CachedLayout[3];
    private String cachedThemeSig = "";
    private boolean reducedMotionCached = false;

    private LinearLayout rootView;
    private LinearLayout keysContainer;
    private Button btnShift;
    private Button btnSym;
    private Button btnLang;
    private Button btnVoice;
    private int lastVoiceMicRes = 0;
    private Button btnSubmit;
    private TextView statusView;
    private final List<Button> letterButtons = new ArrayList<>();
    private final List<List<Button>> keyRows = new ArrayList<>();
    private int curRow = 2;
    private int curCol = 0;
    private int preferredCenterX = -1;
    private Button activeKey = null;

    private static final String TAG = "StormVoice";
    private static final String VOICE_CHANNEL_ID = "storm_kbd_voice";
    private static final int VOICE_NOTIF_ID = 4102;
    private static final long IDLE_MODEL_UNLOAD_MS = 90000L;

    private static volatile boolean sInputViewVisible = false;
    private static volatile WeakReference<StormImeService> sActiveInstance = new WeakReference<>(null);

    public static boolean isKeyboardVisible() {
        StormImeService svc = sActiveInstance.get();
        return sInputViewVisible && svc != null && svc.isInputViewShown();
    }

    public static void onRemoteMicPressed() {
        StormImeService svc = sActiveInstance.get();
        if (svc != null) {
            svc.handleRemoteMicPress();
        }
    }

    private StormOfflineVoice offlineVoice;
    private boolean voiceSpeechActive = false;
    private boolean voiceForegroundActive = false;
    private final Runnable hideStatusRunnable = () -> hideStatusBar();
    private final Runnable idleUnloadModelRunnable = () -> {
        if (!sInputViewVisible && offlineVoice != null) {
            offlineVoice.unloadModel();
            updateVoiceButtonVisuals();
        }
    };

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean backLongHandled = false;
    private final Runnable backRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            sendBackspace();
            handler.postDelayed(this, 80L);
        }
    };

    private boolean touchBkspRepeating = false;
    private final Runnable touchBkspRepeatRunnable = new Runnable() {
        @Override
        public void run() {
            touchBkspRepeating = true;
            sendBackspace();
            handler.postDelayed(this, 75L);
        }
    };

    @Override
    public View onCreateInputView() {
        sActiveInstance = new WeakReference<>(this);
        registerProfileObserver();
        applyCachedEcosystemTheme();
        rootView = new LinearLayout(this);
        rootView.setOrientation(LinearLayout.VERTICAL);
        rootView.setBackgroundColor(COLOR_BG);
        // Overscan-safe TV padding (>= 44dp sides, >= 24dp bottom)
        rootView.setPadding(dp(44), dp(10), dp(44), dp(24));
        rootView.setClipChildren(false);
        rootView.setClipToPadding(false);
        rootView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        statusView = new TextView(this);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        statusView.setTypeface(StormHyperVelvetTheme.resolveTypeface(cachedFontName, true));
        statusView.setTextColor(COLOR_TEXT_PRIMARY);
        statusView.setGravity(Gravity.CENTER);
        statusView.setSingleLine(true);
        statusView.setEllipsize(TextUtils.TruncateAt.END);
        statusView.setPadding(dp(8), dp(4), dp(8), dp(8));
        statusView.setVisibility(View.GONE);
        rootView.addView(statusView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        keysContainer = new LinearLayout(this);
        keysContainer.setOrientation(LinearLayout.VERTICAL);
        keysContainer.setClipChildren(false);
        keysContainer.setClipToPadding(false);
        rootView.addView(keysContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));

        builtMode = -1;
        invalidateLayoutCache();
        return rootView;
    }

    @Override
    public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        sActiveInstance = new WeakReference<>(this);
        sInputViewVisible = true;
        handler.removeCallbacks(idleUnloadModelRunnable);
        numericInput = false;
        if (info != null) {
            int cls = info.inputType & EditorInfo.TYPE_MASK_CLASS;
            if (cls == EditorInfo.TYPE_CLASS_NUMBER || cls == EditorInfo.TYPE_CLASS_PHONE) {
                numericInput = true;
                currentMode = MODE_SYM;
            } else {
                currentMode = currentLang;
            }
            if ((info.inputType & EditorInfo.TYPE_TEXT_FLAG_CAP_CHARACTERS) != 0) {
                shiftState = SHIFT_CAPS;
            } else {
                shiftState = SHIFT_LOWER;
            }
        }
        boolean themeChanged = syncEcosystemTheme();
        reducedMotionCached = StormHyperVelvetTheme.isReducedMotion(this);
        if (keysContainer != null) {
            if (themeChanged) {
                invalidateLayoutCache();
            }
            if (themeChanged || builtMode != currentMode || keyRows.isEmpty()) {
                rebuildKeyboard(false);
            } else {
                refreshLetterLabels();
                updateSubmitLabel(info);
            }
            preferredCenterX = -1;
            focusDefaultKey();
            hideStatusBar();
        }
        updateVoiceButtonVisuals();
    }

    @Override
    public void onCurrentInputMethodSubtypeChanged(InputMethodSubtype newSubtype) {
        super.onCurrentInputMethodSubtypeChanged(newSubtype);
        if (newSubtype == null) return;
        String loc = newSubtype.getLanguageTag();
        if (TextUtils.isEmpty(loc)) {
            @SuppressWarnings("deprecation")
            String legacy = newSubtype.getLocale();
            loc = legacy;
        }
        if (TextUtils.isEmpty(loc)) return;
        int targetLang = loc.toLowerCase(Locale.US).startsWith("en") ? MODE_EN : MODE_RU;
        if (targetLang != currentLang) {
            currentLang = targetLang;
            if (currentMode != MODE_SYM) {
                currentMode = currentLang;
                if (keysContainer != null) {
                    rebuildKeyboard(true);
                }
            } else {
                updateActionStates();
            }
        }
    }

    private void stopRepeatRunnables() {
        handler.removeCallbacks(backRepeatRunnable);
        handler.removeCallbacks(touchBkspRepeatRunnable);
        backLongHandled = false;
        touchBkspRepeating = false;
    }

    @Override
    public void onFinishInputView(boolean finishingInput) {
        sInputViewVisible = false;
        stopRepeatRunnables();
        handler.removeCallbacks(hideStatusRunnable);
        stopVoiceAndForeground();
        scheduleIdleModelUnload();
        super.onFinishInputView(finishingInput);
    }

    @Override
    public void onWindowHidden() {
        sInputViewVisible = false;
        stopRepeatRunnables();
        handler.removeCallbacks(hideStatusRunnable);
        stopVoiceAndForeground();
        scheduleIdleModelUnload();
        super.onWindowHidden();
    }

    @Override
    public void onFinishInput() {
        sInputViewVisible = false;
        stopRepeatRunnables();
        handler.removeCallbacks(hideStatusRunnable);
        stopVoiceAndForeground();
        scheduleIdleModelUnload();
        super.onFinishInput();
    }

    @Override
    public void onUnbindInput() {
        sInputViewVisible = false;
        stopRepeatRunnables();
        handler.removeCallbacks(hideStatusRunnable);
        stopVoiceAndForeground();
        scheduleIdleModelUnload();
        super.onUnbindInput();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && !sInputViewVisible && offlineVoice != null) {
            handler.removeCallbacks(idleUnloadModelRunnable);
            offlineVoice.unloadModel();
            updateVoiceButtonVisuals();
        }
    }

    @Override
    public void onDestroy() {
        if (profileObserver != null) {
            try { getContentResolver().unregisterContentObserver(profileObserver); } catch (Throwable ignored) { android.util.Log.d("StormIme", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
            profileObserver = null;
        }
        profileExecutor.shutdownNow();
        sInputViewVisible = false;
        sActiveInstance = new WeakReference<>(null);
        handler.removeCallbacksAndMessages(null);
        if (offlineVoice != null) {
            offlineVoice.release();
            offlineVoice = null;
        }
        demoteMicForeground();
        super.onDestroy();
    }

    private void scheduleIdleModelUnload() {
        handler.removeCallbacks(idleUnloadModelRunnable);
        if (offlineVoice != null) {
            handler.postDelayed(idleUnloadModelRunnable, IDLE_MODEL_UNLOAD_MS);
        }
    }

    private void stopVoiceAndForeground() {
        voiceSpeechActive = false;
        if (offlineVoice != null) {
            offlineVoice.cancelDictation();
        }
        demoteMicForeground();
        updateVoiceButtonVisuals();
    }

    @Override
    public boolean onEvaluateFullscreenMode() {
        return false;
    }

    private void animateKeyScale(Button b, boolean active) {
        if (b == null) return;
        b.setTranslationZ(active ? dp(4) : 0f);
        b.animate().cancel();
        if (reducedMotionCached) {
            b.setScaleX(1.0f);
            b.setScaleY(1.0f);
            return;
        }
        float target = active ? 1.035f : 1.0f;
        b.animate().scaleX(target).scaleY(target).setDuration(60L).start();
    }

    private void setCursor(int row, int col, boolean updatePreferredX) {
        if (keyRows.isEmpty()) return;
        int r = Math.max(0, Math.min(row, keyRows.size() - 1));
        List<Button> rowList = keyRows.get(r);
        if (rowList.isEmpty()) return;
        int c = Math.max(0, Math.min(col, rowList.size() - 1));
        Button next = rowList.get(c);
        if (activeKey != null && activeKey != next) {
            activeKey.setActivated(false);
            animateKeyScale(activeKey, false);
        }
        curRow = r;
        curCol = c;
        activeKey = next;
        activeKey.setActivated(true);
        animateKeyScale(activeKey, true);
        if (updatePreferredX) {
            if (activeKey.getWidth() > 0) {
                preferredCenterX = activeKey.getLeft() + activeKey.getWidth() / 2;
            } else {
                preferredCenterX = -1;
            }
        }
    }

    private void focusDefaultKey() {
        if (numericInput && keyRows.size() > 1 && !keyRows.get(1).isEmpty()) {
            setCursor(1, 0, true);
        } else if (keyRows.size() > 2 && !keyRows.get(2).isEmpty()) {
            setCursor(2, 0, true);
        } else if (!keyRows.isEmpty() && !keyRows.get(0).isEmpty()) {
            setCursor(0, 0, true);
        }
    }

    private void moveCursorHorizontal(int deltaCol) {
        if (keyRows.isEmpty()) return;
        int r = Math.max(0, Math.min(curRow, keyRows.size() - 1));
        List<Button> rowList = keyRows.get(r);
        int n = rowList.size();
        if (n == 0) return;
        int nextCol = (curCol + deltaCol % n + n) % n;
        setCursor(r, nextCol, true);
    }

    private void moveCursorVertical(int deltaRow) {
        if (keyRows.isEmpty()) return;
        int rows = keyRows.size();
        int targetRow = (curRow + deltaRow % rows + rows) % rows;
        if (targetRow == curRow) return;
        List<Button> targetList = keyRows.get(targetRow);
        if (targetList.isEmpty()) return;

        int refX = preferredCenterX;
        if (refX < 0 && activeKey != null && activeKey.getWidth() > 0) {
            refX = activeKey.getLeft() + activeKey.getWidth() / 2;
            preferredCenterX = refX;
        }

        int bestCol = 0;
        if (refX >= 0 && targetList.get(0).getWidth() > 0) {
            int bestDist = Integer.MAX_VALUE;
            for (int i = 0; i < targetList.size(); i++) {
                Button b = targetList.get(i);
                int bx = b.getLeft() + b.getWidth() / 2;
                int dist = Math.abs(bx - refX);
                if (dist < bestDist) {
                    bestDist = dist;
                    bestCol = i;
                }
            }
        } else {
            int curSize = Math.max(1, keyRows.get(curRow).size() - 1);
            bestCol = Math.round(curCol * (targetList.size() - 1f) / curSize);
        }
        setCursor(targetRow, bestCol, false);
    }

    private void invalidateLayoutCache() {
        for (int i = 0; i < modeCache.length; i++) modeCache[i] = null;
        if (keysContainer != null) keysContainer.removeAllViews();
        cachedThemeSig = hvPalette.key + "|" + hvAccent.hex + "|" + hvFont;
    }

    private void rebuildKeyboard(boolean preserveFocusTag) {
        if (keysContainer == null) return;
        lastVoiceMicRes = 0;
        String curSig = hvPalette.key + "|" + hvAccent.hex + "|" + hvFont;
        if (!curSig.equals(cachedThemeSig)) {
            invalidateLayoutCache();
        }
        String prevTag = null;
        if (preserveFocusTag && activeKey != null && activeKey.getTag() != null) {
            prevTag = String.valueOf(activeKey.getTag());
        }
        if (activeKey != null) {
            activeKey.setActivated(false);
            animateKeyScale(activeKey, false);
        }
        activeKey = null;

        int slot = Math.max(0, Math.min(2, currentMode));
        CachedLayout cached = modeCache[slot];
        for (int i = 0; i < modeCache.length; i++) {
            if (modeCache[i] != null && modeCache[i].container != null) {
                modeCache[i].container.setVisibility(View.GONE);
            }
        }
        if (cached != null) {
            cached.container.setVisibility(View.VISIBLE);
            letterButtons.clear();
            letterButtons.addAll(cached.letters);
            keyRows.clear();
            keyRows.addAll(cached.rows);
            btnShift = cached.btnShift;
            btnSym = cached.btnSym;
            btnLang = cached.btnLang;
            btnVoice = cached.btnVoice;
            btnSubmit = cached.btnSubmit;
        } else {
            LinearLayout savedHost = keysContainer;
            LinearLayout modeHost = new LinearLayout(this);
            modeHost.setOrientation(LinearLayout.VERTICAL);
            modeHost.setClipChildren(false);
            modeHost.setClipToPadding(false);
            savedHost.addView(modeHost, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            keysContainer = modeHost;
            letterButtons.clear();
            keyRows.clear();

            keyRows.add(addQuickRow());
            keyRows.add(addKeyRow(DIGITS_ROW, true, false));
            String[][] grid = (currentMode == MODE_SYM)
                    ? SYM_ROWS
                    : (currentMode == MODE_EN ? EN_ROWS : RU_ROWS);
            for (int r = 0; r < grid.length; r++) {
                keyRows.add(addKeyRow(grid[r], false, currentMode != MODE_SYM));
            }
            keyRows.add(addActionRow());
            keysContainer = savedHost;

            modeCache[slot] = new CachedLayout(
                    modeHost,
                    new ArrayList<>(keyRows),
                    new ArrayList<>(letterButtons),
                    btnShift, btnSym, btnLang, btnVoice, btnSubmit);
        }

        builtMode = currentMode;
        refreshLetterLabels();
        updateActionStates();
        updateSubmitLabel(getCurrentInputEditorInfo());

        if (prevTag != null) {
            for (int r = 0; r < keyRows.size(); r++) {
                List<Button> row = keyRows.get(r);
                for (int c = 0; c < row.size(); c++) {
                    if (prevTag.equals(row.get(c).getTag())) {
                        setCursor(r, c, true);
                        return;
                    }
                }
            }
        }
        preferredCenterX = -1;
        focusDefaultKey();
    }

    private void syncCursorToView(View target) {
        for (int r = 0; r < keyRows.size(); r++) {
            List<Button> row = keyRows.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (row.get(c) == target) {
                    setCursor(r, c, true);
                    return;
                }
            }
        }
    }

    private List<Button> addQuickRow() {
        LinearLayout row = makeRowLayout(dp(4), 0);
        List<Button> btns = new ArrayList<>();
        String[] quickRow = getQuickRowTokens();
        for (int i = 0; i < quickRow.length; i++) {
            final String token = quickRow[i];
            Button b = makeKeyButton(token, KEY_STYLE_ACTION, 1.0f, "Q_" + i, dp(32), 14, true);
            b.setTextColor(COLOR_TEXT_QUICK);
            b.setOnClickListener(v -> {
                syncCursorToView(v);
                commitToken(token);
            });
            row.addView(b);
            btns.add(b);
        }
        return btns;
    }

    private List<Button> addKeyRow(String[] labels, boolean isDigitRow, boolean areLetters) {
        LinearLayout row = makeRowLayout(dp(4), 0);
        List<Button> btns = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) {
            String raw = labels[i];
            boolean isBksp = "⌫".equals(raw);
            String shown = (areLetters && shiftState != SHIFT_LOWER) ? applyCase(raw) : raw;
            boolean multiChar = raw.length() > 1 && !isBksp;
            Button b = makeKeyButton(shown, isBksp ? KEY_STYLE_ACTION : KEY_STYLE_NORMAL,
                    isBksp ? 1.5f : 1.0f, isDigitRow ? ("D_" + i) : ("K_" + raw), dp(40), 17, multiChar);
            if (areLetters) {
                b.setTag("L_" + labels.length + "_" + i);
                b.setTag(R.id.tv_key_raw, raw);
                letterButtons.add(b);
                final String rawCh = raw;
                b.setOnClickListener(v -> {
                    StormHyperVelvetTheme.performHaptic(v, false);
                    syncCursorToView(v);
                    commitLetter(rawCh);
                });
            } else if (isBksp) {
                b.setTag("ACTION_BKSP");
                b.setContentDescription(getString(R.string.kbd_desc_bksp));
                b.setText("");
                int bkspRes = (hvPalette != null && hvPalette.isDay)
                        ? R.drawable.ic_key_backspace_day
                        : R.drawable.ic_key_backspace_dark;
                setCenteredButtonIcon(b, bkspRes, 22);
                b.setOnClickListener(v -> {
                    syncCursorToView(v);
                    sendBackspace();
                });
                // Air Mouse / touch press-and-hold auto-repeat for Backspace
                b.setOnTouchListener((v, ev) -> {
                    int act = ev.getActionMasked();
                    if (act == MotionEvent.ACTION_DOWN) {
                        syncCursorToView(v);
                        touchBkspRepeating = false;
                        handler.removeCallbacks(touchBkspRepeatRunnable);
                        handler.postDelayed(touchBkspRepeatRunnable, 360L);
                    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        handler.removeCallbacks(touchBkspRepeatRunnable);
                        if (touchBkspRepeating) {
                            touchBkspRepeating = false;
                            v.setPressed(false);
                            return true;
                        }
                    }
                    return false;
                });
            } else {
                final String val = raw;
                b.setOnClickListener(v -> {
                    syncCursorToView(v);
                    commitToken(val);
                });
            }
            row.addView(b);
            btns.add(b);
        }
        return btns;
    }

    private List<Button> addActionRow() {
        LinearLayout row = makeRowLayout(0, dp(2));
        List<Button> btns = new ArrayList<>();

        btnShift = makeKeyButton("abc", KEY_STYLE_ACTION, 1.3f, "ACTION_SHIFT", dp(42), 14, false);
        setButtonIconAndText(btnShift, R.drawable.ic_key_shift, 15, "abc");
        btnShift.setContentDescription(getString(R.string.kbd_desc_shift));
        btnShift.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            syncCursorToView(v);
            cycleShift();
        });
        row.addView(btnShift);
        btns.add(btnShift);

        btnSym = makeKeyButton("123", KEY_STYLE_ACTION, 1.1f, "ACTION_SYM", dp(42), 15, true);
        btnSym.setContentDescription(getString(R.string.kbd_desc_sym));
        btnSym.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            syncCursorToView(v);
            toggleSymbolsMode();
        });
        row.addView(btnSym);
        btns.add(btnSym);

        btnLang = makeKeyButton("RU", KEY_STYLE_ACTION, 1.0f, "ACTION_LANG", dp(42), 15, true);
        btnLang.setContentDescription(getString(R.string.kbd_desc_lang));
        btnLang.setOnClickListener(v -> {
            StormHyperVelvetTheme.performHaptic(v, false);
            syncCursorToView(v);
            toggleLanguage();
        });
        row.addView(btnLang);
        btns.add(btnLang);

        btnVoice = makeKeyButton("", KEY_STYLE_ACTION, 0.95f, "ACTION_VOICE", dp(42), 15, false);
        btnVoice.setContentDescription(getString(R.string.kbd_voice_desc));
        configureVoiceButtonIcon();
        btnVoice.setOnClickListener(v -> {
            syncCursorToView(v);
            toggleVoiceDictation();
        });
        row.addView(btnVoice);
        btns.add(btnVoice);

        Button btnSpace = makeKeyButton(getString(R.string.kbd_space), KEY_STYLE_NORMAL, 2.5f, "ACTION_SPACE", dp(42), 15, true);
        btnSpace.setOnClickListener(v -> {
            syncCursorToView(v);
            commitToken(" ");
        });
        btnSpace.setOnLongClickListener(v -> {
            toggleLanguage();
            return true;
        });
        row.addView(btnSpace);
        btns.add(btnSpace);

        Button btnLeft = makeKeyButton("", KEY_STYLE_ACTION, 0.85f, "ACTION_LEFT", dp(42), 17, false);
        btnLeft.setContentDescription(getString(R.string.kbd_desc_left));
        setCenteredButtonIcon(btnLeft, R.drawable.ic_key_left, 20);
        btnLeft.setOnClickListener(v -> {
            syncCursorToView(v);
            moveCursor(-1);
        });
        row.addView(btnLeft);
        btns.add(btnLeft);

        Button btnRight = makeKeyButton("", KEY_STYLE_ACTION, 0.85f, "ACTION_RIGHT", dp(42), 17, false);
        btnRight.setContentDescription(getString(R.string.kbd_desc_right));
        setCenteredButtonIcon(btnRight, R.drawable.ic_key_right, 20);
        btnRight.setOnClickListener(v -> {
            syncCursorToView(v);
            moveCursor(1);
        });
        row.addView(btnRight);
        btns.add(btnRight);

        Button btnClear = makeKeyButton(getString(R.string.kbd_clear), KEY_STYLE_ACTION, 1.4f, "ACTION_CLEAR", dp(42), 15, true);
        btnClear.setOnClickListener(v -> {
            syncCursorToView(v);
            clearAllText();
        });
        row.addView(btnClear);
        btns.add(btnClear);

        btnSubmit = makeKeyButton(getString(R.string.kbd_action_enter), KEY_STYLE_ACCENT, 1.75f, "ACTION_SUBMIT", dp(42), 14, false);
        setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_enter));
        btnSubmit.setOnClickListener(v -> {
            syncCursorToView(v);
            performSubmit();
        });
        row.addView(btnSubmit);
        btns.add(btnSubmit);

        return btns;
    }

    private LinearLayout makeRowLayout(int bottomMarginPx, int topMarginPx) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBaselineAligned(false);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setClipChildren(false);
        row.setClipToPadding(false);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.bottomMargin = bottomMarginPx;
        rlp.topMargin = topMarginPx;
        keysContainer.addView(row, rlp);
        return row;
    }

    private static final class CenteredForegroundDrawable extends DrawableWrapper {
        private final int sizePx;

        CenteredForegroundDrawable(Drawable inner, int sizePx) {
            super(inner);
            this.sizePx = sizePx;
        }

        @Override
        public int getIntrinsicWidth() {
            return sizePx;
        }

        @Override
        public int getIntrinsicHeight() {
            return sizePx;
        }
    }

    private static final class CenteredImageSpan extends ReplacementSpan {
        private final Drawable drawable;
        private final int sizePx;
        private final int gapPx;
        private final boolean rtl;

        CenteredImageSpan(Drawable drawable, int sizePx, int gapPx, boolean rtl) {
            this.drawable = drawable;
            this.sizePx = sizePx;
            this.gapPx = gapPx;
            this.rtl = rtl;
            this.drawable.setBounds(0, 0, sizePx, sizePx);
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return sizePx + gapPx;
        }

        @Override
        public void draw(Canvas canvas, CharSequence text, int start, int end,
                         float x, int top, int y, int bottom, Paint paint) {
            int dy = top + ((bottom - top) - sizePx) / 2;
            float dx = rtl ? (x + gapPx) : x;
            canvas.save();
            canvas.translate(dx, dy);
            drawable.draw(canvas);
            canvas.restore();
        }
    }

    private void setCenteredButtonIcon(Button b, int resId, int sizeDp) {
        if (b == null) return;
        b.setText("");
        b.setCompoundDrawables(null, null, null, null);
        b.setCompoundDrawablePadding(0);
        b.setPadding(0, 0, 0, 0);
        Drawable d = getDrawable(resId);
        if (d != null) {
            d = d.mutate();
            b.setForeground(new CenteredForegroundDrawable(d, dp(sizeDp)));
            b.setForegroundGravity(Gravity.CENTER);
        } else {
            b.setForeground(null);
        }
    }

    private void setButtonIconAndText(Button b, int resId, int sizeDp, String label) {
        if (b == null) return;
        String safe = (label != null) ? label : "";
        b.setCompoundDrawables(null, null, null, null);
        b.setCompoundDrawablePadding(0);
        b.setForeground(null);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(6), 0, dp(6), 0);
        b.setContentDescription(safe);
        Drawable d = getDrawable(resId);
        if (d != null) {
            boolean isRtl = (b.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL)
                    || (getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL);
            SpannableStringBuilder sb = new SpannableStringBuilder("\uFFFC" + safe);
            sb.setSpan(new CenteredImageSpan(d.mutate(), dp(sizeDp), dp(4), isRtl), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            b.setText(sb);
        } else {
            b.setText(safe);
        }
    }

    private void configureVoiceButtonIcon() {
        if (btnVoice == null) return;
        int micRes = (hvPalette != null && hvPalette.isDay) ? R.drawable.ic_mic_day : R.drawable.ic_mic_dark;
        lastVoiceMicRes = micRes;
        setCenteredButtonIcon(btnVoice, micRes, 22);
    }

    private Button makeKeyButton(String text, int bgRes, float weight, String tag,
                                 int heightPx, int textSp, boolean autoSize) {
        Button b = new Button(this);
        b.setId(View.generateViewId());
        b.setTag(tag);
        b.setText(text);
        b.setAllCaps(false);
        b.setGravity(Gravity.CENTER);
        b.setIncludeFontPadding(false);
        b.setTypeface(StormHyperVelvetTheme.resolveTypeface(hvFont, true));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
        if (bgRes == KEY_STYLE_ACCENT) {
            b.setTextColor(StormHyperVelvetTheme.BTN_FG_WHITE);
            b.setBackground(StormHyperVelvetTheme.makeJewelButtonDrawable(
                    this, hvPalette, hvAccent.btnTop, hvAccent.btnBot, 6));
        } else {
            b.setTextColor(COLOR_TEXT_PRIMARY);
            b.setBackground(StormHyperVelvetTheme.makeVelvetFieldDrawable(this, hvPalette, hvAccent, 6));
        }
        if (text != null && !text.isEmpty()) {
            b.setContentDescription(text);
        }
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(dp(4), 0, dp(4), 0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setFocusable(false);
        b.setFocusableInTouchMode(false);
        b.setClickable(true);
        if (autoSize && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            int minSp = Math.max(11, textSp - 4);
            b.setAutoSizeTextTypeUniformWithConfiguration(
                    minSp, textSp, 1, TypedValue.COMPLEX_UNIT_SP);
        }

        // Air mouse / pointer smooth hover feedback synchronized with logical cursor
        b.setOnHoverListener((v, event) -> {
            int act = event.getActionMasked();
            if (act == MotionEvent.ACTION_HOVER_ENTER) {
                v.setHovered(true);
                syncCursorToView(v);
            } else if (act == MotionEvent.ACTION_HOVER_EXIT) {
                v.setHovered(false);
            }
            return false;
        });

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, heightPx, weight);
        lp.gravity = Gravity.CENTER_VERTICAL;
        lp.leftMargin = dp(2);
        lp.rightMargin = dp(2);
        b.setLayoutParams(lp);
        return b;
    }

    private Locale activeLocale() {
        return (currentMode == MODE_RU) ? LOCALE_RU : LOCALE_EN;
    }

    private String applyCase(String s) {
        if (shiftState == SHIFT_LOWER) return s;
        return s.toUpperCase(activeLocale());
    }

    private void refreshLetterLabels() {
        for (Button b : letterButtons) {
            Object rawObj = b.getTag(R.id.tv_key_raw);
            if (rawObj instanceof String) {
                b.setText(applyCase((String) rawObj));
            }
        }
        updateActionStates();
    }

    private void updateActionStates() {
        if (btnShift != null) {
            boolean sym = (currentMode == MODE_SYM);
            if (sym) {
                setButtonIconAndText(btnShift, R.drawable.ic_key_shift, 15, currentLang == MODE_EN ? "ABC" : "АБВ");
                btnShift.setTextColor(COLOR_TEXT_SECONDARY);
                btnShift.setSelected(false);
            } else if (shiftState == SHIFT_CAPS) {
                setButtonIconAndText(btnShift, R.drawable.ic_key_shift, 15, "CAPS");
                btnShift.setTextColor(COLOR_WARNING);
                btnShift.setSelected(true);
            } else if (shiftState == SHIFT_ONCE) {
                setButtonIconAndText(btnShift, R.drawable.ic_key_shift, 15, currentMode == MODE_EN ? "Abc" : "Абв");
                btnShift.setTextColor(COLOR_ACCENT);
                btnShift.setSelected(true);
            } else {
                setButtonIconAndText(btnShift, R.drawable.ic_key_shift, 15, currentMode == MODE_EN ? "abc" : "абв");
                btnShift.setTextColor(COLOR_TEXT_PRIMARY);
                btnShift.setSelected(false);
            }
            // Keep enabled so both Air Mouse and D-pad can exit MODE_SYM with Shift consistently
            btnShift.setEnabled(true);
        }
        if (btnSym != null) {
            btnSym.setText(currentMode == MODE_SYM ? (currentLang == MODE_EN ? "ABC" : "АБВ") : "123");
            btnSym.setSelected(currentMode == MODE_SYM);
            btnSym.setTextColor(currentMode == MODE_SYM ? COLOR_WARNING : COLOR_TEXT_PRIMARY);
        }
        if (btnLang != null) {
            btnLang.setText(currentLang == MODE_RU ? "RU" : "EN");
            btnLang.setTextColor(COLOR_ACCENT);
        }
        updateVoiceButtonVisuals();
    }

    private void updateSubmitLabel(EditorInfo info) {
        if (btnSubmit == null) return;
        int action = (info != null) ? (info.imeOptions & EditorInfo.IME_MASK_ACTION) : EditorInfo.IME_ACTION_NONE;
        if (action == EditorInfo.IME_ACTION_SEARCH) {
            setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_search));
        } else if (action == EditorInfo.IME_ACTION_GO) {
            setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_go));
        } else if (action == EditorInfo.IME_ACTION_SEND) {
            setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_send));
        } else if (action == EditorInfo.IME_ACTION_NEXT) {
            setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_next));
        } else {
            setButtonIconAndText(btnSubmit, R.drawable.ic_key_check, 16, getString(R.string.kbd_action_enter));
        }
    }

    private void cycleShift() {
        if (currentMode == MODE_SYM) {
            currentMode = currentLang;
            shiftState = SHIFT_ONCE;
            rebuildKeyboard(true);
            return;
        }
        shiftState = (shiftState + 1) % 3;
        refreshLetterLabels();
    }

    private void toggleSymbolsMode() {
        if (currentMode == MODE_SYM) {
            currentMode = currentLang;
        } else {
            currentMode = MODE_SYM;
        }
        rebuildKeyboard(true);
    }

    private void toggleLanguage() {
        currentLang = (currentLang == MODE_RU) ? MODE_EN : MODE_RU;
        currentMode = currentLang;
        // Drop cached symbol layout so language-specific quick-row tokens rebuild cleanly
        if (modeCache[MODE_SYM] != null && modeCache[MODE_SYM].container != null && keysContainer != null) {
            keysContainer.removeView(modeCache[MODE_SYM].container);
        }
        modeCache[MODE_SYM] = null;
        rebuildKeyboard(true);
    }

    private void commitLetter(String raw) {
        String out = applyCase(raw);
        commitToken(out);
        if (shiftState == SHIFT_ONCE) {
            shiftState = SHIFT_LOWER;
            refreshLetterLabels();
        }
    }

    private void commitToken(String text) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.commitText(text, 1);
    }

    private void sendBackspace() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        CharSequence before = ic.getTextBeforeCursor(2, 0);
        int delLen = 1;
        if (before != null && before.length() >= 2) {
            char last = before.charAt(before.length() - 1);
            char prev = before.charAt(before.length() - 2);
            if (Character.isLowSurrogate(last) && Character.isHighSurrogate(prev)) {
                delLen = 2;
            }
        }
        ic.deleteSurroundingText(delLen, 0);
    }

    private void sendForwardDelete() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        CharSequence sel = ic.getSelectedText(0);
        if (sel != null && sel.length() > 0) {
            ic.commitText("", 1);
            return;
        }
        CharSequence after = ic.getTextAfterCursor(2, 0);
        int delLen = 1;
        if (after != null && after.length() >= 2) {
            char first = after.charAt(0);
            char second = after.charAt(1);
            if (Character.isHighSurrogate(first) && Character.isLowSurrogate(second)) {
                delLen = 2;
            }
        }
        ic.deleteSurroundingText(0, delLen);
    }

    private void clearAllText() {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ic.beginBatchEdit();
        try {
            ic.finishComposingText();
            ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
            if (et != null && et.text != null) {
                int len = et.text.length();
                if (len > 0) {
                    ic.setSelection(0, len);
                    ic.commitText("", 1);
                }
            } else {
                // Async WebView / Chromium editors often return null ExtractedText:
                // inspect surrounding text directly rather than relying solely on async selectAll.
                CharSequence before = ic.getTextBeforeCursor(4096, 0);
                CharSequence after = ic.getTextAfterCursor(4096, 0);
                int bLen = (before != null) ? before.length() : 0;
                int aLen = (after != null) ? after.length() : 0;
                if (bLen > 0 || aLen > 0) {
                    ic.deleteSurroundingText(bLen, aLen);
                } else {
                    if (ic.performContextMenuAction(android.R.id.selectAll)) {
                        ic.commitText("", 1);
                    }
                    ic.deleteSurroundingText(4096, 4096);
                }
            }
        } finally {
            ic.endBatchEdit();
        }
    }

    private void moveCursor(int delta) {
        InputConnection ic = getCurrentInputConnection();
        if (ic == null) return;
        ExtractedText et = ic.getExtractedText(new ExtractedTextRequest(), 0);
        if (et != null && et.text != null && et.selectionEnd >= 0) {
            int offset = Math.max(0, et.startOffset);
            int localPos = Math.max(0, Math.min(et.text.length(), et.selectionEnd + delta));
            int absPos = offset + localPos;
            ic.setSelection(absPos, absPos);
        } else {
            sendDownUpKeyEvents(delta < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT);
        }
    }

    private void performSubmit() {
        InputConnection ic = getCurrentInputConnection();
        EditorInfo info = getCurrentInputEditorInfo();
        if (ic != null && info != null) {
            int action = info.imeOptions & EditorInfo.IME_MASK_ACTION;
            boolean noEnterAction = (info.imeOptions & EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0;
            if (!noEnterAction && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
                if (ic.performEditorAction(action)) {
                    return;
                }
            }
        }
        sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER);
    }

    private void ensureVoiceEngine() {
        if (offlineVoice != null) return;
        offlineVoice = new StormOfflineVoice(this, new StormOfflineVoice.Listener() {
            @Override
            public void onDictationStarting(boolean loadingModel) {
                voiceSpeechActive = false;
                updateVoiceButtonVisuals();
                String msg = getString(loadingModel ? R.string.kbd_voice_loading : R.string.kbd_voice_speak);
                showStatus(msg, COLOR_WARNING, 0L);
            }

            @Override
            public void onDictationListening() {
                updateVoiceButtonVisuals();
                showStatus(getString(R.string.kbd_voice_speak), COLOR_WARNING, 0L);
            }

            @Override
            public void onAudioActivity(boolean active) {
                voiceSpeechActive = active;
                updateVoiceButtonVisuals();
            }

            @Override
            public void onDictationPartial(String partial) {
                showStatus(getString(R.string.kbd_voice_partial, partial), COLOR_WARNING, 0L);
            }

            @Override
            public void onDictationFinal(String text, boolean hadAudio, boolean silenced) {
                voiceSpeechActive = false;
                if (offlineVoice == null || !offlineVoice.isDictating()) {
                    demoteMicForeground();
                }
                updateVoiceButtonVisuals();
                String trimmed = (text == null) ? "" : text.trim();
                if (trimmed.isEmpty()) {
                    if (silenced) {
                        showStatus(getString(R.string.kbd_voice_silenced), COLOR_WARNING, 2400L);
                    } else if (!hadAudio) {
                        showStatus(getString(R.string.kbd_voice_no_audio), COLOR_WARNING, 2600L);
                    } else {
                        showStatus(getString(R.string.kbd_voice_unrecognized), COLOR_TEXT_SECONDARY, 1800L);
                    }
                    return;
                }
                if (!sInputViewVisible || !isInputViewShown()) {
                    return;
                }
                String out = applyVoiceCase(trimmed);
                commitToken(out);
                if (shiftState == SHIFT_ONCE) {
                    shiftState = SHIFT_LOWER;
                    refreshLetterLabels();
                }
                showStatus(out, COLOR_SUCCESS, 2000L);
            }

            @Override
            public void onVoiceUnavailable(String reason) {
                voiceSpeechActive = false;
                if (offlineVoice == null || !offlineVoice.isDictating()) {
                    demoteMicForeground();
                }
                updateVoiceButtonVisuals();
                if (reason != null) {
                    showStatus(reason, COLOR_WARNING, 2800L);
                } else {
                    hideStatusBar();
                }
            }
        });
    }

    private String applyVoiceCase(String trimmed) {
        if (TextUtils.isEmpty(trimmed)) return trimmed;
        if (shiftState == SHIFT_CAPS) {
            return trimmed.toUpperCase(LOCALE_RU);
        }
        if (shiftState == SHIFT_ONCE) {
            int firstCp = trimmed.codePointAt(0);
            int charCount = Character.charCount(firstCp);
            String first = trimmed.substring(0, charCount).toUpperCase(LOCALE_RU);
            return first + trimmed.substring(charCount);
        }
        return trimmed;
    }

    private void toggleVoiceDictation() {
        ensureVoiceEngine();
        if (offlineVoice.isDictating()) {
            offlineVoice.stopAndCommitDictation();
            updateVoiceButtonVisuals();
        } else {
            promoteMicForeground();
            offlineVoice.startDictation();
            updateVoiceButtonVisuals();
        }
    }

    private void handleRemoteMicPress() {
        handler.post(() -> {
            if (!isInputViewShown()) return;
            handler.removeCallbacks(idleUnloadModelRunnable);
            ensureVoiceEngine();
            if (offlineVoice.isDictating()) {
                offlineVoice.stopAndCommitDictation();
            } else {
                promoteMicForeground();
                offlineVoice.triggerRemoteMicCapture();
            }
            updateVoiceButtonVisuals();
        });
    }

    private void promoteMicForeground() {
        if (voiceForegroundActive) return;
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "Skipping microphone FGS: RECORD_AUDIO not granted");
            return;
        }
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                        VOICE_CHANNEL_ID, getString(R.string.kbd_voice_channel), NotificationManager.IMPORTANCE_MIN);
                ch.setSound(null, null);
                ch.enableVibration(false);
                ch.setShowBadge(false);
                nm.createNotificationChannel(ch);
            }
            Notification.Builder nb = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    ? new Notification.Builder(this, VOICE_CHANNEL_ID)
                    : new Notification.Builder(this);
            Notification notif = nb
                    .setContentTitle("STORM TV Keyboard")
                    .setContentText(getString(R.string.kbd_voice_notif_text))
                    .setSmallIcon(R.drawable.ic_mic)
                    .setOngoing(true)
                    .build();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startForeground(VOICE_NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
            } else {
                startForeground(VOICE_NOTIF_ID, notif);
            }
            voiceForegroundActive = true;
            Log.i(TAG, "Promoted StormImeService to microphone FGS");
        } catch (Throwable t) {
            Log.w(TAG, "Failed to start microphone FGS", t);
        }
    }

    private void demoteMicForeground() {
        if (!voiceForegroundActive) return;
        try {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } catch (Throwable ignored) { android.util.Log.d("StormIme", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        voiceForegroundActive = false;
    }

    private void updateVoiceButtonVisuals() {
        if (btnVoice == null) return;
        boolean dict = (offlineVoice != null && offlineVoice.isDictating());
        btnVoice.setSelected(dict);
        int micRes = dict
                ? R.drawable.ic_mic_active
                : ((hvPalette != null && hvPalette.isDay) ? R.drawable.ic_mic_day : R.drawable.ic_mic_dark);
        if (micRes != lastVoiceMicRes) {
            lastVoiceMicRes = micRes;
            setCenteredButtonIcon(btnVoice, micRes, 22);
        }
    }

    private void hideStatusBar() {
        if (statusView == null) return;
        handler.removeCallbacks(hideStatusRunnable);
        statusView.setText("");
        statusView.setTextColor(COLOR_TEXT_PRIMARY);
        statusView.setVisibility(View.GONE);
    }

    private void showStatus(String msg, int color, long durationMs) {
        if (statusView == null) return;
        handler.removeCallbacks(hideStatusRunnable);
        statusView.setTextColor(color);
        statusView.setText(msg);
        statusView.setVisibility(View.VISIBLE);
        if (durationMs > 0L) {
            handler.postDelayed(hideStatusRunnable, durationMs);
        }
    }

    private boolean isHandledShortcutKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_SHIFT_LEFT:
            case KeyEvent.KEYCODE_SHIFT_RIGHT:
            case KeyEvent.KEYCODE_CAPS_LOCK:
            case KeyEvent.KEYCODE_PROG_YELLOW:
            case KeyEvent.KEYCODE_F1:
            case KeyEvent.KEYCODE_INFO:
            case KeyEvent.KEYCODE_GUIDE:
            case KeyEvent.KEYCODE_CHANNEL_UP:
            case KeyEvent.KEYCODE_PAGE_UP:
            case KeyEvent.KEYCODE_PROG_BLUE:
            case KeyEvent.KEYCODE_F2:
            case KeyEvent.KEYCODE_STAR:
            case KeyEvent.KEYCODE_CHANNEL_DOWN:
            case KeyEvent.KEYCODE_PAGE_DOWN:
            case KeyEvent.KEYCODE_LANGUAGE_SWITCH:
            case KeyEvent.KEYCODE_EXPLORER:
            case KeyEvent.KEYCODE_PROG_GREEN:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
            case KeyEvent.KEYCODE_F3:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_MEDIA_PLAY:
            case KeyEvent.KEYCODE_F5:
            case KeyEvent.KEYCODE_MEDIA_PREVIOUS:
            case KeyEvent.KEYCODE_MEDIA_NEXT:
            case KeyEvent.KEYCODE_DEL:
            case KeyEvent.KEYCODE_FORWARD_DEL:
            case KeyEvent.KEYCODE_PROG_RED:
            case KeyEvent.KEYCODE_F4:
                return true;
            default:
                return (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9);
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isInputViewShown()) {
            return super.onKeyDown(keyCode, event);
        }
        if (keyCode == KeyEvent.KEYCODE_ASSIST
                || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST
                || keyCode == KeyEvent.KEYCODE_SEARCH) {
            if (keyCode == KeyEvent.KEYCODE_SEARCH) {
                android.view.InputDevice dev = event.getDevice();
                boolean isFullKeyboard = (dev != null
                        && dev.getKeyboardType() == android.view.InputDevice.KEYBOARD_TYPE_ALPHABETIC);
                if (isFullKeyboard) {
                    return super.onKeyDown(keyCode, event);
                }
            }
            if (event.getRepeatCount() == 0) {
                handleRemoteMicPress();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (event.getRepeatCount() == 0) {
                backLongHandled = false;
                event.startTracking();
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            moveCursorHorizontal(-1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            moveCursorHorizontal(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            moveCursorVertical(-1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            moveCursorVertical(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            if (activeKey == null) {
                focusDefaultKey();
            }
            if (activeKey != null) {
                if (event.getRepeatCount() == 0) {
                    final Button pressedKey = activeKey;
                    pressedKey.setPressed(true);
                    handler.postDelayed(() -> pressedKey.setPressed(false), 90L);
                    pressedKey.performClick();
                } else {
                    Object tag = activeKey.getTag();
                    if ("ACTION_BKSP".equals(tag)
                            || "ACTION_LEFT".equals(tag)
                            || "ACTION_RIGHT".equals(tag)) {
                        activeKey.performClick();
                    }
                }
            }
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PREVIOUS) {
            moveCursor(-1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_NEXT) {
            moveCursor(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_FORWARD_DEL) {
            sendForwardDelete();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DEL
                || keyCode == KeyEvent.KEYCODE_PROG_RED
                || keyCode == KeyEvent.KEYCODE_F4) {
            sendBackspace();
            return true;
        }
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            int uc = event.getUnicodeChar();
            if (uc != 0) {
                commitToken(new String(Character.toChars(uc)));
            } else {
                commitToken(String.valueOf((char) ('0' + (keyCode - KeyEvent.KEYCODE_0))));
            }
            return true;
        }
        if (isHandledShortcutKey(keyCode)) {
            if (event.getRepeatCount() == 0) {
                switch (keyCode) {
                    case KeyEvent.KEYCODE_MENU:
                    case KeyEvent.KEYCODE_SHIFT_LEFT:
                    case KeyEvent.KEYCODE_SHIFT_RIGHT:
                    case KeyEvent.KEYCODE_CAPS_LOCK:
                    case KeyEvent.KEYCODE_PROG_YELLOW:
                    case KeyEvent.KEYCODE_F1:
                        cycleShift();
                        break;
                    case KeyEvent.KEYCODE_INFO:
                    case KeyEvent.KEYCODE_GUIDE:
                    case KeyEvent.KEYCODE_CHANNEL_UP:
                    case KeyEvent.KEYCODE_PAGE_UP:
                    case KeyEvent.KEYCODE_PROG_BLUE:
                    case KeyEvent.KEYCODE_F2:
                    case KeyEvent.KEYCODE_STAR:
                        toggleSymbolsMode();
                        break;
                    case KeyEvent.KEYCODE_CHANNEL_DOWN:
                    case KeyEvent.KEYCODE_PAGE_DOWN:
                    case KeyEvent.KEYCODE_LANGUAGE_SWITCH:
                    case KeyEvent.KEYCODE_EXPLORER:
                    case KeyEvent.KEYCODE_PROG_GREEN:
                    case KeyEvent.KEYCODE_MEDIA_REWIND:
                    case KeyEvent.KEYCODE_F3:
                        toggleLanguage();
                        break;
                    case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                    case KeyEvent.KEYCODE_MEDIA_PLAY:
                    case KeyEvent.KEYCODE_F5:
                        performSubmit();
                        break;
                    default:
                        break;
                }
            }
            // Consume repeats too so held shortcuts never leak to host apps
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onKeyLongPress(int keyCode, KeyEvent event) {
        if (isInputViewShown() && (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE)) {
            backLongHandled = true;
            handler.removeCallbacks(backRepeatRunnable);
            sendBackspace();
            handler.postDelayed(backRepeatRunnable, 240L);
            return true;
        }
        return super.onKeyLongPress(keyCode, event);
    }

    @Override
    public boolean onKeyUp(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            handler.removeCallbacks(backRepeatRunnable);
            if (isInputViewShown()) {
                if (!backLongHandled) {
                    requestHideSelf(0);
                }
                backLongHandled = false;
                return true;
            }
        }
        if (isInputViewShown()) {
            if (keyCode == KeyEvent.KEYCODE_ASSIST
                    || keyCode == KeyEvent.KEYCODE_VOICE_ASSIST
                    || keyCode == KeyEvent.KEYCODE_SEARCH
                    || keyCode == KeyEvent.KEYCODE_DPAD_UP
                    || keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                    || keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                    || keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                    || keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                    || keyCode == KeyEvent.KEYCODE_ENTER
                    || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER
                    || isHandledShortcutKey(keyCode)) {
                return true;
            }
        }
        return super.onKeyUp(keyCode, event);
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
