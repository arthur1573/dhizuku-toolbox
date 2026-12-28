#!/usr/bin/env bash
# 无 Gradle 构建：aapt2 -> javac -> d8(含 Shizuku 依赖) -> zipalign -> apksigner
set -e
cd "$(dirname "$0")"

ROOT="$(pwd)"
# 可用环境变量覆盖：KS=自定义密钥库路径，OUT=输出路径，KS_PASS=密钥库口令（必填）
KS="${KS:-$ROOT/keystore.jks}"
OUT="${OUT:-$ROOT/../Dhizuku工具箱.apk}"
: "${KS_PASS:?请先设置签名口令 KS_PASS，例如 KS_PASS=xxxx bash build.sh}"
SDK="${ANDROID_SDK_ROOT:-/home/user/.cache/android-build/sdk}"

# build-tools：优先本机缓存布局（bt/android-14），否则取标准 SDK 下版本号最大的一个
if [ -x "$SDK/bt/android-14/aapt2" ]; then
  BT="$SDK/bt/android-14"
else
  BT="$(ls -d "$SDK"/build-tools/*/ 2>/dev/null | sort -V | tail -1)"
  BT="${BT%/}"
fi

# platform：优先本机缓存布局（plat/），否则用标准 platforms/android-34
if [ -f "$SDK/plat/android-34/android.jar" ]; then
  PLAT="$SDK/plat/android-34/android.jar"
elif [ -f "$SDK/platforms/android-34/android.jar" ]; then
  PLAT="$SDK/platforms/android-34/android.jar"
else
  PLAT="$(ls -d "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
fi

[ -x "${BT}/aapt2" ] || { echo "找不到 build-tools（aapt2），检查 ANDROID_SDK_ROOT=$SDK" >&2; exit 1; }
[ -f "${PLAT}" ] || { echo "找不到 android.jar，检查 ANDROID_SDK_ROOT=$SDK" >&2; exit 1; }

# JDK：本机缓存里带了就用它，否则交给调用方设置的 JAVA_HOME / 系统默认
if [ -z "${JAVA_HOME:-}" ] && [ -d "$SDK/jdk-17.0.21.1+2" ]; then
  JAVA_HOME="$SDK/jdk-17.0.21.1+2"
fi
export JAVA_HOME
export PATH="$BT${JAVA_HOME:+:$JAVA_HOME/bin}:$PATH"

# 版本号自检：version.txt 纯数字、versionName 与分支名一致。不合规就别往下编译。
bash "$ROOT/scripts/check-version.sh"

# versionCode 单独存在仓库根的 version.txt；manifest 里那个 33 只是兜底
VC_ARGS=()
if [ -f "$ROOT/version.txt" ]; then
  VCODE="$(tr -dc '0-9' < "$ROOT/version.txt")"
  [ -n "$VCODE" ] || { echo "version.txt 里没有数字：$ROOT/version.txt" >&2; exit 1; }
  # --version-code 只在 manifest 没有该字段时注入，必须配 --replace-version 才覆盖
  VC_ARGS=(--version-code "$VCODE" --replace-version)
  echo "versionCode=$VCODE（来自 version.txt）"
fi

rm -rf build
mkdir -p build/gen build/classes build/dex build/res

"$BT/aapt2" compile --dir app/res -o build/res/res.zip
"$BT/aapt2" link \
  -o build/base.apk \
  -I "$PLAT" \
  --manifest app/AndroidManifest.xml \
  -A app/assets \
  --java build/gen \
  "${VC_ARGS[@]}" \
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
  echo "找不到密钥库：$KS" >&2
  echo "自测可先生成一个：keytool -genkeypair -keystore keystore.jks -alias toolbox -keyalg RSA -keysize 2048 -validity 10000 -dname \"CN=Dhizuku Toolbox\"" >&2
  echo "注意：换签名会导致已安装用户无法覆盖升级。" >&2
  exit 1
fi

KS_ALIAS="${KS_ALIAS:-toolbox}"
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" --ks-key-alias "$KS_ALIAS" \
  --out "$OUT" aligned.apk

"$BT/apksigner" verify --print-certs "$OUT" | head -2
"$BT/aapt2" dump badging "$OUT" | head -3
ls -lh "$OUT"