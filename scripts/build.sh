#!/usr/bin/env bash
set -euo pipefail

# SpecLab v2.2.1 CLI Build Script (No Gradle required)
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_MAIN="$ROOT_DIR/app/src/main"
BUILD_DIR="${BUILD_DIR:-/tmp/speclab_cli_build}"

ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-/tmp/android-sdk}"
BUILD_TOOLS="${BUILD_TOOLS:-$(ls -d "$ANDROID_SDK_ROOT"/build-tools/* | sort -V | tail -n 1)}"
ANDROID_JAR="${ANDROID_JAR:-$(ls "$ANDROID_SDK_ROOT"/platforms/android-34*/android.jar | head -n 1)}"
KOTLIN_HOME="${KOTLIN_HOME:-/tmp/kotlinc}"
KOTLINC="$KOTLIN_HOME/bin/kotlinc"
KOTLIN_STDLIB="$KOTLIN_HOME/lib/kotlin-stdlib.jar"

KEYSTORE="${KEYSTORE:-$ROOT_DIR/devicelens_release.jks}"
KEY_ALIAS="${KEY_ALIAS:-devicelens}"
KEYSTORE_PASS="${KEYSTORE_PASS:-}"
KEY_PASS="${KEY_PASS:-}"
OUT_APK="${OUT_APK:-$ROOT_DIR/SpecLab-v2.2.1.apk}"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/gen" "$BUILD_DIR/obj" "$BUILD_DIR/dex" "$BUILD_DIR/res_compiled"

echo "==> [1/6] Compiling resources with aapt2..."
"$BUILD_TOOLS/aapt2" compile --dir "$APP_MAIN/res" -o "$BUILD_DIR/res_compiled/resources.zip"

echo "==> [2/6] Linking resources and offline assets..."
"$BUILD_TOOLS/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest "$APP_MAIN/AndroidManifest.xml" \
  --java "$BUILD_DIR/gen" \
  -A "$APP_MAIN/assets" \
  -0 .wav -0 .png \
  -o "$BUILD_DIR/unaligned.apk" \
  "$BUILD_DIR/res_compiled/resources.zip"

echo "==> [3/6] Compiling Kotlin & Java sources..."
KT_FILES=$(find "$APP_MAIN/kotlin" -name "*.kt" | sort)
JAVA_FILES=$(find "$APP_MAIN/java" "$BUILD_DIR/gen" -name "*.java" | sort)

"$KOTLINC" -J-Xmx1536m -jvm-target 11 \
  -classpath "$ANDROID_JAR:$KOTLIN_STDLIB" \
  -d "$BUILD_DIR/obj" \
  $KT_FILES $JAVA_FILES

javac -source 11 -target 11 \
  -classpath "$ANDROID_JAR:$KOTLIN_STDLIB:$BUILD_DIR/obj" \
  -d "$BUILD_DIR/obj" \
  $JAVA_FILES

echo "==> [4/6] Converting bytecode to DEX with d8..."
CLASS_FILES=$(find "$BUILD_DIR/obj" -name "*.class")
"$BUILD_TOOLS/d8" --min-api 21 --lib "$ANDROID_JAR" --output "$BUILD_DIR/dex" $CLASS_FILES "$KOTLIN_STDLIB"

echo "==> [5/6] Packing DEX into APK & zipaligning..."
python3 - "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/dex" "$APP_MAIN/jniLibs" << 'PYEOF'
import sys, zipfile, glob, os
apk_path, dex_dir, jni_dir = sys.argv[1], sys.argv[2], sys.argv[3]
with zipfile.ZipFile(apk_path, "a", compression=zipfile.ZIP_DEFLATED) as zf:
    for df in sorted(glob.glob(os.path.join(dex_dir, "*.dex"))):
        zf.write(df, os.path.basename(df))
    for lib in sorted(glob.glob(os.path.join(jni_dir, "*", "*.so"))):
        info = zipfile.ZipInfo(os.path.join("lib", os.path.relpath(lib, jni_dir)))
        info.compress_type = zipfile.ZIP_STORED
        info.external_attr = (0o100755 << 16)
        with open(lib, "rb") as native_lib:
            zf.writestr(info, native_lib.read())
PYEOF

"$BUILD_TOOLS/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/aligned.apk"

echo "==> [6/6] Signing APK (v1 + v2 + v3)..."
if [[ -f "$KEYSTORE" && -n "$KEYSTORE_PASS" && -n "$KEY_PASS" ]]; then
  KEYSTORE_PASS="$KEYSTORE_PASS" KEY_PASS="$KEY_PASS" "$BUILD_TOOLS/apksigner" sign \
    --ks "$KEYSTORE" \
    --ks-pass "env:KEYSTORE_PASS" \
    --key-pass "env:KEY_PASS" \
    --ks-key-alias "$KEY_ALIAS" \
    --v1-signing-enabled true \
    --v2-signing-enabled true \
    --v3-signing-enabled true \
    --out "$OUT_APK" \
    "$BUILD_DIR/aligned.apk"
  "$BUILD_TOOLS/apksigner" verify --print-certs "$OUT_APK"
else
  echo "WARNING: Keystore or signing credentials not configured; copying unsigned aligned APK to $OUT_APK"
  cp "$BUILD_DIR/aligned.apk" "$OUT_APK"
fi

echo "==> Built: $OUT_APK"
