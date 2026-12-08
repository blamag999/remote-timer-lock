using System.Diagnostics;
using System.Runtime.InteropServices;

namespace TimerLock.Windows;

internal sealed class WindowsScreen : NativeWindow, IDisposable
{
    private readonly nint notification;
    private readonly Dictionary<string, string> labels = new(StringComparer.OrdinalIgnoreCase);
    internal bool Interactive { get; private set; } = true;
    internal event Action? Changed;

    internal WindowsScreen()
    {
        CreateHandle(new CreateParams { Caption = "Timer Lock display notifications" });
        var consoleDisplay = new Guid("6FE69556-704A-47A0-8F24-C28D936FDA47");
        notification = RegisterPowerSettingNotification(Handle, ref consoleDisplay, 0);
    }

    internal string? ForegroundApp()
    {
        if (!Interactive || GetWindowThreadProcessId(GetForegroundWindow(), out var pid) == 0 ||
            pid == FrameworkCompat.ProcessId) return null;
        try
        {
            using var process = Process.GetProcessById((int)pid);
            var key = process.ProcessName;
            if (key is "explorer" or "LockApp" or "LogonUI" or "dwm") return null;
            if (labels.TryGetValue(key, out var label)) return label;
            string? description;
            try { description = process.MainModule?.FileVersionInfo.FileDescription; }
            catch (Exception error) when (error is System.ComponentModel.Win32Exception or InvalidOperationException)
            { description = null; }
            label = new string((description ?? key).Where(ch => !char.IsControl(ch)).Take(58).ToArray()).Trim();
            if (label.Length == 0) return null;
            if (labels.Count >= 32) labels.Clear();
            labels[key] = label;
            return label;
        }
        catch (Exception error) when (error is ArgumentException or InvalidOperationException)
        { return null; }
    }

    protected override void WndProc(ref Message message)
    {
        if (message.Msg == 0x0218 && message.WParam.ToInt64() == 0x8013 && message.LParam != 0 &&
            Marshal.ReadInt32(message.LParam, 16) >= 4)
        {
            Interactive = Marshal.ReadInt32(message.LParam, 20) != 0;
            Changed?.Invoke();
        }
        base.WndProc(ref message);
    }

    public void Dispose()
    {
        if (notification != 0) UnregisterPowerSettingNotification(notification);
        DestroyHandle();
    }

    [DllImport("user32.dll")] private static extern nint RegisterPowerSettingNotification(nint recipient, ref Guid setting, int flags);
    [DllImport("user32.dll")] private static extern bool UnregisterPowerSettingNotification(nint handle);
    [DllImport("user32.dll")] private static extern nint GetForegroundWindow();
    [DllImport("user32.dll")] private static extern uint GetWindowThreadProcessId(nint window, out uint process);
}
