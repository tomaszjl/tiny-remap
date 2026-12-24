package dev.tjl.tinyremap

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemapConfigTest {
    @Test
    fun defaultsMatchShieldSetup() {
        val config = RemapConfig()

        assertTrue(config.enabled)
        assertEquals(Keys.KEYCODE_BUTTON_12, config.triggerKeycode)
        assertEquals(Keys.KEYCODE_F1, config.injectKeyFor("app.mpvnova.player"))
        assertEquals(131, config.injectKeyFor("app.mpvnova.player.debug"))
        assertEquals(0, config.injectKeyFor("com.example.other"))
        assertEquals(0, config.injectKeyFor(null))
        assertTrue(config.hasMpvNovaInject())
        assertEquals(Keys.KEYCODE_F1, config.mpvNovaInjectKey())
    }

    @Test
    fun jsonRoundTripPreservesValues() {
        val original = RemapConfig(
            enabled = false,
            triggerKeycode = 200,
            injectKeys = linkedMapOf(
                "app.mpvnova.player" to 131,
                "com.example.player" to 42,
            ),
        )

        val restored = RemapConfig.fromJson(JSONObject(original.toJson().toString()))

        assertEquals(original, restored)
    }

    @Test
    fun legacyConfigWithoutInjectKeysUsesDefaults() {
        val legacy = JSONObject(
            """{"enabled":false,"trigger_keycode":200,"passthrough_packages":["app.mpvnova.player"]}""",
        )

        val config = RemapConfig.fromJson(legacy)

        assertFalse(config.enabled)
        assertEquals(200, config.triggerKeycode)
        assertEquals(RemapConfig.DEFAULT_INJECT_KEYS, config.injectKeys)
    }

    @Test
    fun emptyInjectKeysDisablesInjection() {
        val config = RemapConfig.fromJson(JSONObject("""{"inject_keys":{}}"""))

        assertTrue(config.injectKeys.isEmpty())
        assertFalse(config.hasMpvNovaInject())
        assertEquals(0, config.injectKeyFor("app.mpvnova.player"))
        assertEquals(Keys.KEYCODE_F1, config.mpvNovaInjectKey())
    }

    @Test
    fun invalidValuesAreFilteredOrDefaulted() {
        val json = JSONObject(
            """
            {
              "trigger_keycode": 0,
              "inject_keys": {
                "app.mpvnova.player": -1,
                "   ": 131,
                "com.example.player": 55,
                "com.example.zero": 0
              }
            }
            """.trimIndent(),
        )

        val config = RemapConfig.fromJson(json)

        assertEquals(Keys.KEYCODE_BUTTON_12, config.triggerKeycode)
        assertEquals(mapOf("com.example.player" to 55), config.injectKeys)
    }

    @Test
    fun togglingMpvNovaPreservesOtherPackages() {
        val start = RemapConfig(
            injectKeys = mapOf(
                "com.example.player" to 42,
                "app.mpvnova.player" to 77,
            ),
        )

        val enabled = start.withMpvNovaInject(true)
        assertEquals(42, enabled.injectKeyFor("com.example.player"))
        assertEquals(77, enabled.injectKeyFor("app.mpvnova.player"))
        assertEquals(Keys.KEYCODE_F1, enabled.injectKeyFor("app.mpvnova.player.debug"))

        val disabled = enabled.withMpvNovaInject(false)
        assertEquals(mapOf("com.example.player" to 42), disabled.injectKeys)
        assertFalse(disabled.hasMpvNovaInject())
    }

    @Test
    fun malformedJsonStringReturnsNull() {
        assertNull(RemapConfig.fromJsonString("not json"))
        assertNotNull(RemapConfig.fromJsonString("{}"))
    }
}
