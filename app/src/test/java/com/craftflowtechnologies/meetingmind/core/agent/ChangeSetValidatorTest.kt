package com.craftflowtechnologies.meetingmind.core.agent

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChangeSetValidatorTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var validator: ChangeSetValidator
    private val now = 1_800_000_000_000L
    private val source = ChangeSource(label = "From the call")

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        validator = ChangeSetValidator(db)
        db.notebookDao().upsert(NotebookEntity("acme", "Acme", "WORK", null, null, now, now, null, 0, kind = "PROJECT"))
        db.notebookDao().upsert(NotebookEntity("plain", "Plain notebook", "WORK", null, null, now, now, null, 0))
        db.taskDao().upsert(task("open"))
        db.taskDao().upsert(task("done", doneAt = now - 1))
        db.taskDao().upsert(task("gone", deletedAt = now - 1))
        db.itemDao().insert(ItemEntity(id = "q1", kind = ItemKind.QUESTION.name, status = ItemStatus.OPEN.name, text = "Who signs?", createdAt = now, updatedAt = now))
    }

    @After fun tearDown() = db.close()

    private fun task(id: String, doneAt: Long? = null, deletedAt: Long? = null) = TaskEntity(
        id = id, title = id, notes = "", kind = "TASK", dueAt = null, remindAt = null, repeat = "NONE", doneAt = doneAt,
        personId = null, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = now, updatedAt = now, deletedAt = deletedAt
    )

    private fun set(vararg changes: Change) = ChangeSet("s", "Tidy", changes.toList(), now)

    @Test fun keepsValidChangesAndDropsBadOnesWithReasons() = runBlocking {
        val good = Change.CloseTasks("ok", "Close open task", source, taskIds = listOf("open"), reason = "Done")
        val result = validator.validate(set(
            good,
            Change.CloseTasks("missingId", "Close ghost", source, taskIds = listOf("nope"), reason = ""),
            Change.CloseTasks("alreadyDone", "Close done task", source, taskIds = listOf("done"), reason = ""),
            Change.UpdateTask("deletedTask", "Move deleted", source, taskId = "gone", dueAt = now),
            Change.CreateTask("badProject", "Task in a missing project", source, title = "X", projectId = "nope"),
            Change.CreateTask("notAProject", "Task in a plain notebook", source, title = "Y", projectId = "plain"),
            Change.UpdateTask("noop", "Change nothing", source, taskId = "open"),
            Change.SetItemStatus("badItem", "Resolve ghost", source, itemId = "ghost", status = ItemStatus.ANSWERED, reason = ""),
            Change.SetItemStatus("badStatus", "Answer a question as a decision", source, itemId = "q1", status = ItemStatus.ACTIVE, reason = ""),
            Change.AppendToNote("noNote", "Add to a missing note", source, noteId = "nope", markdown = "text"),
        ))
        assertEquals(listOf("ok"), result.kept.changes.map { it.id })
        assertEquals(good, result.kept.changes.single())
        assertEquals(
            listOf("missingId", "alreadyDone", "deletedTask", "badProject", "notAProject", "noop", "badItem", "badStatus", "noNote"),
            result.dropped.map { it.change.id }
        )
        val reasons = result.dropped.associate { it.change.id to it.reason }
        assertTrue(reasons.getValue("missingId").contains("nope"))
        assertTrue(reasons.getValue("alreadyDone").contains("Already done"))
        assertTrue(reasons.getValue("badProject").contains("project"))
        assertTrue(reasons.getValue("noop").contains("Nothing would change"))
    }

    @Test fun dropsDuplicatesByIdAndByAction() = runBlocking {
        val first = Change.CloseTasks("a", "Close open", source, taskIds = listOf("open"), reason = "")
        val sameId = Change.CreateItem("a", "Other text", source, kind = ItemKind.RISK, text = "Risk", projectId = "acme")
        val sameAction = Change.CloseTasks("b", "Close open again", source, taskIds = listOf("open"), reason = "")
        val result = validator.validate(set(first, sameId, sameAction))
        assertEquals(listOf("a"), result.kept.changes.map { it.id })
        assertEquals(listOf("a", "b"), result.dropped.map { it.change.id })
        assertTrue(result.dropped.all { it.reason.contains("Repeats") })
    }

    @Test fun dropsChangesWithNoLabel() = runBlocking {
        val result = validator.validate(set(Change.AppendToNote("x", "  ", source, noteId = "nope", markdown = "a")))
        assertTrue(result.kept.changes.isEmpty())
        assertEquals(1, result.dropped.size)
    }
}
