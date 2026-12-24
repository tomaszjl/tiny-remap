package dev.tjl.tinyremap

enum class KeyAction {
    PASS,
    CONSUME,
    CAPTURE,
    CONSUME_AND_INJECT,
}

data class KeyDecision(
    val action: KeyAction,
    val capturedKeycode: Int? = null,
    val injectKeycode: Int? = null,
) {
    val consume: Boolean get() = action != KeyAction.PASS
}

/**
 * Pure key-filter policy, kept free of Android framework classes for fast JVM unit tests.
 */
object KeyFilterPolicy {
    fun decide(
        config: RemapConfig,
        keyCode: Int,
        isDown: Boolean,
        isRepeat: Boolean,
        foregroundPackage: String?,
        ownPackage: String,
        captureActive: Boolean,
    ): KeyDecision {
        if (!config.enabled) return KeyDecision(KeyAction.PASS)

        if (foregroundPackage == ownPackage) {
            if (captureActive && !Keys.isReservedForCapture(keyCode)) {
                return if (isDown && !isRepeat) {
                    KeyDecision(KeyAction.CAPTURE, capturedKeycode = keyCode)
                } else {
                    KeyDecision(KeyAction.CONSUME)
                }
            }
            return if (keyCode == config.triggerKeycode) {
                KeyDecision(KeyAction.CONSUME)
            } else {
                KeyDecision(KeyAction.PASS)
            }
        }

        if (keyCode != config.triggerKeycode) return KeyDecision(KeyAction.PASS)

        val injectKeycode = config.injectKeyFor(foregroundPackage)
        return if (injectKeycode > 0 && isDown && !isRepeat) {
            KeyDecision(KeyAction.CONSUME_AND_INJECT, injectKeycode = injectKeycode)
        } else {
            KeyDecision(KeyAction.CONSUME)
        }
    }
}
