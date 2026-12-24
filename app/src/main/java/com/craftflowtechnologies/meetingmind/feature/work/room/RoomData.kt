package com.craftflowtechnologies.meetingmind.feature.work.room

import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val DAY = 86_400_000L

/** One project as the lists and the town show it. A locked project says nothing but its name. */
data class RoomProject(
    val id: String,
    val name: String,
    val colour: Int = 0,
    val locked: Boolean = false,
    val done: Int = 0,
    val total: Int = 0,
    val late: Int = 0,
    val toDecide: Int = 0,
    val risks: Int = 0,
    val news: Int = 0,
    val notes: Int = 0,
    /** Open tasks with a date on them, and the soonest of those still ahead. */
    val dated: Int = 0,
    val nextDue: Long? = null,
    /** Days since anything in it moved: a note, a task made or finished. */
    val quiet: Int = 0
) {
    val open: Int get() = total - done
}

/** A calendar meeting still ahead. */
data class RoomMeeting(val key: String, val title: String, val begin: Long, val end: Long, val people: List<String> = emptyList())

/** What a note is, in a word: the kind of recording it came from, or just a note. */
internal fun noteKind(workflow: String): String =
    com.craftflowtechnologies.meetingmind.core.model.RecordingType.entries.firstOrNull { it.name == workflow && it.name != "GENERAL" && it.name != "CUSTOM" }?.displayName ?: "Note"

/** A recording whose findings nobody has checked. */
data class RoomWrapUp(val meetingId: String, val title: String, val at: Long)

/** Something on the home that is waiting for the person. */
data class Need(val kind: Kind, val id: String, val title: String, val sub: String) {
    enum class Kind { ASK, CLASH, LATE_MINE, TODAY, FAILED, WRAP_UP, QUESTION, LATE_THEIRS }
}

internal object RoomRules {
    /** The rest are on the Questions page. */
    private const val MAX_QUESTIONS = 3
    const val QUIET_DAYS = 14

    fun lineOf(s: ProjectState, now: Long, colour: Int = 0): RoomProject {
        val name = s.project.name
        if (s.locked) return RoomProject(s.project.id, name, colour, locked = true)
        val tasks = s.rows.filter { it.kind == RowKind.TASK || it.kind == RowKind.PROMISE }
        val start = DueDates.startOfDay(now)
        return RoomProject(
            s.project.id, name, colour,
            done = tasks.count { it.done },
            total = tasks.size,
            late = tasks.count { !it.done && it.dueAt != null && it.dueAt < start },
            toDecide = s.picture.disagreements,
            risks = s.rows.count { it.kind == RowKind.RISK && !it.done },
            news = s.news?.takeIf { !it.seen }?.lines?.size ?: 0,
            notes = s.notes.size,
            dated = tasks.count { !it.done && it.dueAt != null },
            nextDue = tasks.filter { !it.done && it.dueAt != null && it.dueAt >= start }.minOfOrNull { it.dueAt!! },
            quiet = (s.notes.map { it.updatedAt } + s.rows.flatMap { listOfNotNull(it.createdAt.takeIf { at -> at > 0 }, it.doneAt) }).maxOrNull()?.let { days(it, now).coerceAtLeast(0) } ?: 0
        )
    }

    /** The one word a project's row carries, the worst thing first. */
    fun statusWord(p: RoomProject): Pair<String, Tone>? = when {
        p.locked -> "Locked" to Tone.PLAIN
        p.late > 0 -> "Late" to Tone.BAD
        p.toDecide > 0 -> "To decide" to Tone.WARN
        p.total > 0 && p.open == 0 -> "All done" to Tone.OK
        p.open > 0 && p.quiet >= QUIET_DAYS -> "Quiet" to Tone.WARN
        p.open > 0 && p.dated == 0 -> "No dates" to Tone.PLAIN
        p.open > 0 -> "On track" to Tone.OK
        else -> null
    }

    /** What the word rests on, counted. */
    fun statusWhy(p: RoomProject, now: Long): String? = when {
        p.locked || p.total == 0 -> null
        p.late > 0 -> "${count(p.late, "thing")} past due, ${p.open} open"
        p.open == 0 -> "All ${p.total} done"
        p.quiet >= QUIET_DAYS -> "${count(p.open, "thing")} open, and nothing has moved in ${p.quiet} days"
        p.dated == 0 -> "${count(p.open, "thing")} open, none with a date"
        else -> "${p.done} of ${p.total} done, nothing late" + (p.nextDue?.let { ", next ${dueWords(it, now)}" } ?: "")
    }

    fun projectSub(p: RoomProject): String = when {
        p.locked -> "Locked"
        p.news > 0 -> "${p.news} new since you looked"
        p.total > 0 -> "${p.done} of ${p.total} done"
        p.notes > 0 -> count(p.notes, "note")
        else -> "Nothing in it yet"
    }

    fun worstFirst(projects: List<RoomProject>): List<RoomProject> =
        projects.sortedWith(compareBy<RoomProject> { it.locked }.thenByDescending { it.late }.thenByDescending { it.toDecide }.thenByDescending { it.news }.thenBy { it.name.lowercase() })

    fun days(from: Long, to: Long): Int = ((DueDates.startOfDay(to) - DueDates.startOfDay(from)) / DAY).toInt()

    /** "due today", "3 days late", "due Thu", "due 14 Oct". */
    fun dueWords(at: Long?, now: Long): String {
        if (at == null) return "no date"
        val d = days(now, at)
        return when {
            d == -1 -> "1 day late"
            d < -1 -> "${-d} days late"
            d == 0 -> "due today"
            d == 1 -> "due tomorrow"
            d < 7 -> "due ${format("EEE", at)}"
            else -> "due ${format("d MMM", at)}"
        }
    }

    fun isLate(t: WorkTask, now: Long): Boolean = !t.done && t.dueAt != null && t.dueAt < DueDates.startOfDay(now)

    /** "today 14:00", "tomorrow 10:00", "Thu 16:00", "14 Oct, 16:00". */
    fun timeWords(at: Long, now: Long): String {
        val clock = format("HH:mm", at)
        return when (val d = days(now, at)) {
            0 -> "today $clock"
            1 -> "tomorrow $clock"
            -1 -> "yesterday $clock"
            in 2..6 -> "${format("EEE", at)} $clock"
            else -> if (d < 0 && d > -7) "${format("EEE", at)} $clock" else "${format("d MMM", at)}, $clock"
        }
    }

    /** "Next · in 40 min", "Next · now", "Next · tomorrow 10:00". */
    fun nextWords(m: RoomMeeting, now: Long): String {
        val mins = ((m.begin - now) / 60_000).toInt()
        return "Next · " + when {
            now >= m.begin && now < m.end -> "on now"
            mins in 0..1 -> "now"
            mins in 2..89 -> "in $mins min"
            else -> timeWords(m.begin, now)
        }
    }

    /**
     * What is waiting for the person, in the order it should be handled. It does not depend on the
     * hour: a late promise is late at midnight too.
     */
    fun needs(
        projects: List<Pair<RoomProject, List<String>>>,
        mine: List<WorkTask>,
        theirs: List<WorkTask>,
        wrapUps: List<RoomWrapUp>,
        now: Long,
        asks: List<com.craftflowtechnologies.meetingmind.core.agent.ZuriAsk> = emptyList(),
        failed: List<RoomWrapUp> = emptyList(),
        /** Open questions nobody else was given: id and words. */
        questions: List<Pair<String, String>> = emptyList()
    ): List<Need> {
        val out = mutableListOf<Need>()
        val names = projects.associate { (p, _) -> p.id to p.name }
        asks.groupBy { it.projectId }.forEach { (id, list) ->
            if (id != null && id in names) out += Need(Need.Kind.ASK, id, list.first().title, listOfNotNull(names[id], if (list.size > 1) "and ${list.size - 1} more from Zuri" else "Zuri asks").joinToString(" · "))
        }
        projects.forEach { (p, clashes) ->
            if (!p.locked) clashes.firstOrNull()?.let { out += Need(Need.Kind.CLASH, p.id, "${p.name}: your notes disagree", it) }
        }
        mine.filter { isLate(it, now) }.sortedBy { it.dueAt }.forEach {
            out += Need(Need.Kind.LATE_MINE, it.id, it.title, "You owe this · ${dueWords(it.dueAt, now)}")
        }
        mine.filter { !it.done && it.dueAt != null && days(now, it.dueAt) == 0 }.sortedBy { it.dueAt }.forEach {
            out += Need(Need.Kind.TODAY, it.id, it.title, "Due today" + if (it.doing) " · started" else "")
        }
        failed.forEach { out += Need(Need.Kind.FAILED, it.meetingId, "${it.title} needs another try", "The recording is safe · ${timeWords(it.at, now)}") }
        questions.take(MAX_QUESTIONS).forEach { (id, text) -> out += Need(Need.Kind.QUESTION, id, text, "Needs an answer") }
        wrapUps.forEach { out += Need(Need.Kind.WRAP_UP, it.meetingId, "Sort what came out of ${it.title}", "Recorded ${timeWords(it.at, now)}") }
        theirs.filter { isLate(it, now) }.sortedBy { it.dueAt }.forEach {
            out += Need(Need.Kind.LATE_THEIRS, it.id, it.title, "${it.ownerName ?: "Someone"} owes you · ${dueWords(it.dueAt, now)}")
        }
        return out
    }

    /** What is waiting behind More. */
    fun moreLine(inbox: Int, toConfirm: Int): String =
        listOfNotNull(if (inbox > 0) "$inbox to sort" else null, if (toConfirm > 0) "$toConfirm to confirm" else null).joinToString(" · ").ifBlank { "Inbox, decisions, this week" }

    fun needsTitle(n: Int): String = when (n) {
        0 -> "You’re clear"
        1 -> "1 thing needs you"
        else -> "$n things need you"
    }

    /** Open things grouped as the Tasks page lists them. Done ones are newest first, a few. */
    fun promiseGroups(tasks: List<WorkTask>, now: Long): List<Pair<String, List<WorkTask>>> {
        val open = tasks.filter { !it.done }
        val start = DueDates.startOfDay(now)
        val late = open.filter { isLate(it, now) }.sortedBy { it.dueAt }
        val week = open.filter { it.dueAt != null && it.dueAt >= start && it.dueAt < start + 7 * DAY }.sortedBy { it.dueAt }
        val later = open.filter { it.dueAt != null && it.dueAt >= start + 7 * DAY }.sortedBy { it.dueAt }
        val undated = open.filter { it.dueAt == null }
        val done = tasks.filter { it.done }.sortedByDescending { it.doneAt }.take(20)
        return listOf("Late" to late, "This week" to week, "Later" to later, "No date" to undated, "Done" to done).filter { it.second.isNotEmpty() }
    }

    fun count(n: Int, one: String, many: String = "${one}s"): String = "$n ${if (n == 1) one else many}"

    fun format(pattern: String, at: Long): String = SimpleDateFormat(pattern, Locale.getDefault()).format(Date(at))

    /** The same clothes for the same person, wherever they appear. */
    fun personColour(id: String, of: Int): Int = Math.floorMod(id.hashCode(), of)

    /** Days in a row, ending today or yesterday, on which something was finished. */
    fun streak(days: Set<java.time.LocalDate>, today: java.time.LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    fun weekLine(finished: Int, streak: Int): String = when {
        streak > 1 -> "$finished finished · $streak days in a row"
        finished > 0 -> "$finished finished"
        else -> "What moved, what carries"
    }
}
