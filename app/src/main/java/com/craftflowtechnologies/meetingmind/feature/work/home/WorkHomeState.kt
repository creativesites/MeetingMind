package com.craftflowtechnologies.meetingmind.feature.work.home

import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents
import com.craftflowtechnologies.meetingmind.core.work.stats.BusyInterval
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteAction
import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.SkylineTower
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import com.craftflowtechnologies.meetingmind.feature.work.WorkSegment
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Where the Work home reads its figures from. [RepoWorkHomeData] is the real one; tests pass a fake. Every call
 * may throw; [WorkHomeViewModel] keeps the other sections when one of them fails.
 */
interface WorkHomeData {
    suspend fun skyline(now: Long): List<SkylineTower>
    suspend fun streak(now: Long): Streak
    suspend fun momentum(now: Long): Momentum
    suspend fun bytes(now: Long): List<WorkByte>
    /** Calendar events overlapping [from]..[to], soonest first. */
    suspend fun events(from: Long, to: Long): List<CalendarEvent>
    fun canReadCalendar(): Boolean
}

/** The real source: [WorkStatsRepository] for the figures, the phone's calendar for meetings. */
class RepoWorkHomeData(private val stats: WorkStatsRepository, private val calendar: CalendarEvents) : WorkHomeData {
    override suspend fun skyline(now: Long) = stats.skyline(now)
    override suspend fun streak(now: Long) = stats.streak(now)
    override suspend fun momentum(now: Long) = stats.momentum(now)

    /** Bytes that look ahead (the focus check) need the next few days of meetings as busy time. */
    override suspend fun bytes(now: Long): List<WorkByte> {
        val busy = calendar.between(now, now + LOOKAHEAD_MS)
            .filter { !it.allDay }
            .map { BusyInterval(it.begin, it.end) }
        return stats.bytes(busy, now)
    }

    override suspend fun events(from: Long, to: Long) = calendar.between(from, to)
    override fun canReadCalendar() = calendar.hasPermission()

    private companion object { const val LOOKAHEAD_MS = 3 * 86_400_000L }
}

/** Everything the Work home shows from the stats and the calendar. [loaded] is false until the first load ends. */
data class WorkHomeStats(
    val loaded: Boolean = false,
    val towers: List<SkylineTower> = emptyList(),
    val streak: Streak = Streak(0, null),
    val momentum: Momentum? = null,
    val bytes: List<WorkByte> = emptyList(),
    /** The next seven days of meetings, one entry per day that has any. */
    val week: List<AgendaDay> = emptyList(),
    val calendarGranted: Boolean = false
)

/** Where a Byte's button leads. The screen maps each target to a pane or a route. */
sealed interface ByteTarget {
    data class Project(val id: String) : ByteTarget
    data class Pane(val segment: WorkSegment) : ByteTarget
    data object Waiting : ByteTarget
    data object Scheduler : ByteTarget
}

/** The pure rules of the Work home, unit-tested on the JVM. */
object WorkHomeState {
    /** Where a Byte's action leads: the tasks, decisions or project it talks about, or the scheduler for a focus gap. */
    fun targetOf(byte: WorkByte): ByteTarget = when (byte.action) {
        ByteAction.DRAFT_MESSAGE -> ByteTarget.Waiting
        ByteAction.MAKE_TASK, ByteAction.OPEN_TASK -> ByteTarget.Pane(WorkSegment.TASKS)
        ByteAction.TIDY_PROJECT, ByteAction.OPEN_PROJECT ->
            byte.projectId?.let { ByteTarget.Project(it) } ?: ByteTarget.Pane(WorkSegment.PROJECTS)
        ByteAction.OPEN_DECISION -> ByteTarget.Pane(WorkSegment.DECISIONS)
        ByteAction.FIND_FOCUS -> ByteTarget.Scheduler
    }

    /**
     * The (id, name) of the project a meeting belongs to: the one whose name appears in the meeting's title (case ignored). With
     * more than one match the longest name wins, so "Acme Billing" beats "Acme". Names shorter than three letters
     * never match, so a project called "AI" does not claim every meeting with "ai" in it.
     */
    fun projectFor(title: String, projects: List<Pair<String, String>>): Pair<String, String>? {
        val t = title.lowercase()
        return projects
            .filter { (_, name) -> name.trim().length >= MIN_MATCH && t.contains(name.trim().lowercase()) }
            .maxByOrNull { (_, name) -> name.trim().length }
    }

    private const val MIN_MATCH = 3

    /**
     * Seven days from [startDay], each with the meetings that begin on it, soonest first. Days with nothing on them
     * are left out, so the calendar tab lists only what is there.
     */
    fun agenda(events: List<CalendarEvent>, zone: ZoneId, startDay: LocalDate, days: Int = 7): List<AgendaDay> {
        val last = startDay.plusDays(days.toLong())
        return events
            .map { it to dayOf(it.begin, zone) }
            .filter { (_, d) -> !d.isBefore(startDay) && d.isBefore(last) }
            .groupBy({ it.second }, { it.first })
            .map { (day, list) -> AgendaDay(day, list.sortedBy { it.begin }) }
            .sortedBy { it.date }
    }

    private fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
}

/** One day of the calendar tab. */
data class AgendaDay(val date: LocalDate, val events: List<CalendarEvent>)

/** Loads the Work home figures. Each source is read on its own, so one failing leaves the rest on screen. */
internal suspend fun loadWorkHome(data: WorkHomeData, now: Long, zone: ZoneId, previous: WorkHomeStats): WorkHomeStats {
    val startDay = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val startMs = startDay.atStartOfDay(zone).toInstant().toEpochMilli()
    val granted = runCatching { data.canReadCalendar() }.getOrDefault(false)
    return WorkHomeStats(
        loaded = true,
        towers = safely(previous.towers) { data.skyline(now) },
        streak = safely(previous.streak) { data.streak(now) },
        momentum = safely(previous.momentum) { data.momentum(now) },
        bytes = safely(previous.bytes) { data.bytes(now) },
        week = if (granted) safely(previous.week) {
            WorkHomeState.agenda(data.events(startMs, startMs + 7 * 86_400_000L), zone, startDay)
        } else emptyList(),
        calendarGranted = granted
    )
}

private inline fun <T> safely(fallback: T, block: () -> T): T =
    try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { fallback }
