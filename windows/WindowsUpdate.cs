using System.Text;
using System.Diagnostics;
using System.Security.Cryptography;
using System.Net;
using System.Text.Json;
using System.Text.RegularExpressions;

namespace TimerLock.Windows;

internal sealed record WindowsRelease(long Id, Version Version, Uri Download, long Size, string Sha256)
{
    internal string FileName => $"timer-lock-windows-v{Version.ToString(3)}.exe";
}

internal sealed class WindowsUpdate : IDisposable
{
    private const string Releases = "https://api.github.com/repos/blamag999/remote-timer-lock/releases?per_page=10";
    private const long ExecutableLimit = 256L * 1024 * 1024;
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
        return SelectRelease(catalog.RootElement, InstalledVersion);
    }

    internal static WindowsRelease? SelectRelease(JsonElement catalog, Version installed)
    {
        WindowsRelease? best = null;
        foreach (var release in catalog.EnumerateArray())
        {
            if (!release.TryGetProperty("immutable", out var immutable) || immutable.ValueKind != JsonValueKind.True ||
                release.GetProperty("draft").GetBoolean() || release.GetProperty("prerelease").GetBoolean()) continue;
            var executables = release.GetProperty("assets").EnumerateArray()
                .Where(asset => (asset.GetProperty("name").GetString() ?? "").EndsWith(".exe", StringComparison.OrdinalIgnoreCase))
                .Take(2).ToArray();
            if (executables.Length != 1) continue;
            var asset = executables[0];
            var match = AssetName.Match(asset.GetProperty("name").GetString() ?? "");
            if (!match.Success || asset.GetProperty("state").GetString() != "uploaded" ||
                !asset.TryGetProperty("digest", out var digest) || digest.ValueKind != JsonValueKind.String) continue;
            var hash = digest.GetString()!;
            var version = Version.Parse(match.Groups[1].Value + ".0");
            var size = asset.GetProperty("size").GetInt64();
            var id = release.GetProperty("id").GetInt64();
            var tag = release.GetProperty("tag_name").GetString() ?? "";
            if (version <= installed || best is not null && version <= best.Version || id <= 0 ||
                size <= 0 || size > ExecutableLimit ||
                !Regex.IsMatch(hash, @"\Asha256:[0-9a-fA-F]{64}\z") ||
                !Regex.IsMatch(tag, @"\A[A-Za-z0-9._-]+\z") ||
                match.Groups[1].Value != version.ToString(3)) continue;
            var address = $"https://github.com/blamag999/remote-timer-lock/releases/download/{tag}/{match.Value}";
            if (asset.GetProperty("browser_download_url").GetString() != address) continue;
            best = new WindowsRelease(id, version, new Uri(address), size, hash[7..]);
        }
        return best;
    }

    internal async Task<string> DownloadAndVerify(WindowsRelease release, CancellationToken cancel)
    {
        Directory.CreateDirectory(stage);
        var path = Path.Combine(stage, release.FileName);
        try
        {
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(cancel);
            timeout.CancelAfter(TimeSpan.FromMinutes(3));
            using var response = await Get(release.Download, timeout.Token);
            if (response.Content.Headers.ContentLength is long length && length != release.Size)
                throw new InvalidDataException("Kích thước tệp không khớp Release.");
            await using (var input = await response.Content.ReadAsStreamAsync(timeout.Token))
            await using (var output = File.Create(path))
                await CopyBounded(input, output, release.Size, timeout.Token);
            await using var file = File.OpenRead(path);
            var hash = Convert.ToHexString(await SHA256.HashDataAsync(file, timeout.Token));
            if (file.Length != release.Size || !hash.Equals(release.Sha256, StringComparison.OrdinalIgnoreCase))
                throw new InvalidDataException("SHA-256 hoặc kích thước tệp không khớp Release.");
            return path;
        }
        catch
        {
            File.Delete(path);
            throw;
        }
    }

    internal async Task Install(string path, long releaseId, string taskName)
    {
        using var process = Process.Start(PowerShell(path, releaseId, taskName))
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

    internal static void RequireManagedDirectory()
    {
        var root = new DirectoryInfo(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFiles));
        var directory = new DirectoryInfo(AppContext.BaseDirectory);
        while (!directory.FullName.Equals(root.FullName, StringComparison.OrdinalIgnoreCase))
        {
            if (directory.Attributes.HasFlag(FileAttributes.ReparsePoint) || directory.Parent is null)
                throw new IOException("Đặt client và script trong thư mục được quản trị dưới Program Files.");
            directory = directory.Parent;
        }
    }

    private ProcessStartInfo PowerShell(string path, long releaseId, string taskName)
    {
        RequireManagedDirectory();
        static string Quote(string value) => "'" + value.Replace("'", "''") + "'";
        var script = $"& {Quote(helper)} -Candidate {Quote(path)} -ReleaseId {releaseId} -TaskName {Quote(taskName)}; exit $LASTEXITCODE";
        var encoded = Convert.ToBase64String(Encoding.Unicode.GetBytes(script));
        return new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "WindowsPowerShell", "v1.0", "powershell.exe"))
        {
            Arguments = "-NoProfile -NonInteractive -WindowStyle Hidden -EncodedCommand " + encoded,
            UseShellExecute = true,
            Verb = "runas"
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
