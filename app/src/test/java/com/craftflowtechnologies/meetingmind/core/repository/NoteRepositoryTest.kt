package com.craftflowtechnologies.meetingmind.core.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.NoteLinkKind
import com.craftflowtechnologies.meetingmind.core.model.NoteStatus
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.InlineStyle
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NoteRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private lateinit var meetings: MeetingRepository
    private var now = 1_000L

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, database) { now }
        meetings = MeetingRepository(context, database)
    }

    @After
    fun tearDown() = database.close()

    private fun block(noteId: String, text: String, type: NoteBlockType = NoteBlockType.PARAGRAPH) =
        NoteBlock(id = NoteRepository.newId("block"), noteId = noteId, position = 0, type = type, content = RichText.plain(text))

    @Test
    fun `a new note starts with an empty paragraph in My Notes`() = runBlocking {
        val note = notes.createNote(title = "Ideas")
        val doc = notes.getDocument(note.id)!!

        assertEquals(MeetMindDatabase.DEFAULT_NOTEBOOK_ID, doc.note.notebookId)
        assertEquals(listOf(NoteBlockType.PARAGRAPH), doc.blocks.map { it.type })
    }

    @Test
    fun `saving blocks keeps their order, styling and searchable text`() = runBlocking {
        val note = notes.createNote(title = "Study")
        val styled = RichText.plain("Faith is the substance").applyStyle(InlineStyle.BOLD, 0, 5)
        val blocks = listOf(
            block(note.id, "Hebrews 11", NoteBlockType.HEADING_1),
            block(note.id, "").copy(content = styled),
            block(note.id, "Pray daily", NoteBlockType.CHECKLIST).copy(checked = true),
            block(note.id, "", NoteBlockType.DIVIDER)
        )
        now = 2_000L
        notes.saveBlocks(note.id, blocks)

        val doc = notes.getDocument(note.id)!!
        assertEquals(listOf(0, 1, 2, 3), doc.blocks.map { it.position })
        assertEquals(styled, doc.blocks[1].content)
        assertTrue(doc.blocks[2].checked)
        assertEquals("Hebrews 11\nFaith is the substance\nPray daily", doc.note.plainText)
        assertEquals(2_000L, doc.note.updatedAt)
        assertEquals(listOf(note.id), notes.searchNotes("substance").map { it.id })
    }

    @Test
    fun `removing a block from the list deletes it`() = runBlocking {
        val note = notes.createNote()
        val a = block(note.id, "keep")
        val b = block(note.id, "drop")
        notes.saveBlocks(note.id, listOf(a, b))
        notes.saveBlocks(note.id, listOf(a))

        assertEquals(listOf("keep"), notes.getDocument(note.id)!!.blocks.map { it.content.text })
    }

    @Test
    fun `tags are case insensitive and unused tags disappear`() = runBlocking {
        val one = notes.createNote()
        val two = notes.createNote()
        val grace = notes.addTag(one.id, "#Grace")!!
        assertEquals(grace.id, notes.addTag(two.id, "grace")!!.id)
        assertNull(notes.addTag(one.id, "  # "))

        notes.removeTag(one.id, grace.id)
        assertEquals(1, notes.observeTags().first().size)
        notes.removeTag(two.id, grace.id)
        assertTrue(notes.observeTags().first().isEmpty())
    }

    @Test
    fun `a new recording gets its own note, and its title follows the recording until renamed`() = runBlocking {
        val meeting = meetings.createInitialMeeting(title = "Recording 1", source = MeetingSource.LOCAL_RECORDING, recordingType = RecordingType.LECTURE)
        val noteId = database.meetingDao().getMeetingById(meeting.id)!!.noteId!!
        assertEquals(RecordingType.LECTURE, notes.getNote(noteId)!!.workflow)
        val blocks = notes.getDocument(noteId)!!.blocks
        assertEquals(NoteBlockType.RECORDING, blocks.first().type)
        // A lecture's own sections follow the recording, ready to fill in.
        assertTrue(blocks.any { it.sectionKey == "my_notes" })

        meetings.updateMeetingTitle(meeting.id, "Grace that holds")
        assertEquals("Grace that holds", notes.getNote(noteId)!!.title)

        notes.renameNote(noteId, "My sermon notes")
        meetings.updateMeetingTitle(meeting.id, "Something else")
        assertEquals("My sermon notes", notes.getNote(noteId)!!.title)
    }

    @Test
    fun `recording into an existing note appends a recording block`() = runBlocking {
        val note = notes.createNote(title = "Bible study")
        val meeting = meetings.createInitialMeeting(title = "Part 2", source = MeetingSource.LOCAL_RECORDING, noteId = note.id)

        val doc = notes.getDocument(note.id)!!
        assertEquals(listOf(NoteBlockType.PARAGRAPH, NoteBlockType.RECORDING), doc.blocks.map { it.type })
        assertEquals(meeting.id, doc.blocks.last().payload[NoteBlock.PAYLOAD_MEETING_ID])
        assertEquals("Bible study", notes.getNote(note.id)!!.title)
    }

    @Test
    fun `deleting a note keeps its recordings and reports them`() = runBlocking {
        val meeting = meetings.createInitialMeeting(title = "Keep my audio", source = MeetingSource.LOCAL_RECORDING)
        val noteId = database.meetingDao().getMeetingById(meeting.id)!!.noteId!!

        val detached = notes.deleteNote(noteId)

        assertEquals(listOf(meeting.id), detached)
        assertNull(notes.getNote(noteId))
        val kept = database.meetingDao().getMeetingById(meeting.id)!!
        assertNull(kept.noteId)
    }

    @Test
    fun `a note in the Trash leaves every list and comes back unchanged`() = runBlocking {
        val note = notes.createNote(title = "Plan")
        notes.saveBlocks(note.id, listOf(block(note.id, "Keep this")))
        notes.addTag(note.id, "work")
        now = 2_000L

        notes.moveToTrash(note.id)

        assertTrue(database.noteDao().getActiveOnce().none { it.id == note.id })
        assertTrue(notes.searchNotes("Keep").isEmpty())
        assertEquals(listOf(note.id), notes.observeTrashedNotes().first().map { it.id })
        assertEquals(2_000L, notes.getNote(note.id)!!.deletedAt)

        notes.restoreFromTrash(note.id)

        val back = notes.getDocument(note.id)!!
        assertNull(back.note.deletedAt)
        assertEquals(listOf("Keep this"), back.blocks.map { it.content.text })
        assertEquals(listOf("work"), back.tags.map { it.name })
        assertTrue(notes.observeTrashedNotes().first().isEmpty())
    }

    @Test
    fun `the Trash is purged after thirty days, not before`() = runBlocking {
        val old = notes.createNote(title = "Old")
        val recent = notes.createNote(title = "Recent")
        val day = 24L * 60 * 60 * 1000
        now = 1_000_000L
        notes.moveToTrash(old.id)
        now += 10 * day
        notes.moveToTrash(recent.id)
        now += 21 * day // old: 31 days in the Trash; recent: 21

        assertEquals(1, notes.purgeTrash())

        assertNull(notes.getNote(old.id))
        assertEquals(recent.id, notes.getNote(recent.id)!!.id)
        notes.emptyTrash()
        assertNull(notes.getNote(recent.id))
    }

    @Test
    fun `a notebook in the Trash keeps its notes and gathers them back on restore`() = runBlocking {
        val work = notes.createNotebook("Client X", NotebookSpace.WORK)
        val note = notes.createNote(notebookId = work.id, title = "Kickoff")
        notes.saveBlocks(note.id, listOf(block(note.id, "Agenda")))

        notes.trashNotebook(work.id)

        assertTrue(notes.observeNotebooks().first().none { it.id == work.id })
        assertEquals(listOf(work.id), notes.observeTrashedNotebooks().first().map { it.id })
        assertEquals(work.id, notes.getNote(note.id)!!.notebookId)
        assertTrue(database.noteDao().getActiveOnce().any { it.id == note.id })

        notes.restoreNotebook(work.id)
        assertTrue(notes.observeNotebooks().first().any { it.id == work.id })

        // My Notes can't go to the Trash.
        notes.trashNotebook(notes.ensureDefaultNotebook().id)
        assertTrue(notes.observeTrashedNotebooks().first().isEmpty())
    }

    @Test
    fun `deleting a notebook keeps its notes`() = runBlocking {
        val faith = notes.createNotebook("Faith", NotebookSpace.FAITH)
        val note = notes.createNote(notebookId = faith.id)

        notes.deleteNotebook(faith.id)

        val kept = notes.getNote(note.id)!!
        assertNull(kept.notebookId)
    }

    @Test
    fun `My Notes cannot be deleted and comes back if missing`() = runBlocking {
        val default = notes.ensureDefaultNotebook()
        notes.deleteNotebook(default.id)
        assertEquals(default.id, notes.getNotebook(default.id)!!.id)
    }

    @Test
    fun `each space gets one notebook, created on first use`() = runBlocking {
        val first = notes.ensureSpaceNotebook(NotebookSpace.FAITH)
        val second = notes.ensureSpaceNotebook(NotebookSpace.FAITH)
        assertEquals(first.id, second.id)
        assertEquals("Faith", first.name)
    }

    @Test
    fun `links and status record a prayer lifecycle`() = runBlocking {
        val request = notes.createNote(title = "Healing for Mum")
        val testimony = notes.createNote(title = "She recovered")

        now = 5_000L
        notes.setStatus(request.id, NoteStatus.ANSWERED)
        notes.link(testimony.id, request.id, NoteLinkKind.TESTIMONY_OF)

        val answered = notes.getNote(request.id)!!
        assertEquals(NoteStatus.ANSWERED, answered.status)
        assertEquals(5_000L, answered.answeredAt)
        assertEquals(NoteLinkKind.TESTIMONY_OF, notes.getLinks(request.id).single().kind)

        notes.deleteNote(testimony.id)
        assertTrue(notes.getLinks(request.id).isEmpty())
    }

    @Test
    fun `note link blocks produce backlinks`() = runBlocking {
        val target = notes.createNote(title = "Romans 8")
        val source = notes.createNote(title = "Sermon")
        notes.saveBlocks(
            source.id,
            listOf(
                NoteBlock(
                    id = "b1", noteId = source.id, position = 0, type = NoteBlockType.NOTE_LINK,
                    payload = mapOf(NoteBlock.PAYLOAD_NOTE_ID to target.id), source = BlockSource.USER
                )
            )
        )
        assertEquals(listOf(source.id), notes.observeBacklinks(target.id).first().map { it.id })
    }

    @Test
    fun `archived notes leave the library but stay retrievable`() = runBlocking {
        val note = notes.createNote(title = "Old")
        notes.archiveNote(note.id)
        assertFalse(notes.observeNotes().first().any { it.id == note.id })
        assertTrue(notes.observeArchivedNotes().first().any { it.id == note.id })
        notes.unarchiveNote(note.id)
        assertTrue(notes.observeNotes().first().any { it.id == note.id })
    }

    @Test
    fun `scripture collections keep their order`() = runBlocking {
        val c = notes.createScriptureCollection("Promises")
        notes.addToCollection(c.id, "ROM", 8, 28, null, null)
        notes.addToCollection(c.id, "JER", 29, 11, null, null)
        val items = notes.observeCollectionItems(c.id).first()
        assertEquals(listOf("ROM", "JER"), items.map { it.bookUsfm })
        assertEquals(listOf(0, 1), items.map { it.position })
    }

    @Test
    fun `a sermon note starts from its template, private sections marked, in the Faith notebook`() = runBlocking {
        val note = notes.createNote(workflow = RecordingType.SERMON, title = "Sunday")
        val doc = notes.getDocument(note.id)!!
        val headings = doc.blocks.filter { it.type == NoteBlockType.HEADING_2 }.map { it.content.text }
        assertEquals("Scripture", headings.first())
        assertTrue("My prayer" in headings)
        assertEquals("Faith", notes.getNotebook(doc.note.notebookId!!)!!.name)
        assertFalse(doc.note.isPrivate)
        assertTrue(notes.createNote(workflow = RecordingType.PRAYER).isPrivate)
    }

    @Test
    fun `a recorded sermon's note gets only the person's own sections`() = runBlocking {
        val meeting = meetings.createInitialMeeting(title = "Sermon", source = MeetingSource.LOCAL_RECORDING, recordingType = RecordingType.SERMON)
        val noteId = database.meetingDao().getMeetingById(meeting.id)!!.noteId!!
        val keys = notes.getDocument(noteId)!!.blocks.mapNotNull { it.sectionKey }.toSet()
        assertTrue("my_notes" in keys)
        assertFalse("key_points" in keys)
    }

    @Test
    fun `generated sections are replaced on a re-run but the person's edits are kept`() = runBlocking {
        val meeting = meetings.createInitialMeeting(title = "Sermon", source = MeetingSource.LOCAL_RECORDING, recordingType = RecordingType.SERMON)
        val noteId = database.meetingDao().getMeetingById(meeting.id)!!.noteId!!
        fun gen(text: String, key: String) = NoteBlock(NoteRepository.newId("block"), noteId, 0, NoteBlockType.PARAGRAPH, RichText.plain(text), source = BlockSource.AI, sectionKey = key)
        // The person wrote in their own section while recording (an untouched one is dropped once the AI writes; see EmptyTemplateSections).
        val start = notes.getDocument(noteId)!!.blocks
        val myBody = start.first { it.sectionKey == "my_notes" && it.type != NoteBlockType.HEADING_2 }
        notes.saveBlocks(noteId, start.map { if (it.id == myBody.id) it.copy(content = RichText.plain("what struck me"), isUserEdited = true) else it })

        notes.applyGeneratedSections(noteId, listOf(gen("first message", "key_message"), gen("first app", "application")), emptyList(), setOf("key_message", "application"))
        var blocks = notes.getDocument(noteId)!!.blocks
        assertEquals(NoteBlockType.RECORDING, blocks.first().type)
        assertEquals("first message", blocks[1].content.text)
        assertTrue(blocks.indexOfFirst { it.sectionKey == "my_notes" } > blocks.indexOfFirst { it.sectionKey == "application" })

        // The person edits the application; a re-run must not touch it.
        val app = blocks.first { it.content.text == "first app" }
        notes.saveBlocks(noteId, blocks.map { if (it.id == app.id) it.copy(content = RichText.plain("my own words"), isUserEdited = true) else it })
        notes.applyGeneratedSections(noteId, listOf(gen("second message", "key_message"), gen("second app", "application")), emptyList(), setOf("key_message", "application"))

        blocks = notes.getDocument(noteId)!!.blocks
        val texts = blocks.map { it.content.text }
        assertTrue("second message" in texts)
        assertFalse("first message" in texts)
        assertTrue("my own words" in texts)
        assertFalse("second app" in texts)
    }

    @Test
    fun `the sermon transcript is written once, at the end, and replaced on a re-run`() = runBlocking {
        val meeting = meetings.createInitialMeeting(title = "Sermon", source = MeetingSource.LOCAL_RECORDING, recordingType = RecordingType.SERMON)
        val noteId = database.meetingDao().getMeetingById(meeting.id)!!.noteId!!
        val key = com.craftflowtechnologies.meetingmind.ai.faith.SermonNoteBuilder.KEY_TRANSCRIPT
        fun gen(text: String, k: String, type: NoteBlockType = NoteBlockType.PARAGRAPH) = NoteBlock(NoteRepository.newId("block"), noteId, 0, type, RichText.plain(text), source = BlockSource.AI, sectionKey = k)
        suspend fun run(tag: String) = notes.applyGeneratedSections(
            noteId, listOf(gen("message $tag", "key_message"), gen("Transcript", key, NoteBlockType.HEADING_2), gen("words $tag", key, NoteBlockType.TRANSCRIPT_EXCERPT)),
            emptyList(), setOf("key_message", key), setOf(key)
        )
        run("1"); run("2")
        val blocks = notes.getDocument(noteId)!!.blocks
        assertEquals(1, blocks.count { it.sectionKey == key && it.type == NoteBlockType.HEADING_2 })
        assertEquals(listOf("words 2"), blocks.filter { it.type == NoteBlockType.TRANSCRIPT_EXCERPT }.map { it.content.text })
        assertEquals(key, blocks.last().sectionKey)
        assertTrue(blocks.indexOfFirst { it.sectionKey == "my_notes" } < blocks.indexOfFirst { it.sectionKey == key })
    }

    @Test
    fun `a prayer request goes from open to answered to testimony`() = runBlocking {
        val request = notes.createNote(workflow = com.craftflowtechnologies.meetingmind.core.model.RecordingType.PRAYER_REQUEST, title = "Mum's surgery")
        assertTrue(request.isPrivate)
        val blocks = notes.getDocument(request.id)!!.blocks
        val body = blocks.first { it.sectionKey == "request" && it.type != NoteBlockType.HEADING_2 }
        notes.saveBlocks(request.id, blocks.map { if (it.id == body.id) it.copy(content = RichText.plain("That the operation goes well")) else it })

        now = 5_000L
        notes.addPrayerUpdate(request.id, "Surgery booked for Friday")
        val update = notes.getDocument(request.id)!!.blocks.last { it.sectionKey == "updates" }
        assertTrue(update.content.text.endsWith("— Surgery booked for Friday"))

        now = 9_000L
        notes.markAnswered(request.id)
        val answered = notes.getNote(request.id)!!
        assertEquals(com.craftflowtechnologies.meetingmind.core.model.NoteStatus.ANSWERED, answered.status)
        assertEquals(9_000L, answered.answeredAt)

        val testimony = notes.startTestimony(request.id)
        assertEquals(com.craftflowtechnologies.meetingmind.core.model.RecordingType.TESTIMONY, testimony.workflow)
        val prayedFor = notes.getDocument(testimony.id)!!.blocks.first { it.sectionKey == "prayed_for" && it.type != NoteBlockType.HEADING_2 }
        assertEquals("That the operation goes well", prayedFor.content.text)
        assertEquals(NoteLinkKind.TESTIMONY_OF, notes.getLinks(request.id).single { it.fromNoteId == testimony.id }.kind)

        notes.reopenRequest(request.id)
        assertEquals(com.craftflowtechnologies.meetingmind.core.model.NoteStatus.OPEN, notes.getNote(request.id)!!.status)
        assertEquals(null, notes.getNote(request.id)!!.answeredAt)
    }

    @Test
    fun `a prayer update fills the empty placeholder before adding new lines`() {
        val heading = NoteBlock("h", "n", 0, NoteBlockType.HEADING_2, content = RichText.plain("Updates"), sectionKey = "updates")
        val empty = NoteBlock("e", "n", 1, NoteBlockType.PARAGRAPH, sectionKey = "updates")
        val once = NoteRepository.withPrayerUpdate(listOf(heading, empty), "n", "First", 0L)
        assertEquals(listOf("h", "e"), once.map { it.id })
        val twice = NoteRepository.withPrayerUpdate(once, "n", "Second", 0L)
        assertEquals(3, twice.size)
        assertTrue(twice.last().content.text.endsWith("— Second"))
    }

    @Test
    fun `a devotional from a verse starts with that passage`() = runBlocking {
        val ref = com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser.parse("Psalm 23:1-3")!!
        val devotional = notes.startDevotional(ref)
        assertEquals("Psalm 23:1–3", devotional.title)
        val doc = notes.getDocument(devotional.id)!!
        assertEquals(1, doc.blocks.count { it.type == NoteBlockType.SCRIPTURE })
        val stored = notes.observeAllScriptureRefs().first().single { it.noteId == devotional.id }
        assertEquals("PSA" to 23, stored.bookUsfm to stored.chapter)
        assertEquals(1 to 3, stored.verseStart to stored.verseEnd)
    }
}
