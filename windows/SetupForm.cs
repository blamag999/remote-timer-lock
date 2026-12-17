using System.Diagnostics;
using System.Security.Cryptography;
using System.Text.Json;
using System.Security.Principal;

namespace TimerLock.Windows;

internal sealed class SetupForm : Form
{
    private readonly CancellationTokenSource lifetime = new();
    private bool busy;
    private readonly ClientSettings? previous;
    private readonly TextBox token = new() { UseSystemPasswordChar = true, Width = 360, MaxLength = 128 };
    private readonly TextBox url = new() { Width = 360, PlaceholderText = "Tự động tìm TX3 trong mạng LAN" };
    private readonly TextBox pin = new() { Width = 360, UseSystemPasswordChar = true, MaxLength = 32 };
    private readonly NumericUpDown interval = new() { Minimum = 10, Maximum = 120 };
    private readonly CheckBox startup = new() { Text = "Tự chạy khi đăng nhập Windows", AutoSize = true };
    private readonly Label status = new() { AutoSize = true, MaximumSize = new Size(380,0), UseMnemonic = false };
    private readonly FlowLayoutPanel page = new() { Dock = DockStyle.Fill, AutoScroll = true,
        FlowDirection = FlowDirection.TopDown, WrapContents = false, Padding = new Padding(14) };

    internal SetupForm(ClientSettings? current, bool authenticateOnly = false)
    {
        previous = current;
        Text = "Timer Lock · Thiết lập thiết bị";
        StartPosition = FormStartPosition.CenterScreen;
        TopMost = true;
        var area = SystemInformation.WorkingArea;
        ClientSize = new Size(Math.Min(LogicalToDeviceUnits(480), area.Width - 32), Math.Min(LogicalToDeviceUnits(680), area.Height - 80));
        page.Resize += (_, _) =>
        {
            int width = Math.Max(120, page.ClientSize.Width - page.Padding.Horizontal - 32);
            token.Width = url.Width = pin.Width = width;
            status.MaximumSize = new Size(width, 0);
        };
        Controls.Add(page);
        interval.Value = current?.PollSeconds ?? 30;
        startup.Checked = current?.Startup ?? true;
        if (current != null && current.Server != "auto") url.Text = current.Server;
        if (authenticateOnly && !string.IsNullOrEmpty(current?.Pin))
        {
            Add("Mã quản lý", pin);
            var unlock = new Button { Text = "Xác nhận", AutoSize = true };
            page.Controls.AddRange([unlock, status]);
            unlock.Click += (_, _) =>
            {
                var bytes = Convert.FromBase64String(current.Pin);
                if (!CryptographicOperations.FixedTimeEquals(bytes[16..], Hash(pin.Text, bytes[..16])))
                { status.Text = "Mã không đúng."; return; }
                pin.Clear();
                status.Text = "";
                DialogResult = DialogResult.OK;
            };
            AcceptButton = unlock;
            ClientSize = new Size(ClientSize.Width, LogicalToDeviceUnits(230));
            Theme.Style(this, unlock);
        }
        else Editor();
        FormClosing += (_, e) => { if (busy && e.CloseReason == CloseReason.UserClosing) e.Cancel = true; };
        FormClosed += (_, _) => lifetime.Cancel();
        Disposed += (_, _) => lifetime.Dispose();
    }

    private static byte[] Hash(string code, byte[] salt) =>
        Rfc2898DeriveBytes.Pbkdf2(code, salt, 150000, HashAlgorithmName.SHA256, 32);

    private void Add(string title, Control control)
    {
        page.Controls.Add(new Label { AutoSize = true, Text = title, UseMnemonic = false });
        page.Controls.Add(control);
    }

    private void Editor()
    {
        Add(previous == null ? "Token thiết bị" : "Token · bỏ trống để giữ", token);
        Add("Chu kỳ liên lạc (giây)", interval);
        page.Controls.Add(startup);
        Add("Mã quản lý mới · tùy chọn, 8–32 ký tự", pin);
        Add("Nâng cao · URL thủ công", url);
        Theme.Editor(page);
        if (previous == null)
        {
            var toggle = new Button { Text = "Đồng hồ nổi ▾", AutoSize = true };
            var options = new FlowLayoutPanel { AutoSize = true, FlowDirection = FlowDirection.TopDown,
                WrapContents = false, Visible = false };
            ClockStyle.AddEditor(options);
            toggle.Click += (_, _) => options.Visible = !options.Visible;
            page.Controls.AddRange([toggle, options]);
        }
        var check = new Button { Text = "Kiểm tra kết nối", AutoSize = true };
        var save = new Button { Text = "Lưu và hoàn tất", AutoSize = true };
        page.Controls.AddRange([check, save, status]);
        Theme.Style(this, save);
        check.Click += async (_, _) => await Submit(false);
        save.Click += async (_, _) => await Submit(true);
    }

    private async Task Submit(bool save)
    {
        if (busy) return;
        busy = true;
        page.Enabled = false;
        try
        {
            string address = string.IsNullOrWhiteSpace(url.Text) ? "auto" : url.Text.Trim();
            if (previous != null && address != previous.Server && address != "auto" && token.Text.Length == 0)
                throw new IOException("Nhập lại token khi đổi URL thủ công.");
            string code = previous?.Pin ?? "";
            if (pin.Text.Length > 0)
            {
                if (pin.Text.Length < 8 || string.IsNullOrWhiteSpace(pin.Text)) throw new IOException("Mã cần 8–32 ký tự.");
                byte[] salt = RandomNumberGenerator.GetBytes(16);
                code = Convert.ToBase64String([..salt, ..Hash(pin.Text, salt)]);
            }
            var config = ClientSettings.Validate(new(address, token.Text.Length > 0 ? token.Text.Trim() : previous?.Token ?? "",
                (int)interval.Value, Pin: code, Startup: startup.Checked));
            status.Text = "Đang xác minh máy chủ…";
            using var client = new DeviceClient(config, preview: previous != null || !save);
            if (!save)
            {
                await client.Check(lifetime.Token);
                status.Text = "Đã xác minh TX3. Bấm Lưu để ghép máy.";
                return;
            }
            await client.Register(lifetime.Token, preview: previous != null);
            config = config with { Name = client.Name };
            await Store(config);
            busy = false;
            if (client.Name.Length != 0) MessageBox.Show(this, "Đã kết nối · " + client.Name, Text);
            DialogResult = DialogResult.OK;
        }
        catch (System.ComponentModel.Win32Exception ex) when (ex.NativeErrorCode == 1223)
        {
            status.Text = "Đã hủy cấp quyền. Bấm Lưu để thử lại trên máy này.";
        }
        catch (Exception ex)
        {
            if (!IsDisposed) status.Text = ex is IOException ? ex.Message :
                "Chưa lưu được. Kiểm tra token, LAN, VPN và quyền quản trị Windows.";
        }
        finally { busy = false; if (!IsDisposed) page.Enabled = true; }
    }

    private static async Task RunAdmin(string file, params string[] args)
    {
        var start = new ProcessStartInfo(file) { UseShellExecute = true, Verb = "runas" };
        foreach (var arg in args) start.ArgumentList.Add(arg);
        using var process = Process.Start(start) ?? throw new IOException("Không khởi động được trình thiết lập.");
        await process.WaitForExitAsync();
        if (process.ExitCode != 0) throw new IOException("Windows từ chối thiết lập. Kiểm tra quyền quản trị và bộ script.");
    }

    private async Task Store(ClientSettings settings)
    {
        var blob = Convert.ToBase64String(ProtectedData.Protect(JsonSerializer.SerializeToUtf8Bytes(settings),
            null, DataProtectionScope.CurrentUser));
        if (!settings.Startup && previous?.Startup != true && !File.Exists(ClientSettings.FileName))
        {
            try { ClientSettings.Write(blob); return; }
            catch (UnauthorizedAccessException) { /* Program Files: use the admin helper. */ }
        }
        WindowsUpdate.RequireManagedDirectory();
        string script = Path.Combine(AppContext.BaseDirectory, "register-logon-task.ps1");
        if (!File.Exists(script) || !File.ReadAllText(script).Contains("$SettingsBlob"))
            throw new IOException("Cần giải nén bộ script mới từ ZIP Windows Lite.");
        string shell = Path.Combine(Environment.SystemDirectory, @"WindowsPowerShell\v1.0\powershell.exe");
        using var identity = WindowsIdentity.GetCurrent();
        var args = new List<string> { "-NoProfile", "-NonInteractive", "-File", script,
            "-User", identity.Name, "-Executable", Application.ExecutablePath, "-SettingsBlob", blob };
        if (!settings.Startup) args.Add(previous?.Startup == true || (previous == null && File.Exists(ClientSettings.FileName)) ? "-Remove" : "-SaveOnly");
        await RunAdmin(shell, args.ToArray());
    }
}
