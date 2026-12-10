package com.craftflowtechnologies.meetingmind.ai.transcript

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTranscriptParser
import com.craftflowtechnologies.meetingmind.ai.pipeline.DeterministicTranscriptStructureEngine
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The cloud transcript's paragraphs. A one-person lecture from the cloud used to come back as many
 * two-line blocks, because the cloud's sentences went through rules tuned for the phone's VAD
 * fragments (a 1.5 s pause ended a "General" paragraph). These tests measure that on word streams
 * shaped like the cloud's (punctuated words, real pauses between sentences) and pin the fix.
 */
class CloudParagraphsTest {

    private val lectureSentences = listOf(
        "Good morning everyone and welcome back.",
        "Today we are going to look at how memory works in the brain.",
        "Last week we talked about the hippocampus and its role in forming new memories.",
        "Remember that it does not store memories forever.",
        "Instead it works like a librarian that files them away.",
        "So the question for today is where those memories end up.",
        "There are three main ideas we will cover.",
        "The first is consolidation, which happens mostly while we sleep.",
        "The second is retrieval, and why we sometimes forget.",
        "The third is how emotion makes some memories stronger than others.",
        "Let us start with consolidation.",
        "When you learn something new the connections between neurons are fragile.",
        "During sleep the brain replays the day and strengthens the important ones.",
        "That is why students who sleep after studying remember more.",
        "Now some of you are thinking, but I study better at night.",
        "That may be true for attention, but not for long term memory.",
        "Moving on to retrieval.",
        "Every time you recall a memory you rebuild it a little.",
        "This makes memory flexible, but it also makes it unreliable.",
        "Witnesses in court can be completely sure and still be wrong."
    )

    /** Words for [sentences] by one speaker; pauses between sentences follow [pauseFor]. */
    private fun words(sentences: List<String>, speaker: String? = "spk_1", startMs: Long = 0, pauseFor: (Int) -> Long): List<CanonicalWord> {
        val out = mutableListOf<CanonicalWord>()
        var t = startMs
        sentences.forEachIndexed { si, sentence ->
            sentence.split(" ").forEach { w ->
                out += CanonicalWord("w${out.size}_$startMs", w, t, t + 280, speaker, AttributionConfidence.HIGH, source = TranscriptSource.GEMINI_VERBATIM)
                t += 320
            }
            t += pauseFor(si)
        }
        return out
    }

    /** A natural lecturer: mostly short pauses, a 1.6-2.4 s breath every few sentences. */
    private val naturalPauses: (Int) -> Long = { i -> if (i % 3 == 2) 1_600L + (i % 4) * 250 else 450L + (i % 2) * 300 }

    private fun assemble(words: List<CanonicalWord>, type: RecordingType, engine: com.craftflowtechnologies.meetingmind.ai.pipeline.TranscriptStructureEngine) =
        CanonicalTranscriptAssembler.assemble(
            meetingId = "m", words = words, recordingType = type, singleSpeakerMode = false,
            metadata = TranscriptMetadata(meetingId = "m", processingMode = "INTERNET", transcriptionEngine = "gemini"),
            structureEngine = engine
        )

    @Test fun `a one-person lecture reads as a few full paragraphs, not a block per breath`() {
        val w = words(lectureSentences, pauseFor = naturalPauses)
        val before = assemble(w, RecordingType.GENERAL, DeterministicTranscriptStructureEngine).paragraphs
        val after = assemble(w, RecordingType.GENERAL, CanonicalTranscriptAssembler.structureEngineFor(w)).paragraphs
        println("single speaker, 20 sentences: old engine ${before.size} paragraphs, cloud engine ${after.size}")
        assertTrue("the old rules fragment it (${before.size})", before.size >= 6)
        assertTrue("cloud paragraphs: ${after.size}", after.size in 2..4)
        // Every paragraph ends at a sentence end, and nothing was added, lost or reordered.
        after.forEach { assertTrue(it.text, UtteranceBuilder.endsSentence(it.text)) }
        assertEquals(lectureSentences.joinToString(" "), after.joinToString(" ") { it.text })
        assertEquals(w.map { it.id }, after.flatMap { it.wordIds })
    }

    @Test fun `the quality evaluator agrees the cloud paragraphs are less fragmented`() {
        val w = words(lectureSentences, pauseFor = naturalPauses)
        val before = TranscriptQualityEvaluator.evaluate(assemble(w, RecordingType.GENERAL, DeterministicTranscriptStructureEngine))
        val after = TranscriptQualityEvaluator.evaluate(assemble(w, RecordingType.GENERAL, CanonicalTranscriptAssembler.cloudParagraphs))
        println("meanParagraphWords old=${before.meanParagraphWords} new=${after.meanParagraphWords}; fragmentation old=${before.fragmentationRate} new=${after.fragmentationRate}")
        // Measured on this fixture: 7 paragraphs of ~28 words become 4 of ~50.
        assertTrue(after.paragraphCount < before.paragraphCount)
        assertTrue(after.meanParagraphWords > before.meanParagraphWords * 1.5)
        assertTrue(after.fragmentationRate <= before.fragmentationRate)
        assertTrue(after.incompleteSentenceRate <= before.incompleteSentenceRate)
    }

    @Test fun `a long silence still starts a new paragraph`() {
        val w = words(lectureSentences.take(6), pauseFor = { i -> if (i == 2) 7_000L else 500L })
        val p = assemble(w, RecordingType.LECTURE, CanonicalTranscriptAssembler.cloudParagraphs).paragraphs
        assertEquals(2, p.size)
        assertTrue(p[0].text.endsWith("forming new memories."))
    }

    @Test fun `a sentence is never cut at a pause before it is finished`() {
        val sentences = listOf("We need to decide whether we", "ship on Friday or wait for the audit.", "I think we wait.")
        // A long thinking pause in the middle of the first sentence.
        val w = words(sentences, pauseFor = { i -> if (i == 0) 3_500L else 400L })
        val p = assemble(w, RecordingType.MEETING, CanonicalTranscriptAssembler.cloudParagraphs).paragraphs
        assertEquals(1, p.size)
        assertEquals(sentences.joinToString(" "), p[0].text)
    }

    @Test fun `a short reply from someone else is its own paragraph, never absorbed`() {
        val a1 = words(listOf("So the plan is to launch the pilot in March.", "Does that work for everyone?"), "spk_1", 0) { 400L }
        val b = words(listOf("Yes."), "spk_2", a1.last().endMs + 300) { 0L }
        val a2 = words(listOf("Great, then let us talk budget.", "We have about forty thousand to spend."), "spk_1", b.last().endMs + 300) { 400L }
        val p = assemble(a1 + b + a2, RecordingType.MEETING, CanonicalTranscriptAssembler.cloudParagraphs).paragraphs
        assertEquals(listOf("spk_1", "spk_2", "spk_1"), p.map { it.speakerId })
        assertEquals("Yes.", p[1].text)
    }

    @Test fun `a slow speaker's ordinary pauses are judged against their own rhythm`() {
        // Every sentence is followed by 2 s: that is this preacher's normal breath, not a paragraph break each time.
        val w = words(lectureSentences, pauseFor = { 2_000L })
        val p = assemble(w, RecordingType.SERMON, CanonicalTranscriptAssembler.cloudParagraphs).paragraphs
        assertTrue("paragraphs: ${p.size}", p.size in 2..4)
    }

    @Test fun `phone words keep the phone's paragraph rules`() {
        val w = words(lectureSentences.take(3), pauseFor = { 400L }).map { it.copy(source = TranscriptSource.LOCAL_ASR) }
        assertTrue(CanonicalTranscriptAssembler.structureEngineFor(w) === DeterministicTranscriptStructureEngine)
        assertTrue(CanonicalTranscriptAssembler.structureEngineFor(words(lectureSentences.take(3), pauseFor = { 400L })) === CanonicalTranscriptAssembler.cloudParagraphs)
    }

    @Test fun `an unlabelled cloud turn inside one speaker's speech is theirs with low confidence`() {
        val w = words(listOf("One two three.", "Four five six."), pauseFor = { 300L })
        val gapped = w.mapIndexed { i, x -> if (i in 2..3) x.copy(speakerId = null, attribution = AttributionConfidence.NONE) else x }
        val filled = GeminiTranscriptParser.fillUnlabelled(gapped)
        assertTrue(filled.all { it.speakerId == "spk_1" })
        assertEquals(AttributionConfidence.LOW, filled[2].attribution)
        assertEquals(AttributionConfidence.HIGH, filled[0].attribution)
        // Between two different speakers there is no evidence: it stays unattributed.
        val between = gapped.mapIndexed { i, x -> if (i >= 4) x.copy(speakerId = "spk_2") else x }
        val kept = GeminiTranscriptParser.fillUnlabelled(between)
        assertFalse(kept.subList(2, 4).any { it.speakerId != null })
    }
}
