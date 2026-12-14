namespace Superwall.Maui;

internal sealed partial class SuperwallService
{
    private const string NotSupported = "Superwall is supported on iOS and Android only.";

    private partial string? PlatformGetLatestPaywallInfoJson() => null;

    private partial void PlatformSetIntegrationAttributes(string json) => throw new PlatformNotSupportedException(NotSupported);

    private partial string PlatformGetIntegrationAttributesJson() => throw new PlatformNotSupportedException(NotSupported);

    private partial Task<string> PlatformGetDeviceAttributesJsonAsync() => throw new PlatformNotSupportedException(NotSupported);

    private partial void PlatformTogglePaywallSpinner(bool isHidden) => throw new PlatformNotSupportedException(NotSupported);

    private partial void PlatformSetOverrideProductsByName(string? json) => throw new PlatformNotSupportedException(NotSupported);

    private partial Task<string> PlatformConfirmAllAssignmentsJsonAsync() => throw new PlatformNotSupportedException(NotSupported);

    private partial string PlatformGetAssignmentsJson() => throw new PlatformNotSupportedException(NotSupported);

    private partial string PlatformGetEntitlementsJson() => throw new PlatformNotSupportedException(NotSupported);

    private partial Task<string> PlatformGetCustomerInfoJsonAsync() => throw new PlatformNotSupportedException(NotSupported);

    private partial string PlatformGetLogLevel() => throw new PlatformNotSupportedException(NotSupported);

    private partial void PlatformSetLocaleIdentifier(string? localeIdentifier) => throw new PlatformNotSupportedException(NotSupported);

    private partial void PlatformSetAdConsent(bool adUserDataGranted, bool adPersonalizationGranted) =>
        throw new PlatformNotSupportedException(NotSupported);
}
