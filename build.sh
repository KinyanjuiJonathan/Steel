#!/bin/bash
# Builds Steel.apk. Needs: aapt2, dalvik-exchange, zipalign, apksigner, a JDK, and an android.jar (API 23 or later).
set -e
cd "$(dirname "$0")"
PASS=${STEEL_KEY_PASS:-steel-local}
JAR=${ANDROID_JAR:-/usr/lib/android-sdk/platforms/android-23/android.jar}
rm -rf out/c out/gen out/res.zip out/*.apk out/classes.dex; mkdir -p out/c out/stubs
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -d out/stubs $(find stubs -name "*.java")
aapt2 compile --dir res -o out/res.zip
aapt2 link -I "$JAR" --manifest AndroidManifest.xml --java out/gen -o out/base.apk out/res.zip
javac -nowarn -source 8 -target 8 -bootclasspath "$JAR" -cp out/stubs -d out/c src/app/steel/*.java out/gen/app/steel/R.java
dalvik-exchange --dex --min-sdk-version=26 --output=out/classes.dex out/c
(cd out && zip -q base.apk classes.dex)
zipalign -f 4 out/base.apk out/aligned.apk
[ -f steel.keystore ] || keytool -genkeypair -keystore steel.keystore -storepass "$PASS" -keypass "$PASS" -alias steel \
  -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Steel"
apksigner sign --ks steel.keystore --ks-pass "pass:$PASS" --out out/Steel.apk out/aligned.apk
