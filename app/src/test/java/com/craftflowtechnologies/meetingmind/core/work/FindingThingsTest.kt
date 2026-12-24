package com.craftflowtechnologies.meetingmind.core.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.feature.work.room.LibraryEntry
import com.craftflowtechnologies.meetingmind.feature.work.room.LibraryShow
import com.craftflowtechnologies.meetingmind.feature.work.room.LibrarySort
import com.craftflowtechnologies.meetingmind.feature.work.room.libraryRows
import com.craftflowtechnologies.meetingmind.feature.work.room.whyOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Search inside Work, the library's order, repeat meetings and why something was decided. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FindingThingsTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val now = 1_800_000_000_000L

    @Test fun aRepeatMeetingIsOfferedTheProjectTheLastTwoWentTo() {
        fun m(id: String, title: String, project: String?) = FiledMeeting(id, title, project)
        val past = listOf(m("3", "Atlas weekly sync · 14 May", "atlas"), m("2", "Atlas weekly sync #12", "atlas"), m("1", "Budget", "bank"))
        assertEquals("atlas", RepeatMeetings.projectFor("Atlas weekly sync", past))
        assertNull("once is not a habit", RepeatMeetings.projectFor("Budget", past))
        assertNull("the last two went to different places", RepeatMeetings.projectFor("Sync", listOf(m("2", "Sync", "a"), m("1", "Sync", "b"))))
        assertNull(RepeatMeetings.projectFor("", past))
        assertEquals("one that was not filed does not break the habit", "atlas", RepeatMeetings.projectFor("Atlas weekly sync", listOf(m("9", "Atlas weekly sync", null)) + past))
        assertNull(RepeatMeetings.projectFor("Meeting · 3 June", listOf(m("2", "Interview · 2 June", "a"), m("1", "Interview · 1 June", "a"))))
    }

    @Test fun searchFindsEveryKindAndSaysWhyADecisionWasMade() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, MeetMindDatabase::class.java).allowMainThreadQueries().build()
        try {
            db.notebookDao().upsert(NotebookEntity("p", "Venue hunt", "WORK", null, null, now, now, null, 0, kind = "PROJECT", propertiesJson = "{}"))
            db.taskDao().upsert(TaskEntity(id = "t", title = "Call the venue", notes = "", kind = "TASK", dueAt = null, remindAt = null, repeat = "NONE", doneAt = null, personId = null, noteId = null, blockId = null, meetingId = null, startMs = null, scripture = null, createdAt = now, updatedAt = now, listId = "p", space = "WORK"))
            db.itemDao().insert(ItemEntity(id = "old", kind = "DECISION", status = "ACTIVE", text = "Venue: the old hall", createdAt = now, updatedAt = now, projectId = "p"))
            ItemRepository(db).supersede("old", ItemEntity(id = "new", kind = "DECISION", status = "ACTIVE", text = "Venue: Lakeside", reason = "It has parking", supersedesId = "old", createdAt = now + 1, updatedAt = now + 1, projectId = "p"))
            val note = NoteRepository(context, db) { now }.createNote(title = "Site visit", notebookId = "p", useTemplate = false)
            db.noteDao().upsert(db.noteDao().getById(note.id)!!.copy(plainText = "First line\nThe venue has a lift", workflow = "MEETING"))
            val hits = WorkSearch(db).find("venue")
            assertEquals("p", hits.first().id)
            assertTrue(hits.any { it.kind == WorkHit.Kind.TASK && it.id == "t" })
            assertTrue(hits.any { it.kind == WorkHit.Kind.DECISION && it.id == "new" })
            assertTrue(WorkSearch(db).find("zebra").isEmpty())
            assertTrue(WorkSearch(db).find("  ").isEmpty())
            val why = whyOf(db, "new", now + 2)!!
            assertEquals("It has parking", why.reason)
            assertEquals(listOf("Venue: the old hall"), why.before)
        } finally { db.close() }
    }

    @Test fun aNoteOpensAtTheLineThatMatched() {
        assertEquals("The venue has a lift", WorkSearch.passage("First line\nThe venue has a lift\nBye", listOf("venue", "lift")))
        assertNull(WorkSearch.passage("Nothing here", listOf("venue")))
    }

    @Test fun theLibrarySortsAndFilters() {
        val a = LibraryEntry("a", "p", "Atlas", "Zebra notes", "", "about paint", at = now, meeting = true, recorded = true)
        val b = LibraryEntry("b", null, "Not in a project", "Apple notes", "", "about wood", at = now - 90 * 86_400_000L, openTasks = true)
        fun ids(q: String = "", show: LibraryShow = LibraryShow.ALL, sort: LibrarySort = LibrarySort.PROJECT) = libraryRows(listOf(b, a), q, show, sort).flatMap { it.second }.map { it.noteId }
        assertEquals(listOf("a", "b"), ids(sort = LibrarySort.NEWEST))
        assertEquals(listOf("b", "a"), ids(sort = LibrarySort.TITLE))
        assertEquals(listOf("a"), ids(show = LibraryShow.MEETINGS))
        assertEquals(listOf("b"), ids(show = LibraryShow.LOOSE))
        assertEquals(listOf("b"), ids(show = LibraryShow.OPEN))
        assertEquals(listOf("a"), ids("paint zebra"))
    }

    @Test fun whatWasChosenWhenBookingIsKeptForThatMeeting() {
        com.craftflowtechnologies.meetingmind.core.calendar.MeetingOffers.keep(context, 7, now, brief = true, record = false, now = now)
        assertEquals(true, PrepReminderStore(context).get("7@$now"))
        assertEquals(false, com.craftflowtechnologies.meetingmind.core.calendar.MeetingOffers.record(context).get("7@$now"))
        val zone = java.time.ZoneOffset.UTC
        val at = java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(now), zone)
        val event = PulseEvent("7@$now", "Site visit", now, now + 1)
        val off = WorkSettings().copy(notifyStartNow = false)
        assertNull(WorkNotices.startNow(off, at, event, "MEETING", zone))
        assertTrue("asked for at booking", WorkNotices.startNow(off, at, event, "MEETING", zone, override = true) != null)
        assertNull("and turned down at booking", WorkNotices.startNow(off.copy(notifyStartNow = true), at, event, "MEETING", zone, override = false))
    }
}
