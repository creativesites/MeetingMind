package com.craftflowtechnologies.meetingmind.core.billing

import android.app.Activity
import android.app.Application
import com.craftflowtechnologies.meetingmind.BuildConfig
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.PeriodType
import com.revenuecat.purchases.ProductType
import com.revenuecat.purchases.models.GoogleReplacementMode
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitCustomerInfo
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * RevenueCat over Google Play Billing, using the SDK's coroutine API. Every call into the SDK lives in
 * this file. The paid plan is the entitlement [Plan.PRO] ("meetingmind_pro"); the products are the
 * offering's "monthly", "yearly" and "lifetime" packages ([OfferKind]). Prices come from the store.
 */
class RevenueCatBillingGateway(app: Application, apiKey: String) : BillingGateway {
    private val cache = EntitlementCache(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val state = MutableStateFlow(Entitlements())
    private var packages: Map<String, com.revenuecat.purchases.Package> = emptyMap()
    /** The store's last answer, so a plan change can name the subscription it replaces. */
    @Volatile private var lastInfo: CustomerInfo? = null

    override val configured = true
    override val entitlements: StateFlow<Entitlements> = state.asStateFlow()

    init {
        Purchases.logLevel = if (BuildConfig.DEBUG) LogLevel.DEBUG else LogLevel.WARN
        Purchases.configure(PurchasesConfiguration.Builder(app, apiKey).build())
        Purchases.sharedInstance.updatedCustomerInfoListener = com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener { info ->
            scope.launch { publish(info) }
        }
        scope.launch {
            // Start from what the store last confirmed, so the plan is known offline; it lapses on its own.
            runCatching { cache.read() }.getOrNull()?.let { state.value = it.effective(System.currentTimeMillis()) }
            refresh()
        }
    }

    override suspend fun offers(): List<PlanOffer> {
        val available = runCatching { Purchases.sharedInstance.awaitOfferings().current?.availablePackages }
            .getOrNull().orEmpty()
        packages = available.associateBy { it.identifier }
        // Now the products are known, say which one the person owns (it decides what counts as an upgrade).
        lastInfo?.let { publish(it) }
        return available.mapNotNull { p ->
            OfferKind.fromPackageId(p.identifier)?.let { kind ->
                val trialDays = p.product.subscriptionOptions?.freeTrial?.pricingPhases?.firstOrNull()?.billingPeriod?.let { bp ->
                    when (bp.unit.name) {
                        "DAY" -> bp.value
                        "WEEK" -> bp.value * 7
                        "MONTH" -> bp.value * 30
                        else -> null
                    }
                }
                PlanOffer(p.identifier, kind.defaultPlan, p.product.price.formatted, kind, trialDays)
            }
        }
    }

    override suspend fun purchase(activity: Activity, offerId: String): PurchaseResult {
        val pkg = packages[offerId] ?: return PurchaseResult.Failed("That plan is no longer available. Please try again.")
        return try {
            val params = PurchaseParams.Builder(activity, pkg)
            // Monthly to yearly (or a smaller plan to a bigger one): Google Play swaps the subscription at once and
            // credits the unused time, so the person is never charged for two subscriptions. Lifetime is a one-time
            // product and is simply bought; the Welcome page then asks them to cancel the old subscription.
            val replacing = lastInfo?.let { currentSubscriptionId(it) }
            if (pkg.product.type == ProductType.SUBS && replacing != null && replacing != pkg.product.id) {
                params.oldProductId(replacing.substringBefore(":")).googleReplacementMode(GoogleReplacementMode.WITH_TIME_PRORATION)
            }
            val result = Purchases.sharedInstance.awaitPurchase(params.build())
            // Access follows the store's customer info, not the fact that the sheet closed.
            publish(result.customerInfo)
            val e = map(result.customerInfo)
            if (e.isPaid) PurchaseResult.Success(e) else PurchaseResult.Pending
        } catch (e: PurchasesTransactionException) {
            if (e.userCancelled) PurchaseResult.Cancelled else PurchaseResult.Failed(e.error.message)
        } catch (e: PurchasesException) {
            PurchaseResult.Failed(e.error.message)
        }
    }

    override suspend fun restore(): PurchaseResult = try {
        val info = Purchases.sharedInstance.awaitRestore()
        publish(info)
        val e = map(info)
        if (e.isPaid) PurchaseResult.Success(e) else PurchaseResult.Failed("No active subscription was found for this Google account.")
    } catch (e: PurchasesException) {
        PurchaseResult.Failed("Couldn't check your purchases right now. Please try again.")
    }

    override suspend fun refresh() {
        // Offline or store trouble: keep what we had; it lapses by itself if it goes unconfirmed.
        runCatching { Purchases.sharedInstance.awaitCustomerInfo() }.onSuccess { publish(it) }
    }

    override fun appUserId(): String? = runCatching { Purchases.sharedInstance.appUserID }.getOrNull()

    /** The Google Play subscription that gives the person's plan now ("sub:baseplan"), or null (none, or lifetime). */
    private fun currentSubscriptionId(info: CustomerInfo): String? =
        info.entitlements.active.values
            .filter { it.expirationDate != null && it.store == com.revenuecat.purchases.Store.PLAY_STORE }
            .maxByOrNull { Plan.fromEntitlementId(it.identifier)?.rank ?: 0 }
            ?.let { e -> e.productPlanIdentifier?.let { "${e.productIdentifier.substringBefore(":")}:$it" } ?: e.productIdentifier }

    /** Which offer a product is: matched against the offering when it is loaded, else read from its ids. */
    private fun kindOf(productId: String, basePlan: String?, lifetime: Boolean): OfferKind? {
        if (lifetime) return OfferKind.LIFETIME
        val sub = productId.substringBefore(":")
        val plan = basePlan ?: productId.substringAfter(":", "").ifBlank { null }
        packages.values.firstOrNull { p ->
            val id = p.product.id
            id.substringBefore(":") == sub && (plan == null || id.substringAfter(":", "") == plan || id == productId)
        }?.let { return OfferKind.fromPackageId(it.identifier) }
        val words = "$sub ${plan.orEmpty()}".lowercase()
        return when {
            "year" in words || "annual" in words || "p1y" in words -> OfferKind.YEARLY
            "month" in words || "p1m" in words -> OfferKind.MONTHLY
            else -> null
        }
    }

    private suspend fun publish(info: CustomerInfo) {
        lastInfo = info
        val e = map(info)
        // The store's answer stands even if the offline copy can't be saved (full or unreadable storage): a
        // failed write must never crash the app or undo a purchase that Google Play has already confirmed.
        runCatching { cache.write(e) }
        state.value = e.effective(System.currentTimeMillis())
    }

    /**
     * Reads the highest-ranked active paid entitlement across Church, Pro and BYOK. A billing problem
     * keeps access during the store's grace period; a trial counts as paid. Lifetime purchases have no expiry.
     */
    private fun map(info: CustomerInfo): Entitlements {
        val now = System.currentTimeMillis()
        val matchedPlan = Plan.entries
            .filter { it != Plan.FREE }
            .sortedByDescending { it.rank }
            .firstOrNull { info.entitlements.active[it.entitlementId] != null }
            ?: return Entitlements(verifiedAtMs = now)
        val ent = info.entitlements.active[matchedPlan.entitlementId] ?: return Entitlements(verifiedAtMs = now)
        val state = when {
            ent.billingIssueDetectedAt != null -> EntitlementState.GRACE
            ent.periodType == PeriodType.TRIAL -> EntitlementState.TRIAL
            else -> EntitlementState.ACTIVE
        }
        val kind = kindOf(ent.productIdentifier, ent.productPlanIdentifier, lifetime = ent.expirationDate == null)
        return Entitlements(matchedPlan, state, ent.expirationDate?.time, ent.willRenew, now, ownedKind = kind)
    }
}
