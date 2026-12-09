package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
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
import java.time.ZoneOffset

/**
 * A spoken journal page holds only the person's own words. v61 appended the recording's AI summary to the
 * page's text, and the journal (which reads its paragraphs from that text) showed the summary inside the page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalPageTextTest {

    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(ApplicationProvider.getApplicationContext(), db)
    }
    @After fun tearDown() = db.close()

    private fun para(text: String) = NoteBlock(NoteRepository.newId("block"), "", 0, NoteBlockType.PARAGRAPH, RichText.plain(text))

    private suspend fun recordingFor(noteId: String, summary: String?, status: String = "READY") = db.meetingDao().insertMeeting(
        MeetingEntity(
            id = NoteRepository.newId("meeting"), title = "Rec", createdAt = 0L, durationMs = 60_000L, source = "LOCAL_RECORDING",
            audioFilePath = null, status = status, participantCount = 1, language = "en", summaryText = summary, noteId = noteId
        )
    )

    private suspend fun text(id: String) = db.noteDao().getById(id)!!.plainText

    @Test
    fun `a journal page's text never takes in its recording's summary, other notes still do`() = runBlocking {
        val page = notes.createNote(RecordingType.JOURNAL, title = "Sunday", useTemplate = false)
        recordingFor(page.id, "The speaker reflected on a walk.")
        notes.saveBlocks(page.id, listOf(para("I walked by the river.")))
        assertFalse(text(page.id).contains("The speaker"))
        assertTrue(text(page.id).contains("I walked by the river."))

        val meeting = notes.createNote(RecordingType.GENERAL, title = "Standup", useTemplate = false)
        recordingFor(meeting.id, "The team agreed to ship on Friday.")
        notes.saveBlocks(meeting.id, listOf(para("Notes")))
        assertTrue(text(meeting.id).contains("ship on Friday"))
    }

    @Test
    fun `the repair takes a v61 summary back out of a journal page, once, and leaves other notes alone`() = runBlocking {
        val page = notes.createNote(RecordingType.JOURNAL, title = "Sunday", useTemplate = false)
        notes.saveBlocks(page.id, listOf(para("I walked by the river.")))
        val clean = text(page.id)
        db.noteDao().setPlainText(page.id, clean + "\nThe speaker reflected on a walk.")
        val updated = db.noteDao().getById(page.id)!!.updatedAt

        val meeting = notes.createNote(RecordingType.GENERAL, title = "Standup", useTemplate = false)
        db.noteDao().setPlainText(meeting.id, "Notes\nThe team agreed to ship on Friday.")

        assertEquals(1, notes.repairJournalPageText())
        assertEquals(clean, text(page.id))
        assertEquals("the page is not marked edited", updated, db.noteDao().getById(page.id)!!.updatedAt)
        assertEquals("Notes\nThe team agreed to ship on Friday.", text(meeting.id))
        assertEquals(0, notes.repairJournalPageText())
    }

    @Test
    fun `a spoken page is writing only while its recording is being processed`() = runBlocking {
        val page = notes.createNote(RecordingType.JOURNAL, title = "Sunday", useTemplate = false)
        val note = db.noteDao().getById(page.id)!!.toDomain()
        val processing = JournalEntries.from(note, JournalAudio("m", null, 60_000L, processing = true), ZoneOffset.UTC)
        assertTrue(processing.writing)
        // Finished with no words (or the page step failed): not "writing" for ever.
        val finished = JournalEntries.from(note, JournalAudio("m", null, 60_000L, processing = false), ZoneOffset.UTC)
        assertFalse(finished.writing)
        assertTrue(finished.paragraphs.isEmpty())
    }

    @Test
    fun `a journal recording stays on the phone when the journal is set to this phone only`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val shared = MeetMindDatabase.getInstance(context)
        val id = NoteRepository.newId("meeting")
        shared.meetingDao().insertMeeting(
            MeetingEntity(
                id = id, title = "Page", createdAt = 0L, durationMs = 60_000L, source = "LOCAL_RECORDING", audioFilePath = null,
                status = "SAVED", participantCount = 1, language = "en", summaryText = null, recordingType = RecordingType.JOURNAL.name
            )
        )
        try {
            JournalHelpersStore.write(context, JournalHelpers(phoneOnly = false))
            assertFalse(com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.mustStayOnDevice(context, meetingId = id))
            JournalHelpersStore.write(context, JournalHelpers(phoneOnly = true))
            assertTrue(com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.mustStayOnDevice(context, meetingId = id))
        } finally {
            JournalHelpersStore.write(context, JournalHelpers())
        }
    }

    @Test
    fun `the speak screen explains a refused or failed microphone`() {
        assertNull(speakMicNotice(refused = false, startFailed = false))
        assertTrue(speakMicNotice(refused = true, startFailed = false)!!.contains("Settings"))
        assertNotNull(speakMicNotice(refused = false, startFailed = true))
    }
}
