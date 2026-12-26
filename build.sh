#!/usr/bin/env bash
set -euo pipefail

SDK="/opt/android-sdk"
BT="$SDK/build-tools/35.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
OUT="build"
APK_NAME="VelosDark-iOS18-Launcher.apk"

rm -rf "$OUT"
mkdir -p "$OUT/compiled" "$OUT/gen" "$OUT/classes" "$OUT/dex"

echo "1/6 Compiling resources with aapt2..."
"$BT/aapt2" compile --dir res -o "$OUT/compiled.zip"

echo "2/6 Linking resources and generating R.java..."
"$BT/aapt2" link \
  --proto-format \
  -o "$OUT/base-proto.apk" \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  --java "$OUT/gen" \
  "$OUT/compiled.zip"

"$BT/aapt2" link \
  -o "$OUT/unsigned.apk" \
  -I "$PLATFORM" \
  --manifest AndroidManifest.xml \
  "$OUT/compiled.zip"

echo "3/6 Compiling Java sources with javac..."
find src "$OUT/gen" -name "*.java" > "$OUT/sources.txt"
javac --release 11 -classpath "$PLATFORM" -d "$OUT/classes" @"$OUT/sources.txt"

echo "4/6 Converting bytecode to DEX with d8..."
"$BT/d8" --lib "$PLATFORM" --output "$OUT/dex" $(find "$OUT/classes" -name "*.class")

echo "5/6 Packaging and zipaligning APK..."
cp "$OUT/unsigned.apk" "$OUT/with-dex.apk"
(cd "$OUT/dex" && zip -u ../with-dex.apk classes.dex)
"$BT/zipalign" -f -p 4 "$OUT/with-dex.apk" "$OUT/aligned.apk"

echo "6/6 Signing APK..."
KS="debug.keystore"
if [ ! -f "$KS" ]; then
  keytool -genkeypair -v \
    -keystore "$KS" \
    -alias veloskey \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass velos1234 -keypass velos1234 \
    -dname "CN=Velos Launcher, O=Velos, C=IN" >/dev/null 2>&1
fi

"$BT/apksigner" sign \
  --ks "$KS" --ks-key-alias veloskey \
  --ks-pass pass:velos1234 --key-pass pass:velos1234 \
  --out "$APK_NAME" \
  "$OUT/aligned.apk"

"$BT/apksigner" verify --print-certs "$APK_NAME"
ls -lh "$APK_NAME"
