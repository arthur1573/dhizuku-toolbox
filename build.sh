#!/usr/bin/env bash
# 无 Gradle 构建：aapt2 -> javac -> d8(含 Shizuku 依赖) -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"

ROOT="$(pwd)"
KS="$ROOT/keystore.jks"
OUT="$ROOT/../Dhizuku工具箱.apk"
SDK="${ANDROID_SDK_ROOT:-/home/user/.cache/android-build/sdk}"
BT="$SDK/bt/android-14"
PLAT="$SDK/plat/android-34/android.jar"
JAVA_HOME="${JAVA_HOME:-$SDK/jdk-17.0.21.1+2}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$BT:$PATH"

rm -rf build
mkdir -p build/gen build/classes build/dex build/res

"$BT/aapt2" compile --dir app/res -o build/res/res.zip
"$BT/aapt2" link \
  -o build/base.apk \
  -I "$PLAT" \
  --manifest app/AndroidManifest.xml \
  -A app/assets \
  --java build/gen \
  build/res/res.zip

javac -source 8 -target 8 -encoding UTF-8 \
  -bootclasspath "$PLAT" \
  -classpath "$ROOT/libs/api/classes.jar:$ROOT/libs/provider/classes.jar:$ROOT/libs/aidl/classes.jar:$ROOT/libs/shared/classes.jar" \
  -d build/classes \
  $(find app/src build/gen -name '*.java')

"$BT/d8" --lib "$PLAT" --min-api 26 --output build/dex \
  $(find build/classes -name '*.class') \
  "$ROOT/libs/api/classes.jar" \
  "$ROOT/libs/provider/classes.jar" \
  "$ROOT/libs/aidl/classes.jar" \
  "$ROOT/libs/shared/classes.jar"

cd build
cp base.apk unsigned.apk
(cd dex && zip -q ../unsigned.apk classes*.dex)

"$BT/zipalign" -f -p 4 unsigned.apk aligned.apk

if [ ! -f "$KS" ]; then
  keytool -genkeypair -v -keystore "$KS" -storepass toolbox2024 \
    -keypass toolbox2024 -alias toolbox -keyalg RSA -keysize 2048 \
    -validity 10000 -dname "CN=Dhizuku Toolbox, OU=Dev, O=Toolbox, L=Baoding, ST=Hebei, C=CN" >/dev/null 2>&1
fi

"$BT/apksigner" sign --ks "$KS" --ks-pass pass:toolbox2024 \
  --key-pass pass:toolbox2024 --ks-key-alias toolbox \
  --out "$OUT" aligned.apk

"$BT/apksigner" verify --print-certs "$OUT" | head -2
"$BT/aapt2" dump badging "$OUT" | head -3
ls -lh "$OUT"