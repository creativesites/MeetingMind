package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.core.work.picture.KnowledgeJson.norm
import org.json.JSONArray
import org.json.JSONObject

/*
 * The project's page: what its notes and items say, put into parts from a fixed library. The app
 * composes it; the model only reads notes. Pure, so every rule is tested without the app.
 */

/** A note's reading, in the order notes were written. [old] is one the person marked as possibly out of date. */
data class SourceNote(val id: String, val title: String, val at: Long, val knowledge: NoteKnowledge, val old: Boolean = false)

/** Where a line on the page came from. A value the person put right themselves has no note. */
data class SourceRef(val noteId: String, val noteTitle: String, val quote: String) {
    val byHand: Boolean get() = noteId.isEmpty()

    companion object { val YOU = SourceRef("", "you", "") }
}

/** A fact the person put right, or added, by hand. It holds until a later note says something else. */
data class FactFix(val label: String, val value: String, val at: Long)

enum class RowKind { TASK, DECISION, RISK, QUESTION, PROMISE, REQUIREMENT }

/** A task or item of the project, as the page needs it. [owner] is null for the person's own. */
data class PictureRow(
    val id: String,
    val kind: RowKind,
    val text: String,
    val done: Boolean,
    val dueAt: Long? = null,
    val owner: String? = null,
    val isTask: Boolean = false,
    /** A decision nobody has confirmed yet. It is never shown as decided. */
    val toConfirm: Boolean = false,
    val createdAt: Long = 0L,
    val doneAt: Long? = null
)

/** [at] is when the note was written. [replaces] is true when that note says the value took over from an earlier one. */
data class FactValue(val value: String, val ref: SourceRef, val at: Long = 0L, val replaces: Boolean = false)

/**
 * One thing the notes state. A later note that says the value moved on is an update: the page shows "changed from".
 * The notes disagree only when it isn't clear which value is right, and the person has not said.
 */
data class FactGroup(val key: String, val label: String, val values: List<FactValue>, val picked: Int?) {
    /** The last value is known to have taken over from the ones before it. */
    val updated: Boolean get() = values.size > 1 && picked == null && values.last().replaces && values.dropLast(1).none { it.ref.noteId == values.last().ref.noteId && !values.last().replaces }
    val disagrees: Boolean get() = values.size > 1 && picked == null && !updated
    /** What it was before, when it changed. */
    val changedFrom: FactValue? get() = if (updated) values[values.lastIndex - 1] else null
    val current: FactValue get() = values.getOrElse(picked ?: values.lastIndex) { values.last() }
}

data class SourcedText(val text: String, val ref: SourceRef)

data class SourcedSteps(val title: String, val steps: List<String>, val ref: SourceRef)

data class SourcedAnswer(val question: String, val answer: String, val ref: SourceRef)

/** What the last note changed, until the person has looked. */
data class ProjectNews(
    val noteId: String,
    val noteTitle: String,
    val lines: List<String>,
    val added: Int,
    val settled: Int,
    val seen: Boolean = false
) {
    fun markSeen() = copy(seen = true)

    fun toJson(): String = JSONObject()
        .put("noteId", noteId).put("noteTitle", noteTitle).put("lines", JSONArray(lines))
        .put("added", added).put("settled", settled).put("seen", seen).toString()

    companion object {
        const val MAX_LINES = 6

        fun fromJson(json: String?): ProjectNews? = runCatching {
            val o = JSONObject(json.orEmpty())
            val arr = o.getJSONArray("lines")
            ProjectNews(
                o.getString("noteId"), o.getString("noteTitle"), (0 until arr.length()).map { arr.getString(it) },
                o.optInt("added"), o.optInt("settled"), o.optBoolean("seen")
            )
        }.getOrNull()
    }
}

/** The part library. [whenUsed] is the reason a part is on a page, shown when the person arranges it. */
sealed class PagePart(val key: String, val title: String, val whenUsed: String) {
    data class SinceLast(val news: ProjectNews) : PagePart("changed", "Since your last note", "a new note changed something")
    data class Stands(val text: SourcedText) : PagePart("stand", "Where it stands", "a note says how things are going")
    data class Disagree(val facts: List<FactGroup>) : PagePart("clash", "Your notes disagree", "two notes give different answers")
    data class Facts(val facts: List<FactGroup>) : PagePart("facts", "Key facts", "notes state dates, prices or counts")
    data class Steps(val lists: List<SourcedSteps>) : PagePart("flow", "How it works", "a note lays out steps in order")
    data class ToDo(val rows: List<PictureRow>) : PagePart("todo", "To do", "you have things to do")
    data class Waiting(val rows: List<PictureRow>) : PagePart("wait", "Waiting on others", "someone owes you something")
    data class Questions(val rows: List<PictureRow>) : PagePart("open", "Questions to ask", "something is not settled yet")
    data class Answered(val answers: List<SourcedAnswer>) : PagePart("answered", "Answered", "a later note answers a question")
    data class Decided(val rows: List<PictureRow>) : PagePart("decided", "Decided", "something was agreed")
    data class Risks(val rows: List<PictureRow>) : PagePart("risks", "Watch out", "a risk was named")
    data class Needs(val rows: List<PictureRow>) : PagePart("needs", "What it must do", "a requirement was recorded")
    data class Tables(val tables: List<SourcedTable>) : PagePart("tables", "Tables", "a note has a table in it")
    data class Code(val pieces: List<SourcedCode>) : PagePart("code", "Code", "a note has code in it")
    data class Tracked(val tracker: Tracker) : PagePart("track_${tracker.id}", tracker.title, "you asked to keep track of it")
    data class Tools(val tools: List<SourcedText>) : PagePart("stack", "Built with", "a note lists tools or systems")
    data class Ideas(val ideas: List<SourcedText>) : PagePart("ideas", "Ideas, not agreed", "ideas for later, never made into tasks on their own")
    data class Missing(val gaps: List<String>) : PagePart("gaps", "Not in your notes", "something a project usually needs is missing")
}

data class ProjectPicture(val facts: List<FactGroup>, val parts: List<PagePart>) {
    val disagreements: Int get() = facts.count { it.disagrees }

    companion object {
        /**
         * One name for a fact however a note puts it: "Launch", "Release date" and "Go live" are the same day. Only
         * words that always mean the same thing in a project are joined; price and cost, say, are not.
         */
        fun factKey(label: String): String {
            val words = norm(label).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
            val plain = words.split(' ').filter { it !in setOf("the", "our", "project", "planned", "target", "expected", "current", "new", "final") }.joinToString(" ").ifBlank { words }
            return when {
                LAUNCH.matches(plain) -> "launch date"
                DEADLINE.matches(plain) -> "deadline"
                else -> plain
            }
        }

        private val LAUNCH = Regex("(launch|release|go live|golive|going live|ship|shipping)( date| day)?")
        private val DEADLINE = Regex("(deadline|due|due date|due by)")

        /**
         * [picks] is which value the person chose for a fact, by fact key and the chosen value
         * itself, so a later note with a new value asks again.
         */
        fun build(
            notes: List<SourceNote>,
            rows: List<PictureRow>,
            picks: Map<String, String> = emptyMap(),
            news: ProjectNews? = null,
            fixes: Map<String, FactFix> = emptyMap()
        ): ProjectPicture {
            val ordered = notes.sortedBy { it.at }
            fun ref(n: SourceNote, quote: String) = SourceRef(n.id, n.title, quote)

            val values = LinkedHashMap<String, Pair<String, MutableList<FactValue>>>()
            // A note marked out of date only speaks where no other note does.
            val said = ordered.filter { !it.old }.flatMap { n -> n.knowledge.facts.map { factKey(it.label) } }.toSet()
            for (n in ordered) for (f in n.knowledge.facts) {
                if (n.old && factKey(f.label) in said) continue
                val (_, list) = values.getOrPut(factKey(f.label)) { f.label to mutableListOf() }
                // Said again later, a value is the newest word on it once more.
                val again = list.indexOfFirst { norm(it.value) == norm(f.value) }
                when {
                    again < 0 -> list += FactValue(f.value, ref(n, f.quote), n.at, f.replaces)
                    again < list.lastIndex && f.replaces -> { list.removeAt(again); list += FactValue(f.value, ref(n, f.quote), n.at, true) }
                }
            }
            fixes.forEach { (key, fix) ->
                val (_, list) = values.getOrPut(key) { fix.label to mutableListOf() }
                val later = list.filter { it.at > fix.at && norm(it.value) != norm(fix.value) }
                val before = list.filter { it.at <= fix.at && norm(it.value) != norm(fix.value) }
                list.clear()
                list += before + FactValue(fix.value, SourceRef.YOU, fix.at, replaces = before.isNotEmpty()) + later
            }
            val facts = values.map { (key, pair) ->
                val (label, list) = pair
                val pick = picks[key]?.let { chosen -> list.indexOfFirst { norm(it.value) == norm(chosen) } }?.takeIf { it >= 0 }
                // A choice made before a newer value arrived does not settle the newer one.
                FactGroup(key, label, list, pick?.takeIf { picks[seenKey(key)]?.toIntOrNull().let { seen -> seen == null || seen >= list.size } })
            }

            fun <T> latest(key: (T) -> String, from: (NoteKnowledge) -> List<T>): List<Pair<SourceNote, T>> {
                val out = LinkedHashMap<String, Pair<SourceNote, T>>()
                for (n in ordered) for (x in from(n.knowledge)) out[norm(key(x))] = n to x
                return out.values.toList()
            }

            val stands = (ordered.lastOrNull { !it.old && it.knowledge.summary != null } ?: ordered.lastOrNull { it.knowledge.summary != null })
                ?.let { n -> n.knowledge.summary!!.let { SourcedText(it.text, ref(n, it.quote)) } }
            val steps = latest<StepList>({ it.title }) { it.steps }.map { (n, s) -> SourcedSteps(s.title, s.steps, ref(n, s.quote)) }
            val tools = latest<Cited>({ it.text }) { it.tools }.map { (n, c) -> SourcedText(c.text, ref(n, c.quote)) }
            val ideas = latest<Cited>({ it.text }) { it.ideas }.map { (n, c) -> SourcedText(c.text, ref(n, c.quote)) }
            val answers = latest<Answer>({ it.question }) { it.answers }.map { (n, a) -> SourcedAnswer(a.question, a.answer, ref(n, a.quote)) }

            val open = rows.filter { !it.done }.sortedBy { it.dueAt ?: Long.MAX_VALUE }
            val answered = answers.map { norm(it.question) }.toSet()
            val gaps = if (ordered.none { !it.knowledge.isEmpty }) emptyList() else gaps(facts, open, rows, stands)

            val parts = listOfNotNull(
                news?.takeIf { it.lines.isNotEmpty() }?.let { PagePart.SinceLast(it) },
                stands?.let { PagePart.Stands(it) },
                facts.filter { it.disagrees }.ifNotEmpty { PagePart.Disagree(it) },
                facts.filter { !it.disagrees }.ifNotEmpty { PagePart.Facts(it) },
                steps.ifNotEmpty { PagePart.Steps(it) },
                open.filter { (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) && it.owner == null }.ifNotEmpty { PagePart.ToDo(it) },
                open.filter { (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) && it.owner != null }.ifNotEmpty { PagePart.Waiting(it) },
                open.filter { it.kind == RowKind.QUESTION && norm(it.text) !in answered }.ifNotEmpty { PagePart.Questions(it) },
                answers.ifNotEmpty { PagePart.Answered(it) },
                rows.filter { it.kind == RowKind.DECISION }.ifNotEmpty { PagePart.Decided(it) },
                open.filter { it.kind == RowKind.RISK }.ifNotEmpty { PagePart.Risks(it) },
                open.filter { it.kind == RowKind.REQUIREMENT }.ifNotEmpty { PagePart.Needs(it) },
                tools.ifNotEmpty { PagePart.Tools(it) },
                ideas.ifNotEmpty { PagePart.Ideas(it) },
                gaps.ifNotEmpty { PagePart.Missing(it) }
            )
            return ProjectPicture(facts, parts)
        }

        /** Stored beside a pick: how many values there were when it was made. */
        fun seenKey(factKey: String): String = "$factKey\u0001count"

        private val DATE_WORDS = Regex("date|deadline|due|launch|opening|collection")
        private val MONEY_TALK = Regex("\\b(price|pricing|cost|costs|budget|fee|fees|quote|quotation|invoice|deposit|payment|pay)\\b")
        private val MONEY_WORDS = Regex("price|cost|budget|fee|turnover|balance|deposit|revenue|size|salary|amount")

        /** Only what this project gives a reason to ask: money when it talks about money, a date when there is work to do. */
        private fun gaps(facts: List<FactGroup>, open: List<PictureRow>, rows: List<PictureRow>, stands: SourcedText?): List<String> {
            val out = mutableListOf<String>()
            val words = (rows.map { it.text } + facts.map { it.label } + listOfNotNull(stands?.text)).joinToString(" ").lowercase()
            val work = open.any { it.kind == RowKind.TASK || it.kind == RowKind.PROMISE }
            if (work && facts.none { DATE_WORDS.containsMatchIn(it.key) } && open.none { it.dueAt != null }) out += "No date to work towards"
            if (MONEY_TALK.containsMatchIn(words) && facts.none { MONEY_WORDS.containsMatchIn(it.key) }) out += "Money comes up, but no price or cost is given"
            val undated = open.count { (it.kind == RowKind.TASK || it.kind == RowKind.PROMISE) && it.dueAt == null }
            if (undated == 1) out += "1 open task has no date"
            if (undated > 1) out += "$undated open tasks have no date"
            return out
        }

        private inline fun <T> List<T>.ifNotEmpty(part: (List<T>) -> PagePart): PagePart? = if (isEmpty()) null else part(this)
    }
}

enum class PartChange { ADDED, UPDATED, REMOVED }

/** What a new note does to a project, worked out before the person approves anything. */
data class PictureDiff(
    val disagreements: List<FactGroup>,
    val newFacts: List<FactGroup>,
    val answers: List<SourcedAnswer>,
    val parts: List<Pair<PartChange, String>>
) {
    companion object {
        fun between(before: ProjectPicture, after: ProjectPicture): PictureDiff {
            val had = before.facts.associateBy { it.key }
            fun parts(p: ProjectPicture) = p.parts.filter { it !is PagePart.SinceLast }.associateBy { it.key }
            val was = parts(before)
            val now = parts(after)
            val oldAnswers = (was["answered"] as? PagePart.Answered)?.answers.orEmpty().map { norm(it.question) }.toSet()
            return PictureDiff(
                disagreements = after.facts.filter { f -> had[f.key]?.let { f.values.size > it.values.size } == true },
                newFacts = after.facts.filter { it.key !in had },
                answers = (now["answered"] as? PagePart.Answered)?.answers.orEmpty().filter { norm(it.question) !in oldAnswers },
                parts = now.filterKeys { it !in was }.values.map { PartChange.ADDED to it.title } +
                    now.filter { (k, v) -> was[k] != null && was[k] != v }.values.map { PartChange.UPDATED to it.title } +
                    was.filterKeys { it !in now }.values.map { PartChange.REMOVED to it.title }
            )
        }
    }
}
