package dev.tjl.tinyremap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyFilterPolicyTest {
    private val ownPackage = "dev.tjl.tinyremap"

    private fun decide(
        config: RemapConfig = RemapConfig(),
        keyCode: Int = Keys.KEYCODE_BUTTON_12,
        isDown: Boolean = true,
        isRepeat: Boolean = false,
        foregroundPackage: String? = "com.example.launcher",
        captureActive: Boolean = false,
    ): KeyDecision = KeyFilterPolicy.decide(
        config = config,
        keyCode = keyCode,
        isDown = isDown,
        isRepeat = isRepeat,
        foregroundPackage = foregroundPackage,
        ownPackage = ownPackage,
        captureActive = captureActive,
    )

    @Test
    fun disabledConfigPassesEverything() {
        val config = RemapConfig(enabled = false)

        assertEquals(KeyAction.PASS, decide(config = config).action)
        assertEquals(
            KeyAction.PASS,
            decide(config = config, foregroundPackage = "app.mpvnova.player").action,
        )
        assertEquals(
            KeyAction.PASS,
            decide(config = config, foregroundPackage = ownPackage).action,
        )
    }

    @Test
    fun nonTriggerKeyPassesEverywhere() {
        assertEquals(KeyAction.PASS, decide(keyCode = 20).action)
        assertEquals(KeyAction.PASS, decide(keyCode = 20, foregroundPackage = ownPackage).action)
        assertEquals(
            KeyAction.PASS,
            decide(keyCode = 20, foregroundPackage = "app.mpvnova.player", captureActive = true).action,
        )
    }

    @Test
    fun triggerOutsideInjectPackagesIsConsumedWithoutInjection() {
        val decision = decide(foregroundPackage = "com.example.launcher")

        assertEquals(KeyAction.CONSUME, decision.action)
        assertTrue(decision.consume)
        assertNull(decision.injectKeycode)
        assertNull(decision.capturedKeycode)
    }

    @Test
    fun triggerInMpvNovaInjectsOnlyOnInitialKeyDown() {
        val down = decide(foregroundPackage = "app.mpvnova.player")
        assertEquals(KeyAction.CONSUME_AND_INJECT, down.action)
        assertEquals(Keys.KEYCODE_F1, down.injectKeycode)

        val repeat = decide(
            foregroundPackage = "app.mpvnova.player",
            isRepeat = true,
        )
        assertEquals(KeyAction.CONSUME, repeat.action)
        assertNull(repeat.injectKeycode)

        val up = decide(
            foregroundPackage = "app.mpvnova.player",
            isDown = false,
        )
        assertEquals(KeyAction.CONSUME, up.action)
        assertNull(up.injectKeycode)
    }

    @Test
    fun customInjectPackageUsesConfiguredKey() {
        val config = RemapConfig(injectKeys = mapOf("com.example.player" to 42))

        val decision = decide(config = config, foregroundPackage = "com.example.player")

        assertEquals(KeyAction.CONSUME_AND_INJECT, decision.action)
        assertEquals(42, decision.injectKeycode)
    }

    @Test
    fun ownAppTriggerIsConsumedAndNeverInjected() {
        val decision = decide(foregroundPackage = ownPackage)

        assertEquals(KeyAction.CONSUME, decision.action)
        assertNull(decision.injectKeycode)
    }

    @Test
    fun captureModeCapturesNonReservedKeyOnInitialDown() {
        val captured = decide(
            keyCode = Keys.KEYCODE_BUTTON_12,
            foregroundPackage = ownPackage,
            captureActive = true,
        )
        assertEquals(KeyAction.CAPTURE, captured.action)
        assertEquals(Keys.KEYCODE_BUTTON_12, captured.capturedKeycode)
        assertNull(captured.injectKeycode)

        val repeat = decide(
            foregroundPackage = ownPackage,
            captureActive = true,
            isRepeat = true,
        )
        assertEquals(KeyAction.CONSUME, repeat.action)
        assertNull(repeat.capturedKeycode)

        val up = decide(
            foregroundPackage = ownPackage,
            captureActive = true,
            isDown = false,
        )
        assertEquals(KeyAction.CONSUME, up.action)
        assertNull(up.capturedKeycode)
    }

    @Test
    fun captureModeLetsReservedNavigationKeysPass() {
        for (reserved in listOf(3, 4, 19, 20, 21, 22, 23, 24, 25, 26, 66, 82, 160, 164, 223, 224)) {
            val decision = decide(
                keyCode = reserved,
                foregroundPackage = ownPackage,
                captureActive = true,
            )
            assertEquals("key $reserved should pass", KeyAction.PASS, decision.action)
            assertFalse(decision.consume)
        }
    }

    @Test
    fun captureModeOutsideOwnAppDoesNotCapture() {
        val decision = decide(
            keyCode = 300,
            foregroundPackage = "com.example.launcher",
            captureActive = true,
        )
        assertEquals(KeyAction.PASS, decision.action)
    }
}
