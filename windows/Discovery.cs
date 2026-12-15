using System.Net;
using System.Net.Sockets;
using System.Security.Cryptography;
using System.Text;
using System.Text.Json;

namespace TimerLock.Windows;

internal sealed class Discovery(HttpClient http, ClientSettings settings)
{
    private string? cached, successor;
    private long expires;
    private string Mac(string text) => Convert.ToHexString(HMACSHA256.HashData(
        Encoding.UTF8.GetBytes(settings.Token), Encoding.UTF8.GetBytes(text))).ToLowerInvariant();

    private static async Task<List<string>> Find(CancellationToken cancel)
    {
        var results = new List<string>();
        var query = Convert.FromHexString("0000000000010000000000000a54696d65722d4c6f636b0a5f74696d65726c6f636b045f746370056c6f63616c0000210001");
        RandomNumberGenerator.Fill(query.AsSpan(0, 2));
        using var socket = new UdpClient(AddressFamily.InterNetwork);
        for (int retry = 0; retry < 2 && results.Count == 0; retry++)
        {
            await socket.SendAsync(query, new IPEndPoint(IPAddress.Parse("224.0.0.251"), 5353), cancel);
            using var limit = CancellationTokenSource.CreateLinkedTokenSource(cancel);
            limit.CancelAfter(600);
            try
            {
                while (results.Count < 4)
                {
                    var packet = await socket.ReceiveAsync(limit.Token);
                    var data = packet.Buffer;
                    string host = packet.RemoteEndPoint.Address.ToString();
                    if (packet.RemoteEndPoint.Port != 5353 || !ClientSettings.IsPrivateAddress(host) ||
                        data.Length < 68 || data[0] != query[0] || data[1] != query[1] || data[2] != 132 ||
                        !data.AsSpan(12,38).SequenceEqual(query.AsSpan(12)) ||
                        data[50] != 192 || data[51] != 12 || data[53] != 33) continue;
                    int port = data[66] * 256 + data[67];
                    string url = $"http://{host}:{port}";
                    if (port != 0 && !results.Contains(url)) results.Add(url);
                }
            }
            catch (OperationCanceledException) when (!cancel.IsCancellationRequested) { }
        }
        return results;
    }

    private async Task<string?> Verify(string url, CancellationToken cancel)
    {
        using var limit = CancellationTokenSource.CreateLinkedTokenSource(cancel);
        limit.CancelAfter(1800);
        try
        {
            string nonce = Guid.NewGuid().ToString("N");
            using var content = new StringContent(JsonSerializer.Serialize(new { nonce, hint = Mac("find:" + nonce) }),
                Encoding.UTF8, "application/json");
            using var response = await http.PostAsync(url + "/api/identify", content, limit.Token);
            if (!response.IsSuccessStatusCode) return null;
            using var doc = JsonDocument.Parse(await response.Content.ReadAsByteArrayAsync(limit.Token));
            string? ticket = doc.RootElement.GetProperty("ticket").GetString();
            if (ticket?.Length == 32 && ticket.All(char.IsAsciiHexDigit) &&
                doc.RootElement.GetProperty("proof").GetString() == Mac($"server:{url}:{nonce}:{ticket}")) return ticket;
        }
        catch (Exception ex) when (ex is HttpRequestException or JsonException or InvalidOperationException
            or KeyNotFoundException || ex is OperationCanceledException && !cancel.IsCancellationRequested) { }
        return null;
    }

    internal async Task<(string Url, string Ticket)> Resolve(CancellationToken cancel)
    {
        if (cached != null && await Verify(cached, cancel) is string current) return (cached, current);
        foreach (var url in await Find(cancel))
            if (await Verify(url, cancel) is string ticket) return (cached = url, ticket);
        throw new IOException("Không xác minh được TX3. Kiểm tra token, LAN, VPN hoặc nhập URL thủ công.");
    }

    internal async Task<HttpResponseMessage> Post(string path, HttpContent body, CancellationToken cancel)
    {
        if (settings.Server != "auto") return await http.PostAsync(path, body, cancel);
        var (url, ticket) = cached != null && successor != null && Environment.TickCount64 < expires
            ? (cached, successor) : await Resolve(cancel);
        successor = null;
        string signature = Mac($"request:{ticket}:{path}:" + await body.ReadAsStringAsync(cancel));
        using var request = new HttpRequestMessage(HttpMethod.Post, url + path) { Content = body };
        request.Headers.Authorization = new("Timer", ticket + "." + signature);
        var response = await http.SendAsync(request, cancel);
        try
        {
            var expected = Mac($"reply:{ticket}:{(int)response.StatusCode}:" + await response.Content.ReadAsStringAsync(cancel));
            if (!response.Headers.TryGetValues("X-Timer-Proof", out var values) || !values.SequenceEqual([expected]))
                throw new IOException("Phản hồi TX3 không hợp lệ.");
            if (response.IsSuccessStatusCode && path == "/api/poll")
            {
                using var doc = JsonDocument.Parse(await response.Content.ReadAsByteArrayAsync(cancel));
                if (doc.RootElement.TryGetProperty("next_ticket", out var value) &&
                    value.GetString() is { Length: 32 } next && next.All(char.IsAsciiHexDigit))
                {
                    successor = next;
                    expires = Environment.TickCount64 + 270000;
                }
            }
            return response;
        }
        catch { response.Dispose(); throw; }
    }
}
