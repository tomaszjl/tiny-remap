# Tiny Remap

A tiny, zero-dependency, offline Android accessibility service that swallows one
remote-control button globally, and forwards an alternate key to chosen apps via
[Shizuku](https://shizuku.rikka.app/).

Built for NVIDIA Shield TV (Android 11) to replace Key Mapper's ~116 MB
accessibility footprint with a ~65 KB APK and ~7 MB service.

## Why Shizuku?

The Shield TV 2019 remote's Netflix button is `KEYCODE_BUTTON_12` (keycode 199).
NVIDIA's `com.nvidia.shieldtech.hooks` handles that key *after* the accessibility
filter and tries to launch Netflix when it passes through. So Tiny Remap always
consumes the physical button — that stops accidental launches everywhere.

For "next chapter in mpvNova", Tiny Remap consumes Button 12 and asks Shizuku
(which runs as the shell user) to inject **`KEYCODE_F1`**. mpvNova's built-in
**Settings → Player UI → Remote shortcut → Remote button for next chapter** is
set to **F1**, so it receives the injected F1 and skips chapters without NVIDIA's
hook ever seeing Button 12.

## Requirements

- Shizuku installed and running (already installed on this Shield).
- Shizuku permission granted to Tiny Remap (Tiny Remap's UI prompts for it, or
  `adb shell pm grant dev.tjl.tinyremap moe.shizuku.manager.permission.API_V23`
  after first launch).
- mpvNova's **Remote button for next chapter** set to **F1**.

If Shizuku is not running, Tiny Remap still blocks Button 12 globally — only the
mpvNova next-chapter action is unavailable. Shizuku on a non-rooted device stops
after a reboot; start it again from the Shizuku app (Start via Wireless debugging)
or with the adb command shown in Shizuku's "View command" dialog.

## Usage

1. Install `dist/tiny-remap.apk`.
2. Enable **Tiny Remap** under Android TV **Settings → Device Preferences →
   Accessibility** (or via adb, below).
3. Open Tiny Remap to see status, change the trigger button, toggle global
   blocking, toggle mpvNova next-chapter injection, grant Shizuku permission, or
   import/export JSON.
4. Press the trigger button anywhere — it is consumed. In mpvNova it also injects
   `KEYCODE_F1`.

### ADB enable

```bash
adb shell settings put secure enabled_accessibility_services \
  "dev.tjl.tinyremap/dev.tjl.tinyremap.KeyFilterService"
# append :existing/services if you need to keep other accessibility services enabled
```

## JSON config (UI or ADB)

Config file on device:

```
/sdcard/Android/data/dev.tjl.tinyremap/files/config.json
```

```json
{
  "enabled": true,
  "trigger_keycode": 199,
  "inject_keys": {
    "app.mpvnova.player": 131,
    "app.mpvnova.player.debug": 131
  }
}
```

`inject_keys` maps a foreground package to the key Tiny Remap injects via
Shizuku after consuming the trigger. `131` is `KEYCODE_F1`.

Reload the file over adb:

```bash
adb push config.json /sdcard/Android/data/dev.tjl.tinyremap/files/config.json
adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
  -a dev.tjl.tinyremap.RELOAD_CONFIG
```

Or set JSON directly:

```bash
adb shell am broadcast -n dev.tjl.tinyremap/.ConfigReceiver \
  -a dev.tjl.tinyremap.SET_CONFIG \
  --es config '{"enabled":true,"trigger_keycode":199,"inject_keys":{"app.mpvnova.player":131}}'
```

## Shield notes

- **Projectivy Launcher**: `Enable button remapping` was turned **off** in its
  accessibility settings so it doesn't also try to handle the Netflix button /
  launch apps. Projectivy's accessibility service stays enabled for its home-screen
  override.
- **mpvNova**: release and debug builds have their *Remote button for next
  chapter* set to **F1** (`KEYCODE_F1`, 131).
- **Key Mapper**: disabled (`pm disable-user --user 0 io.github.sds100.keymapper`),
  leaving no Key Mapper process.
- **Shizuku**: started as shell user; permission granted to Tiny Remap.

## Build

Requires Android SDK build-tools 35.0.1, platform android-35, and JDK 17:

```bash
./build.sh
# -> dist/tiny-remap.apk
```

Vendored jars in `libs/` are Shizuku API / AIDL / shared / provider 13.1.5 (MIT,
RikkaApps). No Gradle, AndroidX runtime, internet permission, or background
service beyond the system-bound accessibility service.

## License

MIT (see `LICENSE` and `THIRD_PARTY_NOTICES.md`).
