set -eo pipefail
cd "$(dirname "$0")/app"
M=src/main; B=$HOME/nasta-build
AJ=$(ls -d $ANDROID_HOME/platforms/android-* | sort -V | tail -1)/android.jar
VC=$(gh run list -L 1 --json number -q '.[0].number' 2>/dev/null || echo 1)
rm -rf $B; mkdir -p $B/gen $B/cls
if grep -q 'package=' $M/AndroidManifest.xml; then cp $M/AndroidManifest.xml $B/AndroidManifest.xml
else sed '0,/<manifest/s//<manifest package="com.virtixstudio.nastapaint"/' $M/AndroidManifest.xml > $B/AndroidManifest.xml; fi
aapt2 compile --dir $M/res -o $B/res.zip
aapt2 link -o $B/base.apk -I $AJ --manifest $B/AndroidManifest.xml -R $B/res.zip -A $M/assets \
  --java $B/gen --custom-package com.virtixstudio.nastapaint \
  --rename-manifest-package com.nastapaint.virtixstudio \
  --min-sdk-version 28 --target-sdk-version 34 --version-code $VC --version-name 2.0.9 --auto-add-overlay
javac --release 17 -encoding UTF-8 -nowarn -classpath $AJ -d $B/cls $(find $M/java $B/gen -name '*.java') 2>&1 | head -20
d8 --release --min-api 28 --lib $AJ --output $B $(find $B/cls -name '*.class')
(cd $B && zip -qj base.apk classes.dex)
zipalign -f -p 4 $B/base.apk $B/aligned.apk
apksigner sign --ks nasta.keystore --ks-pass pass:nastapaint --key-pass pass:nastapaint --ks-key-alias nasta --out $HOME/storage/downloads/NastaPaint-local.apk $B/aligned.apk
echo "OK -> Download/NastaPaint-local.apk"
