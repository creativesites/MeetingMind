package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** The journal's pure rules: the simple tidy, reading Zuri's reply, the calendar, the book's search, and Ask. */
class JournalLogicTest {

    private val today = LocalDate.of(2026, 12, 6)
    private val all = JournalHelpers(tidy = true, title = true, mood = true, day = true, margin = true)

    private fun page(
        id: String, date: LocalDate, text: String = "A page about $id.", created: Long = date.toEpochDay(),
        mood: JournalMood? = null, suggested: JournalMood? = null, voice: Boolean = false, day: JournalDay? = null
    ) = JournalEntry(
        id = id, date = date, createdAt = created, title = "Page $id", paragraphs = listOf(text),
        mood = mood, suggestedMood = suggested, fromVoice = voice, day = day
    )

    // The simple tidy

    @Test fun `tidy drops fillers and said-twice words, and makes a sentence`() {
        assertEquals("So I went to the park today.", JournalTidy.clean("um so I I went to the the park uh today"))
    }

    @Test fun `tidy keeps a sentence's own ending and capitalises each sentence`() {
        assertEquals("It rained. Then it stopped!", JournalTidy.clean("it rained. then it stopped!"))
    }

    @Test fun `a segment that is only filler disappears`() {
        assertEquals("", JournalTidy.clean("um, uh"))
        assertEquals("Hello.", JournalTidy.tidy(listOf("um", "hello")))
    }

    @Test fun `a long pause starts a new paragraph`() {
        assertEquals("First thing.\n\nSecond thing.", JournalTidy.tidy(listOf("first thing", "second thing"), listOf(0L, 3_000L)))
        assertEquals("First thing. Second thing.", JournalTidy.tidy(listOf("first thing", "second thing"), listOf(0L, 800L)))
    }

    @Test fun `every four sentences make a paragraph`() {
        val text = JournalTidy.tidy(listOf("one", "two", "three", "four", "five"))
        assertEquals("One. Two. Three. Four.\n\nFive.", text)
    }

    @Test fun `tidy never reorders or loses the words`() {
        val said = listOf("I called mum about the trip", "she said yes", "we leave on friday")
        val words = JournalTidy.tidy(said).lowercase().split(Regex("[^a-z]+")).filter { it.isNotEmpty() }
        assertEquals(said.joinToString(" ").lowercase().split(" "), words)
    }

    // Reading Zuri's reply

    @Test fun `the reply is read even with words around the JSON`() {
        val reply = """Here you go: {"page":"I walked.\n\nIt helped.","title":"A walk that helped","mood":"light",
            "grateful":["the sun","the sun"],"on_mind":[],"people":["Ama"],"todos":["call the bank"],"wonder_quote":"it helped","wonder":"What else helped?"} Hope that helps."""
        val p = JournalWriterPrompt.parse(reply, all, said = "I walked and it helped")!!
        assertEquals("I walked.\n\nIt helped.", p.page)
        assertEquals("A walk that helped", p.title)
        assertEquals(JournalMood.LIGHT, p.mood)
        assertEquals(listOf("the sun"), p.day!!.grateful)
        assertEquals(listOf("Ama"), p.day!!.people)
        assertEquals(listOf("call the bank"), p.day!!.todos)
        assertEquals("What else helped?", p.wonder)
        assertEquals("it helped", p.wonderQuote)
        assertTrue(p.byZuri)
    }

    @Test fun `a helper that is off is never filled in, even if the model sends it`() {
        val reply = """{"page":"Tidied.","title":"T","mood":"HEAVY","grateful":["x"],"wonder":"Why?"}"""
        val p = JournalWriterPrompt.parse(reply, JournalHelpers(tidy = false, title = false, mood = false, day = false, margin = false))!!
        assertEquals("", p.page)
        assertNull(p.title); assertNull(p.mood); assertNull(p.day); assertNull(p.wonder)
    }

    @Test fun `a question after a spoken page must quote what was said`() {
        val reply = """{"page":"x","wonder_quote":"my mother in law","wonder":"What did she say?"}"""
        assertNull(JournalWriterPrompt.parse(reply, all, said = "I walked and it helped")!!.wonder)
        assertNull(JournalWriterPrompt.parse("""{"page":"x","wonder":"How was your day?"}""", all, said = "I walked")!!.wonder)
    }

    @Test fun `page-only replies leave the page to the tidy`() {
        assertEquals("", JournalWriterPrompt.parse("""{"page":"x","title":"T"}""", all, pageOnly = true)!!.page)
    }

    @Test fun `an unknown mood and an empty day are dropped`() {
        val p = JournalWriterPrompt.parse("""{"page":"x","mood":"ecstatic","grateful":[],"todos":[" "]}""", all)!!
        assertNull(p.mood); assertNull(p.day)
    }

    @Test fun `a reply that is not JSON is null`() {
        assertNull(JournalWriterPrompt.parse("Sorry, I can't help with that.", all))
        assertNull(JournalWriterPrompt.parse("{not json}", all))
    }

    @Test fun `the prompt asks only for what the helpers allow`() {
        val off = JournalWriterPrompt.prompt("hello", JournalHelpers(tidy = true, title = false, mood = false, day = false, margin = false))
        assertTrue("\"title\"" !in off && "\"mood\"" !in off && "\"todos\"" !in off && "\"wonder\"" !in off && "\"wonder_quote\"" !in off)
        val on = JournalWriterPrompt.prompt("hello", all)
        assertTrue("\"title\"" in on && "\"mood\"" in on && "\"todos\"" in on && "\"wonder\"" in on)
        assertTrue(on.trimEnd().endsWith("hello"))
    }

    @Test fun `the day round-trips through JSON`() {
        val d = JournalDay(grateful = listOf("tea"), onMind = listOf("rent"), people = listOf("Kofi"), todos = listOf("pay rent"))
        assertEquals(d, JournalDay.fromJson(d.toJson()))
        assertNull(JournalDay.fromJson("nope"))
    }

    // Moods, the calendar and the book

    @Test fun `the person's circle wins over the Living journal's vibe`() {
        assertEquals(JournalMood.HEAVY, JournalEntries.moodOf(mapOf(JournalKeys.MOOD to "HEAVY", PersonalNoteMeta.MOOD_VIBE to "JOYFUL")))
        assertEquals(JournalMood.LIGHT, JournalEntries.moodOf(mapOf(PersonalNoteMeta.MOOD_VIBE to "GRATEFUL")))
        assertEquals(JournalMood.OKAY, JournalEntries.moodOf(mapOf(PersonalNoteMeta.MOOD_VIBE to "REFLECTIVE")))
        assertNull(JournalEntries.moodOf(emptyMap()))
    }

    @Test fun `the month's ink is each day's latest mood, and a suggestion counts until circled`() {
        val ink = JournalEntries.monthInk(
            listOf(
                page("a", today, created = 1, mood = JournalMood.HEAVY),
                page("b", today, created = 2, mood = JournalMood.LIGHT),
                page("c", today.withDayOfMonth(2), suggested = JournalMood.TIRED),
                page("d", today.withDayOfMonth(3)),
                page("e", today.minusMonths(1))
            ),
            YearMonth.from(today)
        )
        assertEquals(mapOf(6 to JournalMood.LIGHT, 2 to JournalMood.TIRED, 3 to null), ink)
    }

    @Test fun `on this day shows earlier years only, latest first`() {
        val found = JournalEntries.onThisDay(
            listOf(page("now", today), page("y1", today.minusYears(1)), page("y2", today.minusYears(2)), page("near", today.minusYears(1).plusDays(1))),
            today
        )
        assertEquals(listOf("y1", "y2"), found.map { it.id })
    }

    @Test fun `the week line counts days, not pages`() {
        val line = JournalEntries.weekLine(
            listOf(page("a", today), page("b", today), page("c", today.minusDays(1)), page("d", today.minusDays(6)), page("old", today.minusDays(7)), page("future", today.plusDays(1))),
            today
        )
        assertEquals("Pages on 3 of the last 7 days", line)
        assertNull(JournalEntries.weekLine(emptyList(), today))
    }

    @Test fun `the year's ink counts moods per month`() {
        val ink = JournalEntries.yearInk(
            listOf(page("a", LocalDate.of(2026, 1, 3), mood = JournalMood.LIGHT), page("b", LocalDate.of(2026, 1, 9), mood = JournalMood.LIGHT), page("c", LocalDate.of(2026, 3, 1), mood = JournalMood.HEAVY), page("d", LocalDate.of(2025, 1, 1), mood = JournalMood.OKAY)),
            2026
        )
        assertEquals(12, ink.size)
        assertEquals(mapOf(JournalMood.LIGHT to 2), ink[0])
        assertEquals(emptyMap<JournalMood, Int>(), ink[1])
        assertEquals(mapOf(JournalMood.HEAVY to 1), ink[2])
    }

    @Test fun `the book searches the page and the day, and filters`() {
        val entries = listOf(
            page("spoken", today, "Long walk by the river.", voice = true, mood = JournalMood.LIGHT, day = JournalDay(todos = listOf("book the dentist"))),
            page("written", today.minusDays(1), "Quiet evening.", mood = JournalMood.TIRED)
        )
        assertEquals(listOf("spoken"), JournalEntries.search(entries, "RIVER").map { it.id })
        assertEquals(listOf("spoken"), JournalEntries.search(entries, "dentist").map { it.id })
        assertEquals(listOf("written"), JournalEntries.search(entries, "", JournalFilter.WRITTEN).map { it.id })
        assertEquals(listOf("spoken"), JournalEntries.search(entries, "", JournalFilter.WITH_TODOS).map { it.id })
        assertEquals(listOf("written"), JournalEntries.search(entries, "", mood = JournalMood.TIRED).map { it.id })
        assertEquals(2, JournalEntries.search(entries, "  ").size)
    }

    @Test fun `an excerpt ends on a whole word`() {
        val e = page("x", today, "one two three four five six seven eight nine ten")
        assertEquals("one two three…", e.excerpt(16))
        assertEquals(e.paragraphs.first(), e.excerpt(500))
    }

    // Ask, and the letter

    @Test fun `ask reads the pages that share the question's words first`() {
        val entries = listOf(
            page("new", today, "Work was busy."),
            page("run", today.minusDays(40), "I went running by the sea."),
            page("mid", today.minusDays(3), "Cooked dinner.")
        )
        assertEquals("run", JournalAsk.choose("When did I go running?", entries, today, 10_000).first().id)
        assertEquals(3, JournalAsk.choose("When did I go running?", entries, today, 10_000).size)
    }

    @Test fun `ask stays within the budget but always reads one page`() {
        val entries = listOf(page("a", today, "x".repeat(500)), page("b", today.minusDays(1), "y".repeat(500)))
        assertEquals(1, JournalAsk.choose("anything", entries, today, 10).size)
        assertEquals(1, JournalAsk.choose("anything", entries, today, 600).size)
        assertEquals(2, JournalAsk.choose("anything", entries, today, 1_200).size)
    }

    @Test fun `this week looks at this week first`() {
        val entries = listOf(page("old", today.minusDays(20), "Running."), page("recent", today.minusDays(2), "Reading."))
        assertEquals(listOf("recent"), JournalAsk.choose("What did I do about running this week?", entries, today, 10_000).map { it.id })
        // Nothing this week: every page is looked at.
        assertEquals(2, JournalAsk.choose("this week?", listOf(page("old", today.minusDays(20)), page("older", today.minusDays(30))), today, 10_000).size)
    }

    @Test fun `the letter needs two pages from the last seven days`() {
        assertTrue(JournalAsk.letterPages(listOf(page("a", today)), today).isEmpty())
        val two = JournalAsk.letterPages(listOf(page("b", today), page("a", today.minusDays(6)), page("old", today.minusDays(7))), today)
        assertEquals(listOf("a", "b"), two.map { it.id })
    }

    @Test fun `a letter is written once per ISO week`() {
        assertEquals("2026-W49", JournalAsk.weekKey(today))
        assertEquals("2026-W01", JournalAsk.weekKey(LocalDate.of(2026, 1, 1)))
        assertEquals("2026-W53", JournalAsk.weekKey(LocalDate.of(2027, 1, 1)))
    }

    @Test fun `the writing steps follow the processing`() {
        assertEquals(0, speakStepsDone(0, false))
        assertEquals(1, speakStepsDone(25, false))
        assertEquals(2, speakStepsDone(70, false))
        assertEquals(3, speakStepsDone(96, false))
        assertEquals(4, speakStepsDone(10, true))
    }

    @Test fun `JournalViewModel exposes single-Application constructor for AndroidViewModelFactory`() {
        // viewModel() uses AndroidViewModelFactory reflection: getConstructor(Application::class.java).
        val ctor = JournalViewModel::class.java.getConstructor(android.app.Application::class.java)
        assertTrue(java.lang.reflect.Modifier.isPublic(ctor.modifiers))
    }
}
