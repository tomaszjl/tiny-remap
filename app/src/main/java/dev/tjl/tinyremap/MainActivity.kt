package dev.tjl.tinyremap

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.accessibility.AccessibilityManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Tiny D-pad friendly configuration screen. */
class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private var config = RemapConfig()
    private var resumed = false

    private lateinit var statusText: TextView
    private lateinit var enableButton: Button
    private lateinit var shizukuButton: Button
    private lateinit var triggerButton: Button
    private lateinit var blockButton: Button
    private lateinit var injectButton: Button
    private lateinit var infoText: TextView

    private val refreshShizukuLater = Runnable {
        if (resumed) refreshUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = ConfigStore.load(this)

        val scrollView = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(BG)
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(48), dp(36), dp(48), dp(36))
        }
        scrollView.addView(
            root,
            android.widget.FrameLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        root.addView(TextView(this).apply {
            text = getString(R.string.ui_title)
            setTextColor(TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 34f)
            typeface = Typeface.DEFAULT_BOLD
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.ui_subtitle)
            setTextColor(MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, dp(4), 0, dp(20))
        })

        statusText = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setLineSpacing(0f, 1.1f)
            setPadding(0, 0, 0, dp(16))
        }
        root.addView(statusText)

        enableButton = makeButton(getString(R.string.action_open_accessibility_settings)).apply {
            setOnClickListener { openAccessibilitySettings() }
        }
        root.addView(enableButton)

        shizukuButton = makeButton("").apply {
            setOnClickListener { shizukuButtonClicked() }
        }
        root.addView(shizukuButton)

        triggerButton = makeButton("").apply {
            setOnClickListener { showCaptureDialog() }
        }
        root.addView(triggerButton)

        blockButton = makeButton("").apply {
            setOnClickListener {
                config = config.copy(enabled = !config.enabled)
                ConfigStore.save(this@MainActivity, config)
                refreshUi()
            }
        }
        root.addView(blockButton)

        injectButton = makeButton("").apply {
            setOnClickListener {
                config = config.withMpvNovaInject(!config.hasMpvNovaInject())
                ConfigStore.save(this@MainActivity, config)
                refreshUi()
            }
        }
        root.addView(injectButton)

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
        }
        val exportButton = makeButton(getString(R.string.action_export_json)).apply {
            setOnClickListener {
                val ok = ConfigStore.exportExternal(this@MainActivity, config)
                Toast.makeText(
                    this@MainActivity,
                    if (ok) {
                        getString(
                            R.string.toast_config_saved,
                            ConfigStore.externalConfigFile(this@MainActivity).absolutePath,
                        )
                    } else {
                        getString(R.string.toast_config_write_failed)
                    },
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
        val importButton = makeButton(getString(R.string.action_import_json)).apply {
            setOnClickListener {
                val ok = ConfigStore.importExternal(this@MainActivity)
                if (ok) {
                    config = ConfigStore.load(this@MainActivity)
                    refreshUi()
                }
                Toast.makeText(
                    this@MainActivity,
                    if (ok) {
                        getString(R.string.toast_config_imported)
                    } else {
                        getString(R.string.toast_config_not_found)
                    },
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
        val half = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, dp(12), dp(14))
        }
        row.addView(exportButton, half)
        val half2 = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            setMargins(0, 0, 0, dp(14))
        }
        row.addView(importButton, half2)
        root.addView(row)

        infoText = TextView(this).apply {
            setTextColor(MUTED)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setLineSpacing(0f, 1.15f)
            setPadding(0, dp(10), 0, 0)
        }
        root.addView(infoText)

        setContentView(scrollView)
        refreshUi()

        root.post {
            when {
                !isServiceEnabled() -> enableButton.requestFocus()
                !KeyInjector.hasPermission() -> shizukuButton.requestFocus()
                else -> triggerButton.requestFocus()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        config = ConfigStore.load(this)
        refreshUi()
        // Shizuku binder delivery can finish shortly after process start.
        handler.removeCallbacks(refreshShizukuLater)
        handler.postDelayed(refreshShizukuLater, 1200)
    }

    override fun onPause() {
        resumed = false
        handler.removeCallbacks(refreshShizukuLater)
        super.onPause()
    }

    private fun refreshUi() {
        val serviceOn = isServiceEnabled()
        val shizukuRunning = KeyInjector.isShizukuRunning()
        val shizukuPermission = KeyInjector.hasPermission()
        val shizukuState = when {
            !shizukuRunning -> getString(R.string.shizuku_not_running)
            !shizukuPermission -> getString(R.string.shizuku_permission_needed)
            else -> getString(R.string.shizuku_permission_granted)
        }

        statusText.text = getString(
            R.string.status_line,
            getString(if (serviceOn) R.string.state_on else R.string.state_off),
            shizukuState,
        )
        statusText.setTextColor(if (serviceOn && shizukuPermission) GREEN else AMBER)

        shizukuButton.text = when {
            !shizukuRunning -> getString(R.string.action_shizuku_open)
            !shizukuPermission -> getString(R.string.action_shizuku_grant)
            else -> getString(R.string.action_shizuku_connected)
        }

        triggerButton.text = getString(
            R.string.label_trigger_button,
            Keys.keyName(config.triggerKeycode),
        )
        blockButton.text = getString(
            R.string.label_block_globally,
            getString(if (config.enabled) R.string.state_on else R.string.state_off),
        )
        val mpvKey = config.mpvNovaInjectKey()
        injectButton.text = if (config.hasMpvNovaInject()) {
            getString(R.string.label_mpvnova_next_chapter_on, Keys.keyName(mpvKey))
        } else {
            getString(R.string.label_mpvnova_next_chapter_off)
        }

        val info = buildString {
            appendLine("Outside mpvNova the trigger button is always consumed.")
            append("In mpvNova it is also consumed; then ")
            append(Keys.keyName(mpvKey))
            appendLine(" is injected via Shizuku so mpvNova's \"Remote button for next chapter\" runs.")
            append("Set mpvNova's Remote button for next chapter to ")
            append(Keys.keyName(mpvKey)).appendLine(".")
            appendLine()
            appendLine("Injected-key packages:")
            if (config.injectKeys.isEmpty()) {
                appendLine("  (none)")
            } else {
                config.injectKeys.forEach { (pkg, keycode) ->
                    append("  ").append(pkg).append(" -> ")
                        .appendLine(Keys.keyName(keycode))
                }
            }
            appendLine()
            appendLine("Config file: ${ConfigStore.externalConfigFile(this@MainActivity).absolutePath}")
            append("ADB reload: am broadcast -a dev.tjl.tinyremap.RELOAD_CONFIG -n dev.tjl.tinyremap/.ConfigReceiver")
        }
        infoText.text = info
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (_: Exception) {
            Toast.makeText(
                this,
                getString(R.string.toast_accessibility_settings_failed),
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    private fun shizukuButtonClicked() {
        when {
            !KeyInjector.isShizukuRunning() -> {
                try {
                    startActivity(
                        Intent().apply {
                            component = ComponentName(
                                "moe.shizuku.privileged.api",
                                "moe.shizuku.manager.MainActivity",
                            )
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                } catch (_: Exception) {
                    Toast.makeText(
                        this,
                        getString(R.string.toast_shizuku_missing),
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }

            !KeyInjector.hasPermission() -> {
                KeyInjector.requestPermission()
                Toast.makeText(
                    this,
                    getString(R.string.toast_shizuku_allow_prompt),
                    Toast.LENGTH_LONG,
                ).show()
                handler.postDelayed(refreshShizukuLater, 1500)
            }

            else -> Toast.makeText(
                this,
                getString(R.string.toast_shizuku_connected),
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    private fun showCaptureDialog() {
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.capture_title)
            .setMessage(R.string.capture_message)
            .setNegativeButton(R.string.action_cancel, null)
            .create()

        val listener = CaptureBus.Listener { keyCode ->
            applyCapturedKey(keyCode, dialog)
        }
        CaptureBus.setListener(listener)
        dialog.setOnDismissListener { CaptureBus.clearListener(listener) }
        dialog.setOnKeyListener { _, keyCode, event ->
            // Backup path for events that skip the accessibility filter (e.g. adb input).
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                if (Keys.isReservedForCapture(keyCode)) {
                    false
                } else {
                    applyCapturedKey(keyCode, dialog)
                    true
                }
            } else {
                event.action == KeyEvent.ACTION_UP && !Keys.isReservedForCapture(keyCode)
            }
        }
        dialog.show()
    }

    private fun applyCapturedKey(keyCode: Int, dialog: AlertDialog) {
        if (dialog.isShowing) {
            dialog.dismiss()
        }
        if (keyCode == config.triggerKeycode) {
            triggerButton.requestFocus()
            return
        }
        config = config.copy(triggerKeycode = keyCode)
        ConfigStore.save(this, config)
        refreshUi()
        triggerButton.requestFocus()
        Toast.makeText(
            this,
            getString(R.string.toast_trigger_set, Keys.keyName(keyCode)),
            Toast.LENGTH_SHORT,
        ).show()
    }

    private fun isServiceEnabled(): Boolean {
        val component = ComponentName(this, KeyFilterService::class.java)
        val full = component.flattenToString()
        val shortName = component.flattenToShortString()
        val enabled = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
        )
        if (enabled != null) {
            for (entry in enabled.split(':')) {
                val trimmed = entry.trim()
                if (trimmed.equals(full, ignoreCase = true) ||
                    trimmed.equals(shortName, ignoreCase = true)
                ) {
                    return true
                }
            }
        }
        try {
            val manager = getSystemService(ACCESSIBILITY_SERVICE) as? AccessibilityManager
            val services: List<AccessibilityServiceInfo> =
                manager?.getEnabledAccessibilityServiceList(
                    AccessibilityServiceInfo.FEEDBACK_ALL_MASK,
                ) ?: emptyList()
            if (services.any { it.id?.startsWith("$packageName/") == true }) {
                return true
            }
        } catch (_: Exception) {
            // Fall through to false.
        }
        return false
    }

    private fun makeButton(text: String): Button = Button(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
        isAllCaps = false
        gravity = Gravity.CENTER_VERTICAL
        setPadding(dp(24), 0, dp(24), 0)
        isFocusable = true
        isFocusableInTouchMode = true
        stateListAnimator = null

        val states = arrayOf(
            intArrayOf(android.R.attr.state_focused),
            intArrayOf(android.R.attr.state_pressed),
            intArrayOf(),
        )
        setTextColor(
            ColorStateList(
                states,
                intArrayOf(0xFF042F2E.toInt(), 0xFF042F2E.toInt(), TEXT),
            ),
        )

        background = StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), rounded(PANEL_FOCUSED))
            addState(intArrayOf(android.R.attr.state_pressed), rounded(0xFF5EEAD4.toInt()))
            addState(intArrayOf(), rounded(PANEL))
        }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(64),
        ).apply {
            setMargins(0, 0, 0, dp(14))
        }
    }

    private fun rounded(color: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(12).toFloat()
    }

    private fun dp(value: Int): Int =
        Math.round(value * resources.displayMetrics.density)

    private companion object {
        const val BG = 0xFF0B1220.toInt()
        const val PANEL = 0xFF162033.toInt()
        const val PANEL_FOCUSED = 0xFF2DD4BF.toInt()
        const val TEXT = 0xFFF8FAFC.toInt()
        const val MUTED = 0xFF94A3B8.toInt()
        const val GREEN = 0xFF34D399.toInt()
        const val AMBER = 0xFFFBBF24.toInt()
    }
}
