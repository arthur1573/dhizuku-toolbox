#!/usr/bin/env bash
# 版本号自检。本地 build.sh 每次编译都会跑，CI 在发版前再跑一遍，两边同一套规则：
#   1. version.txt 必须是纯数字（不带单位、注释、空行），且能塞进 Android 的 int32
#   2. AndroidManifest.xml 的 versionName 必须等于版本名；版本名默认取当前分支（分支名即版本名）
#   3. 给了上一次发布的 versionCode（--prev）时，本次必须严格大于它
#   4. 给了 APK（--apk）时，包里的 versionCode / versionName 必须和期望一致
# 用法：bash scripts/check-version.sh [--name 4.0] [--prev 85] [--apk 路径.apk]
set -e
cd "$(dirname "$0")/.."
ROOT="$(pwd)"

NAME=""
PREV=""
APK=""
while [ $# -gt 0 ]; do
  case "$1" in
    --name) NAME="${2:-}"; shift 2 ;;
    --prev) PREV="${2:-}"; shift 2 ;;
    --apk)  APK="${2:-}"; shift 2 ;;
    -h|--help) sed -n '2,9p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 2 ;;
  esac
done

FAIL=0
err() { printf 'FAIL  %s\n' "$*" >&2; FAIL=1; }
ok()  { printf 'OK    %s\n' "$*"; }

# 1. version.txt：一行纯正整数
[ -f "$ROOT/version.txt" ] || { err "缺少 version.txt（仓库根）"; exit 1; }
RAW="$(tr -d ' \t\r\n' < "$ROOT/version.txt")"
EXTRA="$(tr -d '0-9 \t\r\n' < "$ROOT/version.txt")"
if [ -n "$EXTRA" ]; then
  err "version.txt 只能写数字，多了这些字符：$EXTRA"
elif [ -z "$RAW" ]; then
  err "version.txt 是空的"
elif [ "${#RAW}" -gt 9 ]; then
  err "version.txt 太长（$RAW），versionCode 上限 2147483647"
elif [ "$RAW" -le 0 ]; then
  err "version.txt 必须是正整数，当前 $RAW"
else
  ok "version.txt = $RAW"
fi
VC="$RAW"

# 2. versionName 与版本名一致
VN="$(sed -n 's/.*android:versionName="\([^"]*\)".*/\1/p' "$ROOT/app/AndroidManifest.xml" | head -1)"
if [ -z "$NAME" ]; then
  NAME="${GITHUB_REF_NAME:-}"
fi
if [ -z "$NAME" ] && git -C "$ROOT" rev-parse --abbrev-ref HEAD >/dev/null 2>&1; then
  NAME="$(git -C "$ROOT" rev-parse --abbrev-ref HEAD)"
fi
if [ -z "$VN" ]; then
  err "AndroidManifest.xml 里读不到 android:versionName"
elif [ -z "$NAME" ] || [ "$NAME" = "HEAD" ]; then
  printf 'SKIP  versionName=$VN（没拿到分支名，跳过一致性检查）\n'
elif [ "$VN" != "$NAME" ]; then
  err "versionName=$VN 与版本名 $NAME 不一致（分支名即版本名，tag 为 v$NAME）"
else
  ok "versionName = $VN（与版本名一致）"
fi

# 3. 必须大于上一次发布的 versionCode
if [ -n "$PREV" ]; then
  case "$PREV" in
    ''|*[!0-9]*) err "--prev 不是数字：$PREV" ;;
    *)
      if [ "$VC" -le "$PREV" ]; then
        err "versionCode 没递增：version.txt=$VC ≤ 已发布 $PREV，先把它改成 $((PREV + 1)) 再推"
      else
        ok "versionCode $VC > 已发布 $PREV"
      fi
      ;;
  esac
fi

# 4. 包里的版本号就是期望值（确认 version.txt 真的注入进 APK 了）
if [ -n "$APK" ]; then
  [ -f "$APK" ] || { err "找不到 APK：$APK"; }
  if [ -f "$APK" ]; then
    AAPT2="${BT:-}/aapt2"
    if [ ! -x "$AAPT2" ]; then
      AAPT2="$(ls -d "${ANDROID_SDK_ROOT:-/home/user/.cache/android-build/sdk}"/bt/android-14/aapt2 2>/dev/null | head -1)"
    fi
    if [ ! -x "$AAPT2" ]; then
      AAPT2="$(ls -d "${ANDROID_SDK_ROOT:-/home/user/.cache/android-build/sdk}"/build-tools/*/aapt2 2>/dev/null | sort -V | tail -1)"
    fi
    if [ ! -x "$AAPT2" ]; then
      err "找不到 aapt2，先设 ANDROID_SDK_ROOT"
    else
      BADGE="$("$AAPT2" dump badging "$APK" 2>/dev/null || true)"
      APK_VC="$(printf '%s\n' "$BADGE" | grep -oP "versionCode='\K[0-9]+" | head -1)"
      APK_VN="$(printf '%s\n' "$BADGE" | grep -oP "versionName='\K[^']+" | head -1)"
      if [ "$APK_VC" != "$VC" ]; then
        err "APK 里 versionCode=${APK_VC:-空} 与 version.txt=$VC 不符（version.txt 没被注入？）"
      else
        ok "APK versionCode = $APK_VC"
      fi
      if [ -n "$NAME" ] && [ "$NAME" != "HEAD" ] && [ "$APK_VN" != "$NAME" ]; then
        err "APK 里 versionName=${APK_VN:-空} 与版本名 $NAME 不符"
      else
        ok "APK versionName = ${APK_VN:-空}"
      fi
    fi
  fi
fi

[ "$FAIL" -eq 0 ] || { printf '\n版本号自检没通过，按上面的提示改完再构建/推送。\n' >&2; exit 1; }
printf '版本号自检通过。\n'
