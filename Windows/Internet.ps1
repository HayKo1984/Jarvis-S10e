$env:PATH="$PSScriptRoot\adb;$env:PATH"
Set-Location "$PSScriptRoot\gnirehtet-rust-win64"
./gnirehtet.exe run
