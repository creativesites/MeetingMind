package com.craftflowtechnologies.meetingmind.ai.llm

/**
 * Removes a reasoning model's private thinking from its answer.
 *
 * Reasoning models such as the on-device DeepSeek R1 distill write their working inside
 * `<think>…</think>` before the answer. Left in, it became note titles like "</think>" and
 * leaked into summaries. Three shapes occur:
 * - a whole `<think>…</think>` block, removed;
 * - only a closing `</think>`, because the chat template opened the block in the prompt:
 *   everything up to the last closing tag is thinking, removed;
 * - an opening `<think>` that never closes, because generation ran out of tokens: everything
 *   from it on is thinking, removed.
 */
object ReasoningText {
    private val BLOCK = Regex("<think>.*?</think>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private const val OPEN = "<think>"
    private const val CLOSE = "</think>"

    fun strip(raw: String): String {
        if (!raw.contains("think>", ignoreCase = true)) return raw
        var text = BLOCK.replace(raw, "")
        val close = text.lastIndexOf(CLOSE, ignoreCase = true)
        if (close >= 0) text = text.substring(close + CLOSE.length)
        val open = text.indexOf(OPEN, ignoreCase = true)
        if (open >= 0) text = text.substring(0, open)
        return text.trim()
    }
}
