package com.craftflowtechnologies.meetingmind.feature.work.changes

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.work.ChangeSetStore
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The review path: nothing is written until Apply, undo puts the set back in the queue, and a locked account sees nothing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChangeReviewControllerTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var store: ChangeSetStore
    private val now = 1_800_000_000_000L
    private val key = "meeting:m1"
    private val due = now + 5L * 24 * 60 * 60 * 1000

    @Before fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        db.notebookDao().upsert(NotebookEntity(id = "acme", name = "Acme", space = "WORK", colorHex = null, icon = null,
            createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT"))
        db.taskDao().upsert(TaskEntity(id = "t1", title = "Send the quote", notes = "", kind = "TASK", dueAt = null,
            remindAt = null, repeat = "NONE", doneAt = null, personId = null, noteId = null, blockId = null, meetingId = null,
            startMs = null, scripture = null, createdAt = now, updatedAt = now))
        store = ChangeSetStore(context)
        store.put(key, ChangeSet("set1", "Acme call", listOf(
            Change.UpdateTask("c1", "Move the quote to Friday", ChangeSource(label = "Acme call", meetingId = "m1", startMs = 4_000L), taskId = "t1", dueAt = due)
        ), now))
    }

    @After fun tearDown() = db.close()

    private fun controller() = ChangeReviewController(db, NoteRepository(context, db) { now }, store, key)

    @Test fun `the store round-trips a change set with its sources`() {
        val back = store.get(key)
        assertNotNull(back)
        assertEquals("Move the quote to Friday", back!!.changes.single().label)
        assertEquals(4_000L, back.changes.single().source.startMs)
        assertEquals("m1", back.changes.single().source.meetingId)
    }

    @Test fun `a locked account is shown nothing and the stored set is left alone`() = runBlocking {
        assertNull(controller().load(allowed = false))
        assertNotNull(store.get(key))
    }

    @Test fun `apply writes the ticked changes and takes the set out of the queue`() = runBlocking {
        val c = controller()
        assertEquals(1, c.load(allowed = true)!!.changes.size)
        assertEquals(1, c.apply(setOf("c1")))
        assertEquals(due, db.taskDao().getById("t1")!!.dueAt)
        assertNull(store.get(key))
        assertEquals(1, c.appliedCount.value)
    }

    @Test fun `undo puts the row back, and the set returns to the queue`() = runBlocking {
        val c = controller()
        c.load(allowed = true)
        c.apply(setOf("c1"))
        assertEquals(1, c.undo())
        assertNull(db.taskDao().getById("t1")!!.dueAt)
        assertNotNull(store.get(key))
        assertNull(c.appliedCount.value)
    }

    @Test fun `a change whose task has gone is dropped on load, and an empty set is cleared`() = runBlocking {
        db.taskDao().setDeleted("t1", now)
        assertNull(controller().load(allowed = true))
        assertNull(store.get(key))
    }
}
