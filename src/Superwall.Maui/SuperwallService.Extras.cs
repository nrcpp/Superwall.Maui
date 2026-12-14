using Superwall.Maui.Bridge;

namespace Superwall.Maui;

internal sealed partial class SuperwallService
{
    public PaywallInfo? LatestPaywallInfo =>
        PlatformGetLatestPaywallInfoJson() is { } json ? BridgeJson.ParsePaywallInfo(json) : null;

    public void SetIntegrationAttributes(IReadOnlyDictionary<string, string?> attributes)
    {
        ArgumentNullException.ThrowIfNull(attributes);
        PlatformSetIntegrationAttributes(BridgeExtrasJson.SerializeIntegrationAttributes(attributes));
    }

    public IReadOnlyDictionary<string, string> GetIntegrationAttributes() =>
        BridgeExtrasJson.ParseStringMap(PlatformGetIntegrationAttributesJson());

    public async Task<IReadOnlyDictionary<string, object?>> GetDeviceAttributesAsync() =>
        BridgeJson.ParseUserAttributes(await PlatformGetDeviceAttributesJsonAsync());

    public void TogglePaywallSpinner(bool isHidden) => PlatformTogglePaywallSpinner(isHidden);

    public void SetOverrideProductsByName(IReadOnlyDictionary<string, string>? overrides) =>
        PlatformSetOverrideProductsByName(BridgeExtrasJson.SerializeProductOverrides(overrides));

    public async Task<IReadOnlyList<ConfirmedAssignment>> ConfirmAllAssignmentsAsync() =>
        BridgeExtrasJson.ParseAssignments(await PlatformConfirmAllAssignmentsJsonAsync());

    public IReadOnlyList<ConfirmedAssignment> GetAssignments() =>
        BridgeExtrasJson.ParseAssignments(PlatformGetAssignmentsJson());

    public EntitlementsInfo GetEntitlements() =>
        BridgeExtrasJson.ParseEntitlements(PlatformGetEntitlementsJson());

    public async Task<CustomerInfo> GetCustomerInfoAsync() =>
        BridgeExtrasJson.ParseCustomerInfo(await PlatformGetCustomerInfoJsonAsync());

    public SuperwallLogLevel GetLogLevel() =>
        BridgeExtrasJson.ParseLogLevel(PlatformGetLogLevel()) ?? _options.LogLevel;

    public void SetLocaleIdentifier(string? localeIdentifier) => PlatformSetLocaleIdentifier(localeIdentifier);

    public void SetAdConsent(bool adUserDataGranted, bool adPersonalizationGranted) =>
        PlatformSetAdConsent(adUserDataGranted, adPersonalizationGranted);

    private partial string? PlatformGetLatestPaywallInfoJson();

    private partial void PlatformSetIntegrationAttributes(string json);

    private partial string PlatformGetIntegrationAttributesJson();

    private partial Task<string> PlatformGetDeviceAttributesJsonAsync();

    private partial void PlatformTogglePaywallSpinner(bool isHidden);

    private partial void PlatformSetOverrideProductsByName(string? json);

    private partial Task<string> PlatformConfirmAllAssignmentsJsonAsync();

    private partial string PlatformGetAssignmentsJson();

    private partial string PlatformGetEntitlementsJson();

    private partial Task<string> PlatformGetCustomerInfoJsonAsync();

    private partial string PlatformGetLogLevel();

    private partial void PlatformSetLocaleIdentifier(string? localeIdentifier);

    private partial void PlatformSetAdConsent(bool adUserDataGranted, bool adPersonalizationGranted);
}
