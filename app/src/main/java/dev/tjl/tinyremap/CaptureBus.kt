package dev.tjl.tinyremap

import android.os.Handler
import android.os.Looper

/** Hands a captured key from the accessibility service to the configuration Activity. */
object CaptureBus {
    fun interface Listener {
        fun onKeyCaptured(keyCode: Int)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var listener: Listener? = null

    fun setListener(newListener: Listener) {
        listener = newListener
    }

    fun clearListener(oldListener: Listener) {
        if (listener === oldListener) {
            listener = null
        }
    }

    fun isActive(): Boolean = listener != null

    fun postKey(keyCode: Int) {
        val current = listener ?: return
        mainHandler.post {
            if (listener === current) {
                current.onKeyCaptured(keyCode)
            }
        }
    }
}
