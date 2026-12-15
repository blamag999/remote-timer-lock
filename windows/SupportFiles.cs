using System.Diagnostics;

namespace TimerLock.Windows;

// Only restore fixed files embedded in the signed client. Never replace the trust root or user data.
internal static class SupportFiles
{
    private static readonly string[] Files = ["check-runtime.ps1", "register-logon-task.ps1", "update-client.ps1", "autoupdate.bat", "Start-Timer-Lock.cmd"];
    private static byte[] Bytes(string file)
    {
        using var data = typeof(SupportFiles).Assembly.GetManifestResourceStream("Support." + file)
            ?? throw new IOException("Thiếu tài nguyên " + file);
        using var memory = new MemoryStream();
        data.CopyTo(memory);
        return memory.ToArray();
    }

    internal static void Ensure()
    {
        if (Files.All(file => File.Exists(Path.Combine(AppContext.BaseDirectory, file)) &&
            File.ReadAllBytes(Path.Combine(AppContext.BaseDirectory, file)).SequenceEqual(Bytes(file)))) return;
        WindowsUpdate.RequireManagedDirectory();
        using var process = Process.Start(new ProcessStartInfo(Application.ExecutablePath, "--refresh-support")
            { UseShellExecute = true, Verb = "runas" });
        if (process == null || !process.WaitForExit(20000) || process.ExitCode != 0)
            throw new IOException("Chưa cập nhật được bộ công cụ Windows.");
    }

    internal static void Install()
    {
        WindowsUpdate.RequireManagedDirectory();
        foreach (var file in Files)
        {
            string path = Path.Combine(AppContext.BaseDirectory, file);
            string temp = path + "." + Guid.NewGuid().ToString("N");
            try
            {
                using (var stream = new FileStream(temp, FileMode.CreateNew, FileAccess.Write)) stream.Write(Bytes(file));
                File.Move(temp, path, true);
            }
            finally { File.Delete(temp); }
        }
    }
}
