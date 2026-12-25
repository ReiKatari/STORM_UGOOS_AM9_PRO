package com.storm.tvkeyboard;

import android.accessibilityservice.AccessibilityService;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Build;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Routes the remote Mic button to STORM TV Keyboard when the on-screen keyboard is open,
 * or forwards to ATV Search when the keyboard is hidden.
 */
public class StormMicKeyService extends AccessibilityService {
    private static final String TAG = "StormMicKeySvc";
    private static final String ATV_SEARCH_PKG = "com.tvvoicesearch.app";
    private static final String ATV_SEARCH_ACT = "com.tvvoicesearch.app.VoiceSearchActivity";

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
            consumedDownKeyCode = keyCode;
            if (event.getRepeatCount() == 0) {
                Log.i(TAG, "Intercepted remote Mic keyCode=" + keyCode + " while IME visible");
                StormImeService.onRemoteMicPressed();
            }
            return true;
        }

        String activePkg = getActiveWindowPackage();
        if (activePkg == null) {
            activePkg = lastWindowPkg;
        }
        if (ATV_SEARCH_PKG.equals(activePkg)) {
            return false;
        }

        consumedDownKeyCode = keyCode;
        if (event.getRepeatCount() == 0) {
            launchAtvSearch();
        }
        return true;
    }

    private String getActiveWindowPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root == null) return null;
            CharSequence pkg = root.getPackageName();
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                root.recycle();
            }
            return pkg != null ? pkg.toString() : null;
        } catch (Throwable t) {
            Log.w(TAG, "getActiveWindowPackage failed", t);
            return null;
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
