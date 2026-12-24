package dev.tjl.tinyremap

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.SharedPreferences
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Filters one configured key event globally.
 *
 * The physical trigger key is always consumed. If the foreground app is listed in
 * inject_keys, an alternate key is injected via Shizuku so the app can act on it
 * (mpvNova listens for KEYCODE_F1 to skip to the next chapter). This keeps NVIDIA's
 * Netflix key hook from ever seeing the physical key.
 */
class KeyFilterService : AccessibilityService() {
    @Volatile
    private var config = RemapConfig()

    private var lastPackage: String? = null
    private var prefs: SharedPreferences? = null

    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        config = ConfigStore.load(this)
        Log.i(TAG, "config reloaded: ${config.toJson()}")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = getSharedPreferences(ConfigStore.PREFS_NAME, MODE_PRIVATE)
            .also { it.registerOnSharedPreferenceChangeListener(prefsListener) }
        config = ConfigStore.load(this)

        serviceInfo?.let { info ->
            info.flags = info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
            serviceInfo = info
            Log.i(
                TAG,
                "service info flags=0x${Integer.toHexString(info.flags)} " +
                    "capabilities=0x${Integer.toHexString(info.capabilities)}",
            )
        }
        rememberForegroundPackage()
        Log.i(TAG, "service connected; trigger=${Keys.keyName(config.triggerKeycode)}")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val packageName = event?.packageName ?: return
        lastPackage = packageName.toString()
    }

    override fun onKeyEvent(event: KeyEvent?): Boolean {
        val key = event ?: return false
        val current = config
        if (!current.enabled) return false

        val keyCode = key.keyCode
        val captureActive = CaptureBus.isActive()
        val mayMatter = keyCode == current.triggerKeycode ||
            (captureActive && !Keys.isReservedForCapture(keyCode))
        if (!mayMatter) return false

        val foreground = currentForegroundPackage()
        val decision = KeyFilterPolicy.decide(
            config = current,
            keyCode = keyCode,
            isDown = key.action == KeyEvent.ACTION_DOWN,
            isRepeat = key.repeatCount > 0,
            foregroundPackage = foreground,
            ownPackage = packageName,
            captureActive = captureActive,
        )
        if (!decision.consume) return false

        val summary = "key=${Keys.keyName(keyCode)} action=${key.action} foreground=$foreground"
        when (decision.action) {
            KeyAction.CAPTURE -> {
                val captured = decision.capturedKeycode
                Log.i(TAG, "capture $summary")
                if (captured != null) CaptureBus.postKey(captured)
            }

            KeyAction.CONSUME_AND_INJECT -> {
                val inject = decision.injectKeycode
                Log.i(
                    TAG,
                    "trigger $summary -> consume + inject " +
                        (inject?.let(Keys::keyName) ?: "?"),
                )
                if (inject != null) KeyInjector.injectKey(inject)
            }

            KeyAction.CONSUME -> Log.i(TAG, "trigger $summary -> consume")

            KeyAction.PASS -> return false
        }
        return true
    }

    private fun currentForegroundPackage(): String? {
        try {
            val root: AccessibilityNodeInfo? = rootInActiveWindow
            val packageName = root?.packageName
            if (packageName != null) {
                lastPackage = packageName.toString()
                return lastPackage
            }
        } catch (_: Exception) {
            // Fall back to the last package reported by a window-state event.
        }
        return lastPackage
    }

    private fun rememberForegroundPackage() {
        try {
            val root = rootInActiveWindow
            lastPackage = root?.packageName?.toString() ?: lastPackage
        } catch (_: Exception) {
            // Keep the last known value.
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    override fun onDestroy() {
        prefs?.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onDestroy()
    }

    private companion object {
        const val TAG = "TinyRemap"
    }
}
