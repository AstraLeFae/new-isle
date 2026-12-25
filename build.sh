#!/bin/bash
# Сборка APK без Gradle: aapt2 -> javac -> d8 -> zipalign -> apksigner
set -e; cd "$(dirname "$0")"; SDK=/root/android-sdk; JAR=$SDK/p36/android-36/android.jar
rm -rf out; mkdir -p out/cls
aapt2 compile --dir res -o out/res.zip
aapt2 link -I $SDK/platform-34-ext7_r03/android.jar --manifest AndroidManifest.xml -o out/u.apk out/res.zip --java out/gen
javac -nowarn -Xlint:-options -encoding UTF-8 -source 17 -target 17 -cp $JAR -d out/cls $(find src out/gen -name '*.java')
java -Xmx1g -cp $SDK/r8.jar com.android.tools.r8.D8 --release --min-api 33 --lib $JAR --output out $(find out/cls -name '*.class')
(cd out && python3 -c "import zipfile;z=zipfile.ZipFile('u.apk','a',zipfile.ZIP_DEFLATED);z.write('classes.dex')")
zipalign -f -p 4 out/u.apk out/a.apk
[ -f key.jks ] || { (umask 077; head -c 24 /dev/urandom | base64 | tr -d '/+=\n' > key.pass); keytool -genkeypair -keystore key.jks -storepass:file key.pass -alias k -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Island; chmod 600 key.jks; }
apksigner sign --ks key.jks --ks-pass file:key.pass --out Island.apk out/a.apk
apksigner verify Island.apk && ls -l Island.apk
