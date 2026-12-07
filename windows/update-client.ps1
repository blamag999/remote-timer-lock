param(
    [string]$Candidate,
    [string]$TaskName,
    [string]$InstallDirectory = $PSScriptRoot,
    [switch]$VerifyOnly
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Windows.Forms

function Assert-Update([string]$Current, [string]$Staged, [version]$Expected) {
    $old = Get-AuthenticodeSignature -LiteralPath $Current
    $new = Get-AuthenticodeSignature -LiteralPath $Staged
    if ($old.Status -ne 'Valid' -or $new.Status -ne 'Valid' -or
        $old.SignerCertificate.Thumbprint -ne $new.SignerCertificate.Thumbprint) {
        throw 'Bản cập nhật không có chữ ký hợp lệ hoặc khác nhà phát hành.'
    }
    $oldInfo = [System.Diagnostics.FileVersionInfo]::GetVersionInfo($Current)
    $newInfo = [System.Diagnostics.FileVersionInfo]::GetVersionInfo($Staged)
    $oldVersion = [version]::new($oldInfo.ProductMajorPart, $oldInfo.ProductMinorPart, $oldInfo.ProductBuildPart)
    $newVersion = [version]::new($newInfo.ProductMajorPart, $newInfo.ProductMinorPart, $newInfo.ProductBuildPart)
    if ($newVersion -ne $Expected -or $newVersion -le $oldVersion) {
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

function Find-Release([string]$Current) {
    $catalog = [IO.MemoryStream]::new()
    try {
        Get-ReleaseData ([uri]'https://api.github.com/repos/blamag999/remote-timer-lock/releases?per_page=10') $catalog 1MB
        $releases = [Text.Encoding]::UTF8.GetString($catalog.ToArray()) | ConvertFrom-Json
    } finally { $catalog.Dispose() }
    $info = [Diagnostics.FileVersionInfo]::GetVersionInfo($Current)
    $installed = [version]::new($info.ProductMajorPart, $info.ProductMinorPart, $info.ProductBuildPart)
    $best = $null
    foreach ($release in $releases) {
        if ($release.draft -or $release.prerelease) { continue }
        foreach ($asset in $release.assets) {
            if ($asset.name -notmatch '^timer-lock-windows-v([0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6})\.exe$') { continue }
            $version = [version]$Matches[1]
            $link = [uri]$asset.browser_download_url
            if ($version -le $installed -or ($best -and $version -le $best.Version) -or
                $link.Host -ne 'github.com' -or
                !$link.AbsolutePath.StartsWith('/blamag999/remote-timer-lock/releases/download/') -or
                !$link.AbsolutePath.EndsWith('/' + $asset.name)) { continue }
            $best = @{ Version = $version; Url = $link }
        }
    }
    return $best
}

$staging = $null
$lockFile = $null
$proof = $null
$disabled = $false
$replaced = $false
try {
    $current = Join-Path $InstallDirectory 'timer-lock-windows.exe'
    $backup = Join-Path $InstallDirectory 'timer-lock-windows-backup.exe'
    $file = $null
    if ($Candidate) {
        $file = Get-Item -LiteralPath $Candidate
        $pattern = '^timer-lock-windows-v([0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6})\.exe$'
        $nameMatch = [regex]::Match($file.Name, $pattern)
        if ($file.PSIsContainer -or !$nameMatch.Success -or $file.Length -gt 128MB) {
            throw 'Tên hoặc kích thước tệp không hợp lệ.'
        }
        $expected = [version]$nameMatch.Groups[1].Value
    }
    if ($VerifyOnly) {
        if (!$file) { throw 'Thiếu tệp cần kiểm tra.' }
        Assert-Update $current $file.FullName $expected
        exit 0
    }

    $principal = [Security.Principal.WindowsPrincipal]::new([Security.Principal.WindowsIdentity]::GetCurrent())
    if (!$principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
        if ($Candidate -or $TaskName) { throw 'Cần quyền quản trị.' }
        $shell = Join-Path ([Environment]::SystemDirectory) 'WindowsPowerShell/v1.0/powershell.exe'
        $arguments = '-NoProfile -NonInteractive -WindowStyle Hidden -File "' + $PSCommandPath + '"'
        $elevated = Start-Process -FilePath $shell -ArgumentList $arguments -Verb RunAs -Wait -PassThru
        exit $elevated.ExitCode
    }
    if (!$TaskName) {
        $matching = @(Get-ScheduledTask -TaskPath '\' | Where-Object {
            $_.TaskName -like 'Remote Timer Lock - S-*' -and $_.Actions.Execute -ieq $current
        })
        if ($matching.Count -ne 1) { throw 'Cần đúng một tác vụ đăng nhập Timer Lock cho thư mục này.' }
        $TaskName = $matching[0].TaskName
    }
    if ($TaskName -notmatch '^Remote Timer Lock - S-[0-9-]+$') { throw 'Tác vụ không hợp lệ.' }
    $sid = [Security.Principal.SecurityIdentifier]::new($TaskName.Substring('Remote Timer Lock - '.Length))
    $task = Get-ScheduledTask -TaskName $TaskName -TaskPath '\'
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
    if ((Get-AuthenticodeSignature -LiteralPath $current).Status -ne 'Valid') {
        throw 'Bản đang cài chưa có chữ ký Authenticode được Windows tin cậy. Cập nhật chưa thực hiện.'
    }
    $staging = Join-Path $InstallDirectory ('.rtl-update-' + [guid]::NewGuid().ToString('N') + '.exe')
    if ($file) {
        Copy-Item -LiteralPath $file.FullName -Destination $staging
    } else {
        $release = Find-Release $current
        if (!$release) {
            [void][Windows.Forms.MessageBox]::Show('Không có bản Windows mới.', 'Cập nhật Timer Lock')
            exit 0
        }
        $expected = $release.Version
        $result = [Windows.Forms.MessageBox]::Show(
            "Tải và cài bản $expected sau khi lượt sử dụng kết thúc?", 'Cập nhật Timer Lock',
            'YesNo', 'Question', 'Button2')
        if ($result -ne 'Yes') { exit 0 }
        $output = [IO.File]::Create($staging)
        try { Get-ReleaseData $release.Url $output 128MB }
        finally { $output.Dispose() }
    }
    Assert-Update $current $staging $expected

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
    if (!$VerifyOnly) {
        [void][Windows.Forms.MessageBox]::Show($reason, 'Cập nhật Timer Lock')
    }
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
