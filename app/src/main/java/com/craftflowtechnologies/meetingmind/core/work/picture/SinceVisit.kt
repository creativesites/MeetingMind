package com.craftflowtechnologies.meetingmind.core.work.picture

import android.content.Context

/** What moved in a project since the person last had it open. Pure. */
object SinceVisit {
    const val MAX_LINES = 6

    /** Nothing before a first visit: everything would be new. */
    fun lines(s: ProjectState, since: Long?): List<String> {
        if (since == null || s.locked) return emptyList()
        val out = mutableListOf<String>()
        s.picture.facts.filter { it.current.at > since }.forEach { f ->
            val before = f.changedFrom
            out += when {
                f.disagrees -> "Your notes now disagree on ${f.label.lowercase()}"
                before != null -> "${f.label} changed from ${before.value} to ${f.current.value}"
                else -> "${f.label}: ${f.current.value}"
            }
        }
        s.rows.filter { it.doneAt != null && it.doneAt > since }.forEach { r ->
            out += when (r.kind) {
                RowKind.TASK, RowKind.PROMISE -> "Done: ${r.text}"
                RowKind.QUESTION -> "Answered: ${r.text}"
                RowKind.DECISION -> "Replaced: ${r.text}"
                RowKind.RISK -> "No longer a risk: ${r.text}"
                RowKind.REQUIREMENT -> "Met: ${r.text}"
            }
        }
        s.rows.filter { !it.done && it.createdAt > since }.forEach { r ->
            out += when (r.kind) {
                RowKind.TASK, RowKind.PROMISE -> if (r.owner == null) "New to do: ${r.text}" else "Waiting on ${r.owner}: ${r.text}"
                RowKind.DECISION -> if (r.toConfirm) "To confirm: ${r.text}" else "Decided: ${r.text}"
                RowKind.QUESTION -> "New question: ${r.text}"
                RowKind.RISK -> "Watch out: ${r.text}"
                RowKind.REQUIREMENT -> "Needed: ${r.text}"
            }
        }
        val notes = s.notes.count { it.createdAt > since }
        if (notes > 0) out += if (notes == 1) "1 new note" else "$notes new notes"
        return out
    }
}

/**
 * When each page was last looked at, kept on this phone. Going into a note and straight back is the same visit, so
 * what is new stays on screen until the person has been away for a while.
 */
class Visits(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("work_visits", Context.MODE_PRIVATE)

    /** Opens the page [id] and returns when the visit before this one ended, or null the first time. */
    fun open(id: String, now: Long = System.currentTimeMillis()): Long? {
        val last = prefs.getLong("last:$id", 0L)
        val from = if (last > 0 && now - last > SAME_VISIT) last else prefs.getLong("from:$id", 0L)
        prefs.edit().putLong("last:$id", now).putLong("from:$id", from).apply()
        return from.takeIf { it > 0 }
    }

    fun leave(id: String, now: Long = System.currentTimeMillis()) = prefs.edit().putLong("last:$id", now).apply()

    companion object {
        const val HOME = "home"
        const val SAME_VISIT = 30 * 60_000L
    }
}
