package com.craftflowtechnologies.meetingmind.core.work

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.work.AfterMeeting
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TranscriptSegmentEntity
import com.craftflowtechnologies.meetingmind.core.documents.WebText
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.widget.WorkTodayModel
import com.craftflowtechnologies.meetingmind.core.work.picture.AiBrief
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPicture
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.Tracker
import com.craftflowtechnologies.meetingmind.core.work.picture.TrackerReader
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONArray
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
import java.io.File

/** Stage F7 of the master plan: lists that fill themselves, a brief for another AI, links, steps after a meeting, sound that is not kept for good. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class KeepingThingsTest {
    private lateinit var app: Application
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private val now = 1_800_000_000_000L
    private val day = 86_400_000L

    @Before fun setUp() = runBlocking {
        app = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(app, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(app, db) { now }
        db.notebookDao().upsert(project())
    }

    @After fun tearDown() = db.close()

    private fun project(properties: String = "{}") = NotebookEntity("atlas", "Atlas", "WORK", null, null, createdAt = now, updatedAt = now, archivedAt = null, sortOrder = 0, kind = "PROJECT", propertiesJson = properties)
    private fun state(locked: Boolean = false): ProjectState {
        val rows = listOf(
            PictureRow("t", RowKind.TASK, "Send the quote", done = false, dueAt = now, isTask = true),
            PictureRow("d", RowKind.DECISION, "Deposits are paid up front", done = false),
            PictureRow("q", RowKind.QUESTION, "Who pays for hosting?", done = false)
        )
        return ProjectState(project(), emptyList(), rows, ProjectPicture.build(emptyList(), rows), null, locked = locked, unread = 0)
    }

    @Test fun aBriefForAnotherAiSaysWhereThingsStandAndALockedProjectGivesNone() {
        val brief = AiBrief.of(state(), listOf("Ann (Client lead)"), "Acme", "Help me plan the launch", now)!!
        listOf("# Atlas", "For Acme", "## Decided", "Deposits are paid up front", "Send the quote", "Who pays for hosting?", "Ann (Client lead)", "Help me plan the launch").forEach { assertTrue(it, it in brief) }
        assertNull(AiBrief.of(state(locked = true), now = now))
    }

    private val note = "Brown and Sons quoted K4,200 for the tiles. Mwale asked for K3,900 but needs three weeks."

    @Test fun aTrackerKeepsOnlyWhatTheNoteSays() {
        val found = TrackerReader.parse(
            JSONObject("""{"columns":["Supplier","Price"],"rows":[{"cells":["Brown and Sons","K4,200"],"quote":"Brown and Sons quoted K4,200"},{"cells":["Zed Tiles","K1"],"quote":"Zed Tiles offered K1"}]}"""), note, emptyList()
        )
        assertEquals(listOf("Supplier", "Price"), found.columns)
        assertEquals("a line whose words are not in the note is left out", listOf("Brown and Sons"), found.rows.map { it.cells.first() })
    }

    @Test fun aTrackerReadAgainMakesNoDoublesAndKeepsWhatThePersonDid() {
        val first = TrackerReader.parse(JSONObject("""{"columns":["Supplier","Price"],"rows":[{"cells":["Brown and Sons","K4,200"],"quote":"Brown and Sons quoted K4,200"},{"cells":["Mwale","K3,900"],"quote":"Mwale asked for K3,900"}]}"""), note, emptyList())
        var t = Tracker("t1", "supplier quotes").withNote("n1", "h1", first)
        assertEquals("Supplier quotes", t.title)
        t = t.without(t.shown.first { it.cells.first() == "Mwale" })
        t = t.withNote("n1", "h2", first)
        assertEquals("taken out stays out", listOf("Brown and Sons"), t.shown.map { it.cells.first() })
        val back = Tracker.listFrom(JSONArray(listOf(t.toJson()))).single()
        assertEquals(t, back)
        assertTrue("a note that left takes its lines with it", back.keepOnly(emptySet()).shown.isEmpty())
    }

    @Test fun looseNotesThatNameTheSameThingAreOfferedAsAProjectOnce() {
        fun n(id: String, title: String, text: String = "") = ProjectIdeas.Loose(id, title, text)
        val loose = listOf(n("1", "Riverside fit-out call"), n("2", "Riverside budget"), n("3", "Lunch ideas", "Ask about riverside parking"), n("4", "Weekly meeting"), n("5", "Weekly meeting"), n("6", "Weekly meeting"))
        val idea = ProjectIdeas.find(loose)!!
        assertEquals("Riverside", idea.name)
        assertEquals(setOf("1", "2", "3"), idea.noteIds.toSet())
        assertNull("not when there is one", ProjectIdeas.find(loose, projects = listOf("Riverside fit-out")))
        assertNull("not again once turned down", ProjectIdeas.find(loose, dismissed = setOf(idea.key)))
    }

    @Test fun aSharedLinkIsReadAsWords() = runBlocking {
        val server = MockWebServer()
        val body = "<html><head><title>Venue &amp; prices</title><style>p{}</style></head><body><nav>Home</nav><h1>Prices</h1><p>The hall costs K9,000 for a full day, with chairs.</p><script>alert(1)</script></body></html>"
        server.enqueue(MockResponse().setHeader("Content-Type", "text/html; charset=utf-8").setBody(body))
        server.enqueue(MockResponse().setHeader("Content-Type", "image/png").setBody("x"))
        server.start()
        val url = server.url("/venue").toString()
        val page = WebText.fetch(url, WebText.client(allowPrivate = true))!!
        assertEquals("Venue & prices", page.title)
        assertTrue(page.text, "The hall costs K9,000" in page.text)
        assertFalse("alert" in page.text || "Home" in page.text)
        assertNull("a picture is not a page", WebText.fetch(url, WebText.client(allowPrivate = true)))
        assertTrue("an address on the phone's own network is refused", runCatching { WebText.fetch(url) }.exceptionOrNull() is java.io.IOException)
        assertEquals("and is never asked", 2, server.requestCount)
        assertNull(WebText.fetch("file:///etc/hosts"))
        server.shutdown()
    }

    private suspend fun meeting(id: String, days: Int, audio: File?, type: String = "MEETING", noteId: String? = null, read: Boolean = true) {
        db.meetingDao().insertMeeting(MeetingEntity(id = id, title = "Kickoff", createdAt = now - days * day, updatedAt = now, durationMs = 1000, source = "LOCAL_RECORDING", audioFilePath = audio?.path, status = "READY", participantCount = 2, language = "en", summaryText = null, recordingType = type, noteId = noteId))
        if (read) db.transcriptDao().insertSegments(listOf(TranscriptSegmentEntity("s$id", id, null, "Ann", 0, 1000, "Hello", null)))
    }

    @Test fun oldSoundGoesOnlyWhenAskedAndOnlyWhenNothingElseIsLost() = runBlocking {
        val home = File(app.filesDir, "sound").apply { mkdirs() }
        val elsewhere = File.createTempFile("theirs", ".m4a")
        fun file(name: String) = File(home, name).apply { writeText("x") }
        meeting("old", 40, file("old.m4a")); meeting("new", 2, file("new.m4a")); meeting("unread", 40, file("unread.m4a"), read = false)
        meeting("sermon", 40, file("sermon.m4a"), type = "SERMON"); meeting("outside", 40, elsewhere)
        val keep = AudioKeep(db, listOf(home)) { now }
        assertEquals(0, keep.clean(0))
        assertEquals(listOf("old"), keep.due(30).map { it.id })
        assertEquals(1, keep.clean(30))
        assertFalse(File(home, "old.m4a").exists())
        assertNull(db.meetingDao().getMeetingById("old")!!.audioFilePath)
        assertEquals("the words stay", 1, db.meetingDao().segmentCount("old"))
        listOf("new.m4a", "unread.m4a", "sermon.m4a").forEach { assertTrue(it, File(home, it).exists()) }
        assertTrue("a file outside the app is never touched", elsewhere.exists())
        elsewhere.delete()
        Unit
    }

    @Test fun theChosenStepsRunOnceAndUndoTakesThemBack() = runBlocking {
        val made = notes.createNote(title = "Kickoff", notebookId = "atlas", useTemplate = false)
        meeting("m", 0, null, noteId = made.id)
        db.actionItemDao().insertActionItems(listOf(ActionItemEntity(id = "a1", meetingId = "m", task = "Send the quote", assigneeName = "Mia", isCompleted = false)))
        val applier = ChangeApplier(db, notes, { now })
        val after = AfterMeeting(db, applier, java.time.ZoneOffset.UTC) { now }
        assertEquals("nothing until it is chosen", 0, after.run("m", WorkSettings()))
        val chosen = WorkSettings(afterMeeting = mapOf("MEETING" to AfterStep.entries.toSet()))
        assertEquals(3, after.run("m", chosen))
        assertEquals("once for each meeting", 0, after.run("m", chosen))
        val inProject = db.noteDao().getAll().filter { it.notebookId == "atlas" && it.deletedAt == null }.map { it.title }
        assertTrue(inProject.toString(), "Minutes: Kickoff" in inProject && "Follow-up: Kickoff" in inProject)
        assertEquals(java.time.DayOfWeek.FRIDAY, java.time.Instant.ofEpochMilli(db.workDao().tasksIn("atlas").single().dueAt!!).atZone(java.time.ZoneOffset.UTC).dayOfWeek)
        applier.undoBatch(db.zuriDao().batchesAt("atlas", listOf(now)).single())
        assertTrue(db.workDao().tasksIn("atlas").none { it.deletedAt == null })
        assertEquals("not again after an Undo", 0, after.run("m", chosen))
    }

    @Test fun theNewSettingsAreKept() {
        val s = WorkSettings(afterMeeting = mapOf("MEETING" to setOf(AfterStep.MINUTES)), keepAudioDays = 30)
        val back = WorkSettings.fromJson(s.toJson())
        assertEquals(s.afterMeeting, back.afterMeeting)
        assertEquals(30, back.keepAudioDays)
        assertEquals("the sound is kept for good unless asked", 0, WorkSettings.fromJson("{}").keepAudioDays)
    }

    @Test fun theHomeScreenSaysNothingPrivate() {
        assertEquals(listOf("Send the quote"), WorkTodayModel.of(listOf("Send the quote"), private = false).lines)
        assertTrue(WorkTodayModel.of(listOf("Send the quote"), private = true).lines.isEmpty())
        assertEquals("Nothing needs you", WorkTodayModel.of(emptyList(), false).title)
        assertNotNull(app)
    }
}
