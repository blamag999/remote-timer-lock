using System.Diagnostics;
using System.Runtime.InteropServices;
using System.Security.Cryptography;

namespace TimerLock.Windows;

internal static class FrameworkCompat
{
    [DllImport("kernel32.dll")]
    private static extern ulong GetTickCount64();

    // Same monotonic, sleep-inclusive clock as Environment.TickCount64.
    internal static long TickCount64 => checked((long)GetTickCount64());
    internal static int ProcessId { get; } = ReadProcessId();
    private static int ReadProcessId()
    {
        using var process = Process.GetCurrentProcess();
        return process.Id;
    }

    internal static void ReplaceFile(string source, string destination)
    {
        // Same-volume atomic replacement; never delete the previous file first.
        if (File.Exists(destination)) File.Replace(source, destination, null);
        else File.Move(source, destination);
    }

    internal static string Hex(byte[] value) => BitConverter.ToString(value).Replace("-", "");
    internal static string Sha256(byte[] bytes)
    {
        using var hash = SHA256.Create();
        return Hex(hash.ComputeHash(bytes));
    }

    internal static Task<string> Sha256File(string path, CancellationToken cancel) => Task.Run(() =>
    {
        using var file = File.OpenRead(path);
        using var hash = SHA256.Create();
        var buffer = new byte[8192];
        int count;
        while ((count = file.Read(buffer, 0, buffer.Length)) != 0)
        {
            cancel.ThrowIfCancellationRequested();
            hash.TransformBlock(buffer, 0, count, buffer, 0);
        }
        cancel.ThrowIfCancellationRequested();
        hash.TransformFinalBlock(Array.Empty<byte>(), 0, 0);
        return Hex(hash.Hash!);
    }, cancel);

    // Framework HTTP streams lack cancellation-aware ReadAsStreamAsync.
    // Disposing the response also interrupts a pending network read.
    internal static async Task CopyResponse(HttpResponseMessage response, Stream target, long limit, CancellationToken cancel)
    {
        using var abort = cancel.Register(response.Dispose);
        try
        {
            using var source = await response.Content.ReadAsStreamAsync();
            var buffer = new byte[8192];
            long total = 0;
            int count;
            while ((count = await source.ReadAsync(buffer, 0, buffer.Length, cancel)) != 0)
            {
                total += count;
                if (total > limit) throw new InvalidDataException("Tệp cập nhật quá lớn.");
                await target.WriteAsync(buffer, 0, count, cancel);
            }
            cancel.ThrowIfCancellationRequested();
        }
        catch (Exception) when (cancel.IsCancellationRequested)
        {
            throw new OperationCanceledException(cancel);
        }
    }
}
