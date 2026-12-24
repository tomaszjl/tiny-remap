package dev.tjl.tinyremap

import org.json.JSONObject

/**
 * Pure remap configuration: the physical trigger key is always consumed, and for listed
 * foreground packages an alternate key is injected via Shizuku.
 */
data class RemapConfig(
    val enabled: Boolean = true,
    val triggerKeycode: Int = Keys.KEYCODE_BUTTON_12,
    val injectKeys: Map<String, Int> = DEFAULT_INJECT_KEYS,
) {
    fun injectKeyFor(packageName: String?): Int =
        if (packageName == null) 0 else injectKeys[packageName] ?: 0

    fun hasMpvNovaInject(): Boolean =
        MPVNOVA_PACKAGES.all { injectKeys.containsKey(it) }

    fun mpvNovaInjectKey(): Int =
        injectKeys[MPVNOVA_PACKAGES.first()] ?: Keys.KEYCODE_F1

    fun withMpvNovaInject(enabled: Boolean): RemapConfig {
        val updated = injectKeys.toMutableMap()
        if (enabled) {
            MPVNOVA_PACKAGES.forEach { pkg -> updated.putIfAbsent(pkg, Keys.KEYCODE_F1) }
        } else {
            MPVNOVA_PACKAGES.forEach { pkg -> updated.remove(pkg) }
        }
        return copy(injectKeys = updated.toMap())
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("enabled", enabled)
        put("trigger_keycode", triggerKeycode)
        put("inject_keys", JSONObject().apply {
            injectKeys.forEach { (pkg, keycode) -> put(pkg, keycode) }
        })
    }

    companion object {
        val MPVNOVA_PACKAGES: List<String> = listOf(
            "app.mpvnova.player",
            "app.mpvnova.player.debug",
        )

        val DEFAULT_INJECT_KEYS: Map<String, Int> =
            MPVNOVA_PACKAGES.associateWith { Keys.KEYCODE_F1 }

        fun fromJson(json: JSONObject): RemapConfig {
            val enabled = json.optBoolean("enabled", true)

            val trigger = json.optInt("trigger_keycode", Keys.KEYCODE_BUTTON_12)
                .takeIf { it > 0 }
                ?: Keys.KEYCODE_BUTTON_12

            val injectJson = json.optJSONObject("inject_keys")
            val injectKeys = if (injectJson == null) {
                DEFAULT_INJECT_KEYS
            } else {
                val parsed = LinkedHashMap<String, Int>()
                val keys = injectJson.keys()
                while (keys.hasNext()) {
                    val pkg = keys.next().trim()
                    val keycode = injectJson.optInt(pkg, 0)
                    if (pkg.isNotEmpty() && keycode > 0) {
                        parsed[pkg] = keycode
                    }
                }
                parsed
            }

            return RemapConfig(
                enabled = enabled,
                triggerKeycode = trigger,
                injectKeys = injectKeys,
            )
        }

        fun fromJsonString(text: String): RemapConfig? =
            try {
                fromJson(JSONObject(text))
            } catch (_: Exception) {
                null
            }
    }
}
