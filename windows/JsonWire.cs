using System.Globalization;
using System.Runtime.Serialization;
using System.Runtime.Serialization.Json;
using System.Text;
using System.Text.RegularExpressions;
using System.Web.Script.Serialization;
using System.Xml;
using System.Xml.Linq;

namespace TimerLock.Windows;

// Built-in Framework JSON reader/writer; no external runtime or DLL.
// Read explicit JSON types, never instantiate types from input metadata.
internal sealed class JsonException : IOException
{
    internal JsonException(string message, Exception inner) : base(message, inner) { }
}

internal static class JsonWire
{
    internal const int Limit = 1024 * 1024;
    internal static readonly Encoding Utf8 = new UTF8Encoding(false, true);
    internal static string Serialize(object value) =>
        new JavaScriptSerializer { MaxJsonLength = Limit, RecursionLimit = 64 }.Serialize(value);
}

internal enum JsonValueKind { Object, Array, String, Number, True, False, Null }

internal sealed class JsonDocument : IDisposable
{
    internal JsonElement RootElement { get; }
    private JsonDocument(XElement root) => RootElement = new JsonElement(root);
    internal static JsonDocument Parse(string text)
    {
        try { return Parse(JsonWire.Utf8.GetBytes(text)); }
        catch (EncoderFallbackException error) { throw new JsonException("JSON encoding.", error); }
    }

    internal static JsonDocument Parse(byte[] bytes)
    {
        if (bytes.Length > JsonWire.Limit) throw new InvalidDataException("JSON quá lớn.");
        try
        {
            // Reject malformed UTF-8 before passing bytes into the WCF reader.
            JsonWire.Utf8.GetCharCount(bytes);
            var quotas = new XmlDictionaryReaderQuotas
            {
                MaxDepth = 64, MaxStringContentLength = JsonWire.Limit,
                MaxArrayLength = JsonWire.Limit, MaxNameTableCharCount = JsonWire.Limit,
                MaxBytesPerRead = 4096
            };
            using var reader = JsonReaderWriterFactory.CreateJsonReader(bytes, quotas);
            var document = XDocument.Load(reader, LoadOptions.PreserveWhitespace);
            return new JsonDocument(document.Root ?? throw new InvalidDataException("JSON trống."));
        }
        catch (Exception error) when (error is XmlException or SerializationException or ArgumentException or FormatException)
        {
            throw new JsonException("JSON không hợp lệ.", error);
        }
    }
    public void Dispose() { } // XElement is managed memory only.
}

internal readonly struct JsonElement
{
    private readonly XElement node;
    internal JsonElement(XElement node) => this.node = node;
    internal JsonValueKind ValueKind => (string?)node.Attribute("type") switch
    {
        "object" => JsonValueKind.Object,
        "array" => JsonValueKind.Array,
        "number" => JsonValueKind.Number,
        "boolean" when node.Value.Trim() == "true" => JsonValueKind.True,
        "boolean" when node.Value.Trim() == "false" => JsonValueKind.False,
        "null" => JsonValueKind.Null,
        "string" or null => JsonValueKind.String,
        _ => throw new InvalidOperationException("JSON type.")
    };

    internal bool TryGetProperty(string name, out JsonElement value, bool ignoreCase = false)
    {
        if (ValueKind != JsonValueKind.Object) throw new InvalidOperationException("JSON object expected.");
        var comparison = ignoreCase ? StringComparison.OrdinalIgnoreCase : StringComparison.Ordinal;
        // The last duplicate property wins, as in System.Text.Json.
        var child = node.Elements().LastOrDefault(item =>
            string.Equals(item.Name.NamespaceName == "item" ? (string?)item.Attribute("item") :
                item.Name.LocalName, name, comparison));
        value = child == null ? default : new JsonElement(child);
        return child != null;
    }

    internal JsonElement GetProperty(string name) => TryGetProperty(name, out var value)
        ? value : throw new KeyNotFoundException(name);

    internal string? GetString() => ValueKind switch
    {
        JsonValueKind.Null => null,
        JsonValueKind.String => node.Value,
        _ => throw new InvalidOperationException("JSON string expected.")
    };

    internal bool GetBoolean() => ValueKind switch
    {
        JsonValueKind.True => true,
        JsonValueKind.False => false,
        _ => throw new InvalidOperationException("JSON boolean expected.")
    };

    internal long GetInt64()
    {
        if (ValueKind != JsonValueKind.Number) throw new InvalidOperationException("JSON number expected.");
        var text = node.Value.Trim();
        if (!Regex.IsMatch(text, @"\A-?(0|[1-9][0-9]*)\z") ||
            !long.TryParse(text, NumberStyles.AllowLeadingSign, CultureInfo.InvariantCulture, out var value))
            throw new FormatException("JSON integer expected.");
        return value;
    }

    internal int GetInt32()
    {
        var value = GetInt64();
        if (value < int.MinValue || value > int.MaxValue) throw new FormatException("JSON int32 overflow.");
        return (int)value;
    }

    internal IEnumerable<JsonElement> EnumerateArray()
    {
        if (ValueKind != JsonValueKind.Array) throw new InvalidOperationException("JSON array expected.");
        return node.Elements().Select(item => new JsonElement(item));
    }
}
