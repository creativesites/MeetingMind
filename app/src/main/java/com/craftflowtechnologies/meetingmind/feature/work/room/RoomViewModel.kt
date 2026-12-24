package com.craftflowtechnologies.meetingmind.feature.work.room

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class RoomState(
    val loading: Boolean = true,
    /** Every project's page as it stands, read from the database only: nothing is sent from here. */
    val projects: List<ProjectState> = emptyList(),
    val meetings: List<RoomMeeting> = emptyList(),
    /** False when the calendar has not been allowed, which the Meetings page says. */
    val calendar: Boolean = false,
    /** What Zuri asks before changing something, over every project. */
    val asks: List<com.craftflowtechnologies.meetingmind.core.agent.ZuriAsk> = emptyList()
)

/** What the home and the lists need beyond [com.craftflowtechnologies.meetingmind.feature.work.WorkViewModel]. */
class RoomViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MeetMindDatabase.getInstance(application)
    private val pictures = ProjectPictureRepository(database)
    private val calendar = CalendarEvents(application)

    private val asks = com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks(database, com.craftflowtechnologies.meetingmind.core.agent.WorkAppliers.of(application))

    private val _state = MutableStateFlow(RoomState())
    val state: StateFlow<RoomState> = _state.asStateFlow()
    private var loading: Job? = null

    init {
        // A tick, a filing or a new note anywhere changes what the pages say.
        viewModelScope.launch { runCatching { database.workDao().observeWorkVersion().distinctUntilChanged().collectLatest { kotlinx.coroutines.delay(60); load() } } }
    }

    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val states = runCatching { pictures.projects().mapNotNull { pictures.state(it.id) } }.getOrDefault(_state.value.projects)
            val now = System.currentTimeMillis()
            val events = runCatching {
                calendar.between(now - 60 * 60_000L, now + 7 * 24 * 3_600_000L)
                    .filter { !it.allDay && it.end > now && it.title.isNotBlank() }
                    .sortedBy { it.begin }.distinctBy { it.key }.take(8)
                    .map { e -> RoomMeeting(e.key, e.title, e.begin, e.end, calendar.attendees(e.eventId, e.ownerAccount).filter { !it.isSelf }.map { it.name.ifBlank { it.email.orEmpty() } }) }
            }.getOrDefault(emptyList())
            _state.value = RoomState(false, states, events, calendar.hasPermission(), runCatching { asks.waiting() }.getOrDefault(emptyList()))
        }
    }

    /** A calendar meeting as Prepare asks about it. */
    suspend fun event(key: String): com.craftflowtechnologies.meetingmind.core.work.PulseEvent? {
        val m = _state.value.meetings.firstOrNull { it.key == key } ?: return null
        return com.craftflowtechnologies.meetingmind.core.work.PulseEvent(m.key, m.title, m.begin, m.end, m.people)
    }

    suspend fun item(id: String) = database.itemDao().getById(id)

    /** The words an item came from, and where in the recording they were said. */
    suspend fun quoteFor(itemId: String) = database.itemDao().evidenceFor(itemId).firstOrNull { it.quote.isNotBlank() }

    val items = ItemRepository(database)
}
