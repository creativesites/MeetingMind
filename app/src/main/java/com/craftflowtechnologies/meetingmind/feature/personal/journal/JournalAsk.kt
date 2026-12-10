package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.ModelTier
import com.craftflowtechnologies.meetingmind.feature.personal.sky.ReflectionThemes
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.IsoFields
import java.util.Locale

/** An answer from the journal, with the pages it was drawn from. */
data class JournalAnswer(val text: String, val pages: List<JournalEntry>)

/** A model for the journal's Ask and letter, resolved the way the person's helpers say. */
fun interface JournalModelSource {
    /** The model and its token budget, or null when none is available. */
    suspend fun resolve(): Pair<LanguageModel, Int>?

    companion object {
        /** On the phone only, or like the person's notes (their processing choice), per [JournalHelpers.phoneOnly]. */
        fun device(context: Context): JournalModelSource = JournalModelSource {
            runCatching {
                val factory = com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
                    context = context,
                    modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context),
                    geminiTransport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(context)
                )
                val r = if (JournalHelpersStore.read(context).phoneOnly) factory.resolveLocal(ModelCapability.SUMMARIZATION, ModelTier.RECOMMENDED)
                else {
                    val profile = com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context).preferencesFlow.first().processingProfile
                    factory.resolveWithFallback(profile, ModelCapability.SUMMARIZATION)
                }
                r?.let { it.languageModel to (if (it.isCloud) 32_000 else it.contextLengthTokens) }
            }.getOrNull()
        }
    }
}

/**
 * Ask your journal, and Zuri's Sunday letter. Answers come only from the person's pages, with the
 * dates they came from; nothing is invented. The choosing of pages is pure and tested.
 */
object JournalAsk {
    private const val REPLY_TOKENS = 450
    private const val INSTRUCTION_TOKENS = 260
    private val DATE = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH)
    private val WORD = Regex("\\p{L}+")

    /** Questions the Ask screen offers to start with. */
    val SUGGESTIONS = listOf(
        "What made me happiest this month?",
        "What keeps weighing on me?",
        "Who have I written about most?",
        "What did I want to do and haven't yet?"
    )

    /**
     * The pages most likely to answer [question]: those sharing its words, then the newest, kept
     * within [budgetChars]. A question about "this week" or "this month" looks there first.
     */
    fun choose(question: String, entries: List<JournalEntry>, today: LocalDate, budgetChars: Int): List<JournalEntry> {
        val q = question.lowercase()
        val words = WORD.findAll(q).map { it.value }.filter { it.length >= 4 && it !in ReflectionThemes.STOPWORDS }
            .map { ReflectionThemes.singular(it) }.toSet()
        val since = when {
            "this week" in q || "last few days" in q -> today.minusDays(7)
            "this month" in q || "lately" in q || "recently" in q -> today.minusDays(31)
            "this year" in q -> today.withDayOfYear(1)
            else -> null
        }
        val pool = entries.filter { it.paragraphs.isNotEmpty() && (since == null || !it.date.isBefore(since)) }.ifEmpty { entries }
        fun score(e: JournalEntry): Int {
            val text = (e.title + " " + e.text + " " + (e.day?.let { (it.grateful + it.onMind + it.people + it.todos).joinToString(" ") } ?: "")).lowercase()
            val have = WORD.findAll(text).map { ReflectionThemes.singular(it.value) }.toSet()
            return words.count { it in have }
        }
        val ranked = pool.sortedWith(compareByDescending<JournalEntry> { score(it) }.thenByDescending { it.date }.thenByDescending { it.createdAt })
        val out = mutableListOf<JournalEntry>(); var left = budgetChars
        for (e in ranked) {
            val cost = e.text.length.coerceAtMost(1_500) + 40
            if (cost > left) { if (out.isEmpty()) out += e; break }
            out += e; left -= cost
        }
        return out
    }

    fun prompt(question: String, pages: List<JournalEntry>): String = buildString {
        append("You are Zuri. Answer the person's question about their own private journal, using ONLY the pages below. ")
        append("Speak to them as \"you\", warmly and briefly (two to five sentences). Mention the dates you drew on, like (Tue 3 Dec). ")
        append("If the pages do not answer it, say so plainly. Never invent, diagnose or advise.\n\n")
        pages.forEach { p ->
            append("Page of ").append(p.date.format(DATE))
            p.shownMood?.let { append(" (mood: ").append(it.label).append(')') }
            append(":\n").append(p.text.take(1_500)).append("\n\n")
        }
        append("Question: ").append(question.trim())
    }

    suspend fun ask(question: String, entries: List<JournalEntry>, today: LocalDate, source: JournalModelSource): AiResult<JournalAnswer> {
        val (model, tokens) = source.resolve() ?: return AiResult.Failed("Zuri has no model to read with yet. Choose one in Setup, or let Zuri think over the internet in Journal helpers.", retryable = false)
        val budget = ((tokens - REPLY_TOKENS - INSTRUCTION_TOKENS).coerceAtLeast(300) * 5) / 2
        val pages = choose(question, entries, today, budget)
        if (pages.isEmpty()) return AiResult.Success(JournalAnswer("There are no pages to look through yet.", emptyList()))
        return when (val r = model.generate(prompt(question, pages), maxOutputTokens = REPLY_TOKENS)) {
            is AiResult.Success -> AiResult.Success(JournalAnswer(com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.plainReply(r.value), pages))
            is AiResult.Failed -> r
            else -> AiResult.Failed("Zuri couldn't read your pages just now.", retryable = true)
        }
    }

    /** The pages a Sunday letter reads: the last seven days, when there are at least two. */
    fun letterPages(entries: List<JournalEntry>, today: LocalDate): List<JournalEntry> =
        entries.filter { it.paragraphs.isNotEmpty() && !it.date.isAfter(today) && it.date.isAfter(today.minusDays(7)) }
            .sortedBy { it.date }.takeIf { it.size >= 2 }.orEmpty()

    /** "2026-W49": a letter is written once a week. */
    fun weekKey(today: LocalDate): String = "%d-W%02d".format(today.get(IsoFields.WEEK_BASED_YEAR), today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR))

    fun letterPrompt(pages: List<JournalEntry>): String = buildString {
        append("You are Zuri, a gentle companion. Below are a person's journal pages from this week. ")
        append("Write them a short letter of three to five sentences that notices what the week's pages share, in their own words. ")
        append("Start with \"Dear you,\" and end with \"Zuri\". No advice, no judgement, nothing invented.\n\n")
        pages.forEach { p -> append(p.date.format(DATE)).append(":\n").append(p.text.take(900)).append("\n\n") }
    }

    suspend fun letter(entries: List<JournalEntry>, today: LocalDate, source: JournalModelSource): String? {
        val pages = letterPages(entries, today)
        if (pages.isEmpty()) return null
        val (model, tokens) = source.resolve() ?: return null
        val budget = ((tokens - 350 - INSTRUCTION_TOKENS).coerceAtLeast(300) * 5) / 2
        var used = 0
        val fitted = pages.asReversed().takeWhile { p -> (used + p.text.length.coerceAtMost(900) + 30 <= budget).also { if (it) used += p.text.length.coerceAtMost(900) + 30 } }.asReversed()
        if (fitted.size < 2) return null
        return (model.generate(letterPrompt(fitted), maxOutputTokens = 350) as? AiResult.Success)?.value?.let { com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.plainReply(it) }?.takeIf { it.isNotEmpty() }
    }
}
