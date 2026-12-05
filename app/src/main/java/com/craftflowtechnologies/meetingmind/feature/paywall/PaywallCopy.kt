package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.billing.TrialTerms
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import java.math.BigDecimal
import java.math.RoundingMode

/** Which icon a row uses. The screen maps each to a Material icon, so this file stays plain Kotlin and testable. */
enum class OutcomeIcon { INSIGHTS, BOLT, HUB, CALENDAR, DESCRIPTION, LAYERS, GROUP, CLOUD, CHECK }

/**
 * One outcome row for the person's space. Each row names what it sells: a gated [Capability] or a Learning/Personal
 * [PaywallFeature]. A row never promises something the free plan also does (PaywallCopyTest checks this).
 */
data class OutcomeRow(
    val title: String,
    val sub: String,
    val icon: OutcomeIcon,
    val capability: Capability? = null,
    val feature: PaywallFeature? = null
)

/** One row on the all-plans sheet: the store's offer, its name and who it is for. */
data class MorePlanRow(val offer: PlanOffer, val name: String, val who: String)

/** The outcome the main page leads with, chosen from the spaces the person kept in onboarding. */
data class OutcomeCopy(val headline: String, val rows: List<OutcomeRow>)

enum class PaywallCtaKind { BUY, MANAGE, RETRY, UNAVAILABLE }

data class PaywallCta(val label: String, val kind: PaywallCtaKind, val enabled: Boolean)

/** Which offer the exit sheet makes: a free trial on yearly, or one month. */
enum class ExitKind { TRIAL, MONTHLY }

data class ExitOffer(val kind: ExitKind, val offer: PlanOffer)

/** A feature moment: what the Pro feature is, in one honest sentence, and what the preview is of. */
data class FeatureCopy(val title: String, val body: String, val previewHead: String)

/** One card on the Welcome page: where to start. */
data class StartCard(val title: String, val sub: String, val icon: OutcomeIcon)

object PaywallCopy {
    private val generalRows = listOf(
        OutcomeRow("Deep synthesis across your recordings", "Patterns and promises that drift, across every recording.", OutcomeIcon.INSIGHTS, capability = Capability.DEEP_SYNTHESIS),
        OutcomeRow("Follow-ups written for you", "Drafted after each call. Sent only when you press send.", OutcomeIcon.BOLT, capability = Capability.AUTOMATION_RECIPES),
        OutcomeRow("A bigger cloud allowance", "More managed AI for your recordings.", OutcomeIcon.CLOUD, capability = Capability.MANAGED_CLOUD_AI)
    )

    /**
     * The headline and the three rows for the person's space. Every row is a paid thing the code gates (capability) or
     * a paid Learning/Personal extra (feature). Ask across meetings, Speaker ID, Read-to-Me and Circles stay free and
     * are never sold here.
     */
    fun outcome(spaces: Set<NotebookSpace>): OutcomeCopy = when (spaces.singleOrNull()) {
        NotebookSpace.WORK -> OutcomeCopy(
            "Keep every meeting working for you",
            listOf(
                OutcomeRow("Deep synthesis across your meetings", "Patterns and promises that drift, across every recording.", OutcomeIcon.INSIGHTS, capability = Capability.DEEP_SYNTHESIS),
                OutcomeRow("Follow-ups written for you", "Drafted after each call. Sent only when you press send.", OutcomeIcon.BOLT, capability = Capability.AUTOMATION_RECIPES),
                OutcomeRow("Tasks, Notion and Slack in one tap", "Straight from your notes, no copying.", OutcomeIcon.HUB, capability = Capability.CONNECTED_INTEGRATIONS)
            )
        )
        NotebookSpace.LEARNING -> OutcomeCopy(
            "Walk into every exam ready",
            listOf(
                OutcomeRow("An exam plan that fits your week", "Built from your lectures and your exam date.", OutcomeIcon.CALENDAR, feature = PaywallFeature.EXAM_PLAN),
                OutcomeRow("A cram sheet the night before", "One page, only what you recorded.", OutcomeIcon.DESCRIPTION, feature = PaywallFeature.CRAM_SHEET),
                OutcomeRow("Study packs in one tap", "Flashcards, a quiz and a summary together.", OutcomeIcon.LAYERS, feature = PaywallFeature.STUDY_PACK)
            )
        )
        NotebookSpace.PERSONAL -> OutcomeCopy(
            "Keep the people you love in the loop",
            listOf(
                OutcomeRow("Personal autopilot", "Reminders and plans from what you said.", OutcomeIcon.BOLT, feature = PaywallFeature.PERSONAL_AUTOPILOT),
                OutcomeRow("Share with every circle", "Family, friends and the team, each kept apart.", OutcomeIcon.GROUP, feature = PaywallFeature.CIRCLES_SHARING),
                OutcomeRow("A bigger cloud allowance", "More managed AI for your recordings.", OutcomeIcon.CLOUD, capability = Capability.MANAGED_CLOUD_AI)
            )
        )
        NotebookSpace.FAITH -> OutcomeCopy("Keep every sermon within reach", generalRows)
        null -> OutcomeCopy("Get more from every recording", generalRows)
    }

    /** The trial in days from the store's offer, or null when the offer has no trial. */
    fun trialDays(offer: PlanOffer): Int? = offer.trialDays?.takeIf { it > 0 }

    /** The line under a plan card: the trial when there is one, otherwise what the store charges. */
    fun planCardLine(offer: PlanOffer): String {
        trialDays(offer)?.let { return "${daysPhrase(it)} free, then ${offer.priceText} a ${offer.period}" }
        return if (offer.isYearly) "${offer.priceText} billed once a year" else "Billed every ${offer.period}"
    }

    /** The one button. Someone who already pays is never offered the same plan again; a pending purchase becomes a retry. */
    fun cta(owned: Entitlements, offer: PlanOffer?, busy: Boolean, pending: Boolean): PaywallCta = when {
        // A paying person picking a bigger plan (monthly to yearly, or lifetime) gets an upgrade button.
        owned.isPaid && offer?.isUpgradeFor(owned) != true -> PaywallCta("Manage subscription", PaywallCtaKind.MANAGE, enabled = true)
        busy -> PaywallCta("One moment…", PaywallCtaKind.UNAVAILABLE, enabled = false)
        pending -> PaywallCta("Check purchase status", PaywallCtaKind.RETRY, enabled = true)
        offer == null -> PaywallCta("Plans unavailable", PaywallCtaKind.UNAVAILABLE, enabled = false)
        owned.isPaid -> PaywallCta(upgradeLabel(offer), PaywallCtaKind.BUY, enabled = true)
        else -> PaywallCta(buyLabel(offer), PaywallCtaKind.BUY, enabled = true)
    }

    /** The button for someone who already pays and is moving up. */
    fun upgradeLabel(offer: PlanOffer): String = when {
        offer.isLifetime -> "Upgrade to Lifetime"
        offer.isYearly -> "Switch to yearly"
        else -> "Upgrade to ${offer.plan.label}"
    }

    /** Under the upgrade button: what happens to the plan they have now. */
    fun upgradeTermsLine(offer: PlanOffer): String =
        if (offer.isLifetime) "${offer.priceText} once, yours for good. Then cancel your subscription in Google Play so it isn't charged again. We'll show you where."
        else "${offer.priceText} a ${offer.period}. Google Play switches your plan now and credits the time you've already paid for."

    /** "Start my 14 free days" with a trial, otherwise what the plan is. Days come from the store's offer. */
    fun buyLabel(offer: PlanOffer): String {
        trialDays(offer)?.let { return "Start my ${freeDaysPhrase(it)}" }
        val pro = offer.plan == Plan.PRO
        return when {
            pro && offer.isLifetime -> "Get Pro for good"
            pro && offer.isYearly -> "Get Pro for the year"
            pro -> "Get Pro monthly"
            else -> "Get ${offer.plan.label}"
        }
    }

    /** The terms line under the button. Trial: the trial, the reminder and the charge. Otherwise the store's price and period. */
    fun termsLine(offer: PlanOffer): String {
        trialDays(offer)?.let { days ->
            return "Free for ${daysPhrase(days)}, then ${offer.priceText} a ${offer.period}. We remind you ${TrialTerms.REMIND_DAYS_BEFORE} days before it ends. Cancel any time in Google Play."
        }
        if (offer.isLifetime) return "One payment of ${offer.priceText}. Never renews. Cancel any time in Google Play."
        return "${offer.priceText} a ${offer.period}, renews until you cancel. Cancel any time in Google Play."
    }

    /**
     * The trial as three steps, so nobody is surprised by the charge: today, the reminder two days before the end,
     * and the day the year begins. Empty when the offer has no trial.
     */
    fun trialPath(offer: PlanOffer): List<Pair<String, String>> {
        val days = trialDays(offer) ?: return emptyList()
        return listOf(
            "Today" to "Everything in ${offer.plan.label} unlocks now. Nothing is charged today.",
            "Day ${remindDay(days)}" to "We remind you with a notification before the trial ends.",
            "Day $days" to "Your year begins. Google Play charges ${offer.priceText} unless you cancelled first."
        )
    }

    /** The trial path on one line, for the place next to the button. Null when the offer has no trial. */
    fun trialPathLine(offer: PlanOffer): String? {
        val days = trialDays(offer) ?: return null
        return "Today  ·  Day ${remindDay(days)}: we remind you  ·  Day $days: your year begins"
    }

    /** The day the reminder goes out: [TrialTerms.REMIND_DAYS_BEFORE] days before the trial ends. */
    fun remindDay(trialDays: Int): Int = (trialDays - TrialTerms.REMIND_DAYS_BEFORE).coerceAtLeast(1)

    /** The free things the exit sheet names, so nobody leaves thinking they lose their notes. */
    val freeOnExit: List<String> = listOf(
        "Recording, notes and search on this phone",
        "Ask across meetings, Speaker ID, Read-to-Me and Circles",
        "Your monthly cloud allowance on every plan"
    )

    /**
     * The exit sheet's one offer: the yearly trial when the store has one, otherwise one month of Pro. Null when the store
     * offers neither, in which case the sheet only says what stays free.
     */
    fun exitOffer(offers: List<PlanOffer>): ExitOffer? {
        offers.firstOrNull { it.plan == Plan.PRO && it.isYearly && trialDays(it) != null }?.let { return ExitOffer(ExitKind.TRIAL, it) }
        return offers.firstOrNull { it.plan == Plan.PRO && it.kind == OfferKind.MONTHLY }?.let { ExitOffer(ExitKind.MONTHLY, it) }
    }

    fun exitTitle(exit: ExitOffer): String = when (exit.kind) {
        ExitKind.TRIAL -> "Or try Pro for ${daysPhrase(trialDays(exit.offer) ?: TrialTerms.DAYS)}, free"
        ExitKind.MONTHLY -> "Or try one month first"
    }

    fun exitSub(exit: ExitOffer): String = when (exit.kind) {
        ExitKind.TRIAL -> "We remind you ${TrialTerms.REMIND_DAYS_BEFORE} days before it ends. Cancel before then and you pay nothing."
        ExitKind.MONTHLY -> "One month of Pro for ${exit.offer.priceText}. No yearly commitment."
    }

    fun exitButton(exit: ExitOffer): String = when (exit.kind) {
        ExitKind.TRIAL -> "Start my ${freeDaysPhrase(trialDays(exit.offer) ?: TrialTerms.DAYS)}"
        ExitKind.MONTHLY -> "Try one month, ${exit.offer.priceText}"
    }

    fun exitFine(exit: ExitOffer): String = when (exit.kind) {
        ExitKind.TRIAL -> "Then ${exit.offer.priceText} a ${exit.offer.period}. Cancel any time in Google Play."
        ExitKind.MONTHLY -> "Renews monthly until you cancel in Google Play."
    }

    /** What a Pro feature is, in the moment it is reached for. Copy is the paid thing only; nothing free is sold back. */
    fun featureCopy(feature: PaywallFeature): FeatureCopy = when (feature) {
        PaywallFeature.DEEP_SYNTHESIS -> FeatureCopy(
            "Deep synthesis across your meetings",
            "Patterns and promises that drift, found across every recording.",
            "Pro would read across these recordings:"
        )
        PaywallFeature.AUTOPILOT -> FeatureCopy(
            "Follow-ups written for you",
            "Drafted after each call. Sent only when you press send.",
            "After a recording, Pro would draft follow-ups from:"
        )
        PaywallFeature.INTEGRATIONS -> FeatureCopy(
            "Tasks, Notion and Slack in one tap",
            "Straight from your notes, no copying.",
            "Pro would send from your latest notes:"
        )
        PaywallFeature.EXAM_PLAN -> FeatureCopy(
            "An exam plan that fits your week",
            "Built from your lectures and your exam date.",
            "Pro would build the plan from:"
        )
        PaywallFeature.CRAM_SHEET -> FeatureCopy(
            "A cram sheet the night before",
            "One page, only what you recorded.",
            "Pro would make the sheet from:"
        )
        PaywallFeature.STUDY_PACK -> FeatureCopy(
            "Study packs in one tap",
            "Flashcards, a quiz and a summary together.",
            "Pro would make the pack from:"
        )
        PaywallFeature.PERSONAL_AUTOPILOT -> FeatureCopy(
            "Personal autopilot",
            "Reminders and plans from what you said.",
            "Pro would plan from what you said in:"
        )
        PaywallFeature.CIRCLES_SHARING -> FeatureCopy(
            "Share with every circle",
            "Family, friends and the team, each kept apart.",
            "Pro would share these with your circles:"
        )
        PaywallFeature.CHURCH -> FeatureCopy(
            "Church and organization workflows",
            "Services, leaders and care, in one place.",
            "Pro would arrange these for your team:"
        )
    }

    /** The Welcome page's line about the plan. Dates are the store's, formatted by the caller; null when there are none. */
    fun welcomeStatus(plan: Plan, offer: PlanOffer?, trialEndsText: String?, renewsText: String?): String = when {
        trialEndsText != null -> "Trial · ends $trialEndsText · Manage in Google Play"
        offer?.isLifetime == true -> "Lifetime · yours for good · Receipts are in Google Play"
        offer?.isYearly == true -> listOfNotNull("Yearly", renewsText?.let { "renews $it" }, "Manage in Google Play").joinToString(" · ")
        offer?.kind == OfferKind.MONTHLY -> listOfNotNull("Monthly", renewsText?.let { "renews $it" }, "Manage in Google Play").joinToString(" · ")
        else -> "${plan.label} · Manage in Google Play"
    }

    /** Three places to start after a purchase. The first names the recordings the person has, only when there are some. */
    fun welcomeStarts(recordings: Int): List<StartCard> = listOf(
        StartCard(
            if (recordings > 0) "Ask across your ${recordings} ${if (recordings == 1) "recording" else "recordings"}" else "Ask across your recordings",
            "Try: \"What did I promise this week?\"",
            OutcomeIcon.CHECK
        ),
        StartCard("Turn on follow-ups", "Drafted after each call, never sent alone", OutcomeIcon.BOLT),
        StartCard("Connect Tasks or Notion", "Takes about a minute", OutcomeIcon.HUB)
    )

    /**
     * The rows on the all-plans sheet, from the store's offers only: Pro, Pro with the person's own key, Church (each in
     * the chosen billing period) and Lifetime. A plan the store doesn't offer has no row, and nothing is invented.
     */
    fun morePlanRows(offers: List<PlanOffer>, yearly: Boolean): List<MorePlanRow> {
        val groups = listOf(
            Triple(OfferKind.YEARLY, OfferKind.MONTHLY, "MeetingMind Pro") to "Everything, with our cloud AI",
            Triple(OfferKind.BYOK_YEARLY, OfferKind.BYOK_MONTHLY, "Pro with your own key") to "You bring a Gemini key and pay Google for the AI",
            Triple(OfferKind.CHURCH_YEARLY, OfferKind.CHURCH_MONTHLY, "Church") to "For a church team: services, leaders, care"
        ).mapNotNull { (kinds, who) ->
            val kind = if (yearly) kinds.first else kinds.second
            offers.firstOrNull { it.kind == kind }?.let { MorePlanRow(it, kinds.third, who) }
        }
        val lifetime = offers.firstOrNull { it.kind == OfferKind.LIFETIME }?.let { MorePlanRow(it, "Lifetime", "Pay once, Pro for good") }
        return groups + listOfNotNull(lifetime)
    }

    /** Why there is nothing to buy. A build with billing off must never blame the person's connection. */
    fun plansUnavailableLine(configured: Boolean): String =
        if (configured) "We couldn't load the plans from Google Play. Please try again later. Your free app keeps working."
        else "Plans aren't available in this build. Your free app keeps working."

    /** "14 days" or "1 day". */
    fun daysPhrase(days: Int): String = if (days == 1) "1 day" else "$days days"

    /** "14 free days" or "1 free day", for the buttons that start a trial. */
    fun freeDaysPhrase(days: Int): String = if (days == 1) "1 free day" else "$days free days"

    /**
     * A yearly price spread over twelve months, written the way the store wrote the price ("$79.99" gives "$6.67",
     * "79,99 €" gives "6,67 €"). Null when the price can't be read, so nothing is ever guessed.
     */
    fun perMonth(yearlyPriceText: String): String? {
        val price = StorePrice.parse(yearlyPriceText) ?: return null
        if (price.value.signum() <= 0) return null
        return price.write(price.value.divide(BigDecimal(12), 6, RoundingMode.HALF_UP), yearlyPriceText)
    }

    /** The number in a store price ("$79.99" is 79.99, "1.234,56 €" is 1234.56), or null when there is none. */
    fun priceValue(priceText: String): BigDecimal? = StorePrice.parse(priceText)?.value

    /** What a year saves against twelve monthly payments, in whole percent; null when it saves nothing or can't be read. */
    fun yearlySavingPercent(yearlyPriceText: String, monthlyPriceText: String): Int? {
        val yearly = priceValue(yearlyPriceText) ?: return null
        val monthly = priceValue(monthlyPriceText) ?: return null
        val twelve = monthly * BigDecimal(12)
        if (twelve.signum() <= 0 || yearly >= twelve) return null
        val percent = (twelve - yearly).multiply(BigDecimal(100)).divide(twelve, 0, RoundingMode.DOWN).toInt()
        return percent.takeIf { it > 0 }
    }
}

/** The number inside a store's formatted price, and how the store wrote it, so a new amount can be written the same way. */
private class StorePrice(
    val range: IntRange,
    val value: BigDecimal,
    val decimals: Int,
    val decimalMark: Char?,
    val groupMark: Char?
) {
    fun write(amount: BigDecimal, original: String): String {
        val plain = amount.setScale(decimals, RoundingMode.HALF_UP).toPlainString()
        val whole = plain.substringBefore('.')
        val grouped = if (groupMark != null) whole.reversed().chunked(3).joinToString(groupMark.toString()).reversed() else whole
        val number = if (decimals > 0) grouped + (decimalMark ?: '.') + plain.substringAfter('.', "") else grouped
        return original.replaceRange(range, number)
    }

    companion object {
        private val number = Regex("""\d(?:[\d.,'   ]*\d)?""")

        fun parse(text: String): StorePrice? {
            val match = number.find(text) ?: return null
            val raw = match.value
            val lastSeparator = raw.indexOfLast { !it.isDigit() }
            val tail = if (lastSeparator >= 0) raw.length - lastSeparator - 1 else 0
            // A final "." or "," followed by one or two digits is the decimal mark; anything else groups thousands.
            val decimalMark = if (lastSeparator >= 0 && (raw[lastSeparator] == '.' || raw[lastSeparator] == ',') && tail in 1..2) raw[lastSeparator] else null
            val decimals = if (decimalMark != null) tail else 0
            val groupMark = raw.withIndex().firstOrNull { (i, ch) -> !ch.isDigit() && !(decimalMark != null && i == lastSeparator) }?.value
            val value = raw.filter { it.isDigit() }.toBigDecimalOrNull()?.movePointLeft(decimals) ?: return null
            return StorePrice(match.range, value, decimals, decimalMark, groupMark)
        }
    }
}
