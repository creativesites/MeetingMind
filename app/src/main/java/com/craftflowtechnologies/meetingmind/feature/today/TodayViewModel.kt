package com.craftflowtechnologies.meetingmind.feature.today

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.ProcessingJobEntity
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.timeline.Greetings
import com.craftflowtechnologies.meetingmind.core.timeline.ItemKind
import com.craftflowtechnologies.meetingmind.core.timeline.MeetingPrep
import com.craftflowtechnologies.meetingmind.core.timeline.Rhythms
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineDays
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineLayer
import com.craftflowtechnologies.meetingmind.core.timeline.TimelineRepository
import com.craftflowtechnologies.meetingmind.core.timeline.WeekReview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Calendar

/** One more than the five rows Home shows, so the hero can borrow the newest without leaving the list short. */
private const val RECENT_NOTES_LIMIT = 6

enum class CalendarView(val label: String) { AGENDA("Agenda"), DAY("Day"), WEEK("Week"), MONTH("Month"), RIVER("Timeline") }

/** A quick lens on Today, separate from the person's settings: everything, or one space. */
/** The "Getting started" checklist (see TodayViewModel.gettingStarted). */
data class GettingStarted(
    val recorded: Boolean = false,
    val wrote: Boolean = false,
    val calendar: Boolean = false,
    val devotional: Boolean = false,
    val showsFaith: Boolean = false,
    val dismissed: Boolean = false,
    /** Nothing recorded or written yet: Home shows the welcome instead of an empty calendar. */
    val isNew: Boolean = true
) {
    val steps: Int get() = if (showsFaith) 4 else 3
    val done: Int get() = listOf(recorded, wrote, calendar).count { it } + (if (showsFaith && devotional) 1 else 0)
    val visible: Boolean get() = !dismissed && done < steps
}

enum class TodayFocus(val label: String) { ALL("Everything"), FAITH("Faith"), WORK("Work & study") }

/** What Home's "Up next" tile shows. */
sealed interface UpNextTile {
    data class Event(val event: CalendarEvent, val prep: MeetingPrep.Prep?) : UpNextTile
    data class Item(val item: TimelineItem) : UpNextTile
    data object Nothing : UpNextTile
}

data class TodayStats(
    val streakDays: Int,
    val weekCount: Int,
    val streakLabel: String,
    val weekLabel: String,
    /** Days in the last seven with something written in faith, for the Faith tile's "4 of 7 days". */
    val faithDays: Int = 0
)

/**
 * Days in [items] (the last seven) with a faith note or recording: the same count the Faith page's
 * week shows. Not the number of items, which ran past seven and read "7 of 7 days" on a Tuesday.
 */
internal fun faithDaysKept(items: List<com.craftflowtechnologies.meetingmind.core.timeline.TimelineItem>): Int =
    items.filter { it.layer == TimelineLayer.FAITH && it.kind != ItemKind.EVENT }.map { it.dayKey }.distinct().size.coerceAtMost(7)

/**
 * The Today hub (PLAN_V2 F1): the hero, the week strip, today's cards and the calendar views, all
 * read from [TimelineRepository]. It reloads whenever notes or recordings change, and every
 * minute while Home is showing.
 */
@OptIn(kotlinx.coroutines.FlowPreview::class)
class TodayViewModel(application: Application) : AndroidViewModel(application) {

    private val database = MeetMindDatabase.getInstance(application)
    private val prefs = UserPreferencesManager(application)
    private val timeline = TimelineRepository(application, database)
    private val calendar = CalendarEvents(application)
    private val notes = NoteRepository(application, database)

    val identity: StateFlow<AppIdentity> = prefs.preferencesFlow.map { it.identity }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppIdentity())

    /** Layers turned on in settings (or the defaults for the person's spaces). */
    val layers: StateFlow<Set<TimelineLayer>> = prefs.preferencesFlow.map { p ->
        val allowed = TimelineLayer.defaultsFor(p.identity)
        (p.timelineLayers?.mapNotNull { runCatching { TimelineLayer.valueOf(it) }.getOrNull() }?.toSet() ?: allowed) intersect allowed
    }.stateIn(viewModelScope, SharingStarted.Eagerly, TimelineLayer.entries.toSet())

    val view: StateFlow<CalendarView> = prefs.preferencesFlow.map { p -> runCatching { CalendarView.valueOf(p.timelineView) }.getOrDefault(CalendarView.AGENDA) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, CalendarView.AGENDA)

    val calendarOn: StateFlow<Boolean?> = prefs.preferencesFlow.map { it.calendarEnabled && calendar.hasPermission() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val calendarPromptDismissed: StateFlow<Boolean> = prefs.preferencesFlow.map { it.calendarPromptDismissed }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    val activeJobs: StateFlow<List<ProcessingJobEntity>> = database.processingJobDao().getActiveJobs()
        .catch { emit(emptyList()) } // a closed or failing database must not crash Home
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The latest notes, newest first, for the Everyday home's "Recent notes". */
    val recentNotes: StateFlow<List<Note>> = database.noteDao().observeRecent(RECENT_NOTES_LIMIT)
        .map { list -> list.map { it.toDomain() } }
        .let { f -> with(com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility) { f.withoutJournalWhenLocked { it.workflow.name } } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Today's devotional, once written (PLAN_V2 F2). */
    val devotional: StateFlow<com.craftflowtechnologies.meetingmind.core.devotional.DailyDevotional?> =
        com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository(application).observe(com.craftflowtechnologies.meetingmind.core.devotional.LocalDay.today())
            .let { f -> kotlinx.coroutines.flow.flow { try { f.collect { emit(it) } } catch (e: Exception) { if (e is kotlinx.coroutines.CancellationException) throw e; emit(null) } } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** First steps for someone new, each ticking itself off as it happens. */
    val gettingStarted: StateFlow<GettingStarted?> = kotlinx.coroutines.flow.combine(
        database.meetingDao().getMeetingCountFlow(),
        database.noteDao().observeWrittenCount(),
        prefs.preferencesFlow,
        devotional
    ) { recordings, written, p, d ->
        GettingStarted(
            recorded = recordings > 0, wrote = written > 0,
            calendar = p.calendarEnabled && calendar.hasPermission(),
            devotional = d?.note?.metadata?.get(com.craftflowtechnologies.meetingmind.core.devotional.DevotionalNotes.META_OPENED) != null,
            showsFaith = p.identity.showsFaith,
            dismissed = p.gettingStartedDismissed,
            isNew = recordings == 0 && written == 0
        )
    }.catch { emit(GettingStarted()) }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Null until known, so the tour doesn't flash for people who've seen it. */
    val tourCompleted: StateFlow<Boolean?> = prefs.preferencesFlow.map { it.tourCompleted }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun finishTour() = viewModelScope.launch { prefs.setTourCompleted(true) }
    fun dismissGettingStarted() = viewModelScope.launch { prefs.setGettingStartedDismissed(true) }

    val homeHeroDisplayMode: StateFlow<com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode> =
        prefs.preferencesFlow.map { it.homeHeroDisplayMode }
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.DAILY_SCRIPTURE)

    fun setHomeHeroDisplayMode(mode: com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode) = viewModelScope.launch {
        prefs.setHomeHeroDisplayMode(mode)
    }

    fun cycleHomeHeroMode() = viewModelScope.launch {
        val current = homeHeroDisplayMode.value
        val next = when (current) {
            com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.DAILY_SCRIPTURE -> com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.DAILY_QUOTE
            com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.DAILY_QUOTE -> com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.STATS
            com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.STATS -> com.craftflowtechnologies.meetingmind.core.datastore.HomeHeroDisplayMode.DAILY_SCRIPTURE
        }
        prefs.setHomeHeroDisplayMode(next)
    }

    private val _focus = MutableStateFlow(TodayFocus.ALL)
    val focus: StateFlow<TodayFocus> = _focus.asStateFlow()

    private val _selectedDay = MutableStateFlow(TimelineDays.startOfDay(System.currentTimeMillis()))
    val selectedDay: StateFlow<Long> = _selectedDay.asStateFlow()

    private val _now = MutableStateFlow(System.currentTimeMillis())
    val now: StateFlow<Long> = _now.asStateFlow()

    /** Items in the current view's range. */
    private val _items = MutableStateFlow<List<TimelineItem>>(emptyList())
    val items: StateFlow<List<TimelineItem>> = _items.asStateFlow()

    /** Today's items (for the cards), independent of which day is being browsed. */
    private val _today = MutableStateFlow<List<TimelineItem>>(emptyList())
    val today: StateFlow<List<TimelineItem>> = _today.asStateFlow()

    /** Layers with something on each day of the visible week or month: day key → layers. */
    private val _activity = MutableStateFlow<Map<Int, List<TimelineLayer>>>(emptyMap())
    val activity: StateFlow<Map<Int, List<TimelineLayer>>> = _activity.asStateFlow()

    private val _memories = MutableStateFlow<List<TimelineItem>>(emptyList())
    val memories: StateFlow<List<TimelineItem>> = _memories.asStateFlow()

    private val _upNext = MutableStateFlow<UpNextTile>(UpNextTile.Nothing)
    val upNext: StateFlow<UpNextTile> = _upNext.asStateFlow()

    private val _rhythm = MutableStateFlow<Rhythms.Rhythm?>(null)
    val rhythm: StateFlow<Rhythms.Rhythm?> = _rhythm.asStateFlow()

    private val _weekReview = MutableStateFlow<WeekReview?>(null)
    val weekReview: StateFlow<WeekReview?> = _weekReview.asStateFlow()

    private val _stats = MutableStateFlow(TodayStats(0, 0, "0 days", "0 this week"))
    val stats: StateFlow<TodayStats> = _stats.asStateFlow()

    private val _contextLine = MutableStateFlow<String?>(null)
    val contextLine: StateFlow<String?> = _contextLine.asStateFlow()

    /** How far back the timeline river has loaded. */
    private var riverFrom = TimelineDays.addMonths(TimelineDays.startOfMonth(System.currentTimeMillis()), -2)

    /** The Timeline's paging: how many items show, whether a page is loading, and whether older notes exist. */
    private val _river = MutableStateFlow(TimelinePage(windowFrom = riverFrom))
    val river: StateFlow<TimelinePage> = _river.asStateFlow()
    private var moreJob: Job? = null

    private var loadJob: Job? = null

    init {
        // Reload when notes, recordings or settings change.
        viewModelScope.launch {
            combine(database.noteDao().observeActive(), database.meetingDao().getAllMeetings(), layers, view, _focus) { _, _, _, _, _ -> Unit }
                // The journal lock locking or unlocking changes what the calendar may show.
                .let { f -> combine(f, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hidden) { _, _ -> Unit } }
                .debounce(250)
                // A database error (corrupt or closed file) must not take the app down; Today just stops refreshing.
                .catch { e -> android.util.Log.w("TodayViewModel", "Today's sources stopped", e) }
                .collect { reload() }
        }
        viewModelScope.launch {
            // Stories follow who the app is for, and today's devotional.
            combine(identity, devotional, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hidden) { i, d, h -> Triple(i.spaces, d?.note?.id, h) }.distinctUntilChanged().debounce(400).collect { loadStories() }
        }
    }

    /** Today's stories, for the rings under the hero (PLAN_V2 F4). */
    private val _stories = MutableStateFlow<List<com.craftflowtechnologies.meetingmind.feature.stories.StoryKind>>(emptyList())
    val stories: StateFlow<List<com.craftflowtechnologies.meetingmind.feature.stories.StoryKind>> = _stories.asStateFlow()

    fun loadStories() {
        viewModelScope.launch {
            _stories.value = runCatching {
                com.craftflowtechnologies.meetingmind.feature.stories.StoryBuilder(getApplication(), database).build(identity.value).map { it.kind }
            }.getOrDefault(emptyList())
        }
    }

    fun tick() { _now.value = System.currentTimeMillis(); reload() }

    fun select(day: Long) { _selectedDay.value = TimelineDays.startOfDay(day); reload() }
    fun goToday() = select(System.currentTimeMillis())

    fun shift(step: Int) {
        val d = _selectedDay.value
        select(when (view.value) {
            CalendarView.DAY, CalendarView.AGENDA -> TimelineDays.addDays(d, step)
            CalendarView.WEEK -> TimelineDays.addDays(d, 7 * step)
            CalendarView.MONTH, CalendarView.RIVER -> TimelineDays.addMonths(d, step)
        })
    }

    fun setView(v: CalendarView) = viewModelScope.launch { prefs.setTimelineView(v.name) }
    fun setFocus(f: TodayFocus) { _focus.value = f }

    fun setLayer(layer: TimelineLayer, on: Boolean) = viewModelScope.launch {
        val current = layers.value
        prefs.setTimelineLayers((if (on) current + layer else current - layer).map { it.name }.toSet())
    }

    /**
     * The Timeline's next page. It reveals items already loaded, or reads back just far enough for
     * a full page: one lookup finds the date of the note that fills it, then one read loads the window.
     */
    fun loadMore() {
        val page = _river.value
        if (page.loading || !page.checked) return
        val now = System.currentTimeMillis()
        val loaded = TimelinePaging.riverItems(_items.value, now).size
        if (!TimelinePaging.hasMore(loaded, page)) return
        if (TimelinePaging.nextIsLoaded(loaded, page)) { _river.value = TimelinePaging.next(loaded, page); return }
        _river.value = page.copy(loading = true)
        moreJob = viewModelScope.launch {
            // A failed read leaves the list as it was, with the button back, rather than crashing Home.
            try {
                val p = prefs.preferencesFlow.first()
                val calOn = p.calendarEnabled && calendar.hasPermission()
                val noteDao = database.noteDao()
                val earliest = noteDao.earliestNoteDate()
                val missing = (page.shown + TimelinePaging.PAGE_SIZE - loaded).coerceAtLeast(1)
                val reach = noteDao.noteDateBefore(riverFrom, missing - 1)
                val from = TimelinePaging.olderWindowFrom(riverFrom, reach, earliest)
                val found = timeline.between(from, riverTo(), focusedLayers(), calOn)
                riverFrom = from
                if (view.value == CalendarView.RIVER) _items.value = found
                val loadedNow = TimelinePaging.riverItems(found, now).size
                _river.value = TimelinePaging.next(loadedNow, _river.value.copy(earliest = earliest, windowFrom = from))
            } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("TodayViewModel", "Couldn't load earlier items", e)
            } finally {
                _river.value = _river.value.copy(loading = false)
            }
        }
    }

    private fun riverTo() = TimelineDays.addDays(TimelineDays.startOfDay(System.currentTimeMillis()), TimelinePaging.AHEAD_DAYS + 1)

    fun setCalendarEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setCalendarEnabled(enabled)
        if (enabled) prefs.setCalendarPromptDismissed(true)
        reload()
    }

    fun dismissCalendarPrompt() = viewModelScope.launch { prefs.setCalendarPromptDismissed(true) }

    /** Opens (or makes) the event's note; [onReady] gets its id and the type it was filed as. */
    fun noteForEvent(event: CalendarEvent, onReady: (String, RecordingType) -> Unit) = viewModelScope.launch {
        // A failed database write leaves the tap doing nothing rather than crashing the app.
        val note = runCatching {
            notes.noteForCalendarEvent(event, com.craftflowtechnologies.meetingmind.core.calendar.UpNext.suggestedType(event.title))
        }.onFailure { android.util.Log.w("TodayViewModel", "Couldn't open the event's note", it) }.getOrNull() ?: return@launch
        onReady(note.id, note.workflow)
    }

    /** A note for a day that has nothing yet (morning of that day), opened for writing. */
    fun planNote(day: Long, onCreated: (String) -> Unit) = viewModelScope.launch {
        val at = Calendar.getInstance().apply { timeInMillis = TimelineDays.startOfDay(day); set(Calendar.HOUR_OF_DAY, 9) }.timeInMillis
        runCatching { notes.createNote(eventDate = at, draft = true).id }
            .onSuccess(onCreated)
            .onFailure { android.util.Log.w("TodayViewModel", "Couldn't plan a note", it) }
    }

    fun setAvatar(uri: android.net.Uri) = viewModelScope.launch {
        com.craftflowtechnologies.meetingmind.core.identity.AvatarStore.save(getApplication(), uri)?.let { prefs.setAvatarPath(it) }
    }

    private fun focusedLayers(): Set<TimelineLayer> = when (_focus.value) {
        TodayFocus.ALL -> layers.value
        TodayFocus.FAITH -> layers.value intersect setOf(TimelineLayer.FAITH, TimelineLayer.EVENTS, TimelineLayer.MEMORIES)
        TodayFocus.WORK -> layers.value - TimelineLayer.FAITH
    }

    private fun range(): Pair<Long, Long> {
        val d = _selectedDay.value
        return when (view.value) {
            CalendarView.DAY -> d to TimelineDays.addDays(d, 1)
            CalendarView.WEEK -> TimelineDays.startOfWeek(d).let { it to TimelineDays.addDays(it, 7) }
            CalendarView.MONTH -> TimelineDays.startOfWeek(TimelineDays.startOfMonth(d)).let { it to TimelineDays.addDays(it, 42) }
            CalendarView.AGENDA -> d to TimelineDays.addDays(d, 14)
            CalendarView.RIVER -> riverFrom to riverTo()
        }
    }

    fun reload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            // A failed read (the calendar provider, a closing database) keeps the last good state
            // rather than taking Home down.
            try { load() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
                android.util.Log.w("TodayViewModel", "Couldn't refresh Today", e)
            }
        }
    }

    private suspend fun load() {
        run {
            val p = prefs.preferencesFlow.first()
            val calOn = p.calendarEnabled && calendar.hasPermission()
            val layerSet = focusedLayers()
            val now = System.currentTimeMillis()
            _now.value = now
            val todayStart = TimelineDays.startOfDay(now)

            val (from, to) = range()
            val found = timeline.between(from, to, layerSet, calOn)
            // A Timeline page may have read further back while this ran; don't put the shorter window back.
            val stale = view.value == CalendarView.RIVER && from > riverFrom
            if (!stale) _items.value = found
            if (view.value == CalendarView.RIVER) {
                val earliest = runCatching { database.noteDao().earliestNoteDate() }.getOrNull()
                _river.value = _river.value.copy(earliest = earliest, windowFrom = riverFrom, checked = true)
            }

            // Week strip / month dots.
            val stripFrom = if (view.value == CalendarView.MONTH) from else TimelineDays.startOfWeek(_selectedDay.value)
            val stripTo = if (view.value == CalendarView.MONTH) to else TimelineDays.addDays(stripFrom, 7)
            val stripItems = if (stripFrom == from && stripTo == to) _items.value else timeline.between(stripFrom, stripTo, layerSet, calOn)
            _activity.value = stripItems.groupBy { it.dayKey }.mapValues { (_, list) -> list.map { it.layer }.distinct() }

            val todays = timeline.between(todayStart, TimelineDays.addDays(todayStart, 1), layerSet, calOn)
            _today.value = todays
            _memories.value = if (TimelineLayer.MEMORIES in layerSet) timeline.onThisDay(now) else emptyList()

            // Up next: an event happening now or soon, with prep; else today's latest devotional or note.
            val next = if (calOn) runCatching { calendar.upNext(now) }.getOrDefault(emptyList()).firstOrNull() else null
            _upNext.value = when {
                next != null -> {
                    val recentNotes = database.noteDao().getNotesBetween(TimelineDays.addDays(now, -120), now).map { it.toDomain() }
                    UpNextTile.Event(next, if (next.begin - now < 90 * 60_000L) MeetingPrep.find(next.otherPeople, recentNotes, next.begin) else null)
                }
                else -> todays.lastOrNull { it.kind != ItemKind.EVENT }?.let { UpNextTile.Item(it) } ?: UpNextTile.Nothing
            }

            // Rhythms from the last eight weeks.
            _rhythm.value = Rhythms.dueNow(Rhythms.learn(timeline.recentRecordings(TimelineDays.addDays(now, -56))))
                ?.takeIf { p.identity.allows(it.type) }

            // Week in review: Sunday evening and Monday morning.
            val cal = Calendar.getInstance()
            val showReview = (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY && cal.get(Calendar.HOUR_OF_DAY) >= 17) ||
                (cal.get(Calendar.DAY_OF_WEEK) == Calendar.MONDAY && cal.get(Calendar.HOUR_OF_DAY) < 12)
            val weekItems = timeline.between(TimelineDays.addDays(todayStart, -6), TimelineDays.addDays(todayStart, 1), layerSet, false)
            _weekReview.value = if (showReview) WeekReview.of(weekItems).takeIf { !it.isEmpty } else null

            // Stats: streak of days with something of the person's (faith items when faith-first).
            val streakItems = timeline.between(TimelineDays.addDays(todayStart, -60), TimelineDays.addDays(todayStart, 1), layerSet, false)
                .filter { it.kind != ItemKind.EVENT && (!p.identity.faithFirst || it.layer == TimelineLayer.FAITH) }
            val days = streakItems.map { it.dayKey }.toSet()
            var streak = 0
            var day = todayStart
            if (TimelineDays.key(day) !in days) day = TimelineDays.addDays(day, -1) // today not done yet doesn't break it
            while (TimelineDays.key(day) in days) { streak++; day = TimelineDays.addDays(day, -1) }
            val weekCount = weekItems.count { it.kind == ItemKind.RECORDING || it.kind == ItemKind.NOTE }
            _stats.value = TodayStats(
                streak, weekCount,
                streakLabel = if (streak == 1) "1 day" else "$streak days",
                weekLabel = if (p.identity.faithFirst) "$weekCount this week" else "$weekCount captured",
                faithDays = faithDaysKept(weekItems)
            )
            _contextLine.value = Greetings.contextLine(
                eventsToday = todays.count { it.kind == ItemKind.EVENT && it.end?.let { e -> e > now } != false },
                processing = activeJobs.value.size,
                answeredThisWeek = weekItems.count { it.kind == ItemKind.ANSWERED_PRAYER }
            )
        }
    }

    /** Whether the focus switch is worth showing (more than one space, one of them Faith). */
    fun canSwitchFocus(identity: AppIdentity) = identity.showsFaith && identity.spaces.any { it != NotebookSpace.FAITH && it != NotebookSpace.PERSONAL }
}
