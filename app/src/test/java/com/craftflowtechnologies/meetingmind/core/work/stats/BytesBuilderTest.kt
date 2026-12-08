package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BytesBuilderTest {
    private fun build(
        projects: List<ProjectStats> = emptyList(),
        tasks: List<StatTask> = emptyList(),
        items: List<StatItem> = emptyList(),
        busy: List<BusyInterval> = emptyList()
    ) = BytesBuilder.build(NOW, UTC_ZONE, projects, tasks, items, busy)

    @Test
    fun emptyInputGivesNoBytes() {
        assertTrue(build().isEmpty())
    }

    @Test
    fun ownCommitmentsDueWithinThreeDaysOrOverdue() {
        val items = listOf(
            item("soon", ItemKind.COMMITMENT, text = "Send the Q1 numbers", direction = Direction.MINE, dueAt = ms(day(12, 9))),
            item("theirs", ItemKind.COMMITMENT, direction = Direction.THEIRS, dueAt = ms(day(12, 9))),
            item("far", ItemKind.COMMITMENT, direction = Direction.MINE, dueAt = ms(day(12, 15))),
            item("late", ItemKind.COMMITMENT, text = "Reply to Sam", direction = Direction.MINE, dueAt = ms(day(12, 6)))
        )
        val promised = build(items = items).filter { it.kind == ByteKind.COMMITMENT }
        assertEquals(listOf("promise:late", "promise:soon"), promised.map { it.id })
        val soon = promised.first { it.id == "promise:soon" }
        assertEquals("YOU PROMISED", soon.label)
        assertEquals("You said you'd send the Q1 numbers.", soon.headline)
        assertEquals("It is due in 1 day.", soon.why)
        assertEquals(ByteAction.DRAFT_MESSAGE, soon.action)
        assertEquals("It is overdue.", promised.first { it.id == "promise:late" }.why)
    }

    @Test
    fun onlyHighRisksRaisedInTheLastThreeDays() {
        val items = listOf(
            item("high", ItemKind.RISK, text = "Auth endpoint is slow", severity = "HIGH", createdAt = ms(day(12, 7))),
            item("medium", ItemKind.RISK, severity = "MEDIUM", createdAt = ms(day(12, 7))),
            item("old", ItemKind.RISK, severity = "HIGH", createdAt = ms(day(11, 20)))
        )
        val risks = build(items = items).filter { it.kind == ByteKind.RISK }
        assertEquals(listOf("risk:high"), risks.map { it.id })
        assertEquals("NEEDS A FIX", risks[0].label)
        assertEquals("High risk, raised yesterday.", risks[0].why)
    }

    @Test
    fun driftingProjectsGetTidyWhenSettledItemsAreOpen() {
        val acme = stats(projectId = "acme", name = "Acme", scope = 23, done = 9, settled = 4)
        val atlas = stats(projectId = "atlas", name = "Atlas", scope = 23, done = 14)
        val bytes = build(projects = listOf(acme, atlas)).filter { it.kind == ByteKind.DRIFTING }
        assertEquals(1, bytes.size)
        val b = bytes[0]
        assertEquals("Acme", b.kicker)
        assertEquals("DRIFTING", b.label)
        assertEquals("4 tasks were settled in a meeting but are still open.", b.headline)
        assertEquals(listOf(ByteBar("Open", 14), ByteBar("Settled", 4), ByteBar("Done", 9)), b.bars)
        assertEquals(ByteAction.TIDY_PROJECT, b.action)
    }

    @Test
    fun newDecisionSaysWhatItReplaced() {
        val old = item("old", ItemKind.DECISION, text = "Keep v1 for 30 days", createdAt = ms(day(11, 1)))
        val new = item("new", ItemKind.DECISION, text = "Keep v1 for 90 days", createdAt = ms(day(12, 7)), supersedesId = "old")
        val stale = item("stale", ItemKind.DECISION, text = "Old call", createdAt = ms(day(11, 30)))
        val decisions = build(items = listOf(old, new, stale)).filter { it.kind == ByteKind.DECISION }
        assertEquals(listOf("decision:new"), decisions.map { it.id })
        assertEquals("NEW DECISION", decisions[0].label)
        assertEquals("It replaces: Keep v1 for 30 days", decisions[0].why)
    }

    @Test
    fun doneTaskThatUnblocksOthersIsSurfaced() {
        val tasks = listOf(
            task("api", doneAt = ms(day(12, 7))),
            task("ancient", doneAt = ms(day(11, 30)))
        )
        val items = listOf(
            item("w1", ItemKind.DEPENDENCY, taskId = "api"),
            item("w2", ItemKind.DEPENDENCY, taskId = "ancient")
        )
        val unblocked = build(tasks = tasks, items = items).filter { it.kind == ByteKind.UNBLOCKED }
        assertEquals(listOf("unblock:api"), unblocked.map { it.id })
        assertEquals("api is done, so 1 task can move.", unblocked[0].headline)
    }

    @Test
    fun tomorrowWithNoFreeHourGetsAFocusByte() {
        // Tomorrow is Wednesday 9 December. Busy 09:00 to 17:30 leaves a 30 minute gap before 18:00.
        val busy = listOf(BusyInterval(ms(day(12, 9), 9), ms(day(12, 9), 17) + 30 * 60_000L))
        val focus = build(busy = busy).filter { it.kind == ByteKind.FOCUS }
        assertEquals(1, focus.size)
        assertEquals("Tomorrow has no focus time.", focus[0].headline)
        assertEquals("The longest free stretch between 9:00 and 18:00 is 30 min.", focus[0].why)
        assertEquals("NO FOCUS TIME", focus[0].label)
    }

    @Test
    fun aDayWithAnHourFreeGetsNoFocusByte() {
        val busy = listOf(BusyInterval(ms(day(12, 9), 9), ms(day(12, 9), 16)))
        assertTrue(build(busy = busy).none { it.kind == ByteKind.FOCUS })
    }

    @Test
    fun capsAtEightAndOrdersByKind() {
        val items = (1..10).map { i -> item("d$i", ItemKind.DECISION, text = "Decision $i", createdAt = ms(day(12, 7)) + i) } +
            item("c1", ItemKind.COMMITMENT, direction = Direction.MINE, dueAt = ms(day(12, 9)))
        val bytes = build(items = items)
        assertEquals(8, bytes.size)
        assertEquals(ByteKind.COMMITMENT, bytes[0].kind)
        assertEquals(ByteKind.DECISION, bytes[1].kind)
    }

    @Test
    fun completedOrClosedItemsDoNotProduceBytes() {
        val items = listOf(
            item("r", ItemKind.RISK, status = ItemStatus.CLOSED, severity = "HIGH", createdAt = ms(day(12, 7)))
        )
        assertTrue(build(items = items).isEmpty())
    }
}
