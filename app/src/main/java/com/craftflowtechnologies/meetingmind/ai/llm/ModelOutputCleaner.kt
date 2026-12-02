package com.craftflowtechnologies.meetingmind.ai.llm

/**
 * Removes what a local model writes that is not the answer: reasoning blocks and leftover turn
 * markers. Applied to every on-device response before any caller parses it, so reasoning text can
 * never be saved as a summary.
 */
object ModelOutputCleaner {

    private val THINK_BLOCK = Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE)

    fun clean(raw: String, stopMarkers: List<String> = DEFAULT_STOP_MARKERS): String {
        var text = THINK_BLOCK.replace(raw, "")
        // A reasoning block the model never closed (it ran out of room) holds no answer at all.
        val openThink = text.indexOf("<think>", ignoreCase = true)
        if (openThink >= 0) text = text.substring(0, openThink)
        // Some distilled models emit the closing tag without the opening one.
        val strayClose = text.lastIndexOf("</think>", ignoreCase = true)
        if (strayClose >= 0) text = text.substring(strayClose + "</think>".length)
        for (marker in stopMarkers) {
            val at = text.indexOf(marker)
            if (at >= 0) text = text.substring(0, at)
        }
        return text.trim()
    }

    val DEFAULT_STOP_MARKERS = listOf(
        "<|im_end|>", "<|endoftext|>", "<|im_start|>", "<|end|>", "<|user|>",
        "<｜end▁of▁sentence｜>", "<｜User｜>", "<end_of_turn>", "<start_of_turn>"
    )
}
