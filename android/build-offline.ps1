param(
    [Parameter(Mandatory)][string]$Sdk,
    [Parameter(Mandatory)][string]$GradleHome,
    [Parameter(Mandatory)][string]$Output,
    [Parameter(Mandatory)][string]$DebugKeystore
)
$ErrorActionPreference = 'Stop'
function Invoke-Checked {
    param([string]$Program, [string[]]$Arguments)
    & $Program @Arguments
    if ($LASTEXITCODE -ne 0) { throw "$Program exited with code $LASTEXITCODE" }
}

$Output = [IO.Path]::GetFullPath($Output)
$androidJar = Join-Path $Sdk 'platforms/android-34/android.jar'
$buildTools = Join-Path $Sdk 'build-tools/34.0.0'
$lib = Join-Path $GradleHome 'lib'
$stdlib = Join-Path $lib 'kotlin-stdlib-1.9.23.jar'
$main = Join-Path $PSScriptRoot 'app/src/main'
$classes = Join-Path $Output 'classes'
$dex = Join-Path $Output 'dex'
$generated = Join-Path $Output 'generated'
$testJar = Join-Path $Output 'timer-check.jar'
$compiled = Join-Path $Output 'resources.zip'
$raw = Join-Path $Output 'unsigned.apk'
$aligned = Join-Path $Output 'aligned.apk'
$signed = Join-Path $Output 'remote-timer-lock-debug.apk'
New-Item -ItemType Directory -Force -Path $Output, $classes, $dex, $generated | Out-Null

Invoke-Checked (Join-Path $buildTools 'aapt2.exe') @('compile', '--dir', "$main/res", '-o', $compiled)
Invoke-Checked (Join-Path $buildTools 'aapt2.exe') @('link', '-I', $androidJar, '--manifest',
    "$main/AndroidManifest.xml", '--java', $generated, '-o', $raw, $compiled)
$resources = @(Get-ChildItem $generated -Filter 'R.java' -Recurse | ForEach-Object FullName)
Invoke-Checked javac (@('-d', $classes) + $resources)

$source = @(Get-ChildItem "$main/java" -Filter '*.kt' -Recurse | ForEach-Object FullName)
$compiler = @('-cp', "$lib/*", 'org.jetbrains.kotlin.cli.jvm.K2JVMCompiler',
    '-no-stdlib', '-no-reflect', '-jvm-target', '17')
Invoke-Checked java ($compiler + @('-classpath', "$androidJar;$stdlib;$classes", '-d', $classes) + $source)
$timerSource = $source | Where-Object { $_ -like '*TimerState.kt' }
$endpointSource = $source | Where-Object { $_ -like '*Endpoint.kt' }
$timerCheck = Join-Path $PSScriptRoot 'app/src/testStandalone/TimerStateCheck.kt'
Invoke-Checked java ($compiler + @('-classpath', $stdlib, '-d', $testJar, $timerSource, $endpointSource, $timerCheck))
Invoke-Checked java @('-cp', "$testJar;$stdlib", 'io.github.blamag999.remotetimerlock.TimerStateCheckKt')

$bytecode = @(Get-ChildItem $classes -Filter '*.class' -Recurse | ForEach-Object FullName)
Invoke-Checked (Join-Path $buildTools 'd8.bat') (@('--lib', $androidJar, '--min-api', '28',
    '--output', $dex, $stdlib) + $bytecode)
Add-Type -AssemblyName System.IO.Compression.FileSystem
$archive = [IO.Compression.ZipFile]::Open($raw, [IO.Compression.ZipArchiveMode]::Update)
try {
    Get-ChildItem $dex -Filter '*.dex' | ForEach-Object {
        [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $_.FullName, $_.Name) | Out-Null
    }
} finally {
    $archive.Dispose()
}
Invoke-Checked (Join-Path $buildTools 'zipalign.exe') @('-f', '4', $raw, $aligned)
if (-not (Test-Path -LiteralPath $DebugKeystore)) {
    Invoke-Checked keytool @('-genkeypair', '-keystore', $DebugKeystore, '-storepass', 'android',
        '-keypass', 'android', '-alias', 'androiddebugkey', '-keyalg', 'RSA', '-keysize', '2048',
        '-validity', '10000', '-dname', 'CN=Android Debug,O=Android,C=US')
}
Invoke-Checked (Join-Path $buildTools 'apksigner.bat') @('sign', '--ks', $DebugKeystore,
    '--ks-key-alias', 'androiddebugkey', '--ks-pass', 'pass:android', '--key-pass', 'pass:android',
    '--v4-signing-enabled', 'false', '--out', $signed, $aligned)
Invoke-Checked (Join-Path $buildTools 'apksigner.bat') @('verify', '--verbose', $signed)
