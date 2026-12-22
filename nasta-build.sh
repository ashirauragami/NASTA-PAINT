#!/usr/bin/env bash
set -eo pipefail
mkdir -p "$HOME/storage/downloads/NASTA-PAINT"
export JAVA_HOME=$PREFIX/lib/jvm/java-17-openjdk
[ -x "$JAVA_HOME/bin/javac" ] || { echo "JDK 17 absent"; exit 1; }
export PATH="$JAVA_HOME/bin:$PATH"
cd "$(dirname "$0")/app"
M=src/main; B=$HOME/nasta-build
AJ=$ANDROID_HOME/platforms/android-34/android.jar; [ -f "$AJ" ] || AJ=$(ls -d $ANDROID_HOME/platforms/android-* | sort -V | tail -1)/android.jar; echo "android.jar: $AJ"
VC=$(gh run list -L 1 --json number -q '.[0].number' 2>/dev/null || echo 1)
rm -rf $B; mkdir -p $B/gen $B/cls
if grep -q 'package=' $M/AndroidManifest.xml; then cp $M/AndroidManifest.xml $B/AndroidManifest.xml
else sed '0,/<manifest/s//<manifest package="com.virtixstudio.nastapaint"/' $M/AndroidManifest.xml > $B/AndroidManifest.xml; fi
echo "[1/7] Ressources (aapt2 compile)"
aapt2 compile --dir $M/res -o $B/res.zip
echo "[2/7] Liaison + R.java (aapt2 link)"
aapt2 link -o $B/base.apk -I $AJ --manifest $B/AndroidManifest.xml -R $B/res.zip -A $M/assets \
  --java $B/gen --custom-package com.virtixstudio.nastapaint \
  --rename-manifest-package com.nastapaint.virtixstudio \
  --min-sdk-version 28 --target-sdk-version 34 --version-code $VC --version-name 2.0.9 --auto-add-overlay
echo "[3/7] Compilation Java (javac)"
javac --release 8 -g:none -XDstringConcat=inline -encoding UTF-8 -nowarn -classpath $AJ -d $B/cls $(find $M/java $B/gen -name '*.java') 2>&1 | head -20
echo "[4/7] Conversion en dex (d8)"
d8 --release --min-api 28 --lib $AJ --output $B $(find $B/cls -name '*.class')
echo "[5/7] Ajout de classes.dex"
(cd $B && zip -qj base.apk classes.dex)
echo "[6/7] Alignement (zipalign)"
zipalign -f -p 4 $B/base.apk $B/aligned.apk
echo "[7/7] Signature (apksigner)"
apksigner sign --ks nasta.keystore --ks-pass pass:nastapaint --key-pass pass:nastapaint --ks-key-alias nasta --out "$HOME/storage/downloads/NASTA-PAINT/NASTA-PAINT.apk" $B/aligned.apk
echo "OK -> Download/NastaPaint-local.apk"

# nettoyage APK
D="$HOME/storage/downloads"
find "$D/" -maxdepth 1 -iname 'nasta*.apk' -delete
find "$D/NASTA-PAINT/" -maxdepth 1 -name '*.apk' ! -name 'NASTA-PAINT.apk' -delete
echo "APK : Download/NASTA-PAINT/NASTA-PAINT.apk"
