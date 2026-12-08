package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import java.time.LocalDate
import java.time.ZoneId

/** A project's progress across the week: [before] is its percent at Monday's start, [after] its percent now. */
data class ProjectProgress(
    val projectId: String,
    val name: String,
    val confidential: Boolean,
    val before: Int,
    val after: Int
) {
    val gain: Int get() = after - before
}

data class WrapDecision(val itemId: String, val text: String, val projectId: String?, val replaces: String?, val at: Long)

/**
 * The Friday wrap for the week that starts on [weekStart] (Monday) and runs to now.
 *
 * - [done] / [doneLastWeek]: tasks done in each week, across Work projects.
 * - [meetingMinutes]: summed durations of READY recordings this week. [otherMinutes] is the tracked
 *   total minus that, or null when no tracked total was given.
 * - [overdueTrend]: overdue project tasks at the end of Monday to Friday, five values, oldest first.
 *   A task counts as overdue on a day if it was due before that day and not done by its end.
 * - [projects] are sorted by gain, most first. Projects with no tasks are left out.
 */
data class WeekWrap(
    val weekStart: LocalDate,
    val done: Int,
    val doneLastWeek: Int,
    val meetingMinutes: Int,
    val otherMinutes: Int?,
    val projects: List<ProjectProgress>,
    val overdueTrend: List<Int>,
    val decisions: List<WrapDecision>
) {
    val doneDelta: Int get() = done - doneLastWeek
}

object WeekWrapBuilder {
    fun build(
        now: Long,
        zone: ZoneId,
        projects: List<StatProject>,
        tasks: List<StatTask>,
        items: List<StatItem>,
        meetings: List<StatMeeting>,
        trackedMinutes: Int? = null
    ): WeekWrap {
        val today = StatsTime.date(now, zone)
        val monday = StatsTime.monday(today)
        val weekStartMs = StatsTime.start(monday, zone)
        val lastWeekStartMs = StatsTime.start(monday.minusWeeks(1), zone)
        val projectIds = projects.map { it.id }.toSet()
        val workTasks = tasks.filter { it.projectId in projectIds }

        val done = workTasks.count { it.doneAt != null && it.doneAt >= weekStartMs && it.doneAt <= now }
        val doneLastWeek = workTasks.count { it.doneAt != null && it.doneAt >= lastWeekStartMs && it.doneAt < weekStartMs }

        val meetingMinutes = meetings
            .filter { it.startMs >= weekStartMs && it.startMs <= now }
            .sumOf { it.durationMs / 60_000L }
            .toInt()
        val otherMinutes = trackedMinutes?.let { (it - meetingMinutes).coerceAtLeast(0) }

        val progress = projects.mapNotNull { p ->
            val mine = workTasks.filter { it.projectId == p.id }
            if (mine.isEmpty()) null
            else ProjectProgress(
                projectId = p.id,
                name = p.name,
                confidential = p.confidential,
                before = percentAsOf(mine, weekStartMs),
                after = percentAsOf(mine, now + 1)
            )
        }.sortedWith(compareByDescending<ProjectProgress> { it.gain }.thenBy { it.name })

        val overdueTrend = (0..4).map { offset ->
            val dayStart = StatsTime.start(monday.plusDays(offset.toLong()), zone)
            val dayEnd = StatsTime.start(monday.plusDays(offset.toLong() + 1), zone)
            workTasks.count { t ->
                t.dueAt != null && t.dueAt < dayStart && t.createdAt < dayEnd &&
                    (t.doneAt == null || t.doneAt >= dayEnd)
            }
        }

        val itemById = items.associateBy { it.id }
        val decisions = items
            .filter { it.kind == ItemKind.DECISION && it.createdAt >= weekStartMs && it.createdAt <= now }
            .sortedBy { it.createdAt }
            .map { WrapDecision(it.id, it.text, it.projectId, it.supersedesId?.let { id -> itemById[id]?.text }, it.createdAt) }

        return WeekWrap(monday, done, doneLastWeek, meetingMinutes, otherMinutes, progress, overdueTrend, decisions)
    }

    /** Percent done among tasks created before [atMs], counting only those done before [atMs]. */
    private fun percentAsOf(tasks: List<StatTask>, atMs: Long): Int {
        val scope = tasks.count { it.createdAt < atMs }
        if (scope == 0) return 0
        val done = tasks.count { it.createdAt < atMs && it.doneAt != null && it.doneAt < atMs }
        return Math.round(done * 100.0 / scope).toInt()
    }
}
