package dev.tjl.tinyremap;

import android.os.Handler;
import android.os.Looper;

/** Lets the accessibility service hand a captured trigger key to the Activity in-process. */
final class CaptureBus {
    interface Listener {
        void onKeyCaptured(int keyCode);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Listener listener;

    private CaptureBus() {
    }

    static void setListener(Listener newListener) {
        listener = newListener;
    }

    static void clearListener(Listener oldListener) {
        if (listener == oldListener) {
            listener = null;
        }
    }

    static boolean isActive() {
        return listener != null;
    }

    static void postKey(int keyCode) {
        final Listener current = listener;
        if (current == null) {
            return;
        }
        MAIN.post(() -> {
            if (listener == current) {
                current.onKeyCaptured(keyCode);
            }
        });
    }
}
