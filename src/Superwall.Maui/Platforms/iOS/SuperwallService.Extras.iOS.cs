using Foundation;
using Superwall.Maui.Platforms.iOS.Native;

namespace Superwall.Maui;

internal sealed partial class SuperwallService
{
    private partial string? PlatformGetLatestPaywallInfoJson() => SWMBridge.Shared.LatestPaywallInfoJson;

    private partial void PlatformSetIntegrationAttributes(string json) => SWMBridge.Shared.SetIntegrationAttributes(json);

    private partial string PlatformGetIntegrationAttributesJson() => SWMBridge.Shared.GetIntegrationAttributesJson();

    private partial Task<string> PlatformGetDeviceAttributesJsonAsync() =>
        InvokeNativeJsonAsync(SWMBridge.Shared.GetDeviceAttributes);

    private partial void PlatformTogglePaywallSpinner(bool isHidden) => SWMBridge.Shared.TogglePaywallSpinner(isHidden);

    private partial void PlatformSetOverrideProductsByName(string? json) => SWMBridge.Shared.SetOverrideProductsByName(json);

    private partial Task<string> PlatformConfirmAllAssignmentsJsonAsync() =>
        InvokeNativeJsonAsync(SWMBridge.Shared.ConfirmAllAssignments);

    private partial string PlatformGetAssignmentsJson() => SWMBridge.Shared.GetAssignmentsJson();

    private partial string PlatformGetEntitlementsJson() => SWMBridge.Shared.GetEntitlementsJson();

    private partial Task<string> PlatformGetCustomerInfoJsonAsync() =>
        InvokeNativeJsonAsync(SWMBridge.Shared.GetCustomerInfo);

    private partial string PlatformGetLogLevel() => SWMBridge.Shared.CurrentLogLevel();

    private partial void PlatformSetLocaleIdentifier(string? localeIdentifier) => SWMBridge.Shared.SetLocaleIdentifier(localeIdentifier);

    private partial void PlatformSetAdConsent(bool adUserDataGranted, bool adPersonalizationGranted) =>
        SWMBridge.Shared.SetAdConsent(adUserDataGranted, adPersonalizationGranted);

    private static Task<string> InvokeNativeJsonAsync(Action<Action<NSString>> invoke)
    {
        var completion = new TaskCompletionSource<string>(TaskCreationOptions.RunContinuationsAsynchronously);
        invoke(json => completion.TrySetResult(json.ToString()));
        return completion.Task;
    }
}
