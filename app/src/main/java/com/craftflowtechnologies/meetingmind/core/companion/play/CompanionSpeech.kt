package com.craftflowtechnologies.meetingmind.core.companion.play

import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm

/** How a companion sounds on the phone's own voice: each form has its own pitch and pace. */
data class CompanionVoiceStyle(val pitch: Float, val rate: Float)

/** One stretch of speech and the breath after it. [start] is where it begins in the whole text. */
data class SpokenPart(val text: String, val start: Int, val pauseAfterMs: Long)

/** The companion's way of speaking (pure, so pacing is tested). The Android side is ai/voice/CompanionVoice. */
object CompanionSpeech {

    /** Zuri is warm and even; Nas is calm and unhurried; Wren is bright and quick; Page is measured. */
    fun style(form: CompanionForm): CompanionVoiceStyle = when (form) {
        CompanionForm.ZURI -> CompanionVoiceStyle(pitch = 1.05f, rate = 1.0f)
        CompanionForm.NAS -> CompanionVoiceStyle(pitch = 0.94f, rate = 0.93f)
        CompanionForm.WREN -> CompanionVoiceStyle(pitch = 1.22f, rate = 1.07f)
        CompanionForm.PAGE -> CompanionVoiceStyle(pitch = 1.0f, rate = 0.96f)
    }

    /**
     * Conversational pacing: one sentence at a time, a short breath after each, a longer one after a
     * question (so it lands) and before a quotation's follow-up. The last part has no pause.
     */
    fun pace(text: String): List<SpokenPart> {
        val parts = mutableListOf<SpokenPart>()
        val matcher = Regex("""[^.!?…]+[.!?…]+[”"')\]]*\s*|[^.!?…]+$""")
        for (m in matcher.findAll(text)) {
            val raw = m.value
            val spoken = raw.trim()
            if (spoken.isEmpty()) continue
            val lead = raw.length - raw.trimStart().length
            val bare = spoken.trimEnd('”', '"', '\'', ')', ']')
            val pause = when {
                bare.endsWith("?") -> 420L
                bare.endsWith(":") || bare.endsWith("…") -> 360L
                else -> 260L
            }
            parts += SpokenPart(spoken, m.range.first + lead, pause)
        }
        if (parts.isNotEmpty()) parts[parts.lastIndex] = parts.last().copy(pauseAfterMs = 0L)
        return parts
    }

    /** What the engine is given to say: quotation marks and dashes are for the eye, not the voice. */
    fun forVoice(text: String): String = text.replace(Regex("""[“”"]"""), "").replace(" · ", ", ").replace("—", ", ")
}
