package com.craftflowtechnologies.meetingmind.feature.personal.sky

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SkyInsightsTest {
    private val zone = ZoneId.of("UTC")
    private fun at(month: Int, day: Int, hour: Int = 20): Long =
        LocalDateTime.of(2026, month, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    private fun e(id: String, text: String, time: Long, mood: String? = null, tags: List<String> = emptyList()) =
        ReflectionEntry(id, text, time, tags, mood)

    @Test fun `a theme is matched by its plural, its singular and its tags`() {
        assertTrue(SkyInsights.mentions(e("a", "Two inboxes today.", 1), "Inbox"))
        assertTrue(SkyInsights.mentions(e("b", "My inbox.", 1), "Inboxes"))
        assertTrue(SkyInsights.mentions(e("c", "Nothing here.", 1, tags = listOf("Inbox")), "inbox"))
        assertFalse(SkyInsights.mentions(e("d", "Boxing class.", 1), "Box"))
    }

    @Test fun `trend compares with last month, and says nothing when last month was empty`() {
        val october = listOf(e("o1", "Sleep was short.", at(10, 3)), e("o2", "Sleep again.", at(10, 9)), e("o3", "A walk.", at(10, 12)))
        assertEquals("Up from 2 in October.", SkyInsights.trend("Sleep", 4, october, "October"))
        assertEquals("Down from 2 in October.", SkyInsights.trend("Sleep", 1, october, "October"))
        assertEquals("About as often as in October.", SkyInsights.trend("Sleep", 2, october, "October"))
        assertEquals("New this month: it didn't come up in October.", SkyInsights.trend("Inbox", 3, october, "October"))
        assertNull(SkyInsights.trend("Sleep", 3, emptyList(), "October"))
    }

    @Test fun `moods count only the moods people chose, and need two`() {
        val pages = listOf(e("a", "x", 1, "Heavy"), e("b", "x", 2, "Heavy"), e("c", "x", 3, "Heavy"), e("d", "x", 4, "Light"), e("f", "x", 5))
        assertEquals("On those pages you circled Heavy 3 times and Light once.", SkyInsights.moods(pages))
        assertNull(SkyInsights.moods(listOf(e("a", "x", 1, "Heavy"), e("b", "x", 2))))
    }

    @Test fun `alongside names the theme that shares the most reflections, from two`() {
        val inbox = Constellation("Inbox", listOf("a", "b", "c"), 1)
        val sleep = Constellation("Sleep", listOf("b", "c", "d"), 1)
        val walk = Constellation("Walk", listOf("a", "e"), 1)
        assertEquals("Often alongside sleep, in 2 of the same reflections.", SkyInsights.alongside(inbox, listOf(inbox, sleep, walk)))
        assertNull(SkyInsights.alongside(walk, listOf(inbox, walk, Constellation("Rain", listOf("f", "g"), 1))))
    }

    @Test fun `quotes are the sentences about the theme, newest first, one per page, at most three`() {
        val pages = listOf(
            e("a", "Key points. The inbox was loud after the call. Then dinner.", at(11, 2)),
            e("b", "Mornings were calm. Inbox zero for an hour!", at(11, 4)),
            e("c", "No mention at all.", at(11, 5)),
            e("d", "Inbox again.", at(11, 6)),
            e("f", "- inboxes everywhere", at(11, 8))
        )
        val quotes = SkyInsights.quotes("Inbox", pages)
        assertEquals(listOf("f", "d", "b"), quotes.map { it.entryId })
        assertEquals("inboxes everywhere", quotes[0].text)
        assertEquals("Inbox zero for an hour!", quotes[2].text)
    }

    @Test fun `a long sentence is cut at a word, with an ellipsis`() {
        val long = "The inbox " + "kept filling up again ".repeat(20)
        val quote = SkyInsights.sentenceAbout(long, "inbox")!!
        assertTrue(quote.length <= SkyInsights.QUOTE_CHARS + 1)
        assertTrue(quote.endsWith("…"))
        assertFalse(quote.endsWith(" …"))
    }

    @Test fun `the month line counts days, and names a mood only when it is at least half of three or more`() {
        val month = listOf(
            e("a", "x", at(11, 2, 8), "Okay"), e("b", "x", at(11, 2, 21), "Okay"),
            e("c", "x", at(11, 5), "Heavy"), e("d", "x", at(11, 7))
        )
        assertEquals("4 reflections on 3 days. Mostly Okay.", SkyInsights.month(month, zone))
        assertEquals("1 reflection on 1 day.", SkyInsights.month(listOf(e("a", "x", at(11, 2), "Okay")), zone))
        assertNull(SkyInsights.month(emptyList(), zone))
    }

    @Test fun `the headings a recorded page carries never become themes`() {
        val pages = listOf(
            e("a", "Overview. Key points. Cleaned-up note. Garden was lovely.", at(11, 2)),
            e("b", "Overview. Key points. Cleaned-up note. Garden again.", at(11, 3))
        )
        assertEquals(listOf("Garden"), ReflectionThemes.find(pages).map { it.name })
    }

    @Test fun `the read puts the sentences about the theme first and leads with the chosen mood`() {
        val sent = SkyReadInput.select(listOf(e("a", "Dinner was late. The inbox was loud.", 1, "Heavy")), "Inbox")
        assertEquals("Mood: Heavy. The inbox was loud. Dinner was late.", sent.single())
    }
}
