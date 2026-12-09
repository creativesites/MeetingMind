package com.craftflowtechnologies.meetingmind.core.companion.play

import org.json.JSONObject
import kotlin.random.Random

/*
 * Time with the companion (design/home-first-light): the things a person can play with on the
 * companion's stage, and the rules that keep the play honest.
 *
 * Pure Kotlin, so every rule is tested on the plain JVM:
 *  - which notes the companion may read at all ([PlayNotes.eligible]);
 *  - which of them a play draws on ([PlayNotes.choose]);
 *  - what the model is told ([PlayPersona]) and how its answer is read ([PlayParser]);
 *  - the check that a reply quotes only words that are really in the notes ([PlayGuard]);
 *  - and the same plays with no model at all, built from real excerpts and counts ([LocalPlay]).
 *
 * The companion never invents a memory. With nothing to draw on, it says so.
 */

/** A note as the store holds it, before the companion is allowed to see it. */
data class PlayNoteFacts(
    val id: String,
    val title: String,
    val text: String,
    /** The workflow's name (RecordingType.name). */
    val workflow: String,
    /** "Meeting", "Sermon", "Idea": the workflow's display name. */
    val kind: String,
    val isPrivate: Boolean,
    val at: Long
)

/** A note the companion may draw on. */
data class PlayNote(
    val id: String,
    val title: String,
    val text: String,
    val kind: String,
    val at: Long,
    /** A sermon, study or testimony: the faith contract applies to anything said about it. */
    val faith: Boolean = false
)

/** What a person can ask for. [label] is the chip; [said] is what the chip says for them. */
enum class PlayKind(val label: String, val said: String) {
    SURPRISE("Surprise me", "Surprise me."),
    MISSED("What did I miss?", "What did I miss?"),
    QUIZ("Quick quiz", "Let's play a quick quiz."),
    CHALLENGE("Challenge my thinking", "Challenge my thinking."),
    LATELY("Lately", "What have I been thinking about lately?"),
    CONNECT("Connect two notes", "Connect two of my notes."),
    INTERESTING("Something interesting", "Tell me something interesting from my notes."),
    /** Whatever the person typed. */
    ASK("", "");

    companion object {
        /** The chips on the stage, in order. */
        val Rail: List<PlayKind> = listOf(SURPRISE, MISSED, QUIZ, CHALLENGE, LATELY, CONNECT, INTERESTING)
    }
}

/** Where a reply's words came from, shown on the stage so nobody has to guess. */
enum class PlayOrigin(val label: String) {
    CLOUD("Cloud AI"),
    PHONE_MODEL("AI on this phone"),
    NOTES("Straight from your notes, no AI")
}

/** How the companion looks while saying it. */
enum class PlayMood { WARM, CURIOUS, PROUD }

data class PlaySource(val noteId: String, val title: String, val at: Long)

/** One multiple-choice question. [answer] indexes [options]. */
data class PlayQuiz(val options: List<String>, val answer: Int, val why: String)

data class PlayReply(
    val kind: PlayKind,
    val text: String,
    val origin: PlayOrigin,
    val sources: List<PlaySource> = emptyList(),
    val quiz: PlayQuiz? = null,
    val mood: PlayMood = PlayMood.WARM
)

/** One line already said on the stage, for the model's short memory of this conversation. */
data class PlayLine(val fromUser: Boolean, val text: String)

/** A real line from a real note, for Home's "From your notes". */
data class PlaySpark(val quote: String, val source: PlaySource)

object PlayNotes {
    /** Too little to say anything about. */
    const val MIN_CHARS = 40

    /** Never read by the companion, in any mode: the journal and what is prayed. */
    private val Intimate = setOf("JOURNAL", "PRAYER", "PRAYER_REQUEST", "DEVOTIONAL")
    private val Faith = setOf("SERMON", "BIBLE_STUDY", "TESTIMONY", "GRATITUDE", "REFLECTION")

    /** The notes the companion may read: nothing private, nothing intimate, nothing empty. */
    fun eligible(notes: List<PlayNoteFacts>): List<PlayNote> = notes
        .filter { !it.isPrivate && it.workflow !in Intimate && it.text.trim().length >= MIN_CHARS }
        .map { PlayNote(it.id, it.title.trim().ifBlank { it.kind }, clean(it.text), it.kind, it.at, faith = it.workflow in Faith) }
        .sortedByDescending { it.at }

    /** Plain text as one tidy run: no markdown marks, no runs of blank lines. */
    fun clean(text: String): String = text
        .replace(Regex("""[*_#`>]+"""), "")
        .replace(Regex("""[ \t]+"""), " ")
        .replace(Regex("""\n{3,}"""), "\n\n")
        .trim()

    /**
     * The notes one play draws on. [notes] is newest first. [since] is when the person was last
     * here, for [PlayKind.MISSED]. An empty answer means there is honestly nothing to play with.
     */
    fun choose(kind: PlayKind, notes: List<PlayNote>, random: Random, now: Long, since: Long = 0L, question: String = ""): List<PlayNote> {
        if (notes.isEmpty()) return emptyList()
        return when (kind) {
            PlayKind.SURPRISE, PlayKind.INTERESTING -> {
                // A surprise is something half forgotten: prefer what is more than three days old.
                val older = notes.filter { now - it.at > 3 * DAY }
                (older.ifEmpty { notes }).shuffled(random).take(3)
            }
            PlayKind.MISSED -> notes.filter { it.at > since }.take(4)
            PlayKind.CHALLENGE -> notes.take(8).shuffled(random).take(2)
            PlayKind.QUIZ -> listOfNotNull((notes.take(20).filter { it.text.length >= 200 }.ifEmpty { notes.take(20) }).randomOrNull(random))
            PlayKind.LATELY -> notes.take(6)
            PlayKind.CONNECT -> pair(notes, random)
            PlayKind.ASK -> search(question, notes)
        }
    }

    /** Two notes that share a word worth sharing, as far apart in time as it gets; else two at random. */
    private fun pair(notes: List<PlayNote>, random: Random): List<PlayNote> {
        if (notes.size < 2) return emptyList()
        val pool = notes.take(40)
        val words = pool.associateWith { keywords(it).toSet() }
        var best: Pair<PlayNote, PlayNote>? = null
        var bestGap = -1L
        for (i in pool.indices) for (j in i + 1 until pool.size) {
            val a = pool[i]; val b = pool[j]
            if (words.getValue(a).intersect(words.getValue(b)).isEmpty()) continue
            val gap = kotlin.math.abs(a.at - b.at)
            if (gap > bestGap) { bestGap = gap; best = a to b }
        }
        return best?.toList() ?: pool.shuffled(random).take(2)
    }

    /** The word two notes share, if any: what an honest "these connect" rests on without a model. */
    fun sharedWord(a: PlayNote, b: PlayNote): String? {
        val other = keywords(b).toSet()
        return keywords(a).firstOrNull { it in other }
    }

    /** The notes that mention what was asked, best first. */
    fun search(question: String, notes: List<PlayNote>): List<PlayNote> {
        val terms = words(question).distinct()
        if (terms.isEmpty()) return notes.take(3)
        return notes.map { n ->
            val title = n.title.lowercase()
            val body = n.text.lowercase()
            n to terms.sumOf { t -> (if (t in title) 3 else 0) + (if (t in body) 1 else 0) }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(4).map { it.first }
    }

    /** As much of a note as a prompt should carry. */
    fun excerpt(note: PlayNote, max: Int = 900): String =
        if (note.text.length <= max) note.text else note.text.take(max).substringBeforeLast(' ') + "…"

    /** Whole sentences worth quoting: not headings, not fragments, not walls of text. */
    fun sentences(text: String): List<String> = text
        .split(Regex("""(?<=[.!?])\s+|\n+"""))
        .map { it.trim().trimStart('-', '•', '·', ' ') }
        .filter { it.length in 40..200 && it.count { c -> c == ' ' } >= 5 && it.last() in ".!?" }

    /** A note's telling words, most used first: no stop words, nothing under four letters. */
    fun keywords(note: PlayNote): List<String> =
        words(note.title + " " + note.text).groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }.take(12)

    internal fun words(text: String): List<String> =
        Regex("""[\p{L}][\p{L}'’-]{3,}""").findAll(text.lowercase()).map { it.value.trim('\'', '’', '-') }
            .filter { it.length >= 4 && it !in Stop }.toList()

    const val DAY = 24 * 60 * 60 * 1000L

    private val Stop = setOf(
        "that", "this", "with", "have", "from", "they", "will", "would", "there", "their", "what", "about", "which", "when",
        "were", "been", "more", "some", "than", "them", "then", "into", "also", "just", "over", "very", "your", "yours",
        "should", "could", "because", "these", "those", "where", "while", "after", "before", "being", "does", "doing",
        "each", "only", "other", "such", "here", "like", "make", "made", "need", "next", "note", "notes", "said", "says",
        "going", "want", "know", "think", "thing", "things", "really", "still", "much", "many", "most", "well", "back",
        "today", "week", "meeting", "summary", "action", "items", "item", "points", "point", "discussed", "people", "time"
    )
}

/** Who is speaking and to whom. */
data class PlayWho(val companionName: String, val userName: String?, val today: String)

object PlayPersona {

    /** The companion's standing character and its rules about truth. The same in every play. */
    fun system(who: PlayWho): String = """
        You are ${who.companionName}, the companion inside MeetingMind, a private notes app. You are talking with ${who.userName ?: "the person whose notes these are"}, and your words will be spoken aloud. Today is ${who.today}.

        Voice: warm, curious, a little dry. You sound like a well-read friend, not an assistant. Short spoken sentences. One idea at a time. At most 60 words. No lists, no markdown, no emoji, no stage directions. A light joke is welcome when it fits and is never at the person's expense. Ask more than you tell.

        Truth: you know only the numbered notes you are given. You have read them; you were not there. Never invent a memory, a quote, a name, a date or a number. Put quotation marks only around words that appear in a note exactly. If the notes do not support an answer, say so plainly and say what you can do instead. Never say you remember, watched, heard or noticed anything outside these notes.

        Care: for notes about faith, be gentle, add no teaching of your own and claim no spiritual authority. Give no medical, legal or financial advice.

        Reply with JSON only: {"say": "what you say aloud", "sources": [numbers of the notes you used], "quiz": null}
    """.trimIndent()

    /** What this play asks for. */
    fun task(kind: PlayKind): String = when (kind) {
        PlayKind.SURPRISE -> "Pick ONE thing in these notes the person has probably forgotten or would not expect to hear back, and say why it deserves a second look. End with a short question."
        PlayKind.INTERESTING -> "Tell them the single most interesting thing in these notes and why it is interesting. End with a short question."
        PlayKind.MISSED -> "These notes are new since the person was last here. Tell them in two or three sentences what arrived, starting with what matters most."
        PlayKind.CHALLENGE -> "Find one claim, decision or assumption in these notes and question it fairly: name it, give the strongest reason it might be wrong, and ask what they think. Be kind and direct."
        PlayKind.QUIZ -> "Write ONE multiple-choice question that can be answered from note 1 alone. Put the question in \"say\". Set \"quiz\" to {\"options\": [three short options, one correct], \"answer\": the correct option's index from 0, \"why\": one sentence that points to what the note says}. Make the wrong options plausible. Do not give the answer away in \"say\"."
        PlayKind.LATELY -> "These are the person's most recent notes. Name the two or three themes they keep returning to, and one thing that looks unresolved."
        PlayKind.CONNECT -> "Find an honest link between note 1 and note 2: a shared idea, a tension or a pattern. If there is no real link, say so and say what each note is about."
        PlayKind.ASK -> "Answer the person's message from these notes. If the notes do not cover it, say so."
    }

    /** The whole request for one play: the notes by number, the conversation so far, then the task. */
    fun prompt(kind: PlayKind, notes: List<PlayNote>, history: List<PlayLine>, question: String, whenLabel: (Long) -> String): String = buildString {
        append("Notes:\n\n")
        notes.forEachIndexed { i, n ->
            append("[${i + 1}] “${n.title}” · ${n.kind} · ${whenLabel(n.at)}\n${PlayNotes.excerpt(n)}\n\n")
        }
        val recent = history.takeLast(6)
        if (recent.isNotEmpty()) {
            append("The conversation so far:\n")
            recent.forEach { append(if (it.fromUser) "Them: " else "You: ").append(it.text.take(300)).append('\n') }
            append('\n')
        }
        if (kind == PlayKind.ASK) append("Their message: ").append(question.trim()).append("\n\n")
        append("Task: ").append(task(kind))
    }
}

object PlayParser {

    /**
     * Reads the model's answer. JSON is expected; plain prose is accepted as what was said. Null when
     * there is nothing usable (and, for a quiz, when the question is not a real question).
     */
    fun parse(raw: String, kind: PlayKind, notes: List<PlayNote>, origin: PlayOrigin): PlayReply? {
        val json = raw.indexOf('{').takeIf { it >= 0 }?.let { start ->
            raw.lastIndexOf('}').takeIf { it > start }?.let { end -> runCatching { JSONObject(raw.substring(start, end + 1)) }.getOrNull() }
        }
        val say = spoken(json?.optString("say")?.takeIf { it.isNotBlank() } ?: raw.takeIf { json == null }.orEmpty())
        if (say.isBlank()) return null

        val cited = json?.optJSONArray("sources")?.let { a -> (0 until a.length()).mapNotNull { a.optInt(it, -1).takeIf { n -> n in 1..notes.size } } }.orEmpty().distinct()
        // The model was shown only these notes, so with no usable list, all of them are the source.
        val sources = (if (cited.isEmpty()) notes else cited.map { notes[it - 1] }).map { PlaySource(it.id, it.title, it.at) }

        val quiz = json?.optJSONObject("quiz")?.let { q ->
            val options = q.optJSONArray("options")?.let { a -> (0 until a.length()).map { spoken(a.optString(it)) }.filter { it.isNotBlank() } }.orEmpty()
            val answer = q.optInt("answer", -1)
            if (options.size in 2..4 && options.distinct().size == options.size && answer in options.indices) PlayQuiz(options, answer, spoken(q.optString("why")))
            else null
        }
        if (kind == PlayKind.QUIZ && quiz == null) return null
        return PlayReply(
            kind = kind, text = say, origin = origin, sources = sources,
            quiz = quiz.takeIf { kind == PlayKind.QUIZ },
            mood = if (kind == PlayKind.CHALLENGE || kind == PlayKind.QUIZ || say.trimEnd().endsWith("?")) PlayMood.CURIOUS else PlayMood.WARM
        )
    }

    /** Words fit to be spoken: no markdown, no bracketed stage directions, one line of whitespace. */
    fun spoken(text: String): String = text
        .replace(Regex("""\*+|`+|^#+\s*""", RegexOption.MULTILINE), "")
        .replace(Regex("""\[(?:pause|laughs?|sighs?|chuckles?)[^\]]{0,20}]""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+"""), " ")
        .trim()
}

object PlayGuard {
    private val Quoted = Regex("""[“"]([^”"]{12,})[”"]""")

    /**
     * True when every quotation in [text] of four words or more really appears in [notes] (titles
     * count). A reply that fails is not shown: a made-up quote of someone's own words is the one
     * thing the companion must never say.
     */
    fun grounded(text: String, notes: List<PlayNote>): Boolean {
        val quotes = Quoted.findAll(text).map { it.groupValues[1] }.filter { it.trim().count { c -> c == ' ' } >= 3 }.toList()
        if (quotes.isEmpty()) return true
        val haystack = notes.joinToString(" \n ") { norm(it.title) + " \n " + norm(it.text) }
        return quotes.all { q -> norm(q).let { it.isBlank() || it in haystack } }
    }

    private fun norm(s: String): String = s.lowercase()
        .replace('’', '\'').replace(Regex("""[“”"…]"""), "")
        .replace(Regex("""[.,;:!?]+(?=\s|$)"""), "")
        .replace(Regex("""\s+"""), " ").trim()
}

/**
 * Every play with no model at all: real lines, real titles and real counts from the notes, joined by
 * a few plain sentences. Used offline, when AI is not set up, when the allowance has run out, and
 * whenever a model's answer fails [PlayGuard].
 */
object LocalPlay {

    fun reply(
        kind: PlayKind, chosen: List<PlayNote>, all: List<PlayNote>, who: PlayWho,
        random: Random, whenLabel: (Long) -> String, question: String = ""
    ): PlayReply {
        fun src(n: PlayNote) = PlaySource(n.id, n.title, n.at)
        fun say(text: String, notes: List<PlayNote> = emptyList(), mood: PlayMood = PlayMood.WARM, quiz: PlayQuiz? = null) =
            PlayReply(kind, text, PlayOrigin.NOTES, notes.map(::src), quiz, mood)

        if (all.isEmpty()) return say(nothingYet(who))

        return when (kind) {
            PlayKind.SURPRISE, PlayKind.INTERESTING -> {
                val picks = chosen.flatMap { n -> PlayNotes.sentences(n.text).map { n to it } }
                val (note, line) = picks.randomOrNull(random)
                    ?: return chosen.firstOrNull()?.let { n -> say("You kept “${n.title}” ${whenLabel(n.at)}. I'd open it again; it's a while since you did.", listOf(n)) }
                        ?: say(nothingYet(who))
                val closer = listOf("Still true?", "Worth a second look?", "What would you add now?", "Would you still put it that way?").random(random)
                say("From “${note.title}”, ${whenLabel(note.at)}: “$line” $closer", listOf(note), PlayMood.CURIOUS)
            }
            PlayKind.MISSED -> when {
                chosen.isEmpty() -> say("Nothing new since you were last here. Quiet is allowed.")
                chosen.size == 1 -> say("One new note since you were last here: “${chosen[0].title}”.", chosen)
                else -> say("${count(chosen.size)} new notes since you were last here: ${titles(chosen)}.", chosen)
            }
            PlayKind.CHALLENGE -> {
                val picks = chosen.flatMap { n -> PlayNotes.sentences(n.text).map { n to it } }
                val firm = picks.filter { (_, s) -> Firm.containsMatchIn(s) }
                val (note, line) = (firm.ifEmpty { picks }).randomOrNull(random)
                    ?: return say("I looked for a claim to push on and found none firm enough. Write something you're sure of and I'll try again.", chosen)
                say("In “${note.title}” you wrote: “$line” What would have to be true for the opposite to hold?", listOf(note), PlayMood.CURIOUS)
            }
            PlayKind.QUIZ -> {
                // Without a model the honest quiz is recognition: which of your notes is this line from?
                val titled = all.take(30).distinctBy { it.title.lowercase() }.filter { PlayNotes.sentences(it.text).isNotEmpty() }
                if (titled.size < 3) return say("I need at least three notes with a few full sentences in them to quiz you without AI. Soon.")
                val options = titled.shuffled(random).take(3)
                val right = options.random(random)
                val line = PlayNotes.sentences(right.text).random(random)
                say(
                    "Which note is this from? “$line”", listOf(right), PlayMood.CURIOUS,
                    PlayQuiz(options.map { it.title }, options.indexOf(right), "It's from “${right.title}”, ${whenLabel(right.at)}.")
                )
            }
            PlayKind.LATELY -> {
                val counts = chosen.flatMap { PlayNotes.keywords(it).take(8).distinct() }.groupingBy { it }.eachCount().filter { it.value >= 2 }
                val top = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(3)
                if (top.isEmpty()) say("Your latest notes are ${titles(chosen.take(3))}. I don't see one thread running through them yet.", chosen.take(3))
                else say(
                    "Lately your notes keep coming back to ${words(top.map { it.key })}. “${top[0].key}” turns up in ${count(top[0].value).lowercase()} of your last ${count(chosen.size).lowercase()}.",
                    chosen.filter { n -> top.any { it.key in PlayNotes.keywords(n) } }
                )
            }
            PlayKind.CONNECT -> {
                if (chosen.size < 2) return say("I need two notes to connect, and I've only one to go on.", chosen)
                val (a, b) = chosen
                val shared = PlayNotes.sharedWord(a, b)
                if (shared == null) say("I looked for a thread between “${a.title}” and “${b.title}” and couldn't find an honest one. Try me again.", chosen)
                else say("“${a.title}” (${whenLabel(a.at)}) and “${b.title}” (${whenLabel(b.at)}) both keep saying “$shared”. Coincidence, or a thread?", chosen, PlayMood.CURIOUS)
            }
            PlayKind.ASK ->
                if (chosen.isEmpty()) say("I couldn't find that in your notes.")
                else say("I can't think that through without AI right now. These notes mention it: ${titles(chosen)}.", chosen)
        }
    }

    /** What the companion says with nothing to read: the truth, and how to change it. */
    fun nothingYet(who: PlayWho): String =
        "I'm ${who.companionName}. I haven't read anything of yours yet, so I've nothing clever to say. Record something or write a note, and I'll have questions."

    /**
     * The first thing said when the stage opens. These are greetings, not memories: none of them
     * claims to know anything, so none needs a source.
     */
    fun opening(who: PlayWho, hour: Int, noteCount: Int, random: Random): String {
        if (noteCount == 0) return nothingYet(who)
        val name = who.userName?.let { ", $it" }.orEmpty()
        val late = hour >= 22 || hour < 5
        val pool = buildList {
            add("What shall we get into$name?")
            add("I've been reading. Ask me something, or let me pick.")
            add("${count(noteCount)} ${if (noteCount == 1) "note" else "notes"} to play with. Where do we start?")
            add("Go on$name. Surprise me, or let me surprise you.")
            if (late) add("It's late$name. I'll keep it short if you will.")
            if (hour in 5..9) add("Early. Good. Minds are sharper before the day gets at them.")
        }
        return pool.random(random)
    }

    /** What the companion says after a quiz answer. */
    fun quizVerdict(correct: Boolean, quiz: PlayQuiz, random: Random): String {
        val lead = if (correct) listOf("Yes.", "That's it.", "Right.", "You were paying attention.").random(random)
        else listOf("Not quite.", "Close, but no.", "Not that one.").random(random)
        val answer = if (correct) "" else " It was “${quiz.options[quiz.answer]}”."
        return (lead + answer + " " + quiz.why).trim()
    }

    private val Firm = Regex("""\b(should|must|always|never|decided|agreed|need to|have to|the best|the only|will)\b""", RegexOption.IGNORE_CASE)

    private fun titles(notes: List<PlayNote>): String = words(notes.map { "“${it.title}”" })

    private fun words(items: List<String>): String = when (items.size) {
        0 -> ""
        1 -> items[0]
        else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
    }

    private fun count(n: Int): String = listOf("No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten").getOrNull(n) ?: "$n"
}

object PlaySparks {
    /**
     * Today's line for Home: one real sentence from one real note, the same all day ([day] is the
     * local day number) and different tomorrow. Null when no note has a sentence worth quoting.
     */
    fun pick(notes: List<PlayNote>, day: Long): PlaySpark? {
        val random = Random(day)
        val picks = notes.take(40).flatMap { n -> PlayNotes.sentences(n.text).filter { it.length <= 150 }.map { n to it } }
        val (note, line) = picks.randomOrNull(random) ?: return null
        return PlaySpark(line, PlaySource(note.id, note.title, note.at))
    }
}

object PlayWhen {
    /** "today", "yesterday", "on Monday", "on 2 Dec", "on 2 Dec 2025": how a note's day reads inside a sentence. */
    fun label(at: Long, now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val day = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = java.time.temporal.ChronoUnit.DAYS.between(day, today)
        return when {
            days <= 0L -> "today"
            days == 1L -> "yesterday"
            days < 7L -> "on " + day.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())
            day.year == today.year -> "on " + day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
            else -> "on " + day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))
        }
    }

    /** The same day as a chip beside a title: "Today", "Mon", "2 Dec". */
    fun chip(at: Long, now: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val day = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
        val today = java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val days = java.time.temporal.ChronoUnit.DAYS.between(day, today)
        return when {
            days <= 0L -> "Today"
            days == 1L -> "Yesterday"
            days < 7L -> day.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())
            day.year == today.year -> day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM"))
            else -> day.format(java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy"))
        }
    }
}
