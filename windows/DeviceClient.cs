using System.Net;
using System.Net.Http.Headers;
using System.Text;
using System.Text.Json;

namespace TimerLock.Windows;

internal sealed class PairingException : IOException { }

internal sealed record UsageSample(long Sequence, string Run, long Time, string? App, long Source)
{
    internal object?[] Wire() => [Sequence, Run, Time, App, Source];
}

internal sealed record Diagnostic(string Id, long At, string Code, bool? Interactive = null, bool? Running = null);

internal sealed class ClientState
{
    public string Client { get; set; } = Guid.NewGuid().ToString("N");
    public string Binding { get; set; } = "";
    public bool Registered { get; set; }
    public long Applied { get; set; }
    public long Sequence { get; set; }
    public List<Diagnostic> Errors { get; set; } = [];
    public List<UsageSample> Pending { get; set; } = [];
}

internal sealed class DeviceClient : IDisposable
{
    private readonly ClientSettings settings;
    private readonly HttpClient http;
    private readonly string path;
    private readonly ClientState state;

    private readonly Discovery discovery;
    internal string Name { get; private set; } = "";
    internal DeviceClient(ClientSettings settings, bool preview = false)
    {
        this.settings = settings;
        var folder = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "RemoteTimerLock");
        Directory.CreateDirectory(folder);
        path = Path.Combine(folder, "state.json");
        state = File.Exists(path)
            ? JsonSerializer.Deserialize<ClientState>(File.ReadAllText(path)) ?? throw new InvalidDataException()
            : new ClientState();
        var binding = Convert.ToHexString(System.Security.Cryptography.SHA256.HashData(
            System.Text.Encoding.UTF8.GetBytes(settings.Server + "\n" + settings.Token)));
        if (state.Binding != binding)
        {
            state.Registered = false;
            state.Applied = 0;
            state.Pending.Clear();
            state.Errors.Clear();
            state.Binding = binding;
        }
        if (!preview) Save(state.Applied, state.Sequence, state.Pending);
        http = new HttpClient(new HttpClientHandler
        {
            AllowAutoRedirect = false,
            UseProxy = settings.Server.StartsWith("https:", StringComparison.Ordinal)
        })
        {
            BaseAddress = settings.Server == "auto" ? null : new Uri(settings.Server),
            Timeout = TimeSpan.FromSeconds(8),
            MaxResponseContentBufferSize = 8192
        };
        discovery = new Discovery(http, settings);
        if (settings.Server != "auto") http.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", settings.Token);
    }

    internal bool Registered => state.Registered;
    internal long Applied => state.Applied;
    internal void SetApplied(long id) => Save(id, state.Sequence, state.Pending);

    private bool pointsChanged;

    internal void QueuePoint(string run, long time, string? app, long source)
    {
        state.Pending.Add(new UsageSample(++state.Sequence, run, time, app, source));
        if (state.Pending.Count > 128) state.Pending.RemoveAt(0);
        pointsChanged = true;
    }

    internal void FlushPoints()
    {
        if (pointsChanged) Save(state.Applied, state.Sequence, state.Pending);
    }

    private void Save(long applied, long sequence, List<UsageSample> pending)
    {
        var next = new ClientState
        {
            Client = state.Client, Binding = state.Binding, Registered = state.Registered,
            Applied = applied, Sequence = sequence, Pending = pending, Errors = state.Errors
        };
        var temp = path + ".tmp";
        try
        {
            using (var output = File.Create(temp))
            {
                JsonSerializer.Serialize(output, next);
                output.Flush(flushToDisk: true);
            }
            File.Move(temp, path, overwrite: true);
            state.Applied = applied;
            state.Sequence = sequence;
            state.Pending = pending;
            pointsChanged = false;
        }
        finally
        {
            if (File.Exists(temp)) File.Delete(temp);
        }
    }

    internal async Task Register(CancellationToken cancel, bool preview = false)
    {
        using var content = JsonBody(new { client = state.Client });
        using var response = await discovery.Post("/api/register", content, cancel);
        response.EnsureSuccessStatusCode();
        using var reply = JsonDocument.Parse(await response.Content.ReadAsByteArrayAsync(cancel));
        if (!reply.RootElement.GetProperty("paired").GetBoolean()) throw new PairingException();
        Name = reply.RootElement.TryGetProperty("name", out var name) ? name.GetString() ?? "" : "";
        if (preview) return;
        state.Registered = true;
        try { Save(state.Applied, state.Sequence, state.Pending); }
        catch { state.Registered = false; throw; }
    }

    internal async Task Check(CancellationToken cancel)
    {
        if (settings.Server == "auto") await discovery.Resolve(cancel);
        else throw new IOException("Với URL thủ công, bấm Lưu để xác thực và ghép máy.");
    }

    internal void RecordError(string code, bool interactive, bool running)
    {
        if (!TimerRules.report(code, interactive)) return;
        var now = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds();
        if (state.Errors.LastOrDefault() is { } last && last.Code == code && TimerRules.duplicate(now - last.At)) return;
        state.Errors.Add(new Diagnostic(Guid.NewGuid().ToString("N"), now, code, interactive, running));
        if (state.Errors.Count > 100) state.Errors.RemoveAt(0);
        SaveErrors();
    }

    private void SaveErrors()
    {
        try { Save(state.Applied, state.Sequence, state.Pending); }
        catch (IOException) { }
        catch (UnauthorizedAccessException) { }
    }

    internal async Task<JsonDocument> Poll(string session, string nonce, int remaining, int offer, long source,
        string outcome, bool paused, bool interactive, CancellationToken cancel)
    {
        if (state.Errors.RemoveAll(item => item.Code == "network") > 0) SaveErrors();
        var error = state.Errors.FirstOrDefault();
        using var content = JsonBody(new
        {
            diagnostic = error == null ? null : new { id = error.Id, at = error.At, code = error.Code, detail = 0, os = Environment.OSVersion.Version.Build, interactive = error.Interactive, running = error.Running },
            client = state.Client, session, nonce, applied = state.Applied, remaining, offered = offer,
            source, outcome, paused, interactive, stage = TimerRules.stage(offer, remaining),
            platform = "windows", client_version = WindowsUpdate.InstalledVersion.ToString(3), poll_seconds = TimerRules.interval(settings.PollSeconds, interactive),
            usage_samples = state.Pending.Take(16).Select(sample => sample.Wire()).ToArray()
        });
        using var response = await discovery.Post("/api/poll", content, cancel);
        if (response.StatusCode is HttpStatusCode.PreconditionFailed or HttpStatusCode.Conflict or HttpStatusCode.Unauthorized)
            throw new PairingException();
        response.EnsureSuccessStatusCode();
        var json = JsonDocument.Parse(await response.Content.ReadAsByteArrayAsync(cancel));
        try
        {
            if (json.RootElement.GetProperty("nonce").GetString() != nonce)
                throw new InvalidDataException("Phản hồi không khớp.");
            if (error != null && json.RootElement.TryGetProperty("diagnostic_ack", out var receipt)
                && receipt.GetString() == error.Id && state.Errors.Remove(error)) SaveErrors();
            if (json.RootElement.TryGetProperty("usage_ack", out var ack))
            {
                var sequence = ack.GetInt64();
                if (sequence > 0 && sequence <= state.Sequence && state.Pending.Any(item => item.Sequence <= sequence))
                    Save(state.Applied, state.Sequence, state.Pending.Where(item => item.Sequence > sequence).ToList());
            }
            return json;
        }
        catch
        {
            json.Dispose();
            throw;
        }
    }

    private static StringContent JsonBody(object value) =>
        new(JsonSerializer.Serialize(value), Encoding.UTF8, "application/json");

    public void Dispose() => http.Dispose();
}
