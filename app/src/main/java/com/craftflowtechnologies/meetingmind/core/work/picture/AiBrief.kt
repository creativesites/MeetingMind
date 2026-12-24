package com.craftflowtechnologies.meetingmind.core.work.picture

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * A project written out for another AI: what it is, where it stands and what was decided, so a chat elsewhere starts
 * knowing it. Built from the page's own lines, with no AI, and copied only when the person taps.
 */
object AiBrief {
    private const val EACH = 25

    /** Null for a locked project: nothing of it leaves the app. */
    fun of(s: ProjectState, people: List<String> = emptyList(), client: String? = null, ask: String = "", now: Long, withNotes: Boolean = false): String? {
        if (s.locked) return null
        fun day(at: Long) = SimpleDateFormat("d MMMM yyyy", Locale.getDefault()).format(Date(at))
        val open = s.rows.filter { !it.done }.sortedBy { it.dueAt ?: Long.MAX_VALUE }
        fun work(r: PictureRow) = r.text + (r.dueAt?.let { " (due ${day(it)})" } ?: "")
        val body = StringBuilder()
        fun section(title: String, lines: List<String>) {
            if (lines.isEmpty()) return
            body.append("\n## ").append(title).append('\n')
            lines.take(EACH).forEach { body.append("- ").append(it.replace('\n', ' ').trim()).append('\n') }
            if (lines.size > EACH) body.append("- and ${lines.size - EACH} more\n")
        }
        val tasks = open.filter { it.kind == RowKind.TASK || it.kind == RowKind.PROMISE }
        s.picture.parts.filterIsInstance<PagePart.Stands>().firstOrNull()?.let { body.append("\n## Where it stands\n").append(it.text.text).append('\n') }
        section("Facts", s.picture.facts.filter { !it.disagrees }.map { f -> "${f.label}: ${f.current.value}" + (f.changedFrom?.let { " (was ${it.value})" } ?: "") })
        section("Not settled: my notes disagree", s.picture.facts.filter { it.disagrees }.map { f -> "${f.label}: " + f.values.joinToString(" or ") { it.value } })
        section("Decided", s.rows.filter { it.kind == RowKind.DECISION && !it.done && !it.toConfirm }.map { it.text })
        section("What I have to do", tasks.filter { it.owner == null }.map(::work))
        section("Waiting on others", tasks.filter { it.owner != null }.map { "${it.owner}: ${work(it)}" })
        section("Open questions", open.filter { it.kind == RowKind.QUESTION }.map { it.text })
        section("Risks", open.filter { it.kind == RowKind.RISK }.map { it.text })
        section("What it must do", open.filter { it.kind == RowKind.REQUIREMENT }.map { it.text })
        section("Ideas nobody has agreed to", s.picture.parts.filterIsInstance<PagePart.Ideas>().flatMap { p -> p.ideas.map { it.text } })
        section("People", people)
        // A private note is never copied out, whatever else is.
        if (withNotes) s.notes.filter { !it.isPrivate && it.plainText.isNotBlank() }.sortedByDescending { it.updatedAt }.take(5).forEach { n ->
            body.append("\n## My note: ").append(ProjectPictureRepository.title(n)).append('\n').append(n.plainText.trim().take(6_000)).append('\n')
        }
        return buildString {
            append("This is a project I am working on. Read it, then help me with it. Ask me when something is missing; don't guess.\n\n")
            append("# ").append(s.project.name).append('\n')
            append("As of ").append(day(now)).append(client?.let { ". For $it" } ?: "").append(".\n")
            append(body)
            if (ask.isNotBlank()) append("\n## What I need from you\n").append(ask.trim()).append('\n')
        }.trim()
    }
}
