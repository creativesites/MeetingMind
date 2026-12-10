package com.craftflowtechnologies.meetingmind.core.billing

/**
 * The plans on sale. There is one paid plan, unlocked by the RevenueCat entitlement [entitlementId]
 * ("meetingmind_pro"). Prices, periods and trial terms are never defined here: they come from the store
 * through the offering, so the paywall can only show what the store will charge.
 */
enum class Plan(val entitlementId: String, val rank: Int, val label: String) {
    FREE("", 0, "Free"),
    BYOK("meetingmind_byok", 1, "MeetingMind BYOK"),
    PRO("meetingmind_pro", 2, "MeetingMind Pro"),
    CHURCH("meetingmind_church", 3, "MeetingMind Church");

    companion object {
        fun fromEntitlementId(id: String): Plan? = entries.firstOrNull { it != FREE && it.entitlementId == id }
    }
}

/**
 * The products in the RevenueCat offering, by their package identifiers.
 */
enum class OfferKind(val packageId: String, val period: String, val defaultPlan: Plan = Plan.PRO) {
    MONTHLY("monthly", "month", Plan.PRO),
    YEARLY("yearly", "year", Plan.PRO),
    LIFETIME("lifetime", "one-time payment", Plan.PRO),
    BYOK_MONTHLY("byok_monthly", "month", Plan.BYOK),
    BYOK_YEARLY("byok_yearly", "year", Plan.BYOK),
    CHURCH_MONTHLY("church_monthly", "month", Plan.CHURCH),
    CHURCH_YEARLY("church_yearly", "year", Plan.CHURCH);

    companion object {
        fun fromPackageId(id: String): OfferKind? = entries.firstOrNull { it.packageId == id }
    }
}

/**
 * The only things a plan actually buys in 1.0. Everything else — Ask across meetings, Speaker ID,
 * Read-to-Me, Circles, local recording, notes, search and export — is free for everyone.
 */
enum class Capability {
    /** A paid managed-cloud allowance. Free users still route through the proxy, which meters the free allowance. */
    MANAGED_CLOUD_AI,
    /** Using a personal Gemini API key in Settings instead of the managed service. */
    BYOK_KEY,
    /** Connected cloud productivity & task integrations (Todoist, GitHub, Linear, Notion, Slack, Teams, Pinned Vault). */
    CONNECTED_INTEGRATIONS,
    /** Automation trigger & workflow recipes (auto-publish, task sync, export on completion). */
    AUTOMATION_RECIPES,
    /** Church ministry & organization workflows (Sermon-to-Circle pack, multi-circle study distribution). */
    CHURCH_ORG_WORKFLOWS,
    /** Cross-Session Deep Intelligence & Executive Action Pack synthesizing patterns, commitment drift, and deliverables across related recordings & notes. */
    DEEP_SYNTHESIS
}

object PlanCapabilities {
    fun has(plan: Plan, capability: Capability): Boolean = when (capability) {
        Capability.MANAGED_CLOUD_AI -> plan == Plan.PRO || plan == Plan.CHURCH
        Capability.BYOK_KEY -> plan == Plan.BYOK || plan == Plan.PRO || plan == Plan.CHURCH
        Capability.CONNECTED_INTEGRATIONS -> plan == Plan.BYOK || plan == Plan.PRO || plan == Plan.CHURCH
        Capability.AUTOMATION_RECIPES -> plan == Plan.BYOK || plan == Plan.PRO || plan == Plan.CHURCH
        Capability.CHURCH_ORG_WORKFLOWS -> plan == Plan.CHURCH
        Capability.DEEP_SYNTHESIS -> plan == Plan.BYOK || plan == Plan.PRO || plan == Plan.CHURCH
    }
}

enum class EntitlementState {
    /** No paid entitlement. */
    NONE,
    ACTIVE,
    /** An introductory period; access is full until it ends. */
    TRIAL,
    /** A payment failed but the store still gives access while it retries. */
    GRACE,
    EXPIRED
}

/**
 * What the store says the user owns. Subscription status is kept apart from onboarding progress, and a
 * purchase callback is never the only source of truth: [effective] drops a stale or lapsed value.
 */
data class Entitlements(
    val plan: Plan = Plan.FREE,
    val state: EntitlementState = EntitlementState.NONE,
    val expiresAtMs: Long? = null,
    val willRenew: Boolean = false,
    /** When the store last confirmed this. Zero means never. */
    val verifiedAtMs: Long = 0,
    /** Which product the person owns (monthly, yearly or lifetime), when the store says; decides what is an upgrade. */
    val ownedKind: OfferKind? = null
) {
    val isPaid: Boolean get() = plan != Plan.FREE && state in PAID_STATES
    fun has(capability: Capability): Boolean = isPaid && PlanCapabilities.has(plan, capability)

    /**
     * The value to act on at [nowMs]. A paid value that has lapsed (its end has passed) or has gone
     * too long without being confirmed (the phone was offline for longer than [MAX_UNVERIFIED_MS])
     * is treated as free. The person's content is never touched, only paid access.
     */
    fun effective(nowMs: Long): Entitlements {
        if (!isPaid) return this
        // In the store's billing grace period the store keeps access on past the old expiry while it retries the
        // payment; the store's own "active" answer decides that, so only staleness ends a GRACE value here.
        val lapsed = state != EntitlementState.GRACE && expiresAtMs != null && nowMs > expiresAtMs
        val stale = nowMs - verifiedAtMs > MAX_UNVERIFIED_MS
        return if (lapsed || stale) FREE_VALUE.copy(state = EntitlementState.EXPIRED, verifiedAtMs = verifiedAtMs) else this
    }

    companion object {
        val FREE_VALUE = Entitlements()
        private val PAID_STATES = setOf(EntitlementState.ACTIVE, EntitlementState.TRIAL, EntitlementState.GRACE)
        /** How long a confirmed entitlement is trusted without hearing from the store again. */
        const val MAX_UNVERIFIED_MS = 7L * 24 * 60 * 60 * 1000
    }
}

/**
 * Moving up from a plan the person already pays for: monthly to yearly or lifetime, yearly to lifetime, or a
 * smaller plan to a bigger one. Nothing is offered over lifetime, and the same product is never sold twice.
 */
object PlanUpgrade {
    private val LADDER = listOf(OfferKind.MONTHLY, OfferKind.YEARLY, OfferKind.LIFETIME)

    fun isUpgrade(owned: Entitlements, offerPlan: Plan, offerKind: OfferKind): Boolean {
        if (!owned.isPaid || owned.ownedKind == OfferKind.LIFETIME) return false
        if (offerPlan != owned.plan) return offerPlan.rank > owned.plan.rank
        val have = owned.ownedKind
        // Unsure what they own: only lifetime is surely a step up and can't clash with a subscription they have.
        if (have == null) return offerKind == OfferKind.LIFETIME
        val from = LADDER.indexOf(have)
        val to = LADDER.indexOf(offerKind)
        return from >= 0 && to > from
    }
}
