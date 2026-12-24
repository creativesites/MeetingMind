package com.craftflowtechnologies.meetingmind.ai.work

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What a meeting brought goes in at once, marked New, and the wrap-up neither doubles it nor loses the person's edits. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MeetingAddsTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private val now = 1_800_000_000_000L

    @Before fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(app, db) { now }
        db.notebookDao().upsert(NotebookEntity("atlas", "Atlas", "WORK", null, null, createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = "{}"))
        val note = notes.createNote(title = "Kickoff", notebookId = "atlas", useTemplate = false)
        db.meetingDao().insertMeeting(MeetingEntity(id = "m1", title = "Kickoff", createdAt = now, updatedAt = now, durationMs = 1000, source = "LOCAL_RECORDING", audioFilePath = null, status = "READY", participantCount = 2, language = "en", summaryText = null, recordingType = "MEETING", noteId = note.id))
        db.actionItemDao().insertActionItems(
            listOf(
                ActionItemEntity(id = "a1", meetingId = "m1", task = "Send the quote", assigneeName = "Mia Torres", isCompleted = false),
                ActionItemEntity(id = "a2", meetingId = "m1", task = "Book the room", assigneeName = null, isCompleted = false)
            )
        )
    }

    @After fun tearDown() = db.close()

    private suspend fun tasks() = db.workDao().tasksIn("atlas").map { it.title }.sorted()

    @Test fun aClearOwnerIsAddedAndAnUnclearOneWaits() = runBlocking {
        assertEquals(1, MeetingAdds(db, ChangeApplier(db, notes, { now }), { now }).add("m1"))
        assertEquals(listOf("Send the quote"), tasks())
        assertEquals("a second run adds nothing", 0, MeetingAdds(db, ChangeApplier(db, notes, { now }), { now }).add("m1"))
    }

    @Test fun confirmingTheWrapUpMakesNoDoublesAndTakesTheEditsAlong() = runBlocking {
        MeetingAdds(db, ChangeApplier(db, notes, { now }), { now }).add("m1")
        val work = WorkRepository(db)
        work.setText(work.findings("m1").first { it.id == "a1" }, "Send the final quote")
        work.confirm("m1")
        assertEquals(listOf("Book the room", "Send the final quote"), tasks())
        assertEquals(1, db.itemDao().everIn("atlas").count { it.deletedAt == null && it.sourceFindingId == "a1" })
        work.confirm("m1")
        assertEquals(2, tasks().size)
    }

    @Test fun aLockedProjectGetsNothingByItself() = runBlocking {
        db.notebookDao().upsert(db.notebookDao().getById("atlas")!!.copy(propertiesJson = "{\"confidential\":true}"))
        assertEquals(0, MeetingAdds(db, ChangeApplier(db, notes, { now }), { now }).add("m1"))
    }

    @Test fun aTaskTypedInOneLineKeepsItsProjectDayAndPriority() = runBlocking {
        val id = WorkRepository(db).quickAdd("Send the draft tomorrow 3pm !1", "atlas", now)!!
        val t = db.taskDao().getById(id)!!
        assertEquals("Send the draft", t.title)
        assertEquals("atlas", t.listId)
        assertEquals(1, t.priority)
        assertEquals(true, t.hasTime)
        WorkRepository(db).setDoing(id, true)
        assertEquals(true, db.taskDao().getById(id)!!.startedAt != null)
    }
}
