#!/usr/bin/env bash
set -euo pipefail
ANDROID_JAR="${ANDROID_SDK_ROOT:-/tmp/android-sdk}/platforms/android-34-ext12/android.jar"
BT="${ANDROID_SDK_ROOT:-/tmp/android-sdk}/build-tools/android-14"
KOTLINC="${KOTLIN_HOME:-/tmp/kotlinc}/bin/kotlinc"
KOTLIN_STDLIB="${KOTLIN_HOME:-/tmp/kotlinc}/lib/kotlin-stdlib.jar"
BUILD_DIR="./build"
rm -rf "$BUILD_DIR" && mkdir -p "$BUILD_DIR"/{res_compiled,gen,classes,dex}

"$BT/aapt2" compile --dir ./res -o "$BUILD_DIR/res_compiled/resources.zip"
"$BT/aapt2" link -o "$BUILD_DIR/unaligned.apk" -I "$ANDROID_JAR" --manifest ./AndroidManifest.xml \
  --java "$BUILD_DIR/gen" --min-sdk-version 21 --target-sdk-version 34 --auto-add-overlay "$BUILD_DIR/res_compiled/resources.zip"

KT_FILES=$(find ./src -name "*.kt")
JAVA_FILES=$(find ./src "$BUILD_DIR/gen" -name "*.java")
"$KOTLINC" -J-Xmx1024m -jvm-target 1.8 -classpath "$ANDROID_JAR:$KOTLIN_STDLIB" -d "$BUILD_DIR/classes" $KT_FILES $JAVA_FILES
javac -source 1.8 -target 1.8 -classpath "$ANDROID_JAR:$KOTLIN_STDLIB:$BUILD_DIR/classes" -d "$BUILD_DIR/classes" $JAVA_FILES
"$BT/d8" --release --min-api 21 --lib "$ANDROID_JAR" --output "$BUILD_DIR/dex" $(find "$BUILD_DIR/classes" -name "*.class") "$KOTLIN_STDLIB"
python3 -c 'import zipfile, glob, os; z=zipfile.ZipFile("./build/unaligned.apk","a",zipfile.ZIP_DEFLATED); [z.write(f, os.path.basename(f)) for f in sorted(glob.glob("./build/dex/classes*.dex"))]; z.close()'
"$BT/zipalign" -f -p 4 "$BUILD_DIR/unaligned.apk" "$BUILD_DIR/SpecLab-unsigned.apk"
echo "Built $BUILD_DIR/SpecLab-unsigned.apk — sign with apksigner before installing."
