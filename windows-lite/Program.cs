using System.Net;
using System.Net.Sockets;

namespace TimerLock.Windows;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        using var singleInstance = new Mutex(true, @"Local\TimerLock.Windows", out bool created);
        if (!created) return;
        // Framework 4.8 uses the embedded system-DPI-aware manifest.
        Application.EnableVisualStyles();
        Application.SetCompatibleTextRenderingDefault(false);
        ServicePointManager.SecurityProtocol = SecurityProtocolType.SystemDefault;
        SynchronizationContext.SetSynchronizationContext(new WindowsFormsSynchronizationContext());
        try
        {
            using var app = new TimerApplication(ClientSettings.Load());
            Application.Run(app);
        }
        catch (Exception error)
        {
            MessageBox.Show(error.Message, "Remote Timer Lock", MessageBoxButtons.OK, MessageBoxIcon.Error);
            Environment.ExitCode = 1;
        }
    }
}

internal sealed record ClientSettings(string Server, string Token, int PollSeconds = 30)
{
    internal static ClientSettings Load()
    {
        var path = Path.Combine(AppContext.BaseDirectory, "client.json");
        return Parse(File.ReadAllText(path));
    }

    internal static ClientSettings Parse(string text)
    {
        using var json = JsonDocument.Parse(text);
        var root = json.RootElement;
        var settings = new ClientSettings(
            root.TryGetProperty("Server", out var server, true) ? server.GetString() ?? "" : "",
            root.TryGetProperty("Token", out var token, true) ? token.GetString() ?? "" : "",
            root.TryGetProperty("PollSeconds", out var poll, true) ? poll.GetInt32() : 30);
        if (settings.PollSeconds is < 10 or > 120 ||
            !System.Text.RegularExpressions.Regex.IsMatch(settings.Token ?? "", @"\A[A-Za-z0-9._-]{1,128}\z") ||
            !Uri.TryCreate(settings.Server, UriKind.Absolute, out var url) ||
            !string.IsNullOrEmpty(url.UserInfo + url.Query + url.Fragment) || url.AbsolutePath != "/" ||
            !(url.Scheme == "https" || (url.Scheme == "http" && IsPrivateAddress(url.Host))))
        {
            throw new InvalidDataException("Kiểm tra URL, token và chu kỳ 10–120 giây trong client.json.");
        }
        return settings with { Server = url.GetLeftPart(UriPartial.Authority) };
    }

    private static bool IsPrivateAddress(string host)
    {
        if (!IPAddress.TryParse(host, out var address) || address.AddressFamily != AddressFamily.InterNetwork ||
            address.ToString() != host) return false;
        var bytes = address.GetAddressBytes();
        return bytes[0] == 10 || (bytes[0] == 172 && bytes[1] is >= 16 and <= 31) ||
            (bytes[0] == 192 && bytes[1] == 168);
    }
}
