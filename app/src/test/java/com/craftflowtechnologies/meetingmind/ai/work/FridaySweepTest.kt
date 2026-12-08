package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FridaySweepTest {
    private val london = ZoneId.of("Europe/London")
    private val newYork = ZoneId.of("America/New_York")

    private fun at(zone: ZoneId, y: Int, m: Int, d: Int, h: Int, min: Int = 0): Long =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    // ------------------------------------------------------------- schedule

    @Test fun `the sweep runs on the next Friday at 15 00 local time`() {
        // Wednesday 9 Dec 2026 10:00 in London: this Friday is 11 Dec.
        assertEquals(at(london, 2026, 12, 11, 15), FridaySchedule.nextRun(at(london, 2026, 12, 9, 10), london))
    }

    @Test fun `on Friday before 15 00 it is the same afternoon, and after it is next week`() {
        assertEquals(at(london, 2026, 12, 11, 15), FridaySchedule.nextRun(at(london, 2026, 12, 11, 14, 59), london))
        assertEquals(at(london, 2026, 12, 18, 15), FridaySchedule.nextRun(at(london, 2026, 12, 11, 15), london))
        assertEquals(at(london, 2026, 12, 18, 15), FridaySchedule.nextRun(at(london, 2026, 12, 11, 15, 30), london))
    }

    @Test fun `from the weekend the next Friday is the coming one`() {
        assertEquals(at(london, 2026, 12, 18, 15), FridaySchedule.nextRun(at(london, 2026, 12, 12, 9), london))
        assertEquals(at(london, 2026, 12, 11, 15), FridaySchedule.nextRun(at(london, 2026, 12, 6, 23), london))
    }

    @Test fun `the 15 00 is local time across a clock change`() {
        // Clocks go forward in New York on Sunday 14 March 2027; the Friday before is still standard time.
        val run = FridaySchedule.nextRun(at(newYork, 2027, 3, 10, 12), newYork)
        val local = Instant.ofEpochMilli(run).atZone(newYork)
        assertEquals(DayOfWeek.FRIDAY, local.dayOfWeek)
        assertEquals(15, local.hour)
        assertEquals(0, local.minute)
        val next = FridaySchedule.nextRun(run, newYork)
        assertEquals(15, Instant.ofEpochMilli(next).atZone(newYork).hour)
        assertEquals(7L * 24 * 60 * 60 * 1000 - 60 * 60 * 1000, next - run)
    }

    // ------------------------------------------------------------- finders

    @Test fun `the next working day skips the weekend`() {
        assertEquals(LocalDate.of(2026, 12, 14), FridaySweepRules.nextWorkday(LocalDate.of(2026, 12, 11)))
        assertEquals(LocalDate.of(2026, 12, 14), FridaySweepRules.nextWorkday(LocalDate.of(2026, 12, 12)))
        assertEquals(LocalDate.of(2026, 12, 11), FridaySweepRules.nextWorkday(LocalDate.of(2026, 12, 10)))
    }

    @Test fun `an overdue task moves to the next working day, and a task due today is left alone`() {
        val now = at(london, 2026, 12, 11, 15)
        val tasks = listOf(
            SweepTask("late", "Send the quote", dueAt = at(london, 2026, 12, 9, 9), doneAt = null),
            SweepTask("today", "Call Lee", dueAt = at(london, 2026, 12, 11, 9), doneAt = null),
            SweepTask("done", "Old", dueAt = at(london, 2026, 12, 1, 9), doneAt = at(london, 2026, 12, 2, 9))
        )
        val moved = FridaySweepRules.overdue(tasks, now, london)
        assertEquals(listOf("sweep-move-late"), moved.map { it.id })
        assertEquals(at(london, 2026, 12, 14, 0), moved.single().dueAt)
        assertTrue(moved.single().label.contains("Mon 14 Dec"))
    }

    @Test fun `overdue tasks that the settled finder closes are not also moved`() {
        val now = at(london, 2026, 12, 11, 15)
        val tasks = listOf(SweepTask("t", "Ship", dueAt = at(london, 2026, 12, 1, 9), doneAt = null, commitmentStatus = ItemStatus.COMPLETED))
        val closed = FridaySweepRules.settled(tasks)
        assertEquals(listOf("t"), closed.single().taskIds)
        assertTrue(FridaySweepRules.overdue(tasks, now, london, exclude = closed.flatMap { it.taskIds }.toSet()).isEmpty())
    }

    @Test fun `a task closes only when its commitment is settled and the task is still open`() {
        val tasks = listOf(
            SweepTask("settled", "A", dueAt = null, doneAt = null, commitmentStatus = ItemStatus.CANCELLED),
            SweepTask("open", "B", dueAt = null, doneAt = null, commitmentStatus = ItemStatus.OPEN),
            SweepTask("finished", "C", dueAt = null, doneAt = 1L, commitmentStatus = ItemStatus.COMPLETED),
            SweepTask("unlinked", "D", dueAt = null, doneAt = null)
        )
        assertEquals(listOf("sweep-close-settled"), FridaySweepRules.settled(tasks).map { it.id })
    }

    @Test fun `a question open for more than two weeks is dropped with the reason, and a fresh one is not`() {
        val now = at(london, 2026, 12, 11, 15)
        val day = 24L * 60 * 60 * 1000
        val items = listOf(
            SweepItem("old", ItemKind.QUESTION, ItemStatus.OPEN, "Who signs?", createdAt = now - 20 * day),
            SweepItem("fresh", ItemKind.QUESTION, ItemStatus.OPEN, "Which region?", createdAt = now - 3 * day),
            SweepItem("decision", ItemKind.DECISION, ItemStatus.ACTIVE, "Ship Friday", createdAt = now - 60 * day)
        )
        val stale = FridaySweepRules.staleQuestions(items, now)
        assertEquals(listOf("sweep-drop-old"), stale.map { it.id })
        val change = stale.single()
        assertEquals(ItemStatus.DROPPED, change.status)
        assertEquals("Open for 20 days with no answer", change.reason)
    }

    // ------------------------------------------------------------- prepare (real rows)

    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private val now = at(london, 2026, 12, 11, 15)
    private val day = 24L * 60 * 60 * 1000

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.notebookDao().upsert(NotebookEntity(id = "atlas", name = "Atlas", space = "WORK", colorHex = null, icon = null,
            createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT"))
        db.notebookDao().upsert(NotebookEntity(id = "plain", name = "Plain", space = "WORK", colorHex = null, icon = null,
            createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 1, kind = "NOTEBOOK"))
        db.noteDao().upsert(NoteEntity("n1", "Atlas standup", "MEETING", "atlas", now, now, null, false, false, "OPEN", null, "{}", null, ""))
        db.taskDao().upsert(task("late", "Send the quote", noteId = "n1", dueAt = now - 3 * day))
        db.taskDao().upsert(task("settled", "Book the room", noteId = "n1", dueAt = null))
        db.taskDao().upsert(task("fine", "Write the memo", noteId = "n1", dueAt = now + day))
        db.itemDao().insert(ItemEntity(id = "c1", kind = "COMMITMENT", status = "CANCELLED", text = "Book the room", taskId = "settled",
            projectId = "atlas", createdAt = now - day, updatedAt = now))
        db.itemDao().insert(ItemEntity(id = "q1", kind = "QUESTION", status = "OPEN", text = "Who signs?", projectId = "atlas",
            createdAt = now - 20 * day, updatedAt = now))
    }

    @After fun tearDown() = db.close()

    private fun task(id: String, title: String, noteId: String, dueAt: Long?) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE", doneAt = null,
        personId = null, noteId = noteId, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = now - 30 * day, updatedAt = now
    )

    @Test fun `prepare proposes the three kinds of quiet update for a project and nothing else`() = runBlocking {
        val set = FridaySweep.prepare(db, "atlas", now, london)!!
        val kinds = set.changes.map { it::class.simpleName ?: "" }.sorted()
        assertEquals(listOf("CloseTasks", "SetItemStatus", "UpdateTask"), kinds)
        assertEquals(setOf("sweep-close-settled", "sweep-move-late", "sweep-drop-q1"), set.changes.map { it.id }.toSet())
        assertTrue(set.changes.all { it.source.label == FridaySweepRules.SOURCE_LABEL })
        assertEquals("Friday sweep · Atlas", set.title)
    }

    @Test fun `prepare returns nothing for a project that is not a live project, or has nothing to say`() = runBlocking {
        assertNull(FridaySweep.prepare(db, "plain", now, london))
        assertNull(FridaySweep.prepare(db, "missing", now, london))
        db.taskDao().upsert(task("fine2", "Write it", noteId = "n1", dueAt = now + day))
        db.itemDao().insert(ItemEntity(id = "q2", kind = "QUESTION", status = "ANSWERED", text = "Done", projectId = "atlas",
            createdAt = now - 20 * day, updatedAt = now))
        db.taskDao().setDone("late", now - 1, now)
        db.taskDao().setDone("settled", now - 1, now)
        db.itemDao().update(db.itemDao().getById("q1")!!.copy(status = "ANSWERED"))
        assertNull(FridaySweep.prepare(db, "atlas", now, london))
    }
}
