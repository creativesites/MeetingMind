package com.craftflowtechnologies.meetingmind.feature.assistant

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantSpace
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantTool
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolCall
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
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
class ZuriWorkToolsTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var zuri: ZuriWorkTools
    private val now = 1_800_000_000_000L
    private val twoDaysAgo = now - 2 * 86_400_000L
    private val acme = projectScope("acme")

    private fun projectScope(projectId: String) = AssistantScope(
        title = projectId,
        faith = false,
        kindLabel = "Project",
        projectId = projectId,
        space = AssistantSpace.WORK
    )

    private fun call(tool: AssistantTool, json: String) = ToolCall(tool, JSONObject(json))

    private fun project(id: String, name: String, propertiesJson: String) = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = propertiesJson
    )

    private fun task(
        id: String,
        title: String,
        listId: String,
        dueAt: Long? = null,
        personId: String? = null,
        doneAt: Long? = null
    ) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE", doneAt = doneAt,
        personId = personId, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = now, updatedAt = now, listId = listId, space = "WORK"
    )

    @Before fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        zuri = ZuriWorkTools(db, notes, clock = { now })
        db.notebookDao().upsert(project("acme", "Acme", "{\"status\":\"Active\"}"))
        db.notebookDao().upsert(project("secret", "Secret deal", "{\"confidential\":true}"))
        db.peopleDao().upsert(PersonEntity(id = "sam", name = "Sam", relationship = null, notes = "", createdAt = now, updatedAt = now))
        db.taskDao().upsert(task("t1", "Send quote", listId = "acme", dueAt = twoDaysAgo, personId = "sam"))
        db.taskDao().upsert(task("t2", "Book room", listId = "acme"))
        db.taskDao().upsert(task("t3", "Old thing", listId = "acme", doneAt = now - 5))
        db.taskDao().upsert(task("s1", "Confidential call", listId = "secret"))
        db.itemDao().insert(ItemEntity(id = "dec1", kind = "DECISION", status = "ACTIVE", text = "Launch Oct 14", createdAt = now, updatedAt = now, projectId = "acme"))
    }

    @After fun tearDown() = db.close()

    @Test fun listTasksFiltersByProjectPersonAndOverdue() = runBlocking {
        val overdue = zuri.read(call(AssistantTool.LIST_TASKS, "{\"project\":\"Acme\",\"overdue\":true}"), acme, cloud = false)!!
        assertTrue(overdue.text.contains("t1"))
        assertFalse(overdue.text.contains("t2"))

        val bySam = zuri.read(call(AssistantTool.LIST_TASKS, "{\"person\":\"Sam\"}"), acme, cloud = false)!!
        assertTrue(bySam.text.contains("t1"))
        assertFalse(bySam.text.contains("t2"))

        val done = zuri.read(call(AssistantTool.LIST_TASKS, "{\"status\":\"done\"}"), acme, cloud = false)!!
        assertTrue(done.text.contains("t3"))
        assertFalse(done.text.contains("t2"))
    }

    @Test fun cloudTurnsNeverSeeAConfidentialProject() = runBlocking {
        val secret = projectScope("secret")
        val onCloud = zuri.read(call(AssistantTool.READ_PROJECT, "{}"), secret, cloud = true)!!
        assertFalse(onCloud.ok)
        assertTrue(onCloud.text.contains("confidential"))

        val tasksOnCloud = zuri.read(call(AssistantTool.LIST_TASKS, "{\"project\":\"secret\"}"), secret, cloud = true)!!
        assertFalse(tasksOnCloud.text.contains("s1"))

        val onPhone = zuri.read(call(AssistantTool.READ_PROJECT, "{}"), secret, cloud = false)!!
        assertTrue(onPhone.ok)
        assertTrue(zuri.readProject("acme", cloud = true).ok)
    }

    @Test fun confidentialNoteIsReadableOnThePhoneOnly() = runBlocking {
        val noteId = notes.createNote(title = "Deal terms", notebookId = "secret", useTemplate = false).id
        assertFalse(zuri.readNote(noteId, cloud = true).ok)
        assertFalse(zuri.cloudMayReadNote(noteId, cloud = true))
        assertTrue(zuri.readNote(noteId, cloud = false).ok)
    }

    @Test fun createTaskInProjectIsLoggedAsZuriAndUndoes() = runBlocking {
        val write = zuri.write(call(AssistantTool.CREATE_TASK, "{\"title\":\"Send deck\",\"due\":\"2027-01-20\"}"), "act1", acme)!!
        assertTrue(write.result.ok)
        assertFalse(write.action.needsConfirmation)
        val created = db.taskDao().getOpen().single { it.title == "Send deck" }
        assertEquals("acme", created.listId)
        assertTrue(db.itemDao().eventsSince(0L).any { it.entityId == created.id && it.afterJson?.contains("ZURI") == true })

        write.undo!!.invoke()
        assertNotNull(db.taskDao().getById(created.id)?.deletedAt)
    }

    @Test fun inAProjectSetToWatchEveryChangeWaitsForATap() = runBlocking {
        db.notebookDao().upsert(project("quiet", "Quiet", "{\"zuri\":\"watch\"}"))
        val quiet = projectScope("quiet")
        val write = zuri.write(call(AssistantTool.CREATE_TASK, "{\"title\":\"Send deck\"}"), "actw", quiet)!!
        assertTrue(write.action.needsConfirmation)
        assertTrue(db.taskDao().getOpen().none { it.title == "Send deck" })

        assertTrue(write.confirm!!.invoke())
        assertEquals("quiet", db.taskDao().getOpen().single { it.title == "Send deck" }.listId)
    }

    @Test fun taskWithoutAProjectStaysOnTheAppsOwnPath() = runBlocking {
        val plain = AssistantScope(title = "Notes", faith = false, kindLabel = "Notes")
        assertNull(zuri.write(call(AssistantTool.CREATE_TASK, "{\"title\":\"Call Lee\"}"), "act2", plain))
    }

    @Test fun closeTasksWaitsForTheTap() = runBlocking {
        val proposal = zuri.write(call(AssistantTool.CLOSE_TASKS, "{\"task_ids\":[\"t2\"],\"reason\":\"booked\"}"), "act3", acme)!!
        assertTrue(proposal.action.needsConfirmation)
        assertNull(db.taskDao().getById("t2")!!.doneAt)

        assertTrue(proposal.confirm!!.invoke())
        assertNotNull(db.taskDao().getById("t2")!!.doneAt)

        proposal.undo!!.invoke()
        assertNull(db.taskDao().getById("t2")!!.doneAt)
    }

    @Test fun statusAndMergeProposalsDoNothingUntilConfirmed() = runBlocking {
        val status = zuri.write(
            call(AssistantTool.SET_ITEM_STATUS, "{\"item_id\":\"dec1\",\"status\":\"SUPERSEDED\",\"reason\":\"moved\"}"), "act4", acme
        )!!
        assertTrue(status.action.needsConfirmation)
        assertEquals("ACTIVE", db.itemDao().getById("dec1")!!.status)
        assertTrue(status.confirm!!.invoke())
        assertEquals("SUPERSEDED", db.itemDao().getById("dec1")!!.status)

        val merge = zuri.write(call(AssistantTool.MERGE_TASKS, "{\"keep_id\":\"t1\",\"merge_ids\":[\"t2\"]}"), "act5", acme)!!
        assertTrue(merge.action.needsConfirmation)
        assertNull(db.taskDao().getById("t2")!!.deletedAt)
        assertTrue(merge.confirm!!.invoke())
        assertNotNull(db.taskDao().getById("t2")!!.deletedAt)
    }

    @Test fun appendToNoteAppliesAtOnceAndUndoes() = runBlocking {
        val noteId = notes.createNote(title = "Call notes", useTemplate = false).id
        val before = notes.getDocument(noteId)?.blocks.orEmpty().size
        val write = zuri.write(call(AssistantTool.APPEND_TO_NOTE, "{\"note_id\":\"$noteId\",\"markdown\":\"A new line\"}"), "act6", acme)!!
        assertTrue(write.result.ok)
        assertNull(write.confirm)
        assertTrue(notes.getDocument(noteId)?.blocks.orEmpty().size > before)

        write.undo!!.invoke()
        assertEquals(before, notes.getDocument(noteId)?.blocks.orEmpty().size)
    }

    @Test fun updateTaskRejectsUnknownOwnersAndBadDates() = runBlocking {
        val owner = zuri.write(call(AssistantTool.UPDATE_TASK, "{\"task_id\":\"t2\",\"owner\":\"Nobody\"}"), "act7", acme)!!
        assertFalse(owner.result.ok)
        val date = zuri.write(call(AssistantTool.UPDATE_TASK, "{\"task_id\":\"t2\",\"due\":\"soon\"}"), "act8", acme)!!
        assertFalse(date.result.ok)

        val ok = zuri.write(call(AssistantTool.UPDATE_TASK, "{\"task_id\":\"t2\",\"due\":\"2027-01-20\"}"), "act9", acme)!!
        assertTrue(ok.result.ok)
        assertNotNull(db.taskDao().getById("t2")!!.dueAt)
        ok.undo!!.invoke()
        assertNull(db.taskDao().getById("t2")!!.dueAt)
    }

    @Test fun readProjectNamesTheProject() = runBlocking {
        val r = zuri.readProject("acme", cloud = true)
        assertTrue(r.ok)
        assertTrue(r.text.contains("name: Acme"))
    }
}
