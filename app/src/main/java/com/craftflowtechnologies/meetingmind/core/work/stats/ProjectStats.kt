package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import java.time.LocalDate
import java.time.ZoneId

/** One week of a project's done-vs-scope series. [scope] is what existed at the end of that week. */
data class WeekPoint(val weekStart: LocalDate, val done: Int, val scope: Int)

/** Open tasks held by one owner. [late] counts those past their due date. */
data class OwnerLoad(val ownerId: String?, val name: String, val open: Int, val late: Int)

data class OpenQuestion(val itemId: String, val text: String, val ageDays: Int)

/** A future date that the project is working to: an open task or a DEADLINE item. */
data class Deadline(val id: String, val title: String, val dueAt: Long)

/**
 * Everything the project page, the skyline and the health rules need for one project.
 *
 * - [scope] is every live task in the project (open and done); [done] the done ones; [percent] = done / scope, rounded.
 * - [overdue] is open tasks due before today; [settledButOpen] is commitments the meeting marked COMPLETED or
 *   CANCELLED whose linked task is still open.
 * - [risksBySeverity] always has HIGH, MEDIUM and LOW keys (open risks only).
 * - [openQuestions] are oldest first. [owners] are sorted by open count, most first.
 * - [weekly] is oldest first, ending with the current week.
 * - [recentActivity] counts tasks created or done, and items created, in the last 14 days. The skyline ranks by it.
 */
data class ProjectStats(
    val projectId: String,
    val name: String,
    val status: String,
    val confidential: Boolean,
    val ageDays: Int,
    val scope: Int,
    val done: Int,
    val percent: Int,
    val openTasks: Int,
    val overdue: Int,
    val settledButOpen: Int,
    val decisionsThisWeek: Int,
    val risksBySeverity: Map<String, Int>,
    val openQuestions: List<OpenQuestion>,
    val owners: List<OwnerLoad>,
    val weekly: List<WeekPoint>,
    val nextDeadline: Deadline?,
    val recentActivity: Int
) {
    /** A project with tasks that has not ended. Ended projects leave the skyline. */
    val active: Boolean get() = scope > 0 && status.lowercase() !in ENDED_STATUSES

    companion object {
        val ENDED_STATUSES: Set<String> = setOf("done", "archived", "closed", "finished", "complete", "completed")
    }
}

/** Computes [ProjectStats] for one project from the snapshot's plain rows. Pure: same inputs, same output. */
object ProjectStatsCalculator {
    const val DEFAULT_WEEKS = 6
    /** Window for [ProjectStats.recentActivity]. */
    const val RECENT_DAYS = 14

    /**
     * @param tasks and [items] may hold every project; rows are filtered to [project] here.
     * @param personNames maps person id to name. Owners with no name read as [UNKNOWN_OWNER_LABEL].
     */
    fun compute(
        now: Long,
        zone: ZoneId,
        project: StatProject,
        tasks: List<StatTask>,
        items: List<StatItem>,
        personNames: Map<String, String>,
        weeks: Int = DEFAULT_WEEKS
    ): ProjectStats {
        val today = StatsTime.date(now, zone)
        val todayStart = StatsTime.start(today, zone)
        val weekStart = StatsTime.start(StatsTime.monday(today), zone)
        val recentStart = StatsTime.start(today.minusDays((RECENT_DAYS - 1).toLong()), zone)

        val projectTasks = tasks.filter { it.projectId == project.id }
        val openTasks = projectTasks.filter { it.doneAt == null }
        val scope = projectTasks.size
        val done = scope - openTasks.size
        val percent = if (scope == 0) 0 else Math.round(done * 100.0 / scope).toInt()
        val overdue = openTasks.count { it.dueAt != null && it.dueAt < todayStart }

        val projectItems = items.filter { it.projectId == project.id }
        val taskById = tasks.associateBy { it.id }
        val settledButOpen = projectItems.count { item ->
            val linked = item.taskId?.let { taskById[it] }
            item.kind == ItemKind.COMMITMENT &&
                (item.status == ItemStatus.COMPLETED || item.status == ItemStatus.CANCELLED) &&
                linked != null && linked.doneAt == null
        }

        val risks = projectItems.filter { it.kind == ItemKind.RISK && !it.status.isEnd }
        val risksBySeverity = SEVERITY_ORDER.associateWith { level -> risks.count { it.severityLevel() == level } }

        val openQuestions = projectItems
            .filter { it.kind == ItemKind.QUESTION && !it.status.isEnd }
            .sortedBy { it.createdAt }
            .map { OpenQuestion(it.id, it.text, StatsTime.ageDays(it.createdAt, now, zone)) }

        val owners = openTasks.groupBy { it.ownerId }
            .map { (ownerId, list) ->
                OwnerLoad(
                    ownerId = ownerId,
                    name = when (ownerId) {
                        null -> YOU_LABEL
                        else -> personNames[ownerId] ?: UNKNOWN_OWNER_LABEL
                    },
                    open = list.size,
                    late = list.count { it.dueAt != null && it.dueAt < todayStart }
                )
            }
            .sortedWith(compareByDescending<OwnerLoad> { it.open }.thenBy { it.name })

        val weekly = (weeks.coerceAtLeast(1) - 1 downTo 0).map { back ->
            val ws = StatsTime.monday(today).minusWeeks(back.toLong())
            val wsMs = StatsTime.start(ws, zone)
            val weMs = StatsTime.start(ws.plusWeeks(1), zone)
            WeekPoint(
                weekStart = ws,
                done = projectTasks.count { doneIn(it.doneAt, wsMs, weMs) },
                scope = projectTasks.count { it.createdAt < weMs }
            )
        }

        val deadlines = openTasks.mapNotNull { t -> t.dueAt?.takeIf { it >= todayStart }?.let { Deadline(t.id, t.title, it) } } +
            projectItems.filter { it.kind == ItemKind.DEADLINE && !it.status.isEnd }
                .mapNotNull { i -> i.dueAt?.takeIf { it >= todayStart }?.let { Deadline(i.id, i.text, it) } }

        val recent = projectTasks.count { it.createdAt >= recentStart || (it.doneAt ?: Long.MIN_VALUE) >= recentStart } +
            projectItems.count { it.createdAt >= recentStart }

        return ProjectStats(
            projectId = project.id,
            name = project.name,
            status = project.status,
            confidential = project.confidential,
            ageDays = StatsTime.ageDays(project.createdAt, now, zone),
            scope = scope,
            done = done,
            percent = percent,
            openTasks = openTasks.size,
            overdue = overdue,
            settledButOpen = settledButOpen,
            decisionsThisWeek = projectItems.count { it.kind == ItemKind.DECISION && it.createdAt >= weekStart },
            risksBySeverity = risksBySeverity,
            openQuestions = openQuestions,
            owners = owners,
            weekly = weekly,
            nextDeadline = deadlines.minByOrNull { it.dueAt },
            recentActivity = recent
        )
    }

    internal fun doneIn(doneAt: Long?, fromMs: Long, toMs: Long): Boolean = doneAt != null && doneAt >= fromMs && doneAt < toMs
}
