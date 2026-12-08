package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.LocalTime
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A task as the sweep sees it. [commitmentStatus] is the status of the commitment item linked to it, if any. */
data class SweepTask(
    val id: String,
    val title: String,
    val dueAt: Long?,
    val doneAt: Long?,
    val commitmentStatus: ItemStatus? = null
)

/** An open item as the sweep sees it. */
data class SweepItem(val id: String, val kind: ItemKind, val status: ItemStatus, val text: String, val createdAt: Long)

/**
 * The three finders behind the Friday sweep. Each reads plain rows and returns the changes it would
 * propose; none of them writes. Change ids are fixed per row, so the validator never sees one twice.
 */
object FridaySweepRules {
    const val STALE_QUESTION_DAYS = 14
    const val SOURCE_LABEL = "Friday sweep"
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** Commitment statuses that mean the thing is settled, so its task can close. */
    val SETTLED: Set<ItemStatus> = setOf(ItemStatus.COMPLETED, ItemStatus.CANCELLED)

    /** The next working day after [today]: Monday if [today] is a Friday or a weekend day. */
    fun nextWorkday(today: LocalDate): LocalDate {
        var day = today.plusDays(1)
        while (day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY) day = day.plusDays(1)
        return day
    }

    /** Open tasks whose commitment is settled, one change each. */
    fun settled(tasks: List<SweepTask>): List<Change.CloseTasks> = tasks.mapNotNull { t ->
        val status = t.commitmentStatus?.takeIf { t.doneAt == null && it in SETTLED } ?: return@mapNotNull null
        Change.CloseTasks(
            id = "sweep-close-${t.id}",
            label = "Close \"${t.title}\": its commitment is ${status.name.lowercase(Locale.ENGLISH)}",
            source = ChangeSource(label = SOURCE_LABEL, itemId = null),
            taskIds = listOf(t.id),
            reason = "Settled in the work, still open here"
        )
    }

    /** Open tasks that are past due, moved to the next working day. [exclude] keeps tasks other finders already close. */
    fun overdue(tasks: List<SweepTask>, now: Long, zone: ZoneId, exclude: Set<String> = emptySet()): List<Change.UpdateTask> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val target = nextWorkday(today)
        val targetMs = target.atStartOfDay(zone).toInstant().toEpochMilli()
        val targetLabel = target.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH))
        return tasks.filter { t -> t.doneAt == null && t.dueAt != null && t.dueAt < startOfToday && t.id !in exclude }.map { t ->
            Change.UpdateTask(
                id = "sweep-move-${t.id}",
                label = "Move overdue \"${t.title}\" to $targetLabel",
                source = ChangeSource(label = SOURCE_LABEL),
                taskId = t.id,
                dueAt = targetMs
            )
        }
    }

    /** Open questions older than [STALE_QUESTION_DAYS], dropped with the reason shown. */
    fun staleQuestions(items: List<SweepItem>, now: Long): List<Change.SetItemStatus> {
        val cutoff = now - STALE_QUESTION_DAYS * DAY_MS
        return items.filter { it.kind == ItemKind.QUESTION && it.status == ItemStatus.OPEN && it.createdAt < cutoff }.map { q ->
            val days = ((now - q.createdAt) / DAY_MS).toInt()
            Change.SetItemStatus(
                id = "sweep-drop-${q.id}",
                label = "Drop the question \"${q.text}\": open $days days with no answer",
                source = ChangeSource(label = SOURCE_LABEL, itemId = q.id),
                itemId = q.id,
                status = ItemStatus.DROPPED,
                reason = "Open for $days days with no answer"
            )
        }
    }
}

/** The Friday sweep's schedule: the next Friday at 15:00 in [zone], strictly after [nowMs]. */
object FridaySchedule {
    val RUN_AT: LocalTime = LocalTime.of(15, 0)

    fun nextRun(nowMs: Long, zone: ZoneId): Long {
        val now = Instant.ofEpochMilli(nowMs).atZone(zone)
        val daysToFriday = ((DayOfWeek.FRIDAY.value - now.dayOfWeek.value) + 7) % 7
        var target = fridayAt(now, daysToFriday)
        if (!target.toInstant().isAfter(now.toInstant())) target = fridayAt(now, daysToFriday + 7)
        return target.toInstant().toEpochMilli()
    }

    private fun fridayAt(now: ZonedDateTime, plusDays: Int): ZonedDateTime =
        now.toLocalDate().plusDays(plusDays.toLong()).atTime(RUN_AT).atZone(now.zone)
}

/** Which projects have the sweep turned on. Off for everyone until they turn it on. */
class FridaySweepPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun projects(): Set<String> = prefs.getStringSet(KEY_PROJECTS, emptySet()).orEmpty().toSet()

    fun setEnabled(projectId: String, enabled: Boolean) {
        val next = projects().toMutableSet()
        if (enabled) next += projectId else next -= projectId
        prefs.edit().putStringSet(KEY_PROJECTS, next).apply()
    }

    private companion object {
        const val PREFS = "mm_friday_sweep"
        const val KEY_PROJECTS = "projects"
    }
}

/** The project the Friday notification asked the app to open the review for, until the review is shown. */
object PendingSweep {
    val projectId = MutableStateFlow<String?>(null)
}

object FridaySweep {
    fun key(projectId: String) = "sweep:$projectId"

    /**
     * Prepares one project's change set from its rows. Returns the validated set, or null when there is
     * nothing to propose (or the project is not a live project). Nothing is applied and nothing is stored here.
     */
    suspend fun prepare(database: MeetMindDatabase, projectId: String, now: Long, zone: ZoneId): ChangeSet? {
        val project = database.notebookDao().getById(projectId)?.takeIf { it.kind == "PROJECT" && it.deletedAt == null }
            ?: return null
        val projectNoteIds = database.noteDao().getActiveOnce().filter { it.notebookId == projectId }.map { it.id }.toSet()
        val liveItems = database.itemDao().allLive()
        val commitmentByTask = liveItems
            .filter { it.itemKind == ItemKind.COMMITMENT && it.taskId != null }
            .associate { it.taskId!! to it.itemStatus }
        val tasks = database.taskDao().getOpen()
            .filter { it.noteId != null && it.noteId in projectNoteIds }
            .map { SweepTask(it.id, it.title, it.dueAt, it.doneAt, commitmentByTask[it.id]) }
        val items = liveItems
            .filter { it.projectId == projectId && !it.itemStatus.isEnd }
            .map { SweepItem(it.id, it.itemKind, it.itemStatus, it.text, it.createdAt) }

        val settled = FridaySweepRules.settled(tasks)
        val settledIds = settled.flatMap { it.taskIds }.toSet()
        val changes = settled +
            FridaySweepRules.overdue(tasks, now, zone, exclude = settledIds) +
            FridaySweepRules.staleQuestions(items, now)
        if (changes.isEmpty()) return null

        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val set = ChangeSet(
            id = "sweep-$projectId-$day",
            title = "Friday sweep · ${project.name}",
            changes = changes,
            createdAt = now
        )
        return ChangeSetValidator(database).validate(set).kept.takeIf { it.changes.isNotEmpty() }
    }

    /** Prepares every opted-in project, stores what it found, and returns the sets. Applies nothing. */
    suspend fun runOnce(context: Context, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): List<Pair<String, ChangeSet>> {
        val app = context.applicationContext
        val db = MeetMindDatabase.getInstance(app)
        val store = ChangeSetStore(app)
        val optedIn = FridaySweepPrefs(app).projects().sorted()
        val prepared = optedIn.mapNotNull { pid -> prepare(db, pid, now, zone)?.let { pid to it } }
        optedIn.forEach { pid -> store.remove(key(pid)) }
        prepared.forEach { (pid, set) -> store.put(key(pid), set) }
        return prepared
    }
}
