package com.craftflowtechnologies.meetingmind.core.work.pages

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealthRules
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectStats
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectStatsCalculator
import com.craftflowtechnologies.meetingmind.core.work.stats.SEVERITY_ORDER
import com.craftflowtechnologies.meetingmind.core.work.stats.StatItem
import com.craftflowtechnologies.meetingmind.core.work.stats.StatProject
import com.craftflowtechnologies.meetingmind.core.work.stats.StatTask
import com.craftflowtechnologies.meetingmind.core.work.stats.StatsSnapshot
import com.craftflowtechnologies.meetingmind.core.work.stats.StatsTime
import com.craftflowtechnologies.meetingmind.core.work.stats.UNKNOWN_OWNER_LABEL
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import com.craftflowtechnologies.meetingmind.core.work.stats.YOU_LABEL
import com.craftflowtechnologies.meetingmind.core.work.stats.severityLevel
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** One figure in a metric-tile part. */
data class Tile(val label: String, val value: Int)

/**
 * What a binding returned. Everything here is computed by the app; a page part only shows it.
 * [Rows] is the generic table: every binding can be shown as one (see [asRows]).
 */
sealed interface BoundData {
    data class Health(
        val label: String,
        val reason: String,
        val percent: Int,
        val done: Int,
        val scope: Int,
        val nextDeadline: String?
    ) : BoundData

    data class Tiles(val tiles: List<Tile>) : BoundData
    data class Series(val labels: List<String>, val values: List<Int>) : BoundData
    data class Rows(val columns: List<String>, val rows: List<List<String>>) : BoundData
    data object Empty : BoundData

    /** The same figures as a table: a series becomes label and value rows, tiles become label and value rows. */
    fun asRows(): Rows = when (this) {
        is Rows -> this
        is Tiles -> Rows(listOf("Figure", "Value"), tiles.map { listOf(it.label, it.value.toString()) })
        is Series -> Rows(listOf("Group", "Count"), labels.zip(values) { l, v -> listOf(l, v.toString()) })
        is Health -> Rows(listOf("Health", "Reason"), listOf(listOf(label, reason)))
        Empty -> Rows(emptyList(), emptyList())
    }
}

/**
 * Runs each [Binding] against the app's own data for one project. Reads only. Figures come from the
 * same calculators the project page uses ([ProjectStatsCalculator], [ProjectHealthRules]), so a page
 * and the project screen never disagree.
 */
class BindingResolver(
    private val database: MeetMindDatabase,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis
) {
    /** Everything a prose part may cite for this project, with short labels (words, not figures). */
    suspend fun evidence(projectId: String, now: Long = clock()): List<EvidenceItem> {
        val ctx = context(projectId, now) ?: return emptyList()
        val out = mutableListOf(EvidenceItem("project:$projectId", ctx.project.name))
        ctx.tasks.filter { it.doneAt == null }.take(MAX_EVIDENCE).forEach { out += EvidenceItem("task:${it.id}", it.title) }
        ctx.items.filter { !it.status.isEnd }.take(MAX_EVIDENCE).forEach { out += EvidenceItem("item:${it.id}", it.text) }
        ctx.stats.owners.mapNotNull { it.ownerId }.distinct().forEach { id ->
            ctx.snapshot.personNames[id]?.let { out += EvidenceItem("person:$id", it) }
        }
        // The project's latest notes, with how each starts, so the words can be about what is in them.
        database.workDao().noteIdsInProject(projectId).mapNotNull { database.noteDao().getById(it) }
            .filter { !it.isPrivate && it.deletedAt == null && it.plainText.isNotBlank() }
            .sortedByDescending { it.updatedAt }.take(MAX_NOTE_EVIDENCE)
            .forEach { n -> out += EvidenceItem("note:${n.id}", "Note \"${n.title.ifBlank { "Untitled" }}\": ${n.plainText.replace('\n', ' ').trim().take(NOTE_EXCERPT)}") }
        return out
    }

    /** Runs [binding] with [filter]. [BoundData.Empty] when the project is gone or has nothing for it. */
    suspend fun resolve(projectId: String, binding: Binding, filter: BindingFilter = BindingFilter(), now: Long = clock()): BoundData {
        val ctx = context(projectId, now) ?: return BoundData.Empty
        return when (binding) {
            Binding.PROJECT_HEALTH -> {
                val verdict = ProjectHealthRules.assess(ctx.stats)
                BoundData.Health(
                    label = verdict.health.label,
                    reason = verdict.reason,
                    percent = ctx.stats.percent,
                    done = ctx.stats.done,
                    scope = ctx.stats.scope,
                    nextDeadline = ctx.stats.nextDeadline?.let { "${it.title} · ${dayLabel(it.dueAt)}" }
                )
            }
            Binding.METRICS -> BoundData.Tiles(
                listOf(
                    Tile("Open tasks", ctx.stats.openTasks),
                    Tile("Overdue", ctx.stats.overdue),
                    Tile("Decisions this month", ctx.items.count { it.kind == ItemKind.DECISION && it.createdAt >= ctx.monthStart }),
                    Tile("Meetings", ctx.meetingTimes.size)
                )
            )
            Binding.TASKS_BY_OWNER -> series(ctx.stats.owners.map { it.name to it.open })
            Binding.TASKS_BY_STATUS -> BoundData.Series(
                listOf("Open", "Overdue", "Done"),
                listOf(ctx.stats.openTasks - ctx.stats.overdue, ctx.stats.overdue, ctx.stats.done)
            )
            Binding.TASKS_DONE_PER_WEEK -> BoundData.Series(
                ctx.stats.weekly.map { weekLabel(it.weekStart.atStartOfDay(zone).toInstant().toEpochMilli()) },
                ctx.stats.weekly.map { it.done }
            )
            Binding.MEETINGS_PER_WEEK -> BoundData.Series(
                ctx.stats.weekly.map { weekLabel(StatsTime.start(it.weekStart, zone)) },
                ctx.stats.weekly.map { w ->
                    val from = StatsTime.start(w.weekStart, zone)
                    val to = StatsTime.start(w.weekStart.plusWeeks(1), zone)
                    ctx.meetingTimes.values.count { it in from until to }
                }
            )
            Binding.OPEN_TASKS -> openTasks(ctx, filter)
            Binding.DECISIONS -> decisions(ctx, filter)
            Binding.OPEN_RISKS -> risks(ctx)
            Binding.TIMELINE -> timeline(ctx)
            Binding.PEOPLE_LOAD -> BoundData.Rows(
                listOf("Person", "Open", "Late"),
                ctx.stats.owners.map { listOf(it.name, it.open.toString(), it.late.toString()) }
            )
        }
    }

    private fun series(pairs: List<Pair<String, Int>>): BoundData =
        if (pairs.isEmpty()) BoundData.Empty else BoundData.Series(pairs.map { it.first }, pairs.map { it.second })

    private fun openTasks(ctx: Ctx, filter: BindingFilter): BoundData {
        val rows = ctx.tasks
            .filter { it.doneAt == null }
            .filter { t ->
                when (filter.window) {
                    PageWindow.OVERDUE -> t.dueAt != null && t.dueAt < ctx.todayStart
                    PageWindow.DUE_THIS_WEEK -> t.dueAt != null && t.dueAt >= ctx.todayStart && t.dueAt < ctx.weekEnd
                    PageWindow.ALL, PageWindow.LAST_4_WEEKS -> true
                }
            }
            .filter { filter.ownerName == null || ctx.ownerName(it.ownerId) == filter.ownerName }
            .sortedWith(compareBy<StatTask> { it.dueAt == null }.thenBy { it.dueAt ?: 0L }.thenBy { it.title })
            .map { listOf(it.title, ctx.ownerName(it.ownerId), it.dueAt?.let(::dayLabel) ?: "No date") }
        return if (rows.isEmpty()) BoundData.Empty else BoundData.Rows(listOf("Task", "Owner", "Due"), rows)
    }

    private fun decisions(ctx: Ctx, filter: BindingFilter): BoundData {
        val since = ctx.now - LAST_WINDOW_MS
        val rows = ctx.items
            .filter { it.kind == ItemKind.DECISION }
            .filter { filter.window != PageWindow.LAST_4_WEEKS || it.createdAt >= since }
            .sortedByDescending { it.createdAt }
            .map { d ->
                listOf(dayLabel(d.createdAt), d.text, d.supersedesId?.let { ctx.itemText[it] }.orEmpty())
            }
        return if (rows.isEmpty()) BoundData.Empty else BoundData.Rows(listOf("Date", "Decision", "Replaces"), rows)
    }

    private fun risks(ctx: Ctx): BoundData {
        val rows = ctx.items
            .filter { (it.kind == ItemKind.RISK || it.kind == ItemKind.QUESTION) && !it.status.isEnd }
            .sortedWith(compareBy<StatItem> { SEVERITY_ORDER.indexOf(it.severityLevel()) }.thenBy { it.createdAt })
            .map { listOf(if (it.kind == ItemKind.RISK) "Risk" else "Question", it.severityLevel(), it.text, ctx.ownerName(it.ownerId)) }
        return if (rows.isEmpty()) BoundData.Empty else BoundData.Rows(listOf("Kind", "Severity", "What", "Owner"), rows)
    }

    private fun timeline(ctx: Ctx): BoundData {
        val deadlines = ctx.items
            .filter { it.kind == ItemKind.DEADLINE && !it.status.isEnd && it.dueAt != null }
            .map { (it.dueAt ?: 0L) to it.text }
        val decisions = ctx.items.filter { it.kind == ItemKind.DECISION }.map { it.createdAt to it.text }
        val rows = (deadlines + decisions)
            .sortedBy { it.first }
            .take(MAX_TIMELINE)
            .map { listOf(dayLabel(it.first), it.second) }
        return if (rows.isEmpty()) BoundData.Empty else BoundData.Rows(listOf("Date", "Milestone"), rows)
    }

    /** One pass over Room for a project: the snapshot, the project's rows and the time-of-day helpers. */
    private class Ctx(
        val snapshot: StatsSnapshot,
        val project: StatProject,
        val stats: ProjectStats,
        val now: Long,
        val zone: ZoneId,
        val meetingTimes: Map<String, Long>
    ) {
        val tasks: List<StatTask> = snapshot.tasks.filter { it.projectId == project.id }
        val items: List<StatItem> = snapshot.items.filter { it.projectId == project.id }
        val itemText: Map<String, String> = snapshot.items.associate { it.id to it.text }
        val today = StatsTime.date(now, zone)
        val todayStart = StatsTime.start(today, zone)
        val weekEnd = StatsTime.start(today.plusDays(7), zone)
        val monthStart = StatsTime.start(today.withDayOfMonth(1), zone)

        fun ownerName(ownerId: String?): String = when (ownerId) {
            null -> YOU_LABEL
            else -> snapshot.personNames[ownerId] ?: UNKNOWN_OWNER_LABEL
        }
    }

    private suspend fun context(projectId: String, now: Long): Ctx? {
        val snapshot = WorkStatsRepository(database, zone) { now }.snapshot(now)
        val project = snapshot.projects.firstOrNull { it.id == projectId } ?: return null
        val stats = ProjectStatsCalculator.compute(now, zone, project, snapshot.tasks, snapshot.items, snapshot.personNames)
        val linked = database.itemDao().allLive().filter { it.projectId == projectId }.mapNotNull { it.meetingId }.toSet()
        val meetingTimes = snapshot.meetings.filter { it.id in linked }.associate { it.id to it.startMs }
        return Ctx(snapshot, project, stats, now, zone, meetingTimes)
    }

    private fun dayLabel(ms: Long): String = DAY_FMT.format(StatsTime.date(ms, zone))

    private fun weekLabel(startMs: Long): String = DAY_FMT.format(StatsTime.date(startMs, zone))

    companion object {
        const val MAX_EVIDENCE = 60
        const val MAX_NOTE_EVIDENCE = 8
        const val NOTE_EXCERPT = 280
        const val MAX_TIMELINE = 20
        const val LAST_WINDOW_MS = 28L * 24 * 60 * 60 * 1000
        private val DAY_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    }
}
