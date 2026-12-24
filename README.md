# Tiny Remap

A ~50 KB, zero-dependency, offline Android accessibility service that swallows one
remote-control button globally, except in apps you allow to handle it.

Built for NVIDIA Shield TV (Android 11) to replace Key Mapper's ~116 MB
accessibility service footprint with a tiny key filter.

## Why

The Shield TV 2019 remote's Netflix button is `KEYCODE_BUTTON_12` (keycode 199).
Tiny Remap intercepts and consumes that key everywhere. The default pass-through
list contains both mpvNova packages (`app.mpvnova.player` and
`app.mpvnova.player.debug`) so mpvNova's built-in
**Settings → Player UI → Remote shortcut → Remote button for next chapter**
still receives the button while mpvNova is in the foreground and skips chapters.

## Usage

1. Install `dist/tiny-remap.apk`.
2. Enable **Tiny Remap** under Android TV **Settings → Device Preferences →
   Accessibility** (or via adb, below).
3. Open Tiny Remap to change the trigger button, toggle global blocking, toggle
   mpvNova pass-through, or import/export the JSON config.
4. Press the trigger button anywhere outside the pass-through apps — it is
   consumed and does nothing.

### ADB enable

```bash
adb shell settings put secure enabled_accessibility_services \
  "dev.tjl.tinyremap/dev.tjl.tinyremap.KeyFilterService"
# append :existing/services if you need to keep other accessibility services enabled
```

### JSON config (UI or ADB)

Config file on device:

```
/sdcard/Android/data/dev.tjl.tinyremap/files/config.json
```

```json
{
  "enabled": true,
  "trigger_keycode": 199,
  "passthrough_packages": [
    "app.mpvnova.player",
    "app.mpvnova.player.debug"
  ]
}
```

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
  --es config '{"enabled":true,"trigger_keycode":199,"passthrough_packages":["app.mpvnova.player"]}'
```

## Build

Requires Android SDK build-tools 35.0.1 and platform android-35 with JDK 17:

```bash
./build.sh
# -> dist/tiny-remap.apk
```

No Gradle, AndroidX, internet permission, or background service beyond the
system-bound accessibility service.

## Shield note

Projectivy Launcher's accessibility service also has a **button remapping**
feature. Its `Enable button remapping` switch was turned **off** on the Shield
so it does not compete with Tiny Remap (or launch apps when the Netflix button
is pressed on the home screen). Projectivy's accessibility service remains
enabled for its home-screen override and other features.

## License

MIT
