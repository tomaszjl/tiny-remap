# Tiny Remap

[![CI](https://github.com/tomaszjl/tiny-remap/actions/workflows/ci.yml/badge.svg)](https://github.com/tomaszjl/tiny-remap/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

A tiny, dependency-light, offline Android TV accessibility service that swallows
one remote-control button globally, and forwards an alternate key to chosen apps
via [Shizuku](https://shizuku.rikka.app/).

Built for NVIDIA Shield TV (Android 11) to replace Key Mapper's ~116–121 MB
accessibility footprint with a ~240 KB release APK and ~8 MB service process.

## Why Shizuku?

The Shield TV 2019 remote's Netflix button is `KEYCODE_BUTTON_12` (keycode 199).
NVIDIA's `com.nvidia.shieldtech.hooks` handles that key *after* the accessibility
filter and tries to launch Netflix when it passes through. Tiny Remap therefore
always consumes the physical button — stopping accidental launches everywhere.

For "next chapter in mpvNova", Tiny Remap consumes Button 12 and asks Shizuku
(which runs as the shell user) to inject **`KEYCODE_F1`**. mpvNova's built-in
**Settings → Player UI → Remote shortcuts → Remote button for next chapter** is
set to **F1**, so it receives the injected F1 and skips chapters without NVIDIA's
hook ever seeing Button 12.

```
physical Button 12
        │
        ▼
Accessibility key filter ──► Tiny Remap always consumes it
        │
        ├─ foreground package not in inject_keys ──► done (nothing opens)
        │
        └─ foreground package in inject_keys ──► Shizuku runs `input keyevent 131`
                                                        │
                                                        ▼
                                              mpvNova receives F1 and skips chapter
```

## Requirements

- Shizuku installed and running (already installed on the reference Shield).
- Shizuku permission granted to Tiny Remap (the app prompts, or run
  `adb shell pm grant dev.tjl.tinyremap moe.shizuku.manager.permission.API_V23`
  after first launch).
- mpvNova's **Remote button for next chapter** set to **F1**.

If Shizuku is not running, Tiny Remap still blocks Button 12 globally — only the
mpvNova next-chapter action is unavailable. Shizuku on a non-rooted device stops
after a reboot; start it again from the Shizuku app (Start via Wireless debugging)
or with the ADB command shown in Shizuku's "View command" dialog.

## Install

Download the latest debug APK from the CI workflow artifacts, or build it
yourself (see [Development](#development)). Install and enable:

```bash
adb install -r app-debug.apk
adb shell settings put secure enabled_accessibility_services \
  "dev.tjl.tinyremap/dev.tjl.tinyremap.KeyFilterService"
```

Append `:existing/services` if you need to keep other accessibility services
enabled. You can also enable Tiny Remap from **Settings → Device Preferences →
Accessibility**.

## Configuration

Open **Tiny Remap** on the TV for a D-pad friendly screen:

- status for the accessibility service and Shizuku;
- capture a different trigger button;
- toggle global blocking;
- toggle mpvNova next-chapter injection;
- export/import JSON.

### JSON config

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

- `trigger_keycode`: physical key to consume (`199` = `KEYCODE_BUTTON_12`).
- `inject_keys`: foreground package → key to inject through Shizuku after
  consuming the trigger (`131` = `KEYCODE_F1`).
- Missing `inject_keys` defaults to the two mpvNova packages → `131`; an empty
  object disables injection.

Reload the file over ADB (the receiver is protected by
`android.permission.DUMP`, which the shell user has):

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
  accessibility settings so it doesn't also try to handle the Netflix button or
  launch apps. Projectivy's accessibility service stays enabled for its
  home-screen override.
- **mpvNova**: release and debug builds have their *Remote button for next
  chapter* set to **F1** (`KEYCODE_F1`, 131).
- **Key Mapper**: disabled (`pm disable-user --user 0 io.github.sds100.keymapper`),
  leaving no Key Mapper process.
- **Shizuku**: started as shell user; permission granted to Tiny Remap.

## Architecture

| File | Responsibility |
| --- | --- |
| `KeyFilterPolicy.kt` | Pure decision logic: PASS / CONSUME / CAPTURE / CONSUME_AND_INJECT. |
| `RemapConfig.kt` | Pure immutable config model plus JSON encode/decode and legacy migration. |
| `ConfigStore.kt` | SharedPreferences persistence and adb-friendly external JSON file. |
| `Keys.kt` | Key constants, capture-reserved keys and display names. |
| `KeyFilterService.kt` | Accessibility service; tracks foreground package and applies policy. |
| `KeyInjector.kt` | Shizuku permission check and `input keyevent` injection on a background executor. |
| `CaptureBus.kt` | In-process bridge so captured keys never reach the NVIDIA hook. |
| `ConfigReceiver.kt` | `RELOAD_CONFIG` / `SET_CONFIG` ADB broadcast entry points. |
| `MainActivity.kt` | D-pad friendly configuration UI (software rendered to keep memory low). |

Policy logic is deliberately free of Android framework classes so it runs as
fast JVM unit tests.

## Development

Prerequisites:

- JDK 17+ (CI uses Temurin 21)
- Android SDK platform `android-37.2` and build-tools `37.0.0`
- No Android Studio required

```bash
export ANDROID_HOME="$HOME/Android/Sdk"
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Useful outputs:

- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release-unsigned.apk`

The project uses Gradle 9.9.4, Android Gradle Plugin 9.5.3 with built-in Kotlin,
a Gradle version catalog (`gradle/libs.versions.toml`), R8 minification for
release, Android Lint, JUnit 4 unit tests, and GitHub Actions CI. Dependabot is
configured for both Gradle and GitHub Actions updates in
`.github/dependabot.yml`.

See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution guidelines.

## License

MIT (see `LICENSE` and `THIRD_PARTY_NOTICES.md`).
