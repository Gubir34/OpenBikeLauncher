#!/usr/bin/env bash
# Bisiklet launcher'ı Gradle olmadan derler: aapt2 + javac + d8 + apksigner
#
# Ortam değişkenleri (hepsi isteğe bağlı):
#   ANDROID_HOME   Android SDK (varsayılan /opt/android-sdk)
#   VC             sürüm kodu (varsayılan: 100 + git commit sayısı)
#   KEYSTORE       imza anahtarı dosyası (varsayılan key.jks; yoksa üretilir)
#   KEYSTORE_PASS  anahtar deposu parolası (varsayılan android)
#   KEY_ALIAS      anahtar adı (varsayılan bisiklet)
#   KEY_PASS       anahtar parolası (varsayılan KEYSTORE_PASS)
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/opt/android-sdk}
BT=$SDK/build-tools/37.0.0
AJ=$SDK/platforms/android-37.0/android.jar

if [ -z "${VC:-}" ]; then
  VC=$((100 + $(git rev-list --count HEAD 2>/dev/null || echo 0)))
fi
export KEYSTORE=${KEYSTORE:-key.jks}
export KEYSTORE_PASS=${KEYSTORE_PASS:-android}
export KEY_ALIAS=${KEY_ALIAS:-bisiklet}
export KEY_PASS=${KEY_PASS:-$KEYSTORE_PASS}

rm -rf out && mkdir -p out/classes
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$AJ" --manifest AndroidManifest.xml -R out/res.zip --auto-add-overlay \
  --min-sdk-version 29 --target-sdk-version 34 --version-code "$VC" --version-name "1.$VC"
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" -classpath "$BT/core-lambda-stubs.jar" \
  -d out/classes $(find src -name '*.java')
"$BT/d8" --release --min-api 29 --lib "$AJ" --output out $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk
(cd out && zip -qj unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
if [ ! -f "$KEYSTORE" ]; then
  echo "Uyarı: $KEYSTORE yok, yeni imza anahtarı üretiliyor (bu APK eski imzalı sürümün üstüne kurulamaz)" >&2
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KEYSTORE_PASS" -keypass "$KEY_PASS" -alias "$KEY_ALIAS" \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Bisiklet Launcher" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --ks-key-alias "$KEY_ALIAS" --key-pass env:KEY_PASS \
  --out out/bisiklet-launcher.apk out/aligned.apk
echo "OK: out/bisiklet-launcher.apk (versionCode $VC)"
