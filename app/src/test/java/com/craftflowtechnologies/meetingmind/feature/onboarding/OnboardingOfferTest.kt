package com.craftflowtechnologies.meetingmind.feature.onboarding

import com.craftflowtechnologies.meetingmind.core.billing.OfferKind
import com.craftflowtechnologies.meetingmind.core.billing.Plan
import com.craftflowtechnologies.meetingmind.core.billing.PlanOffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnboardingOfferTest {
    private fun yearly(price: String = "\$99.99", trial: Int? = 14) =
        PlanOffer("yearly", Plan.PRO, price, OfferKind.YEARLY, trial)

    @Test fun `without the offer the steps of each route are unchanged`() {
        EntryRoute.entries.forEach { route -> assertEquals(stepsFor(route), stepsWithOffer(stepsFor(route), offerShown = false)) }
    }

    @Test fun `with the offer it is the last step, after the route's own last step`() {
        assertEquals(
            listOf(OnboardingStep.WELCOME, OnboardingStep.COMPANION, OnboardingStep.SPACES, OnboardingStep.SAMPLE, OnboardingStep.SETUP, OnboardingStep.READY, OnboardingStep.OFFER),
            stepsWithOffer(stepsFor(EntryRoute.SAMPLE), offerShown = true)
        )
        assertEquals(
            listOf(OnboardingStep.WELCOME, OnboardingStep.COMPANION, OnboardingStep.SETUP, OnboardingStep.OFFER),
            stepsWithOffer(stepsFor(EntryRoute.RECORD), offerShown = true)
        )
    }

    @Test fun `the offer is never part of a route's own steps`() {
        EntryRoute.entries.forEach { route -> assertNull(stepsFor(route).firstOrNull { it == OnboardingStep.OFFER }) }
    }

    @Test fun `the offer uses the yearly Pro offer and ignores the others`() {
        val offers = listOf(
            PlanOffer("monthly", Plan.PRO, "\$9.99", OfferKind.MONTHLY, null),
            PlanOffer("church", Plan.CHURCH, "\$149.99", OfferKind.CHURCH_YEARLY, null),
            yearly()
        )
        assertEquals("yearly", yearlyProOffer(offers)?.id)
        assertNull(yearlyProOffer(offers.filter { it.kind != OfferKind.YEARLY }))
    }

    @Test fun `no yearly offer means no screen`() {
        assertNull(OnboardingOffer.from(null))
    }

    @Test fun `a trial offer says its days, the price, and the day the reminder goes out`() {
        val offer = OnboardingOffer.from(yearly())!!
        assertEquals(14, offer.trialDays)
        assertEquals("\$99.99", offer.yearlyPrice)
        assertEquals("\$8.33", offer.perMonth)
        assertEquals(12, offer.reminderDay)
    }

    @Test fun `without a trial the monthly equivalent is shown and no days are promised`() {
        val offer = OnboardingOffer.from(yearly(trial = null))!!
        assertNull(offer.trialDays)
        assertEquals("\$8.33", offer.perMonth)
    }

    @Test fun `a price that can't be read is kept as the store wrote it, never guessed`() {
        val offer = OnboardingOffer.from(yearly(price = "Free", trial = 0))!!
        assertNull(offer.trialDays)
        assertNull(offer.perMonth)
        assertEquals("Free", offer.yearlyPrice)
    }
}
