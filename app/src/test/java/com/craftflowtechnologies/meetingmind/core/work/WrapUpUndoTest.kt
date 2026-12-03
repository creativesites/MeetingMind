package com.craftflowtechnologies.meetingmind.core.work

import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Undo of a dropped signal (WrapUpSignals.undismiss) and of a dropped finding (WorkRepository.restoreFinding). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WrapUpUndoTest {
    private lateinit var f: PulseFixture
    private lateinit var work: WorkRepository
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun setup() {
        f = PulseFixture(); work = WorkRepository(f.db)
        WrapUpSignals.dismissed(context, "undo-m") // nothing dismissed yet in this test's meeting
    }
    @After fun tearDown() { f.db.close() }

    @Test fun undismissPutsADroppedSignalBackOut() {
        WrapUpSignals.dismiss(context, "undo-m", "sig_a")
        WrapUpSignals.dismiss(context, "undo-m", "sig_b")
        WrapUpSignals.undismiss(context, "undo-m", "sig_a")
        assertEquals(setOf("sig_b"), WrapUpSignals.dismissed(context, "undo-m"))
    }

    @Test fun undismissOfAnIdThatWasNeverDroppedChangesNothing() {
        WrapUpSignals.dismiss(context, "undo-m", "sig_a")
        WrapUpSignals.undismiss(context, "undo-m", "sig_zzz")
        assertEquals(setOf("sig_a"), WrapUpSignals.dismissed(context, "undo-m"))
    }

    @Test fun undismissLeavesOtherMeetingsAlone() {
        WrapUpSignals.dismiss(context, "undo-m", "sig_a")
        WrapUpSignals.dismiss(context, "other-m", "sig_a")
        WrapUpSignals.undismiss(context, "undo-m", "sig_a")
        assertTrue(WrapUpSignals.dismissed(context, "undo-m").isEmpty())
        assertEquals(setOf("sig_a"), WrapUpSignals.dismissed(context, "other-m"))
    }

    @Test fun restoreFindingBringsBackTheSameRowWithItsOwnerDueAndEvidence() = runBlocking {
        f.addMeeting("u", f.now, listOf("Ana will send the keys by Friday."))
        f.db.actionItemDao().insertActionItem(ActionItemEntity("act_u", "u", "Ana sends the keys", "spk_u", "Ana", "Friday", 0.9f, false, "[\"u_s0\"]"))
        val before = work.findings("u").single { it.id == "act_u" }

        work.dismiss(before)
        assertTrue(work.findings("u").none { it.id == "act_u" })

        work.restoreFinding(before)
        val after = work.findings("u").single { it.id == "act_u" }
        assertEquals(before.text, after.text)
        assertEquals(before.kind, after.kind)
        assertEquals(before.dueText, after.dueText)
        assertEquals(before.sourceSegmentIds, after.sourceSegmentIds)
        assertEquals(before.ownerSpeakerId, after.ownerSpeakerId)
    }
}
