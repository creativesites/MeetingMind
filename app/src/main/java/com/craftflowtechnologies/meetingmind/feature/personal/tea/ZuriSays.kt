package com.craftflowtechnologies.meetingmind.feature.personal.tea

import java.time.LocalDate

/*
 * The things Zuri says without asking a model: on arriving somewhere, after a page is kept, and what
 * the button shows. All of it comes from real things on the phone. Nothing Android here.
 */

data class Said(val feel: TeaFeel, val line: String)

/** A page as far as the weather cares. */
data class DayPage(val date: LocalDate, val mood: String?, val text: String)

object ZuriSays {
    /** Heavy when the newest page of today or yesterday was circled heavy, or reads that way. */
    fun heavyDay(newest: DayPage?, today: LocalDate): Boolean =
        newest != null && !newest.date.isBefore(today.minusDays(1)) && (newest.mood == "heavy" || Tea.heavy(newest.text))

    /* ---------- each place's own remark ---------- */

    fun journal(pages: Int) = if (pages == 0) Said(TeaFeel.WONDER, "Your tree is waiting for its first page.")
    else Said(TeaFeel.WONDER, "$pages ${if (pages == 1) "page" else "pages"} in this tree. Give it a shake.")

    fun seeds(ideas: Int) = if (ideas == 0) Said(TeaFeel.WONDER, "An empty jar. Say something before it gets away.")
    else Said(TeaFeel.GIGGLE, "Fling one. See which idea it wakes up.")

    fun practices(done: Int, first: String?) = when {
        done > 0 -> Said(TeaFeel.PROUD, "$done done today. Look at that basket.")
        first != null -> Said(TeaFeel.SIDE, "“${first.take(32)}”. Is it still first, or is it lunch already?")
        else -> Said(TeaFeel.SIDE, "Empty beds. Suspicious.")
    }

    fun sky(stars: Int) = if (stars == 0) Said(TeaFeel.WONDER, "Stand here and look up.")
    else Said(TeaFeel.WONDER, "$stars ${if (stars == 1) "star" else "stars"} up there ${if (stars == 1) "is" else "are"} yours. Look up.")

    /** [ready] is only ever the name of something whose day has come. */
    fun keepsakes(ready: String?) = if (ready != null) Said(TeaFeel.GASP, "“${ready.take(32)}” is ready. I have NOT peeked.")
    else Said(TeaFeel.SIDE, "Shake one. I won’t tell.")

    fun privacy(locked: Boolean) = if (locked) Said(TeaFeel.HUSH, "Nobody gets past the dog.")
    else Said(TeaFeel.PROUD, "Your yard, your rules. Throw the ball?")

    fun garden(reads: TeaReads, fresh: Boolean) = when {
        reads == TeaReads.UNASKED -> Said(TeaFeel.GASP, "You’re here! Sit, sit, sit.")
        fresh -> Said(TeaFeel.GASP, "I’ve been dying to tell you something.")
        else -> Said(TeaFeel.WONDER, "Tea’s hot. I’ve been thinking about you.")
    }

    /** On a heavy day, or past the lock where pages live, the place's own remark gives way. */
    fun arrival(own: Said?, heavy: Boolean, locked: Boolean, holdsPages: Boolean): Said? = when {
        locked && holdsPages -> Said(TeaFeel.HUSH, "Locked. My lips are sealed.")
        heavy -> Said(TeaFeel.SOFT, "Hey. No rush today.")
        else -> own
    }

    /** What the button by Zuri says, or null for just the face. Silent past the lock. */
    fun badge(locked: Boolean, heavy: Boolean, reads: TeaReads, fresh: String?, paperWaiting: Boolean): String? = when {
        locked -> null
        heavy -> "Sit with me"
        reads == TeaReads.UNASKED -> "I have so much to tell you"
        paperWaiting -> "The Tea is out"
        fresh != null -> "Tea: ${fresh.take(24)}"
        else -> null
    }

    /**
     * What Zuri says about a page just kept. Worked out on the phone, so it is instant and costs
     * nothing. Without a yes to reading the journal it says only that it didn't look.
     */
    fun remark(text: String, mood: String?, mayRead: Boolean, off: List<String>, names: List<String>): Said {
        if (!mayRead) return Said(TeaFeel.PROUD, "Kept. I didn’t look. (I wanted to.)")
        if (mood == "heavy" || Tea.heavy(text)) return Said(TeaFeel.SOFT, "I read it. I’m right here.")
        val who = names.firstOrNull { !it.startsWith("my ", ignoreCase = true) && it in text && !Tea.offLimits(it, off) }
        if (who != null) return Said(TeaFeel.GASP, "$who! I need more about $who.")
        val last = text.split(Regex("(?<=[.!?])\\s+|\\n+")).map { it.trim() }
            .lastOrNull { it.length in 8..63 && !Tea.offLimits(it, off) }
        return if (last != null) Said(Tea.feelFor(last), "“${last.trimEnd('.', '!', '?')}.” You can’t just write that and leave.")
        else Said(TeaFeel.WONDER, "Ooh, a new one.")
    }
}
