package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

enum class ByteKind { COMMITMENT, RISK, DRIFTING, DECISION, UNBLOCKED, FOCUS }

/** What the Byte's button does. The UI maps these to screens; the builder only chooses them. */
enum class ByteAction { DRAFT_MESSAGE, MAKE_TASK, TIDY_PROJECT, OPEN_PROJECT, OPEN_DECISION, OPEN_TASK, FIND_FOCUS }

data class ByteBar(val label: String, val value: Int)

/**
 * One short, deterministic card for Work home's Bytes row. [id] is stable for the same source, so a
 * dismissed Byte stays dismissed. [at] orders Bytes of the same kind, newest first.
 */
data class WorkByte(
    val id: String,
    val kind: ByteKind,
    val projectId: String?,
    val kicker: String,
    val label: String,
    val headline: String,
    val why: String,
    val bars: List<ByteBar>,
    val sourceLabel: String,
    val actionLabel: String,
    val action: ByteAction,
    val at: Long
)

/**
 * Builds up to [MAX_BYTES] Bytes from plain data. Sources, in the order they are ranked:
 *
 * 1. COMMITMENT: your own open commitments due within 3 days, or overdue ("YOU PROMISED").
 * 2. RISK: open HIGH risks raised in the last 3 days ("NEEDS A FIX").
 * 3. DRIFTING: projects whose [ProjectHealthRules] verdict is DRIFTING ("DRIFTING").
 * 4. DECISION: decisions made in the last 7 days; "It replaces …" when they supersede one ("NEW DECISION").
 * 5. UNBLOCKED: tasks done in the last 2 days that a DEPENDENCY item is still waiting on ("UNBLOCKED").
 * 6. FOCUS: the first of the next 2 days with no free stretch of [FOCUS_MIN_MINUTES] between 09:00 and 18:00
 *    in the [busy] intervals ("NO FOCUS TIME").
 *
 * Ranking is by kind, then by the order each source is listed in, which is newest first for items.
 */
object BytesBuilder {
    const val MAX_BYTES = 8
    const val DECISION_WINDOW_DAYS = 7
    const val RISK_WINDOW_DAYS = 3
    const val DONE_WINDOW_DAYS = 2
    const val COMMITMENT_WINDOW_DAYS = 3
    const val FOCUS_MIN_MINUTES = 60
    const val WORK_START_HOUR = 9
    const val WORK_END_HOUR = 18

    fun build(
        now: Long,
        zone: ZoneId,
        projects: List<ProjectStats>,
        tasks: List<StatTask>,
        items: List<StatItem>,
        busy: List<BusyInterval>
    ): List<WorkByte> {
        val today = StatsTime.date(now, zone)
        val todayStart = StatsTime.start(today, zone)
        val projectName = projects.associate { it.projectId to it.name }
        val itemById = items.associateBy { it.id }
        val out = mutableListOf<WorkByte>()

        items.filter { it.kind == ItemKind.COMMITMENT && it.direction == Direction.MINE && it.status == ItemStatus.OPEN }
            .filter { it.dueAt != null && it.dueAt < StatsTime.start(today.plusDays(COMMITMENT_WINDOW_DAYS.toLong()), zone) }
            .sortedBy { it.dueAt }
            .forEach { c ->
                val due = c.dueAt ?: return@forEach
                val daysLeft = StatsTime.daysBetween(today, StatsTime.date(due, zone))
                val why = when {
                    due < todayStart -> "It is overdue."
                    daysLeft == 0 -> "It is due today."
                    else -> "It is due in ${plural(daysLeft, "day")}."
                }
                out += WorkByte(
                    id = "promise:${c.id}", kind = ByteKind.COMMITMENT, projectId = c.projectId,
                    kicker = c.projectId?.let { projectName[it] } ?: YOU_LABEL,
                    label = "YOU PROMISED",
                    headline = "You said you'd ${lowerFirst(c.text)}.",
                    why = why, bars = emptyList(), sourceLabel = "Your commitments",
                    actionLabel = "Draft the message", action = ByteAction.DRAFT_MESSAGE, at = due
                )
            }

        items.filter {
            it.kind == ItemKind.RISK && !it.status.isEnd && it.severityLevel() == "HIGH" &&
                it.createdAt >= StatsTime.start(today.minusDays(RISK_WINDOW_DAYS.toLong()), zone)
        }.sortedByDescending { it.createdAt }.forEach { r ->
            out += WorkByte(
                id = "risk:${r.id}", kind = ByteKind.RISK, projectId = r.projectId,
                kicker = r.projectId?.let { projectName[it] } ?: YOU_LABEL,
                label = "NEEDS A FIX",
                headline = r.text,
                why = "High risk, raised ${ago(r.createdAt, now, zone)}.",
                bars = emptyList(), sourceLabel = "Risks",
                actionLabel = "Make it a task", action = ByteAction.MAKE_TASK, at = r.createdAt
            )
        }

        projects.filter { it.active && ProjectHealthRules.assess(it).health == ProjectHealth.DRIFTING }.forEach { p ->
            val verdict = ProjectHealthRules.assess(p)
            val tidy = p.settledButOpen > 0
            out += WorkByte(
                id = "drift:${p.projectId}", kind = ByteKind.DRIFTING, projectId = p.projectId,
                kicker = p.name,
                label = "DRIFTING",
                headline = verdict.reason,
                why = "${p.done} of ${p.scope} tasks done, ${p.percent}%.",
                bars = listOf(ByteBar("Open", p.openTasks), ByteBar("Settled", p.settledButOpen), ByteBar("Done", p.done)),
                sourceLabel = "Project status",
                actionLabel = if (tidy) "Review and close them" else "Open the project",
                action = if (tidy) ByteAction.TIDY_PROJECT else ByteAction.OPEN_PROJECT,
                at = now
            )
        }

        items.filter {
            it.kind == ItemKind.DECISION && it.status != ItemStatus.REVERSED &&
                it.createdAt >= StatsTime.start(today.minusDays((DECISION_WINDOW_DAYS - 1).toLong()), zone)
        }.sortedByDescending { it.createdAt }.forEach { d ->
            val replaced = d.supersedesId?.let { itemById[it] }
            out += WorkByte(
                id = "decision:${d.id}", kind = ByteKind.DECISION, projectId = d.projectId,
                kicker = d.projectId?.let { projectName[it] } ?: YOU_LABEL,
                label = "NEW DECISION",
                headline = d.text,
                why = if (replaced != null) "It replaces: ${replaced.text}" else "Made ${ago(d.createdAt, now, zone)}.",
                bars = emptyList(), sourceLabel = "Decision log",
                actionLabel = "See the decision", action = ByteAction.OPEN_DECISION, at = d.createdAt
            )
        }

        val doneSince = StatsTime.start(today.minusDays((DONE_WINDOW_DAYS - 1).toLong()), zone)
        tasks.filter { it.doneAt != null && it.doneAt >= doneSince }
            .mapNotNull { t ->
                val waiting = items.count { it.kind == ItemKind.DEPENDENCY && it.taskId == t.id && !it.status.isEnd }
                if (waiting == 0) null else t to waiting
            }
            .sortedByDescending { it.first.doneAt }
            .forEach { (t, waiting) ->
                out += WorkByte(
                    id = "unblock:${t.id}", kind = ByteKind.UNBLOCKED, projectId = t.projectId,
                    kicker = t.projectId?.let { projectName[it] } ?: YOU_LABEL,
                    label = "UNBLOCKED",
                    headline = "${t.title} is done, so ${plural(waiting, "task", "tasks")} can move.",
                    why = "Those are waiting on it.",
                    bars = emptyList(), sourceLabel = "Task done",
                    actionLabel = "See what's waiting", action = ByteAction.OPEN_TASK, at = t.doneAt ?: now
                )
            }

        focusByte(now, zone, busy)?.let { out += it }

        return out.sortedBy { rank(it.kind) }.take(MAX_BYTES)
    }

    /** The first of the next two days with no free stretch of [FOCUS_MIN_MINUTES] inside working hours. */
    private fun focusByte(now: Long, zone: ZoneId, busy: List<BusyInterval>): WorkByte? {
        val today = StatsTime.date(now, zone)
        for (offset in 1..2) {
            val day = today.plusDays(offset.toLong())
            val windowStart = day.atTime(WORK_START_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
            val windowEnd = day.atTime(WORK_END_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
            val clipped = busy
                .map { it.startMs.coerceAtLeast(windowStart) to it.endMs.coerceAtMost(windowEnd) }
                .filter { (s, e) -> e > s }
                .sortedBy { it.first }
            val merged = mutableListOf<Pair<Long, Long>>()
            for ((s, e) in clipped) {
                val last = merged.lastOrNull()
                if (last != null && s <= last.second) merged[merged.lastIndex] = last.first to maxOf(last.second, e)
                else merged += s to e
            }
            val busyMs = merged.sumOf { it.second - it.first }
            val gaps = mutableListOf<Long>()
            var cursor = windowStart
            for ((s, e) in merged) { gaps += s - cursor; cursor = e }
            gaps += windowEnd - cursor
            val longestMin = (gaps.maxOrNull() ?: 0L) / 60_000L
            if (longestMin >= FOCUS_MIN_MINUTES) continue

            val whenWord = if (offset == 1) "Tomorrow" else day.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
            return WorkByte(
                id = "focus:$day", kind = ByteKind.FOCUS, projectId = null,
                kicker = "Calendar",
                label = "NO FOCUS TIME",
                headline = "$whenWord has no focus time.",
                why = "The longest free stretch between ${WORK_START_HOUR}:00 and ${WORK_END_HOUR}:00 is ${longestMin} min.",
                bars = listOf(ByteBar("Meet", Math.round(busyMs / 3_600_000.0).toInt()), ByteBar("Focus", (longestMin / 60).toInt())),
                sourceLabel = "Your calendar",
                actionLabel = "Find focus time", action = ByteAction.FIND_FOCUS, at = windowStart
            )
        }
        return null
    }

    private fun rank(kind: ByteKind): Int = when (kind) {
        ByteKind.COMMITMENT -> 0
        ByteKind.RISK -> 1
        ByteKind.DRIFTING -> 2
        ByteKind.DECISION -> 3
        ByteKind.UNBLOCKED -> 4
        ByteKind.FOCUS -> 5
    }

    private fun lowerFirst(text: String): String =
        if (text.length > 1 && text[1].isUpperCase()) text else text.replaceFirstChar { it.lowercase(Locale.ENGLISH) }

    private fun ago(at: Long, now: Long, zone: ZoneId): String = when (val days = StatsTime.ageDays(at, now, zone)) {
        0 -> "today"
        1 -> "yesterday"
        else -> "$days days ago"
    }
}
