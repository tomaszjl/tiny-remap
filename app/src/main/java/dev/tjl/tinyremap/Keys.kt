package dev.tjl.tinyremap

import android.view.KeyEvent

/** Key constants and display helpers shared by the service and configuration UI. */
object Keys {
    const val KEYCODE_BUTTON_12 = 199 // Shield TV 2019 remote Netflix button
    const val KEYCODE_F1 = 131

    // Numeric literals keep the reserved-key check pure and unit-test friendly.
    private val reservedForCapture = setOf(
        0, // KEYCODE_UNKNOWN
        3, // KEYCODE_HOME
        4, // KEYCODE_BACK
        19, // KEYCODE_DPAD_UP
        20, // KEYCODE_DPAD_DOWN
        21, // KEYCODE_DPAD_LEFT
        22, // KEYCODE_DPAD_RIGHT
        23, // KEYCODE_DPAD_CENTER
        24, // KEYCODE_VOLUME_UP
        25, // KEYCODE_VOLUME_DOWN
        26, // KEYCODE_POWER
        66, // KEYCODE_ENTER
        82, // KEYCODE_MENU
        160, // KEYCODE_NUMPAD_ENTER
        164, // KEYCODE_VOLUME_MUTE
        223, // KEYCODE_SLEEP
        224, // KEYCODE_WAKEUP
    )

    fun isReservedForCapture(keyCode: Int): Boolean = keyCode in reservedForCapture

    fun keyName(keyCode: Int): String {
        val name = KeyEvent.keyCodeToString(keyCode)
        return if (name.startsWith("KEYCODE_")) name else "$name ($keyCode)"
    }
}
