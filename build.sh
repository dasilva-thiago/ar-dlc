#!/bin/bash
# Compila sem Gradle. Ubuntu: apt install aapt apksigner dalvik-exchange zipalign android-sdk-platform-23 openjdk-21-jdk
set -e
cd "$(dirname "$0")"
JAR=/usr/lib/android-sdk/platforms/android-23/android.jar
M=app/src/main; O=build; rm -rf $O; mkdir -p $O/cls
javac -nowarn -source 8 -target 8 -encoding UTF-8 -bootclasspath $JAR -d $O/cls $(find $M/java -name '*.java')
dalvik-exchange --dex --min-sdk-version=24 --output=$O/classes.dex $O/cls
aapt package -f -M $M/AndroidManifest.xml -S $M/res -I $JAR -0 arsc -F $O/u.apk
(cd $O && aapt add u.apk classes.dex)
zipalign -f 4 $O/u.apk $O/a.apk
[ -f debug.keystore ] || keytool -genkeypair -keystore debug.keystore -storepass android -keypass android -alias debug -dname "CN=Debug" -keyalg RSA -keysize 2048 -validity 10000
apksigner sign --ks debug.keystore --ks-pass pass:android --out ArElgin.apk $O/a.apk
apksigner verify --verbose --min-sdk-version 24 ArElgin.apk
