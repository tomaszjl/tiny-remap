package dev.tjl.tinyremap

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeysTest {
    @Test
    fun navigationAndSystemKeysAreReservedForCapture() {
        val reserved = listOf(3, 4, 19, 20, 21, 22, 23, 24, 25, 26, 66, 82, 160, 164, 223, 224)

        for (key in reserved) {
            assertTrue("key $key should be reserved", Keys.isReservedForCapture(key))
        }
    }

    @Test
    fun remoteAndGamepadKeysCanBeCaptured() {
        assertFalse(Keys.isReservedForCapture(Keys.KEYCODE_BUTTON_12))
        assertFalse(Keys.isReservedForCapture(Keys.KEYCODE_F1))
        assertFalse(Keys.isReservedForCapture(300))
    }
}
