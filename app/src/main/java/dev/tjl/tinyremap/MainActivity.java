package dev.tjl.tinyremap;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Collections;
import java.util.List;

/** Tiny D-pad friendly configuration screen. */
public class MainActivity extends Activity {
    private static final int BG = 0xFF0B1220;
    private static final int PANEL = 0xFF162033;
    private static final int PANEL_FOCUSED = 0xFF2DD4BF;
    private static final int TEXT = 0xFFF8FAFC;
    private static final int MUTED = 0xFF94A3B8;
    private static final int GREEN = 0xFF34D399;
    private static final int AMBER = 0xFFFBBF24;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private Config config;
    private TextView statusText;
    private Button enableButton;
    private Button shizukuButton;
    private Button triggerButton;
    private Button blockButton;
    private Button injectButton;
    private TextView infoText;
    private boolean resumed;

    private final Runnable refreshShizukuLater = new Runnable() {
        @Override
        public void run() {
            if (resumed) {
                refreshUi();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = Config.load(this);

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setBackgroundColor(BG);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(48);
        root.setPadding(pad, dp(36), pad, dp(36));
        scrollView.addView(root, new ScrollView.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView title = new TextView(this);
        title.setText("Tiny Remap");
        title.setTextColor(TEXT);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("Swallows one remote button globally, and forwards an alternate key to mpvNova.");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        subtitle.setPadding(0, dp(4), 0, dp(20));
        root.addView(subtitle);

        statusText = new TextView(this);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        statusText.setLineSpacing(0, 1.1f);
        statusText.setPadding(0, 0, 0, dp(16));
        root.addView(statusText);

        enableButton = makeButton("Open Accessibility Settings");
        enableButton.setOnClickListener(v -> openAccessibilitySettings());
        root.addView(enableButton);

        shizukuButton = makeButton("");
        shizukuButton.setOnClickListener(v -> shizukuButtonClicked());
        root.addView(shizukuButton);

        triggerButton = makeButton("");
        triggerButton.setOnClickListener(v -> showCaptureDialog());
        root.addView(triggerButton);

        blockButton = makeButton("");
        blockButton.setOnClickListener(v -> {
            config.enabled = !config.enabled;
            Config.save(this, config);
            refreshUi();
        });
        root.addView(blockButton);

        injectButton = makeButton("");
        injectButton.setOnClickListener(v -> {
            config.setMpvNovaInject(!config.hasMpvNovaInject());
            Config.save(this, config);
            refreshUi();
        });
        root.addView(injectButton);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        Button exportButton = makeButton("Export JSON");
        exportButton.setOnClickListener(v -> {
            boolean ok = Config.exportExternal(this, config);
            Toast.makeText(this, ok
                    ? "Saved to " + Config.externalConfigFile(this).getAbsolutePath()
                    : "Could not write config", Toast.LENGTH_LONG).show();
        });
        Button importButton = makeButton("Import JSON");
        importButton.setOnClickListener(v -> {
            boolean ok = Config.importExternal(this);
            if (ok) {
                config = Config.load(this);
                refreshUi();
            }
            Toast.makeText(this, ok ? "Config imported" : "No config.json found",
                    Toast.LENGTH_SHORT).show();
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half.setMargins(0, 0, dp(12), dp(14));
        row.addView(exportButton, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        half2.setMargins(0, 0, 0, dp(14));
        row.addView(importButton, half2);
        root.addView(row);

        infoText = new TextView(this);
        infoText.setTextColor(MUTED);
        infoText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        infoText.setLineSpacing(0, 1.15f);
        infoText.setPadding(0, dp(10), 0, 0);
        root.addView(infoText);

        setContentView(scrollView);
        refreshUi();

        root.post(() -> {
            if (!isServiceEnabled()) {
                enableButton.requestFocus();
            } else if (!KeyInjector.hasPermission()) {
                shizukuButton.requestFocus();
            } else {
                triggerButton.requestFocus();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        config = Config.load(this);
        refreshUi();
        // Shizuku binder delivery can finish shortly after process start.
        handler.removeCallbacks(refreshShizukuLater);
        handler.postDelayed(refreshShizukuLater, 1200);
    }

    @Override
    protected void onPause() {
        resumed = false;
        handler.removeCallbacks(refreshShizukuLater);
        super.onPause();
    }

    private void refreshUi() {
        boolean serviceOn = isServiceEnabled();
        boolean shizukuRunning = KeyInjector.isShizukuRunning();
        boolean shizukuPermission = KeyInjector.hasPermission();
        String shizukuState;
        if (!shizukuRunning) {
            shizukuState = "not running";
        } else if (!shizukuPermission) {
            shizukuState = "running · permission needed";
        } else {
            shizukuState = "running · permission granted";
        }

        statusText.setText("Accessibility service: " + (serviceOn ? "ON" : "OFF")
                + "\nShizuku: " + shizukuState);
        boolean ready = serviceOn && shizukuPermission;
        statusText.setTextColor(ready ? GREEN : AMBER);

        if (!shizukuRunning) {
            shizukuButton.setText("Shizuku not running — open Shizuku");
        } else if (!shizukuPermission) {
            shizukuButton.setText("Grant Shizuku permission");
        } else {
            shizukuButton.setText("Shizuku connected");
        }

        triggerButton.setText("Trigger button: " + Keys.keyName(config.triggerKeycode));
        blockButton.setText("Block globally: " + (config.enabled ? "ON" : "OFF"));
        int mpvKey = config.mpvNovaInjectKey();
        injectButton.setText("mpvNova next chapter: "
                + (config.hasMpvNovaInject()
                ? "ON (inject " + Keys.keyName(mpvKey) + ")"
                : "OFF"));

        StringBuilder info = new StringBuilder();
        info.append("Outside mpvNova the trigger button is always consumed.\n");
        info.append("In mpvNova it is also consumed; then ");
        info.append(Keys.keyName(mpvKey));
        info.append(" is injected via Shizuku so mpvNova's \"Remote button for next chapter\" runs.\n");
        info.append("Set mpvNova's Remote button for next chapter to ");
        info.append(Keys.keyName(mpvKey)).append(".\n");
        info.append("\nInjected-key packages:\n");
        if (config.injectKeys.isEmpty()) {
            info.append("  (none)");
        } else {
            boolean first = true;
            for (java.util.Map.Entry<String, Integer> entry : config.injectKeys.entrySet()) {
                if (!first) {
                    info.append('\n');
                }
                first = false;
                info.append("  ").append(entry.getKey()).append(" -> ")
                        .append(Keys.keyName(entry.getValue()));
            }
        }
        info.append("\n\nConfig file: ").append(Config.externalConfigFile(this).getAbsolutePath());
        info.append("\nADB reload: am broadcast -a dev.tjl.tinyremap.RELOAD_CONFIG -n dev.tjl.tinyremap/.ConfigReceiver");
        infoText.setText(info.toString());
    }

    private void openAccessibilitySettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Could not open Accessibility settings", Toast.LENGTH_LONG).show();
        }
    }

    private void shizukuButtonClicked() {
        if (!KeyInjector.isShizukuRunning()) {
            try {
                Intent intent = new Intent();
                intent.setComponent(new ComponentName("moe.shizuku.privileged.api",
                        "moe.shizuku.manager.MainActivity"));
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(intent);
            } catch (Exception e) {
                Toast.makeText(this,
                        "Shizuku is not installed or could not be opened", Toast.LENGTH_LONG).show();
            }
        } else if (!KeyInjector.hasPermission()) {
            KeyInjector.requestPermission();
            Toast.makeText(this, "Allow Shizuku access in the prompt", Toast.LENGTH_LONG).show();
            handler.postDelayed(refreshShizukuLater, 1500);
        } else {
            Toast.makeText(this, "Shizuku is running and permission is granted.",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void showCaptureDialog() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Press remote button")
                .setMessage("Press the button you want to block.\nPress Back or Cancel to keep the current trigger.")
                .setNegativeButton("Cancel", null)
                .create();
        CaptureBus.Listener listener = keyCode -> {
            applyCapturedKey(keyCode, dialog);
        };
        CaptureBus.setListener(listener);
        dialog.setOnDismissListener(d -> CaptureBus.clearListener(listener));
        dialog.setOnKeyListener((d, keyCode, event) -> {
            // Backup path for events that skip the accessibility filter (e.g. adb input).
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (Keys.isReservedForCapture(keyCode)) {
                    return false;
                }
                applyCapturedKey(keyCode, dialog);
                return true;
            }
            if (event.getAction() == KeyEvent.ACTION_UP && !Keys.isReservedForCapture(keyCode)) {
                return true;
            }
            return false;
        });
        dialog.show();
    }

    private void applyCapturedKey(int keyCode, AlertDialog dialog) {
        if (dialog.isShowing()) {
            dialog.dismiss();
        }
        if (keyCode == config.triggerKeycode) {
            triggerButton.requestFocus();
            return;
        }
        config.triggerKeycode = keyCode;
        Config.save(this, config);
        refreshUi();
        triggerButton.requestFocus();
        Toast.makeText(this, "Trigger set to " + Keys.keyName(keyCode),
                Toast.LENGTH_SHORT).show();
    }

    private boolean isServiceEnabled() {
        ComponentName component = new ComponentName(this, KeyFilterService.class);
        String full = component.flattenToString();
        String shortName = component.flattenToShortString();
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled != null) {
            for (String entry : enabled.split(":")) {
                String trimmed = entry.trim();
                if (trimmed.equalsIgnoreCase(full) || trimmed.equalsIgnoreCase(shortName)) {
                    return true;
                }
            }
        }
        try {
            AccessibilityManager manager =
                    (AccessibilityManager) getSystemService(ACCESSIBILITY_SERVICE);
            if (manager != null) {
                List<AccessibilityServiceInfo> services = manager
                        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
                if (services == null) {
                    services = Collections.emptyList();
                }
                for (AccessibilityServiceInfo info : services) {
                    String id = info.getId();
                    if (id != null && id.startsWith(getPackageName() + "/")) {
                        return true;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return false;
    }

    private Button makeButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        button.setAllCaps(false);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(24), 0, dp(24), 0);
        button.setFocusable(true);
        button.setFocusableInTouchMode(true);
        button.setStateListAnimator(null);

        int[][] states = new int[][]{
                new int[]{android.R.attr.state_focused},
                new int[]{android.R.attr.state_pressed},
                new int[]{}
        };
        button.setTextColor(new ColorStateList(states, new int[]{
                0xFF042F2E, 0xFF042F2E, TEXT
        }));

        StateListDrawable background = new StateListDrawable();
        background.addState(new int[]{android.R.attr.state_focused},
                rounded(PANEL_FOCUSED));
        background.addState(new int[]{android.R.attr.state_pressed},
                rounded(0xFF5EEAD4));
        background.addState(new int[]{}, rounded(PANEL));
        button.setBackground(background);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64));
        params.setMargins(0, 0, 0, dp(14));
        button.setLayoutParams(params);
        return button;
    }

    private GradientDrawable rounded(int color) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(12));
        return drawable;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
