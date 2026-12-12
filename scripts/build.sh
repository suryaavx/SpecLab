#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
APP_MAIN="$ROOT_DIR/app/src/main"
BUILD_DIR="$ROOT_DIR/build"

: "${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT to your Android SDK path}"
: "${KOTLIN_HOME:?Set KOTLIN_HOME to your Kotlin compiler directory}"

BT="${ANDROID_BUILD_TOOLS:-$ANDROID_SDK_ROOT/build-tools/34.0.0}"
if [ ! -x "$BT/aapt2" ] && [ -x "$ANDROID_SDK_ROOT/build-tools/android-14/aapt2" ]; then
  BT="$ANDROID_SDK_ROOT/build-tools/android-14"
fi
AJAR="${ANDROID_PLATFORM_JAR:-$ANDROID_SDK_ROOT/platforms/android-34/android.jar}"
if [ ! -f "$AJAR" ] && [ -f "$ANDROID_SDK_ROOT/platforms/android-34-ext12/android.jar" ]; then
  AJAR="$ANDROID_SDK_ROOT/platforms/android-34-ext12/android.jar"
fi

KOTLINC="$KOTLIN_HOME/bin/kotlinc"
KSTDLIB="$KOTLIN_HOME/lib/kotlin-stdlib.jar"

rm -rf "$BUILD_DIR"
mkdir -p "$BUILD_DIR/res" "$BUILD_DIR/gen" "$BUILD_DIR/classes" "$BUILD_DIR/dex"

"$BT/aapt2" compile --dir "$APP_MAIN/res" -o "$BUILD_DIR/res/resources.zip"
"$BT/aapt2" link -o "$BUILD_DIR/unaligned.apk"   -I "$AJAR"   --manifest "$APP_MAIN/AndroidManifest.xml"   --java "$BUILD_DIR/gen"   --min-sdk-version 21   --target-sdk-version 34   "$BUILD_DIR/res/resources.zip"

"$KOTLINC" -J-Xmx1024m -jvm-target 1.8   -cp "$AJAR:$KSTDLIB"   -d "$BUILD_DIR/classes"   $(find "$APP_MAIN/kotlin" "$APP_MAIN/java" "$BUILD_DIR/gen" -name "*.kt" -o -name "*.java")

javac -source 1.8 -target 1.8 -Xlint:-options   -cp "$AJAR:$KSTDLIB:$BUILD_DIR/classes"   -d "$BUILD_DIR/classes"   $(find "$APP_MAIN/java" "$BUILD_DIR/gen" -name "*.java")

"$BT/d8" --release --min-api 21   --lib "$AJAR"   --output "$BUILD_DIR/dex"   $(find "$BUILD_DIR/classes" -name "*.class")   "$KSTDLIB"

python3 - "$BUILD_DIR" << 'PYEOF'
import glob, os, sys, zipfile
bdir = sys.argv[1]
with zipfile.ZipFile(os.path.join(bdir, "unaligned.apk"), "a", compression=zipfile.ZIP_DEFLATED) as zf:
    for dex in sorted(glob.glob(os.path.join(bdir, "dex", "classes*.dex"))):
        zf.write(dex, os.path.basename(dex))
PYEOF

"$BT/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/SpecLab-unsigned.apk"
echo "Built: $BUILD_DIR/SpecLab-unsigned.apk"
