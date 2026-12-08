package com.craftflowtechnologies.meetingmind.core.calendar

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.TimeZone

/** A person invited to a booked meeting. Only people with an email can receive an invite. */
data class BookingAttendee(val name: String, val email: String?)

/** What the Scheduler is about to write to the person's calendar. */
data class BookingDraft(
    val title: String,
    val description: String,
    val startMs: Long,
    val endMs: Long,
    val location: String? = null,
    val attendees: List<BookingAttendee> = emptyList(),
    val reminderMinutes: Int = 15,
)

/** A calendar the app may write to. */
data class WritableCalendar(
    val id: Long,
    val isPrimary: Boolean,
    val accountName: String?,
    val ownerAccount: String?,
)

/** The pure parts of writing an event: which calendar, and the rows the provider needs. */
object CalendarWriteRules {

    /** CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR: can add events. */
    const val ACCESS_CONTRIBUTOR = 500

    /** The primary calendar, else the one owned by the account it syncs with, else any writable one. */
    fun pickPrimary(candidates: List<WritableCalendar>): WritableCalendar? =
        candidates.firstOrNull { it.isPrimary }
            ?: candidates.firstOrNull { it.ownerAccount != null && it.ownerAccount == it.accountName }
            ?: candidates.firstOrNull()

    /** Only real-looking email addresses can be invited; names alone go in the description. */
    fun invitable(attendees: List<BookingAttendee>): List<BookingAttendee> =
        attendees.filter { !it.email.isNullOrBlank() && it.email.contains('@') }
            .distinctBy { it.email!!.lowercase() }

    /** The row for CalendarContract.Events. [organizer] is the owning account, so the provider sends the invites. */
    fun eventValues(draft: BookingDraft, calendarId: Long, timeZoneId: String, organizer: String?): ContentValues =
        ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, draft.title)
            put(CalendarContract.Events.DESCRIPTION, draft.description)
            put(CalendarContract.Events.DTSTART, draft.startMs)
            put(CalendarContract.Events.DTEND, draft.endMs)
            put(CalendarContract.Events.EVENT_TIMEZONE, timeZoneId)
            draft.location?.takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.EVENT_LOCATION, it) }
            put(CalendarContract.Events.HAS_ALARM, 1)
            val invitees = invitable(draft.attendees)
            put(CalendarContract.Events.HAS_ATTENDEE_DATA, if (invitees.isNotEmpty()) 1 else 0)
            organizer?.takeIf { it.isNotBlank() }?.let { put(CalendarContract.Events.ORGANIZER, it) }
        }

    /** The row for one invitee in CalendarContract.Attendees. */
    fun attendeeValues(eventId: Long, attendee: BookingAttendee): ContentValues =
        ContentValues().apply {
            put(CalendarContract.Attendees.EVENT_ID, eventId)
            put(CalendarContract.Attendees.ATTENDEE_NAME, attendee.name.ifBlank { attendee.email })
            put(CalendarContract.Attendees.ATTENDEE_EMAIL, attendee.email)
            put(CalendarContract.Attendees.ATTENDEE_RELATIONSHIP, CalendarContract.Attendees.RELATIONSHIP_ATTENDEE)
            put(CalendarContract.Attendees.ATTENDEE_TYPE, CalendarContract.Attendees.TYPE_REQUIRED)
            put(CalendarContract.Attendees.ATTENDEE_STATUS, CalendarContract.Attendees.ATTENDEE_STATUS_INVITED)
        }

    /** The row for the reminder shown before the meeting starts. */
    fun reminderValues(eventId: Long, minutes: Int): ContentValues =
        ContentValues().apply {
            put(CalendarContract.Reminders.EVENT_ID, eventId)
            put(CalendarContract.Reminders.MINUTES, minutes)
            put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
        }
}

/**
 * Writes a booked meeting into the phone's own calendar through CalendarContract, so the calendar
 * app's sync sends the invites. Needs WRITE_CALENDAR, which the person grants when they tap Book it.
 * Nothing is written otherwise.
 */
class CalendarWriter(private val context: Context) {

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** The calendar new meetings go into, or null when no calendar the app can write to is synced. */
    suspend fun primaryCalendar(): WritableCalendar? = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext null
        val candidates = runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID, CalendarContract.Calendars.IS_PRIMARY,
                    CalendarContract.Calendars.ACCOUNT_NAME, CalendarContract.Calendars.OWNER_ACCOUNT
                ),
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ? AND ${CalendarContract.Calendars.VISIBLE} = 1",
                arrayOf(CalendarWriteRules.ACCESS_CONTRIBUTOR.toString()),
                null
            )?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            WritableCalendar(
                                id = c.getLong(0),
                                isPrimary = c.getInt(1) == 1,
                                accountName = c.getString(2)?.ifEmpty { null },
                                ownerAccount = c.getString(3)?.ifEmpty { null }
                            )
                        )
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
        CalendarWriteRules.pickPrimary(candidates)
    }

    /** Inserts the event, its invitees and its reminder. Returns the new event id, or null if nothing was written. */
    suspend fun insert(draft: BookingDraft): Long? = withContext(Dispatchers.IO) {
        val calendar = primaryCalendar() ?: return@withContext null
        val resolver = context.contentResolver
        val eventUri = runCatching {
            resolver.insert(
                CalendarContract.Events.CONTENT_URI,
                CalendarWriteRules.eventValues(draft, calendar.id, TimeZone.getDefault().id, calendar.ownerAccount)
            )
        }.getOrNull() ?: return@withContext null
        val eventId = ContentUris.parseId(eventUri)
        runCatching {
            for (attendee in CalendarWriteRules.invitable(draft.attendees)) {
                resolver.insert(CalendarContract.Attendees.CONTENT_URI, CalendarWriteRules.attendeeValues(eventId, attendee))
            }
            resolver.insert(CalendarContract.Reminders.CONTENT_URI, CalendarWriteRules.reminderValues(eventId, draft.reminderMinutes))
        }
        eventId
    }

    /** Removes an event this app booked (Undo). Returns true when a row was deleted. */
    suspend fun delete(eventId: Long): Boolean = withContext(Dispatchers.IO) {
        if (!hasPermission()) return@withContext false
        runCatching {
            context.contentResolver.delete(
                ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, eventId), null, null
            ) > 0
        }.getOrDefault(false)
    }
}
