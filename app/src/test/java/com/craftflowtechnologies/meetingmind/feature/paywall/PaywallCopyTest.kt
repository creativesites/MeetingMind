package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.EntitlementState
import com.craftflowtechnologies.meetingmind.core.billing.Entitlements
import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaywallCopyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = System.currentTimeMillis()
    private val yearly = PlanOffer("yearly", Plan.PRO, "\$79.99", OfferKind.YEARLY)
    private val yearlyTrial = yearly.copy(trialDays = 14)
    private val monthly = PlanOffer("monthly", Plan.PRO, "\$9.99", OfferKind.MONTHLY)
    private val ownedPro = Entitlements(Plan.PRO, EntitlementState.ACTIVE, now + 30 * day, willRenew = true, verifiedAtMs = now)

    @Test fun `the headline follows what the person asked for`() {
        assertEquals("Keep every meeting working for you", PaywallCopy.outcome(setOf(NotebookSpace.WORK)).headline)
        assertEquals("Walk into every exam ready", PaywallCopy.outcome(setOf(NotebookSpace.LEARNING)).headline)
        assertEquals("Keep the people you love in the loop", PaywallCopy.outcome(setOf(NotebookSpace.PERSONAL)).headline)
        assertEquals("Keep every sermon within reach", PaywallCopy.outcome(setOf(NotebookSpace.FAITH)).headline)
        // All four spaces (the onboarding default) keep the general line.
        assertEquals("Get more from every recording", PaywallCopy.outcome(NotebookSpace.entries.toSet()).headline)
        assertEquals("Get more from every recording", PaywallCopy.outcome(emptySet()).headline)
    }

    @Test fun `each space has three outcome rows, and each row sells one gated capability or one paid feature`() {
        listOf(NotebookSpace.WORK, NotebookSpace.LEARNING, NotebookSpace.PERSONAL, null).forEach { space ->
            val rows = PaywallCopy.outcome(space?.let { setOf(it) } ?: emptySet()).rows
            assertEquals("rows for $space", 3, rows.size)
            rows.forEach { row ->
                assertTrue("${row.title} sells exactly one thing", (row.capability == null) != (row.feature == null))
            }
        }
    }

    @Test fun `the outcome rows only claim paid things, never the free ones`() {
        val allRows = listOf(null, NotebookSpace.WORK, NotebookSpace.LEARNING, NotebookSpace.PERSONAL, NotebookSpace.FAITH)
            .flatMap { space -> PaywallCopy.outcome(space?.let { setOf(it) } ?: emptySet()).rows }
        val text = allRows.joinToString(" ") { "${it.title} ${it.sub}" }
        listOf("Ask across", "Speaker ID", "Read-to-Me", "Circles", "unlimited").forEach {
            assertFalse("the outcome rows must not claim $it", text.contains(it, ignoreCase = true))
        }
        assertEquals(
            setOf(Capability.DEEP_SYNTHESIS, Capability.AUTOMATION_RECIPES, Capability.CONNECTED_INTEGRATIONS, Capability.MANAGED_CLOUD_AI),
            allRows.mapNotNull { it.capability }.toSet()
        )
        assertEquals(
            setOf(PaywallFeature.EXAM_PLAN, PaywallFeature.CRAM_SHEET, PaywallFeature.STUDY_PACK, PaywallFeature.PERSONAL_AUTOPILOT, PaywallFeature.CIRCLES_SHARING),
            allRows.mapNotNull { it.feature }.toSet()
        )
    }

    @Test fun `no allowance number is hardcoded in the outcome rows`() {
        PaywallCopy.outcome(NotebookSpace.entries.toSet()).rows.forEach { row ->
            assertFalse("${row.title} hardcodes a number", row.sub.contains("\\d".toRegex()))
        }
    }

    @Test fun `the trial path has three steps and reminds two days before the end`() {
        val steps = PaywallCopy.trialPath(yearlyTrial)
        assertEquals(3, steps.size)
        assertEquals("Today", steps[0].first)
        assertEquals("Day 12", steps[1].first)
        assertEquals("Day 14", steps[2].first)
        assertTrue(steps[2].second.contains("\$79.99"))
        assertEquals("Today  ·  Day 12: we remind you  ·  Day 14: your year begins", PaywallCopy.trialPathLine(yearlyTrial))
    }

    @Test fun `no trial means no trial path`() {
        assertTrue(PaywallCopy.trialPath(yearly).isEmpty())
        assertNull(PaywallCopy.trialPathLine(yearly))
    }

    @Test fun `the plan card says the trial or the store's charge`() {
        assertEquals("14 days free, then \$79.99 a year", PaywallCopy.planCardLine(yearlyTrial))
        assertEquals("\$79.99 billed once a year", PaywallCopy.planCardLine(yearly))
        assertEquals("Billed every month", PaywallCopy.planCardLine(monthly))
    }

    @Test fun `the terms line states the trial, the reminder and the charge`() {
        assertEquals(
            "Free for 14 days, then \$79.99 a year. We remind you 2 days before it ends. Cancel any time in Google Play.",
            PaywallCopy.termsLine(yearlyTrial)
        )
        assertEquals("\$79.99 a year, renews until you cancel. Cancel any time in Google Play.", PaywallCopy.termsLine(yearly))
        assertEquals("\$9.99 a month, renews until you cancel. Cancel any time in Google Play.", PaywallCopy.termsLine(monthly))
    }

    @Test fun `the button names the trial, the year, or the month`() {
        assertEquals("Start my 14 free days", PaywallCopy.buyLabel(yearlyTrial))
        assertEquals("Get Pro for the year", PaywallCopy.buyLabel(yearly))
        assertEquals("Get Pro monthly", PaywallCopy.buyLabel(monthly))
        assertEquals("Get Pro for good", PaywallCopy.buyLabel(PlanOffer("lifetime", Plan.PRO, "\$149.99", OfferKind.LIFETIME)))
        assertEquals("Get MeetingMind BYOK", PaywallCopy.buyLabel(PlanOffer("byok", Plan.BYOK, "\$44.99", OfferKind.BYOK_YEARLY)))
    }

    @Test fun `an owned plan is managed, not sold again`() {
        val cta = PaywallCopy.cta(ownedPro, yearly, busy = false, pending = false)
        assertEquals(PaywallCtaKind.MANAGE, cta.kind)
        assertFalse(cta.label.startsWith("Start"))
        assertTrue(cta.enabled)
    }

    @Test fun `a pending purchase offers a retry instead of a dead button`() {
        val cta = PaywallCopy.cta(Entitlements(), yearly, busy = false, pending = true)
        assertEquals(PaywallCtaKind.RETRY, cta.kind)
        assertTrue(cta.enabled)
    }

    @Test fun `a free person can buy the selected plan`() {
        val cta = PaywallCopy.cta(Entitlements(), yearly, busy = false, pending = false)
        assertEquals(PaywallCtaKind.BUY, cta.kind)
        assertTrue(cta.enabled)
        assertEquals("Get Pro for the year", cta.label)
        assertEquals("Start my 14 free days", PaywallCopy.cta(Entitlements(), yearlyTrial, busy = false, pending = false).label)
        assertEquals(PaywallCtaKind.UNAVAILABLE, PaywallCopy.cta(Entitlements(), null, busy = false, pending = false).kind)
    }

    @Test fun `the yearly individual plan is preselected`() {
        val offers = listOf(
            PlanOffer("monthly", Plan.PRO, "\$9.99", OfferKind.MONTHLY),
            PlanOffer("yearly", Plan.PRO, "\$79.99", OfferKind.YEARLY),
            PlanOffer("lifetime", Plan.PRO, "\$149.99", OfferKind.LIFETIME)
        )
        assertEquals("yearly", defaultOffer(offers)?.id)
        assertEquals("monthly", defaultOffer(listOf(offers[0]))?.id)
    }

    @Test fun `a yearly price is spread over a month in the store format`() {
        assertEquals("\$6.67", PaywallCopy.perMonth("\$79.99"))
        assertEquals("6,67 €", PaywallCopy.perMonth("79,99 €"))
        assertEquals("€102,88", PaywallCopy.perMonth("€1.234,56"))
        assertEquals("¥817", PaywallCopy.perMonth("¥9,800"))
        assertNull(PaywallCopy.perMonth("Free"))
    }

    @Test fun `the saving only shows when a year really costs less than twelve months`() {
        assertEquals(33, PaywallCopy.yearlySavingPercent("\$79.99", "\$9.99"))
        assertNull("a year that costs more saves nothing", PaywallCopy.yearlySavingPercent("\$129.99", "\$9.99"))
        assertNull("a price that can't be read saves nothing", PaywallCopy.yearlySavingPercent("Free", "\$9.99"))
    }

    @Test fun `the exit offer is the trial when the store has one, otherwise one month`() {
        val trial = PaywallCopy.exitOffer(listOf(monthly, yearlyTrial))!!
        assertEquals(ExitKind.TRIAL, trial.kind)
        assertEquals(yearlyTrial, trial.offer)
        assertEquals("Or try Pro for 14 days, free", PaywallCopy.exitTitle(trial))
        assertEquals("Start my 14 free days", PaywallCopy.exitButton(trial))

        val month = PaywallCopy.exitOffer(listOf(monthly, yearly))!!
        assertEquals(ExitKind.MONTHLY, month.kind)
        assertEquals("Try one month, \$9.99", PaywallCopy.exitButton(month))

        assertNull(PaywallCopy.exitOffer(listOf(PlanOffer("byok", Plan.BYOK, "\$44.99", OfferKind.BYOK_YEARLY))))
    }

    @Test fun `the exit sheet names three things that stay free`() {
        assertEquals(3, PaywallCopy.freeOnExit.size)
        assertTrue(PaywallCopy.freeOnExit.any { it.contains("Ask across") })
    }

    @Test fun `every paid feature has its own honest feature moment`() {
        val copies = PaywallFeature.entries.map { PaywallCopy.featureCopy(it) }
        assertEquals(PaywallFeature.entries.size, copies.map { it.title }.toSet().size)
        copies.forEach { copy ->
            assertTrue(copy.title.isNotBlank() && copy.body.isNotBlank() && copy.previewHead.isNotBlank())
            assertFalse("${copy.title} must not promise a free feature", copy.title.contains("Ask across"))
        }
    }

    @Test fun `the welcome status names the trial end, the renewal or the one payment`() {
        assertEquals(
            "Trial · ends 10 December 2026 · Manage in Google Play",
            PaywallCopy.welcomeStatus(Plan.PRO, yearlyTrial, trialEndsText = "10 December 2026", renewsText = null)
        )
        assertEquals(
            "Yearly · renews 3 December 2027 · Manage in Google Play",
            PaywallCopy.welcomeStatus(Plan.PRO, yearly, trialEndsText = null, renewsText = "3 December 2027")
        )
        assertEquals(
            "Monthly · renews 3 January 2027 · Manage in Google Play",
            PaywallCopy.welcomeStatus(Plan.PRO, monthly, trialEndsText = null, renewsText = "3 January 2027")
        )
        assertEquals(
            "Lifetime · yours for good · Receipts are in Google Play",
            PaywallCopy.welcomeStatus(Plan.PRO, PlanOffer("lifetime", Plan.PRO, "\$149.99", OfferKind.LIFETIME), null, null)
        )
        assertEquals("MeetingMind Pro · Manage in Google Play", PaywallCopy.welcomeStatus(Plan.PRO, null, null, null))
    }

    @Test fun `the welcome starts name the recordings only when there are some`() {
        assertEquals("Ask across your 6 recordings", PaywallCopy.welcomeStarts(6).first().title)
        assertEquals("Ask across your 1 recording", PaywallCopy.welcomeStarts(1).first().title)
        assertEquals("Ask across your recordings", PaywallCopy.welcomeStarts(0).first().title)
        assertEquals(3, PaywallCopy.welcomeStarts(0).size)
    }

    @Test fun `the all-plans sheet lists only the store's offers, in the chosen period`() {
        val offers = listOf(
            yearly,
            monthly,
            PlanOffer("byok_yearly", Plan.BYOK, "\$44.99", OfferKind.BYOK_YEARLY),
            PlanOffer("church_monthly", Plan.CHURCH, "\$49.99", OfferKind.CHURCH_MONTHLY),
            PlanOffer("lifetime", Plan.PRO, "\$149.99", OfferKind.LIFETIME)
        )
        val yearlyRows = PaywallCopy.morePlanRows(offers, yearly = true)
        assertEquals(listOf("MeetingMind Pro", "Pro with your own key", "Lifetime"), yearlyRows.map { it.name })
        assertEquals("\$44.99", yearlyRows[1].offer.priceText)

        val monthlyRows = PaywallCopy.morePlanRows(offers, yearly = false)
        assertEquals(listOf("MeetingMind Pro", "Church", "Lifetime"), monthlyRows.map { it.name })
        assertEquals("\$49.99", monthlyRows[1].offer.priceText)
    }

    @Test fun `the all-plans sheet invents no plan the store does not offer`() {
        assertTrue(PaywallCopy.morePlanRows(emptyList(), yearly = true).isEmpty())
        assertTrue("no yearly offer, no yearly row", PaywallCopy.morePlanRows(listOf(monthly), yearly = true).isEmpty())
    }

    @Test fun `a build with billing off never blames the connection`() {
        val off = PaywallCopy.plansUnavailableLine(configured = false)
        assertFalse(off.contains("connection", ignoreCase = true))
        assertTrue(off.contains("build"))
        val failed = PaywallCopy.plansUnavailableLine(configured = true)
        assertFalse(failed.contains("connection", ignoreCase = true))
    }

    private val lifetime = PlanOffer("lifetime", Plan.PRO, "\$149.99", OfferKind.LIFETIME)

    @Test fun `a monthly payer can switch to yearly or lifetime, and never buy monthly again`() {
        val onMonthly = ownedPro.copy(ownedKind = OfferKind.MONTHLY)
        assertEquals(PaywallCtaKind.BUY, PaywallCopy.cta(onMonthly, yearly, busy = false, pending = false).kind)
        assertEquals("Switch to yearly", PaywallCopy.cta(onMonthly, yearly, busy = false, pending = false).label)
        assertEquals("Upgrade to Lifetime", PaywallCopy.cta(onMonthly, lifetime, busy = false, pending = false).label)
        assertEquals(PaywallCtaKind.MANAGE, PaywallCopy.cta(onMonthly, monthly, busy = false, pending = false).kind)
        assertEquals(yearly, upgradeOffer(listOf(monthly, yearly, lifetime), onMonthly))
    }

    @Test fun `a yearly payer can only move up to lifetime, and a lifetime owner is never sold anything`() {
        val onYearly = ownedPro.copy(ownedKind = OfferKind.YEARLY)
        assertEquals(PaywallCtaKind.MANAGE, PaywallCopy.cta(onYearly, yearly, busy = false, pending = false).kind)
        assertEquals(PaywallCtaKind.MANAGE, PaywallCopy.cta(onYearly, monthly, busy = false, pending = false).kind)
        assertEquals(PaywallCtaKind.BUY, PaywallCopy.cta(onYearly, lifetime, busy = false, pending = false).kind)
        assertEquals(lifetime, upgradeOffer(listOf(monthly, yearly, lifetime), onYearly))

        val onLifetime = Entitlements(Plan.PRO, EntitlementState.ACTIVE, null, willRenew = false, verifiedAtMs = now, ownedKind = OfferKind.LIFETIME)
        listOf(monthly, yearly, lifetime).forEach { assertEquals(PaywallCtaKind.MANAGE, PaywallCopy.cta(onLifetime, it, busy = false, pending = false).kind) }
        assertNull(upgradeOffer(listOf(monthly, yearly, lifetime), onLifetime))
    }

    @Test fun `when the store hasn't said which plan is owned, only lifetime is offered as a step up`() {
        assertEquals(PaywallCtaKind.MANAGE, PaywallCopy.cta(ownedPro, yearly, busy = false, pending = false).kind)
        assertEquals(PaywallCtaKind.BUY, PaywallCopy.cta(ownedPro, lifetime, busy = false, pending = false).kind)
    }

    @Test fun `the upgrade terms say what happens to the plan they have`() {
        assertTrue(PaywallCopy.upgradeTermsLine(lifetime).contains("cancel your subscription in Google Play"))
        assertTrue(PaywallCopy.upgradeTermsLine(yearly).contains("credits the time"))
    }

    @Test fun `coming back from the redeem page counts only when the plan really changed`() {
        val onMonthly = ownedPro.copy(ownedKind = OfferKind.MONTHLY)
        val lifetimeOwned = Entitlements(Plan.PRO, EntitlementState.ACTIVE, null, verifiedAtMs = now, ownedKind = OfferKind.LIFETIME)
        assertTrue(redemptionChanged(Entitlements(), onMonthly))          // free person redeemed a code
        assertTrue(redemptionChanged(onMonthly, lifetimeOwned))           // lifetime code over a subscription
        assertFalse(redemptionChanged(onMonthly, onMonthly))              // looked, came back, nothing new
        assertFalse(redemptionChanged(onMonthly, onMonthly.copy(ownedKind = null))) // store not sure which product
        assertFalse(redemptionChanged(Entitlements(), Entitlements()))    // still free
    }
}
