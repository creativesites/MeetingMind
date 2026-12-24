package com.craftflowtechnologies.meetingmind.ai.faith

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureDetector
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SermonExtractionTest {

    private val segments = listOf(
        TranscriptSegment(id = "s1", meetingId = "m", speakerName = "Pastor James", startMs = 0, endMs = 20_000,
            text = "Good morning church. Turn with me to Hebrews chapter eleven verse one."),
        TranscriptSegment(id = "s2", meetingId = "m", speakerName = "Pastor James", startMs = 20_000, endMs = 60_000,
            text = "Faith is not a feeling, it is trust in a person. As Romans eight twenty eight says, all things work together."),
        TranscriptSegment(id = "s3", meetingId = "m", speakerName = "Pastor James", startMs = 60_000, endMs = 90_000,
            text = "This week, call someone who is struggling and pray with them.")
    )

    private val good = """
        {"title":"Faith that holds",
         "main_scripture":[{"reference":"Hebrews 11:1","segment_ids":["s1"]},{"reference":"Hezekiah 3:1","segment_ids":["s1"]}],
         "key_message":{"text":"Faith is trust in a person, not a feeling.","segment_ids":["s2"]},
         "key_points":[{"text":"Faith is trust","segment_ids":["s2"]},{"text":"Invented point","segment_ids":["nope"]}],
         "quotes":[{"text":"Faith is not a feeling, it is trust in a person","segment_ids":["s1"]},{"text":"God wants you rich and happy","segment_ids":["s2"]}],
         "application":{"text":"Call someone struggling and pray with them","segment_ids":["s3"]},
         "prayer_points":[],
         "reflection_questions":[{"text":"Who could you call this week?","segment_ids":["s3"]}]}
    """.trimIndent()

    @Test
    fun `only cited, real, verbatim content survives`() {
        val e = SermonExtractionParser.parse("```json\n$good\n```", segments)!!
        assertEquals("Faith that holds", e.title)
        // A book that doesn't exist is dropped; the real one is kept with its citation.
        assertEquals(listOf("Hebrews 11:1"), e.mainScripture.map { it.reference.display() })
        // A point citing a paragraph that doesn't exist is dropped.
        assertEquals(listOf("Faith is trust"), e.keyPoints.map { it.text })
        // A made-up quote is dropped; a real one with the wrong citation is re-anchored.
        assertEquals(1, e.quotes.size)
        assertEquals(listOf("s2"), e.quotes.single().segmentIds)
        assertEquals("s3", e.application!!.segmentIds.single())
    }

    @Test
    fun `garbage from the model is not a sermon`() {
        assertNull(SermonExtractionParser.parse("I think the sermon was about faith.", segments))
    }

    @Test
    fun `every faith prompt carries the faith clause and the fidelity contract`() {
        val prompt = FaithPrompts.sermonPrompt(segments)
        assertTrue(prompt.contains(FaithPrompts.FAITH_CONTRACT.trim()))
        assertTrue(prompt.contains("interpret, explain or apply scripture in your own voice"))
        assertTrue(prompt.contains("[s1] Pastor James:"))
    }

    @Test
    fun `detection pins each reference to its paragraph and moment`() {
        val found = ScriptureDetector.detect(segments)
        assertEquals(listOf("Hebrews 11:1", "Romans 8:28"), found.map { it.reference.display() })
        assertEquals("s2", found[1].segmentId)
        assertTrue(found[1].startMs in 20_000..60_000)
    }

    @Test
    fun `the note has sections in order with evidence behind every item`() {
        val e = SermonExtractionParser.parse(good, segments)!!
        val g = SermonNoteBuilder.build("n", "m", segments, e, ScriptureDetector.detect(segments))
        val headings = g.blocks.filter { it.type == NoteBlockType.HEADING_2 }.map { it.content.text }
        assertEquals(listOf("Scripture", "Main message", "Key points", "Memorable quotes", "Application", "Questions to reflect on", "Scripture references"), headings)
        val scripture = g.blocks.filter { it.type == NoteBlockType.SCRIPTURE }
        assertTrue(scripture.all { it.payload["startMs"] != null && it.payload["meetingId"] == "m" })
        assertEquals(scripture.size, g.refs.size)
        assertTrue(g.blocks.filter { it.source == BlockSource.AI && it.type != NoteBlockType.HEADING_2 }.all { it.sourceSegmentIds.isNotEmpty() })
        assertEquals(NoteBlockType.TRANSCRIPT_EXCERPT, g.blocks.first { it.sectionKey == "quotes" && it.type != NoteBlockType.HEADING_2 }.type)
    }

    @Test
    fun `with no model the note still lists the scripture that was read`() {
        val g = SermonNoteBuilder.build("n", "m", segments, null, ScriptureDetector.detect(segments))
        assertEquals(listOf("Scripture", "Scripture references"), g.blocks.filter { it.type == NoteBlockType.HEADING_2 }.map { it.content.text })
    }

    @Test
    fun `without AI the note says why, at the top, and still lists the scripture`() {
        val g = SermonNoteBuilder.build("n", "m", segments, null, ScriptureDetector.detect(segments),
            unavailableReason = "no AI model is available on this phone")
        val first = g.blocks.first()
        assertEquals(NoteBlockType.PARAGRAPH, first.type)
        assertEquals(SermonNoteBuilder.KEY_STATUS, first.sectionKey)
        assertEquals(
            "Sermon notes couldn't be generated (no AI model is available on this phone). The transcript and scripture are below. " +
                "Use Retry sermon notes in the recording menu to try again.",
            first.content.text
        )
        assertTrue(g.blocks.any { it.type == NoteBlockType.SCRIPTURE })
        assertTrue(SermonNoteBuilder.KEY_STATUS in g.keys)
    }

    @Test
    fun `a written sermon note has no unavailable line`() {
        val e = SermonExtractionParser.parse(good, segments)!!
        val g = SermonNoteBuilder.build("n", "m", segments, e, ScriptureDetector.detect(segments))
        assertTrue(g.blocks.none { it.sectionKey == SermonNoteBuilder.KEY_STATUS })
    }

    @Test
    fun `long sermons are read in parts and merged`() = runBlocking {
        val many = (1..60).map { i ->
            TranscriptSegment(id = "p$i", meetingId = "m", startMs = i * 10_000L, endMs = i * 10_000L + 9_000, text = "Point number $i is that grace is enough for every day. ".repeat(4))
        }
        val calls = mutableListOf<String>()
        val model = object : LanguageModel {
            override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
                calls += prompt
                val id = Regex("\\[(p\\d+)]").find(prompt)!!.groupValues[1]
                return AiResult.Success("""{"key_points":[{"text":"Grace from $id","segment_ids":["$id"]}]}""")
            }
        }
        val engine = SermonExtractionEngine(model, contextTokens = 4096)
        val result = engine.extract(many) as AiResult.Success
        assertTrue("expected several parts, got ${calls.size}", calls.size > 1)
        assertTrue(calls.first().contains("part 1 of"))
        // One call per part, and one over all of them for the title and message.
        val partCalls = calls.count { it.contains("Transcript:") }
        assertEquals(partCalls + 1, calls.size)
        assertEquals(partCalls.coerceAtMost(16), result.value.keyPoints.size)
    }

    @Test
    fun `the shape, the verses and the English of a vernacular quote are kept`() {
        val shona = listOf(TranscriptSegment(id = "a", meetingId = "m", startMs = 0, endMs = 10_000, text = "Kutenda hakusi manzwiro, kuvimba nemunhu."))
        val e = SermonExtractionParser.parse(
            """{"shape":"passage","key_points":[{"text":"Faith rests on a person","label":"Verse 1","segment_ids":["a"]}],
               "quotes":[{"text":"Kutenda hakusi manzwiro","english":"Faith is not a feeling","segment_ids":["a"]}]}""", shona)!!
        assertEquals(SermonShape.PASSAGE, e.shape)
        assertEquals("Verse 1", e.keyPoints.single().label)
        assertEquals("Faith is not a feeling", e.quotes.single().english)
        val blocks = SermonNoteBuilder.build("n", "m", shona, e, emptyList()).blocks
        assertTrue(blocks.any { it.content.text == "Through the passage" })
        assertTrue(blocks.any { it.content.text == "Verse 1: Faith rests on a person" })
        assertTrue(blocks.any { it.content.text == "In English: Faith is not a feeling" })
    }

    @Test
    fun `marks and the known shape reach the prompt`() {
        val p = FaithPrompts.sermonPrompt(segments, hints = SermonHints(
            marks = listOf(SermonMark("Highlight", 30_000, "call Mum"), SermonMark("Note", 3_000_000)),
            shape = SermonShape.STORY, lines = listOf("Church: Living Waters")))
        assertTrue(p.contains("Highlight at 30s: call Mum"))
        // A mark far outside this part is not sent with it.
        assertTrue(!p.contains("Note at 3000s"))
        assertTrue(p.contains("It was preached as \"story\""))
        assertTrue(p.contains("- Church: Living Waters"))
    }

    @Test
    fun `a long sermon is titled from all its parts, not its opening`() = runBlocking {
        val long = (0 until 60).map { TranscriptSegment(id = "p$it", meetingId = "m", startMs = it * 60_000L, endMs = (it + 1) * 60_000L, text = "Words about grace. ".repeat(20)) }
        var outlined = false
        val model = object : LanguageModel {
            override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> =
                if (prompt.contains("consecutive parts of one sermon")) {
                    outlined = true
                    AiResult.Success("""{"shape":"story","title":"Grace all the way","key_message":{"text":"Grace holds.","segment_ids":["p59"]}}""")
                } else AiResult.Success("""{"title":"Opening","key_points":[{"text":"A point ${prompt.length}","segment_ids":["p0"]}]}""")
        }
        val e = (SermonExtractionEngine(model, 6_000).extract(long) as AiResult.Success).value
        assertTrue(outlined)
        assertEquals("Grace all the way", e.title)
        assertEquals(SermonShape.STORY, e.shape)
        assertEquals("Grace holds.", e.keyMessage!!.text)
    }
}
