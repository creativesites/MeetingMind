package com.craftflowtechnologies.meetingmind.feature.personal.tea

import org.json.JSONObject

/** One story in the paper, or one paragraph of the letter: its words and the person's line under it. */
data class PaperStory(val headline: String, val quote: String)

enum class PaperKind { PAPER, LETTER }

data class Paper(val kind: PaperKind, val stories: List<PaperStory>) {
    /** As a journal page: their lines with Zuri's headings, plainly marked. */
    fun asPage(): String = (if (kind == PaperKind.PAPER) "The Tea, by Zuri" else "A letter from Zuri") + "\n\n" +
        stories.joinToString("\n\n") { it.headline + if (it.quote.isEmpty()) "" else "\n“${it.quote}”" }
}

object TeaPapers {
    /** A week needs this many pages before there is anything to print. */
    const val MIN_PAGES = 2

    /** A heavy week gets a letter, never a paper with jokes in it. */
    fun heavyWeek(week: List<TeaPage>): Boolean =
        week.any { Tea.danger(it.text) } || week.count { it.mood == "heavy" || Tea.heavy(it.text) } * 2 >= week.size.coerceAtLeast(1)

    fun prompt(week: List<TeaPage>, kind: PaperKind, voice: TeaVoice, off: List<String>, heavy: Boolean): String = buildString {
        append(Tea.RULES).append("\n\nYour voice: ").append(if (heavy) TeaVoice.QUIET.instruction else voice.instruction)
        if (kind == PaperKind.PAPER) append("\n\nWrite their week as a tiny newspaper with one reader: 3 or 4 stories. Each has a headline of at most 9 words and \"quote\": their exact words that it is about, 3 to 20 words copied from one page.")
        else append("\n\nWrite them a short, plain letter about their week, no jokes: 2 or 3 short paragraphs as \"headline\". Under each, \"quote\": their exact words it is about, or \"\".")
        if (off.isNotEmpty()) append("\nNever bring up: ").append(off.joinToString())
        append("\nReply with JSON only: {\"stories\":[{\"headline\":\"\",\"quote\":\"\"}]}\n\nPAGES\n")
        week.take(10).forEach { append(it.date).append(", \"").append(it.title).append("\": ").append(it.text.take(900)).append("\n") }
    }

    fun toJson(paper: Paper): String = JSONObject().put(
        "stories", org.json.JSONArray(paper.stories.map { JSONObject().put("headline", it.headline).put("quote", it.quote) })
    ).toString()

    /** A story whose quote is not on the pages is not printed. */
    fun parse(reply: String, kind: PaperKind, week: List<TeaPage>, off: List<String>): Paper? {
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        val array = runCatching { JSONObject(reply.substring(start, end + 1)).getJSONArray("stories") }.getOrNull() ?: return null
        val corpus = Tea.corpus(week, emptyList(), emptyList())
        val stories = (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val headline = o.optString("headline").trim().take(if (kind == PaperKind.PAPER) 90 else 400)
            val quote = o.optString("quote").trim().trim('"', '“', '”').take(200)
            val grounded = if (quote.isEmpty()) kind == PaperKind.LETTER else Tea.honest("“$quote”", corpus)
            if (headline.isEmpty() || !grounded || !Tea.honest(headline, corpus) || Tea.offLimits("$headline $quote", off)) null else PaperStory(headline, quote)
        }.take(4)
        return if (stories.isEmpty()) null else Paper(kind, stories)
    }
}
