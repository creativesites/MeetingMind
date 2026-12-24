package com.craftflowtechnologies.meetingmind.core.calendar

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.work.PrepReminderStore
import com.craftflowtechnologies.meetingmind.core.work.WorkRhythmScheduler
import java.time.ZoneId

/** Free times and booking, for the booking page and for Zuri. Nothing is written until the person agrees. */
interface MeetingBooker {
    /** Free times between [from] and [until], or null when the calendar can't be read. */
    suspend fun free(from: Long, until: Long, minutes: Int, preference: TimePreference): List<Slot>?
    fun canBook(): Boolean
    suspend fun book(draft: BookingDraft): Long?
    suspend fun cancel(eventId: Long): Boolean
}

class PhoneBooker(private val context: Context, private val zone: ZoneId = ZoneId.systemDefault()) : MeetingBooker {
    private val reader = CalendarEvents(context)
    private val writer = CalendarWriter(context)

    override suspend fun free(from: Long, until: Long, minutes: Int, preference: TimePreference): List<Slot>? {
        if (!reader.hasPermission()) return null
        val busy = reader.between(from, until).filter { !it.allDay }.map { TimeRange(it.begin, it.end) }
        return SlotFinder.find(from, until, minutes, busy, zone = zone, preference = preference)
    }

    override fun canBook() = writer.hasPermission()

    override suspend fun book(draft: BookingDraft): Long? {
        val prefs = SchedulerPreferences(context)
        val id = writer.insert(draft.copy(reminderMinutes = prefs.reminderMinutes())) ?: return null
        MeetingOffers.keep(context, id, draft.startMs, brief = prefs.briefBefore, record = prefs.recordWhenStarts)
        return id
    }

    override suspend fun cancel(eventId: Long) = writer.delete(eventId)
}

/** "Brief me before" and "Offer to record when it starts", kept for one booked meeting. */
object MeetingOffers {
    private const val RECORD = "work_start_offers"

    fun record(context: Context) = PrepReminderStore(context.applicationContext.getSharedPreferences(RECORD, Context.MODE_PRIVATE))

    fun keep(context: Context, eventId: Long, begin: Long, brief: Boolean, record: Boolean, now: Long = System.currentTimeMillis()) {
        val key = "$eventId@$begin"
        PrepReminderStore(context).set(key, brief, begin, now)
        record(context).set(key, record, begin, now)
        if (brief || record) WorkRhythmScheduler.ensureTick(context)
    }
}
