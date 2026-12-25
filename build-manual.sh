#!/bin/bash
# Build release PadmaClean manual dengan SDK tools resmi.
# Kenapa manual: TCP langsung dari Java/Gradle diblokir kebijakan jaringan VM
# ("Other TCP connections is turned off"), cache Gradle lama sudah terhapus,
# jadi Gradle tidak bisa mengunduh plugin. curl diizinkan untuk dependensi.
set -euo pipefail
BASE=$HOME/workspace/padmaclean-apk
TOOL=$HOME/workspace/kingdapin-apk
export JAVA_HOME=$TOOL/jdk17
export PATH=$JAVA_HOME/bin:$PATH
SDK=$TOOL/sdk
BT=$SDK/build-tools/34.0.0
ANDROID_JAR=$SDK/platforms/android-34/android.jar
PROJ=$BASE/project
WORK=$BASE/build-manual
SRC=$PROJ/app/src/main

rm -rf "$WORK"
mkdir -p "$WORK/deps" "$WORK/gen" "$WORK/classes" "$WORK/dex"

# 1. Dependensi Shizuku 13.1.5 dari Maven Central via curl
for a in api provider aidl shared; do
  curl -sfL --max-time 120 -o "$WORK/deps/$a.aar" \
    "https://repo1.maven.org/maven2/dev/rikka/shizuku/$a/13.1.5/$a-13.1.5.aar"
  mkdir -p "$WORK/deps/$a"
  unzip -o -q "$WORK/deps/$a.aar" -d "$WORK/deps/$a"
done
echo "Shizuku AAR api+provider+aidl+shared: $(stat -c%s "$WORK/deps/api.aar") + $(stat -c%s "$WORK/deps/provider.aar") + $(stat -c%s "$WORK/deps/aidl.aar") + $(stat -c%s "$WORK/deps/shared.aar") byte"
# Dependensi runtime androidx.annotation (dari POM Shizuku)
curl -sfL --max-time 60 -o "$WORK/deps/annotation.jar" \
  "https://dl.google.com/dl/android/maven2/androidx/annotation/annotation/1.3.0/annotation-1.3.0.jar" \
  || echo "annotation.jar tidak terunduh (anotasi CLASS-retention, tidak wajib runtime)"
DEPS_CP="$WORK/deps/api/classes.jar:$WORK/deps/provider/classes.jar:$WORK/deps/aidl/classes.jar:$WORK/deps/shared/classes.jar"
DEPS_DEX="$WORK/deps/api/classes.jar $WORK/deps/provider/classes.jar $WORK/deps/aidl/classes.jar $WORK/deps/shared/classes.jar"
if [ -f "$WORK/deps/annotation.jar" ]; then
  DEPS_CP="$DEPS_CP:$WORK/deps/annotation.jar"
  DEPS_DEX="$DEPS_DEX $WORK/deps/annotation.jar"
fi

# 2. Resources + link (R.java + APK tanpa dex)
"$BT/aapt2" compile --dir "$SRC/res" -o "$WORK/compiled.zip"
"$BT/aapt2" link -o "$WORK/unsigned.apk" -I "$ANDROID_JAR" \
  --manifest "$SRC/AndroidManifest.xml" \
  --java "$WORK/gen" \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 11 --version-name 2.0 \
  "$WORK/compiled.zip"

# 3. AIDL UserService Shizuku
"$BT/aidl" -I"$SRC/aidl" -o"$WORK/gen" \
  "$SRC/aidl/id/padmanegara/padmaclean/IShellService.aidl"

# 4. Kompilasi Java
find "$SRC/java" "$WORK/gen" -name '*.java' > "$WORK/sources.txt"
"$JAVA_HOME/bin/javac" -encoding UTF-8 -source 17 -target 17 \
  -cp "$ANDROID_JAR:$DEPS_CP" \
  -d "$WORK/classes" @"$WORK/sources.txt"

# 5. Dex (kode aplikasi + Shizuku api/provider)
"$BT/d8" --lib "$ANDROID_JAR" --min-api 26 --output "$WORK/dex" \
  $(find "$WORK/classes" -name '*.class') $DEPS_DEX

# 6. Masukkan dex, zipalign, tanda tangan release
cp "$WORK/unsigned.apk" "$WORK/with-dex.apk"
(cd "$WORK/dex" && zip -q -X "$WORK/with-dex.apk" classes.dex)
"$BT/zipalign" -f -p 4 "$WORK/with-dex.apk" "$WORK/aligned.apk"

# Password dibaca dari signing.properties (chmod 600), tidak dicetak
KS_PASS=$(grep '^storePassword=' "$BASE/signing.properties" | cut -d= -f2-)
"$BT/apksigner" sign \
  --ks "$BASE/padmaclean-release.jks" \
  --ks-key-alias padmaclean \
  --ks-pass "pass:$KS_PASS" \
  --key-pass "pass:$KS_PASS" \
  --out "$BASE/PadmaClean-v2.0.apk" \
  "$WORK/aligned.apk"
unset KS_PASS
echo "APK jadi: $BASE/PadmaClean-v2.0.apk ($(stat -c%s "$BASE/PadmaClean-v2.0.apk") byte)"

# Gerbang anti-mental v1.1: kelas server Shizuku WAJIB terdefinisi di dex
# (v1.0 mental karena aidl+shared hilang -> NoClassDefFoundError startup).
for cls in "Lmoe/shizuku/server/IShizukuApplication;" "Lmoe/shizuku/server/IShizukuApplication\$Stub;" "Lmoe/shizuku/server/IShizukuService;"; do
  if ! "$BT/dexdump" "$WORK/dex/classes.dex" 2>/dev/null | grep -F "Class descriptor  : '$cls'" > /dev/null; then
    echo "GAGAL QC: kelas $cls tidak terdefinisi di dex" >&2; exit 1
  fi
done
echo "QC dex: kelas moe.shizuku.server lengkap"
