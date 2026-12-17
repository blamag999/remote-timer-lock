using Microsoft.Win32;

namespace TimerLock.Windows;

internal sealed class TimerApplication : ApplicationContext
{
    private ClientSettings settings;
    private DeviceClient client;
    private readonly WindowsScreen screen = new();
    private readonly CancellationTokenSource lifetime = new();
    private readonly SynchronizationContext ui = SynchronizationContext.Current!;
    private readonly System.Windows.Forms.Timer network = new();
    private readonly System.Windows.Forms.Timer display = new();
    private readonly List<GateForm> gates = [];
    private readonly DailyUsage today = new();
    private SessionForm? details;
    private readonly NotifyIcon tray = new() { Icon = SystemIcons.Information, Text = "Timer Lock · Đang dùng" };
    private readonly CounterForm counter = new();
    private readonly string session = Guid.NewGuid().ToString("N");
    private string? run;
    private string? lastApp;
    private readonly TimerState timer = new(() => Now);
    private string feedback = "";
    private long usageSource;
    private int initialMinutes;
    private int warningLevel;
    private long warningUntil;
    private int failures;
    private bool active = true;
    private bool polling;
    private bool pollAgain;
    private bool sessionLocked;
    private long retryAt;
    private long lastPoll = -1000L;
    private bool settingsOpen, reload;
    private bool announcedReady;

    internal TimerApplication(ClientSettings settings)
    {
        this.settings = settings;
        client = new DeviceClient(settings);
        tray.MouseClick += (_, _) =>
        {
            if (!active || SecondsLeft <= 0 || sessionLocked || !screen.Interactive) return;
            if (details == null || details.IsDisposed) details = new SessionForm();
            details.ShowTime(SecondsLeft, initialMinutes, today, announcedReady && failures == 0);
            details.Show();
            details.Activate();
        };
        network.Tick += async (_, _) => { network.Stop(); await Poll(); };
        display.Tick += (_, _) => { display.Stop(); Refresh(); };
        screen.Changed += DisplayChanged;
        SystemEvents.DisplaySettingsChanged += DisplaysChanged;
        SystemEvents.SessionSwitch += SessionChanged;
        Refresh();
        RequestPoll();
    }

    private static long Now => Environment.TickCount64;
    private long MillisLeft => timer.millisLeft();
    private int SecondsLeft => timer.remaining();

    private void DisplaysChanged(object? sender, EventArgs args) => ui.Post(_ =>
    {
        if (!active) return;
        CloseGates();
        Refresh();
    }, null);

    private void SessionChanged(object? sender, SessionSwitchEventArgs args) => ui.Post(_ =>
    {
        if (!active || args.Reason is not (SessionSwitchReason.SessionLock or SessionSwitchReason.SessionUnlock)) return;
        sessionLocked = args.Reason == SessionSwitchReason.SessionLock;
        DisplayChanged();
    }, null);

    private void DisplayChanged()
    {
        if (!active) return;
        Refresh();
        RequestPoll();
    }

    private void RecordError(string code) =>
        client.RecordError(code, screen.Interactive && !sessionLocked, MillisLeft > 0);

    private void RequestPoll()
    {
        if (!active) return;
        if (polling)
        {
            pollAgain = true;
            return;
        }
        Schedule(network, Math.Max(1, Math.Max(retryAt, lastPoll + 1000L) - Now));
    }

    private static void Schedule(System.Windows.Forms.Timer timer, long delay)
    {
        timer.Stop();
        timer.Interval = (int)Math.Clamp(delay, 1, int.MaxValue);
        timer.Start();
    }

    private void StartUsage()
    {
        initialMinutes = timer.offered;
        if (!timer.start()) return;
        warningLevel = 0;
        warningUntil = 0;
        run = Guid.NewGuid().ToString("N");
        usageSource = timer.source;
        Refresh();
        RequestPoll();
    }

    // Reuse the visible counter tick. Queue only changes and normal poll boundaries.
    private void SampleUsage(bool force = false, bool end = false)
    {
        if (run is null) return;
        long left = timer.millisLeft();
        end |= left == 0;
        string? app = !end && !sessionLocked && screen.Interactive ? screen.ForegroundApp() : null;
        if (!TimerRules.sample(end, app != lastApp, force, app != null)) return;
        lastApp = app;
        long used = TimerRules.usageTime(initialMinutes, left);
        today.Record(run, used, app);
        client.QueuePoint(run, used, app, usageSource);
        if (end) run = null;
    }

    private void Expire()
    {
        if (!timer.expire()) return;
        SampleUsage(end: true);
        RequestPoll();
    }

    private void Apply(JsonElementCommand command, long sent)
    {
        if (command.Minutes > 60 || !TimerRules.accepts(command.Id, client.Applied, command.Minutes, command.ValidMs, Now - sent))
            return;
        client.SetApplied(command.Id);
        SampleUsage(end: true);
        timer.command(command.Minutes, command.Id);
        pollAgain = true;
    }

    private async Task Poll()
    {
        if (!active || polling) return;
        polling = true;
        lastPoll = Now;
        try
        {
            if (reload)
            {
                var next = ClientSettings.Load();
                client.FlushPoints();
                var replacement = new DeviceClient(next);
                client.Dispose();
                client = replacement;
                if (next.Token != settings.Token || next.Server != settings.Server) timer.Lock("locked");
                settings = next;
                reload = false;
            }
            if (!client.Registered) await client.Register(lifetime.Token);
            Expire();
            int seconds = SecondsLeft;
            SampleUsage(force: true);
            client.FlushPoints();
            long sent = Now;
            using var result = await client.Poll(session, Guid.NewGuid().ToString("N"), seconds, timer.offered,
                timer.source, timer.outcome, timer.paused, screen.Interactive && !sessionLocked, lifetime.Token);
            if (!active) return;
            if (result.RootElement.TryGetProperty("device_name", out var name) &&
                name.GetString() is { Length: > 0 } label && label != settings.Name)
                settings = settings with { Name = label };
            if (result.RootElement.TryGetProperty("command", out var cmd))
            {
                var command = new JsonElementCommand(cmd.GetProperty("id").GetInt64(),
                    cmd.GetProperty("minutes").GetInt32(),
                    cmd.TryGetProperty("valid_ms", out var valid) ? valid.GetInt64() : 0);
                Apply(command, sent);
            }
            feedback = "";
            AnnounceReady();
            failures = 0;
            retryAt = 0;
        }
        catch (Exception error) when (error is HttpRequestException or IOException or System.Net.Sockets.SocketException or
            InvalidDataException or UnauthorizedAccessException or System.Security.Cryptography.CryptographicException or FormatException or
            InvalidOperationException or System.Text.Json.JsonException or OperationCanceledException or KeyNotFoundException)
        {
            if (!active) return;
            if (error is PairingException && screen.Interactive && !sessionLocked && failures == 0) RecordError("pairing");
            failures = Math.Min(4, failures + 1);
            retryAt = Now + Math.Min(240_000L, settings.PollSeconds * 1000L * (1 << failures));
            if (error is PairingException)
            {
                SampleUsage(end: true);
                timer.Lock("locked");
                feedback = "Kiểm tra token hoặc ghép lại thiết bị.";
            }
            else feedback = "Chưa liên lạc được với máy chủ.";
        }
        finally
        {
            polling = false;
            if (active)
            {
                bool urgent = pollAgain;
                if (reload && urgent) retryAt = 0;
                pollAgain = false;
                Refresh();
                if (failures > 0 || urgent) RequestPoll();
                else Schedule(network, TimerRules.interval(settings.PollSeconds, screen.Interactive && !sessionLocked) * 1000L);
            }
        }
    }

    private void Refresh()
    {
        display.Stop();
        if (!active) return;
        timer.setScreenOn(screen.Interactive && !sessionLocked);
        Expire();
        int seconds = SecondsLeft;
        SampleUsage();
        bool visible = screen.Interactive && !sessionLocked;
        tray.Visible = visible && seconds > 0;
        if (!tray.Visible || details?.IsDisposed == true)
        {
            details?.Dispose();
            details = null;
        }
        if (seconds > 0)
        {
            CloseGates();
            if (!visible)
            {
                counter.Hide();
                return;
            }
            int level = TimerRules.warning(seconds, initialMinutes);
            if (level > warningLevel)
            {
                warningLevel = level;
                warningUntil = Now + 6500L;
            }
            var warning = Now >= warningUntil ? "" : level switch
            {
                1 => "\nSắp hết giờ, lưu công việc lại",
                2 => "\nSắp hết thời gian dùng máy",
                _ => ""
            };
            details?.ShowTime(seconds, initialMinutes, today, announcedReady && failures == 0);
            counter.UpdateText(seconds, level, warning);
            if (!counter.Visible) counter.Show();
            Schedule(display, Math.Max(1, (MillisLeft - 1) % 1000 + 1));
            return;
        }
        counter.Hide();
        if (visible)
        {
            if (gates.Count == 0)
            {
                foreach (var monitor in Screen.AllScreens)
                {
                    var gate = new GateForm(monitor, StartUsage, OpenSettings);
                    gates.Add(gate);
                    gate.Show();
                }
            }
            foreach (var gate in gates) gate.UpdateText(timer.offered, timer.outcome, feedback);
        }
    }

    private void OpenSettings(GateForm owner)
    {
        if (settingsOpen || SecondsLeft > 0) return;
        settingsOpen = true;
        try
        {
            if (settings.Pin.Length > 0)
            {
                using var auth = new SetupForm(settings, authenticateOnly: true);
                if (auth.ShowDialog(owner) != DialogResult.OK) return;
            }
            if (SecondsLeft > 0 || owner.IsDisposed) return;
            SupportFiles.Ensure();
            using var form = new UpdateForm(settings, RecordError);
            if (form.ShowDialog(owner) == DialogResult.OK)
            {
                retryAt = 0;
                failures = 0;
                reload = true;
                RequestPoll();
            }
        }
        catch (Exception error) when (error is IOException or UnauthorizedAccessException or System.ComponentModel.Win32Exception)
        {
            MessageBox.Show(owner, "Không mở được cài đặt. " + error.Message, "Timer Lock");
        }
        finally { settingsOpen = false; counter.ApplyStyle(); }
    }

    private void AnnounceReady()
    {
        if (announcedReady) return;
        announcedReady = true;
        var root = AppContext.BaseDirectory;
        var marker = Path.Combine(root, "update-health.txt");
        if (!File.Exists(marker)) return;
        try
        {
            var directory = File.ReadAllText(marker).Trim();
            if (!System.Text.RegularExpressions.Regex.IsMatch(directory, @"\A\.rtl-health-[a-f0-9]{32}\z")) return;
            var proof = Path.Combine(root, directory);
            var temp = Path.Combine(proof, "ready.tmp");
            File.WriteAllText(temp, Environment.ProcessId + "|" + WindowsUpdate.InstalledVersion.ToString(3));
            File.Move(temp, Path.Combine(proof, "ready"), overwrite: true);
        }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
    }

    private void CloseGates()
    {
        foreach (var gate in gates) gate.Dispose();
        gates.Clear();
    }

    protected override void Dispose(bool disposing)
    {
        if (disposing && active)
        {
            active = false;
            SystemEvents.DisplaySettingsChanged -= DisplaysChanged;
            SystemEvents.SessionSwitch -= SessionChanged;
            screen.Changed -= DisplayChanged;
            lifetime.Cancel();
            network.Dispose();
            display.Dispose();
            CloseGates();
            details?.Dispose();
            tray.Dispose();
            counter.Dispose();
            screen.Dispose();
            client.Dispose();
            lifetime.Dispose();
        }
        base.Dispose(disposing);
    }

    private readonly record struct JsonElementCommand(long Id, int Minutes, long ValidMs);
}
