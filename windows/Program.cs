using System.Net;
using System.Net.Sockets;
using System.Text.Json;

namespace TimerLock.Windows;

internal static class Program
{
    [STAThread]
    private static void Main(string[] args)
    {
        if (args is ["--refresh-support"])
        {
            try { SupportFiles.Install(); }
            catch { Environment.ExitCode = 1; }
            return;
        }
        using var singleInstance = new Mutex(true, @"Local\TimerLock.Windows", out bool created);
        if (!created) return;
        ApplicationConfiguration.Initialize();
        SynchronizationContext.SetSynchronizationContext(new WindowsFormsSynchronizationContext());
        try
        {
            ClientSettings? settings = null;
            if (File.Exists(ClientSettings.FileName))
            {
                try { settings = ClientSettings.Load(); }
                catch (Exception ex) when (ex is JsonException or InvalidDataException or
                    System.Security.Cryptography.CryptographicException or FormatException or InvalidOperationException)
                {
                    if (MessageBox.Show("Không đọc được cấu hình. Hãy kiểm tra tài khoản Windows. Thiết lập lại trên tài khoản này? Chỉ thay cấu hình sau khi lưu.",
                        "Timer Lock", MessageBoxButtons.YesNo, MessageBoxIcon.Warning,
                        MessageBoxDefaultButton.Button2) != DialogResult.Yes) return;
                }
            }
            if (settings == null)
            {
                SupportFiles.Ensure();
                using var setup = new SetupForm(null);
                if (setup.ShowDialog() != DialogResult.OK) return;
                settings = ClientSettings.Load();
            }
            using var app = new TimerApplication(settings);
            Application.Run(app);
        }
        catch (Exception error)
        {
            MessageBox.Show(error.Message, "Remote Timer Lock", MessageBoxButtons.OK, MessageBoxIcon.Error);
            Environment.ExitCode = 1;
        }
    }
}

internal sealed record ClientSettings(string Server, string Token, int PollSeconds = 30, string Name = "", string Pin = "", bool Startup = true)
{
    internal static readonly string FileName = Path.Combine(AppContext.BaseDirectory, "client.json");

    internal static ClientSettings Load()
    {
        var json = File.ReadAllText(FileName);
        using var doc = JsonDocument.Parse(json);
        if (doc.RootElement.TryGetProperty("protectedSettings", out var data))
            json = System.Text.Encoding.UTF8.GetString(System.Security.Cryptography.ProtectedData.Unprotect(
                data.GetBytesFromBase64(), null, System.Security.Cryptography.DataProtectionScope.CurrentUser));
        return Validate(JsonSerializer.Deserialize<ClientSettings>(json,
            new JsonSerializerOptions { PropertyNameCaseInsensitive = true }));
    }

    internal static void Write(string data)
    {
        var bytes = Convert.FromBase64String(data);
        if (bytes.Length is < 64 or > 12000) throw new InvalidDataException();
        string temp = FileName + "." + Guid.NewGuid().ToString("N");
        try
        {
            File.WriteAllText(temp, JsonSerializer.Serialize(new { protectedSettings = bytes }));
            File.Move(temp, FileName, true);
        }
        finally { File.Delete(temp); }
    }

    internal static ClientSettings Validate(ClientSettings? settings)
    {
        if (settings == null || settings.PollSeconds is < 10 or > 120 ||
            !System.Text.RegularExpressions.Regex.IsMatch(settings.Token ?? "", @"\A[A-Za-z0-9._-]{1,128}\z"))
            throw new InvalidDataException("Kiểm tra token và chu kỳ 10–120 giây.");
        if (settings.Pin == null || settings.Name == null ||
            (settings.Pin.Length != 0 && Convert.FromBase64String(settings.Pin).Length != 48))
            throw new InvalidDataException("Cấu hình quản lý không hợp lệ.");
        if (settings.Server == "auto") return settings;
        if (
            !Uri.TryCreate(settings.Server, UriKind.Absolute, out var url) ||
            !string.IsNullOrEmpty(url.UserInfo + url.Query + url.Fragment) || url.AbsolutePath != "/" ||
            !(url.Scheme == "https" || (url.Scheme == "http" && IsPrivateAddress(url.Host))))
        {
            throw new InvalidDataException("Kiểm tra URL, token và chu kỳ 10–120 giây trong client.json.");
        }
        return settings with { Server = url.GetLeftPart(UriPartial.Authority) };
    }

    internal static bool IsPrivateAddress(string host)
    {
        if (!IPAddress.TryParse(host, out var address) || address.AddressFamily != AddressFamily.InterNetwork ||
            address.ToString() != host) return false;
        var bytes = address.GetAddressBytes();
        return bytes[0] == 10 || (bytes[0] == 172 && bytes[1] is >= 16 and <= 31) ||
            (bytes[0] == 192 && bytes[1] == 168);
    }
}
