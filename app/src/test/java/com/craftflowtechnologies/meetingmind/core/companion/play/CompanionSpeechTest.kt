package com.craftflowtechnologies.meetingmind.core.companion.play

import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionSpeechTest {

    @Test
    fun speechIsPacedOneSentenceAtATimeWithALongerBreathAfterAQuestion() {
        val text = "You kept this on Monday. Still true? I wonder."
        val parts = CompanionSpeech.pace(text)
        assertEquals(listOf("You kept this on Monday.", "Still true?", "I wonder."), parts.map { it.text })
        assertTrue(parts[1].pauseAfterMs > parts[0].pauseAfterMs)
        assertEquals(0L, parts.last().pauseAfterMs)
        // Each part knows where it starts, so the words can light up as they are spoken.
        parts.forEach { assertEquals(it.text, text.substring(it.start, it.start + it.text.length)) }
    }

    @Test
    fun aLineWithNoFullStopIsStillSpoken() {
        assertEquals(listOf("No full stop here"), CompanionSpeech.pace("No full stop here").map { it.text })
        assertTrue(CompanionSpeech.pace("   ").isEmpty())
    }

    @Test
    fun quotationMarksAreForTheEyeNotTheVoice() {
        assertEquals("From Pricing review, today: we agreed.", CompanionSpeech.forVoice("From “Pricing review”, today: \"we agreed.\""))
    }

    @Test
    fun everyCompanionHasAVoiceWithinWhatSoundsNatural() {
        val styles = CompanionForm.entries.map { CompanionSpeech.style(it) }
        assertTrue(styles.all { it.pitch in 0.8f..1.3f && it.rate in 0.85f..1.15f })
        assertTrue(styles.distinct().size > 1)
    }
}
