# Contributing

Thanks for taking a look at Tiny Remap.

## Development setup

1. Install JDK 17 or newer (CI uses Temurin 21).
2. Install Android SDK platform `android-37.2` and build-tools `37.0.0`.
3. Point Gradle at the SDK with `ANDROID_HOME` or a local (ignored)
   `local.properties` containing `sdk.dir=/path/to/Android/Sdk`.

## Checks

Run the same checks as CI before opening a pull request:

```bash
./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Keep the pure logic in `RemapConfig` and `KeyFilterPolicy` free of Android
framework dependencies so it stays fast to unit test. Add tests for behaviour
changes there.

## Code style

- Kotlin official style (`kotlin.code.style=official`), 4-space indentation,
  trailing commas in multi-line argument lists.
- Keep the app offline: no network permission, no analytics, no tracking.
- Keep release size and service memory low; avoid adding dependencies unless
  they are essential.
- Do not commit keystores, `local.properties`, `build/`, or APK artifacts.

## Pull requests

- Keep changes focused and describe the user-visible effect.
- Include unit tests for policy/config changes.
- Make sure `lintDebug` has no errors or new warnings.
- Dependabot updates are welcome; CI must stay green.
