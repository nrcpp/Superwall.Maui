using Com.Superwall.Maui.Bridge;

namespace Superwall.Maui;

internal sealed partial class SuperwallService
{
    private partial string? PlatformGetLatestPaywallInfoJson() => SuperwallMauiBridge.LatestPaywallInfoJson;

    private partial void PlatformSetIntegrationAttributes(string json) => SuperwallMauiBridge.SetIntegrationAttributes(json);

    private partial string PlatformGetIntegrationAttributesJson() => SuperwallMauiBridge.IntegrationAttributesJson;

    private partial Task<string> PlatformGetDeviceAttributesJsonAsync() =>
        InvokeNativeJsonAsync(callback => SuperwallMauiBridge.GetDeviceAttributes(callback), json => json);

    private partial void PlatformTogglePaywallSpinner(bool isHidden) => SuperwallMauiBridge.TogglePaywallSpinner(isHidden);

    private partial void PlatformSetOverrideProductsByName(string? json) => SuperwallMauiBridge.SetOverrideProductsByName(json);

    private partial Task<string> PlatformConfirmAllAssignmentsJsonAsync() =>
        InvokeNativeJsonAsync(callback => SuperwallMauiBridge.ConfirmAllAssignments(callback), json => json);

    private partial string PlatformGetAssignmentsJson() => SuperwallMauiBridge.AssignmentsJson;

    private partial string PlatformGetEntitlementsJson() => SuperwallMauiBridge.EntitlementsJson;

    private partial Task<string> PlatformGetCustomerInfoJsonAsync() => Task.FromResult(SuperwallMauiBridge.CustomerInfoJson);

    private partial string PlatformGetLogLevel() => SuperwallMauiBridge.CurrentLogLevel();

    private partial void PlatformSetLocaleIdentifier(string? localeIdentifier) => SuperwallMauiBridge.SetLocaleIdentifier(localeIdentifier);

    private partial void PlatformSetAdConsent(bool adUserDataGranted, bool adPersonalizationGranted) =>
        SuperwallMauiBridge.SetAdConsent(adUserDataGranted, adPersonalizationGranted);
}
