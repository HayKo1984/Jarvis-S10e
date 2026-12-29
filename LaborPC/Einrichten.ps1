$ErrorActionPreference='Stop'
$action=New-ScheduledTaskAction -Execute "$PSScriptRoot\env\Scripts\pythonw.exe" -Argument ('"'+$PSScriptRoot+'\station.py"') -WorkingDirectory $PSScriptRoot
$settings=New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -ExecutionTimeLimit (New-TimeSpan -Minutes 35) -StartWhenAvailable -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
$trigger=New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 2)
$principal=New-ScheduledTaskPrincipal -UserId ([Security.Principal.WindowsIdentity]::GetCurrent().Name) -LogonType Interactive -RunLevel Limited
Register-ScheduledTask -TaskName 'Jarvis USB-Labor' -Principal $principal -Action $action -Trigger $trigger -Settings $settings -Description 'Übungen und geprüfte Webcheck-Adapter mit dem Samsung S10e synchronisieren.' -Force
Start-ScheduledTask -TaskName 'Jarvis USB-Labor'
