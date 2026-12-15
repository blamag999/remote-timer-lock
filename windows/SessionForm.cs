using System.Text.Json;
using System.Drawing.Drawing2D;

namespace TimerLock.Windows;

internal static class Theme
{
    internal static readonly Color Navy = Color.FromArgb(12, 24, 37);
    internal static readonly Color Mint = Color.FromArgb(113, 227, 196);
    internal static readonly Color Panel = Color.FromArgb(32, 54, 73);

    internal static void Style(Form form, Button? primary = null)
    {
        form.BackColor = Navy;
        form.ForeColor = Color.WhiteSmoke;
        form.Font = new Font("Segoe UI", 12);
        void Visit(Control parent)
        {
            foreach (Control child in parent.Controls)
            {
                if (child is Button button)
                {
                    button.FlatStyle = FlatStyle.Flat;
                    button.FlatAppearance.BorderSize = 0;
                    button.BackColor = button == primary ? Mint : Panel;
                    button.ForeColor = button == primary ? Navy : Color.White;
                    button.Padding = new Padding(6);
                }
                Visit(child);
            }
        }
        Visit(form);
    }
}

internal sealed class DailyUsage
{
    internal static readonly string Folder = Path.Combine(
        Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData), "TimerLock");
    private static readonly string FileName = Path.Combine(Folder, "today.json");
    private static DateTime Local => DateTime.UtcNow.AddHours(7);
    private string? session;
    private string? app;
    private long previous;
    private DateTime day;
    private Dictionary<string, long> apps = new();
    internal int Revision { get; private set; }

    internal DailyUsage()
    {
        try
        {
            var data = JsonSerializer.Deserialize<Snapshot>(File.ReadAllText(FileName));
            if (data?.Day == Local.Date && data.Apps != null)
            {
                day = data.Day;
                apps = data.Apps;
            }
        }
        catch (Exception ex) when (ex is IOException or UnauthorizedAccessException or JsonException) { }
    }

    private record Snapshot(DateTime Day, Dictionary<string, long> Apps);

    internal IReadOnlyDictionary<string, long> Current()
    {
        if (day != Local.Date)
        {
            day = Local.Date;
            apps.Clear();
            Revision++;
        }
        return apps;
    }

    internal void Record(string run, long used, string? next)
    {
        Current();
        long elapsed = TimerRules.dailyDelta(previous, used, (long)Local.TimeOfDay.TotalMilliseconds);
        if (session == run && app != null && elapsed > 0)
        {
            apps[app] = apps.GetValueOrDefault(app) + elapsed;
            Revision++;
            try
            {
                Directory.CreateDirectory(Folder);
                File.WriteAllText(FileName + ".tmp", JsonSerializer.Serialize(new Snapshot(day, apps)));
                File.Move(FileName + ".tmp", FileName, true);
            }
            catch (Exception ex) when (ex is IOException or UnauthorizedAccessException) { }
        }
        session = run;
        previous = used;
        app = next;
    }
}

internal sealed class SessionForm : Form
{
    private readonly Dial dial = new() { Dock = DockStyle.Top, Height = 235 };
    private readonly Label info = new() { Dock = DockStyle.Top, Height = 90, TextAlign = ContentAlignment.MiddleCenter };
    private readonly FlowLayoutPanel list = new() { Dock = DockStyle.Fill, AutoScroll = true,
        FlowDirection = FlowDirection.TopDown, WrapContents = false };
    private int revision = -1;

    internal SessionForm()
    {
        Text = "Timer Lock · Đang dùng";
        StartPosition = FormStartPosition.CenterScreen;
        var area = SystemInformation.WorkingArea;
        Size = new Size(Math.Min(LogicalToDeviceUnits(550), area.Width), Math.Min(LogicalToDeviceUnits(740), area.Height));
        Padding = new Padding(18);
        var resume = new Button { Text = "Tiếp tục sử dụng", Dock = DockStyle.Bottom, Height = 54 };
        resume.Click += (_, _) => Close();
        Controls.AddRange([list, info, dial, resume]);
        Theme.Style(this, resume);
        void Fit()
        {
            info.Height = Math.Max(74, Font.Height * 4);
            resume.Height = Math.Max(54, Font.Height * 2);
            dial.Height = Math.Max(90, Math.Min(LogicalToDeviceUnits(235), ClientSize.Height / 3));
            revision = -1;
        }
        Resize += (_, _) => Fit();
        Fit();
    }

    private static string Duration(long ms) => $"{ms / 60000} phút {ms / 1000 % 60} giây";

    internal void ShowTime(int seconds, int minutes, DailyUsage today, bool online)
    {
        dial.Seconds = seconds;
        dial.Minutes = minutes;
        dial.Invalidate();
        info.Text = $"Dự kiến hết lúc {DateTime.Now.AddSeconds(seconds):HH:mm}  ·  {(online ? "Đã kết nối" : "Đang kết nối")}\n" +
            $"Đã dùng {Duration(TimerRules.usageTime(minutes, seconds * 1000L))} / {minutes} phút";
        var apps = today.Current();
        if (revision == today.Revision) return;
        revision = today.Revision;
        list.SuspendLayout();
        while (list.Controls.Count > 0) list.Controls[0].Dispose();
        long total = apps.Values.Sum();
        list.Controls.Add(new Label { Text = "Hôm nay  ·  " + Duration(total), AutoSize = true, ForeColor = Theme.Mint });
        if (total == 0) list.Controls.Add(new Label { Text = "Chưa ghi nhận ứng dụng nào.", AutoSize = true });
        int width = Math.Max(1, list.ClientSize.Width - 32);
        foreach (var entry in apps.OrderByDescending(pair => pair.Value))
        {
            list.Controls.Add(new Label { Text = entry.Key + "  ·  " + Duration(entry.Value), AutoSize = true,
                MaximumSize = new Size(width, 0), UseMnemonic = false });
            list.Controls.Add(new Panel { Width = Math.Max(1, (int)(width * (double)entry.Value / Math.Max(1,total))),
                Height = 5, BackColor = Theme.Mint });
        }
        list.ResumeLayout();
    }

    private sealed class Dial : Control
    {
        internal int Seconds, Minutes;
        internal Dial() => DoubleBuffered = true;
        protected override void OnPaint(PaintEventArgs e)
        {
            int side = Math.Min(Width, Height) - 16;
            if (side <= 0) return;
            var box = new Rectangle((Width - side) / 2, 8, side, side);
            e.Graphics.SmoothingMode = SmoothingMode.AntiAlias;
            using var pen = new Pen(Theme.Panel, 9);
            e.Graphics.DrawEllipse(pen, box);
            pen.Color = Theme.Mint;
            e.Graphics.DrawArc(pen, box, -90, 360f * Seconds / Math.Max(1, Minutes * 60));
            using var font = new Font("Segoe UI", side / (Seconds >= 60000 ? 5.6f : 4.6f), FontStyle.Bold, GraphicsUnit.Pixel);
            TextRenderer.DrawText(e.Graphics, $"{Seconds / 60}:{Seconds % 60:00}", font, box, Theme.Mint,
                TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter);
        }
    }
}

internal sealed record ClockStyle(int Corner = 0, int Size = 15, int Percent = 80)
{
    private static readonly string FileName = Path.Combine(DailyUsage.Folder, "clock.json");
    internal static ClockStyle Load()
    {
        try
        {
            if (JsonSerializer.Deserialize<ClockStyle>(File.ReadAllText(FileName)) is
                { Corner: >= 0 and <= 3, Size: 12 or 15 or 19, Percent: 55 or 80 or 100 } style) return style;
        }
        catch (Exception ex) when (ex is IOException or UnauthorizedAccessException or JsonException) { }
        return new();
    }

    internal static void AddEditor(Control panel)
    {
        var current = Load();
        var corner = new ComboBox { DropDownStyle = ComboBoxStyle.DropDownList, Width = 220 };
        corner.Items.AddRange(["Trên phải", "Trên trái", "Dưới phải", "Dưới trái"]);
        corner.SelectedIndex = current.Corner;
        var size = new ComboBox { DropDownStyle = ComboBoxStyle.DropDownList, Width = 220 };
        size.Items.AddRange(["Nhỏ", "Vừa", "Lớn"]);
        int[] sizes = [12, 15, 19], levels = [55, 80, 100];
        size.SelectedIndex = Array.IndexOf(sizes, current.Size);
        var opacity = new ComboBox { DropDownStyle = ComboBoxStyle.DropDownList, Width = 220 };
        opacity.Items.AddRange(["55%", "80%", "100%"]);
        opacity.SelectedIndex = Array.IndexOf(levels, current.Percent);
        var preview = new Label { Width = 220, Height = 78, BackColor = Theme.Panel, Text = "24:59" };
        panel.Controls.AddRange([corner, size, opacity, preview]);
        Font? font = null;
        preview.Disposed += (_, _) => font?.Dispose();
        void Change(object? sender, EventArgs e)
        {
            current = new(corner.SelectedIndex, sizes[size.SelectedIndex], levels[opacity.SelectedIndex]);
            preview.TextAlign = current.Corner switch { 1 => ContentAlignment.TopLeft, 2 => ContentAlignment.BottomRight,
                3 => ContentAlignment.BottomLeft, _ => ContentAlignment.TopRight };
            preview.ForeColor = Color.FromArgb(current.Percent * 113 / 100, current.Percent * 227 / 100, current.Percent * 196 / 100);
            var old = font;
            preview.Font = font = new Font("Segoe UI", current.Size, FontStyle.Bold);
            old?.Dispose();
            if (sender == null) return;
            try
            {
                Directory.CreateDirectory(DailyUsage.Folder);
                File.WriteAllText(FileName, JsonSerializer.Serialize(current));
            }
            catch (Exception ex) when (ex is IOException or UnauthorizedAccessException)
            {
                MessageBox.Show(panel, "Không lưu được tùy chọn đồng hồ.");
            }
        }
        Change(null, EventArgs.Empty);
        corner.SelectedIndexChanged += Change;
        size.SelectedIndexChanged += Change;
        opacity.SelectedIndexChanged += Change;
    }
}
