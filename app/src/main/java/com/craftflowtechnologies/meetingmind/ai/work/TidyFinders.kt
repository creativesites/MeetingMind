package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealthRules
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Plain inputs for Tidy's deterministic finders. [ProjectTidier] maps Room rows into these; the
 * tests build them by hand. Nothing here reads the database, the clock or the network.
 */

data class TidyProject(val id: String, val name: String, val confidential: Boolean)

data class TidyTask(
    val id: String,
    val title: String,
    val ownerName: String?,
    val dueAt: Long?,
    val doneAt: Long?,
    val createdAt: Long,
    val projectId: String?
)

/** A durable item. [meetingTitle] is what the person sees as the source of a change. */
data class TidyItem(
    val id: String,
    val kind: ItemKind,
    val status: ItemStatus,
    val text: String,
    val projectId: String?,
    val meetingId: String?,
    val meetingTitle: String?,
    val taskId: String?,
    val createdAt: Long
)

/** A note that is not filed anywhere yet, with its text, so the finder can see whether it mentions the project. */
data class TidyNote(val id: String, val title: String, val plainText: String)

data class TidyInput(
    val now: Long,
    val zone: ZoneId,
    val project: TidyProject,
    val tasks: List<TidyTask>,
    val items: List<TidyItem>,
    val unfiledNotes: List<TidyNote>
)

/**
 * The five deterministic finders. Each one returns Changes whose ids and sources already name real
 * rows, so nothing here needs a model. A finder that finds nothing returns an empty list.
 *
 * - [duplicates]: open tasks in the project with the same title once case and punctuation are ignored.
 *   The earliest one is kept.
 * - [settledButOpen]: a commitment a meeting marked completed or cancelled, whose task is still open.
 * - [staleQuestions]: an open question at least [ProjectHealthRules.STALE_QUESTION_DAYS] days old. Proposes
 *   a task to chase it, because closing a question nobody answered would be a guess.
 * - [overdue]: open tasks due before today. Proposes the next working day.
 * - [unfiledMentions]: unfiled notes whose title or text names the project.
 */
object TidyFinders {
    const val MAX_UNFILED_NOTES = 10
    private const val DAY_MS = 86_400_000L

    fun all(input: TidyInput): List<Change> =
        settledButOpen(input) + duplicates(input) + overdue(input) + staleQuestions(input) + unfiledMentions(input)

    fun duplicates(input: TidyInput): List<Change> {
        val openHere = input.tasks.filter { it.doneAt == null && it.projectId == input.project.id }
        return openHere
            .groupBy { normalize(it.title) }
            .filter { (key, group) -> key.isNotEmpty() && group.size >= 2 }
            .values
            .map { group ->
                val ordered = group.sortedWith(compareBy<TidyTask> { it.createdAt }.thenBy { it.id })
                val keep = ordered.first()
                val merge = ordered.drop(1)
                Change.MergeTasks(
                    id = "tidy-merge-${keep.id}",
                    label = "Merge ${merge.size} copy of “${keep.title}” into one task",
                    source = ChangeSource(label = "Same title written ${group.size} times"),
                    keepId = keep.id,
                    mergeIds = merge.map { it.id }
                )
            }
    }

    fun settledButOpen(input: TidyInput): List<Change> {
        val open = input.tasks.filter { it.doneAt == null && it.projectId == input.project.id }.associateBy { it.id }
        return input.items
            .filter { it.kind == ItemKind.COMMITMENT && it.projectId == input.project.id }
            .filter { it.status == ItemStatus.COMPLETED || it.status == ItemStatus.CANCELLED }
            .mapNotNull { item -> item.taskId?.let { open[it] }?.let { task -> item to task } }
            .distinctBy { (_, task) -> task.id }
            .map { (item, task) ->
                val where = item.meetingTitle?.takeIf { it.isNotBlank() } ?: "a meeting"
                Change.CloseTasks(
                    id = "tidy-close-${task.id}",
                    label = "Close “${task.title}”",
                    source = ChangeSource(label = "Settled in $where", meetingId = item.meetingId, itemId = item.id),
                    taskIds = listOf(task.id),
                    reason = "Settled in a meeting: ${item.text}".take(200)
                )
            }
    }

    fun overdue(input: TidyInput): List<Change> {
        val todayStart = startOfDay(input.now, input.zone)
        val due = nextWorkingDayStart(input.now, input.zone)
        return input.tasks
            .filter { it.doneAt == null && it.projectId == input.project.id && it.dueAt != null && it.dueAt < todayStart }
            .map { task ->
                Change.UpdateTask(
                    id = "tidy-date-${task.id}",
                    label = "Move “${task.title}” to ${dayLabel(due, input.zone)}",
                    source = ChangeSource(label = "Was due ${dayLabel(task.dueAt!!, input.zone)}"),
                    taskId = task.id,
                    dueAt = due
                )
            }
    }

    fun staleQuestions(input: TidyInput): List<Change> {
        val staleAfter = ProjectHealthRules.STALE_QUESTION_DAYS * DAY_MS
        val existingTitles = input.tasks.map { it.title.trim() }.toSet()
        return input.items
            .filter { it.kind == ItemKind.QUESTION && it.status == ItemStatus.OPEN && it.projectId == input.project.id }
            .filter { input.now - it.createdAt >= staleAfter }
            .map { item ->
                val days = ((input.now - item.createdAt) / DAY_MS).toInt()
                val title = "Chase: ${item.text.trim()}".take(200)
                Change.CreateTask(
                    id = "tidy-chase-${item.id}",
                    label = "Add a task to chase “${item.text.trim()}”",
                    source = ChangeSource(label = "Open $days days", meetingId = item.meetingId, itemId = item.id),
                    title = title,
                    projectId = input.project.id
                )
            }
            .filter { it.title !in existingTitles }
    }

    fun unfiledMentions(input: TidyInput): List<Change> {
        val name = input.project.name.trim()
        if (name.length < 3) return emptyList()
        return input.unfiledNotes
            .filter { note -> note.title.contains(name, ignoreCase = true) || note.plainText.contains(name, ignoreCase = true) }
            .take(MAX_UNFILED_NOTES)
            .map { note ->
                val title = note.title.ifBlank { "Untitled note" }
                Change.FileNote(
                    id = "tidy-file-${note.id}",
                    label = "File “$title” to ${input.project.name}",
                    source = ChangeSource(label = "Mentions ${input.project.name}", noteId = note.id),
                    noteId = note.id,
                    projectId = input.project.id
                )
            }
    }

    /** Lower case, punctuation and extra spaces removed. Two titles that normalise the same are duplicates. */
    fun normalize(title: String): String = title.lowercase()
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()

    private fun startOfDay(now: Long, zone: ZoneId): Long =
        Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atStartOfDay(zone).toInstant().toEpochMilli()

    /** Start of tomorrow, or of the next Monday when tomorrow is a weekend day. */
    internal fun nextWorkingDayStart(now: Long, zone: ZoneId): Long {
        var day: LocalDate = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
        while (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) day = day.plusDays(1)
        return day.atStartOfDay(zone).toInstant().toEpochMilli()
    }

    private fun dayLabel(epochMs: Long, zone: ZoneId): String =
        DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
            .format(Instant.ofEpochMilli(epochMs).atZone(zone))
}
