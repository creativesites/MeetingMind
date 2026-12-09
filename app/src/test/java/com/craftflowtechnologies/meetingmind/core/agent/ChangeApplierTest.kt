package com.craftflowtechnologies.meetingmind.core.agent

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChangeApplierTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var applier: ChangeApplier
    private val now = 1_800_000_000_000L
    private val source = ChangeSource(label = "From the Acme call", meetingId = "m1", startMs = 4_000L)

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        applier = ChangeApplier(db, notes, clock = { now })
        db.notebookDao().upsert(project("acme", "Acme"))
        db.notebookDao().upsert(project("other", "Other"))
        db.peopleDao().upsert(com.craftflowtechnologies.meetingmind.core.database.PersonEntity(
            id = "sam", name = "Sam", relationship = null, notes = "", createdAt = now, updatedAt = now))
        db.taskDao().upsert(task("t1", "Send quote", dueAt = now + 1_000, personId = null))
        db.taskDao().upsert(task("t2", "Book room", doneAt = now - 5))
        db.taskDao().upsert(task("t3", "Call Lee"))
        db.taskDao().upsert(task("t4", "Send Acme the quote"))
        db.itemDao().insert(item("decOld", ItemKind.DECISION, ItemStatus.ACTIVE, "Launch Oct 14"))
        db.itemDao().insert(item("decNew", ItemKind.DECISION, ItemStatus.ACTIVE, "Launch Nov 2"))
        db.itemDao().insert(item("q1", ItemKind.QUESTION, ItemStatus.OPEN, "Who signs?"))
    }

    @After fun tearDown() = db.close()

    private fun project(id: String, name: String) = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT"
    )

    private fun task(id: String, title: String, dueAt: Long? = null, personId: String? = null, doneAt: Long? = null) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE", doneAt = doneAt,
        personId = personId, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = now, updatedAt = now
    )

    private fun item(id: String, kind: ItemKind, status: ItemStatus, text: String) = ItemEntity(
        id = id, kind = kind.name, status = status.name, text = text, createdAt = now, updatedAt = now
    )

    private fun set(vararg changes: Change) = ChangeSet("set1", "Tidy Acme", changes.toList(), now)

    private suspend fun eventsOf(entityId: String) = db.itemDao().eventsSince(0L).filter { it.entityId == entityId }

    @Test fun appliesEveryChangeKind() = runBlocking {
        val noteId = notes.createNote(title = "Call notes", useTemplate = false).id
        val applied = applier.apply(set(
            Change.CreateNote("c1", "Add a recap note", source, title = "Recap", markdown = "## Recap\n\nSigned off.", projectId = "acme"),
            Change.CreateTask("c2", "Add a task for Priya", source, title = "Send Acme the revised quote", dueAt = now + 86_400_000L,
                ownerName = "Priya", projectId = "acme"),
            Change.UpdateTask("c3", "Move the quote to Friday", source, taskId = "t1", dueAt = now + 5_000,
                ownerPersonId = "sam", title = "Send quote (revised)", projectId = "acme"),
            Change.CloseTasks("c4", "Close Book room", source, taskIds = listOf("t3"), reason = "Done on the call"),
            Change.MergeTasks("c5", "Merge the two quote tasks", source, keepId = "t1", mergeIds = listOf("t4")),
            Change.CreateItem("c6", "Add the vendor risk", source, kind = ItemKind.RISK, text = "Vendor may slip", projectId = "acme", severity = "HIGH"),
            Change.SetItemStatus("c7", "Mark Oct 14 superseded", source, itemId = "decOld", status = ItemStatus.SUPERSEDED,
                reason = "Moved to Nov 2", supersededById = "decNew"),
            Change.FileNote("c8", "File the call notes", source, noteId = noteId, projectId = "acme"),
            Change.AppendToNote("c9", "Add the action list", source, noteId = noteId, markdown = "- Send the contract"),
        ))
        assertEquals(9, applied.applied.size)
        assertTrue(applied.skipped.isEmpty())

        val created = db.noteDao().getAll().single { it.title == "Recap" }
        assertEquals("acme", created.notebookId)
        assertEquals("Priya", db.peopleDao().findByName("Priya")?.name)
        val t1 = db.taskDao().getById("t1")!!
        assertEquals("sam", t1.personId)
        assertEquals("acme", t1.listId)
        assertEquals("Send quote (revised)", t1.title)
        assertEquals(now + 5_000, t1.dueAt)
        assertNotNull(db.taskDao().getById("t3")!!.doneAt)
        assertNotNull(db.taskDao().getById("t4")!!.deletedAt)
        assertEquals(ItemStatus.SUPERSEDED.name, db.itemDao().getById("decOld")!!.status)
        assertEquals("decOld", db.itemDao().getById("decNew")!!.supersedesId)
        assertEquals("acme", db.noteDao().getById(noteId)!!.notebookId)
        assertTrue(db.noteDao().getById(noteId)!!.plainText.contains("Send the contract"))
        assertTrue(db.itemDao().allLive().any { it.text == "Vendor may slip" && it.severity == "HIGH" && it.status == ItemStatus.OPEN.name })

        // Every write is logged as by Zuri with its source.
        val events = db.itemDao().eventsSince(0L)
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it.afterJson?.contains("\"by\":\"ZURI\"") == true })
        assertTrue(events.any { it.entityType == "TASK" && it.afterJson!!.contains("From the Acme call") })
    }

    @Test fun undoAllRestoresEveryRow() = runBlocking {
        val noteId = notes.createNote(title = "Call notes", useTemplate = false).id
        val before = db.noteDao().getBlocks(noteId).size
        val originalPlainText = db.noteDao().getById(noteId)!!.plainText
        val originalNotebook = db.noteDao().getById(noteId)!!.notebookId
        val applied = applier.apply(set(
            Change.CreateNote("c1", "Add a recap", source, title = "Recap", markdown = "Recap body", projectId = "acme"),
            Change.CreateTask("c2", "Add a task", source, title = "New task", ownerName = "Priya", projectId = "acme"),
            Change.UpdateTask("c3", "Move quote", source, taskId = "t1", dueAt = now + 5_000, ownerPersonId = "sam", title = "Renamed", projectId = "acme"),
            Change.CloseTasks("c4", "Close Call Lee", source, taskIds = listOf("t3"), reason = "Done"),
            Change.MergeTasks("c5", "Merge", source, keepId = "t1", mergeIds = listOf("t4")),
            Change.CreateItem("c6", "Add risk", source, kind = ItemKind.RISK, text = "Risk", projectId = "acme"),
            Change.SetItemStatus("c7", "Supersede", source, itemId = "decOld", status = ItemStatus.SUPERSEDED, reason = "Moved", supersededById = "decNew"),
            Change.FileNote("c8", "File", source, noteId = noteId, projectId = "acme"),
            Change.AppendToNote("c9", "Append", source, noteId = noteId, markdown = "More"),
        ))
        assertEquals(9, applied.applied.size)

        val undone = applied.undoAll()
        assertTrue(undone > 0)
        assertTrue(applied.isUndone)
        assertEquals(0, applied.undoAll())

        val t1 = db.taskDao().getById("t1")!!
        assertNull(t1.personId)
        assertEquals(now + 1_000, t1.dueAt)
        assertEquals("Send quote", t1.title)
        assertNull(t1.listId)
        assertNull(db.taskDao().getById("t3")!!.doneAt)
        assertNull(db.taskDao().getById("t4")!!.deletedAt)
        assertNotNull(db.taskDao().getById("t2")!!.doneAt)
        assertEquals(ItemStatus.ACTIVE.name, db.itemDao().getById("decOld")!!.status)
        assertNull(db.itemDao().getById("decNew")!!.supersedesId)
        assertEquals(originalNotebook, db.noteDao().getById(noteId)!!.notebookId)
        assertEquals(before, db.noteDao().getBlocks(noteId).size)
        assertEquals(originalPlainText, db.noteDao().getById(noteId)!!.plainText)
        assertTrue(db.noteDao().getAll().filter { it.title == "Recap" }.all { it.deletedAt != null })
        assertTrue(db.taskDao().exportAll().filter { it.title == "New task" }.all { it.deletedAt != null })
        assertTrue(db.itemDao().allLive().none { it.text == "Risk" })
        assertTrue(db.peopleDao().getAll().filter { it.name == "Priya" }.all { it.deletedAt != null })
    }

    @Test fun skipsStaleChangesAndAppliesTheRest() = runBlocking {
        db.taskDao().setDeleted("t3", now)
        val result = applier.apply(set(
            Change.CloseTasks("c1", "Close Call Lee", source, taskIds = listOf("t3"), reason = "Done"),
            Change.UpdateTask("c2", "Move quote", source, taskId = "t1", dueAt = now + 9_000),
        ))
        assertEquals(listOf("c2"), result.applied.map { it.change.id })
        assertEquals(listOf("c1"), result.skipped.map { it.change.id })
        assertEquals(now + 9_000, db.taskDao().getById("t1")!!.dueAt)
    }

    @Test fun appliesOnlySelectedChanges() = runBlocking {
        val result = applier.apply(set(
            Change.CloseTasks("c1", "Close Call Lee", source, taskIds = listOf("t3"), reason = "Done"),
            Change.CloseTasks("c2", "Close Book room", source, taskIds = listOf("t2"), reason = "Done"),
        ), selectedIds = setOf("c1"))
        assertEquals(1, result.applied.size)
        assertNotNull(db.taskDao().getById("t3")!!.doneAt)
        assertEquals(now - 5, db.taskDao().getById("t2")!!.doneAt) // not selected, untouched
        assertFalse(result.skipped.any { it.change.id == "c1" })
    }
}
