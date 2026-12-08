package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeedDetailsTest {
    @Test fun details_round_trip_through_metadata() {
        val d = SeedDetails(
            kind = SeedKind.DREAM, tags = listOf("travel", "#Japan"), checkOn = LocalDate.of(2027, 1, 4), link = " https://example.com ",
            photo = "/p.jpg", voice = "/v.m4a", voiceMs = 3_000,
            waters = listOf(SeedWater(2, text = "two"), SeedWater(1, path = "/a.jpg", kind = SeedWater.PHOTO))
        )
        val back = SeedKeys.read(SeedKeys.write(d))
        assertEquals(SeedKind.DREAM, back.kind)
        assertEquals(listOf("travel", "Japan"), back.tags)
        assertEquals(LocalDate.of(2027, 1, 4), back.checkOn)
        assertEquals("https://example.com", back.link)
        assertEquals(3_000L, back.voiceMs)
        // Waterings come back oldest first.
        assertEquals(listOf(1L, 2L), back.waters.map { it.at })
        assertTrue(back.waters.first().isPhoto)
    }

    @Test fun empty_or_broken_metadata_reads_as_a_plain_idea() {
        val d = SeedKeys.read(mapOf(SeedKeys.KIND to "NOPE", SeedKeys.WATERS to "{not json", SeedKeys.CHECK to "soon"))
        assertEquals(SeedKind.IDEA, d.kind)
        assertTrue(d.waters.isEmpty())
        assertNull(d.checkOn)
    }

    @Test fun tags_are_cleaned_deduplicated_and_capped() {
        val tags = SeedKeys.cleanTags(listOf(" Food ", "#food", "", "a,b", "1", "2", "3", "4", "5", "6"))
        assertEquals(listOf("Food", "a b", "1", "2", "3", "4"), tags)
    }

    @Test fun waterings_without_words_or_a_file_are_dropped() {
        val w = SeedKeys.waters("""[{"at":5},{"at":6,"text":"ok"},{"text":"no time"}]""")
        assertEquals(listOf(6L), w.map { it.at })
    }

    @Test fun check_dates() {
        val today = LocalDate.of(2026, 12, 8)
        assertEquals(LocalDate.of(2026, 12, 15), SeedKeys.checkDate(SeedCheck.WEEK, today))
        assertEquals(LocalDate.of(2026, 12, 22), SeedKeys.checkDate(SeedCheck.TWO_WEEKS, today))
        assertEquals(LocalDate.of(2027, 1, 8), SeedKeys.checkDate(SeedCheck.MONTH, today))
        assertNull(SeedKeys.checkDate(SeedCheck.NONE, today))
    }

    @Test fun the_sprout_grows_with_each_watering_and_stops_at_full() {
        assertEquals(0.2f, SeedKeys.growth(0), 0.001f)
        assertTrue(SeedKeys.growth(3) > SeedKeys.growth(2))
        assertEquals(1f, SeedKeys.growth(8), 0.001f)
        assertEquals(1f, SeedKeys.growth(40), 0.001f)
    }
}
