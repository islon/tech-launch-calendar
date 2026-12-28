#!/usr/bin/env bash
# 构建 AIDO 科技日程 APK（不依赖 Gradle，直接用 aapt2 + javac + d8 + apksigner）
set -euo pipefail

HERE="$(cd "$(dirname "$0")" && pwd)"
REPO="$(cd "$HERE/.." && pwd)"

SDK="${ANDROID_SDK_ROOT:-/home/user/android-sdk}"
BT="$SDK/build-tools/34.0.0"
PLATFORM="$SDK/platforms/android-35/android.jar"
JAVA_HOME="${JAVA_HOME:-/home/user/.toolchain/jdk-17.0.21.1+2}"
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

BUILD="$HERE/build"
OUT="$HERE/out"
KS="$HERE/keystore/aido.keystore"
KS_PASS="aido2027"
KS_ALIAS="aido"

echo "== 0. 准备内置数据 =="
mkdir -p "$HERE/app/src/main/assets"
python3 - "$REPO" "$HERE" <<'PY'
import json, sys, shutil, os
repo, here = sys.argv[1], sys.argv[2]
src = os.path.join(repo, 'data', 'events.json')
dst = os.path.join(here, 'app', 'src', 'main', 'assets', 'events.json')
data = json.load(open(src, encoding='utf-8'))
keep = []
for e in data:
    keep.append({
        'id': e.get('id'), 'title': e.get('title'), 'category': e.get('category'),
        'start': e.get('start'), 'end': e.get('end'), 'all_day': e.get('all_day', True),
        'status': e.get('status'), 'location': e.get('location', ''),
        'sources': (e.get('sources') or [])[:1],
    })
json.dump(keep, open(dst, 'w', encoding='utf-8'), ensure_ascii=False, separators=(',', ':'))
print('  bundled events:', len(keep))
ics = os.path.join(repo, 'dist', 'all.ics')
if os.path.exists(ics):
    shutil.copy(ics, os.path.join(here, 'app', 'src', 'main', 'assets', 'all.ics'))
PY

echo "== 1. 清理 =="
rm -rf "$BUILD"
mkdir -p "$BUILD/res" "$BUILD/classes" "$BUILD/gen" "$BUILD/dex" "$OUT"

echo "== 2. 编译资源 =="
"$BT/aapt2" compile --dir "$HERE/app/src/main/res" -o "$BUILD/res.zip"

echo "== 3. 链接资源 + 生成 R.java =="
"$BT/aapt2" link \
  -o "$BUILD/app-unaligned.apk" \
  -I "$PLATFORM" \
  --manifest "$HERE/AndroidManifest.xml" \
  -R "$BUILD/res.zip" \
  -A "$HERE/app/src/main/assets" \
  --auto-add-overlay \
  --java "$BUILD/gen"

echo "== 4. 编译 Java =="
SRCS=$(find "$HERE/app/src/main/java" "$BUILD/gen" -name '*.java')
javac -encoding UTF-8 -source 11 -target 11 -nowarn \
  -classpath "$PLATFORM" \
  -d "$BUILD/classes" \
  $SRCS 2>&1 | grep -v "^warning:" | grep -v "^Note:" || true

echo "== 5. dex =="
CLASSES=$(find "$BUILD/classes" -name '*.class')
"$BT/d8" --release --lib "$PLATFORM" --min-api 24 --output "$BUILD/dex" $CLASSES

echo "== 6. 打包 classes.dex =="
python3 - "$BUILD/app-unaligned.apk" "$BUILD/dex/classes.dex" <<'PY'
import sys, zipfile, shutil
apk, dex = sys.argv[1], sys.argv[2]
tmp = apk + '.tmp'
with zipfile.ZipFile(apk) as zin, zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        zout.writestr(item, zin.read(item.filename))
    zout.write(dex, 'classes.dex')
shutil.move(tmp, apk)
print('  classes.dex added')
PY

echo "== 7. zipalign =="
"$BT/zipalign" -p -f 4 "$BUILD/app-unaligned.apk" "$BUILD/app-aligned.apk"

echo "== 8. 签名 =="
if [ ! -f "$KS" ]; then
  mkdir -p "$HERE/keystore"
  keytool -genkeypair -keystore "$KS" -alias "$KS_ALIAS" -keyalg RSA -keysize 2048 \
    -validity 12000 -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -dname "CN=AIDO Tech Calendar, O=islon, C=CN" >/dev/null 2>&1
  echo "  generated keystore"
fi
"$BT/apksigner" sign --ks "$KS" --ks-pass "pass:$KS_PASS" --key-pass "pass:$KS_PASS" \
  --ks-key-alias "$KS_ALIAS" \
  --out "$OUT/AIDO-TechCalendar-1.0.0.apk" "$BUILD/app-aligned.apk"

echo "== 9. 校验 =="
"$BT/apksigner" verify --print-certs "$OUT/AIDO-TechCalendar-1.0.0.apk" | head -4
"$BT/aapt2" dump badging "$OUT/AIDO-TechCalendar-1.0.0.apk" | head -4
ls -lh "$OUT/AIDO-TechCalendar-1.0.0.apk"
echo "== done =="
