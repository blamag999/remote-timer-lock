using System.Net;
using System.Net.Sockets;
using System.Text.Json;

namespace TimerLock.Windows;

internal static class Program
{
    [STAThread]
    private static void Main()
    {
        using var singleInstance = new Mutex(true, @"Local\TimerLock.Windows", out bool created);
        if (!created) return;
        ApplicationConfiguration.Initialize();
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
        var settings = JsonSerializer.Deserialize<ClientSettings>(File.ReadAllText(path),
            new JsonSerializerOptions { PropertyNameCaseInsensitive = true });
        if (settings is null || settings.PollSeconds is < 10 or > 120 ||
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
