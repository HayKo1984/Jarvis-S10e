$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
$sdk="$env:LOCALAPPDATA\JarvisSDK"
$bt="$sdk\android-15"
$api="$sdk\android-35\android.jar"
function Invoke-BuildTool($tool,[string[]]$params) {
 & $tool @params
 if($LASTEXITCODE -ne 0){throw "$tool failed"}
}
New-Item -ItemType Directory -Force obj | Out-Null
Invoke-BuildTool javac @('-encoding','UTF-8','--release','11','-classpath',"$api;deps/vosk/classes.jar;deps/jna/classes.jar;deps/kotlin21.jar;deps/sherpa/classes.jar;deps/jsoup-1.18.3.jar;deps/okhttp-3.14.9.jar;deps/okio-1.17.5.jar",'-d','obj','Main.java','Growth.java','Team.java','Forge.java','Portfolio.java','LabAdapter.java','Station.java','Campus.java','Faculty.java','Expertise.java','Atelier.java','Care.java','ImageTokens.java','MobileFit.java','Recall.java','Practice.java','Studio.java','TaskDirector.java','Workpad.java','Plan.java','Problem.java','Choice.java','Deduction.java','Strategy.java','Composition.java','StrategyLesson.java','PlanLesson.java','NumberWords.java','ReplyFormat.java','StructuredSkills.java','NumericSkills.java','Review.java','Rules.java','Speech.java','Wake.java','Tools.java','Voice.java','CloudSpeech.java','Weather.java','Kids.java','Dictation.java','Brain.java','LocalModels.java','LiquidVoice.java','LocalPanel.java','Teaching.java','Goals.java','Academy.java','Reflection.java','Coaching.java','Curriculum.java','Metrics.java','Skills.java','IntentModel.java','Research.java','Groki.java','WebSearch.java','Pages.java','Knowledge.java','Nvidia.java','Providers.java','Pairing.java','Routing.java','Agent.java','Reasoning.java','Orders.java','Outing.java','Control.java','Desk.java','Study.java','Learning.java','Lesson.java','Orb.java','Workshop.java','Documents.java','Dashboard.java','Workflows.java','Conversation.java')
Invoke-BuildTool jar @('cf','code.jar','-C','obj','de')
Invoke-BuildTool "$bt\d8.bat" @('--lib',$api,'--min-api','29','--output','obj','code.jar','deps/vosk/classes.jar','deps/jna/classes.jar','deps/kotlin21.jar','deps/sherpa/classes.jar','deps/jsoup-1.18.3.jar','deps/okhttp-3.14.9.jar','deps/okio-1.17.5.jar')
Invoke-BuildTool "$bt\aapt2.exe" @('compile','--dir','res','-o','res.zip')
Invoke-BuildTool "$bt\aapt2.exe" @('link','res.zip','-I',$api,'--manifest','AndroidManifest.xml','-o','base.apk')
Invoke-BuildTool python @('package_assets.py')
Invoke-BuildTool "$bt\zipalign.exe" @('-f','4','base.apk','aligned.apk')
$key="$sdk\learning-debug.jks"
if(!(Test-Path $key)){Invoke-BuildTool keytool @('-genkeypair','-keystore',$key,'-alias','debug','-keyalg','RSA','-validity','3650','-storepass','android','-keypass','android','-dname','CN=Android Debug')}
Invoke-BuildTool "$bt\apksigner.bat" @('sign','--ks',$key,'--ks-pass','pass:android','--out','Jarvis-Lernmodus.apk','aligned.apk')
Invoke-BuildTool "$bt\apksigner.bat" @('verify','Jarvis-Lernmodus.apk')


















