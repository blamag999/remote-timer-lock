using System;
using System.Diagnostics;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Text;
using System.Threading;
using TimerLock.Windows;

static class Tests
{
    static int count;
    static void Check(bool valid, string name)
    {
        if (!valid) throw new Exception("FAIL: " + name);
        count++;
        Console.WriteLine("PASS: " + name);
    }
    static void Reject(Action action, string name)
    {
        try { action(); }
        catch (Exception error) when (error is IOException or InvalidDataException or InvalidOperationException or FormatException)
        {
            Check(true, name);
            return;
        }
        throw new Exception("FAIL (accepted): " + name);
    }

    static void Main()
    {
        var settings = ClientSettings.Parse("{\"server\":\"https://example.invalid\",\"token\":\"TEST\",\"pollSeconds\":30}");
        Check(settings.Server == "https://example.invalid" && settings.PollSeconds == 30, "settings schema");
        Reject(() => ClientSettings.Parse("{\"server\":\"http://example.invalid\",\"token\":\"TEST\"}"), "public HTTP rejected");
        Reject(() => ClientSettings.Parse("{\"server\":\"https://example.invalid\",\"token\":\"TEST\",\"pollSeconds\":\"30\"}"), "typed config");
        var legacy = "{\"Client\":\"test\",\"Binding\":\"ABC\",\"Registered\":true,\"Applied\":5,\"Sequence\":9,\"Pending\":[{\"Sequence\":9,\"Run\":\"r\",\"Time\":3000,\"App\":null,\"Source\":5}]}";
        var state = ClientState.Parse(legacy);
        var roundtrip = ClientState.Parse(state.ToJson());
        Check(roundtrip.Client == "test" && roundtrip.Binding == "ABC" && roundtrip.Registered &&
            roundtrip.Applied == 5 && roundtrip.Sequence == 9 && roundtrip.Pending.Single().Wire()[3] == null &&
            roundtrip.Pending.Single().Source == 5, "v1.0 state roundtrip");
        using (var doc = JsonDocument.Parse("{\"nonce\":\"test\",\"command\":{\"id\":9223372036854775807,\"minutes\":20,\"valid_ms\":5000}}"))
            Check(doc.RootElement.GetProperty("command").GetProperty("id").GetInt64() == long.MaxValue, "command int64 exact");
        using (var doc = JsonDocument.Parse("{\"value\":\"  Tiếng Việt  \",\"flag\":true,\"n\":1.0}"))
        {
            Check(doc.RootElement.GetProperty("value").GetString() == "  Tiếng Việt  " &&
                doc.RootElement.GetProperty("flag").GetBoolean(), "JSON whitespace and unicode");
            Reject(() => doc.RootElement.GetProperty("n").GetInt64(), "fraction rejected");
        }
        Reject(() => JsonDocument.Parse("{\"bad\":"), "malformed JSON rejected");
        var hash = new string('a', 64);
        string asset = "{\"name\":\"timer-lock-windows-v1.1.0.exe\",\"state\":\"uploaded\",\"digest\":\"sha256:" + hash +
            "\",\"size\":200000,\"browser_download_url\":\"https://github.com/blamag999/remote-timer-lock/releases/download/windows-v1.1.0/timer-lock-windows-v1.1.0.exe\"}";
        string Release(string assets, string immutable = "true", string tag = "windows-v1.1.0") =>
            "[{\"id\":123,\"tag_name\":\"" + tag + "\",\"immutable\":" + immutable +
            ",\"draft\":false,\"prerelease\":false,\"assets\":[" + assets + "]}]";
        WindowsRelease? Select(string text)
        {
            using var doc = JsonDocument.Parse(text);
            return WindowsUpdate.SelectRelease(doc.RootElement, new Version(1, 0, 0, 0));
        }
        Check(Select(Release(asset))?.Version == new Version(1, 1, 0, 0), "OTA v1.0 to v1.1 catalog");
        Check(Select(Release(asset, "false")) == null, "mutable release rejected");
        Check(Select(Release(asset + "," + asset)) == null, "multiple EXEs rejected");
        Check(Select(Release(asset.Replace("sha256:", "md5:"))) == null, "bad digest rejected");
        Check(Select(Release(asset, "true", "other")) == null, "wrong tag rejected");
        Check(Select(Release(asset.Replace("https://github.com/", "https://example.invalid/"))) == null, "wrong origin rejected");
        Check(FrameworkCompat.Sha256(Encoding.UTF8.GetBytes("abc")) == "BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD", "SHA-256");
        using (var response = new HttpResponseMessage { Content = new ByteArrayContent(new byte[] { 1, 2, 3 }) })
        using (var output = new MemoryStream())
        {
            FrameworkCompat.CopyResponse(response, output, 3, CancellationToken.None).GetAwaiter().GetResult();
            Check(output.ToArray().SequenceEqual(new byte[] { 1, 2, 3 }), "bounded response copy");
        }
        using (var response = new HttpResponseMessage { Content = new ByteArrayContent(new byte[] { 1, 2, 3 }) })
        using (var output = new MemoryStream())
            Reject(() => FrameworkCompat.CopyResponse(response, output, 2, CancellationToken.None).GetAwaiter().GetResult(),
                "response limit enforced");
        using (var response = new HttpResponseMessage { Content = new ByteArrayContent(new byte[] { 1 }) })
        using (var output = new MemoryStream())
        using (var cancel = new CancellationTokenSource())
        {
            cancel.Cancel();
            bool canceled = false;
            try { FrameworkCompat.CopyResponse(response, output, 1, cancel.Token).GetAwaiter().GetResult(); }
            catch (OperationCanceledException) { canceled = true; }
            Check(canceled, "response cancellation");
        }
        var tick = FrameworkCompat.TickCount64;
        Thread.Sleep(20);
        Check(FrameworkCompat.TickCount64 >= tick && FrameworkCompat.ProcessId > 0, "clock and PID");
        var temp = Path.Combine(Path.GetTempPath(), "rtl-test-" + Guid.NewGuid().ToString("N"));
        Directory.CreateDirectory(temp);
        try
        {
            var a = Path.Combine(temp, "a"); var b = Path.Combine(temp, "b");
            File.WriteAllText(a, "abc");
            FrameworkCompat.ReplaceFile(a, b);
            File.WriteAllText(a, "def");
            FrameworkCompat.ReplaceFile(a, b);
            Check(!File.Exists(a) && File.ReadAllText(b) == "def", "atomic replacement");
            Check(FrameworkCompat.Sha256File(b, CancellationToken.None).GetAwaiter().GetResult() ==
                FrameworkCompat.Sha256(Encoding.UTF8.GetBytes("def")), "file SHA-256");
        }
        finally { Directory.Delete(temp, true); }
        var info = FileVersionInfo.GetVersionInfo(typeof(WindowsUpdate).Assembly.Location);
        Check(WindowsUpdate.InstalledVersion == new Version(1, 1, 0, 0) &&
            info.ProductMajorPart == 1 && info.ProductMinorPart == 1 && info.ProductBuildPart == 0, "assembly and PE version");
        Console.WriteLine("Total PASS: " + count);
    }
}
