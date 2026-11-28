#!/usr/bin/env bash
# Bisiklet launcher'ı Gradle olmadan derler: aapt2 + javac + d8 + apksigner
set -euo pipefail
cd "$(dirname "$0")"
SDK=${ANDROID_HOME:-/opt/android-sdk}
BT=$SDK/build-tools/37.0.0
AJ=$SDK/platforms/android-37.0/android.jar

rm -rf out && mkdir -p out/classes
"$BT/aapt2" compile --dir res -o out/res.zip
"$BT/aapt2" link -o out/base.apk -I "$AJ" --manifest AndroidManifest.xml -R out/res.zip --auto-add-overlay \
  --min-sdk-version 29 --target-sdk-version 34 --version-code "${VC:-1}" --version-name "1.${VC:-1}"
javac -nowarn -Xlint:-options -encoding UTF-8 -source 8 -target 8 -bootclasspath "$AJ" -classpath "$BT/core-lambda-stubs.jar" \
  -d out/classes $(find src -name '*.java')
"$BT/d8" --release --min-api 29 --lib "$AJ" --output out $(find out/classes -name '*.class')
cp out/base.apk out/unsigned.apk
(cd out && zip -qj unsigned.apk classes.dex)
"$BT/zipalign" -f 4 out/unsigned.apk out/aligned.apk
if [ ! -f key.jks ]; then
  keytool -genkeypair -keystore key.jks -storepass android -keypass android -alias bisiklet \
    -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Bisiklet Launcher" >/dev/null 2>&1
fi
"$BT/apksigner" sign --ks key.jks --ks-pass pass:android --ks-key-alias bisiklet \
  --out out/bisiklet-launcher.apk out/aligned.apk
echo "OK: out/bisiklet-launcher.apk"
