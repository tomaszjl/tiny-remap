package dev.tjl.tinyremap

import android.content.Context
import android.os.Environment
import java.io.File

/** Persists [RemapConfig] in SharedPreferences and an optional adb-friendly JSON file. */
object ConfigStore {
    const val PREFS_NAME = "tinyremap"
    private const val KEY_JSON = "config_json"

    fun load(context: Context): RemapConfig {
        val json = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_JSON, null)
            ?: return RemapConfig()
        return RemapConfig.fromJsonString(json) ?: RemapConfig()
    }

    fun save(context: Context, config: RemapConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, config.toJson().toString())
            .apply()
    }

    fun externalConfigFile(context: Context): File {
        val dir = context.getExternalFilesDir(null)
            ?: File(
                Environment.getExternalStorageDirectory(),
                "Android/data/${context.packageName}/files",
            )
        return File(dir, "config.json")
    }

    fun importExternal(context: Context): Boolean {
        val file = externalConfigFile(context)
        if (!file.exists()) return false
        return try {
            val text = file.readText(Charsets.UTF_8)
            val config = RemapConfig.fromJsonString(text) ?: return false
            save(context, config)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun exportExternal(context: Context, config: RemapConfig): Boolean =
        try {
            val file = externalConfigFile(context)
            file.parentFile?.mkdirs()
            file.writeText(config.toJson().toString(2), Charsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
}
