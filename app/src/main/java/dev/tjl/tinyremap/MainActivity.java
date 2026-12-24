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
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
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

    private Config config;
    private TextView statusText;
    private Button enableButton;
    private Button triggerButton;
    private Button blockButton;
    private Button passButton;
    private TextView infoText;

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
        subtitle.setText("Swallows one remote button everywhere except where you allow it.");
        subtitle.setTextColor(MUTED);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        subtitle.setPadding(0, dp(4), 0, dp(20));
        root.addView(subtitle);

        statusText = new TextView(this);
        statusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        statusText.setPadding(0, 0, 0, dp(16));
        root.addView(statusText);

        enableButton = makeButton("Open Accessibility Settings");
        enableButton.setOnClickListener(v -> openAccessibilitySettings());
        root.addView(enableButton);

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

        passButton = makeButton("");
        passButton.setOnClickListener(v -> {
            config.setMpvNovaPassthrough(!config.hasMpvNovaPassthrough());
            Config.save(this, config);
            refreshUi();
        });
        root.addView(passButton);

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
            if (isServiceEnabled()) {
                triggerButton.requestFocus();
            } else {
                enableButton.requestFocus();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (config == null) {
            config = Config.load(this);
        } else {
            config = Config.load(this);
        }
        refreshUi();
    }

    private void refreshUi() {
        boolean serviceOn = isServiceEnabled();
        if (serviceOn) {
            statusText.setText("Accessibility service: ON");
            statusText.setTextColor(GREEN);
        } else {
            statusText.setText("Accessibility service: OFF — enable it in Accessibility settings");
            statusText.setTextColor(AMBER);
        }

        triggerButton.setText("Trigger button: " + keyName(config.triggerKeycode));
        blockButton.setText("Block globally: " + (config.enabled ? "ON" : "OFF"));
        passButton.setText("Pass through in mpvNova: "
                + (config.hasMpvNovaPassthrough() ? "ON" : "OFF"));

        StringBuilder info = new StringBuilder();
        info.append("Outside the pass-through apps, the trigger button is consumed.\n");
        info.append("Pass-through packages: ");
        if (config.passthroughPackages.isEmpty()) {
            info.append("(none)");
        } else {
            for (int i = 0; i < config.passthroughPackages.size(); i++) {
                if (i > 0) info.append(", ");
                info.append(config.passthroughPackages.get(i));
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

    private void showCaptureDialog() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Press remote button")
                .setMessage("Press the button you want to block.\nPress Back or Cancel to keep the current trigger.")
                .setNegativeButton("Cancel", null)
                .create();
        dialog.setOnKeyListener((d, keyCode, event) -> {
            if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() == 0) {
                if (isReservedKey(keyCode)) {
                    return false;
                }
                config.triggerKeycode = keyCode;
                Config.save(this, config);
                refreshUi();
                dialog.dismiss();
                triggerButton.requestFocus();
                Toast.makeText(this, "Trigger set to " + keyName(keyCode),
                        Toast.LENGTH_SHORT).show();
                return true;
            }
            if (event.getAction() == KeyEvent.ACTION_UP && !isReservedKey(keyCode)) {
                return true;
            }
            return false;
        });
        dialog.show();
    }

    private static boolean isReservedKey(int keyCode) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_UNKNOWN:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_DPAD_UP:
            case KeyEvent.KEYCODE_DPAD_DOWN:
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_HOME:
            case KeyEvent.KEYCODE_POWER:
            case KeyEvent.KEYCODE_VOLUME_UP:
            case KeyEvent.KEYCODE_VOLUME_DOWN:
            case KeyEvent.KEYCODE_VOLUME_MUTE:
            case KeyEvent.KEYCODE_SLEEP:
            case KeyEvent.KEYCODE_WAKEUP:
                return true;
            default:
                return false;
        }
    }

    private static String keyName(int keyCode) {
        String name = KeyEvent.keyCodeToString(keyCode);
        if (name.startsWith("KEYCODE_")) {
            return name;
        }
        return name + " (" + keyCode + ")";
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
