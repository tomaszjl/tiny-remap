package dev.tjl.tinyremap;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.SharedPreferences;
import android.util.Log;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

/**
 * Filters one configured key event globally.
 *
 * The trigger key is consumed everywhere except in this app's own UI (so the
 * capture dialog can read it) and in configured passthrough packages (default:
 * mpvNova release/debug, so its built-in next-chapter shortcut still receives
 * the key).
 */
public class KeyFilterService extends AccessibilityService {
    private static final String TAG = "TinyRemap";

    private volatile Config config = new Config();
    private String lastPackage;
    private SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener prefListener =
            new SharedPreferences.OnSharedPreferenceChangeListener() {
                @Override
                public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String key) {
                    config = Config.load(KeyFilterService.this);
                    Log.i(TAG, "config reloaded: " + config.toJson());
                }
            };

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        prefs = getSharedPreferences(Config.PREFS_NAME, MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(prefListener);
        config = Config.load(this);

        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            info.flags |= AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS;
            setServiceInfo(info);
        }
        rememberForegroundPackage();
        Log.i(TAG, "service connected; trigger="
                + KeyEvent.keyCodeToString(config.triggerKeycode));
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null) {
            return;
        }
        CharSequence packageName = event.getPackageName();
        if (packageName != null) {
            lastPackage = packageName.toString();
        }
    }

    @Override
    public boolean onKeyEvent(KeyEvent event) {
        if (event == null) {
            return false;
        }
        Config current = config;
        if (!current.enabled || event.getKeyCode() != current.triggerKeycode) {
            return false;
        }

        String packageName = currentForegroundPackage();
        boolean passthrough = packageName != null
                && (packageName.equals(getPackageName()) || current.isPassthrough(packageName));
        Log.i(TAG, "trigger " + KeyEvent.keyCodeToString(event.getKeyCode())
                + " action=" + event.getAction()
                + " foreground=" + packageName
                + (passthrough ? " -> pass" : " -> consume"));
        return !passthrough;
    }

    private String currentForegroundPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null) {
                CharSequence packageName = root.getPackageName();
                if (packageName != null) {
                    lastPackage = packageName.toString();
                    return lastPackage;
                }
            }
        } catch (Exception ignored) {
        }
        return lastPackage;
    }

    private void rememberForegroundPackage() {
        try {
            AccessibilityNodeInfo root = getRootInActiveWindow();
            if (root != null && root.getPackageName() != null) {
                lastPackage = root.getPackageName().toString();
            }
        } catch (Exception ignored) {
        }
    }

    @Override
    public void onInterrupt() {
        // Nothing to interrupt.
    }

    @Override
    public void onDestroy() {
        if (prefs != null) {
            prefs.unregisterOnSharedPreferenceChangeListener(prefListener);
        }
        super.onDestroy();
    }
}
