package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.Speaker
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptTextTest {

    private fun seg(
        id: String,
        startMs: Long,
        endMs: Long,
        text: String,
        speakerId: String? = null,
        speakerName: String? = null,
        cleaned: String? = null,
        edited: Boolean = false
    ) = TranscriptSegment(
        id = id, meetingId = "m1", speakerId = speakerId, speakerName = speakerName,
        startMs = startMs, endMs = endMs, text = text, cleanedText = cleaned, isUserEdited = edited
    )

    private val alice = Speaker("sp1", "m1", 0, "Speaker 1", "Alice", "#000000")
    private val bob = Speaker("sp2", "m1", 1, "Speaker 2", "", "#111111")

    private val conversation = listOf(
        seg("a", 0, 2_000, "Hello there.", speakerId = "sp1"),
        seg("b", 2_500, 4_000, "How are you?", speakerId = "sp1"),
        seg("c", 4_500, 6_000, "Fine, thanks.", speakerId = "sp2"),
        seg("d", 6_500, 8_000, "Good to hear.", speakerId = "sp1"),
    )

    @Test
    fun plainSplitsOnSpeakerChangeAndLongPauses() {
        val out = TranscriptText.format(conversation, listOf(alice, bob))
        assertEquals("Hello there. How are you?\n\nFine, thanks.\n\nGood to hear.", out)
    }

    @Test
    fun plainSplitsOnPauseLongerThanFourSeconds() {
        val segs = listOf(
            seg("a", 0, 1_000, "First part."),
            seg("b", 1_500, 2_000, "Still going."),
            seg("c", 7_000, 8_000, "After a pause."),
        )
        assertEquals("First part. Still going.\n\nAfter a pause.", TranscriptText.format(segs))
    }

    @Test
    fun timesGiveEachSegmentItsOwnParagraph() {
        val segs = listOf(
            seg("a", 370_000, 371_000, "One."),
            seg("b", 371_500, 372_000, "Two."),
        )
        val out = TranscriptText.format(segs, options = TranscriptCopyOptions(times = true))
        assertEquals("[06:10] One.\n\n[06:11] Two.", out)
    }

    @Test
    fun speakersMergeConsecutiveSegmentsWithNamesAndNoGapRule() {
        val segs = listOf(
            seg("a", 0, 1_000, "Hello.", speakerId = "sp1"),
            seg("b", 20_000, 21_000, "Anyone there?", speakerId = "sp1"),
            seg("c", 22_000, 23_000, "Yes.", speakerId = "sp2"),
        )
        val out = TranscriptText.format(
            segs, listOf(alice, bob), TranscriptCopyOptions(speakers = true)
        )
        assertEquals("Alice: Hello. Anyone there?\n\nSpeaker 2: Yes.", out)
    }

    @Test
    fun timesAndSpeakersTogether() {
        val out = TranscriptText.format(
            conversation, listOf(alice, bob),
            TranscriptCopyOptions(times = true, speakers = true)
        )
        assertEquals(
            "[00:00] Alice: Hello there. How are you?\n\n" +
                "[00:04] Speaker 2: Fine, thanks.\n\n" +
                "[00:06] Alice: Good to hear.",
            out
        )
    }

    @Test
    fun speakersWithoutSpeakerInfoPrintsTextOnly() {
        val segs = listOf(seg("a", 0, 1_000, "Just text.", speakerName = null))
        assertEquals("Just text.", TranscriptText.format(segs, options = TranscriptCopyOptions(speakers = true)))
    }

    @Test
    fun speakerNameFallsBackToSegmentNameWhenNoIdentity() {
        val segs = listOf(seg("a", 0, 1_000, "Hi.", speakerName = "Dana"))
        assertEquals("Dana: Hi.", TranscriptText.format(segs, options = TranscriptCopyOptions(speakers = true)))
    }

    @Test
    fun formatTimeUnderAndOverAnHour() {
        assertEquals("00:00", TranscriptText.formatTime(0))
        assertEquals("06:10", TranscriptText.formatTime(370_000))
        assertEquals("59:59", TranscriptText.formatTime(3_599_999))
        assertEquals("1:00:00", TranscriptText.formatTime(3_600_000))
        assertEquals("1:02:05", TranscriptText.formatTime(3_725_000))
        assertEquals("00:00", TranscriptText.formatTime(-500))
    }

    @Test
    fun segmentsAreSortedByStartTime() {
        val segs = listOf(seg("b", 5_000, 6_000, "Second."), seg("a", 0, 1_000, "First."))
        assertEquals("First. Second.", TranscriptText.format(segs))
    }

    @Test
    fun blankSegmentsAreSkipped() {
        val segs = listOf(
            seg("a", 0, 1_000, "Keep."),
            seg("b", 1_100, 2_000, "   "),
            seg("c", 2_100, 3_000, "Also keep."),
        )
        assertEquals("Keep. Also keep.", TranscriptText.format(segs))
        assertEquals("", TranscriptText.format(listOf(seg("x", 0, 1, "  "))))
    }

    @Test
    fun plainCopyUsesRawTextNotCleanedText() {
        val segs = listOf(seg("a", 0, 1_000, "um the raw words", cleaned = "The cleaned words."))
        assertEquals("um the raw words", TranscriptText.format(segs))
    }

    @Test
    fun userEditedTextIsUsedAsStored() {
        val segs = listOf(seg("a", 0, 1_000, "Corrected words.", cleaned = "Stale cleanup.", edited = true))
        assertEquals("Corrected words.", TranscriptText.format(segs, options = TranscriptCopyOptions(tidy = true)))
    }

    @Test
    fun tidyReadsCleanedTextWhenPresentElseText() {
        val segs = listOf(
            seg("a", 0, 1_000, "um raw one", cleaned = "Cleaned one."),
            seg("b", 1_100, 2_000, "Um, so we  go.", cleaned = null),
        )
        assertEquals("Cleaned one. So we go.", TranscriptText.format(segs, options = TranscriptCopyOptions(tidy = true)))
    }

    @Test
    fun tidyCombinesWithTimesAndSpeakers() {
        val segs = listOf(seg("a", 62_000, 63_000, "I I think, um, yes.", speakerId = "sp1"))
        val out = TranscriptText.format(
            segs, listOf(alice),
            TranscriptCopyOptions(times = true, speakers = true, tidy = true)
        )
        assertEquals("[01:02] Alice: I think, yes.", out)
    }

    @Test
    fun tidyRemovesFillersAsWholeWords() {
        assertEquals("We went to the store.", TranscriptText.tidy("We went to the store."))
        assertEquals("So we can go.", TranscriptText.tidy("So we um can go."))
        assertEquals("We, think, yes.", TranscriptText.tidy("We, uh, think, yes."))
        assertEquals("Maybe later.", TranscriptText.tidy("Maybe later. hmm"))
        assertEquals("Ok, then.", TranscriptText.tidy("Ok, umm then."))
        assertEquals("We went on.", TranscriptText.tidy("We ERM went on."))
    }

    @Test
    fun tidyLeavesWordsThatOnlyContainFillers() {
        assertEquals("Umbrella and summer, human.", TranscriptText.tidy("Umbrella and summer, human."))
        assertEquals("Error and hammer.", TranscriptText.tidy("Error and hammer."))
    }

    @Test
    fun tidyCapitalisesAfterLeadingFiller() {
        assertEquals("So we", TranscriptText.tidy("Um, so we"))
        assertEquals("Yes. So we go.", TranscriptText.tidy("Yes. Um, so we go."))
        assertEquals("we go.", TranscriptText.tidy("we um go."))
    }

    @Test
    fun tidyRemovesImmediateRepeatedWords() {
        assertEquals("I think so.", TranscriptText.tidy("I I think so."))
        assertEquals("Go to the store.", TranscriptText.tidy("Go to the the store."))
        assertEquals("That is it.", TranscriptText.tidy("That that is it."))
        assertEquals("I think. I know.", TranscriptText.tidy("I think. I know."))
    }

    @Test
    fun tidyFixesSpacing() {
        assertEquals("Hello, world", TranscriptText.tidy("Hello  ,  world"))
        assertEquals("One, two.", TranscriptText.tidy("One , two."))
        assertEquals("Two words here.", TranscriptText.tidy("Two  words   here."))
        assertEquals("We think.", TranscriptText.tidy("We think um."))
    }

    @Test
    fun wordCountSplitsOnWhitespace() {
        assertEquals(0, TranscriptText.wordCount("   "))
        assertEquals(0, TranscriptText.wordCount(""))
        assertEquals(4, TranscriptText.wordCount("  one two\nthree  four "))
    }
}
