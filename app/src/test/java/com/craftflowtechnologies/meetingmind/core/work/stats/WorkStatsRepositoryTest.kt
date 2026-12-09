package com.craftflowtechnologies.meetingmind.core.work.stats

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

/** The repository against a real in-memory Room database, with the clock pinned to [NOW]. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WorkStatsRepositoryTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var repo: WorkStatsRepository

    @Before
    fun setup() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        repo = WorkStatsRepository(db, ZoneOffset.UTC) { NOW }
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun notebook(id: String, kind: String, props: String) = NotebookEntity(
        id = id, name = id.replaceFirstChar { it.uppercase() }, space = "WORK", colorHex = null, icon = null,
        createdAt = ms(day(11, 1)), updatedAt = ms(day(11, 1)), archivedAt = null, sortOrder = 0,
        kind = kind, propertiesJson = props
    )

    private fun taskRow(id: String, listId: String, personId: String?, doneAt: Long? = null, dueAt: Long? = null, deletedAt: Long? = null) =
        TaskEntity(
            id = id, title = id, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE",
            doneAt = doneAt, personId = personId, noteId = null, blockId = null, meetingId = null, startMs = null,
            scripture = null, createdAt = ms(day(11, 20)), updatedAt = ms(day(11, 20)), deletedAt = deletedAt,
            listId = listId
        )

    private fun itemRow(
        id: String, kind: String, status: String, text: String, projectId: String? = "atlas", ownerPersonId: String? = null,
        direction: String? = null, severity: String? = null, createdAt: Long = ms(day(12, 7)), dueAt: Long? = null
    ) = ItemEntity(
        id = id, kind = kind, status = status, text = text, projectId = projectId, ownerPersonId = ownerPersonId,
        direction = direction, severity = severity, createdAt = createdAt, updatedAt = createdAt, dueAt = dueAt
    )

    @Test
    fun readsProjectsTasksAndItemsIntoStats() = runBlocking {
        db.notebookDao().upsert(notebook("atlas", "PROJECT", "{\"status\":\"Active\"}"))
        db.notebookDao().upsert(notebook("secret", "PROJECT", "{\"confidential\":true,\"status\":\"Done\"}"))
        db.notebookDao().upsert(notebook("inbox", "TASK_LIST", "{}"))
        db.peopleDao().upsert(PersonEntity(id = "me", name = "Me", relationship = null, notes = "", createdAt = 0, updatedAt = 0, isSelf = true))
        db.peopleDao().upsert(PersonEntity(id = "priya", name = "Priya", relationship = null, notes = "", createdAt = 0, updatedAt = 0))

        db.taskDao().upsert(taskRow("t1", "atlas", "priya", doneAt = ms(day(12, 7))))
        db.taskDao().upsert(taskRow("t2", "atlas", "me", dueAt = ms(day(12, 4))))
        db.taskDao().upsert(taskRow("gone", "atlas", null, deletedAt = ms(day(12, 1))))
        db.taskDao().upsert(taskRow("elsewhere", "inbox", null))

        db.itemDao().insert(itemRow("d1", "DECISION", "ACTIVE", "Keep v1 for 90 days"))
        db.itemDao().insert(itemRow("r1", "RISK", "OPEN", "Auth is slow", severity = "HIGH"))
        db.itemDao().insert(itemRow("c1", "COMMITMENT", "OPEN", "Send numbers", ownerPersonId = null, direction = "MINE", dueAt = ms(day(12, 9))))

        val snapshot = repo.snapshot(NOW)
        assertEquals(setOf("atlas", "secret"), snapshot.projects.map { it.id }.toSet())
        assertTrue(snapshot.projects.first { it.id == "secret" }.confidential)
        assertEquals(mapOf("priya" to "Priya"), snapshot.personNames)
        assertEquals(3, snapshot.tasks.size)
        assertEquals("priya", snapshot.tasks.first { it.id == "t1" }.ownerId)
        assertEquals(null, snapshot.tasks.first { it.id == "t2" }.ownerId)

        val atlas = repo.projectStats(NOW).first { it.projectId == "atlas" }
        assertEquals(2, atlas.scope)
        assertEquals(1, atlas.done)
        assertEquals(50, atlas.percent)
        assertEquals(1, atlas.overdue)
        assertEquals(1, atlas.owners.first { it.name == YOU_LABEL }.late)

        assertEquals(listOf("atlas"), repo.skyline(NOW).map { it.projectId })
        assertEquals(1, repo.streak(NOW).length)
        assertEquals(1, repo.weekWrap(now = NOW).decisions.size)
        assertEquals(1, repo.weekWrap(now = NOW).done)

        val bytes = repo.bytes(emptyList(), NOW)
        assertTrue(bytes.any { it.kind == ByteKind.RISK })
        assertTrue(bytes.any { it.kind == ByteKind.COMMITMENT })
        assertTrue(snapshot.items.any { it.kind == ItemKind.DECISION })
    }
}
