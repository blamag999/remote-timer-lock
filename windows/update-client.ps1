param(
    [string]$Candidate,
    [long]$ReleaseId,
    [string]$TaskName,
    [string]$CallerSid,
    [string]$InstallDirectory = $PSScriptRoot
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms

function Assert-Update([string]$Current, [string]$Staged, $Release) {
    $stagedFile = Get-Item -LiteralPath $Staged
    if ($stagedFile.Length -ne $Release.Size -or
        (Get-FileHash -LiteralPath $Staged -Algorithm SHA256).Hash -ine $Release.Sha256) {
        throw 'SHA-256 hoặc kích thước tệp không khớp Release.'
    }
    $oldInfo = [System.Diagnostics.FileVersionInfo]::GetVersionInfo($Current)
    $newInfo = [System.Diagnostics.FileVersionInfo]::GetVersionInfo($Staged)
    $oldVersion = [version]::new($oldInfo.ProductMajorPart, $oldInfo.ProductMinorPart, $oldInfo.ProductBuildPart)
    $newVersion = [version]::new($newInfo.ProductMajorPart, $newInfo.ProductMinorPart, $newInfo.ProductBuildPart)
    if ($newVersion -ne $Release.Version -or $newVersion -le $oldVersion) {
        throw 'Phiên bản tệp không khớp hoặc không mới hơn bản đang cài.'
    }
}

function Wait-ForClient([string]$Expected) {
    for ($attempt = 0; $attempt -lt 30; $attempt++) {
        $ready = Join-Path $proof 'ready'
        if (Test-Path -LiteralPath $ready -PathType Leaf) {
            $startup = (Get-Content -LiteralPath $ready -Raw).Trim()
            $process = $null
            if ($startup -match '^([0-9]+)\|([0-9]+\.[0-9]+\.[0-9]+)$' -and $Matches[2] -eq $Expected) {
                $process = Get-Process -Id ([int]$Matches[1]) -ErrorAction SilentlyContinue
            }
            if ($process -and $process.Path -ieq $current -and
                (Get-ScheduledTask -TaskName $TaskName -TaskPath '\').State -eq 'Running') { return }
        }
        Start-Sleep -Milliseconds 500
    }
    throw 'Client mới không xác nhận khởi động.'
}

function Get-ReleaseData([uri]$Url, [IO.Stream]$Output, [long]$Limit) {
    Add-Type -AssemblyName System.Net.Http
    $handler = [Net.Http.HttpClientHandler]::new()
    $handler.AllowAutoRedirect = $false
    $http = [Net.Http.HttpClient]::new($handler)
    $timeout = [Threading.CancellationTokenSource]::new([TimeSpan]::FromMinutes(3))
    $http.DefaultRequestHeaders.UserAgent.ParseAdd('RemoteTimerLock-Windows')
    try {
        for ($redirect = 0; $redirect -lt 5; $redirect++) {
            if ($Url.Scheme -ne 'https' -or !$Url.IsDefaultPort -or $Url.UserInfo -or
                $Url.Host -notin @('api.github.com', 'github.com', 'release-assets.githubusercontent.com', 'objects.githubusercontent.com')) {
                throw 'Địa chỉ tải không hợp lệ.'
            }
            $response = $http.GetAsync($Url, [Net.Http.HttpCompletionOption]::ResponseHeadersRead,
                $timeout.Token).GetAwaiter().GetResult()
            try {
                $code = [int]$response.StatusCode
                if ($code -in @(301, 302, 303, 307, 308)) {
                    $Url = [uri]::new($Url, $response.Headers.Location)
                    continue
                }
                if ($code -ne 200 -or $response.Content.Headers.ContentLength -gt $Limit) {
                    throw 'Không đọc được bản phát hành.'
                }
                $inputStream = $response.Content.ReadAsStreamAsync().GetAwaiter().GetResult()
                try {
                    $buffer = [byte[]]::new(8192)
                    [long]$total = 0
                    while (($count = $inputStream.ReadAsync($buffer, 0, $buffer.Length, $timeout.Token).GetAwaiter().GetResult()) -gt 0) {
                        $total += $count
                        if ($total -gt $Limit) { throw 'Tệp tải về quá lớn.' }
                        $Output.Write($buffer, 0, $count)
                    }
                    return
                } finally { $inputStream.Dispose() }
            } finally { $response.Dispose() }
        }
        throw 'Quá nhiều lần chuyển hướng.'
    } finally {
        $timeout.Dispose()
        $http.Dispose()
    }
}

function Assert-ReleaseSignature($Release, [string]$PublicCertificate) {
    if (!(Test-Path -LiteralPath $PublicCertificate -PathType Leaf)) {
        throw 'Thiếu chứng chỉ công khai release-public.cer.'
    }
    $manifest = [IO.MemoryStream]::new()
    $signature = [IO.MemoryStream]::new()
    try {
        $base = $Release.Url.AbsoluteUri.Substring(0, $Release.Url.AbsoluteUri.LastIndexOf('/') + 1)
        Get-ReleaseData ([uri]($base + 'rtl-windows.json')) $manifest 16KB
        Get-ReleaseData ([uri]($base + 'rtl-windows.json.sig')) $signature 16KB
        $bytes = $manifest.ToArray()
        $cert = [Security.Cryptography.X509Certificates.X509Certificate2]::new($PublicCertificate)
        try {
            $rsa = [Security.Cryptography.X509Certificates.RSACertificateExtensions]::GetRSAPublicKey($cert)
            if (!$rsa) { throw 'Khóa xác minh Windows không phải RSA.' }
            try {
                $valid = $rsa.VerifyData($bytes, $signature.ToArray(),
                    [Security.Cryptography.HashAlgorithmName]::SHA256, [Security.Cryptography.RSASignaturePadding]::Pkcs1)
                if (!$valid) { throw 'Chữ ký manifest Windows không hợp lệ.' }
            } finally { $rsa.Dispose() }
        } finally { $cert.Dispose() }
        $info = [Text.Encoding]::UTF8.GetString($bytes) | ConvertFrom-Json
        if ($info.tag -cne $Release.Tag -or $info.version -cne $Release.Version.ToString() -or
            $info.asset -cne $Release.Name -or $info.sha256 -ine $Release.Sha256) {
            throw 'Manifest đã ký không khớp tệp Windows trên Release.'
        }
    } finally {
        $manifest.Dispose()
        $signature.Dispose()
    }
}

function Select-Release($Releases, [version]$Installed) {
    $best = $null
    foreach ($release in $Releases) {
        if ($release.immutable -isnot [bool] -or !$release.immutable -or $release.draft -ne $false -or
            $release.prerelease -ne $false -or [long]$release.id -le 0 -or
            $release.tag_name -cnotmatch '^windows-v[0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6}$') { continue }
        $executables = @($release.assets | Where-Object { $_.name -like '*.exe' })
        if ($executables.Count -ne 1) { continue }
        $asset = $executables[0]
        if ($asset.name -cnotmatch '^timer-lock-windows-v([0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6})\.exe$') { continue }
        $version = [version]$Matches[1]
        if ($release.tag_name -cne "windows-v$version" -or $asset.name -cne "timer-lock-windows-v$version.exe" -or $version -le $Installed -or
            ($best -and $version -le $best.Version) -or $asset.state -ne 'uploaded' -or
            $asset.digest -notmatch '^sha256:[0-9a-fA-F]{64}$' -or $asset.size -le 0 -or $asset.size -gt 256MB) { continue }
        $url = "https://github.com/blamag999/remote-timer-lock/releases/download/$($release.tag_name)/$($asset.name)"
        if ($asset.browser_download_url -cne $url) { continue }
        $best = @{
            Id = [long]$release.id; Tag = $release.tag_name; Name = $asset.name; Version = $version; Url = [uri]$url
            Size = [long]$asset.size; Sha256 = $asset.digest.Substring(7)
        }
    }
    return $best
}

function Find-Release([string]$Current, [long]$Id) {
    $catalog = [IO.MemoryStream]::new()
    try {
        $path = if ($Id -gt 0) { "releases/$Id" } else { 'releases?per_page=50' }
        Get-ReleaseData ([uri]("https://api.github.com/repos/blamag999/remote-timer-lock/" + $path)) $catalog 4MB
        $releases = [Text.Encoding]::UTF8.GetString($catalog.ToArray()) | ConvertFrom-Json
    } finally { $catalog.Dispose() }
    $info = [Diagnostics.FileVersionInfo]::GetVersionInfo($Current)
    $installed = [version]::new($info.ProductMajorPart, $info.ProductMinorPart, $info.ProductBuildPart)
    return Select-Release $releases $installed
}

$staging = $null
$lockFile = $null
$proof = $null
$disabled = $false
$replaced = $false
try {
    $current = Join-Path $InstallDirectory 'timer-lock-windows.exe'
    $backup = Join-Path $InstallDirectory 'timer-lock-windows-backup.exe'
    if (($Candidate -and $ReleaseId -le 0) -or (!$Candidate -and $ReleaseId -ne 0)) {
        throw 'Thiếu ID Release cho tệp cập nhật.'
    }

    $principal = [Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
    if (!$principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        if ($Candidate -or $TaskName) { throw 'Cần quyền quản trị.' }
        $shell = Join-Path ([Environment]::SystemDirectory) 'WindowsPowerShell/v1.0/powershell.exe'
        $arguments = '-NoProfile -NonInteractive -WindowStyle Hidden -File "' + $PSCommandPath + '"'
        $arguments += ' -CallerSid ' + [Security.Principal.WindowsIdentity]::GetCurrent().User.Value
        $elevated = Start-Process -FilePath $shell -ArgumentList $arguments -Verb RunAs -Wait -PassThru
        exit $elevated.ExitCode
    }
    if (!$TaskName) {
        if (!$CallerSid) { $CallerSid = [Security.Principal.WindowsIdentity]::GetCurrent().User.Value }
        $TaskName = "Remote Timer Lock - $CallerSid"
    }
    if ($TaskName -notmatch '^Remote Timer Lock - S-[0-9-]+$') { throw 'Tác vụ không hợp lệ.' }
    $sid = [Security.Principal.SecurityIdentifier]::new($TaskName.Substring('Remote Timer Lock - '.Length))
    $task = Get-ScheduledTask -TaskPath '\' | Where-Object { $_.TaskName -eq $TaskName }
    if (!$task) {
        # No logon trigger. This task can only launch the client on demand for OTA.
        $identity = $sid.Translate([Security.Principal.NTAccount]).Value
        $action = New-ScheduledTaskAction -Execute $current -WorkingDirectory $InstallDirectory
        $limited = New-ScheduledTaskPrincipal -UserId $identity -LogonType Interactive -RunLevel Limited
        $options = New-ScheduledTaskSettingsSet -MultipleInstances IgnoreNew -ExecutionTimeLimit ([TimeSpan]::Zero) -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries
        $task = Register-ScheduledTask -TaskName $TaskName -Action $action -Principal $limited -Settings $options
    }
    if ($task.State -eq 'Disabled' -or @($task.Actions).Count -ne 1 -or
        $task.Actions.Execute -ine $current -or $task.Principal.RunLevel -ne 'Limited') {
        throw 'Tác vụ phải chạy client từ đúng đường dẫn cố định.'
    }
    $user = $task.Principal.UserId
    $taskSid = if ($user -match '^S-') { $user } else {
        ([Security.Principal.NTAccount]::new($user)).Translate([Security.Principal.SecurityIdentifier]).Value
    }
    if ($taskSid -ne $sid.Value) { throw 'Tác vụ không thuộc tài khoản được quản lý.' }

    $lockFile = [IO.File]::Open((Join-Path $InstallDirectory 'update.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    $release = Find-Release $current $ReleaseId
    if (!$release -or ($ReleaseId -gt 0 -and $release.Id -ne $ReleaseId)) {
        if ($ReleaseId -gt 0) { throw 'Release đã chọn không đáp ứng điều kiện cập nhật.' }
        [void][Windows.Forms.MessageBox]::Show('Không có bản Windows bất biến mới.', 'Cập nhật Timer Lock')
        exit 0
    }
    Assert-ReleaseSignature $release (Join-Path $InstallDirectory 'release-public.cer')
    & (Join-Path $PSScriptRoot 'check-runtime.ps1')
    $expected = $release.Version
    $staging = Join-Path $InstallDirectory ('.rtl-update-' + [guid]::NewGuid().ToString('N') + '.exe')
    if ($Candidate) {
        $file = Get-Item -LiteralPath $Candidate
        if ($file.PSIsContainer -or $file.Name -cne $release.Name -or $file.Length -ne $release.Size) {
            throw 'Tệp đã tải không khớp Release.'
        }
        Copy-Item -LiteralPath $file.FullName -Destination $staging
    } else {
        $result = [Windows.Forms.MessageBox]::Show(
            "Tải và cài bản $expected sau khi lượt sử dụng kết thúc?", 'Cập nhật Timer Lock',
            'YesNo', 'Question', 'Button2')
        if ($result -ne 'Yes') { exit 0 }
        $output = [IO.File]::Create($staging)
        try { Get-ReleaseData $release.Url $output $release.Size }
        finally { $output.Dispose() }
    }
    Assert-Update $current $staging $release

    $proof = Join-Path $InstallDirectory ('.rtl-health-' + [guid]::NewGuid().ToString('N'))
    New-Item -ItemType Directory -Path $proof | Out-Null
    $acl = Get-Acl -LiteralPath $proof
    $acl.AddAccessRule([Security.AccessControl.FileSystemAccessRule]::new($sid, 'Modify',
        'ContainerInherit, ObjectInherit', 'None', 'Allow'))
    Set-Acl -LiteralPath $proof -AclObject $acl
    [IO.File]::WriteAllText((Join-Path $InstallDirectory 'update-health.txt'), (Split-Path -Leaf $proof))

    Disable-ScheduledTask -TaskName $TaskName -TaskPath '\' | Out-Null
    $disabled = $true
    Stop-ScheduledTask -TaskName $TaskName -TaskPath '\'
    # A manually opened client is outside Task Scheduler. Match both image and account.
    foreach ($app in Get-CimInstance Win32_Process -Filter "Name='timer-lock-windows.exe'") {
        if ($app.ExecutablePath -ine $current) { continue }
        $owner = Invoke-CimMethod -InputObject $app -MethodName GetOwnerSid
        if ($owner.ReturnValue -eq 0 -and $owner.Sid -eq $sid.Value) {
            $running = Get-Process -Id $app.ProcessId -ErrorAction SilentlyContinue
            if ($running -and $running.Path -ieq $current -and $running.StartTime -le $app.CreationDate.AddSeconds(1)) {
                $running.Kill()
                [void]$running.WaitForExit(3000)
            }
        }
    }
    for ($attempt = 0; $attempt -lt 20; $attempt++) {
        try {
            [IO.File]::Replace($staging, $current, $backup)
            $replaced = $true
            break
        } catch [IO.IOException] {
            if ($attempt -eq 19) { throw }
            Start-Sleep -Milliseconds 250
        }
    }
    Enable-ScheduledTask -TaskName $TaskName -TaskPath '\' | Out-Null
    $disabled = $false
    Start-ScheduledTask -TaskName $TaskName -TaskPath '\'
    Wait-ForClient ($expected.ToString())
    [void][Windows.Forms.MessageBox]::Show("Đã cập nhật lên $expected.", 'Cập nhật Timer Lock')
    exit 0
} catch {
    $reason = $_.Exception.Message
    if ($replaced) {
        try {
            Disable-ScheduledTask -TaskName $TaskName -TaskPath '\' | Out-Null
            $disabled = $true
            Stop-ScheduledTask -TaskName $TaskName -TaskPath '\'
            for ($attempt = 0; $attempt -lt 20; $attempt++) {
                try { [IO.File]::Replace($backup, $current, $staging); break }
                catch [IO.IOException] {
                    if ($attempt -eq 19) { throw }
                    Start-Sleep -Milliseconds 250
                }
            }
            $reason += ' Đã khôi phục bản trước.'
        } catch {
            $reason += ' Cần khôi phục thủ công bản sao lưu.'
        }
    }
    if ($disabled) {
        Enable-ScheduledTask -TaskName $TaskName -TaskPath '\' | Out-Null
        Start-ScheduledTask -TaskName $TaskName -TaskPath '\'
    }
    [void][Windows.Forms.MessageBox]::Show($reason, 'Cập nhật Timer Lock')
    exit 1
} finally {
    if ($proof) {
        Remove-Item -LiteralPath (Join-Path $InstallDirectory 'update-health.txt') -Force -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath (Join-Path $proof 'ready') -Force -ErrorAction SilentlyContinue
        Remove-Item -LiteralPath $proof -Force -ErrorAction SilentlyContinue
    }
    if ($staging) { Remove-Item -LiteralPath $staging -Force -ErrorAction SilentlyContinue }
    if ($lockFile) { $lockFile.Dispose() }
}
