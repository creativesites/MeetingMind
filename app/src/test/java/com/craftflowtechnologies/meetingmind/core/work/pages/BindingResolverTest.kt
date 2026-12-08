package com.craftflowtechnologies.meetingmind.core.work.pages

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset

/** Every binding against a real in-memory Room database, with the clock pinned to [NOW] (8 Dec 2026, UTC). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BindingResolverTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var resolver: BindingResolver

    @Before
    fun setup() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        resolver = BindingResolver(db, ZoneOffset.UTC) { NOW }
        db.notebookDao().upsert(notebook("atlas", "PROJECT", "{\"status\":\"Active\"}"))
        db.notebookDao().upsert(notebook("secret", "PROJECT", "{\"confidential\":true}"))
        db.peopleDao().upsert(PersonEntity(id = "me", name = "Me", relationship = null, notes = "", createdAt = 0, updatedAt = 0, isSelf = true))
        db.peopleDao().upsert(PersonEntity(id = "priya", name = "Priya", relationship = null, notes = "", createdAt = 0, updatedAt = 0))

        // Four tasks: one done, one overdue (owned by the app's user), one due this week (Priya), one open with no date.
        db.taskDao().upsert(task("t1", "atlas", "priya", doneAt = day(12, 7)))
        db.taskDao().upsert(task("t2", "atlas", null, dueAt = day(12, 4)))
        db.taskDao().upsert(task("t3", "atlas", "priya", dueAt = day(12, 10)))
        db.taskDao().upsert(task("t4", "atlas", null))
        db.taskDao().upsert(task("elsewhere", "secret", null))

        db.itemDao().insert(item("d1", "DECISION", "ACTIVE", "Keep v1 for 90 days", createdAt = day(12, 7)))
        db.itemDao().insert(item("d2", "DECISION", "ACTIVE", "Three pricing tiers", createdAt = day(12, 8), supersedesId = "d1"))
        db.itemDao().insert(item("r1", "RISK", "OPEN", "Auth is slow", severity = "HIGH", ownerPersonId = "priya", createdAt = day(12, 6)))
        db.itemDao().insert(item("q1", "QUESTION", "OPEN", "Legacy plan?", createdAt = day(11, 25)))
        db.itemDao().insert(item("dl1", "DEADLINE", "OPEN", "Cut-over", createdAt = day(12, 1), dueAt = day(12, 13)))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun healthComesFromTheSharedRules() = runBlocking {
        val health = resolver.resolve("atlas", Binding.PROJECT_HEALTH) as BoundData.Health
        // An open HIGH risk makes the project at risk, whatever the task count says.
        assertEquals(ProjectHealth.AT_RISK.label, health.label)
        assertEquals("1 high risk still open.", health.reason)
        assertEquals(25, health.percent)
        assertEquals(1, health.done)
        assertEquals(4, health.scope)
        // The next deadline is the nearest: task t3 (10 Dec), ahead of the cut-over (13 Dec).
        assertTrue(health.nextDeadline!!.startsWith("t3 · "))
    }

    @Test
    fun metricsCountTasksOverdueDecisionsAndMeetings() = runBlocking {
        val tiles = (resolver.resolve("atlas", Binding.METRICS) as BoundData.Tiles).tiles.associate { it.label to it.value }
        assertEquals(3, tiles["Open tasks"])
        assertEquals(1, tiles["Overdue"])
        assertEquals(2, tiles["Decisions this month"])
        assertEquals(0, tiles["Meetings"])
    }

    @Test
    fun seriesAreCountedFromTheRows() = runBlocking {
        val byOwner = resolver.resolve("atlas", Binding.TASKS_BY_OWNER) as BoundData.Series
        assertEquals(listOf("You", "Priya"), byOwner.labels)
        assertEquals(listOf(2, 1), byOwner.values)

        val byStatus = resolver.resolve("atlas", Binding.TASKS_BY_STATUS) as BoundData.Series
        assertEquals(listOf("Open", "Overdue", "Done"), byStatus.labels)
        assertEquals(listOf(2, 1, 1), byStatus.values)

        val done = resolver.resolve("atlas", Binding.TASKS_DONE_PER_WEEK) as BoundData.Series
        assertEquals(6, done.values.size)
        assertEquals(1, done.values.sum())
    }

    @Test
    fun taskFiltersNarrowTheRows() = runBlocking {
        val overdue = resolver.resolve("atlas", Binding.OPEN_TASKS, BindingFilter(window = PageWindow.OVERDUE)) as BoundData.Rows
        assertEquals(listOf("t2"), overdue.rows.map { it[0] })

        val mine = resolver.resolve("atlas", Binding.OPEN_TASKS, BindingFilter(ownerName = "You")) as BoundData.Rows
        assertEquals(setOf("t2", "t4"), mine.rows.map { it[0] }.toSet())

        val thisWeek = resolver.resolve("atlas", Binding.OPEN_TASKS, BindingFilter(window = PageWindow.DUE_THIS_WEEK)) as BoundData.Rows
        assertEquals(listOf("t3"), thisWeek.rows.map { it[0] })
    }

    @Test
    fun riskDecisionAndPeopleRowsAreReadFromItems() = runBlocking {
        val risks = resolver.resolve("atlas", Binding.OPEN_RISKS) as BoundData.Rows
        assertEquals(listOf("Risk", "Question"), risks.rows.map { it[0] })
        assertEquals("Auth is slow", risks.rows.first()[2])

        val decisions = resolver.resolve("atlas", Binding.DECISIONS) as BoundData.Rows
        assertEquals("Three pricing tiers", decisions.rows.first()[1])
        assertEquals("Keep v1 for 90 days", decisions.rows.first()[2])

        val people = resolver.resolve("atlas", Binding.PEOPLE_LOAD) as BoundData.Rows
        assertEquals(listOf(listOf("You", "2", "1"), listOf("Priya", "1", "0")), people.rows)

        val timeline = resolver.resolve("atlas", Binding.TIMELINE) as BoundData.Rows
        assertTrue(timeline.rows.any { it[1] == "Cut-over" })
    }

    @Test
    fun evidenceCitesTheProjectItemsAndTasksByIdentity() = runBlocking {
        val ids = resolver.evidence("atlas").map { it.citation }.toSet()
        assertTrue("project:atlas" in ids)
        assertTrue("task:t2" in ids)
        assertTrue("item:r1" in ids)
        assertTrue("person:priya" in ids)
        assertTrue("task:elsewhere" !in ids)
        assertTrue(resolver.evidence("secret").none { it.citation == "task:t2" })
    }

    @Test
    fun aMissingProjectResolvesToNothing() = runBlocking {
        assertEquals(BoundData.Empty, resolver.resolve("nope", Binding.METRICS))
        assertEquals(emptyList<EvidenceItem>(), resolver.evidence("nope"))
    }

    private fun notebook(id: String, kind: String, props: String) = NotebookEntity(
        id = id, name = id.replaceFirstChar { it.uppercase() }, space = "WORK", colorHex = null, icon = null,
        createdAt = day(11, 1), updatedAt = day(11, 1), archivedAt = null, sortOrder = 0,
        kind = kind, propertiesJson = props
    )

    private fun task(id: String, listId: String, personId: String?, doneAt: Long? = null, dueAt: Long? = null) = TaskEntity(
        id = id, title = id, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE",
        doneAt = doneAt, personId = personId, noteId = null, blockId = null, meetingId = null, startMs = null,
        scripture = null, createdAt = day(11, 20), updatedAt = day(11, 20), deletedAt = null, listId = listId
    )

    private fun item(
        id: String, kind: String, status: String, text: String, ownerPersonId: String? = null,
        severity: String? = null, createdAt: Long, dueAt: Long? = null, supersedesId: String? = null
    ) = ItemEntity(
        id = id, kind = kind, status = status, text = text, projectId = "atlas", ownerPersonId = ownerPersonId,
        severity = severity, createdAt = createdAt, updatedAt = createdAt, dueAt = dueAt, supersedesId = supersedesId
    )

    private fun day(month: Int, dayOfMonth: Int): Long =
        LocalDate.of(2026, month, dayOfMonth).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 9 * 3_600_000L

    private companion object {
        val NOW: Long = LocalDate.of(2026, 12, 8).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 12 * 3_600_000L
    }
}
