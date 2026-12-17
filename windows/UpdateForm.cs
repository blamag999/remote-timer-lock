using System.Security.Principal;

namespace TimerLock.Windows;

internal sealed class UpdateForm : Form
{
    private readonly WindowsUpdate update = new();
    private readonly CancellationTokenSource lifetime = new();
    private readonly Label status = new() { Dock = DockStyle.Top, Height = 52, AutoEllipsis = true };
    private readonly Button check = new() { Text = "Kiểm tra cập nhật", AutoSize = true };
    private readonly Button install = new() { Text = "Tải và cài đặt", AutoSize = true, Enabled = false };
    private WindowsRelease? available;
    private bool busy;
    private bool applying;

    internal UpdateForm(ClientSettings settings, Action<string> report)
    {
        Text = "Cài đặt · Remote Timer Lock";
        StartPosition = FormStartPosition.CenterParent;
        ShowInTaskbar = false;
        MinimizeBox = false;
        MaximizeBox = false;
        TopMost = true;
        var area = SystemInformation.WorkingArea;
        ClientSize = new Size(Math.Min(LogicalToDeviceUnits(780), area.Width - 40),
            Math.Min(LogicalToDeviceUnits(540), area.Height - 80));
        MinimumSize = new Size(420, 410);

        var layout = new TableLayoutPanel { Dock = DockStyle.Fill, Padding = new Padding(18) };
        var connection = new FlowLayoutPanel { Dock = DockStyle.Fill, FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoScroll = true };
        connection.Controls.Add(Heading("Kết nối thiết bị"));
        connection.Controls.Add(new Label { Text = settings.Name.Length == 0 ? "Máy chủ" : settings.Name, UseMnemonic = false, AutoSize = true });
        connection.Controls.Add(new TextBox { Text = settings.Server == "auto" ? "Tự động · LAN" : settings.Server, Width = 255, ReadOnly = true });
        connection.Controls.Add(new Label { Text = $"Chu kỳ liên lạc: {settings.PollSeconds} giây", AutoSize = true });
        var edit = new Button { Text = "Sửa kết nối", AutoSize = true };
        edit.Click += (_, _) =>
        {
            if (busy) return;
            using var setup = new SetupForm(settings);
            if (setup.ShowDialog(this) == DialogResult.OK) DialogResult = DialogResult.OK;
        };
        connection.Controls.Add(edit);

        Theme.Editor(connection);
        connection.Controls.Add(Heading("Đồng hồ nổi"));
        ClockStyle.AddEditor(connection);
        var updates = new FlowLayoutPanel { Dock = DockStyle.Fill, FlowDirection = FlowDirection.TopDown, WrapContents = false, AutoScroll = true };
        updates.Controls.Add(Heading("Cập nhật ứng dụng"));
        updates.Controls.Add(new Label { Text = "Đang dùng: " + WindowsUpdate.InstalledVersion.ToString(3), AutoSize = true });
        updates.Controls.Add(check);
        updates.Controls.Add(install);
        updates.Controls.Add(status);
        Controls.Add(layout);

        void Arrange()
        {
            bool wide = ClientSize.Width >= LogicalToDeviceUnits(650);
            int columns = wide ? 2 : 1;
            if (layout.ColumnCount == columns && layout.Controls.Count != 0) return;
            layout.SuspendLayout();
            layout.Controls.Clear();
            layout.ColumnStyles.Clear();
            layout.RowStyles.Clear();
            layout.ColumnCount = columns;
            layout.RowCount = wide ? 1 : 2;
            for (int i = 0; i < columns; i++) layout.ColumnStyles.Add(new ColumnStyle(SizeType.Percent, 100f / columns));
            for (int i = 0; i < layout.RowCount; i++) layout.RowStyles.Add(new RowStyle(SizeType.Percent, 100f / layout.RowCount));
            layout.Controls.Add(connection, 0, 0);
            layout.Controls.Add(updates, wide ? 1 : 0, wide ? 0 : 1);
            layout.ResumeLayout();
        }
        Resize += (_, _) => Arrange();
        updates.Resize += (_, _) => status.Width = Math.Max(200, updates.ClientSize.Width - 16);
        Arrange();
        Theme.Style(this, check);

        if (!update.HelperAvailable)
        {
            check.Enabled = false;
            status.Text = "Thiếu update-client.ps1 trong thư mục chương trình.";
        }

        check.Click += async (_, _) =>
        {
            if (busy) return;
            SetBusy(true);
            status.Text = "Đang kiểm tra…";
            try
            {
                available = await update.Check(lifetime.Token);
                if (!IsDisposed)
                    status.Text = available is null ? "Không có bản Windows mới." : "Có bản " + available.Version.ToString(3) + ".";
            }
            catch (Exception error) when (error is HttpRequestException or IOException or InvalidDataException or OperationCanceledException or
                System.Text.Json.JsonException or FormatException or InvalidOperationException or KeyNotFoundException)
            {
                if (!IsDisposed) report("ota_check");
                available = null;
                if (!IsDisposed) status.Text = "Không kiểm tra được bản cập nhật.";
            }
            finally { if (!IsDisposed) SetBusy(false); }
        };
        install.Click += async (_, _) =>
        {
            if (busy || available is null) return;
            SetBusy(true);
            status.Text = "Đang tải và kiểm tra SHA-256…";
            try
            {
                using var identity = WindowsIdentity.GetCurrent();
                string task = "Remote Timer Lock - " + (identity.User?.Value ?? throw new IOException("Không đọc được tài khoản."));
                var path = await update.DownloadAndVerify(available, lifetime.Token);
                if (IsDisposed) return;
                if (MessageBox.Show(this, "Thay tệp chương trình và khởi động lại Timer Lock?",
                    Text, MessageBoxButtons.YesNo, MessageBoxIcon.Question, MessageBoxDefaultButton.Button2) != DialogResult.Yes)
                {
                    status.Text = "Đã hủy cập nhật.";
                    return;
                }
                applying = true;
                status.Text = "Chờ xác nhận quyền quản trị…";
                await update.Install(path, available.Id, task);
                if (!IsDisposed) status.Text = "Đã áp dụng bản cập nhật.";
            }
            catch (Exception error) when (error is HttpRequestException or IOException or InvalidDataException or OperationCanceledException or
                UnauthorizedAccessException or System.ComponentModel.Win32Exception)
            {
                if (!IsDisposed) report(error is HttpRequestException ? "ota_download" : "ota_install");
                if (!IsDisposed)
                    status.Text = error is HttpRequestException ? "Không tải được bản cập nhật." : error.Message;
            }
            finally
            {
                applying = false;
                if (!IsDisposed) SetBusy(false);
            }
        };
        FormClosing += (_, args) =>
        {
            if (applying && args.CloseReason == CloseReason.UserClosing) args.Cancel = true;
        };
    }

    private static Label Heading(string title) => new()
    {
        Text = title, AutoSize = true, Font = new Font("Segoe UI", 13, FontStyle.Bold),
        Margin = new Padding(3, 7, 3, 12)
    };

    private void SetBusy(bool value)
    {
        busy = value;
        check.Enabled = !value && update.HelperAvailable;
        install.Enabled = !value && available is not null;
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing)
        {
            lifetime.Cancel();
            lifetime.Dispose();
            update.Dispose();
        }
        base.Dispose(disposing);
    }
}
