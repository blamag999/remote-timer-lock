using Microsoft.Win32;

namespace TimerLock.Windows;

internal sealed class TimerApplication : ApplicationContext
{
    private readonly ClientSettings settings;
    private readonly DeviceClient client;
    private readonly WindowsScreen screen = new();
    private readonly CancellationTokenSource lifetime = new();
    private readonly SynchronizationContext ui = SynchronizationContext.Current!;
    private readonly System.Windows.Forms.Timer network = new();
    private readonly System.Windows.Forms.Timer display = new();
    private readonly List<GateForm> gates = [];
    private readonly CounterForm counter = new();
    private readonly string session = Guid.NewGuid().ToString("N");
    private string? run;
    private string? lastApp;
    private string outcome = "none";
    private string feedback = "";
    private long source;
    private long usageSource;
    private long deadline;
    private int offer;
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
    private bool settingsOpen;
    private bool announcedReady;

    internal TimerApplication(ClientSettings settings)
    {
        this.settings = settings;
        client = new DeviceClient(settings);
        network.Tick += async (_, _) => { network.Stop(); await Poll(); };
        display.Tick += (_, _) => { display.Stop(); Refresh(); };
        screen.Changed += DisplayChanged;
        SystemEvents.DisplaySettingsChanged += DisplaysChanged;
        SystemEvents.SessionSwitch += SessionChanged;
        Refresh();
        RequestPoll();
    }

    private static long Now => Environment.TickCount64;
    private long MillisLeft => Math.Max(0, deadline - Now);
    private int SecondsLeft => (int)((MillisLeft + 999) / 1000);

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
        if (offer == 0) return;
        initialMinutes = offer;
        deadline = Now + offer * 60_000L;
        offer = 0;
        warningLevel = 0;
        warningUntil = 0;
        run = Guid.NewGuid().ToString("N");
        usageSource = source;
        Refresh();
        RequestPoll();
    }

    // Reuse the visible counter tick. Queue only changes and normal poll boundaries.
    private void SampleUsage(bool force = false, bool end = false)
    {
        if (run is null) return;
        long now = Now;
        end |= now >= deadline;
        string? app = !end && !sessionLocked && screen.Interactive ? screen.ForegroundApp() : null;
        if (!end && app == lastApp && (!force || app == null)) return;
        lastApp = app;
        client.QueuePoint(run, Math.Min(now, deadline), app, usageSource);
        if (end) run = null;
    }

    private void Expire()
    {
        if (deadline == 0 || MillisLeft > 0) return;
        SampleUsage(end: true);
        deadline = 0;
        outcome = "ended";
        RequestPoll();
    }

    private void Apply(JsonElementCommand command, long sent)
    {
        if (command.Id <= client.Applied || command.Minutes is < 0 or > 1440 ||
            (command.Minutes > 0 && (command.ValidMs is < 1 or > 1_800_000 || Now - sent >= command.ValidMs)))
            return;
        client.SetApplied(command.Id);
        SampleUsage(end: true);
        deadline = 0;
        offer = command.Minutes;
        if (offer > 0) source = command.Id;
        outcome = offer > 0 ? "none" : "locked";
        pollAgain = true;
    }

    private async Task Poll()
    {
        if (!active || polling) return;
        polling = true;
        lastPoll = Now;
        try
        {
            if (!client.Registered) await client.Register(lifetime.Token);
            Expire();
            int seconds = SecondsLeft;
            SampleUsage(force: true);
            client.FlushPoints();
            long sent = Now;
            using var result = await client.Poll(session, Guid.NewGuid().ToString("N"), seconds, offer,
                source, outcome, lifetime.Token);
            if (!active) return;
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
        catch (Exception error) when (error is HttpRequestException or IOException or
            InvalidOperationException or System.Text.Json.JsonException or OperationCanceledException or KeyNotFoundException)
        {
            if (!active) return;
            if (failures == 0) client.RecordError(error is PairingException ? "pairing" : "network");
            failures = Math.Min(4, failures + 1);
            retryAt = Now + Math.Min(240_000L, settings.PollSeconds * 1000L * (1 << failures));
            if (error is PairingException)
            {
                SampleUsage(end: true);
                deadline = 0;
                offer = 0;
                outcome = "locked";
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
                pollAgain = false;
                Refresh();
                if (failures > 0 || urgent) RequestPoll();
                else Schedule(network, settings.PollSeconds * 1000L);
            }
        }
    }

    private void Refresh()
    {
        display.Stop();
        if (!active) return;
        Expire();
        int seconds = SecondsLeft;
        SampleUsage();
        bool visible = screen.Interactive && !sessionLocked;
        if (seconds > 0)
        {
            CloseGates();
            if (!visible)
            {
                counter.Hide();
                Schedule(display, MillisLeft);
                return;
            }
            int level = seconds <= 60 ? 2 : seconds <= 300 && initialMinutes >= 5 ? 1 : 0;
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
            foreach (var gate in gates) gate.UpdateText(offer, outcome, feedback);
        }
    }

    private void OpenSettings(GateForm owner)
    {
        if (settingsOpen || SecondsLeft > 0) return;
        settingsOpen = true;
        try
        {
            using var form = new UpdateForm(settings, client.RecordError);
            form.ShowDialog(owner);
        }
        finally { settingsOpen = false; }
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
            counter.Dispose();
            screen.Dispose();
            client.Dispose();
            lifetime.Dispose();
        }
        base.Dispose(disposing);
    }

    private readonly record struct JsonElementCommand(long Id, int Minutes, long ValidMs);
}
