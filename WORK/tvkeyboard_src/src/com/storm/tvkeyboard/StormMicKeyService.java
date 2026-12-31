package com.storm.tvkeyboard;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Routes the remote Mic button to STORM TV Keyboard when the on-screen keyboard is open,
 * or forwards dedicated Mic / Assist keys (and launcher KEYCODE_SEARCH) to ATV Search
 * without hijacking KEYCODE_SEARCH inside regular foreground applications.
 */
public class StormMicKeyService extends AccessibilityService {
    private static final String TAG = "StormMicKeySvc";
    private static final String ATV_SEARCH_PKG = "com.tvvoicesearch.app";
    private static final String ATV_SEARCH_ACT = "com.tvvoicesearch.app.VoiceSearchActivity";

    private static final Set<Integer> REMOTE_MIC_SCANCODES = new HashSet<>(Arrays.asList(
            217, 582, 583
    ));
    private static final Set<String> HOME_LAUNCHERS = new HashSet<>(Arrays.asList(
            "com.spocky.projengmenu",
            "com.android.tv.launcher",
            "com.google.android.tvlauncher"
    ));

    private int consumedDownKeyCode = -1;
    private volatile String lastWindowPkg = null;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event != null && event.getEventType() == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            CharSequence pkg = event.getPackageName();
            if (pkg != null && pkg.length() > 0) {
                lastWindowPkg = pkg.toString();
            }
        }
    }

    @Override
    public void onInterrupt() {
        consumedDownKeyCode = -1;
    }

    @Override
    protected boolean onKeyEvent(KeyEvent event) {
        if (event == null) return false;
        int keyCode = event.getKeyCode();
        if (keyCode != KeyEvent.KEYCODE_SEARCH
                && keyCode != KeyEvent.KEYCODE_ASSIST
                && keyCode != KeyEvent.KEYCODE_VOICE_ASSIST) {
            return false;
        }

        int action = event.getAction();
        if (action == KeyEvent.ACTION_UP || event.isCanceled()) {
            if (consumedDownKeyCode == keyCode) {
                consumedDownKeyCode = -1;
                return true;
            }
            return false;
        }
        if (action != KeyEvent.ACTION_DOWN) {
            return false;
        }

        if (StormImeService.isKeyboardVisible()) {
            InputDevice dev = event.getDevice();
            boolean isFullKeyboard = (dev != null
                    && dev.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC);
            if (keyCode == KeyEvent.KEYCODE_SEARCH && isFullKeyboard) {
                return false;
            }
            consumedDownKeyCode = keyCode;
            if (event.getRepeatCount() == 0) {
                Log.i(TAG, "Intercepted remote Mic keyCode=" + keyCode + " while IME visible");
                StormImeService.onRemoteMicPressed();
            }
            return true;
        }

        AccessibilityNodeInfo root = getSafeRootWindow();
        String activePkg = null;
        if (root != null) {
            CharSequence pkg = root.getPackageName();
            if (pkg != null && pkg.length() > 0) {
                activePkg = pkg.toString();
            }
        }
        if (activePkg == null) {
            activePkg = lastWindowPkg;
        }
        if (ATV_SEARCH_PKG.equals(activePkg)) {
            recycleCompat(root);
            return false;
        }

        if (keyCode == KeyEvent.KEYCODE_SEARCH) {
            InputDevice dev = event.getDevice();
            boolean isFullKeyboard = (dev != null
                    && dev.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC);
            boolean editableFocused = isInputFocusedEditable(root);
            boolean isDedicatedMicScan = REMOTE_MIC_SCANCODES.contains(event.getScanCode());
            boolean isHomeLauncher = (activePkg != null && HOME_LAUNCHERS.contains(activePkg));
            recycleCompat(root);
            if (isFullKeyboard || editableFocused || (!isDedicatedMicScan && !isHomeLauncher)) {
                return false;
            }
        } else {
            recycleCompat(root);
        }

        consumedDownKeyCode = keyCode;
        if (event.getRepeatCount() == 0) {
            launchAtvSearch();
        }
        return true;
    }

    private AccessibilityNodeInfo getSafeRootWindow() {
        try {
            return getRootInActiveWindow();
        } catch (Throwable t) {
            Log.w(TAG, "getRootInActiveWindow failed", t);
            return null;
        }
    }

    private boolean isInputFocusedEditable(AccessibilityNodeInfo root) {
        if (root == null) return false;
        AccessibilityNodeInfo focus = null;
        try {
            focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
            return focus != null && focus.isEditable();
        } catch (Throwable t) {
            Log.w(TAG, "findFocus failed", t);
            return false;
        } finally {
            recycleCompat(focus);
        }
    }

    private static void recycleCompat(AccessibilityNodeInfo node) {
        if (node != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle();
            } catch (Throwable ignored) { android.util.Log.d("StormMicKey", "ignored: " + (ignored != null ? ignored.getMessage() : "null")); }
        }
    }

    private void launchAtvSearch() {
        try {
            Intent intent = new Intent();
            intent.setComponent(new ComponentName(ATV_SEARCH_PKG, ATV_SEARCH_ACT));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(intent);
        } catch (Throwable t) {
            Log.w(TAG, "Failed direct VoiceSearchActivity launch, falling back", t);
            try {
                Intent fallback = new Intent("android.intent.action.VOICE_ASSIST");
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(fallback);
            } catch (Throwable t2) {
                Log.w(TAG, "Fallback VOICE_ASSIST launch failed", t2);
            }
        }
    }
}
