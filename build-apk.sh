#!/bin/bash
set -eu
cd "$(dirname "$0")"
: "${ANDROID_HOME:?Set ANDROID_HOME}"
: "${KEYSTORE:?Set KEYSTORE to an existing keystore}"
: "${KS_PASS:?Set KS_PASS to the keystore password}"
b="$ANDROID_HOME/build-tools/35.0.0"
jar="$ANDROID_HOME/platforms/android-35/android.jar"
main="app/src/main"
out="build/manual"
rm -rf "$out"
mkdir -p "$out"/{generated,classes,dex}
unzip -q ort.aar 'jni/*' classes.jar -d "$out"
mv "$out/jni" "$out/lib"
mkdir -p "$out/assets"
cp "$main/assets/"* "$out/assets/"
if [ "${FLAVOR:-lite}" = full ]; then
  cp app/src/full/assets/*.onnx "$out/assets/"
else
  rm -rf "$out/lib/"{armeabi-v7a,x86,x86_64}
fi
sed 's|<manifest xmlns:android=|<manifest package="dev.ahri.gtnhdaily" android:versionCode="5" android:versionName="1.0.0" xmlns:android=|' "$main/AndroidManifest.xml" > "$out/AndroidManifest.xml"
"$b/aapt2" compile --dir "$main/res" -o "$out/res.zip"
"$b/aapt2" link -I "$jar" -A "$out/assets" -o "$out/res.apk" --manifest "$out/AndroidManifest.xml" --java "$out/generated" --min-sdk-version 26 --target-sdk-version 35 "$out/res.zip"
java -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 -source 8 -target 8 -bootclasspath "$jar:$b/core-lambda-stubs.jar" -cp "$out/classes.jar" -d "$out/classes" $(find "$main/java" "$out/generated" -name '*.java')
"$b/d8" --release --lib "$jar" --min-api 26 --output "$out/dex" "$out/classes.jar" $(find "$out/classes" -name '*.class')
(cd "$out/dex" && zip -q ../res.apk classes.dex)
(cd "$out" && zip -qr res.apk lib)
"$b/zipalign" -f -P 16 4 "$out/res.apk" "$out/aligned.apk"
"$b/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out "$out/GTNH-Daily.apk" "$out/aligned.apk"
"$b/apksigner" verify --verbose "$out/GTNH-Daily.apk"
