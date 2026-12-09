package com.craftflowtechnologies.meetingmind.core.calendar

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalendarWriterTest {

    /** A calendar provider stand-in: two writable calendars, and it records every write. */
    class FakeWriteCalendar : ContentProvider() {
        companion object {
            val inserted = mutableListOf<Pair<String, ContentValues>>()
            val deleted = mutableListOf<Long>()
            const val PRIMARY_ID = 7L
            const val SECONDARY_ID = 5L
            const val EVENT_ID = 42L
        }

        override fun onCreate() = true

        override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
            val cols = projection ?: arrayOf(CalendarContract.Calendars._ID)
            return MatrixCursor(cols).apply {
                fun row(id: Long, primary: Int, account: String, owner: String) = addRow(cols.map { col ->
                    when (col) {
                        CalendarContract.Calendars._ID -> id
                        CalendarContract.Calendars.IS_PRIMARY -> primary
                        CalendarContract.Calendars.ACCOUNT_NAME -> account
                        CalendarContract.Calendars.OWNER_ACCOUNT -> owner
                        else -> null
                    }
                }.toTypedArray())
                row(SECONDARY_ID, 0, "work@example.com", "work@example.com")
                row(PRIMARY_ID, 1, "me@example.com", "me@example.com")
            }
        }

        override fun getType(uri: Uri): String? = null

        override fun insert(uri: Uri, values: ContentValues?): Uri? {
            val v = ContentValues(values ?: ContentValues())
            return when (uri.pathSegments.firstOrNull()) {
                "events" -> { inserted += "events" to v; ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, EVENT_ID) }
                "attendees" -> { inserted += "attendees" to v; Uri.parse("content://com.android.calendar/attendees/1") }
                "reminders" -> { inserted += "reminders" to v; Uri.parse("content://com.android.calendar/reminders/1") }
                else -> null
            }
        }

        override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int {
            deleted += ContentUris.parseId(uri)
            return 1
        }

        override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
    }

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        FakeWriteCalendar.inserted.clear()
        FakeWriteCalendar.deleted.clear()
        Robolectric.setupContentProvider(FakeWriteCalendar::class.java, CalendarContract.AUTHORITY)
    }

    @After
    fun tearDown() {
        FakeWriteCalendar.inserted.clear()
        FakeWriteCalendar.deleted.clear()
    }

    private val draft = BookingDraft(
        title = "Design sync",
        description = "Agenda from Atlas\n1. Legacy plan: decide (open 9 days)",
        startMs = 1_800_000_000_000L,
        endMs = 1_800_001_800_000L,
        attendees = listOf(
            BookingAttendee("Thandi Moyo", "thandi@example.com"),
            BookingAttendee("Sam", null),
        ),
        reminderMinutes = 10,
    )

    @Test
    fun `books into the primary calendar, invites the people with an email, and adds the reminder`() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_CALENDAR)

        val eventId = CalendarWriter(app).insert(draft)

        assertEquals(FakeWriteCalendar.EVENT_ID, eventId)
        val event = FakeWriteCalendar.inserted.single { it.first == "events" }.second
        assertEquals(FakeWriteCalendar.PRIMARY_ID, event.getAsLong(CalendarContract.Events.CALENDAR_ID))
        assertEquals("Design sync", event.getAsString(CalendarContract.Events.TITLE))
        assertEquals(draft.startMs, event.getAsLong(CalendarContract.Events.DTSTART))
        assertEquals(draft.endMs, event.getAsLong(CalendarContract.Events.DTEND))
        assertEquals(1, event.getAsInteger(CalendarContract.Events.HAS_ATTENDEE_DATA))
        assertEquals("me@example.com", event.getAsString(CalendarContract.Events.ORGANIZER))

        val invitees = FakeWriteCalendar.inserted.filter { it.first == "attendees" }.map { it.second }
        assertEquals(1, invitees.size)
        assertEquals("thandi@example.com", invitees[0].getAsString(CalendarContract.Attendees.ATTENDEE_EMAIL))
        assertEquals(CalendarContract.Attendees.ATTENDEE_STATUS_INVITED, invitees[0].getAsInteger(CalendarContract.Attendees.ATTENDEE_STATUS))

        val reminder = FakeWriteCalendar.inserted.single { it.first == "reminders" }.second
        assertEquals(10, reminder.getAsInteger(CalendarContract.Reminders.MINUTES))
        assertEquals(CalendarContract.Reminders.METHOD_ALERT, reminder.getAsInteger(CalendarContract.Reminders.METHOD))
    }

    @Test
    fun `undo deletes the booked event by id`() = runBlocking {
        shadowOf(app).grantPermissions(Manifest.permission.WRITE_CALENDAR)

        assertTrue(CalendarWriter(app).delete(FakeWriteCalendar.EVENT_ID))
        assertEquals(listOf(FakeWriteCalendar.EVENT_ID), FakeWriteCalendar.deleted)
    }

    @Test
    fun `writes nothing without the write permission`() = runBlocking {
        shadowOf(app).denyPermissions(Manifest.permission.WRITE_CALENDAR)

        assertNull(CalendarWriter(app).insert(draft))
        assertFalse(CalendarWriter(app).delete(FakeWriteCalendar.EVENT_ID))
        assertTrue(FakeWriteCalendar.inserted.isEmpty())
        assertTrue(FakeWriteCalendar.deleted.isEmpty())
    }

    @Test
    fun `primary calendar is the IS_PRIMARY one, else the one owned by its own account`() {
        val secondary = WritableCalendar(5, isPrimary = false, accountName = "work@example.com", ownerAccount = "work@example.com")
        val primary = WritableCalendar(7, isPrimary = true, accountName = "me@example.com", ownerAccount = "me@example.com")
        val owned = WritableCalendar(9, isPrimary = false, accountName = "a@example.com", ownerAccount = "a@example.com")
        val shared = WritableCalendar(11, isPrimary = false, accountName = "b@example.com", ownerAccount = "c@example.com")

        assertEquals(7L, CalendarWriteRules.pickPrimary(listOf(secondary, primary))?.id)
        assertEquals(9L, CalendarWriteRules.pickPrimary(listOf(shared, owned))?.id)
        assertEquals(11L, CalendarWriteRules.pickPrimary(listOf(shared))?.id)
        assertNull(CalendarWriteRules.pickPrimary(emptyList()))
    }

    @Test
    fun `only real email addresses are invited, once each`() {
        val invited = CalendarWriteRules.invitable(
            listOf(
                BookingAttendee("A", "a@example.com"),
                BookingAttendee("A again", "A@example.com"),
                BookingAttendee("No email", null),
                BookingAttendee("Not an address", "nope"),
            )
        )
        assertEquals(listOf("a@example.com"), invited.map { it.email })
    }

    @Test
    fun `event row has the zone, organiser and no attendee flag when nobody has an email`() {
        val values = CalendarWriteRules.eventValues(draft.copy(attendees = emptyList()), 3, "Africa/Johannesburg", organizer = null)

        assertEquals("Africa/Johannesburg", values.getAsString(CalendarContract.Events.EVENT_TIMEZONE))
        assertEquals(0, values.getAsInteger(CalendarContract.Events.HAS_ATTENDEE_DATA))
        assertFalse(values.containsKey(CalendarContract.Events.ORGANIZER))
    }
}
