package dev.tjl.tinyremap

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import org.json.JSONObject

/**
 * ADB config entry points:
 *
 * adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
 *     -a dev.tjl.tinyremap.RELOAD_CONFIG
 *
 * adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
 *     -a dev.tjl.tinyremap.SET_CONFIG \
 *     --es config '{"enabled":true,"trigger_keycode":199,
 *       "inject_keys":{"app.mpvnova.player":131}}'
 */
class ConfigReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_RELOAD -> {
                val ok = ConfigStore.importExternal(context)
                Log.i(
                    TAG,
                    "RELOAD_CONFIG $ok from ${ConfigStore.externalConfigFile(context)}",
                )
            }

            ACTION_SET -> {
                val json = intent.getStringExtra(EXTRA_CONFIG)
                if (json == null) {
                    Log.e(TAG, "SET_CONFIG missing '$EXTRA_CONFIG' extra")
                    return
                }
                try {
                    val config = RemapConfig.fromJson(JSONObject(json))
                    ConfigStore.save(context, config)
                    Log.i(TAG, "SET_CONFIG saved: ${config.toJson()}")
                } catch (e: Exception) {
                    Log.e(TAG, "SET_CONFIG invalid JSON", e)
                }
            }
        }
    }

    companion object {
        const val ACTION_RELOAD = "dev.tjl.tinyremap.RELOAD_CONFIG"
        const val ACTION_SET = "dev.tjl.tinyremap.SET_CONFIG"
        const val EXTRA_CONFIG = "config"
        private const val TAG = "TinyRemap"
    }
}
