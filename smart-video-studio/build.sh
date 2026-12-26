#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export JAVA_HOME="$HOME/workspace/android-tools/jdk17"; export PATH="$JAVA_HOME/bin:$PATH"
BT="$HOME/workspace/android-tools/sdk/build-tools/35.0.0"
ANDROID_JAR="$HOME/workspace/android-tools/sdk/platforms/android-35/android.jar"
OUT="$HOME/workspace/your_files/Smart-Video-Studio-Android-v1.0.apk"
if [ ! -f res/mipmap-xxxhdpi/ic_launcher.png ] && [ -f res/mipmap-xxxhdpi/ic_launcher.png.b64 ]; then base64 -d res/mipmap-xxxhdpi/ic_launcher.png.b64 > res/mipmap-xxxhdpi/ic_launcher.png; fi
rm -rf build; mkdir -p build/classes build/dex
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$ANDROID_JAR" --manifest AndroidManifest.xml build/res.zip
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 11 -target 11 -classpath "$ANDROID_JAR" -d build/classes $(find src -name '*.java')
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../unsigned.apk classes.dex)
"$BT/zipalign" -f 4 build/unsigned.apk build/aligned.apk
KS_PASS="${SMART_VIDEO_KS_PASS:-}"
if [ -z "$KS_PASS" ] && [ -f .keystore-pass ]; then KS_PASS="$(cat .keystore-pass)"; fi
if [ -z "$KS_PASS" ]; then KS_PASS="$(head -c 24 /dev/urandom | base64 | tr -d '/+=' )"; printf '%s' "$KS_PASS" > .keystore-pass; chmod 600 .keystore-pass; fi
if [ ! -f smart-video.keystore ]; then "$JAVA_HOME/bin/keytool" -genkeypair -keystore smart-video.keystore -alias smartvideo -keyalg RSA -keysize 2048 -validity 10000 -storepass "$KS_PASS" -keypass "$KS_PASS" -dname "CN=Effiong Praise Edet, O=Next-Gen Scholars Academy, C=NG"; fi
"$BT/apksigner" sign --ks smart-video.keystore --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" --out "$OUT" build/aligned.apk
"$BT/apksigner" verify --verbose "$OUT"
"$BT/aapt" dump badging "$OUT" | head -n 8
ls -lh "$OUT"; sha256sum "$OUT"
