package com.craftflowtechnologies.meetingmind.core.calendar

/**
 * Reads the free-text request the Scheduler starts from: "Design sync with Thandi this week, 30
 * minutes". Pure and deliberately small: it takes a duration, a morning or afternoon preference and
 * a title, and leaves anything else in the title as the person typed it.
 */
object BookingRequest {

    data class Parsed(val title: String, val durationMin: Int?, val preference: TimePreference)

    private val duration = Regex("""(\d{1,3})\s*(hours?|hrs?|h|minutes?|mins?|m)\b""", RegexOption.IGNORE_CASE)
    private val timing = Regex("""\b(this|next)?\s*(in the )?(morning|afternoon)\b""", RegexOption.IGNORE_CASE)
    private val week = Regex("""\b(this|next)\s+week\b""", RegexOption.IGNORE_CASE)

    fun parse(text: String): Parsed {
        val trimmed = text.trim()
        val match = duration.find(trimmed)
        val minutes = match?.let {
            val n = it.groupValues[1].toInt()
            if (it.groupValues[2].lowercase().startsWith("h")) n * 60 else n
        }?.takeIf { it in 5..480 }

        val preference = when {
            Regex("""\bmorning\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) -> TimePreference.MORNING
            Regex("""\bafternoon\b""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed) -> TimePreference.AFTERNOON
            else -> TimePreference.ANY
        }

        var title = trimmed
        if (match != null) title = title.removeRange(match.range)
        title = timing.replace(title, "")
        title = week.replace(title, "")
        title = title
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
            .trim(',', ';', '-', '–', ' ')
            .trim()
        title = title.replaceFirstChar { it.uppercaseChar() }

        return Parsed(title = title.ifBlank { "Meeting" }, durationMin = minutes, preference = preference)
    }
}
