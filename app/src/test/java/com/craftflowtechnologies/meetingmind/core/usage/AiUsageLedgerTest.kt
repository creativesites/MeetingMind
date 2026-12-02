package com.craftflowtechnologies.meetingmind.core.usage

import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** The ledger's attribution, pruning and persistence, with a fake file and a pinned clock. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiUsageLedgerTest {
    private val now = Instant.parse("2026-12-03T10:00:00Z").toEpochMilli()
    private val refill = Instant.parse("2027-01-01T00:00:00Z").toEpochMilli()
    private val file = FakeLedgerFile()

    @Before fun setUp() { AiUsageLedger.resetForTest() }

    @After fun tearDown() { AiUsageLedger.resetForTest() }

    private fun usage(audio: Long, actions: Long, periodEnd: Long = refill) = UsageState(
        known = true, plan = "pro",
        audioUsedSeconds = audio, audioLimitSeconds = 108_000,
        actionsUsed = actions, actionsLimit = 400,
        periodEndMs = periodEnd
    )

    @Test fun firstObservationSetsTheBaselineAndRecordsNothing() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(60, 2))

        assertTrue(AiUsageLedger.entries.value.isEmpty())
        assertTrue(file.text.orEmpty().contains("baseline"))
    }

    @Test fun increaseIsAttributedToTheCurrentJob() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(60, 2))
        AiUsageLedger.observe(usage(180, 5), ActiveAiJob("Acme kickoff", noteId = "n1"), nowMs = now + 1_000)

        val rows = AiUsageLedger.entries.value
        assertEquals(2, rows.size)
        val listening = rows.single { it.kind == AiUsageKind.LISTENING }
        assertEquals(120L, listening.seconds)
        assertEquals("n1", listening.noteId)
        assertEquals("Acme kickoff", listening.title)
        val thinking = rows.single { it.kind == AiUsageKind.THINKING }
        assertEquals(3L, thinking.actions)
        assertEquals("n1", thinking.noteId)
    }

    @Test fun withoutAJobTheIncreaseIsAsksAndWriting() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(0, 0))
        AiUsageLedger.observe(usage(0, 2), job = null, nowMs = now)

        val row = AiUsageLedger.entries.value.single()
        assertEquals(AiUsageKind.THINKING, row.kind)
        assertEquals(ASKS_AND_WRITING, row.title)
        assertEquals(null, row.noteId)
        assertEquals(2L, row.actions)
    }

    @Test fun aNewPeriodStartsAFreshBaselineWithoutAttribution() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(60, 2, periodEnd = refill))
        AiUsageLedger.observe(usage(500, 50, periodEnd = refill + 31L * 86_400_000), ActiveAiJob("Big job"), now)

        assertTrue(AiUsageLedger.entries.value.isEmpty())
    }

    @Test fun aFallInUsageIsNotRecorded() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(100, 5))
        AiUsageLedger.observe(usage(50, 3))

        assertTrue(AiUsageLedger.entries.value.isEmpty())
    }

    @Test fun unknownUsageIsIgnored() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(UsageState())

        assertTrue(AiUsageLedger.entries.value.isEmpty())
        assertTrue(!file.text.orEmpty().contains("baseline"))
    }

    @Test fun baselineSurvivesARestart() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(60, 2))
        AiUsageLedger.resetForTest()

        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.observe(usage(90, 2), ActiveAiJob("After restart", noteId = "n9"), nowMs = now)

        val row = AiUsageLedger.entries.value.single()
        assertEquals(30L, row.seconds)
        assertEquals("After restart", row.title)
    }

    @Test fun onPhoneWorkIsRecordedAsOnPhone() {
        AiUsageLedger.attach(file, now = { now })
        AiUsageLedger.recordOnPhone("n2", "Morning reflection", AiUsageKind.ON_PHONE)
        AiUsageLedger.recordOnPhone(null, "  ", AiUsageKind.ON_PHONE)

        val rows = AiUsageLedger.entries.value
        assertEquals(2, rows.size)
        assertEquals(AiUsageKind.ON_PHONE, rows[0].kind)
        assertEquals("n2", rows[0].noteId)
        assertEquals(ASKS_AND_WRITING, rows[1].title)
    }

    @Test fun keepsTheCurrentAndPreviousMonthOnly() {
        val oct = Instant.parse("2026-10-15T10:00:00Z").toEpochMilli()
        val nov = Instant.parse("2026-11-15T10:00:00Z").toEpochMilli()
        val dec = Instant.parse("2026-12-01T10:00:00Z").toEpochMilli()
        file.text = AiUsageLedgerCodec.encode(
            LedgerDocument(
                baseline = null,
                entries = listOf(
                    LedgerEntry(oct, AiUsageKind.LISTENING, "a", "Old", seconds = 60),
                    LedgerEntry(nov, AiUsageKind.LISTENING, "b", "Last month", seconds = 60),
                    LedgerEntry(dec, AiUsageKind.LISTENING, "c", "This month", seconds = 60)
                )
            )
        )

        AiUsageLedger.attach(file, now = { now })

        assertEquals(listOf("Last month", "This month"), AiUsageLedger.entries.value.map { it.title })
        assertTrue(!file.text.orEmpty().contains("Old"))
    }

    @Test fun aDamagedFileReadsAsAnEmptyLedger() {
        file.text = "{ not json"
        AiUsageLedger.attach(file, now = { now })

        assertTrue(AiUsageLedger.entries.value.isEmpty())
    }

    @Test fun codecRoundTripsEveryField() {
        val doc = LedgerDocument(
            baseline = UsageBaseline(refill, 120, 7),
            entries = listOf(LedgerEntry(now, AiUsageKind.THINKING, "n1", "Title \"quoted\"", seconds = 0, actions = 4))
        )
        assertEquals(doc, AiUsageLedgerCodec.decode(AiUsageLedgerCodec.encode(doc)))
    }

    private class FakeLedgerFile(var text: String? = null) : LedgerFile {
        override fun read(): String? = text
        override fun write(text: String) { this.text = text }
    }
}
