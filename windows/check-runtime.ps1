# Check the machine-wide x64 runtime used by the scheduled account.
$ErrorActionPreference = "Stop"
$programs = if ($env:ProgramW6432) { $env:ProgramW6432 } else { $env:ProgramFiles }
$root = Join-Path $programs 'dotnet'
$registered = Get-ItemPropertyValue -LiteralPath 'HKLM:\SOFTWARE\WOW6432Node\dotnet\Setup\InstalledVersions\x64' -Name InstallLocation -ErrorAction SilentlyContinue
if ($registered) { $root = $registered }
foreach ($framework in 'Microsoft.NETCore.App', 'Microsoft.WindowsDesktop.App') {
    $folder = Join-Path $root "shared\$framework"
    $versions = Get-ChildItem -LiteralPath $folder -Directory -ErrorAction SilentlyContinue |
        Where-Object { $_.Name -match '^8\.0\.\d+$' -and
            (Test-Path -LiteralPath (Join-Path $_.FullName "$framework.deps.json") -PathType Leaf) }
    if (!$versions) {
        throw 'Timer Lock Lite requires .NET 8 Desktop Runtime x64. Install it from https://dotnet.microsoft.com/download/dotnet/8.0 or run: winget install --id Microsoft.DotNet.DesktopRuntime.8 -e --architecture x64'
    }
}
