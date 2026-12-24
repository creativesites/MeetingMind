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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "What Zuri did": read back from the events her writes log, per project, with what was undone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ZuriRecordTest {
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var applier: ChangeApplier
    private var now = 1_800_000_000_000L
    private val src = ChangeSource("the launch moves to 21 October")

    private fun project(id: String, name: String) = NotebookEntity(
        id = id, name = name, space = "WORK", colorHex = null, icon = null, createdAt = now, updatedAt = now,
        archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = "{}"
    )

    @Before fun setUp() = runBlocking {
        val context: Context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
        applier = ChangeApplier(db, notes, clock = { now })
        db.notebookDao().upsert(project("atlas", "Atlas"))
        db.notebookDao().upsert(project("acme", "Acme"))
        db.itemDao().insert(ItemEntity(id = "dec1", kind = "DECISION", status = "ACTIVE", text = "Launch on 14 October", createdAt = now, updatedAt = now, projectId = "atlas"))
        db.taskDao().upsert(
            TaskEntity(
                id = "t1", title = "Write the rollback script", notes = "", kind = "TASK", dueAt = null, remindAt = null, repeat = "NONE", doneAt = null,
                personId = null, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
                createdAt = now, updatedAt = now, listId = "atlas", space = "WORK"
            )
        )
    }

    @After fun tearDown() = db.close()

    private fun batch(id: String, vararg changes: Change) = ChangeSet(id, "Paste", changes.toList(), now)

    @Test fun theRecordSaysInPlainWordsWhatZuriDidAndWhereItCameFrom() = runBlocking {
        applier.apply(
            batch(
                "set1",
                Change.CreateNote("c1", "note", src, title = "Client call", markdown = "The launch moved.", projectId = "atlas"),
                Change.CreateTask("c2", "task", src, title = "Tell support about the freeze", projectId = "atlas"),
                Change.CreateItem("c3", "decision", src, kind = ItemKind.DECISION, text = "Launch on 21 October", projectId = "atlas"),
                Change.SetItemStatus("c4", "replaced", src, itemId = "dec1", status = ItemStatus.SUPERSEDED, reason = "moved"),
                Change.CloseTasks("c5", "done", src, taskIds = listOf("t1"), reason = "merged")
            )
        )
        val deeds = ZuriRecord.since(db, since = 0L, projectId = "atlas")
        val said = deeds.map { it.what }
        assertTrue(said.toString(), said.contains("Wrote the note \"Client call\""))
        assertTrue(said.contains("Added the task \"Tell support about the freeze\""))
        assertTrue(said.contains("Recorded a decision: \"Launch on 21 October\""))
        assertTrue(said.any { it.contains("\"Launch on 14 October\"") })
        assertTrue(said.contains("Marked \"Write the rollback script\" done"))
        assertTrue(deeds.all { it.source == "the launch moves to 21 October" && !it.undone })
        assertEquals("Zuri did ${deeds.size} things since you were last here", ZuriRecord.headline(deeds))
    }

    @Test fun theRecordIsPerProjectAndLeavesOutWhatThePersonDid() = runBlocking {
        applier.apply(batch("set1", Change.CreateTask("c1", "task", src, title = "Send Acme the quote", projectId = "acme")))
        // The person's own task: no event by Zuri.
        db.taskDao().upsert(
            TaskEntity(
                id = "mine", title = "My own task", notes = "", kind = "TASK", dueAt = null, remindAt = null, repeat = "NONE", doneAt = null,
                personId = null, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null,
                createdAt = now, updatedAt = now, listId = "atlas", space = "WORK"
            )
        )
        assertTrue(ZuriRecord.since(db, 0L, projectId = "atlas").isEmpty())
        assertEquals(listOf("Added the task \"Send Acme the quote\""), ZuriRecord.since(db, 0L, projectId = "acme").map { it.what })
        assertEquals(1, ZuriRecord.since(db, 0L).size)
        assertNull(ZuriRecord.headline(emptyList()))
    }

    @Test fun undoFromTheRecordPutsTheBatchBackAndTheRecordShowsIt() = runBlocking {
        val applied = applier.apply(
            batch(
                "set1",
                Change.CreateTask("c1", "task", src, title = "Tell support about the freeze", projectId = "atlas"),
                Change.CloseTasks("c2", "done", src, taskIds = listOf("t1"), reason = "merged")
            )
        )
        val before = ZuriRecord.since(db, 0L, projectId = "atlas")
        assertTrue(before.all { it.canUndo && it.batchId == applied.batchId })

        now += 1_000
        // Nothing in memory is used: a new applier, as after the app was closed and opened again.
        assertEquals(2, ZuriUndo.undo(db, notes, before.first().batchId))
        assertNull(db.taskDao().getById("t1")!!.doneAt)
        assertEquals(0, ZuriUndo.undo(db, notes, before.first().batchId))
        assertEquals(0, applied.undoAll())

        val after = ZuriRecord.since(db, 0L, projectId = "atlas")
        assertEquals(before.size, after.size)
        assertTrue(after.all { it.undone && !it.canUndo })
        assertNull(ZuriRecord.headline(after))
    }

    @Test fun somethingZuriNeverAppliedCannotBeUndone() = runBlocking {
        assertEquals(0, ZuriUndo.undo(db, notes, null))
        assertEquals(0, ZuriUndo.undo(db, notes, "nope"))
    }
}
