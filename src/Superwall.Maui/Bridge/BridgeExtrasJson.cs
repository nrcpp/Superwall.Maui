using System.Text;
using System.Text.Json;
using System.Text.Json.Serialization;

namespace Superwall.Maui.Bridge;

// JSON contract additions of 1.1: docs/architecture.md §4.4.

internal sealed class AssignmentsResultDto
{
    public List<AssignmentDto>? Assignments { get; set; }
    public string? Error { get; set; }
}

internal sealed class AssignmentDto
{
    public string? ExperimentId { get; set; }
    public string? VariantId { get; set; }
    public string? VariantType { get; set; }
    public string? PaywallId { get; set; }
}

internal sealed class EntitlementsDto
{
    public List<string>? All { get; set; }
    public List<string>? Active { get; set; }
    public List<string>? Inactive { get; set; }
}

internal sealed class CustomerInfoDto
{
    public string? UserId { get; set; }
    public List<string>? EntitlementIds { get; set; }
    public List<SubscriptionTransactionDto>? Subscriptions { get; set; }
    public List<NonSubscriptionTransactionDto>? NonSubscriptions { get; set; }
    public string? Error { get; set; }
}

internal sealed class SubscriptionTransactionDto
{
    public string? TransactionId { get; set; }
    public string? ProductId { get; set; }
    public long PurchaseDate { get; set; }
    public long? ExpirationDate { get; set; }
    public bool IsActive { get; set; }
    public bool WillRenew { get; set; }
    public bool IsRevoked { get; set; }
    public bool IsInGracePeriod { get; set; }
    public bool IsInBillingRetryPeriod { get; set; }
}

internal sealed class NonSubscriptionTransactionDto
{
    public string? TransactionId { get; set; }
    public string? ProductId { get; set; }
    public long PurchaseDate { get; set; }
    public bool IsConsumable { get; set; }
    public bool IsRevoked { get; set; }
}

[JsonSourceGenerationOptions(PropertyNamingPolicy = JsonKnownNamingPolicy.CamelCase)]
[JsonSerializable(typeof(AssignmentsResultDto))]
[JsonSerializable(typeof(EntitlementsDto))]
[JsonSerializable(typeof(CustomerInfoDto))]
[JsonSerializable(typeof(Dictionary<string, string>))]
internal sealed partial class BridgeExtrasJsonContext : JsonSerializerContext
{
}

internal static class BridgeExtrasJson
{
    public static string SerializeIntegrationAttributes(IReadOnlyDictionary<string, string?> attributes)
    {
        using var stream = new MemoryStream();
        using (var writer = new Utf8JsonWriter(stream))
        {
            writer.WriteStartObject();
            foreach (var (key, value) in attributes)
            {
                if (value is null)
                {
                    writer.WriteNull(key);
                }
                else
                {
                    writer.WriteString(key, value);
                }
            }

            writer.WriteEndObject();
        }

        return Encoding.UTF8.GetString(stream.ToArray());
    }

    public static IReadOnlyDictionary<string, string> ParseStringMap(string json)
    {
        using var document = JsonDocument.Parse(json);
        var result = new Dictionary<string, string>();
        foreach (var property in document.RootElement.EnumerateObject())
        {
            if (property.Value.ValueKind == JsonValueKind.String)
            {
                result[property.Name] = property.Value.GetString()!;
            }
        }

        return result;
    }

    public static string? SerializeProductOverrides(IReadOnlyDictionary<string, string>? overrides) =>
        overrides is null
            ? null
            : JsonSerializer.Serialize(new Dictionary<string, string>(overrides), BridgeExtrasJsonContext.Default.DictionaryStringString);

    public static IReadOnlyList<ConfirmedAssignment> ParseAssignments(string json)
    {
        var dto = JsonSerializer.Deserialize(json, BridgeExtrasJsonContext.Default.AssignmentsResultDto)
            ?? throw new JsonException("assignments response is null");
        if (dto.Error is not null)
        {
            throw new InvalidOperationException(dto.Error);
        }

        return (dto.Assignments ?? []).Select(a => new ConfirmedAssignment(
            a.ExperimentId ?? string.Empty,
            a.VariantId ?? string.Empty,
            a.VariantType switch
            {
                "treatment" => ExperimentVariantType.Treatment,
                "holdout" => ExperimentVariantType.Holdout,
                _ => ExperimentVariantType.Unknown,
            },
            a.PaywallId)).ToArray();
    }

    public static EntitlementsInfo ParseEntitlements(string json)
    {
        var dto = JsonSerializer.Deserialize(json, BridgeExtrasJsonContext.Default.EntitlementsDto)
            ?? throw new JsonException("entitlements response is null");
        return new EntitlementsInfo(dto.All ?? [], dto.Active ?? [], dto.Inactive ?? []);
    }

    public static CustomerInfo ParseCustomerInfo(string json)
    {
        var dto = JsonSerializer.Deserialize(json, BridgeExtrasJsonContext.Default.CustomerInfoDto)
            ?? throw new JsonException("customer info response is null");
        if (dto.Error is not null)
        {
            throw new InvalidOperationException(dto.Error);
        }

        return new CustomerInfo(
            dto.UserId ?? string.Empty,
            dto.EntitlementIds ?? [],
            (dto.Subscriptions ?? []).Select(s => new SubscriptionTransaction(
                s.TransactionId ?? string.Empty,
                s.ProductId ?? string.Empty,
                DateTimeOffset.FromUnixTimeMilliseconds(s.PurchaseDate),
                s.ExpirationDate is { } expiration ? DateTimeOffset.FromUnixTimeMilliseconds(expiration) : null,
                s.IsActive,
                s.WillRenew,
                s.IsRevoked,
                s.IsInGracePeriod,
                s.IsInBillingRetryPeriod)).ToArray(),
            (dto.NonSubscriptions ?? []).Select(n => new NonSubscriptionTransaction(
                n.TransactionId ?? string.Empty,
                n.ProductId ?? string.Empty,
                DateTimeOffset.FromUnixTimeMilliseconds(n.PurchaseDate),
                n.IsConsumable,
                n.IsRevoked)).ToArray());
    }

    public static SuperwallLogLevel? ParseLogLevel(string? value) => value switch
    {
        "debug" => SuperwallLogLevel.Debug,
        "info" => SuperwallLogLevel.Info,
        "warn" => SuperwallLogLevel.Warn,
        "error" => SuperwallLogLevel.Error,
        "none" => SuperwallLogLevel.None,
        _ => null,
    };
}
