package com.superwall.maui.bridge

import android.app.Activity
import android.app.Application
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.superwall.sdk.Superwall
import com.superwall.sdk.analytics.superwall.SuperwallEventInfo
import com.superwall.sdk.config.options.EventTrackingBehavior
import com.superwall.sdk.config.options.AdConsent
import com.superwall.sdk.config.options.AdConsentStatus
import com.superwall.sdk.models.assignment.ConfirmedAssignment
import com.superwall.sdk.models.attribution.AttributionProvider
import com.superwall.sdk.config.options.PaywallOptions
import com.superwall.sdk.config.options.SuperwallOptions
import com.superwall.sdk.delegate.RestorationResult
import com.superwall.sdk.delegate.PurchaseResult as NativePurchaseResult
import com.superwall.sdk.delegate.SuperwallDelegateJava
import com.superwall.sdk.identity.IdentityOptions
import com.superwall.sdk.identity.identify
import com.superwall.sdk.identity.setUserAttributes
import com.superwall.sdk.logger.LogLevel
import com.superwall.sdk.misc.ActivityProvider
import com.superwall.sdk.models.entitlements.SubscriptionStatus
import com.superwall.sdk.models.triggers.Experiment
import com.superwall.sdk.paywall.presentation.PaywallInfo
import com.superwall.sdk.paywall.presentation.PaywallPresentationHandler
import com.superwall.sdk.store.abstractions.product.StoreProduct
import com.superwall.sdk.analytics.superwall.SuperwallEvent
import com.superwall.sdk.paywall.presentation.dismiss
import com.superwall.sdk.paywall.presentation.get_presentation_result.getPresentationResult
import com.superwall.sdk.paywall.presentation.internal.state.PaywallResult
import com.superwall.sdk.paywall.presentation.internal.state.PaywallSkippedReason
import com.superwall.sdk.paywall.presentation.register
import com.superwall.sdk.paywall.presentation.result.PresentationResult
import com.superwall.sdk.store.testmode.TestModeBehavior
import java.net.URI
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

interface ActivityProviderCallback {
    fun getCurrentActivity(): Activity?
}

interface ConfigureCallback {
    fun onComplete(success: Boolean, error: String?)
}

interface CompletionCallback {
    fun onComplete()
}

interface RestorePurchasesCallback {
    fun onComplete(resultJson: String)
}

interface JsonCallback {
    fun onComplete(json: String)
}

interface PresentationListener {
    fun onPresent(paywallInfoJson: String)
    fun onDismiss(paywallInfoJson: String, resultJson: String)
    fun onError(message: String)
    fun onSkip(reasonJson: String)
    fun onFeature()
}

interface EventListener {
    fun onEvent(eventJson: String)
}

interface DelegateListener {
    fun onDelegateEvent(kind: String, payloadJson: String)
}

/** Java-friendly surface bound by .NET. Only String/boolean/callback interfaces cross this boundary. */
object SuperwallMauiBridge {
    @JvmStatic
    fun configure(
        application: Application,
        apiKey: String,
        optionsJson: String?,
        activityProvider: ActivityProviderCallback?,
        callback: ConfigureCallback,
    ) = BridgeCore.configure(application, apiKey, optionsJson, activityProvider, callback)

    @JvmStatic
    fun isConfigured(): Boolean = BridgeCore.configured

    @JvmStatic
    fun getSubscriptionStatusJson(): String = BridgeCore.subscriptionStatusJson()

    @JvmStatic
    fun setEventListener(listener: EventListener?) {
        BridgeCore.eventListener = listener
    }

    @JvmStatic
    fun setDelegateListener(listener: DelegateListener?) {
        BridgeCore.delegateListener = listener
    }

    @JvmStatic
    fun register(
        placement: String,
        paramsJson: String?,
        hasFeature: Boolean,
        listener: PresentationListener?,
    ) = BridgeCore.register(placement, paramsJson, hasFeature, listener)

    @JvmStatic
    fun dismiss(callback: CompletionCallback) = BridgeCore.dismiss(callback)

    @JvmStatic
    fun restorePurchases(callback: RestorePurchasesCallback) = BridgeCore.restorePurchases(callback)

    @JvmStatic
    fun getProducts(productIdsJson: String, callback: JsonCallback) = BridgeCore.getProducts(productIdsJson, callback)

    @JvmStatic
    fun purchase(productId: String, callback: JsonCallback) = BridgeCore.purchase(productId, callback)

    @JvmStatic
    fun consumePurchase(purchaseToken: String, callback: JsonCallback) = BridgeCore.consumePurchase(purchaseToken, callback)

    @JvmStatic
    fun identify(userId: String, restorePaywallAssignments: Boolean) =
        BridgeCore.identify(userId, restorePaywallAssignments)

    @JvmStatic
    fun reset() = BridgeCore.reset()

    @JvmStatic
    fun getUserId(): String? = BridgeCore.userId()

    @JvmStatic
    fun isLoggedIn(): Boolean = BridgeCore.isLoggedIn()

    @JvmStatic
    fun setUserAttributes(json: String) = BridgeCore.setUserAttributes(json)

    @JvmStatic
    fun getUserAttributesJson(): String = BridgeCore.userAttributesJson()

    @JvmStatic
    fun getPresentationResult(placement: String, paramsJson: String?, callback: JsonCallback) =
        BridgeCore.getPresentationResult(placement, paramsJson, callback)

    @JvmStatic
    fun preloadAllPaywalls() = BridgeCore.preloadAllPaywalls()

    @JvmStatic
    fun preloadPaywalls(placementsJson: String) = BridgeCore.preloadPaywalls(placementsJson)

    @JvmStatic
    fun isPaywallPresented(): Boolean = BridgeCore.isPaywallPresented()

    /** Safe before configure: the SDK stores the link until configuration finishes. */
    @JvmStatic
    fun handleDeepLink(url: String): Boolean = BridgeCore.handleDeepLink(url)

    @JvmStatic
    fun setLogLevel(level: String) = BridgeCore.setLogLevel(level)

    @JvmStatic
    fun setIntegrationAttributes(json: String) = ExtrasCore.setIntegrationAttributes(json)

    @JvmStatic
    fun getIntegrationAttributesJson(): String = ExtrasCore.integrationAttributesJson()

    @JvmStatic
    fun getDeviceAttributes(callback: JsonCallback) = ExtrasCore.deviceAttributes(callback)

    @JvmStatic
    fun getLatestPaywallInfoJson(): String? = ExtrasCore.latestPaywallInfoJson()

    @JvmStatic
    fun togglePaywallSpinner(isHidden: Boolean) = ExtrasCore.togglePaywallSpinner(isHidden)

    @JvmStatic
    fun setOverrideProductsByName(json: String?) = ExtrasCore.setOverrideProductsByName(json)

    @JvmStatic
    fun confirmAllAssignments(callback: JsonCallback) = ExtrasCore.confirmAllAssignments(callback)

    @JvmStatic
    fun getAssignmentsJson(): String = ExtrasCore.assignmentsJson()

    @JvmStatic
    fun getEntitlementsJson(): String = ExtrasCore.entitlementsJson()

    @JvmStatic
    fun getCustomerInfoJson(): String = ExtrasCore.customerInfoJson()

    // Not getLogLevel(): with setLogLevel the .NET binding would merge both into a property.
    @JvmStatic
    fun currentLogLevel(): String = ExtrasCore.logLevel()

    @JvmStatic
    fun setLocaleIdentifier(identifier: String?) = ExtrasCore.setLocaleIdentifier(identifier)

    @JvmStatic
    fun setAdConsent(adUserDataGranted: Boolean, adPersonalizationGranted: Boolean) =
        ExtrasCore.setAdConsent(adUserDataGranted, adPersonalizationGranted)

}

// .NET class-parse resolves every non-private member of non-anonymous classes, even package-private ones.
// Rule: non-private members here use only Java/bridge types (SDK objects travel as Any); SDK-typed code is
// private or lives in anonymous objects/lambdas.
private object BridgeCore {
    @Volatile
    var configured = false

    @Volatile
    var eventListener: EventListener? = null

    @Volatile
    var delegateListener: DelegateListener? = null

    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val mainHandler = Handler(Looper.getMainLooper())

    fun configure(
        application: Application,
        apiKey: String,
        optionsJson: String?,
        activityProvider: ActivityProviderCallback?,
        callback: ConfigureCallback,
    ) {
        if (configured) {
            callback.onComplete(true, null)
            return
        }

        val options = parseOptions(optionsJson)
        val sdkActivityProvider = activityProvider?.let { provider ->
            object : ActivityProvider {
                override fun getCurrentActivity(): Activity? = provider.getCurrentActivity()
            }
        }

        Superwall.configure(
            applicationContext = application,
            apiKey = apiKey,
            options = options,
            activityProvider = sdkActivityProvider,
        ) { result ->
            result.fold(
                onSuccess = {
                    configured = true
                    callback.onComplete(true, null)
                },
                onFailure = { error -> callback.onComplete(false, error.message) },
            )
        }

        Superwall.instance.setJavaDelegate(createDelegate())
    }

    fun register(
        placement: String,
        paramsJson: String?,
        hasFeature: Boolean,
        listener: PresentationListener?,
    ) {
        if (!configured) {
            listener?.onError("Superwall is not configured")
            return
        }

        val handler = PaywallPresentationHandler()
        handler.onPresent { info -> listener?.onPresent(paywallInfoJson(info)) }
        handler.onDismiss { info, result ->
            listener?.onDismiss(paywallInfoJson(info), paywallResultJson(result))
        }
        handler.onError { error -> listener?.onError(error.message ?: "Unknown Superwall error") }
        handler.onSkip { reason -> listener?.onSkip(skipReasonJson(reason)) }

        try {
            val params = parseParams(paramsJson)
            val feature: (() -> Unit)? = if (hasFeature) ({ listener?.onFeature() }) else null
            Superwall.instance.register(placement, params, handler, feature)
        } catch (error: Exception) {
            listener?.onError(error.message ?: "Unable to register placement")
        }
    }

    fun dismiss(callback: CompletionCallback) {
        if (!configured) {
            callback.onComplete()
            return
        }

        scope.launch {
            try {
                Superwall.instance.dismiss()
            } finally {
                callback.onComplete()
            }
        }
    }

    fun restorePurchases(callback: RestorePurchasesCallback) {
        if (!configured) {
            callback.onComplete(restoreResultJson(false, "Superwall is not configured"))
            return
        }

        scope.launch {
            val restoreResult = runCatching { Superwall.instance.restorePurchases() }
                .getOrElse { Result.failure(it) }
            val payload = restoreResult.fold(
                onSuccess = { restoration ->
                    when (restoration) {
                        is RestorationResult.Restored -> restoreResultJson(true, null)
                        is RestorationResult.Failed -> restoreResultJson(false, restoration.error?.message)
                    }
                },
                onFailure = { error -> restoreResultJson(false, error.message) },
            )
            callback.onComplete(payload)
        }
    }

    fun getProducts(productIdsJson: String, callback: JsonCallback) {
        if (!configured) {
            callback.onComplete(storeProductsError("Superwall is not configured"))
            return
        }

        scope.launch {
            runCatching {
                val json = JSONArray(productIdsJson)
                val productIds = (0 until json.length()).map { json.getString(it) }.distinct().toTypedArray()
                Superwall.instance.getProducts(*productIds).getOrThrow()
            }.fold(
                onSuccess = { products ->
                    val array = JSONArray()
                    products.values.sortedBy { it.productIdentifier }.forEach { array.put(storeProductJson(it)) }
                    callback.onComplete(JSONObject().put("products", array).toString())
                },
                onFailure = { error -> callback.onComplete(storeProductsError(error.message ?: "Unable to fetch products")) },
            )
        }
    }

    fun purchase(productId: String, callback: JsonCallback) {
        if (!configured) {
            callback.onComplete(storePurchaseResultJson(NativePurchaseResult.Failed("Superwall is not configured")))
            return
        }

        scope.launch {
            val result = runCatching { Superwall.instance.purchase(productId) }
                .fold(
                    onSuccess = { it },
                    onFailure = { Result.failure(it) },
                )
            callback.onComplete(
                result.fold(
                    onSuccess = ::storePurchaseResultJson,
                    onFailure = { error -> storePurchaseResultJson(NativePurchaseResult.Failed(error.message ?: "Purchase failed")) },
                ),
            )
        }
    }

    fun consumePurchase(purchaseToken: String, callback: JsonCallback) {
        if (!configured) {
            callback.onComplete(storeConsumeResultJson("failed", "Superwall is not configured"))
            return
        }

        scope.launch {
            Superwall.instance.consume(purchaseToken).fold(
                onSuccess = { token -> callback.onComplete(storeConsumeResultJson("consumed", token = token)) },
                onFailure = { error -> callback.onComplete(storeConsumeResultJson("failed", error.message)) },
            )
        }
    }

    fun subscriptionStatusJson(): String =
        if (configured) subscriptionStatusJson(Superwall.instance.subscriptionStatus.value)
        else subscriptionStatusJson(SubscriptionStatus.Unknown)

    // User

    fun identify(userId: String, restorePaywallAssignments: Boolean) {
        if (!Superwall.initialized) return
        Superwall.instance.identify(userId, IdentityOptions(restorePaywallAssignments))
    }

    fun reset() {
        if (!Superwall.initialized) return
        Superwall.instance.reset()
    }

    fun userId(): String? = if (Superwall.initialized) Superwall.instance.userId else null

    fun isLoggedIn(): Boolean = Superwall.initialized && Superwall.instance.isLoggedIn

    fun setUserAttributes(json: String) {
        if (!Superwall.initialized) return
        val parsed = JSONObject(json)
        val attributes = mutableMapOf<String, Any?>()
        val keys = parsed.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = parsed.get(key)
            attributes[key] = if (value == JSONObject.NULL) null else value
        }
        Superwall.instance.setUserAttributes(attributes)
    }

    fun userAttributesJson(): String {
        val json = JSONObject()
        if (!Superwall.initialized) return json.toString()
        Superwall.instance.userAttributes.forEach { (key, value) ->
            val wireValue: Any = when (value) {
                is String, is Boolean, is Int, is Long -> value
                is Number -> value.toDouble().takeIf { it.isFinite() } ?: value.toString()
                else -> value.toString()
            }
            json.put(key, wireValue)
        }
        return json.toString()
    }

    // Presentation control

    fun getPresentationResult(placement: String, paramsJson: String?, callback: JsonCallback) {
        if (!Superwall.initialized) {
            callback.onComplete(errorJson("Superwall is not configured"))
            return
        }

        scope.launch {
            val payload = runCatching {
                Superwall.instance.getPresentationResult(placement, parseParams(paramsJson))
            }.getOrElse { Result.failure(it) }.fold(
                onSuccess = { presentationResultJson(it) },
                onFailure = { errorJson(it.message ?: "Unable to get presentation result") },
            )
            callback.onComplete(payload)
        }
    }

    fun preloadAllPaywalls() {
        if (!Superwall.initialized) return
        Superwall.instance.preloadAllPaywalls()
    }

    fun preloadPaywalls(placementsJson: String) {
        if (!Superwall.initialized) return
        val array = JSONArray(placementsJson)
        val placements = (0 until array.length()).map { array.getString(it) }.toSet()
        Superwall.instance.preloadPaywalls(placements)
    }

    fun isPaywallPresented(): Boolean = Superwall.initialized && Superwall.instance.isPaywallPresented

    // Deep links and runtime settings

    fun handleDeepLink(url: String): Boolean =
        Superwall.handleDeepLink(Uri.parse(url)).getOrDefault(false)

    fun setLogLevel(level: String) {
        val logLevel = logLevel(level) ?: return
        if (!Superwall.initialized) return
        Superwall.instance.logLevel = logLevel
    }

    // Delegate

    fun sendEvent(payload: String) {
        mainHandler.post { eventListener?.onEvent(payload) }
    }

    fun sendDelegateEvent(kind: String, payload: String) {
        mainHandler.post { delegateListener?.onDelegateEvent(kind, payload) }
    }

    // Mapping to the JSON contract (docs/architecture.md §4.4)

    private fun parseOptions(optionsJson: String?): SuperwallOptions {
        val options = SuperwallOptions()
        val json = runCatching { JSONObject(optionsJson ?: "{}") }.getOrElse { JSONObject() }
        logLevel(json.optString("logLevel"))?.let { options.logging.level = it }
        testModeBehavior(json.optString("testModeBehavior"))?.let { options.testModeBehavior = it }
        if (json.has("localeIdentifier")) {
            options.localeIdentifier = json.getString("localeIdentifier")
        }
        eventTrackingBehavior(json.optString("eventTrackingBehavior"))?.let { options.eventTrackingBehavior = it }
        json.optJSONObject("paywalls")?.let { applyPaywallOptions(it, options.paywalls) }
        return options
    }

    private fun applyPaywallOptions(json: JSONObject, paywalls: PaywallOptions) {
        if (json.has("isHapticFeedbackEnabled")) {
            paywalls.isHapticFeedbackEnabled = json.getBoolean("isHapticFeedbackEnabled")
        }
        if (json.has("shouldShowPurchaseFailureAlert")) {
            paywalls.shouldShowPurchaseFailureAlert = json.getBoolean("shouldShowPurchaseFailureAlert")
        }
        if (json.has("shouldPreload")) {
            paywalls.shouldPreload = json.getBoolean("shouldPreload")
        }
        if (json.has("automaticallyDismiss")) {
            paywalls.automaticallyDismiss = json.getBoolean("automaticallyDismiss")
        }
    }

    private fun logLevel(value: String?): LogLevel? = when (value) {
        "debug" -> LogLevel.debug
        "info" -> LogLevel.info
        "warn" -> LogLevel.warn
        "error" -> LogLevel.error
        "none" -> LogLevel.none
        else -> null
    }

    private fun testModeBehavior(value: String?): TestModeBehavior? = when (value) {
        "automatic" -> TestModeBehavior.AUTOMATIC
        "whenEnabledForUser" -> TestModeBehavior.WHEN_ENABLED_FOR_USER
        "never" -> TestModeBehavior.NEVER
        "always" -> TestModeBehavior.ALWAYS
        else -> null
    }

    private fun eventTrackingBehavior(value: String?): EventTrackingBehavior? = when (value) {
        "all" -> EventTrackingBehavior.ALL
        "superwallOnly" -> EventTrackingBehavior.SUPERWALL_ONLY
        "none" -> EventTrackingBehavior.NONE
        else -> null
    }

    fun parseParams(paramsJson: String?): Map<String, Any>? {
        if (paramsJson.isNullOrBlank()) return null
        val json = JSONObject(paramsJson)
        val result = mutableMapOf<String, Any>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.get(key)
            require(value is String || value is Boolean || value is Number) {
                "Placement parameter '$key' must be a string, boolean or number"
            }
            result[key] = value
        }
        return result
    }

    fun paywallInfoJson(paywallInfo: Any): String {
        val info = paywallInfo as PaywallInfo
        return JSONObject()
            .put("identifier", info.identifier)
            .put("name", info.name)
            .put("url", info.url.toString())
            .put("presentedByPlacementWithName", info.presentedByEventWithName ?: JSONObject.NULL)
            .put("productIds", JSONArray(info.productIds))
            .toString()
    }

    private fun paywallResultJson(result: PaywallResult): String {
        val json = JSONObject()
        when (result) {
            is PaywallResult.Purchased -> json.put("type", "purchased").put("productId", result.productId)
            is PaywallResult.Declined -> json.put("type", "declined")
            is PaywallResult.Restored -> json.put("type", "restored")
            else -> json.put("type", "unknown")
        }
        return json.toString()
    }

    private fun skipReasonJson(reason: PaywallSkippedReason): String {
        val type = when (reason) {
            is PaywallSkippedReason.Holdout -> "holdout"
            is PaywallSkippedReason.NoAudienceMatch -> "noAudienceMatch"
            is PaywallSkippedReason.PlacementNotFound -> "placementNotFound"
            is PaywallSkippedReason.UserIsSubscribed -> "userIsSubscribed"
            else -> "unknown"
        }
        return JSONObject().put("type", type).toString()
    }

    fun presentationResultJson(presentationResult: Any): String = when (val result = presentationResult as PresentationResult) {
        is PresentationResult.PlacementNotFound -> JSONObject().put("type", "placementNotFound")
        is PresentationResult.NoAudienceMatch -> JSONObject().put("type", "noAudienceMatch")
        is PresentationResult.Paywall -> JSONObject().put("type", "paywall").put("experiment", experimentJson(result.experiment))
        is PresentationResult.Holdout -> JSONObject().put("type", "holdout").put("experiment", experimentJson(result.experiment))
        is PresentationResult.PaywallNotAvailable -> JSONObject().put("type", "paywallNotAvailable")
    }.toString()

    private fun experimentJson(experiment: Experiment): JSONObject = JSONObject()
        .put("id", experiment.id)
        .put("groupId", experiment.groupId)
        .put("variantId", experiment.variant.id)
        .put("paywallId", experiment.variant.paywallId ?: JSONObject.NULL)

    fun eventJson(eventInfo: Any): String {
        val info = eventInfo as SuperwallEventInfo
        val params = JSONObject()
        info.params.forEach { (key, value) -> params.put(key, value?.toString() ?: JSONObject.NULL) }
        val payload = JSONObject().put("name", info.event.rawName).put("params", params)
        val completed = info.event as? SuperwallEvent.TransactionComplete
        completed?.let { event ->
            val transaction = event.transaction
            payload.put(
                "transaction",
                JSONObject()
                    .put("productId", event.product.productIdentifier)
                    .put("transactionId", transaction?.storeTransactionId ?: JSONObject.NULL)
                    .put("originalTransactionId", transaction?.originalTransactionIdentifier ?: JSONObject.NULL)
                    .put("purchaseToken", transaction?.purchaseToken ?: JSONObject.NULL)
                    .put("signature", transaction?.signature ?: JSONObject.NULL),
            )
        }
        return payload.toString()
    }

    fun storeProductJson(value: Any): JSONObject {
        val product = value as StoreProduct
        return JSONObject()
            .put("productId", product.productIdentifier)
            .put("price", product.price)
            .put("localizedPrice", product.localizedPrice)
            .put("currencyCode", product.currencyCode ?: JSONObject.NULL)
            .put("currencySymbol", product.currencySymbol ?: JSONObject.NULL)
    }

    fun storeProductsError(message: String): String =
        JSONObject().put("products", JSONArray()).put("error", message).toString()

    fun storePurchaseResultJson(value: Any): String {
        val json = JSONObject()
        when (val result = value as NativePurchaseResult) {
            is NativePurchaseResult.Purchased -> json.put("status", "purchased")
            is NativePurchaseResult.Cancelled -> json.put("status", "canceled")
            is NativePurchaseResult.Pending -> json.put("status", "pending")
            is NativePurchaseResult.Failed -> json.put("status", "failed").put("error", result.errorMessage)
        }
        if (!json.has("error")) json.put("error", JSONObject.NULL)
        return json.toString()
    }

    private fun storeConsumeResultJson(status: String, error: String? = null, token: String? = null): String {
        val json = JSONObject().put("status", status)
        error?.let { json.put("error", it) }
        token?.let { json.put("purchaseToken", it) }
        return json.toString()
    }

    fun subscriptionStatusJson(subscriptionStatus: Any): String {
        val status = subscriptionStatus as SubscriptionStatus
        // Entitlement.isActive is not reliably set inside Active; membership in Active is what counts.
        val activeIds = when (status) {
            is SubscriptionStatus.Active -> status.entitlements.map { it.id }.sorted()
            else -> emptyList()
        }
        val state = when (status) {
            is SubscriptionStatus.Unknown -> "unknown"
            is SubscriptionStatus.Active -> "active"
            is SubscriptionStatus.Inactive -> "inactive"
        }
        return JSONObject().put("status", state).put("activeEntitlementIds", JSONArray(activeIds)).toString()
    }

    fun restoreResultJson(restored: Boolean, error: String?): String {
        val json = JSONObject().put("type", if (restored) "restored" else "failed")
        if (!restored) json.put("error", error ?: JSONObject.NULL)
        return json.toString()
    }

    fun errorJson(message: String): String =
        JSONObject().put("type", "error").put("error", message).toString()

    fun urlJson(url: String): String = JSONObject().put("url", url).toString()

    private fun createDelegate(): SuperwallDelegateJava = object : SuperwallDelegateJava {
        override fun handleSuperwallEvent(eventInfo: SuperwallEventInfo) {
            sendEvent(eventJson(eventInfo))
        }

        override fun subscriptionStatusDidChange(from: SubscriptionStatus, to: SubscriptionStatus) {
            sendDelegateEvent("subscriptionStatusDidChange", subscriptionStatusJson(to))
        }

        override fun handleCustomPaywallAction(name: String) {
            sendDelegateEvent("customPaywallAction", JSONObject().put("name", name).toString())
        }

        override fun willPresentPaywall(paywallInfo: PaywallInfo) {
            sendDelegateEvent("willPresentPaywall", paywallInfoJson(paywallInfo))
        }

        override fun didPresentPaywall(paywallInfo: PaywallInfo) {
            sendDelegateEvent("didPresentPaywall", paywallInfoJson(paywallInfo))
        }

        override fun willDismissPaywall(paywallInfo: PaywallInfo) {
            sendDelegateEvent("willDismissPaywall", paywallInfoJson(paywallInfo))
        }

        override fun didDismissPaywall(paywallInfo: PaywallInfo) {
            sendDelegateEvent("didDismissPaywall", paywallInfoJson(paywallInfo))
        }

        override fun paywallWillOpenURL(url: URI) {
            sendDelegateEvent("paywallWillOpenUrl", urlJson(url.toString()))
        }

        override fun paywallWillOpenDeepLink(url: Uri) {
            sendDelegateEvent("paywallWillOpenDeepLink", urlJson(url.toString()))
        }
    }
}

// Same class-parse rule as BridgeCore: non-private signatures use only Java/bridge types.
private object ExtrasCore {
    fun setIntegrationAttributes(json: String) {
        if (!Superwall.initialized) return
        val parsed = JSONObject(json)
        val attributes = mutableMapOf<AttributionProvider, String>()
        var hasKnownKey = false
        for (key in parsed.keys()) {
            val provider = AttributionProvider.values().firstOrNull { it.rawName == key } ?: continue
            hasKnownKey = true
            if (!parsed.isNull(key)) attributes[provider] = parsed.getString(key)
        }
        if (!hasKnownKey) return
        // The Android SDK replaces the whole set; keys with null values are simply left out.
        Superwall.instance.setIntegrationAttributes(attributes)
    }

    fun integrationAttributesJson(): String =
        if (Superwall.initialized) JSONObject(Superwall.instance.integrationAttributes).toString() else "{}"

    fun deviceAttributes(callback: JsonCallback) {
        if (!Superwall.initialized) {
            callback.onComplete("{}")
            return
        }

        BridgeCore.scope.launch {
            val json = runCatching { attributesJson(Superwall.instance.deviceAttributes()) }.getOrElse { "{}" }
            callback.onComplete(json)
        }
    }

    fun attributesJson(attributes: Map<String, Any?>): String {
        val json = JSONObject()
        attributes.forEach { (key, value) ->
            val wireValue: Any = when (value) {
                null -> JSONObject.NULL
                is String, is Boolean, is Int, is Long -> value
                is Number -> value.toDouble().takeIf { it.isFinite() } ?: value.toString()
                else -> JSONObject.wrap(value) ?: value.toString()
            }
            json.put(key, wireValue)
        }
        return json.toString()
    }

    fun latestPaywallInfoJson(): String? =
        if (Superwall.initialized) Superwall.instance.latestPaywallInfo?.let { BridgeCore.paywallInfoJson(it) } else null

    fun togglePaywallSpinner(isHidden: Boolean) {
        if (!Superwall.initialized) return
        BridgeCore.mainHandler.post { Superwall.instance.togglePaywallSpinner(isHidden) }
    }

    fun setOverrideProductsByName(json: String?) {
        if (!Superwall.initialized) return
        val overrides = mutableMapOf<String, String>()
        if (json != null) {
            val parsed = JSONObject(json)
            for (key in parsed.keys()) {
                if (!parsed.isNull(key)) overrides[key] = parsed.getString(key)
            }
        }
        Superwall.instance.overrideProductsByName = overrides
    }

    fun confirmAllAssignments(callback: JsonCallback) {
        if (!Superwall.initialized) {
            callback.onComplete(assignmentsError("Superwall is not configured"))
            return
        }

        BridgeCore.scope.launch {
            val result = runCatching { Superwall.instance.confirmAllAssignments() }.getOrElse { Result.failure(it) }
            callback.onComplete(
                result.fold(
                    onSuccess = { assignmentsJson(it) },
                    onFailure = { assignmentsError(it.message ?: "Unable to confirm assignments") },
                ),
            )
        }
    }

    fun assignmentsJson(): String {
        if (!Superwall.initialized) return assignmentsJson(emptyList<Any>())
        return Superwall.instance.getAssignments().fold(
            onSuccess = { assignmentsJson(it) },
            onFailure = { assignmentsError(it.message ?: "Unable to read assignments") },
        )
    }

    fun assignmentsJson(assignments: List<*>): String {
        val array = JSONArray()
        assignments.map { it as ConfirmedAssignment }.sortedBy { it.experimentId }.forEach { assignment ->
            array.put(
                JSONObject()
                    .put("experimentId", assignment.experimentId)
                    .put("variantId", assignment.variant.id)
                    .put("variantType", assignment.variant.type.name.lowercase())
                    .put("paywallId", assignment.variant.paywallId ?: JSONObject.NULL),
            )
        }
        return JSONObject().put("assignments", array).put("error", JSONObject.NULL).toString()
    }

    fun assignmentsError(message: String): String =
        JSONObject().put("assignments", JSONArray()).put("error", message).toString()

    fun entitlementsJson(): String {
        val json = JSONObject()
        if (!Superwall.initialized) {
            return json.put("all", JSONArray()).put("active", JSONArray()).put("inactive", JSONArray()).toString()
        }
        val entitlements = Superwall.instance.entitlements
        return json
            .put("all", JSONArray(entitlements.all.map { it.id }.sorted()))
            .put("active", JSONArray(entitlements.active.map { it.id }.sorted()))
            .put("inactive", JSONArray(entitlements.inactive.map { it.id }.sorted()))
            .toString()
    }

    fun customerInfoJson(): String {
        if (!Superwall.initialized) return JSONObject().put("error", "Superwall is not configured").toString()
        val info = Superwall.instance.getCustomerInfo()
        val subscriptions = JSONArray()
        info.subscriptions.forEach { transaction ->
            subscriptions.put(
                JSONObject()
                    .put("transactionId", transaction.transactionId)
                    .put("productId", transaction.productId)
                    .put("purchaseDate", transaction.purchaseDate.time)
                    .put("expirationDate", transaction.expirationDate?.time ?: JSONObject.NULL)
                    .put("isActive", transaction.isActive)
                    .put("willRenew", transaction.willRenew)
                    .put("isRevoked", transaction.isRevoked)
                    .put("isInGracePeriod", transaction.isInGracePeriod)
                    .put("isInBillingRetryPeriod", transaction.isInBillingRetryPeriod),
            )
        }
        val nonSubscriptions = JSONArray()
        info.nonSubscriptions.forEach { transaction ->
            nonSubscriptions.put(
                JSONObject()
                    .put("transactionId", transaction.transactionId)
                    .put("productId", transaction.productId)
                    .put("purchaseDate", transaction.purchaseDate.time)
                    .put("isConsumable", transaction.isConsumable)
                    .put("isRevoked", transaction.isRevoked),
            )
        }
        return JSONObject()
            .put("userId", info.userId)
            .put("entitlementIds", JSONArray(info.entitlements.map { it.id }.sorted()))
            .put("subscriptions", subscriptions)
            .put("nonSubscriptions", nonSubscriptions)
            .toString()
    }

    fun logLevel(): String = if (Superwall.initialized) Superwall.instance.logLevel.name else ""

    fun setLocaleIdentifier(identifier: String?) {
        if (!Superwall.initialized) return
        Superwall.instance.localeIdentifier = identifier
    }

    fun setAdConsent(adUserDataGranted: Boolean, adPersonalizationGranted: Boolean) {
        if (!Superwall.initialized) return
        Superwall.instance.adConsent = AdConsent.Custom(
            adUserData = if (adUserDataGranted) AdConsentStatus.Granted else AdConsentStatus.Denied,
            adPersonalization = if (adPersonalizationGranted) AdConsentStatus.Granted else AdConsentStatus.Denied,
        )
    }
}
