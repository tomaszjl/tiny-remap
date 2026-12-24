package dev.tjl.tinyremap;

import android.content.pm.PackageManager;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import rikka.shizuku.Shizuku;
import rikka.shizuku.ShizukuRemoteProcess;

/**
 * Injects a key event as the shell user through Shizuku.
 *
 * The physical trigger key is always consumed by the accessibility service (so NVIDIA's
 * Netflix hook never sees it). For mpvNova we then inject an alternate key that mpvNova's
 * "Remote button for next chapter" preference listens for.
 */
final class KeyInjector {
    private static final String TAG = "TinyRemap";

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private KeyInjector() {
    }

    static boolean isShizukuRunning() {
        try {
            return Shizuku.pingBinder();
        } catch (Throwable t) {
            return false;
        }
    }

    static boolean hasPermission() {
        try {
            if (!isShizukuRunning()) {
                return false;
            }
            return Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) {
            return false;
        }
    }

    static void requestPermission() {
        try {
            Shizuku.requestPermission(0);
        } catch (Throwable t) {
            Log.e(TAG, "requestPermission failed", t);
        }
    }

    static void injectKey(final int keyCode) {
        EXECUTOR.execute(() -> {
            if (!isShizukuRunning()) {
                Log.w(TAG, "cannot inject " + keyCode + ": Shizuku is not running");
                return;
            }
            if (!hasPermission()) {
                Log.w(TAG, "cannot inject " + keyCode + ": Shizuku permission not granted");
                return;
            }
            try {
                Method newProcess = Shizuku.class.getDeclaredMethod(
                        "newProcess", String[].class, String[].class, String.class);
                newProcess.setAccessible(true);
                Object result = newProcess.invoke(null,
                        new String[]{"input", "keyevent", String.valueOf(keyCode)},
                        null, null);
                if (result instanceof ShizukuRemoteProcess) {
                    ShizukuRemoteProcess process = (ShizukuRemoteProcess) result;
                    process.waitForTimeout(2, TimeUnit.SECONDS);
                    process.destroy();
                }
                Log.i(TAG, "injected keyevent " + keyCode + " via Shizuku");
            } catch (Throwable t) {
                Log.e(TAG, "inject keyevent " + keyCode + " failed", t);
            }
        });
    }
}
