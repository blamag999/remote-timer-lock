using System.Text;
using System.Diagnostics;
using System.Net;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace TimerLock.Windows;

internal sealed record WindowsRelease(Version Version, Uri Download)
{
    internal string FileName => $"timer-lock-windows-v{Version.ToString(3)}.exe";
}

internal sealed class WindowsUpdate : IDisposable
{
    private const string Releases = "https://api.github.com/repos/blamag999/remote-timer-lock/releases?per_page=10";
    private const long ExecutableLimit = 128L * 1024 * 1024;
    private static readonly Regex AssetName = new(@"\Atimer-lock-windows-v([0-9]{1,6}\.[0-9]{1,6}\.[0-9]{1,6})\.exe\z");
    private readonly HttpClient client = new(new HttpClientHandler { AllowAutoRedirect = false });
    private readonly string helper = Path.Combine(AppContext.BaseDirectory, "update-client.ps1");
    private readonly string stage = Path.Combine(Path.GetTempPath(), "rtl-update-" + Guid.NewGuid().ToString("N"));
    private bool handedOff;

    internal WindowsUpdate()
    {
        client.DefaultRequestHeaders.UserAgent.ParseAdd("RemoteTimerLock-Windows");
        client.Timeout = Timeout.InfiniteTimeSpan;
    }

    internal static Version InstalledVersion =>
        typeof(WindowsUpdate).Assembly.GetName().Version ?? new Version(1, 0, 0, 0);
    internal bool HelperAvailable => File.Exists(helper);

    internal async Task<WindowsRelease?> Check(CancellationToken cancel)
    {
        using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancel);
        timeout.CancelAfter(TimeSpan.FromSeconds(25));
        using var response = await Get(new Uri(Releases), timeout.Token);
        await using var stream = await response.Content.ReadAsStreamAsync(timeout.Token);
        using var buffer = new MemoryStream();
        await CopyBounded(stream, buffer, 1024 * 1024, timeout.Token);
        using var catalog = JsonDocument.Parse(buffer.ToArray());
        WindowsRelease? best = null;
        foreach (var release in catalog.RootElement.EnumerateArray())
        {
            if (release.GetProperty("draft").GetBoolean() || release.GetProperty("prerelease").GetBoolean()) continue;
            foreach (var asset in release.GetProperty("assets").EnumerateArray())
            {
                var match = AssetName.Match(asset.GetProperty("name").GetString() ?? "");
                if (!match.Success) continue;
                var version = Version.Parse(match.Groups[1].Value + ".0");
                if (version <= InstalledVersion || best is not null && version <= best.Version) continue;
                var url = new Uri(asset.GetProperty("browser_download_url").GetString()!);
                if (url.Host != "github.com" ||
                    !url.AbsolutePath.StartsWith("/blamag999/remote-timer-lock/releases/download/", StringComparison.Ordinal) ||
                    !url.AbsolutePath.EndsWith("/" + match.Value, StringComparison.Ordinal)) continue;
                best = new WindowsRelease(version, url);
            }
        }
        return best;
    }

    internal async Task<string> DownloadAndVerify(WindowsRelease release, string taskName, CancellationToken cancel)
    {
        Directory.CreateDirectory(stage);
        var path = Path.Combine(stage, release.FileName);
        try
        {
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancel);
            timeout.CancelAfter(TimeSpan.FromMinutes(3));
            using var response = await Get(release.Download, timeout.Token);
            if (response.Content.Headers.ContentLength > ExecutableLimit)
                throw new InvalidDataException("Tệp cập nhật quá lớn.");
            await using (var input = await response.Content.ReadAsStreamAsync(timeout.Token))
            await using (var output = File.Create(path))
                await CopyBounded(input, output, ExecutableLimit, timeout.Token);

            var command = PowerShell(path, taskName, verifyOnly: true);
            using var process = Process.Start(command) ?? throw new IOException("Không mở được trình xác minh.");
            try { await process.WaitForExitAsync(timeout.Token); }
            catch (OperationCanceledException)
            {
                if (!process.HasExited) process.Kill();
                throw;
            }
            if (process.ExitCode != 0)
                throw new InvalidDataException("Không xác minh được chữ ký hoặc phiên bản.");
            return path;
        }
        catch
        {
            File.Delete(path);
            throw;
        }
    }

    internal async Task Install(string path, string taskName)
    {
        using var process = Process.Start(PowerShell(path, taskName, verifyOnly: false))
            ?? throw new IOException("Windows chưa mở trình cập nhật.");
        handedOff = true;
        try
        {
            await process.WaitForExitAsync();
            if (process.ExitCode != 0)
                throw new IOException("Chưa áp dụng được bản cập nhật. Xem thông báo của trình cập nhật.");
        }
        finally { handedOff = false; }
    }

    private ProcessStartInfo PowerShell(string path, string taskName, bool verifyOnly)
    {
        var root = new DirectoryInfo(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles));
        var directory = new DirectoryInfo(AppContext.BaseDirectory);
        while (!directory.FullName.Equals(root.FullName, StringComparison.OrdinalIgnoreCase))
        {
            if (directory.Attributes.HasFlag(FileAttributes.ReparsePoint) || directory.Parent is null)
                throw new IOException("Đặt client và script trong thư mục được quản trị dưới Program Files.");
            directory = directory.Parent;
        }
        static string Quote(string value) => "'" + value.Replace("'", "''") + "'";
        var script = $"& {Quote(helper)} -Candidate {Quote(path)} -TaskName {Quote(taskName)}" +
            (verifyOnly ? " -VerifyOnly" : "") + "; exit $LASTEXITCODE";
        var encoded = Convert.ToBase64String(Encoding.Unicode.GetBytes(script));
        return new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "WindowsPowerShell", "v1.0", "powershell.exe"))
        {
            Arguments = "-NoProfile -NonInteractive -WindowStyle Hidden -EncodedCommand " + encoded,
            UseShellExecute = !verifyOnly,
            CreateNoWindow = verifyOnly,
            Verb = verifyOnly ? "" : "runas"
        };
    }

    private async Task<HttpResponseMessage> Get(Uri url, CancellationToken cancel)
    {
        for (int redirect = 0; redirect < 5; redirect++)
        {
            if (url.Scheme != "https" || !url.IsDefaultPort || url.UserInfo.Length != 0 ||
                url.Host is not ("api.github.com" or "github.com" or "release-assets.githubusercontent.com" or "objects.githubusercontent.com"))
                throw new InvalidDataException("Địa chỉ tải không hợp lệ.");
            var response = await client.GetAsync(url, HttpCompletionOption.ResponseHeadersRead, cancel);
            if ((int)response.StatusCode is 301 or 302 or 303 or 307 or 308)
            {
                using (response)
                    url = new Uri(url, response.Headers.Location ?? throw new InvalidDataException("Thiếu địa chỉ chuyển hướng."));
                continue;
            }
            if (response.StatusCode == HttpStatusCode.OK) return response;
            response.Dispose();
            throw new HttpRequestException("Không đọc được bản phát hành.");
        }
        throw new HttpRequestException("Quá nhiều lần chuyển hướng.");
    }

    private static async Task CopyBounded(Stream source, Stream target, long limit, CancellationToken cancel)
    {
        var buffer = new byte[8192];
        long bytes = 0;
        int count;
        while ((count = await source.ReadAsync(buffer, cancel)) != 0)
        {
            bytes += count;
            if (bytes > limit) throw new InvalidDataException("Tệp cập nhật quá lớn.");
            await target.WriteAsync(buffer.AsMemory(0, count), cancel);
        }
    }

    public void Dispose()
    {
        client.Dispose();
        if (handedOff) return;
        try { if (Directory.Exists(stage)) Directory.Delete(stage, recursive: true); }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
    }
}
