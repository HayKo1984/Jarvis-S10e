$ErrorActionPreference="Stop"
$PSNativeCommandUseErrorActionPreference=$true
$sdk="$env:LOCALAPPDATA\JarvisSDK"; $bt="$sdk\android-15";$api="$sdk\android-35\android.jar";$key="$sdk\learning-debug.jks"
javac -encoding UTF-8 --release 11 -cp "$api;../../Lernmodus/obj;../../Lernmodus/deps/vosk/classes.jar;../../Lernmodus/deps/jna/classes.jar;../../Lernmodus/deps/okhttp-3.14.9.jar;../../Lernmodus/deps/okio-1.17.5.jar;../../Lernmodus/deps/jsoup-1.18.3.jar" -d bench/classes bench/MuseTest.java
jar cf bench/test.jar -C bench/classes .
& "$bt\d8.bat" --lib $api --classpath ../../Lernmodus/code.jar --min-api 29 --output bench/dex bench/test.jar
& "$bt\aapt2.exe" link -I $api --manifest bench/AndroidManifest.xml -A bench/assets -o bench/base.apk
jar uf bench/base.apk -C bench/dex classes.dex
& "$bt\zipalign.exe" -f 4 bench/base.apk bench/aligned.apk
& "$bt\apksigner.bat" sign --ks $key --ks-pass pass:android --out bench/test.apk bench/aligned.apk


