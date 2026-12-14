import Foundation
import SuperwallKit

/// Callbacks for a single `register` call. Payloads are JSON strings (docs/architecture.md §4.4).
@objc(SWMPresentationListener)
public protocol SWMPresentationListener: NSObjectProtocol {
  func onPresent(_ paywallInfoJson: String)
  func onDismiss(_ paywallInfoJson: String, resultJson: String)
  func onError(_ message: String)
  func onSkip(_ reasonJson: String)
  func onFeature()
}

/// Receives every Superwall analytics event as `eventJson`.
@objc(SWMEventListener)
public protocol SWMEventListener: NSObjectProtocol {
  func onEvent(_ eventJson: String)
}

/// Receives `SuperwallDelegate` callbacks as `kind` + JSON payload (docs/architecture.md §4.4).
@objc(SWMDelegateListener)
public protocol SWMDelegateListener: NSObjectProtocol {
  func onDelegateEvent(_ kind: String, payloadJson: String)
}

/// Thin ObjC-visible bridge over SuperwallKit for .NET MAUI. All SuperwallKit calls happen on the main thread.
@objc(SWMBridge)
public final class SWMBridge: NSObject {
  @objc public static let shared = SWMBridge()

  @objc public private(set) var isConfigured = false

  @objc public var eventListener: SWMEventListener? {
    didSet { eventDelegate.listener = eventListener }
  }

  @objc public var delegateListener: SWMDelegateListener? {
    didSet { eventDelegate.delegateListener = delegateListener }
  }

  private let eventDelegate = EventDelegate()

  private override init() {
    super.init()
  }

  @objc public func configure(
    apiKey: String,
    optionsJson: String?,
    completion: @escaping (Bool, String?) -> Void
  ) {
    onMain {
      if Superwall.isInitialized {
        completion(self.isConfigured, "Superwall.configure was already called")
        return
      }

      let options = SuperwallOptions()
      let parsed = Self.parseObject(optionsJson) ?? [:]
      if let level = Self.logLevel(parsed["logLevel"] as? String) {
        options.logging.level = level
      }
      if let behavior = Self.parseTestModeBehavior(parsed["testModeBehavior"] as? String) {
        options.testModeBehavior = behavior
      }
      if let locale = parsed["localeIdentifier"] as? String {
        options.localeIdentifier = locale
      }
      if let tracking = Self.parseEventTrackingBehavior(parsed["eventTrackingBehavior"] as? String) {
        options.eventTrackingBehavior = tracking
      }
      if let paywalls = parsed["paywalls"] as? [String: Any] {
        Self.apply(paywalls, to: options.paywalls)
      }

      let superwall = Superwall.configure(apiKey: apiKey, purchaseController: nil, options: options) {
        let status = Superwall.shared.configurationStatus
        self.isConfigured = status == .configured
        completion(self.isConfigured, self.isConfigured ? nil : "Superwall configuration status: \(status)")
      }
      superwall.delegate = self.eventDelegate
    }
  }

  @objc public func register(
    placement: String,
    paramsJson: String?,
    hasFeature: Bool,
    listener: SWMPresentationListener?
  ) {
    onMain {
      guard Superwall.isInitialized else {
        listener?.onError("Superwall is not configured")
        return
      }

      let handler = PaywallPresentationHandler()
      handler.onPresent { info in
        listener?.onPresent(Self.json(info))
      }
      handler.onDismiss { info, result in
        listener?.onDismiss(Self.json(info), resultJson: Self.json(result))
      }
      handler.onError { error in
        listener?.onError(error.localizedDescription)
      }
      handler.onSkip { reason in
        listener?.onSkip(Self.json(reason))
      }

      let params = Self.parseObject(paramsJson)
      if hasFeature {
        Superwall.shared.register(placement: placement, params: params, handler: handler) {
          listener?.onFeature()
        }
      } else {
        Superwall.shared.register(placement: placement, params: params, handler: handler)
      }
    }
  }

  @objc public func dismiss(completion: @escaping () -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion()
        return
      }
      Superwall.shared.dismiss {
        DispatchQueue.main.async { completion() }
      }
    }
  }

  @objc public func getSubscriptionStatusJson() -> String {
    guard Superwall.isInitialized else {
      return Self.json(SubscriptionStatus.unknown)
    }
    return Self.json(Superwall.shared.subscriptionStatus)
  }

  @objc public func restorePurchases(completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.restoreResultJson(.failed(nil)))
        return
      }
      Superwall.shared.restorePurchases { result in
        completion(Self.restoreResultJson(result))
      }
    }
  }

  @objc(getProductsWithProductIdsJson:completion:)
  public func getProducts(productIdsJson: String, completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.storeProductsError("Superwall is not configured"))
        return
      }
      guard let data = productIdsJson.data(using: .utf8),
        let identifiers = try? JSONDecoder().decode([String].self, from: data)
      else {
        completion(Self.storeProductsError("Product IDs must be a JSON string array"))
        return
      }

      Task { @MainActor in
        let products = await Superwall.shared.products(for: Set(identifiers))
        completion(Self.storeProductsJson(products))
      }
    }
  }

  @objc(purchaseProductWithId:completion:)
  public func purchase(productId: String, completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.storePurchaseResultJson(.failed(NSError(domain: "Superwall.Maui", code: 1, userInfo: [NSLocalizedDescriptionKey: "Superwall is not configured"]))))
        return
      }

      Task { @MainActor in
        let products = await Superwall.shared.products(for: [productId])
        guard let product = products.first(where: { $0.productIdentifier == productId }) else {
          completion(Self.storePurchaseResultJson(.failed(NSError(domain: "Superwall.Maui", code: 2, userInfo: [NSLocalizedDescriptionKey: "Product '\(productId)' is not available in the App Store"]))))
          return
        }
        let result = await Superwall.shared.purchase(product)
        completion(Self.storePurchaseResultJson(result))
      }
    }
  }

  // MARK: - User

  @objc public func identify(userId: String, restorePaywallAssignments: Bool) {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.identify(
        userId: userId,
        options: IdentityOptions(restorePaywallAssignments: restorePaywallAssignments)
      )
    }
  }

  @objc public func reset() {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.reset()
    }
  }

  @objc public var userId: String? {
    onMainSync { Superwall.isInitialized ? Superwall.shared.userId : nil }
  }

  @objc public var isLoggedIn: Bool {
    onMainSync { Superwall.isInitialized && Superwall.shared.isLoggedIn }
  }

  @objc public func setUserAttributes(json: String) {
    guard let parsed = Self.parseObject(json) else { return }
    let attributes: [String: Any?] = parsed.mapValues { value -> Any? in value is NSNull ? nil : value }
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.setUserAttributes(attributes)
    }
  }

  @objc public func getUserAttributesJson() -> String {
    let attributes = onMainSync { Superwall.isInitialized ? Superwall.shared.userAttributes : [:] }
    var result: [String: Any] = [:]
    for (key, value) in attributes {
      result[key] = JSONSerialization.isValidJSONObject([value]) ? value : String(describing: value)
    }
    return Self.serialize(result)
  }

  // MARK: - Presentation control

  @objc public func getPresentationResult(
    placement: String,
    paramsJson: String?,
    completion: @escaping (String) -> Void
  ) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.serialize(["type": "error", "error": "Superwall is not configured"]))
        return
      }
      Superwall.shared.getPresentationResult(
        forPlacement: placement,
        params: Self.parseObject(paramsJson)
      ) { result in
        let json = Self.json(result)
        onMain { completion(json) }
      }
    }
  }

  @objc public func preloadAllPaywalls() {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.preloadAllPaywalls()
    }
  }

  @objc public func preloadPaywalls(placementsJson: String) {
    guard
      let data = placementsJson.data(using: .utf8),
      let placements = (try? JSONSerialization.jsonObject(with: data)) as? [String]
    else {
      return
    }
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.preloadPaywalls(forPlacements: Set(placements))
    }
  }

  @objc public var isPaywallPresented: Bool {
    onMainSync { Superwall.isInitialized && Superwall.shared.isPaywallPresented }
  }

  // MARK: - Deep links and runtime settings

  /// Safe before configure: SuperwallKit stores the link until configuration finishes.
  @objc public func handleDeepLink(url: String) -> Bool {
    guard let parsed = URL(string: url) else { return false }
    return onMainSync { Superwall.handleDeepLink(parsed) }
  }

  @objc public func setLogLevel(_ level: String) {
    guard let logLevel = Self.logLevel(level) else { return }
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.logLevel = logLevel
    }
  }

  // MARK: - Mapping to the JSON contract

  private static func logLevel(_ value: String?) -> LogLevel? {
    switch value {
    case "debug": return .debug
    case "info": return .info
    case "warn": return .warn
    case "error": return .error
    case "none": return LogLevel.none
    default: return nil
    }
  }

  private static func parseTestModeBehavior(_ value: String?) -> SuperwallOptions.TestModeBehavior? {
    switch value {
    case "automatic": return .automatic
    case "whenEnabledForUser": return .whenEnabledForUser
    case "never": return .never
    case "always": return .always
    default: return nil
    }
  }

  private static func parseEventTrackingBehavior(_ value: String?) -> EventTrackingBehavior? {
    switch value {
    case "all": return .all
    case "superwallOnly": return .superwallOnly
    case "none": return EventTrackingBehavior.none
    default: return nil
    }
  }

  private static func apply(_ json: [String: Any], to paywalls: PaywallOptions) {
    if let value = json["isHapticFeedbackEnabled"] as? Bool {
      paywalls.isHapticFeedbackEnabled = value
    }
    if let value = json["shouldShowPurchaseFailureAlert"] as? Bool {
      paywalls.shouldShowPurchaseFailureAlert = value
    }
    if let value = json["shouldPreload"] as? Bool {
      paywalls.shouldPreload = value
    }
    if let value = json["automaticallyDismiss"] as? Bool {
      paywalls.automaticallyDismiss = value
    }
  }

  fileprivate static func json(_ info: PaywallInfo) -> String {
    serialize([
      "identifier": info.identifier,
      "name": info.name,
      "url": info.url.absoluteString,
      "presentedByPlacementWithName": info.presentedByPlacementWithName ?? NSNull(),
      "productIds": info.productIds,
    ])
  }

  private static func json(_ result: PaywallResult) -> String {
    switch result {
    case .purchased(let product):
      return serialize(["type": "purchased", "productId": product.productIdentifier])
    case .declined:
      return serialize(["type": "declined"])
    case .restored:
      return serialize(["type": "restored"])
    @unknown default:
      return serialize(["type": "unknown"])
    }
  }

  fileprivate static func json(_ status: SubscriptionStatus) -> String {
    let activeIds: [String]
    let state: String
    switch status {
    case .unknown:
      activeIds = []
      state = "unknown"
    case .inactive:
      activeIds = []
      state = "inactive"
    case .active(let entitlements):
      activeIds = entitlements.filter(\.isActive).map(\.id).sorted()
      state = activeIds.isEmpty ? "inactive" : "active"
    @unknown default:
      activeIds = []
      state = "unknown"
    }
    return serialize(["status": state, "activeEntitlementIds": activeIds])
  }

  private static func restoreResultJson(_ result: RestorationResult) -> String {
    switch result {
    case .restored:
      return serialize(["type": "restored"])
    case .failed(let error):
      return serialize(["type": "failed", "error": error?.localizedDescription ?? NSNull()])
    @unknown default:
      return serialize(["type": "failed", "error": "Unknown restoration result"])
    }
  }

  private static func json(_ reason: PaywallSkippedReason) -> String {
    let type: String
    switch reason {
    case .holdout: type = "holdout"
    case .noAudienceMatch: type = "noAudienceMatch"
    case .placementNotFound: type = "placementNotFound"
    @unknown default: type = "unknown"
    }
    return serialize(["type": type])
  }

  private static func json(_ result: PresentationResult) -> String {
    switch result {
    case .placementNotFound:
      return serialize(["type": "placementNotFound"])
    case .noAudienceMatch:
      return serialize(["type": "noAudienceMatch"])
    case .paywall(let experiment):
      return serialize(["type": "paywall", "experiment": json(experiment)])
    case .holdout(let experiment):
      return serialize(["type": "holdout", "experiment": json(experiment)])
    case .paywallNotAvailable:
      return serialize(["type": "paywallNotAvailable"])
    @unknown default:
      return serialize(["type": "unknown"])
    }
  }

  private static func json(_ experiment: Experiment) -> [String: Any] {
    [
      "id": experiment.id,
      "groupId": experiment.groupId,
      "variantId": experiment.variant.id,
      "paywallId": experiment.variant.paywallId ?? NSNull(),
    ]
  }

  fileprivate static func json(_ eventInfo: SuperwallEventInfo) -> String {
    var params: [String: Any] = [:]
    for (key, value) in eventInfo.params {
      params[key] = (value is NSNull) ? NSNull() : String(describing: value)
    }
    var payload: [String: Any] = ["name": eventInfo.event.description, "params": params]
    if case let .transactionComplete(transaction, product, _, _) = eventInfo.event {
      payload["transaction"] = [
        "productId": product.productIdentifier,
        "transactionId": transaction?.storeTransactionId.map { $0 as Any } ?? NSNull(),
        "originalTransactionId": transaction.map { $0.originalTransactionIdentifier as Any } ?? NSNull(),
        "purchaseToken": NSNull(),
        "signature": NSNull(),
      ]
    }
    return serialize(payload)
  }

  private static func storeProductsError(_ message: String) -> String {
    serialize(["products": [], "error": message])
  }

  private static func storeProductsJson(_ products: Set<StoreProduct>) -> String {
    let items = products.sorted { $0.productIdentifier < $1.productIdentifier }.map { product in
      [
        "productId": product.productIdentifier,
        "price": NSDecimalNumber(decimal: product.price),
        "localizedPrice": product.localizedPrice,
        "currencyCode": product.currencyCode.map { $0 as Any } ?? NSNull(),
        "currencySymbol": product.currencySymbol.map { $0 as Any } ?? NSNull(),
      ] as [String: Any]
    }
    return serialize(["products": items, "error": NSNull()])
  }

  private static func storePurchaseResultJson(_ result: PurchaseResult) -> String {
    switch result {
    case .purchased: return serialize(["status": "purchased", "error": NSNull()])
    case .cancelled: return serialize(["status": "canceled", "error": NSNull()])
    case .pending: return serialize(["status": "pending", "error": NSNull()])
    case .failed(let error): return serialize(["status": "failed", "error": error.localizedDescription])
    @unknown default: return serialize(["status": "failed", "error": "Unknown purchase result"])
    }
  }

  private static func parseObject(_ json: String?) -> [String: Any]? {
    guard let data = json?.data(using: .utf8) else { return nil }
    return (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
  }

  fileprivate static func serialize(_ object: [String: Any]) -> String {
    // data(withJSONObject:) raises an uncatchable NSException (app crash) on non-JSON values instead of throwing.
    guard
      JSONSerialization.isValidJSONObject(object),
      let data = try? JSONSerialization.data(withJSONObject: object),
      let string = String(data: data, encoding: .utf8)
    else {
      return "{}"
    }
    return string
  }
}

private final class EventDelegate: SuperwallDelegate {
  weak var listener: SWMEventListener?
  weak var delegateListener: SWMDelegateListener?

  func handleSuperwallEvent(withInfo eventInfo: SuperwallEventInfo) {
    let json = SWMBridge.json(eventInfo)
    onMain { self.listener?.onEvent(json) }
  }

  func subscriptionStatusDidChange(from oldValue: SubscriptionStatus, to newValue: SubscriptionStatus) {
    send("subscriptionStatusDidChange", SWMBridge.json(newValue))
  }

  func handleCustomPaywallAction(withName name: String) {
    send("customPaywallAction", SWMBridge.serialize(["name": name]))
  }

  func willPresentPaywall(withInfo paywallInfo: PaywallInfo) {
    send("willPresentPaywall", SWMBridge.json(paywallInfo))
  }

  func didPresentPaywall(withInfo paywallInfo: PaywallInfo) {
    send("didPresentPaywall", SWMBridge.json(paywallInfo))
  }

  func willDismissPaywall(withInfo paywallInfo: PaywallInfo) {
    send("willDismissPaywall", SWMBridge.json(paywallInfo))
  }

  func didDismissPaywall(withInfo paywallInfo: PaywallInfo) {
    send("didDismissPaywall", SWMBridge.json(paywallInfo))
  }

  func paywallWillOpenURL(url: URL) {
    send("paywallWillOpenUrl", SWMBridge.serialize(["url": url.absoluteString]))
  }

  func paywallWillOpenDeepLink(url: URL) {
    send("paywallWillOpenDeepLink", SWMBridge.serialize(["url": url.absoluteString]))
  }

  private func send(_ kind: String, _ payloadJson: String) {
    onMain { self.delegateListener?.onDelegateEvent(kind, payloadJson: payloadJson) }
  }
}

private func onMain(_ block: @escaping () -> Void) {
  if Thread.isMainThread {
    block()
  } else {
    DispatchQueue.main.async(execute: block)
  }
}

private func onMainSync<T>(_ block: () -> T) -> T {
  if Thread.isMainThread {
    return block()
  }
  return DispatchQueue.main.sync(execute: block)
}

// MARK: - Integrations, assignments, entitlements, customer info, runtime settings

extension SWMBridge {
  @objc(setIntegrationAttributesWithJson:)
  public func setIntegrationAttributes(json: String) {
    guard let parsed = Self.parseObject(json) else { return }
    var attributes: [IntegrationAttribute: String?] = [:]
    for (key, value) in parsed {
      guard let attribute = IntegrationAttribute.allCases.first(where: { $0.description == key }) else { continue }
      attributes.updateValue(value as? String, forKey: attribute)
    }
    guard !attributes.isEmpty else { return }
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.setIntegrationAttributes(attributes)
    }
  }

  @objc public func getIntegrationAttributesJson() -> String {
    let attributes = onMainSync { Superwall.isInitialized ? Superwall.shared.integrationAttributes : [:] }
    return Self.serialize(attributes)
  }

  @objc(getDeviceAttributesWithCompletion:)
  public func getDeviceAttributes(completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion("{}")
        return
      }
      Task { @MainActor in
        let attributes = await Superwall.shared.getDeviceAttributes()
        var result: [String: Any] = [:]
        for (key, value) in attributes {
          result[key] = JSONSerialization.isValidJSONObject([value]) ? value : String(describing: value)
        }
        completion(Self.serialize(result))
      }
    }
  }

  @objc public var latestPaywallInfoJson: String? {
    onMainSync {
      guard Superwall.isInitialized, let info = Superwall.shared.latestPaywallInfo else { return nil }
      return Self.json(info)
    }
  }

  @objc(togglePaywallSpinnerWithIsHidden:)
  public func togglePaywallSpinner(isHidden: Bool) {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.togglePaywallSpinner(isHidden: isHidden)
    }
  }

  @objc(setOverrideProductsByNameWithJson:)
  public func setOverrideProductsByName(json: String?) {
    let overrides = Self.parseObject(json)?.compactMapValues { $0 as? String }
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.overrideProductsByName = overrides
    }
  }

  @objc(confirmAllAssignmentsWithCompletion:)
  public func confirmAllAssignments(completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.serialize(["assignments": [], "error": "Superwall is not configured"]))
        return
      }
      Superwall.shared.confirmAllAssignments { assignments in
        let json = Self.assignmentsJson(assignments)
        onMain { completion(json) }
      }
    }
  }

  @objc public func getAssignmentsJson() -> String {
    let assignments = onMainSync { Superwall.isInitialized ? Superwall.shared.getAssignments() : [] }
    return Self.assignmentsJson(assignments)
  }

  @objc public func getEntitlementsJson() -> String {
    onMainSync {
      guard Superwall.isInitialized else {
        return Self.serialize(["all": [], "active": [], "inactive": []])
      }
      let entitlements = Superwall.shared.entitlements
      return Self.serialize([
        "all": entitlements.all.map(\.id).sorted(),
        "active": entitlements.active.map(\.id).sorted(),
        "inactive": entitlements.inactive.map(\.id).sorted(),
      ])
    }
  }

  @objc(getCustomerInfoWithCompletion:)
  public func getCustomerInfo(completion: @escaping (String) -> Void) {
    onMain {
      guard Superwall.isInitialized else {
        completion(Self.serialize(["error": "Superwall is not configured"]))
        return
      }
      Superwall.shared.getCustomerInfo { info in
        let json = Self.customerInfoJson(info)
        onMain { completion(json) }
      }
    }
  }

  @objc public func currentLogLevel() -> String {
    guard let level = onMainSync({ Superwall.isInitialized ? Optional(Superwall.shared.logLevel) : nil }) else {
      return ""
    }
    switch level {
    case .debug: return "debug"
    case .info: return "info"
    case .warn: return "warn"
    case .error: return "error"
    case .none: return "none"
    @unknown default: return ""
    }
  }

  @objc(setLocaleIdentifier:)
  public func setLocaleIdentifier(_ identifier: String?) {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.localeIdentifier = identifier
    }
  }

  @objc(setAdConsentWithAdUserDataGranted:adPersonalizationGranted:)
  public func setAdConsent(adUserDataGranted: Bool, adPersonalizationGranted: Bool) {
    onMain {
      guard Superwall.isInitialized else { return }
      Superwall.shared.adConsent = AdConsent(
        adUserData: adUserDataGranted ? .granted : .denied,
        adPersonalization: adPersonalizationGranted ? .granted : .denied
      )
    }
  }

  private static func assignmentsJson(_ assignments: [Assignment]) -> String {
    let items: [[String: Any]] = assignments.sorted { $0.experimentId < $1.experimentId }.map { assignment in
      [
        "experimentId": assignment.experimentId,
        "variantId": assignment.variant.id,
        "variantType": variantType(assignment.variant.type),
        "paywallId": assignment.variant.paywallId ?? NSNull(),
      ]
    }
    return serialize(["assignments": items, "error": NSNull()])
  }

  private static func variantType(_ type: Experiment.Variant.VariantType) -> String {
    switch type {
    case .treatment: return "treatment"
    case .holdout: return "holdout"
    @unknown default: return "unknown"
    }
  }

  private static func customerInfoJson(_ info: CustomerInfo) -> String {
    let subscriptions: [[String: Any]] = info.subscriptions.map { transaction in
      [
        "transactionId": transaction.transactionId,
        "productId": transaction.productId,
        "purchaseDate": epochMillis(transaction.purchaseDate),
        "expirationDate": transaction.expirationDate.map { epochMillis($0) as Any } ?? NSNull(),
        "isActive": transaction.isActive,
        "willRenew": transaction.willRenew,
        "isRevoked": transaction.isRevoked,
        "isInGracePeriod": transaction.isInGracePeriod,
        "isInBillingRetryPeriod": transaction.isInBillingRetryPeriod,
      ]
    }
    let nonSubscriptions: [[String: Any]] = info.nonSubscriptions.map { transaction in
      [
        "transactionId": transaction.transactionId,
        "productId": transaction.productId,
        "purchaseDate": epochMillis(transaction.purchaseDate),
        "isConsumable": transaction.isConsumable,
        "isRevoked": transaction.isRevoked,
      ]
    }
    return serialize([
      "userId": info.userId,
      "entitlementIds": info.entitlements.map(\.id).sorted(),
      "subscriptions": subscriptions,
      "nonSubscriptions": nonSubscriptions,
    ])
  }

  private static func epochMillis(_ date: Date) -> Int64 {
    Int64((date.timeIntervalSince1970 * 1000).rounded())
  }
}
