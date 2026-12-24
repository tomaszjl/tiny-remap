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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tiny JSON-backed config stored in SharedPreferences. */
public final class Config {
    public static final String PREFS_NAME = "tinyremap";
    private static final String KEY_JSON = "config_json";

    public static final int DEFAULT_TRIGGER = KeyEvent.KEYCODE_BUTTON_12; // Shield remote Netflix key
    public static final int DEFAULT_INJECT = KeyEvent.KEYCODE_F1;
    public static final List<String> MPVNOVA_PACKAGES =
            Arrays.asList("app.mpvnova.player", "app.mpvnova.player.debug");

    public boolean enabled = true;
    public int triggerKeycode = DEFAULT_TRIGGER;

    /**
     * For these foreground packages, the physical trigger is consumed and this alternate
     * key is injected via Shizuku. Default: mpvNova release/debug => KEYCODE_F1, matching
     * mpvNova's "Remote button for next chapter" preference.
     */
    public Map<String, Integer> injectKeys = defaultInjectKeys();

    private static Map<String, Integer> defaultInjectKeys() {
        Map<String, Integer> map = new LinkedHashMap<>();
        for (String pkg : MPVNOVA_PACKAGES) {
            map.put(pkg, DEFAULT_INJECT);
        }
        return map;
    }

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
            JSONObject inject = new JSONObject();
            for (Map.Entry<String, Integer> entry : injectKeys.entrySet()) {
                inject.put(entry.getKey(), entry.getValue());
            }
            object.put("inject_keys", inject);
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
        if (object.has("inject_keys")) {
            JSONObject inject = object.optJSONObject("inject_keys");
            if (inject != null) {
                Map<String, Integer> parsed = new LinkedHashMap<>();
                Iterator<String> keys = inject.keys();
                while (keys.hasNext()) {
                    String pkg = keys.next();
                    int keycode = inject.optInt(pkg, 0);
                    if (pkg != null && !pkg.trim().isEmpty() && keycode > 0) {
                        parsed.put(pkg.trim(), keycode);
                    }
                }
                config.injectKeys = parsed;
            }
        }
        return config;
    }

    public int injectKeyFor(String packageName) {
        Integer keycode = packageName == null ? null : injectKeys.get(packageName);
        return keycode == null ? 0 : keycode;
    }

    public boolean hasMpvNovaInject() {
        return injectKeys.containsKey(MPVNOVA_PACKAGES.get(0))
                && injectKeys.containsKey(MPVNOVA_PACKAGES.get(1));
    }

    public int mpvNovaInjectKey() {
        Integer key = injectKeys.get(MPVNOVA_PACKAGES.get(0));
        return key == null ? DEFAULT_INJECT : key;
    }

    public void setMpvNovaInject(boolean enabled) {
        if (enabled) {
            for (String pkg : MPVNOVA_PACKAGES) {
                if (!injectKeys.containsKey(pkg)) {
                    injectKeys.put(pkg, DEFAULT_INJECT);
                }
            }
        } else {
            for (String pkg : MPVNOVA_PACKAGES) {
                injectKeys.remove(pkg);
            }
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
