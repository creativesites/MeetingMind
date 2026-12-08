package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

/** The deterministic finders, on hand-made inputs. No Room, no model. */
class TidyFindersTest {
    private val zone: ZoneId = ZoneId.of("UTC")
    private val day = 86_400_000L
    private val today: Long = LocalDate.of(2026, 12, 8).atStartOfDay(zone).toInstant().toEpochMilli() + 10 * 3_600_000L
    private val project = TidyProject(id = "acme", name = "Acme", confidential = false)

    private fun input(
        tasks: List<TidyTask> = emptyList(),
        items: List<TidyItem> = emptyList(),
        notes: List<TidyNote> = emptyList(),
        project: TidyProject = this.project
    ) = TidyInput(now = today, zone = zone, project = project, tasks = tasks, items = items, unfiledNotes = notes)

    private fun task(
        id: String, title: String, doneAt: Long? = null, dueAt: Long? = null, createdAt: Long = today - 30 * day,
        projectId: String? = "acme", owner: String? = null
    ) = TidyTask(id, title, owner, dueAt, doneAt, createdAt, projectId)

    private fun item(
        id: String, kind: ItemKind, status: ItemStatus, text: String, taskId: String? = null,
        meetingId: String? = "m1", meetingTitle: String? = "Acme call", createdAt: Long = today - 20 * day
    ) = TidyItem(id, kind, status, text, "acme", meetingId, meetingTitle, taskId, createdAt)

    // ------------------------------------------------------------------ duplicates

    @Test fun duplicatesMatchOnNormalizedTitleAndKeepTheEarliest() {
        val changes = TidyFinders.duplicates(input(tasks = listOf(
            task("t1", "Send quote", createdAt = today - 5 * day),
            task("t2", "send  quote!", createdAt = today - 2 * day),
            task("t3", "Book room"),
        )))
        assertEquals(1, changes.size)
        val merge = changes.single() as Change.MergeTasks
        assertEquals("t1", merge.keepId)
        assertEquals(listOf("t2"), merge.mergeIds)
        assertTrue(merge.label.contains("Send quote"))
    }

    @Test fun duplicatesIgnoreDoneTasksAndOtherProjects() {
        val changes = TidyFinders.duplicates(input(tasks = listOf(
            task("t1", "Send quote", doneAt = today - 1),
            task("t2", "Send quote"),
            task("t3", "Send quote", projectId = "other"),
        )))
        assertTrue(changes.isEmpty())
    }

    @Test fun normalizeIgnoresCaseAndPunctuation() {
        assertEquals("send acme the quote", TidyFinders.normalize("  Send Acme, the quote! "))
    }

    // ------------------------------------------------------------------ settled in a meeting

    @Test fun settledCommitmentClosesItsOpenTaskWithTheMeetingAsSource() {
        val changes = TidyFinders.settledButOpen(input(
            tasks = listOf(task("t1", "Send the revised quote")),
            items = listOf(item("c1", ItemKind.COMMITMENT, ItemStatus.COMPLETED, "Sent the revised quote", taskId = "t1"))
        ))
        val close = changes.single() as Change.CloseTasks
        assertEquals(listOf("t1"), close.taskIds)
        assertEquals("c1", close.source.itemId)
        assertEquals("m1", close.source.meetingId)
        assertTrue(close.source.label.contains("Acme call"))
    }

    @Test fun openCommitmentsAndAlreadyDoneTasksAreNotSettled() {
        val changes = TidyFinders.settledButOpen(input(
            tasks = listOf(task("t1", "A", doneAt = today - 1), task("t2", "B")),
            items = listOf(
                item("c1", ItemKind.COMMITMENT, ItemStatus.OPEN, "still going", taskId = "t2"),
                item("c2", ItemKind.COMMITMENT, ItemStatus.COMPLETED, "done", taskId = "t1"),
            )
        ))
        assertTrue(changes.isEmpty())
    }

    // ------------------------------------------------------------------ overdue

    @Test fun overdueTasksMoveToTheNextWorkingDay() {
        // 8 Dec 2026 is a Tuesday, so the next working day is Wednesday 9 Dec.
        val changes = TidyFinders.overdue(input(tasks = listOf(
            task("t1", "Rollback script", dueAt = today - 3 * day),
            task("t2", "Future task", dueAt = today + day),
            task("t3", "Overdue but done", dueAt = today - day, doneAt = today - 1),
        )))
        val update = changes.single() as Change.UpdateTask
        assertEquals("t1", update.taskId)
        assertEquals(LocalDate.of(2026, 12, 9).atStartOfDay(zone).toInstant().toEpochMilli(), update.dueAt)
    }

    @Test fun nextWorkingDaySkipsTheWeekend() {
        // Friday 11 Dec: tomorrow is Saturday, so the next working day is Monday 14 Dec.
        val friday = LocalDate.of(2026, 12, 11).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        assertEquals(
            LocalDate.of(2026, 12, 14).atStartOfDay(zone).toInstant().toEpochMilli(),
            TidyFinders.nextWorkingDayStart(friday, zone)
        )
    }

    // ------------------------------------------------------------------ questions

    @Test fun questionsOpenFourteenDaysOrMoreGetAChaseTask() {
        val changes = TidyFinders.staleQuestions(input(items = listOf(
            item("q1", ItemKind.QUESTION, ItemStatus.OPEN, "What happens to the legacy plan?", createdAt = today - 15 * day),
            item("q2", ItemKind.QUESTION, ItemStatus.OPEN, "Fresh question", createdAt = today - 3 * day),
            item("q3", ItemKind.QUESTION, ItemStatus.ANSWERED, "Answered long ago", createdAt = today - 40 * day),
        )))
        val create = changes.single() as Change.CreateTask
        assertEquals("Chase: What happens to the legacy plan?", create.title)
        assertEquals("acme", create.projectId)
        assertEquals("q1", create.source.itemId)
        assertTrue(create.source.label.contains("15 days"))
    }

    @Test fun aChaseTaskIsNotProposedTwice() {
        val changes = TidyFinders.staleQuestions(input(
            tasks = listOf(task("t9", "Chase: Who signs?")),
            items = listOf(item("q1", ItemKind.QUESTION, ItemStatus.OPEN, "Who signs?", createdAt = today - 20 * day))
        ))
        assertTrue(changes.isEmpty())
    }

    // ------------------------------------------------------------------ unfiled notes

    @Test fun unfiledNotesThatNameTheProjectAreProposedForFiling() {
        val changes = TidyFinders.unfiledMentions(input(notes = listOf(
            TidyNote("n1", "Auth load test", "Acme auth endpoint at 840 ms"),
            TidyNote("n2", "Groceries", "milk and eggs"),
            TidyNote("n3", "", "notes from ACME on pricing"),
        )))
        assertEquals(listOf("n1", "n3"), changes.map { (it as Change.FileNote).noteId })
        val first = changes.first() as Change.FileNote
        assertEquals("acme", first.projectId)
        assertEquals("n1", first.source.noteId)
    }

    @Test fun shortProjectNamesDoNotMatchEverything() {
        val changes = TidyFinders.unfiledMentions(input(
            project = TidyProject("ab", "AB", false),
            notes = listOf(TidyNote("n1", "Anything", "about ab testing"))
        ))
        assertTrue(changes.isEmpty())
    }

    // ------------------------------------------------------------------ all, and the groups

    @Test fun allCombinesEveryFinder() {
        val changes = TidyFinders.all(input(
            tasks = listOf(task("t1", "Send quote"), task("t2", "Send quote"), task("t3", "Rollback", dueAt = today - 2 * day)),
            items = listOf(item("c1", ItemKind.COMMITMENT, ItemStatus.CANCELLED, "dropped", taskId = "t3")),
            notes = listOf(TidyNote("n1", "Acme notes", "text"))
        ))
        val groups = TidyGroup.group(changes).map { it.first }
        assertTrue(groups.containsAll(listOf(TidyGroup.CLOSE, TidyGroup.MERGE, TidyGroup.FILE)))
        assertEquals(changes.map { it.id }.distinct().size, changes.size)
    }

    @Test fun groupsKeepTheSheetOrder() {
        val close = Change.CloseTasks("a", "x", com.craftflowtechnologies.meetingmind.core.agent.ChangeSource("s"), listOf("t"), "r")
        val file = Change.FileNote("b", "y", com.craftflowtechnologies.meetingmind.core.agent.ChangeSource("s"), "n", "p")
        val grouped = TidyGroup.group(listOf(file, close))
        assertEquals(listOf(TidyGroup.CLOSE, TidyGroup.FILE), grouped.map { it.first })
    }

    // ------------------------------------------------------------------ policy and the Free cut

    @Test fun cloudIsNeverUsedForAConfidentialProject() {
        assertFalse(TidyPolicy.cloudAllowed(fullAccess = true, confidential = true))
        assertFalse(TidyPolicy.cloudAllowed(fullAccess = false, confidential = false))
        assertTrue(TidyPolicy.cloudAllowed(fullAccess = true, confidential = false))
    }

    @Test fun freeViewShowsTheCountAndTwoExamplesOnly() {
        val changes = TidyFinders.all(input(
            tasks = listOf(task("t1", "A"), task("t2", "A"), task("t3", "B"), task("t4", "B"), task("t5", "C"), task("t6", "C")),
        ))
        val plan = TidyPlan("acme", ChangeSet("s", "Tidy", changes, today), emptyList(), confidential = false, usedCloud = false)
        val free = plan.freeView()
        assertEquals(3, free.count)
        assertEquals(2, free.examples.size)
        assertEquals(changes.take(2), free.examples)
    }
}
