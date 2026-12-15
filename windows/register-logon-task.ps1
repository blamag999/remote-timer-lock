# Run as administrator, after placing the application in an administrator-owned directory.
# This script registers a task for an existing account. It does not change accounts.
#Requires -RunAsAdministrator
param(
    [Parameter(Mandatory)][string]$User,
    [Parameter(Mandatory)][string]$Executable
)
$ErrorActionPreference = 'Stop'
& (Join-Path $PSScriptRoot 'check-runtime.ps1')
$client = Get-Item -LiteralPath $Executable
if ($client.PSIsContainer -or $client.Name -ine 'timer-lock-windows.exe') {
    throw 'Register the fixed client path ending in timer-lock-windows.exe.'
}
$program = $client.FullName
$directory = Split-Path -Parent $program
if (!(Test-Path -LiteralPath (Join-Path $directory 'client.json') -PathType Leaf)) {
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
Register-ScheduledTask @task
