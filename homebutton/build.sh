#!/bin/bash
# Builds the beacon Home button helper (HomeButton.apk). launcher/build.sh runs this and bundles the result in
# beacon's assets, so beacon can install it on the TV itself. Same needs and variables as launcher/build.sh.
set -e
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
BTV="${BUILD_TOOLS:-$(ls "$SDK/build-tools" | sort -V | tail -1)}"
BT="$SDK/build-tools/$BTV"
JAR="$SDK/platforms/android-30/android.jar"
[ -f "$JAR" ] || JAR="$(ls -d "$SDK"/platforms/android-3*/android.jar | sort -V | tail -1)"
# The helper has its own version: beacon updates it on the TV when the bundled one is newer, so only raise this
# (and NuvioBeaconInstaller.HOME_BUTTON_VERSION) when the helper itself changes.
VC=1002; VN="2"
KS="${KEYSTORE:-../launcher/kit.keystore}"; KP="${KEYSTORE_PASS:-horizonkit}"
rm -rf build && mkdir -p build/res build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res/res.zip
"$BT/aapt2" link -I "$JAR" --manifest AndroidManifest.xml -o build/base.apk build/res/res.zip \
    --java build/gen --min-sdk-version 26 --target-sdk-version 35 --version-code "$VC" --version-name "$VN" --auto-add-overlay
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$JAR" -classpath "$JAR" \
    -d build/classes $(find src build/gen -name '*.java')
java -cp "$BT/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 26 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')
cp build/base.apk build/unsigned.apk
(cd build/dex && zip -q -j ../unsigned.apk classes.dex)
"$BT/zipalign" -f -p 4 build/unsigned.apk build/aligned.apk
java -jar "$BT/lib/apksigner.jar" sign --ks "$KS" --ks-pass "pass:$KP" --key-pass "pass:$KP" \
    --out build/HomeButton.apk build/aligned.apk
ls -la build/HomeButton.apk
