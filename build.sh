#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="${ANDROID_HOME:-$HOME/Android/Sdk}"
BT="$SDK/build-tools/35.0.1"
PLATFORM="$SDK/platforms/android-35/android.jar"
JDK="${JAVA_HOME:-$HOME/Android/jdk-17.0.21.1+2}"
JAVAC="$JDK/bin/javac"
KEYTOOL="$JDK/bin/keytool"
BUILD="$ROOT/build"
DIST="$ROOT/dist"

rm -rf "$BUILD" "$DIST"
mkdir -p "$BUILD/res" "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$DIST"

"$BT/aapt2" compile --dir "$ROOT/app/src/main/res" -o "$BUILD/res.zip"
"$BT/aapt2" link \
  -o "$BUILD/app-unsigned.apk" \
  -I "$PLATFORM" \
  --manifest "$ROOT/app/src/main/AndroidManifest.xml" \
  "$BUILD/res.zip" \
  --java "$BUILD/gen" \
  --min-sdk-version 29 \
  --target-sdk-version 30 \
  --version-code 1 \
  --version-name 1.0

find "$ROOT/app/src/main/java" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
"$JAVAC" -encoding UTF-8 -source 8 -target 8 \
  -classpath "$PLATFORM:$ROOT/libs/*" \
  -d "$BUILD/classes" @"$BUILD/sources.txt"

"$BT/d8" --min-api 29 --lib "$PLATFORM" --output "$BUILD/dex" \
  $(find "$BUILD/classes" -name '*.class') "$ROOT"/libs/*.jar
(cd "$BUILD/dex" && zip -q -u "$BUILD/app-unsigned.apk" classes.dex)

"$BT/zipalign" -f 4 "$BUILD/app-unsigned.apk" "$BUILD/app-aligned.apk"

KS="$ROOT/.signing/debug.keystore"
mkdir -p "$(dirname "$KS")"
if [ ! -f "$KS" ]; then
  "$KEYTOOL" -genkeypair -keystore "$KS" -alias androiddebugkey \
    -storepass android -keypass android \
    -dname "CN=Android Debug,O=Android,C=US" \
    -keyalg RSA -keysize 2048 -validity 10000 >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass pass:android --key-pass pass:android \
  --out "$DIST/tiny-remap.apk" "$BUILD/app-aligned.apk"
"$BT/apksigner" verify "$DIST/tiny-remap.apk"
ls -lh "$DIST/tiny-remap.apk"
