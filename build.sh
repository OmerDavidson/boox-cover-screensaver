#!/bin/sh
# Builds coversaver.apk without Gradle. Needs Android Studio (for its JDK) and SDK build-tools 36 + platform 34.
# Windows/Git Bash paths below; adjust SDK/JAVA_HOME for macOS/Linux.
set -e
cd "$(dirname "$0")"
SDK="$LOCALAPPDATA/Android/Sdk"; BT="$SDK/build-tools/36.0.0"; JAR="$SDK/platforms/android-34/android.jar"
export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"; JBR="$JAVA_HOME/bin"
rm -rf out && mkdir -p out/classes out/dex
"$JBR/javac" --release 8 -nowarn -cp "$JAR" -d out/classes src/dev/coversaver/*.java
"$BT/d8.bat" --min-api 26 --lib "$JAR" --output out/dex $(find out/classes -name '*.class')
"$BT/aapt2.exe" link -I "$JAR" --manifest AndroidManifest.xml -o out/unsigned.apk
"$JBR/jar" uf out/unsigned.apk -C out/dex classes.dex
"$BT/zipalign.exe" -f 4 out/unsigned.apk out/aligned.apk
"$BT/apksigner.bat" sign --ks "$USERPROFILE/.android/debug.keystore" --ks-pass pass:android --out coversaver.apk out/aligned.apk
echo "Built coversaver.apk  (install: adb install -r coversaver.apk)"
