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
 * The physical trigger key is always consumed. If the foreground app is listed in
 * inject_keys, an alternate key is injected via Shizuku so the app can act on it
 * (mpvNova listens for KEYCODE_F1 to skip to the next chapter). This keeps NVIDIA's
 * Netflix key hook from ever seeing the physical key.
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
            Log.i(TAG, "service info flags=0x" + Integer.toHexString(info.flags)
                    + " capabilities=0x" + Integer.toHexString(info.getCapabilities()));
        }
        rememberForegroundPackage();
        Log.i(TAG, "service connected; trigger=" + Keys.keyName(config.triggerKeycode));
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
        if (!current.enabled) {
            return false;
        }

        String packageName = currentForegroundPackage();
        boolean ownApp = getPackageName().equals(packageName);
        int keyCode = event.getKeyCode();

        if (ownApp) {
            // Capture the next non-navigation key inside our own UI without letting it reach
            // the system Netflix hook. D-pad/Back still operate the dialog normally.
            if (CaptureBus.isActive() && !Keys.isReservedForCapture(keyCode)) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                    Log.i(TAG, "capture " + Keys.keyName(keyCode));
                    CaptureBus.postKey(keyCode);
                }
                return true;
            }
            // Never pass the trigger key through even in our own activity.
            if (keyCode == current.triggerKeycode) {
                Log.i(TAG, "trigger " + Keys.keyName(keyCode) + " foreground="
                        + packageName + " -> consume (own UI)");
                return true;
            }
            return false;
        }

        if (keyCode != current.triggerKeycode) {
            return false;
        }

        int injectKeycode = current.injectKeyFor(packageName);
        Log.i(TAG, "trigger " + Keys.keyName(keyCode)
                + " action=" + event.getAction()
                + " foreground=" + packageName
                + (injectKeycode > 0
                        ? " -> consume + inject " + Keys.keyName(injectKeycode)
                        : " -> consume"));
        if (injectKeycode > 0
                && event.getAction() == KeyEvent.ACTION_DOWN
                && event.getRepeatCount() == 0) {
            KeyInjector.injectKey(injectKeycode);
        }
        return true;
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
