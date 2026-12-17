using System.Text.Json;
using System.Drawing.Drawing2D;

namespace TimerLock.Windows;

internal static class Theme
{
    private static readonly string[] Palettes = [
    "#F5F7FB #FFFFFF #1E293B #475569 #64748B #2563EB #FFFFFF #E8EFFC #166534 #92400E #9B2539",
    "#111827 #1F2937 #F1F5F9 #CBD5E1 #94A3B8 #93C5FD #172554 #243B63 #86EFAC #FCD34D #FFB9C2",
    "#F7F7FC #FFFFFF #242438 #52526B #71718B #5145CD #FFFFFF #EEECFC #166534 #92400E #9B2539",
    "#18182A #25253B #F5F3FF #D1D1E6 #A5A5BD #B9B4FF #25204D #39335F #86EFAC #FCD34D #FFB9C2",
    "#FAF9F6 #FFFFFF #292D32 #525B56 #68766E #34665C #FFFFFF #E8EFEB #166534 #92400E #9B2539",
    "#1B211F #29312E #F4F4F0 #C5D1CA #9CAEA4 #A2D5C5 #183B32 #304B42 #86EFAC #FCD34D #FFB9C2"
    ];
    private static readonly string FileName = Path.Combine(DailyUsage.Folder, "appearance.txt");
    private static int choice = Read();
    private static Color[] colors = Resolve();
    internal static Color Navy => colors[0];
    internal static Color Mint => colors[5];
    internal static Color Panel => colors[7];
    private static readonly Dictionary<Form, Button?> Forms = new();

    private static int Read()
    {
        try { return int.TryParse(File.ReadAllText(FileName), out var n) && n is >= 0 and < 9 ? n : 0; }
        catch (Exception ex) when (ex is IOException or UnauthorizedAccessException) { return 0; }
    }

    private static Color[] Resolve()
    {
        bool dark = choice % 3 == 2;
        if (choice % 3 == 0)
        {
            try { dark = Microsoft.Win32.Registry.GetValue(
                @"HKEY_CURRENT_USER\Software\Microsoft\Windows\CurrentVersion\Themes\Personalize",
                "AppsUseLightTheme", 1) is 0; }
            catch (System.Security.SecurityException) { dark = false; }
        }
        return Palettes[choice / 3 * 2 + (dark ? 1 : 0)].Split(' ').Select(ColorTranslator.FromHtml).ToArray();
    }

    internal static void Editor(Control page)
    {
        var theme = new ComboBox { AccessibleName = "Chủ đề", DropDownStyle = ComboBoxStyle.DropDownList, Width = 210 };
        var mode = new ComboBox { AccessibleName = "Chế độ", DropDownStyle = ComboBoxStyle.DropDownList, Width = 210 };
        theme.Items.AddRange(["Soft Blue", "Indigo", "Warm Neutral"]);
        mode.Items.AddRange(["Theo hệ thống", "Sáng", "Tối"]);
        theme.SelectedIndex = choice / 3;
        mode.SelectedIndex = choice % 3;
        page.Controls.AddRange([new Label { Text = "Giao diện", AutoSize = true }, theme, mode]);
        void Change(object? sender, EventArgs args)
        {
            var next = theme.SelectedIndex * 3 + mode.SelectedIndex;
            try {
                Directory.CreateDirectory(DailyUsage.Folder);
                File.WriteAllText(FileName, next.ToString());
            } catch (Exception ex) when (ex is IOException or UnauthorizedAccessException) {
                MessageBox.Show(page, "Không lưu được");
                theme.SelectedIndex = choice / 3;
                mode.SelectedIndex = choice % 3;
                return;
            }
            choice = next;
            colors = Resolve();
            foreach (var (form, button) in Forms.ToArray()) Paint(form, button);
        }
        theme.SelectionChangeCommitted += Change;
        mode.SelectionChangeCommitted += Change;
    }

    internal static void Style(Form form, Button? primary = null)
    {
        Forms[form] = primary;
        form.Activated += (_, _) =>
        {
            if (choice % 3 != 0) return;
            var next = Resolve();
            if (colors.SequenceEqual(next)) return;
            colors = next;
            foreach (var (open, button) in Forms.ToArray()) Paint(open, button);
        };
        form.Disposed += (_, _) => Forms.Remove(form);
        form.Font = new Font("Segoe UI", 12);
        Paint(form, primary);
    }

    private static void Paint(Form form, Button? primary)
    {
        form.BackColor = Navy;
        form.ForeColor = colors[2];
        void Visit(Control parent)
        {
            foreach (Control child in parent.Controls)
            {
                if (child is Button button)
                {
                    button.FlatStyle = FlatStyle.Flat;
                    button.FlatAppearance.BorderSize = 0;
                    button.BackColor = button == primary ? Mint : Panel;
                    button.ForeColor = button == primary ? colors[6] : colors[2];
                    button.Padding = new Padding(6);
                }
                if (child is TextBoxBase or NumericUpDown or ComboBox) {
                    child.BackColor = colors[1];
                    child.ForeColor = colors[2];
                }
                if (child is Label { Tag: "clock-preview" } preview)
                {
                    preview.BackColor = Panel;
                    preview.ForeColor = Mint;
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
        Text = "Timer Lock · Đang sử dụng";
        StartPosition = FormStartPosition.CenterScreen;
        var area = SystemInformation.WorkingArea;
        Size = new Size(Math.Min(LogicalToDeviceUnits(550), area.Width), Math.Min(LogicalToDeviceUnits(740), area.Height));
        Padding = new Padding(18);
        var resume = new Button { Text = "Tiếp tục", Dock = DockStyle.Bottom, Height = 54 };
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
        info.Text = $"Kết thúc lúc {DateTime.Now.AddSeconds(seconds):HH:mm}  ·  {(online ? "Đã kết nối" : "Đang kết nối")}\n" +
            $"Đã dùng {Duration(TimerRules.usageTime(minutes, seconds * 1000L))} / {minutes} phút";
        var apps = today.Current();
        if (revision == today.Revision) return;
        revision = today.Revision;
        list.SuspendLayout();
        while (list.Controls.Count > 0) list.Controls[0].Dispose();
        long total = apps.Values.Sum();
        list.Controls.Add(new Label { Text = "Hôm nay  ·  " + Duration(total), AutoSize = true, ForeColor = Theme.Mint });
        if (total == 0) list.Controls.Add(new Label { Text = "Chưa có dữ liệu", AutoSize = true });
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
        var preview = new Label { Width = 220, Height = 78, BackColor = Theme.Panel, Tag = "clock-preview", Text = "24:59" };
        panel.Controls.AddRange([corner, size, opacity, preview]);
        Font? font = null;
        preview.Disposed += (_, _) => font?.Dispose();
        void Change(object? sender, EventArgs e)
        {
            current = new(corner.SelectedIndex, sizes[size.SelectedIndex], levels[opacity.SelectedIndex]);
            preview.TextAlign = current.Corner switch { 1 => ContentAlignment.TopLeft, 2 => ContentAlignment.BottomRight,
                3 => ContentAlignment.BottomLeft, _ => ContentAlignment.TopRight };
            preview.ForeColor = Theme.Mint;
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
