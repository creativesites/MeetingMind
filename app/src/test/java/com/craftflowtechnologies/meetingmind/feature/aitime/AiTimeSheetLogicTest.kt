package com.craftflowtechnologies.meetingmind.feature.aitime

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.AiTimePrefs
import com.craftflowtechnologies.meetingmind.core.usage.AiTimeStore
import com.craftflowtechnologies.meetingmind.core.usage.AiUsageKind
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.core.usage.LedgerEntry
import com.craftflowtechnologies.meetingmind.ui.theme.AiMeterColors
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.util.TimeZone

/** Text, colour and "Where it went" grouping for the sheets. Pure logic, no drawing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiTimeSheetLogicTest {
    private val now = Instant.parse("2026-12-03T10:00:00Z").toEpochMilli()
    private val refill = Instant.parse("2027-01-01T00:00:00Z").toEpochMilli()

    @Before fun pinZone() { TimeZone.setDefault(TimeZone.getTimeZone("UTC")) }

    private fun free(usedSeconds: Long, actions: Long = 0) = AiTime.from(
        UsageState(known = true, plan = "free", audioUsedSeconds = usedSeconds, audioLimitSeconds = 1800,
            actionsUsed = actions, actionsLimit = 30, periodEndMs = refill),
        closedTesting = false, nowMs = now
    )

    @Test fun headlinesFollowTheMood() {
        assertEquals("18 min of AI time left", headline(free(720)))
        assertEquals("Resting till 1 Jan", headline(free(1800)))
        assertEquals("No limit while testing", headline(AiTime.from(UsageState(), closedTesting = true, nowMs = now)))
        assertEquals("Checking your AI time", headline(AiTime.from(UsageState(), closedTesting = false, nowMs = now)))
    }

    @Test fun paidHeadlineIsInHours() {
        val pro = AiTime.from(
            UsageState(known = true, plan = "pro", audioUsedSeconds = 32_400, audioLimitSeconds = 108_000,
                actionsUsed = 0, actionsLimit = 400, periodEndMs = refill),
            closedTesting = false, nowMs = now
        )
        assertEquals(GlowMood.PRO, pro.mood)
        assertEquals("21h of AI time left", headline(pro))
    }

    @Test fun meterColourFollowsWhatIsLeft() {
        assertEquals(AiMeterColors.comfortable, meterColor(0.6f, paid = false))
        assertEquals(AiMeterColors.low, meterColor(0.3f, paid = false))
        assertEquals(AiMeterColors.nearlyOut, meterColor(0.1f, paid = false))
        assertEquals(AiMeterColors.pro, meterColor(0.1f, paid = true))
    }

    @Test fun whereItWentGroupsByNoteAndMarksOnPhoneFree() {
        val rows = listOf(
            LedgerEntry(now - 3_000, AiUsageKind.LISTENING, "acme", "Acme kickoff", seconds = 300),
            LedgerEntry(now - 2_000, AiUsageKind.LISTENING, "acme", "Acme kickoff", seconds = 181),
            LedgerEntry(now - 1_000, AiUsageKind.THINKING, null, "Asks and writing", actions = 2),
            LedgerEntry(now - 500, AiUsageKind.ON_PHONE, "reflect", "Morning reflection")
        )
        val spent = spentRows(rows)

        assertEquals(3, spent.size)
        // Newest first: the on-phone note, then the asks, then the meeting.
        assertEquals("Free", spent[0].cost)
        assertTrue(spent[0].onPhone)
        assertEquals("2 asks", spent[1].cost)
        val acme = spent.single { it.title == "Acme kickoff" }
        assertEquals("9 min", acme.cost)
        assertFalse(acme.onPhone)
    }

    @Test fun savedSwitchesRoundTripAndTheOutOfTimeNoteIsOncePerPeriod() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = AiTimeStore(context)
        assertEquals(AiTimePrefs(), store.prefs())

        store.save(AiTimePrefs(shortRecordingsOnPhone = false, askBeforeLongCloudJobs = true))
        assertEquals(false, store.prefs().shortRecordingsOnPhone)

        assertFalse(store.outOfTimeShownFor(refill))
        store.markOutOfTimeShown(refill)
        assertTrue(store.outOfTimeShownFor(refill))
        assertFalse(store.outOfTimeShownFor(refill + 31L * 86_400_000))
    }
}
