package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantSpace
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantTool
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolCall
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.LibraryQuery
import com.craftflowtechnologies.meetingmind.core.notes.NoteLibraryStore
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.feature.assistant.ZuriWorkTools
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "Locked means locked everywhere": with the journal lock on and locked, journal pages leave the rest of the app too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JournalLockedEverywhereTest {
    private lateinit var context: Context
    private lateinit var db: MeetMindDatabase
    private lateinit var notes: NoteRepository
    private val now = 1_800_000_000_000L

    @Before fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        notes = NoteRepository(context, db) { now }
    }

    @After fun tearDown() {
        unlockForGood()
        db.close()
    }

    /** The app's screens started the lock, it is on, and nobody has unlocked it. */
    private fun lock() = runBlocking {
        JournalLock.startedForTest(true)
        JournalLock.controller.onPreferenceLoaded(false)
        JournalLock.controller.onPreferenceLoaded(true)
        withTimeout(5_000) { JournalLock.hidesJournal.first { it } }
    }

    private fun unlock() = runBlocking {
        JournalLock.controller.onEnabledBySession()
        withTimeout(5_000) { JournalLock.hidesJournal.first { !it } }
    }

    private fun unlockForGood() = runBlocking {
        JournalLock.controller.onPreferenceLoaded(false)
        JournalLock.startedForTest(false)
        withTimeout(5_000) { JournalLock.hidesJournal.first { !it } }
    }

    private fun note(id: String, title: String, workflow: String, body: String = "") = runBlocking {
        db.noteDao().upsert(NoteEntity(id, title, workflow, null, now, now, null, false, false, "OPEN", null, "{}", null, body))
    }

    // ---------------------------------------------------------------- what counts

    @Test fun `journal pages, reflections and gratitude are journal content, nothing else is`() {
        assertTrue(JournalVisibility.isJournal("JOURNAL"))
        assertTrue(JournalVisibility.isJournal(RecordingType.REFLECTION))
        assertTrue(JournalVisibility.isJournal(RecordingType.GRATITUDE))
        assertFalse(JournalVisibility.isJournal(RecordingType.GENERAL))
        assertFalse(JournalVisibility.isJournal(RecordingType.PRAYER_REQUEST))
        assertFalse(JournalVisibility.isJournal(null as String?))
    }

    @Test fun `filter drops journal content only while hidden`() {
        val items = listOf("a" to "JOURNAL", "b" to "GENERAL", "c" to "GRATITUDE", "d" to "IDEA")
        assertEquals(listOf("a", "b", "c", "d"), JournalVisibility.filter(items, hide = false) { it.second }.map { it.first })
        assertEquals(listOf("b", "d"), JournalVisibility.filter(items, hide = true) { it.second }.map { it.first })
    }

    // ---------------------------------------------------------------- the lock's state

    @Test fun `nothing is hidden where the lock never started, such as background work`() = runBlocking {
        JournalLock.startedForTest(false)
        JournalLock.controller.onPreferenceLoaded(true)
        // Give the shared state a moment to settle; it must stay false.
        kotlinx.coroutines.delay(100)
        assertFalse(JournalLock.hidesJournal.value)
        assertFalse(JournalVisibility.hides("JOURNAL"))
    }

    @Test fun `locked hides journal content, unlocked brings it back, off never hides it`() {
        lock()
        assertTrue(JournalVisibility.hides("REFLECTION"))
        assertFalse(JournalVisibility.hides("GENERAL"))
        unlock()
        assertFalse(JournalVisibility.hides("REFLECTION"))
        unlockForGood()
        assertFalse(JournalVisibility.hides("REFLECTION"))
    }

    // ---------------------------------------------------------------- the Notes library

    @Test fun `the library leaves journal pages out of lists and search while locked`() {
        note("j", "Morning pages about grace", "JOURNAL", "grace and quiet")
        note("r", "Reflection on grace", "REFLECTION")
        note("g", "Grateful for grace", "GRATITUDE")
        note("w", "Grace project kickoff", "GENERAL")
        val store = NoteLibraryStore(db)
        fun ids(q: LibraryQuery) = runBlocking { store.page(q, null, 100) }.map { it.id }.toSet()

        assertEquals(setOf("j", "r", "g", "w"), ids(LibraryQuery()))
        assertEquals(setOf("w"), ids(LibraryQuery(hideJournal = true)))
        assertEquals(setOf("w"), ids(LibraryQuery(search = "grace", hideJournal = true)))
        assertEquals(setOf("j", "r", "g", "w"), ids(LibraryQuery(search = "grace")))
    }

    // ---------------------------------------------------------------- Zuri

    private val scope = AssistantScope(title = "Acme", faith = false, kindLabel = "Project", projectId = "acme", space = AssistantSpace.WORK)

    @Test fun `Zuri won't read, search or change a journal page while locked`() = runBlocking {
        val zuri = ZuriWorkTools(db, notes, clock = { now })
        val page = notes.createNote(workflow = RecordingType.JOURNAL, title = "What I feared today", useTemplate = false).id
        val plain = notes.createNote(title = "Shopping", useTemplate = false).id

        lock()
        val read = zuri.readNote(page, cloud = false)
        assertFalse(read.ok)
        assertEquals(JournalVisibility.LOCKED_LINE, read.text)
        assertFalse(read.text.contains("feared"))
        assertFalse(zuri.cloudMayReadNote(page, cloud = false))
        assertTrue(zuri.readNote(plain, cloud = false).ok)

        val append = zuri.write(ToolCall(AssistantTool.APPEND_TO_NOTE, JSONObject("{\"note_id\":\"$page\",\"markdown\":\"more\"}")), "a1", scope)!!
        assertFalse(append.result.ok)
        assertTrue(append.result.text.contains("locked"))

        unlock()
        assertTrue(zuri.readNote(page, cloud = false).ok)
        assertTrue(zuri.cloudMayReadNote(page, cloud = false))
    }

    // ---------------------------------------------------------------- titles outside the app

    @Test fun `notifications and the player call a journal recording 'A journal page' while the lock is on`() = runBlocking {
        val prefs = UserPreferencesManager(context)
        prefs.setJournalLockEnabled(false)
        assertEquals("Fears", JournalVisibility.titleOutside(context, "Fears") { "JOURNAL" })
        prefs.setJournalLockEnabled(true)
        assertEquals(JournalVisibility.NEUTRAL_TITLE, JournalVisibility.titleOutside(context, "Fears") { "JOURNAL" })
        assertEquals("Standup", JournalVisibility.titleOutside(context, "Standup") { "GENERAL" })
        prefs.setJournalLockEnabled(false)

        JournalLock.controller.onPreferenceLoaded(false)
        assertEquals("Fears", JournalVisibility.mediaTitle("Fears", "JOURNAL"))
        JournalLock.controller.onPreferenceLoaded(true)
        // On, even once unlocked: the lock screen's media controls stay visible to anyone holding the phone.
        JournalLock.controller.onEnabledBySession()
        assertEquals(JournalVisibility.NEUTRAL_TITLE, JournalVisibility.mediaTitle("Fears", "JOURNAL"))
        assertEquals("Standup", JournalVisibility.mediaTitle("Standup", "GENERAL"))
    }
}
