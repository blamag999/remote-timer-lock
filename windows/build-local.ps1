$ErrorActionPreference = 'Stop'
if ($env:OS -ne 'Windows_NT' -or ![Environment]::Is64BitOperatingSystem) { throw 'Windows x64 required.' }
$root = Split-Path -Parent $PSScriptRoot
$work = Join-Path ([IO.Path]::GetTempPath()) ('rtl-lite-' + [guid]::NewGuid().ToString('N'))
try {
    $build = Join-Path $work 'build'
    $package = Join-Path $work 'package'
    $zip = Join-Path $work 'test-only.zip'
    New-Item -ItemType Directory -Path $package -Force | Out-Null
    dotnet build (Join-Path $PSScriptRoot 'TimerLock.Windows.csproj') -c Release -o $build
    if ($LASTEXITCODE -ne 0) { throw 'Release build failed.' }
    $testBuild = Join-Path $work 'tests'
    dotnet build (Join-Path $PSScriptRoot 'tests/TimerLock.Windows.Tests.csproj') -c Release -o $testBuild
    if ($LASTEXITCODE -ne 0) { throw 'Local test build failed.' }
    & (Join-Path $testBuild 'TimerLock.Windows.Tests.exe')
    if ($LASTEXITCODE -ne 0) { throw 'Local tests failed.' }
    if (Get-ChildItem -LiteralPath $build -Filter '*.dll') { throw 'Unexpected app-local DLL.' }
    $exe = Join-Path $build 'timer-lock-windows.exe'
    Copy-Item $exe -Destination $package
    foreach ($name in @('autoupdate.bat','update-client.ps1','register-logon-task.ps1','client.example.json','README.md')) {
        Copy-Item (Join-Path $PSScriptRoot $name) -Destination $package
    }
    Copy-Item (Join-Path $root 'docs/windows-mockup.html') -Destination $package
    Compress-Archive -Path (Join-Path $package '*') -DestinationPath $zip
    $exeBytes = (Get-Item $exe).Length
    $zipBytes = (Get-Item $zip).Length
    Write-Host "EXE bytes (unsigned): $exeBytes"
    Write-Host "ZIP bytes (test only, unsigned, no certificates): $zipBytes"
    if ($exeBytes -gt 500000 -or $zipBytes -gt 1000000) { throw 'Size limit exceeded.' }
    Get-FileHash $exe -Algorithm SHA256 | Format-List Hash
    Write-Host 'Local automated checks passed. Real Windows UI, OTA/signatures/rollback and resource measurements still required.'
} finally {
    if (Test-Path $work) { Remove-Item -LiteralPath $work -Recurse -Force }
}
