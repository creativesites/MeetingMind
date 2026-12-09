package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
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
import java.time.LocalDate
import java.time.ZoneId

/**
 * Tidy on a real in-memory Room database: the plan, the Free cut, the confidential rule (the model is
 * never asked), and apply / undo through [ChangeApplier].
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProjectTidierTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var applier: ChangeApplier
    private val zone = ZoneId.of("UTC")
    private val now = LocalDate.of(2026, 12, 8).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
    private val day = 86_400_000L

    /** Counts calls and returns [reply]. The reply is what the cloud model would send back. */
    private class FakeModels(var reply: String = "{\"changes\":[]}") : WorkModels {
        var calls = 0
        override suspend fun forPack(sensitive: Boolean): LanguageModel? {
            return object : LanguageModel {
                override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
                    calls++
                    return AiResult.Success(reply)
                }
            }
        }
    }

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        applier = ChangeApplier(db, notes, clock = { now })

        db.notebookDao().upsert(project("acme", "Acme"))
        db.notebookDao().upsert(project("secret", "Secret", propertiesJson = "{\"confidential\":true}"))

        db.taskDao().upsert(task("t1", "Send quote", "acme", createdAt = now - 5 * day))
        db.taskDao().upsert(task("t2", "Send  quote!", "acme", createdAt = now - 2 * day))
        db.taskDao().upsert(task("t3", "Rollback script", "acme", dueAt = now - 3 * day))
        db.taskDao().upsert(task("t4", "Book room", "acme"))
        db.taskDao().upsert(task("s1", "Send quote", "secret", createdAt = now - 5 * day))
        db.taskDao().upsert(task("s2", "Send quote", "secret", createdAt = now - 4 * day))

        db.itemDao().insert(item("c1", ItemKind.COMMITMENT, ItemStatus.COMPLETED, "Booked the room", "acme", taskId = "t4"))
        db.itemDao().insert(item("q1", ItemKind.QUESTION, ItemStatus.OPEN, "Who signs?", "acme", createdAt = now - 20 * day))
        db.itemDao().insert(item("q2", ItemKind.QUESTION, ItemStatus.OPEN, "Who pays?", "acme", createdAt = now - 16 * day))

        notes.createNote(title = "Acme auth load test", isPrivate = false, useTemplate = false)
        Unit
    }

    @After fun tearDown() = db.close()

    private fun project(id: String, name: String, propertiesJson: String = "{}") = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = propertiesJson
    )

    private fun task(id: String, title: String, listId: String, dueAt: Long? = null, createdAt: Long = now) = TaskEntity(
        id = id, title = title, notes = "", kind = "TASK", dueAt = dueAt, remindAt = null, repeat = "NONE", doneAt = null,
        personId = null, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
        createdAt = createdAt, updatedAt = createdAt, listId = listId
    )

    private fun item(id: String, kind: ItemKind, status: ItemStatus, text: String, projectId: String, taskId: String? = null, createdAt: Long = now) =
        ItemEntity(id = id, kind = kind.name, status = status.name, text = text, projectId = projectId, taskId = taskId,
            createdAt = createdAt, updatedAt = createdAt)

    private fun tidier(models: WorkModels?) = ProjectTidier(db, models, zone = zone, clock = { now })

    @Test fun freeUsersGetTheCountAndTwoExamplesAndNoModelCall() = runBlocking {
        val models = FakeModels()
        val plan = tidier(models).plan("acme", fullAccess = false)!!

        assertEquals(0, models.calls)
        assertFalse(plan.usedCloud)
        // Merge of the two quote tasks, a settled task to close, a date to move, two questions to chase, one note to file.
        assertEquals(6, plan.count)
        val free = plan.freeView()
        assertEquals(plan.count, free.count)
        assertEquals(2, free.examples.size)
        assertEquals(plan.set.changes.take(2), free.examples)
    }

    @Test fun fullAccessAddsCloudSuggestionsThatPassTheRules() = runBlocking {
        val models = FakeModels(
            "{\"changes\":[" +
                "{\"kind\":\"CLOSE_TASKS\",\"label\":\"Close Rollback script\",\"source\":{\"label\":\"Said in the call\"},\"taskIds\":[\"t3\"],\"reason\":\"Done\"}," +
                "{\"kind\":\"CLOSE_TASKS\",\"label\":\"Close a ghost\",\"source\":{\"label\":\"Guess\"},\"taskIds\":[\"nope\"],\"reason\":\"x\"}" +
                "]}"
        )
        val plan = tidier(models).plan("acme", fullAccess = true)!!

        assertEquals(1, models.calls)
        assertTrue(plan.usedCloud)
        assertTrue(plan.set.changes.any { it is Change.CloseTasks && it.taskIds == listOf("t3") })
        assertTrue(plan.dropped.any { it.change.label == "Close a ghost" })
    }

    @Test fun aConfidentialProjectNeverReachesTheModel() = runBlocking {
        val models = FakeModels("{\"changes\":[{\"kind\":\"CLOSE_TASKS\",\"label\":\"x\",\"source\":{\"label\":\"y\"},\"taskIds\":[\"s1\"]}]}")
        val plan = tidier(models).plan("secret", fullAccess = true)!!

        assertEquals(0, models.calls)
        assertFalse(plan.usedCloud)
        assertTrue(plan.confidential)
        // The deterministic checks still run on the phone.
        assertTrue(plan.set.changes.any { it is Change.MergeTasks })
    }

    @Test fun noModelMeansTheDeterministicPlanStill() = runBlocking {
        val plan = tidier(null).plan("acme", fullAccess = true)!!
        assertFalse(plan.usedCloud)
        assertTrue(plan.count > 0)
    }

    @Test fun aNoteAlreadyFiledElsewhereIsNeverSuggestedForFiling() = runBlocking {
        db.notebookDao().upsert(project("beta", "Beta"))
        val elsewhere = notes.createNote(title = "Acme notes kept in Beta", notebookId = "beta", isPrivate = false, useTemplate = false)
        val plan = tidier(null).plan("acme", fullAccess = false)!!
        val filed = plan.set.changes.filterIsInstance<Change.FileNote>().map { it.noteId }
        assertEquals(1, filed.size)
        assertFalse(elsewhere.id in filed)
    }

    @Test fun aMissingProjectHasNoPlan() = runBlocking {
        assertNull(tidier(null).plan("nope", fullAccess = true))
    }

    @Test fun applyingSomeChangesAndUndoingThemPutsEverythingBack() = runBlocking {
        val plan = tidier(null).plan("acme", fullAccess = false)!!
        val merge = plan.set.changes.filterIsInstance<Change.MergeTasks>().single()

        val applied = applier.apply(plan.set, setOf(merge.id))
        assertEquals(1, applied.applied.size)
        assertNotNull(db.taskDao().getById("t2")!!.deletedAt)
        // The change that was not ticked wrote nothing.
        assertEquals(now - 3 * day, db.taskDao().getById("t3")!!.dueAt)

        assertTrue(applied.undoAll() > 0)
        assertNull(db.taskDao().getById("t2")!!.deletedAt)
        assertTrue(applied.isUndone)
    }

    @Test fun applyingAChaseTaskAddsItToTheProject() = runBlocking {
        val plan = tidier(null).plan("acme", fullAccess = false)!!
        val chase = plan.set.changes.filterIsInstance<Change.CreateTask>().single { it.title.startsWith("Chase: ") && it.title.contains("Who signs") }

        applier.apply(plan.set, setOf(chase.id))

        val created = db.taskDao().exportAll().single { it.title == chase.title }
        assertEquals("acme", created.listId)
    }
}
