package com.craftflowtechnologies.meetingmind.feature.calendar

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.craftflowtechnologies.meetingmind.ai.scheduler.MeetingAgendaDrafter
import com.craftflowtechnologies.meetingmind.core.calendar.BookingAttendee
import com.craftflowtechnologies.meetingmind.core.calendar.BookingDraft
import com.craftflowtechnologies.meetingmind.core.calendar.BookingRequest
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarWriter
import com.craftflowtechnologies.meetingmind.core.calendar.SchedulerPreferences
import com.craftflowtechnologies.meetingmind.core.calendar.Slot
import com.craftflowtechnologies.meetingmind.core.calendar.SlotFinder
import com.craftflowtechnologies.meetingmind.core.calendar.TimePreference
import com.craftflowtechnologies.meetingmind.core.calendar.TimeRange
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A person the meeting can invite: a name, and an email if the app has one. */
data class PersonChoice(val id: String, val name: String, val email: String?)

/** A project the agenda can be drawn from. */
data class ProjectChoice(val id: String, val name: String)

/** One day in the week strip, with how many timed events it holds. */
data class WeekDay(val date: LocalDate, val eventCount: Int)

/** A meeting that was written to the calendar, kept so Undo can remove it. */
data class BookedMeeting(val eventId: Long, val title: String, val startMs: Long, val invitedCount: Int, val withoutEmail: List<String>)

/** Everything the Scheduler screen shows. */
data class SchedulerState(
    val request: String = "",
    val title: String = "Meeting",
    val durationMin: Int = 30,
    val preference: TimePreference = TimePreference.ANY,
    val people: List<PersonChoice> = emptyList(),
    val selectedPeople: Set<String> = emptySet(),
    val projects: List<ProjectChoice> = emptyList(),
    val projectId: String? = null,
    val agenda: MeetingAgendaDrafter.Agenda = MeetingAgendaDrafter.Agenda(emptyList()),
    val sendAgenda: Boolean = true,
    val week: List<WeekDay> = emptyList(),
    val monthName: String = "",
    val selectedDay: LocalDate = LocalDate.now(),
    val dayEvents: List<CalendarEvent> = emptyList(),
    val slots: List<Slot> = emptyList(),
    val pickedStart: Long? = null,
    val booked: BookedMeeting? = null,
    val canReadCalendar: Boolean = false,
    val recordWhenStarts: Boolean = true,
    val briefBefore: Boolean = true,
    val message: String? = null,
)

/**
 * The Scheduler: reads the person's own week, finds slots, drafts the agenda from a project, and
 * writes the booked meeting through [CalendarWriter]. Attendees are never checked for availability,
 * because the phone cannot see their calendars.
 */
class SchedulerViewModel(application: Application, initialProjectId: String?) : AndroidViewModel(application) {

    private val db = MeetMindDatabase.getInstance(application)
    private val reader = CalendarEvents(application)
    private val writer = CalendarWriter(application)
    private val booker = com.craftflowtechnologies.meetingmind.core.calendar.PhoneBooker(application)
    private val prefs = SchedulerPreferences(application)
    private val zone: ZoneId = ZoneId.systemDefault()

    private val _state = MutableStateFlow(
        SchedulerState(
            recordWhenStarts = prefs.recordWhenStarts,
            briefBefore = prefs.briefBefore,
            projectId = initialProjectId,
        )
    )
    val state: StateFlow<SchedulerState> = _state.asStateFlow()

    /** Timed events of the week, from today for [WEEK_DAYS] days. Kept so day changes need no reload. */
    private var weekEvents: List<CalendarEvent> = emptyList()

    init {
        viewModelScope.launch {
            val people = db.peopleDao().getAll()
                .filter { !it.isSelf && it.deletedAt == null }
                .map { PersonChoice(it.id, it.name, emailOf(it)) }
            val projects = db.notebookDao().getAll()
                .filter { it.kind == "PROJECT" && it.deletedAt == null && it.archivedAt == null }
                .map { ProjectChoice(it.id, it.name) }
            _state.value = _state.value.copy(
                people = people,
                projects = projects,
                monthName = LocalDate.now().month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault()),
            )
            reloadAgenda()
            reloadWeek()
        }
    }

    /** Reloads the week's events and the slots. Safe to call without calendar permission: it then shows no events. */
    fun reloadWeek() {
        viewModelScope.launch {
            val today = LocalDate.now(zone)
            val from = today.atStartOfDay(zone).toInstant().toEpochMilli()
            val until = today.plusDays(WEEK_DAYS.toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
            weekEvents = reader.between(from, until).filter { !it.allDay }
            val week = (0 until WEEK_DAYS).map { i ->
                val d = today.plusDays(i.toLong())
                WeekDay(d, weekEvents.count { dayOf(it.begin) == d })
            }
            val s = _state.value
            _state.value = s.copy(
                week = week,
                canReadCalendar = reader.hasPermission(),
                dayEvents = eventsOn(s.selectedDay),
            )
            recomputeSlots()
        }
    }

    fun selectDay(day: LocalDate) {
        _state.value = _state.value.copy(selectedDay = day, dayEvents = eventsOn(day))
    }

    fun setRequest(text: String) {
        val parsed = BookingRequest.parse(text)
        val s = _state.value
        // Editing the request after booking keeps the booked meeting, so Undo still works.
        _state.value = s.copy(
            request = text,
            title = parsed.title,
            durationMin = parsed.durationMin ?: s.durationMin,
            preference = parsed.preference,
            pickedStart = if (s.booked == null) null else s.pickedStart,
        )
        recomputeSlots()
    }

    fun setDuration(minutes: Int) {
        _state.value = _state.value.copy(durationMin = minutes, pickedStart = null)
        recomputeSlots()
    }

    fun togglePerson(id: String) {
        val s = _state.value
        val next = if (id in s.selectedPeople) s.selectedPeople - id else s.selectedPeople + id
        _state.value = s.copy(selectedPeople = next)
    }

    fun selectProject(id: String?) {
        _state.value = _state.value.copy(projectId = id)
        viewModelScope.launch { reloadAgenda() }
    }

    fun setSendAgenda(on: Boolean) {
        _state.value = _state.value.copy(sendAgenda = on)
    }

    fun setRecordWhenStarts(on: Boolean) {
        prefs.recordWhenStarts = on
        keepOffers()
        _state.value = _state.value.copy(recordWhenStarts = on)
    }

    fun setBriefBefore(on: Boolean) {
        prefs.briefBefore = on
        keepOffers()
        _state.value = _state.value.copy(briefBefore = on)
    }

    /** The switches stay on the page after booking, and change the meeting that was just booked. */
    private fun keepOffers() {
        val booked = _state.value.booked ?: return
        com.craftflowtechnologies.meetingmind.core.calendar.MeetingOffers.keep(getApplication(), booked.eventId, booked.startMs, prefs.briefBefore, prefs.recordWhenStarts)
    }

    fun pick(slot: Slot) {
        val day = dayOf(slot.startMs)
        _state.value = _state.value.copy(
            pickedStart = slot.startMs,
            selectedDay = day,
            dayEvents = eventsOn(day),
            booked = null,
        )
    }

    /** Writes the picked slot to the calendar. The caller has checked WRITE_CALENDAR. */
    fun book() {
        val s = _state.value
        val start = s.pickedStart ?: return
        if (s.booked != null) return
        viewModelScope.launch {
            val chosen = s.people.filter { it.id in s.selectedPeople }
            val attendees = chosen.map { BookingAttendee(it.name, it.email) }
            val agendaOn = s.sendAgenda && !s.agenda.isEmpty
            val projectName = s.projects.firstOrNull { it.id == s.projectId }?.name
            val description = when {
                agendaOn -> MeetingAgendaDrafter.description(s.agenda, projectName)
                projectName != null -> "Project: $projectName"
                else -> ""
            }
            val draft = BookingDraft(
                title = s.title,
                description = description,
                startMs = start,
                endMs = start + s.durationMin * 60_000L,
                attendees = attendees,
                reminderMinutes = if (s.briefBefore) SchedulerPreferences.BRIEF_MINUTES else SchedulerPreferences.DEFAULT_REMINDER_MINUTES,
            )
            val eventId = booker.book(draft)
            if (eventId == null) {
                _state.value = _state.value.copy(message = "Couldn't add it to your calendar. Check that a calendar account is synced to this phone.")
                return@launch
            }
            val without = chosen.filter { it.email == null }.map { it.name }
            _state.value = _state.value.copy(
                booked = BookedMeeting(eventId, s.title, start, attendees.count { it.email != null }, without),
                message = null,
            )
            reloadWeek()
        }
    }

    /** Removes the meeting this screen booked. */
    fun undo() {
        val booked = _state.value.booked ?: return
        viewModelScope.launch {
            val removed = writer.delete(booked.eventId)
            _state.value = _state.value.copy(
                booked = if (removed) null else booked,
                pickedStart = if (removed) null else _state.value.pickedStart,
                message = if (removed) null else "Couldn't remove it from your calendar. Remove it there.",
            )
            if (removed) reloadWeek()
        }
    }

    fun showMessage(text: String) {
        _state.value = _state.value.copy(message = text)
    }

    fun dismissMessage() {
        _state.value = _state.value.copy(message = null)
    }

    private suspend fun reloadAgenda() {
        val s = _state.value
        val agenda = s.projectId?.let { id ->
            val items = db.itemDao().allLive()
            val tasks = db.taskDao().getOpen()
            MeetingAgendaDrafter.draft(id, items, tasks, System.currentTimeMillis())
        } ?: MeetingAgendaDrafter.Agenda(emptyList())
        _state.value = _state.value.copy(agenda = agenda)
    }

    private fun recomputeSlots() {
        val s = _state.value
        val now = System.currentTimeMillis()
        val until = now + WEEK_DAYS * DAY_MS
        val busy = weekEvents.map { TimeRange(it.begin, it.end) }
        val slots = SlotFinder.find(
            from = now,
            until = until,
            durationMin = s.durationMin,
            busy = busy,
            // TODO(S9): protected focus blocks ("Focus · cut-over prep") have no source in the app yet; pass them here when they do.
            focus = emptyList(),
            zone = zone,
            preference = s.preference,
            attendeesKnown = false,
        )
        // A picked slot stays picked only while it is still offered (a booked meeting takes its time away).
        _state.value = _state.value.copy(slots = slots, pickedStart = s.pickedStart?.takeIf { p -> slots.any { it.startMs == p } })
    }

    private fun eventsOn(day: LocalDate): List<CalendarEvent> = weekEvents.filter { dayOf(it.begin) == day }

    private fun dayOf(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    companion object {
        const val WEEK_DAYS = 7
        private const val DAY_MS = 86_400_000L

        /** Reads the email from a person's stored emails (a JSON array of strings), if there is one. */
        fun emailOf(p: PersonEntity): String? = runCatching {
            val arr = JSONArray(p.emailsJson)
            (0 until arr.length()).map { arr.optString(it).trim() }.firstOrNull { it.contains('@') }
        }.getOrNull()

        fun factory(application: Application, initialProjectId: String?): ViewModelProvider.Factory = viewModelFactory {
            initializer { SchedulerViewModel(application, initialProjectId) }
        }
    }
}
