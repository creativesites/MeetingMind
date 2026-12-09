package com.craftflowtechnologies.meetingmind.ai.scheduler

import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MeetingAgendaDrafterTest {

    private val day = 86_400_000L
    private val now = 1_800_000_000_000L
    private val project = "atlas"

    private fun item(
        id: String,
        kind: String,
        status: String,
        text: String,
        daysOld: Int,
        projectId: String? = project,
        severity: String? = null,
        deleted: Boolean = false,
    ) = ItemEntity(
        id = id, kind = kind, status = status, text = text, projectId = projectId, severity = severity,
        createdAt = now - daysOld * day, updatedAt = now, deletedAt = if (deleted) now else null,
    )

    private fun task(id: String, title: String, dueDaysAgo: Int?, listId: String? = project, done: Boolean = false) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueDaysAgo?.let { now - it * day }, remindAt = null,
        repeat = "NONE", doneAt = if (done) now else null, personId = null, noteId = null, blockId = null,
        meetingId = null, startMs = null, scripture = null, createdAt = now, updatedAt = now, listId = listId,
    )

    private val items = listOf(
        item("q1", "QUESTION", "OPEN", "Legacy plan: decide", daysOld = 9),
        item("q2", "QUESTION", "OPEN", "Who owns the pricing page", daysOld = 30),
        item("q-answered", "QUESTION", "ANSWERED", "Already settled", daysOld = 60),
        item("r-med", "RISK", "OPEN", "Vendor may slip", daysOld = 20, severity = "MEDIUM"),
        item("r-high", "RISK", "OPEN", "Data migration", daysOld = 2, severity = "HIGH"),
        item("r-other", "RISK", "OPEN", "Someone else's risk", daysOld = 90, projectId = "acme", severity = "HIGH"),
        item("r-deleted", "RISK", "OPEN", "Deleted risk", daysOld = 90, severity = "HIGH", deleted = true),
    )

    private val tasks = listOf(
        task("t-late", "Send the revised plan", dueDaysAgo = 12),
        task("t-done", "Already done", dueDaysAgo = 40, done = true),
        task("t-future", "Not due yet", dueDaysAgo = -3),
        task("t-other", "Other project overdue", dueDaysAgo = 50, listId = "acme"),
    )

    @Test
    fun `the top three are ranked by age and severity`() {
        val agenda = MeetingAgendaDrafter.draft(project, items, tasks, now)

        assertEquals(
            listOf(
                "Risk: Vendor may slip (open 20 days)",
                "Risk: Data migration (open 2 days)",
                "Who owns the pricing page (open 30 days)",
            ),
            agenda.lines.map { it.text },
        )
    }

    @Test
    fun `overdue tasks and older questions follow when there is room`() {
        val agenda = MeetingAgendaDrafter.draft(project, items, tasks, now, limit = 5)

        assertEquals(
            listOf(
                "Risk: Vendor may slip (open 20 days)",
                "Risk: Data migration (open 2 days)",
                "Who owns the pricing page (open 30 days)",
                "Send the revised plan (overdue 12 days)",
                "Legacy plan: decide (open 9 days)",
            ),
            agenda.lines.map { it.text },
        )
        assertEquals(MeetingAgendaDrafter.Source.OVERDUE_TASK, agenda.lines[3].source)
    }

    @Test
    fun `answered, deleted, finished and other-project items never appear`() {
        val texts = MeetingAgendaDrafter.draft(project, items, tasks, now, limit = 20).lines.map { it.text }

        assertTrue(texts.none { it.contains("Already settled") || it.contains("Deleted risk") })
        assertTrue(texts.none { it.contains("Someone else's risk") || it.contains("Other project") })
        assertTrue(texts.none { it.contains("Already done") || it.contains("Not due yet") })
    }

    @Test
    fun `the same inputs always give the same agenda`() {
        val a = MeetingAgendaDrafter.draft(project, items, tasks, now).numbered()
        val b = MeetingAgendaDrafter.draft(project, items.reversed(), tasks.reversed(), now).numbered()
        assertEquals(a, b)
    }

    @Test
    fun `numbers the lines for the invite`() {
        val agenda = MeetingAgendaDrafter.draft(project, items, tasks, now)
        assertEquals(
            "1. Risk: Vendor may slip (open 20 days)\n2. Risk: Data migration (open 2 days)\n3. Who owns the pricing page (open 30 days)",
            agenda.numbered(),
        )
    }

    @Test
    fun `an empty project gives an empty agenda and a plain description`() {
        val agenda = MeetingAgendaDrafter.draft("nobody", items, tasks, now)

        assertTrue(agenda.isEmpty)
        assertEquals("Agenda from Atlas: nothing open to cover yet.", MeetingAgendaDrafter.description(agenda, "Atlas"))
    }
}
