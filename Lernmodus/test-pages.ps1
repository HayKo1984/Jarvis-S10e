$cp="obj;deps/jsoup-1.18.3.jar;deps/okhttp-3.14.9.jar;deps/okio-1.17.5.jar;$env:LOCALAPPDATA\JarvisSDK\android-35\android.jar"
javac -encoding UTF-8 --release 11 -cp $cp -d tests Pages.java PageTest.java
if($LASTEXITCODE -eq 0){java -cp "tests;$cp" de.jarvis.lernmodus.PageTest}
