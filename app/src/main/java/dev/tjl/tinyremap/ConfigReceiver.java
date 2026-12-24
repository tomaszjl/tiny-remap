package dev.tjl.tinyremap;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import org.json.JSONObject;

/**
 * ADB config entry points:
 *
 * adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
 *     -a dev.tjl.tinyremap.RELOAD_CONFIG
 *
 * adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
 *     -a dev.tjl.tinyremap.SET_CONFIG \
 *     --es config '{"enabled":true,"trigger_keycode":199,"passthrough_packages":["app.mpvnova.player"]}'
 */
public class ConfigReceiver extends BroadcastReceiver {
    public static final String ACTION_RELOAD = "dev.tjl.tinyremap.RELOAD_CONFIG";
    public static final String ACTION_SET = "dev.tjl.tinyremap.SET_CONFIG";
    public static final String EXTRA_CONFIG = "config";

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (ACTION_RELOAD.equals(action)) {
            boolean ok = Config.importExternal(context);
            Log.i("TinyRemap", "RELOAD_CONFIG " + ok + " from "
                    + Config.externalConfigFile(context));
        } else if (ACTION_SET.equals(action)) {
            String json = intent.getStringExtra(EXTRA_CONFIG);
            if (json == null) {
                Log.e("TinyRemap", "SET_CONFIG missing 'config' extra");
                return;
            }
            try {
                Config config = Config.fromJson(new JSONObject(json));
                Config.save(context, config);
                Log.i("TinyRemap", "SET_CONFIG saved: " + config.toJson());
            } catch (Exception e) {
                Log.e("TinyRemap", "SET_CONFIG invalid JSON", e);
            }
        }
    }
}
