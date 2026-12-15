using System.Diagnostics;

namespace TimerLock.Windows;

internal sealed class GateForm : Form
{
    private readonly Label title = new();
    private readonly Label status = new();
    private readonly Button start = new();

    internal GateForm(Screen monitor, Action onStart, Action<GateForm> onSettings)
    {
        StartPosition = FormStartPosition.Manual;
        FormBorderStyle = FormBorderStyle.None;
        Bounds = monitor.Bounds;
        ShowInTaskbar = false;
        TopMost = true;
        BackColor = Color.FromArgb(232, 242, 234);
        ForeColor = Color.FromArgb(20, 45, 36);
        var layout = new TableLayoutPanel { Dock = DockStyle.Fill, ColumnCount = 1, RowCount = 7 };
        layout.RowStyles.Add(new RowStyle(SizeType.Percent, 50));
        for (int i = 0; i < 5; i++) layout.RowStyles.Add(new RowStyle(SizeType.AutoSize));
        layout.RowStyles.Add(new RowStyle(SizeType.Percent, 50));

        title.MaximumSize = status.MaximumSize = new Size(Math.Max(240, monitor.Bounds.Width - 60), 0);
        title.Font = new Font("Segoe UI", 28, FontStyle.Bold);
        title.AutoSize = true;
        title.Anchor = AnchorStyles.None;
        title.TextAlign = ContentAlignment.MiddleCenter;
        layout.Controls.Add(title, 0, 1);
        status.AutoSize = true;
        status.Anchor = AnchorStyles.None;
        status.TextAlign = ContentAlignment.MiddleCenter;
        layout.Controls.Add(status, 0, 2);

        start.Text = "Bắt đầu";
        start.Anchor = AnchorStyles.None;
        start.Size = LogicalToDeviceUnits(new Size(220, 50));
        start.Click += (_, _) => onStart();
        layout.Controls.Add(start, 0, 3);

        var settings = new Button { Text = "Cài đặt", Size = LogicalToDeviceUnits(new Size(220, 50)), Anchor = AnchorStyles.None };
        settings.Click += (_, _) => onSettings(this);
        layout.Controls.Add(settings, 0, 4);

        var shutdown = new Button { Text = "Tắt máy", Size = LogicalToDeviceUnits(new Size(220, 50)), Anchor = AnchorStyles.None };
        shutdown.Click += (_, _) =>
        {
            if (MessageBox.Show(this, "Tắt máy Windows?", "Remote Timer Lock",
                MessageBoxButtons.YesNo, MessageBoxIcon.Question, MessageBoxDefaultButton.Button2) != DialogResult.Yes) return;
            try
            {
                using var process = Process.Start(new ProcessStartInfo(Path.Combine(Environment.SystemDirectory, "shutdown.exe"), "/s /t 0")
                    { UseShellExecute = false, CreateNoWindow = true });
            }
            catch (System.ComponentModel.Win32Exception)
            {
                MessageBox.Show(this, "Windows chưa nhận được yêu cầu tắt máy.", "Remote Timer Lock");
            }
        };
        layout.Controls.Add(shutdown, 0, 5);
        Controls.Add(layout);
        Theme.Style(this, start);
        FormClosing += (_, args) =>
        {
            if (args.CloseReason == CloseReason.UserClosing) args.Cancel = true;
        };
    }

    internal void UpdateText(int offer, string outcome, string feedback)
    {
        title.Text = offer > 0 ? $"Bạn được dùng trong {offer} phút" : outcome == "ended" ? "Hết thời gian" : "Máy đang khóa";
        status.Text = offer > 0 ? "Thời gian tính từ lúc bạn bấm Bắt đầu." :
            feedback.Length > 0 ? feedback : "Chờ cấp thời gian từ dashboard.";
        start.Visible = offer > 0;
    }
}

internal sealed class CounterForm : Form
{
    private readonly Label text = new()
    {
        Dock = DockStyle.Fill, ForeColor = Color.White, TextAlign = ContentAlignment.MiddleCenter,
        Font = new Font("Segoe UI", 12, FontStyle.Bold)
    };

    internal CounterForm()
    {
        StartPosition = FormStartPosition.Manual;
        FormBorderStyle = FormBorderStyle.None;
        ShowInTaskbar = false;
        TopMost = true;
        Controls.Add(text);
        ApplyStyle();
    }

    private ClockStyle style = new();
    internal void ApplyStyle()
    {
        style = ClockStyle.Load();
        Opacity = style.Percent / 100.0;
        var old = text.Font;
        text.Font = new Font("Segoe UI", style.Size, FontStyle.Bold);
        old.Dispose();
    }

    protected override bool ShowWithoutActivation => true;
    protected override CreateParams CreateParams
    {
        get
        {
            var parameters = base.CreateParams;
            parameters.ExStyle |= 0x08000000 | 0x20 | 0x80;
            return parameters;
        }
    }

    protected override void WndProc(ref Message message)
    {
        if (message.Msg == 0x84) message.Result = new IntPtr(-1);
        else base.WndProc(ref message);
    }

    internal void UpdateText(int seconds, int level, string warning)
    {
        var area = Screen.PrimaryScreen?.WorkingArea ?? SystemInformation.WorkingArea;
        int scale = style.Size * DeviceDpi / 96;
        Size = warning.Length > 0 ? new Size(24 * scale, 5 * scale) : new Size(9 * scale, 3 * scale);
        Location = new Point(style.Corner % 2 == 0 ? area.Right - Width - 12 : area.Left + 12,
            style.Corner < 2 ? area.Top + 12 : area.Bottom - Height - 12);
        text.ForeColor = level == 0 ? Theme.Mint : Color.White;
        BackColor = level switch
        {
            2 when seconds % 2 == 0 => Color.FromArgb(127, 29, 42),
            2 => Color.FromArgb(163, 38, 48),
            1 => Color.FromArgb(120, 69, 0),
            _ => Theme.Panel
        };
        text.Text = $"{seconds / 60}:{seconds % 60:00}{warning}";
    }
}
