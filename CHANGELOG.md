# Changelog

## 1.1.0

Updates the native dependencies to SuperwallKit 4.20.0 (iOS) and superwall-android 2.12.0 (Android) and bridges more of the SDK surface. Additions only: existing APIs and behavior are unchanged, and the new `ISuperwall` members have default implementations.

- Integration attributes: `SetIntegrationAttributes`, `GetIntegrationAttributes` (keys are the SDK names, e.g. `adjustId`, `appsflyerId`).
- Entitlements and purchases: `GetEntitlements` (all/active/inactive IDs), `GetCustomerInfoAsync` (subscription and non-subscription transactions).
- Experiments: `ConfirmAllAssignmentsAsync`, `GetAssignments`.
- Paywalls: `LatestPaywallInfo`, `TogglePaywallSpinner`, `SetOverrideProductsByName`.
- Device and settings: `GetDeviceAttributesAsync`, `GetLogLevel`, `SetLocaleIdentifier` at runtime, `SetAdConsent`.
- iOS 4.19.2–4.20.0: `firstDeepLinkUrl` user attribute (requires `HandleDeepLink`), `attStatus` device attribute, config/audience-filter and entitlement fixes.
- Android 2.10.0–2.12.0: foreground recheck of Play purchases, paywall reload/teardown fixes, user attributes and placement params aligned with iOS (dates, `null`s, whole numbers), `subscriptionStatus_didChange` fires only when entitlements change.

## 1.0.0

First stable release. Same code and native SDK versions as 1.0.0-preview.5; no public API or behavior changes.

## 1.0.0-preview.5

Fixes an iOS crash (`NSInvalidArgumentException: Invalid type in JSON write (__SwiftValue)`) right after every
completed purchase: the `transaction_complete` event wrote `originalTransactionId` as an array of Swift characters.
The iOS bridge now also skips any payload that isn't valid JSON instead of crashing the app. No public API changes.

## 1.0.0-preview.4

Adds direct product lookup and purchase through the native Superwall SDKs, plus Android consumable token consumption. Purchase outcomes are typed; transaction IDs and Play purchase tokens are included with the existing transaction-complete event. Credits should be verified and granted by the app backend, without assigning a PRO entitlement.

## 1.0.0-preview.3

Updates the iOS native dependency to SuperwallKit 4.19.1. Android remains on superwall-android 2.9.0. No public C# API or bridge-contract changes.

- Includes upstream fixes for user attribute handling, identity reset, configuration refreshes, customer info loading, and purchase plan selection.
- Adds upstream Swift Package Manager support for watchOS 8+ and tvOS 15+; paywall presentation remains available on iOS only.

## 1.0.0-preview.2

Updates the iOS native dependency to SuperwallKit 4.19.0. Android remains on superwall-android 2.9.0. No public C# API or bridge-contract changes.

- Includes upstream fixes for entitlement updates and custom product purchase reporting.
- Includes upstream improvements to refreshing customer entitlements.

## 1.0.0-preview.1

First public preview. Native SDKs: SuperwallKit 4.18.3 (iOS), superwall-android 2.9.0 (Android).

- `UseSuperwall` configuration with per-platform API keys, log level, Test Mode, locale, event tracking behavior and paywall options.
- `RegisterPlacementAsync` with presentation handler (`OnPresent`, `OnDismiss`, `OnError`, `OnSkip`) and feature block; `DismissAsync`.
- `GetSubscriptionStatusAsync`, `RestorePurchasesAsync`, `SubscriptionStatusChanged`.
- Delegate events: `PaywallWillPresent`/`DidPresent`/`WillDismiss`/`DidDismiss`, `CustomPaywallAction`, `PaywallWillOpenUrl`, `PaywallWillOpenDeepLink`; raw analytics via `EventReceived`.
- `Identify`, `Reset`, `UserId`, `IsLoggedIn`, `SetUserAttributes`, `GetUserAttributes`.
- `GetPresentationResultAsync`, `PreloadAllPaywalls`, `PreloadPaywalls`, `IsPaywallPresented`.
- `HandleDeepLink`, `SetLogLevel`.
