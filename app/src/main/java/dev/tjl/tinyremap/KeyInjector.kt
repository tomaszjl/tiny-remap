package dev.tjl.tinyremap

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Injects an alternate key as the shell user through Shizuku.
 *
 * The physical trigger key is always consumed by the accessibility service, so NVIDIA's
 * Netflix hook never sees it. For mpvNova an alternate key is injected to trigger its
 * built-in "Remote button for next chapter" preference.
 */
object KeyInjector {
    private const val TAG = "TinyRemap"
    private const val INJECT_TIMEOUT_SECONDS = 2L

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tinyremap-inject").apply { isDaemon = true }
    }

    fun isShizukuRunning(): Boolean =
        try {
            Shizuku.pingBinder()
        } catch (_: Throwable) {
            false
        }

    fun hasPermission(): Boolean =
        try {
            isShizukuRunning() &&
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }

    fun requestPermission() {
        try {
            Shizuku.requestPermission(0)
        } catch (t: Throwable) {
            Log.e(TAG, "requestPermission failed", t)
        }
    }

    fun injectKey(keyCode: Int) {
        executor.execute { injectKeyBlocking(keyCode) }
    }

    private fun injectKeyBlocking(keyCode: Int) {
        if (!isShizukuRunning()) {
            Log.w(TAG, "cannot inject $keyCode: Shizuku is not running")
            return
        }
        if (!hasPermission()) {
            Log.w(TAG, "cannot inject $keyCode: Shizuku permission not granted")
            return
        }

        try {
            val stringArrayClass = arrayOf("").javaClass
            val newProcess = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                stringArrayClass,
                stringArrayClass,
                String::class.java,
            )
            newProcess.isAccessible = true
            val result = newProcess.invoke(
                null,
                arrayOf("input", "keyevent", keyCode.toString()),
                null,
                null,
            )
            if (result is ShizukuRemoteProcess) {
                result.waitForTimeout(INJECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                result.destroy()
            }
            Log.i(TAG, "injected keyevent $keyCode via Shizuku")
        } catch (t: Throwable) {
            Log.e(TAG, "inject keyevent $keyCode failed", t)
        }
    }
}
