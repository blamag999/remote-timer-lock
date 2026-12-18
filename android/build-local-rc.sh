#!/usr/bin/env bash
# Manual test APK build, matching build-offline.ps1 without Gradle dependency resolution.
set -euo pipefail
: "${ANDROID_SDK_ROOT:?Set Android SDK root}" "${GRADLE_HOME:?Set unpacked Gradle 8.9}" "${ECJ_JAR:?Set ECJ compiler jar}" "${RTL_TEST_KEYSTORE:?Set local test keystore}"
: "${RTL_TEST_KEYSTORE_PASSWORD:?Set local test keystore password}"
OUT="${1:?Set output directory}"
mkdir -p "$OUT"
OUT="$(cd "$OUT" && pwd)"
MAIN="$(cd "$(dirname "$0")" && pwd)/app/src/main"
BT="$ANDROID_SDK_ROOT/build-tools/34.0.0"
JAR="$ANDROID_SDK_ROOT/platforms/android-34/android.jar"
LIB="$GRADLE_HOME/lib"
STDLIB="$LIB/kotlin-stdlib-1.9.23.jar"
WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
mkdir -p "$WORK"/{classes,gen,dex}
"$BT/aapt2" compile --dir "$MAIN/res" -o "$WORK/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$MAIN/AndroidManifest.xml" --java "$WORK/gen" -o "$WORK/raw.apk" "$WORK/res.zip"
mapfile -t resources < <(find "$WORK/gen" -name R.java)
java -jar "$ECJ_JAR" -source 8 -target 8 -bootclasspath "$JAR" -d "$WORK/classes" "${resources[@]}"
mapfile -t source < <(find "$MAIN/java" -name '*.kt')
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -classpath "$JAR:$STDLIB:$WORK/classes" -d "$WORK/classes" "${source[@]}"
mapfile -t bytecode < <(find "$WORK/classes" -name '*.class')
"$BT/d8" --lib "$JAR" --min-api 28 --output "$WORK/dex" "$STDLIB" "${bytecode[@]}"
(cd "$WORK/dex"; zip -q "$WORK/raw.apk" classes*.dex)
"$BT/zipalign" -f 4 "$WORK/raw.apk" "$WORK/aligned.apk"
version=$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$MAIN/AndroidManifest.xml")
apk="$OUT/timer-lock-android-v$version.apk"
"$BT/apksigner" sign --ks "$RTL_TEST_KEYSTORE" --ks-pass env:RTL_TEST_KEYSTORE_PASSWORD --out "$apk" "$WORK/aligned.apk"
"$BT/apksigner" verify --verbose --print-certs "$apk"
"$BT/aapt" dump badging "$apk" | head -n 5
