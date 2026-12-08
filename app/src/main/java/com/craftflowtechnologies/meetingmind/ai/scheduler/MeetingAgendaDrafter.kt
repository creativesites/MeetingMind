package com.craftflowtechnologies.meetingmind.ai.scheduler

import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity

/**
 * Builds the agenda for a meeting about a project from what is still open in it: unanswered
 * questions, live risks and overdue tasks. Deterministic, so the same project always gives the same
 * agenda, and it never leaves the phone.
 *
 * Ranking: each candidate scores its age in days, plus a weight for its kind and severity. A
 * HIGH risk outranks an old question; an overdue task sits between them.
 */
object MeetingAgendaDrafter {

    private const val DAY_MS = 86_400_000L
    private const val MAX_LINES = 3

    /** One agenda line, with the reason it was chosen. */
    data class AgendaLine(val text: String, val score: Long, val source: Source)

    enum class Source { RISK, OVERDUE_TASK, QUESTION }

    data class Agenda(val lines: List<AgendaLine>) {
        val isEmpty: Boolean get() = lines.isEmpty()

        /** Numbered lines, as they appear in the agenda and in the calendar invite. */
        fun numbered(): String = lines.mapIndexed { i, l -> "${i + 1}. ${l.text}" }.joinToString("\n")
    }

    /**
     * The top [limit] items for [projectId] at [now]. [items] and [tasks] may hold anything; only the
     * project's live ones are used.
     */
    fun draft(
        projectId: String,
        items: List<ItemEntity>,
        tasks: List<TaskEntity>,
        now: Long,
        limit: Int = MAX_LINES,
    ): Agenda {
        val candidates = mutableListOf<AgendaLine>()

        items.asSequence()
            .filter { it.projectId == projectId && it.deletedAt == null }
            .forEach { item ->
                val days = daysSince(item.createdAt, now)
                when {
                    item.kind == "QUESTION" && item.status == "OPEN" ->
                        candidates += AgendaLine("${item.text.trim()} (open $days days)", days.toLong(), Source.QUESTION)
                    item.kind == "RISK" && item.status != "CLOSED" -> {
                        val weight = when (item.severity) { "HIGH" -> 30L; "MEDIUM" -> 15L; else -> 5L }
                        candidates += AgendaLine("Risk: ${item.text.trim()} (open $days days)", days + weight, Source.RISK)
                    }
                }
            }

        tasks.asSequence()
            .filter { it.listId == projectId && it.deletedAt == null && it.doneAt == null }
            .filter { it.dueAt != null && it.dueAt < now }
            .forEach { task ->
                val overdue = daysSince(task.dueAt!!, now)
                candidates += AgendaLine("${task.title.trim()} (overdue $overdue days)", overdue + 10L, Source.OVERDUE_TASK)
            }

        val lines = candidates
            .filter { it.text.isNotBlank() }
            .sortedWith(compareByDescending<AgendaLine> { it.score }.thenBy { it.text })
            .take(limit)
        return Agenda(lines)
    }

    /** The calendar invite's description: the agenda under a heading, or a plain line when there is none. */
    fun description(agenda: Agenda, projectName: String?): String {
        val heading = projectName?.takeIf { it.isNotBlank() }?.let { "Agenda from $it" } ?: "Agenda"
        return if (agenda.isEmpty) "$heading: nothing open to cover yet." else "$heading\n${agenda.numbered()}"
    }

    private fun daysSince(at: Long, now: Long): Int = maxOf(0L, (now - at) / DAY_MS).toInt()
}
