#!/bin/bash
# Runs inside the container: installs SDK (cached in /sdk volume) and builds the APK.
set -euo pipefail
export SDK=/sdk BT=/sdk/build-tools/34.0.0 JAR=/sdk/platforms/android-34/android.jar
command -v zip >/dev/null || { apt-get update -qq && apt-get install -y -qq zip unzip wget >/dev/null; }
if [ ! -f "$JAR" ]; then
  cd /tmp && wget -q https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
  unzip -q commandlinetools-linux-11076708_latest.zip
  (yes || true) | ./cmdline-tools/bin/sdkmanager --sdk_root=$SDK --licenses >/dev/null || true
  ./cmdline-tools/bin/sdkmanager --sdk_root=$SDK "platforms;android-34" "build-tools;34.0.0" >/dev/null
fi
cd /app && rm -rf build && mkdir -p build/classes build/dex
$BT/aapt2 link -o build/base.apk -I $JAR --manifest AndroidManifest.xml \
  --min-sdk-version 29 --target-sdk-version 34 --version-code 1 --version-name 1.0
javac -encoding UTF-8 --release 8 -classpath $JAR \
  -d build/classes $(find src -name '*.java')
$BT/d8 --release --min-api 29 --lib $JAR --output build/dex $(find build/classes -name '*.class')
(cd build/dex && zip -q ../base.apk classes.dex)
$BT/zipalign -f 4 build/base.apk build/aligned.apk
[ -f release.keystore ] || keytool -genkeypair -keystore release.keystore -alias app \
  -storepass dnsswitch -keypass dnsswitch -keyalg RSA -keysize 2048 -validity 10000 \
  -dname "CN=DNS Switch" >/dev/null 2>&1
$BT/apksigner sign --ks release.keystore --ks-pass pass:dnsswitch --out DnsSwitch.apk build/aligned.apk
$BT/apksigner verify DnsSwitch.apk && echo BUILD_OK
