package com.craftflowtechnologies.meetingmind.ai.asr

/**
 * Turns the app's language choice into the code Whisper expects.
 *
 * Whisper takes its own two-letter codes and auto-detects when given an empty string. The app
 * stores some languages with three-letter codes ("sna", "afr", "swa"), and phone locales arrive
 * as "en-US" or "pt_BR". Any language Whisper has no code for becomes "" so it auto-detects
 * instead of failing.
 */
internal object WhisperLanguage {

    /** App codes that Whisper spells differently. */
    private val APP_TO_WHISPER = mapOf("sna" to "sn", "afr" to "af", "swa" to "sw")

    /**
     * The language codes Whisper large-v3 accepts (its tokenizer's language list, 100 entries
     * including Cantonese "yue").
     */
    internal val SUPPORTED_CODES: Set<String> = """
        en zh de es ru ko fr ja pt tr pl ca nl ar sv it id hi fi vi he uk el ms cs ro da hu ta no
        th ur hr bg lt la mi ml cy sk te fa lv bn sr az sl kn et mk br eu is hy ne mn bs kk sq sw
        gl mr pa si km sn yo so af oc ka be tg sd gu am yi lo uz fo ht ps tk nn mt sa lb my bo tl
        mg as tt haw ln ha ba jw su yue
    """.trim().split(Regex("\\s+")).toSet()

    /**
     * "en-US" → "en", "pt_BR" → "pt", "sna" → "sn", "  EN " → "en".
     * Returns "" (auto-detect) for null, blank, "auto", and any code Whisper does not support.
     */
    fun toWhisperCode(appCode: String?): String {
        val base = appCode.orEmpty().trim().lowercase().substringBefore('-').substringBefore('_')
        if (base.isEmpty() || base == "auto") return ""
        val code = APP_TO_WHISPER[base] ?: base
        return if (code in SUPPORTED_CODES) code else ""
    }
}
