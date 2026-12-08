using System.Net;
using System.Net.Http.Headers;
using System.Text;

namespace TimerLock.Windows;

internal sealed class PairingException : IOException { }

internal sealed record UsageSample(long Sequence, string Run, long Time, string? App, long Source)
{
    internal object?[] Wire() => [Sequence, Run, Time, App, Source];
}

internal sealed class ClientState
{
    public string Client { get; set; } = Guid.NewGuid().ToString("N");
    public string Binding { get; set; } = "";
    public bool Registered { get; set; }
    public long Applied { get; set; }
    public long Sequence { get; set; }
    public List<UsageSample> Pending { get; set; } = [];

    // Keep the v1.0.0 on-disk schema and original SHA-256 binding.
    internal static ClientState Parse(string text)
    {
        using var json = JsonDocument.Parse(text);
        var root = json.RootElement;
        var state = new ClientState();
        if (root.TryGetProperty("Client", out var client)) state.Client = client.GetString() ?? throw new InvalidDataException();
        if (root.TryGetProperty("Binding", out var binding)) state.Binding = binding.GetString() ?? throw new InvalidDataException();
        if (root.TryGetProperty("Registered", out var registered)) state.Registered = registered.GetBoolean();
        if (root.TryGetProperty("Applied", out var applied)) state.Applied = applied.GetInt64();
        if (root.TryGetProperty("Sequence", out var sequence)) state.Sequence = sequence.GetInt64();
        if (root.TryGetProperty("Pending", out var pending))
            state.Pending = pending.EnumerateArray().Select(item => new UsageSample(
                item.GetProperty("Sequence").GetInt64(),
                item.GetProperty("Run").GetString() ?? throw new InvalidDataException(),
                item.GetProperty("Time").GetInt64(),
                item.GetProperty("App").GetString(),
                item.GetProperty("Source").GetInt64())).ToList();
        return state;
    }

    internal string ToJson() => JsonWire.Serialize(new
    {
        Client, Binding, Registered, Applied, Sequence,
        Pending = Pending.Select(item => new { item.Sequence, item.Run, item.Time, item.App, item.Source }).ToArray()
    });
}

internal sealed class DeviceClient : IDisposable
{
    private readonly ClientSettings settings;
    private readonly HttpClient http;
    private readonly string path;
    private readonly ClientState state;

    internal DeviceClient(ClientSettings settings)
    {
        this.settings = settings;
        var folder = Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),
            "RemoteTimerLock");
        Directory.CreateDirectory(folder);
        path = Path.Combine(folder, "state.json");
        state = File.Exists(path)
            ? ClientState.Parse(File.ReadAllText(path))
            : new ClientState();
        var binding = FrameworkCompat.Sha256(Encoding.UTF8.GetBytes(settings.Server + "\n" + settings.Token));
        if (state.Binding != binding)
        {
            state.Registered = false;
            state.Applied = 0;
            state.Pending.Clear();
            state.Binding = binding;
        }
        Save(state.Applied, state.Sequence, state.Pending);
        http = new HttpClient(new HttpClientHandler
        {
            AllowAutoRedirect = false,
            UseProxy = settings.Server.StartsWith("https:", StringComparison.Ordinal)
        })
        {
            BaseAddress = new Uri(settings.Server),
            Timeout = TimeSpan.FromSeconds(8),
            MaxResponseContentBufferSize = 8192
        };
        http.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", settings.Token);
    }

    internal bool Registered => state.Registered;
    internal long Applied => state.Applied;
    internal void SetApplied(long id) => Save(id, state.Sequence, state.Pending);

    internal void StorePoint(string run, long time, string? app, long source)
    {
        var sequence = state.Sequence + 1;
        var pending = state.Pending.Skip(Math.Max(0, state.Pending.Count - 127)).Concat(new[] { new UsageSample(sequence, run, time, app, source) }).ToList();
        Save(state.Applied, sequence, pending);
    }

    private void Save(long applied, long sequence, List<UsageSample> pending)
    {
        var next = new ClientState
        {
            Client = state.Client, Binding = state.Binding, Registered = state.Registered,
            Applied = applied, Sequence = sequence, Pending = pending
        };
        var temp = path + ".tmp";
        try
        {
            using (var output = File.Create(temp))
            {
                var bytes = JsonWire.Utf8.GetBytes(next.ToJson());
                output.Write(bytes, 0, bytes.Length);
                output.Flush(flushToDisk: true);
            }
            FrameworkCompat.ReplaceFile(temp, path);
            state.Applied = applied;
            state.Sequence = sequence;
            state.Pending = pending;
        }
        finally
        {
            if (File.Exists(temp)) File.Delete(temp);
        }
    }

    internal async Task Register(CancellationToken cancel)
    {
        using var content = JsonBody(new { client = state.Client });
        using var response = await http.PostAsync("/api/register", content, cancel);
        response.EnsureSuccessStatusCode();
        state.Registered = true;
        try { Save(state.Applied, state.Sequence, state.Pending); }
        catch { state.Registered = false; throw; }
    }

    internal async Task<JsonDocument> Poll(string session, string nonce, int remaining, int offer, long source,
        string outcome, CancellationToken cancel)
    {
        using var content = JsonBody(new
        {
            client = state.Client, session, nonce, applied = state.Applied, remaining, offered = offer,
            source, outcome, stage = offer > 0 ? "waiting" : remaining > 0 ? "running" : "locked",
            platform = "windows", client_version = WindowsUpdate.InstalledVersion.ToString(3), poll_seconds = settings.PollSeconds,
            usage_samples = state.Pending.Take(16).Select(sample => sample.Wire()).ToArray()
        });
        using var response = await http.PostAsync("/api/poll", content, cancel);
        if (response.StatusCode is HttpStatusCode.PreconditionFailed or HttpStatusCode.Conflict or HttpStatusCode.Unauthorized)
            throw new PairingException();
        response.EnsureSuccessStatusCode();
        var json = JsonDocument.Parse(await response.Content.ReadAsByteArrayAsync());
        try
        {
            if (json.RootElement.GetProperty("nonce").GetString() != nonce)
                throw new InvalidDataException("Phản hồi không khớp.");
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
        new(JsonWire.Serialize(value), Encoding.UTF8, "application/json");

    public void Dispose() => http.Dispose();
}
