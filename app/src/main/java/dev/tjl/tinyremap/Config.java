package dev.tjl.tinyremap;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Environment;
import android.view.KeyEvent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Tiny JSON-backed config stored in SharedPreferences. */
public final class Config {
    public static final String PREFS_NAME = "tinyremap";
    private static final String KEY_JSON = "config_json";

    public static final int DEFAULT_TRIGGER = KeyEvent.KEYCODE_BUTTON_12; // Shield remote Netflix key
    public static final List<String> DEFAULT_PASSTHROUGH =
            Arrays.asList("app.mpvnova.player", "app.mpvnova.player.debug");

    public boolean enabled = true;
    public int triggerKeycode = DEFAULT_TRIGGER;
    public List<String> passthroughPackages = new ArrayList<>(DEFAULT_PASSTHROUGH);

    public static Config load(Context context) {
        SharedPreferences sp = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String json = sp.getString(KEY_JSON, null);
        if (json == null) {
            return new Config();
        }
        try {
            return fromJson(new JSONObject(json));
        } catch (Exception e) {
            return new Config();
        }
    }

    public static void save(Context context, Config config) {
        SharedPreferences.Editor editor =
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit();
        editor.putString(KEY_JSON, config.toJson().toString());
        editor.apply();
    }

    public JSONObject toJson() {
        JSONObject object = new JSONObject();
        try {
            object.put("enabled", enabled);
            object.put("trigger_keycode", triggerKeycode);
            object.put("passthrough_packages", new JSONArray(passthroughPackages));
        } catch (Exception ignored) {
        }
        return object;
    }

    public static Config fromJson(JSONObject object) throws Exception {
        Config config = new Config();
        if (object.has("enabled")) {
            config.enabled = object.optBoolean("enabled", true);
        }
        if (object.has("trigger_keycode")) {
            int keycode = object.optInt("trigger_keycode", DEFAULT_TRIGGER);
            if (keycode > 0) {
                config.triggerKeycode = keycode;
            }
        }
        if (object.has("passthrough_packages")) {
            JSONArray array = object.optJSONArray("passthrough_packages");
            if (array != null) {
                List<String> packages = new ArrayList<>();
                for (int i = 0; i < array.length(); i++) {
                    String packageName = array.optString(i, "").trim();
                    if (!packageName.isEmpty() && !packages.contains(packageName)) {
                        packages.add(packageName);
                    }
                }
                config.passthroughPackages = packages;
            }
        }
        return config;
    }

    public boolean isPassthrough(String packageName) {
        return packageName != null && passthroughPackages.contains(packageName);
    }

    public boolean hasMpvNovaPassthrough() {
        return passthroughPackages.containsAll(DEFAULT_PASSTHROUGH);
    }

    public void setMpvNovaPassthrough(boolean enabled) {
        if (enabled) {
            for (String packageName : DEFAULT_PASSTHROUGH) {
                if (!passthroughPackages.contains(packageName)) {
                    passthroughPackages.add(packageName);
                }
            }
        } else {
            passthroughPackages.removeAll(DEFAULT_PASSTHROUGH);
        }
    }

    public static File externalConfigFile(Context context) {
        File dir = context.getExternalFilesDir(null);
        if (dir == null) {
            dir = new File(Environment.getExternalStorageDirectory(),
                    "Android/data/" + context.getPackageName() + "/files");
        }
        return new File(dir, "config.json");
    }

    public static boolean importExternal(Context context) {
        File file = externalConfigFile(context);
        if (!file.exists()) {
            return false;
        }
        try {
            Config config = fromJson(new JSONObject(readText(file)));
            save(context, config);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    public static boolean exportExternal(Context context, Config config) {
        File file = externalConfigFile(context);
        try {
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
            writeText(file, config.toJson().toString(2));
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static String readText(File file) throws Exception {
        try (FileInputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private static void writeText(File file, String text) throws Exception {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(text.getBytes(StandardCharsets.UTF_8));
        }
    }
}
