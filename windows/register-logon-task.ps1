# Run as administrator, after placing the application in an administrator-owned directory.
# This script registers a task for an existing account. It does not change accounts.
#Requires -RunAsAdministrator
param(
    [Parameter(Mandatory)][string]$User,
    [Parameter(Mandatory)][string]$Executable,
    [switch]$Remove,
    [switch]$SaveOnly,
    [string]$SettingsBlob
)
$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'check-runtime.ps1')
$client = Get-Item -LiteralPath $Executable
if ($client.PSIsContainer -or $client.Name -ine 'timer-lock-windows.exe') {
    throw 'Register the fixed client path ending in timer-lock-windows.exe.'
}
$program = $client.FullName
$directory = Split-Path -Parent $program
$config = Join-Path $directory 'client.json'
if (!$SettingsBlob -and !(Test-Path -LiteralPath $config -PathType Leaf)) {
    throw 'client.json is missing beside the executable.'
}
$sid = ([System.Security.Principal.NTAccount]::new($User)).Translate(
    [System.Security.Principal.SecurityIdentifier]).Value
$task = @{
    TaskName = "Remote Timer Lock - $sid"
    Action = New-ScheduledTaskAction -Execute $program -WorkingDirectory $directory
    Trigger = @(
        New-ScheduledTaskTrigger -AtLogOn -User $User
        New-ScheduledTaskTrigger -Once -At (Get-Date).AddMinutes(1) -RepetitionInterval (New-TimeSpan -Minutes 1)
    )
    Principal = New-ScheduledTaskPrincipal -UserId $User -LogonType Interactive -RunLevel Limited
    Settings = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -ExecutionTimeLimit ([TimeSpan]::Zero) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
    Description = 'Open the Timer Lock client in the managed user session.'
}
$temp = $config + '.' + [guid]::NewGuid().ToString('N')
$backup = $temp + '.bak'
$written = $false
try {
    if ($SettingsBlob) {
        $bytes = [Convert]::FromBase64String($SettingsBlob)
        if ($bytes.Length -lt 64 -or $bytes.Length -gt 12000) { throw 'Invalid settings.' }
        $json = @{ protectedSettings = $SettingsBlob } | ConvertTo-Json -Compress
        [IO.File]::WriteAllText($temp, $json)
        if ([IO.File]::Exists($config)) { [IO.File]::Replace($temp, $config, $backup) }
        else { [IO.File]::Move($temp, $config) }
        $written = $true
    }
    if ($Remove) {
        if (Get-ScheduledTask -TaskPath '\' | Where-Object { $_.TaskName -eq $task.TaskName }) {
            Unregister-ScheduledTask -TaskName $task.TaskName -TaskPath '\' -Confirm:$false
        }
    } elseif (!$SaveOnly) {
        Register-ScheduledTask @task -Force
    }
} catch {
    if ($written) {
        if ([IO.File]::Exists($backup)) { [IO.File]::Replace($backup, $config, $temp) }
        else { [IO.File]::Delete($config) }
    }
    throw
} finally {
    [IO.File]::Delete($temp)
}
[IO.File]::Delete($backup)
