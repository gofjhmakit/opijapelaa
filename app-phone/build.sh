#!/bin/bash
# Build + sign the "Opi ja pelaa" PHONE APK: a self-contained, fully offline app
# with the whole kids-hub bundled inside (assets/www/), loaded from
# file:///android_asset/. Unlike app/build.sh (the Acer build) nothing is pushed
# to an SD card and no storage permission is used.
#
# SDK levels are variables so one script serves any phone:
#   MINSDK=19 TARGETSDK=34 bash app-phone/build.sh
set -e
cd "$(cd "$(dirname "$0")" && pwd)"      # .../opijapelaa/app-phone
APPDIR="$(cd .. && pwd)"                   # .../opijapelaa

MINSDK="${MINSDK:-19}"                      # Android 4.4+ (safe floor; overridden per device)
TARGETSDK="${TARGETSDK:-34}"                # modern target (>=23 so Android 14 will install it)

SDK=/opt/homebrew/share/android-commandlinetools
BT="$SDK/build-tools/36.0.0"
ANDJAR="$SDK/platforms/android-36/android.jar"
AAPT2="$BT/aapt2"
ZIPALIGN="$BT/zipalign"
APKSIGNER="$BT/apksigner"

# locate a JDK that supports -source/-target 8
JBIN=""
for c in /opt/homebrew/opt/openjdk@11 /opt/homebrew/opt/openjdk@21 /opt/homebrew/opt/openjdk; do
  [ -x "$c/bin/javac" ] && { JBIN="$c/bin"; break; }
done
JAVAC="${JBIN:+$JBIN/}javac"
echo "JAVAC=$JAVAC  MINSDK=$MINSDK  TARGETSDK=$TARGETSDK"

rm -rf build gen obj assets
mkdir -p build gen obj assets/www

echo "== stage kids-hub into assets/www =="
# The raw, known-good hub the tablet runs. Everything is relative; loads from file://.
rsync -a --exclude ".DS_Store" "$APPDIR/kids-hub/" assets/www/

echo "== aapt2 compile res (reuse the Acer build's icons) =="
"$AAPT2" compile --dir "$APPDIR/app/res" -o build/res.zip

echo "== aapt2 link (bundle assets via -A) =="
"$AAPT2" link -o build/base.apk -I "$ANDJAR" \
  --manifest AndroidManifest.xml --java gen \
  --min-sdk-version "$MINSDK" --target-sdk-version "$TARGETSDK" \
  -A assets \
  build/res.zip

echo "== javac =="
"$JAVAC" -classpath "$ANDJAR" -source 8 -target 8 -d obj $(find src gen -name '*.java')

echo "== d8 =="
d8 --min-api "$MINSDK" --lib "$ANDJAR" --output build $(find obj -name '*.class')

echo "== add classes.dex =="
cp build/base.apk build/app-unsigned.apk
(cd build && zip -j -q app-unsigned.apk classes.dex)

echo "== zipalign =="
"$ZIPALIGN" -f 4 build/app-unsigned.apk build/app-aligned.apk

echo "== sign (reuse ../app/debug.keystore) =="
"$APKSIGNER" sign --ks "$APPDIR/app/debug.keystore" --ks-pass pass:android --key-pass pass:android \
  --min-sdk-version "$MINSDK" --v1-signing-enabled true --v2-signing-enabled true \
  --out build/opi-ja-pelaa-phone.apk build/app-aligned.apk

echo "BUILD_OK"
ls -l build/opi-ja-pelaa-phone.apk
