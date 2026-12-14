namespace Superwall.Maui;

/// <summary>Entitlement identifiers known to the SDK, grouped by state.</summary>
public sealed record EntitlementsInfo(
    IReadOnlyList<string> All,
    IReadOnlyList<string> Active,
    IReadOnlyList<string> Inactive);

public enum ExperimentVariantType
{
    Treatment,
    Holdout,
    Unknown,
}

/// <summary>An experiment variant the user is assigned to.</summary>
public sealed record ConfirmedAssignment(
    string ExperimentId,
    string VariantId,
    ExperimentVariantType VariantType,
    string? PaywallId);

/// <summary>Purchases and entitlements of the current user, as reported by the native SDK.</summary>
public sealed record CustomerInfo(
    string UserId,
    IReadOnlyList<string> EntitlementIds,
    IReadOnlyList<SubscriptionTransaction> Subscriptions,
    IReadOnlyList<NonSubscriptionTransaction> NonSubscriptions)
{
    /// <summary>Product IDs of subscriptions that are currently active.</summary>
    public IReadOnlyList<string> ActiveSubscriptionProductIds =>
        Subscriptions.Where(s => s.IsActive).Select(s => s.ProductId).Distinct(StringComparer.Ordinal).ToArray();
}

public sealed record SubscriptionTransaction(
    string TransactionId,
    string ProductId,
    DateTimeOffset PurchaseDate,
    DateTimeOffset? ExpirationDate,
    bool IsActive,
    bool WillRenew,
    bool IsRevoked,
    bool IsInGracePeriod,
    bool IsInBillingRetryPeriod);

public sealed record NonSubscriptionTransaction(
    string TransactionId,
    string ProductId,
    DateTimeOffset PurchaseDate,
    bool IsConsumable,
    bool IsRevoked);
