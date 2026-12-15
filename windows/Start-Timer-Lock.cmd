@echo off
setlocal
pushd "%~dp0" || exit /b 1
set "ps=%SystemRoot%\System32\WindowsPowerShell\v1.0\powershell.exe"
"%ps%" -NoProfile -File ".\check-runtime.ps1" >nul 2>&1
if errorlevel 1 (
    echo Timer Lock needs Microsoft .NET Desktop Runtime 8 x64.
    choice /M "Install with Windows Package Manager"
    if errorlevel 2 exit /b 1
    "%LOCALAPPDATA%\Microsoft\WindowsApps\winget.exe" install --id Microsoft.DotNet.DesktopRuntime.8 --exact --architecture x64 --source winget
    "%ps%" -NoProfile -File ".\check-runtime.ps1"
    if errorlevel 1 (
        start "" "https://dotnet.microsoft.com/download/dotnet/8.0"
        pause
        exit /b 1
    )
)
start "" "%~dp0timer-lock-windows.exe"
popd
