#!/usr/bin/env bash
set -euo pipefail

# 构建「极速整理」APK（无 Gradle，直接使用 Android SDK 命令行工具）
# 使用前请设置：
#   JAVA_HOME        JDK 17 目录
#   ANDROID_HOME     Android SDK 目录（内含 platforms/android-35 与 build-tools/35.0.0）
#   FASTTIDY_KS_PASS 签名 keystore 密码（首次构建会自动生成 keystore/keystore.p12）

PROJECT_DIR="$(cd "$(dirname "$0")" && pwd)"
WORKSPACE="$(cd "$PROJECT_DIR/.." && pwd)"
: "${JAVA_HOME:?请设置 JAVA_HOME（JDK 17）}"
: "${ANDROID_HOME:?请设置 ANDROID_HOME（Android SDK）}"
export PATH="$JAVA_HOME/bin:$PATH"

BT="$ANDROID_HOME/build-tools/35.0.0"
PLATFORM_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
SRC="$PROJECT_DIR/app/src/main"
BUILD="$PROJECT_DIR/build"
OUT_DIR="${OUT_DIR:-$WORKSPACE/deliverables}"
VERSION="1.0.0"
VERSION_CODE=4
OUT_APK="$OUT_DIR/极速整理-v$VERSION.apk"
KEYSTORE="${FASTTIDY_KEYSTORE:-$PROJECT_DIR/keystore/fasttidy.p12}"
: "${FASTTIDY_KS_PASS:?请设置 FASTTIDY_KS_PASS 环境变量作为签名密码}"
KS_ALIAS="${FASTTIDY_KS_ALIAS:-fasttidy}"

rm -rf "$BUILD"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$BUILD/dex" "$OUT_DIR" "$(dirname "$KEYSTORE")"

echo "[1/7] aapt2 compile"
"$BT/aapt2" compile --dir "$SRC/res" -o "$BUILD/res.zip"

echo "[2/7] aapt2 link"
"$BT/aapt2" link \
  -o "$BUILD/unsigned.apk" \
  -I "$PLATFORM_JAR" \
  --manifest "$SRC/AndroidManifest.xml" \
  -R "$BUILD/res.zip" \
  --java "$BUILD/gen" \
  --min-sdk-version 26 \
  --target-sdk-version 35 \
  --version-code "$VERSION_CODE" \
  --version-name "$VERSION" \
  --auto-add-overlay

echo "[3/7] javac"
find "$SRC/java" "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac -encoding UTF-8 -source 11 -target 11 -Xlint:-options \
  -classpath "$PLATFORM_JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"

echo "[4/7] d8"
jar --create --file "$BUILD/classes.jar" -C "$BUILD/classes" .
"$BT/d8" --release --min-api 26 --lib "$PLATFORM_JAR" \
  --output "$BUILD/dex" "$BUILD/classes.jar"

echo "[5/7] package dex"
python - "$BUILD/unsigned.apk" "$BUILD/dex/classes.dex" "$BUILD/withdex.apk" <<'PY'
import sys, zipfile, shutil, os
src, dex, out = sys.argv[1:4]
shutil.copyfile(src, out)
with zipfile.ZipFile(out, 'a', zipfile.ZIP_DEFLATED) as z:
    z.write(dex, 'classes.dex')
print('packaged', out, os.path.getsize(out))
PY

echo "[6/7] zipalign"
"$BT/zipalign" -f -p 4 "$BUILD/withdex.apk" "$BUILD/aligned.apk"

echo "[7/7] sign"
if [ ! -f "$KEYSTORE" ]; then
  keytool -genkeypair -v -storetype PKCS12 -keystore "$KEYSTORE" \
    -alias "$KS_ALIAS" -keyalg RSA -keysize 2048 -validity 10000 \
    -storepass "$FASTTIDY_KS_PASS" -keypass "$FASTTIDY_KS_PASS" \
    -dname "CN=FastTidy, OU=Personal, O=FastTidy, L=Beijing, ST=Beijing, C=CN" >/dev/null 2>&1
fi
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-key-alias "$KS_ALIAS" \
  --ks-pass "pass:$FASTTIDY_KS_PASS" --key-pass "pass:$FASTTIDY_KS_PASS" \
  --min-sdk-version 26 --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
  --out "$OUT_APK" "$BUILD/aligned.apk"

"$BT/apksigner" verify --verbose --print-certs "$OUT_APK" | head -12
ls -lh "$OUT_APK"
