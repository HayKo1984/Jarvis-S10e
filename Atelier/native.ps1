param([switch]$Dream)
$ErrorActionPreference='Stop'
$tool='android-ndk-r27c/toolchains/llvm/prebuilt/windows-x86_64/bin'
$dest='bin';New-Item -ItemType Directory -Force $dest |Out-Null
$lib=(Get-ChildItem -Directory -Filter 'mnn_*android*')[0].FullName+'\arm64-v8a'
foreach($n in 'libMNN.so','libc++_shared.so'){Copy-Item "$lib/$n" $dest}
Copy-Item ../Lernmodus/lib/arm64-v8a/libonnxruntime.so $dest
$params=@('--target=aarch64-linux-android29','-std=c++17','-O2','-fPIE','-pie','-I.','-Iheaders','paint.cpp','-Lbin','-Wl,-rpath,$ORIGIN','-Wl,-z,max-page-size=16384')
if($Dream){$params+=@('-DDREAM','-lonnxruntime','-o','bin/libdream.so')}
else{$params+=@('-lMNN','-o','bin/libpaint.so')}
& "$tool/clang++.exe" @params
if($LASTEXITCODE){throw 'compile failed'}

