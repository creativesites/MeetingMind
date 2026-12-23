package com.craftflowtechnologies.meetingmind.core.youtube

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiYouTubeEngine
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.model.BlockSource
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Reading a video in time slices, as it streams, and studying what came back. */
class YouTubeReadingTest {

    private fun reply(from: Long, end: Boolean?, text: String = "words from $from", to: Long = from + 890) = buildString {
        append("""{"videoTitle":"A long class","detectedCategory":"LECTURE","segments":[""")
        append("""{"startSeconds":$from,"endSeconds":$to,"speaker":"Ada","text":"$text"}],""")
        append(""""retentionBytes":[{"title":"Idea: $text","detail":"Why it matters","startSeconds":$from}],""")
        append(""""thingsToTry":["Review the slides"],"summary":"Part."""")
        if (end != null) append(""","reachedEndOfVideo":$end""")
        append("}")
    }

    private fun transport(seen: MutableList<GeminiRequest>, answer: (GeminiRequest) -> AiResult<String>) = object : GeminiTransport {
        override fun isConfigured() = true
        override suspend fun execute(request: GeminiRequest): AiResult<String> { seen += request; return answer(request) }
    }

    private fun read(seen: MutableList<GeminiRequest>, live: MutableList<YouTubeLive> = mutableListOf(), answer: (GeminiRequest) -> AiResult<String>) =
        runBlocking { GeminiYouTubeEngine(transport(seen, answer)).extractVideo("https://youtu.be/dQw4w9WgXcQ") { live += it } }

    @Test fun `a long video is read slice by slice until the end`() {
        val seen = mutableListOf<GeminiRequest>()
        val live = mutableListOf<YouTubeLive>()
        val result = read(seen, live) { r -> AiResult.Success(reply(r.externalMediaStartSeconds!!, end = r.externalMediaStartSeconds == 1800L)) }
        val value = (result as AiResult.Success).value
        assertEquals(listOf(0L, 900L, 1800L), seen.map { it.externalMediaStartSeconds })
        assertEquals(listOf(900L, 1800L, 2700L), seen.map { it.externalMediaEndSeconds })
        assertEquals(listOf(0L, 900_000L, 1_800_000L), value.retentionBytes.map { it.startMs })
        assertEquals(listOf("Review the slides"), value.thingsToTry)
        assertFalse(value.partial)
        assertEquals(3, live.last().lineCount)
        assertEquals(3, live.last().moments.size)
    }

    @Test fun `times counted from the start of a clip are moved to their place in the video`() {
        val seen = mutableListOf<GeminiRequest>()
        val result = read(seen) { r -> AiResult.Success(reply(0, end = r.externalMediaStartSeconds != 0L, text = "part ${r.externalMediaStartSeconds}", to = 890)) }
        val value = (result as AiResult.Success).value
        assertEquals(listOf(0L, 900_000L), value.retentionBytes.map { it.startMs })
        assertTrue(value.words.first { it.text == "900" }.startMs >= 900_000L)
    }

    @Test fun `a part that repeats what was heard adds nothing and ends the reading`() {
        val seen = mutableListOf<GeminiRequest>()
        val line = "This same long sentence comes back again and again from the service."
        val result = read(seen) { AiResult.Success(reply(0, end = false, text = line)) }
        assertEquals(line.split(" ").size, (result as AiResult.Success).value.words.size)
        assertEquals(2, seen.size)
    }

    @Test fun `a later part that fails keeps what was read and says it is partial`() {
        val result = read(mutableListOf()) { r ->
            if (r.externalMediaStartSeconds == 0L) AiResult.Success(reply(0, end = false))
            else AiResult.Failed("Writing failed: Gemini is unavailable right now. Try again shortly.")
        }
        assertTrue((result as AiResult.Success).value.partial)
    }

    @Test fun `a slice past the end of the video is the end, not a loss`() {
        val result = read(mutableListOf()) { r ->
            if (r.externalMediaStartSeconds == 0L) AiResult.Success(reply(0, end = false))
            else AiResult.Failed("Writing failed: Gemini rejected the request. start_offset is past the end")
        }
        assertFalse((result as AiResult.Success).value.partial)
    }

    @Test fun `a refused clip is read whole instead`() {
        val seen = mutableListOf<GeminiRequest>()
        val result = read(seen) { r ->
            if (r.externalMediaStartSeconds != null) AiResult.Failed("Writing failed: Gemini rejected the request.")
            else AiResult.Success(reply(0, end = false))
        }
        assertTrue(result is AiResult.Success)
        assertEquals(2, seen.size)
    }

    @Test fun `nothing read is a failure with the reason`() {
        val result = read(mutableListOf()) { AiResult.Failed("Writing failed: the video is private.") }
        assertEquals("Writing failed: the video is private.", (result as AiResult.Failed).message)
    }

    @Test fun `complete objects come out of a reply while it is still arriving`() {
        val parser = YouTubeStreamParser(setOf("segments"))
        val text = """{"videoTitle":"Braces } and \"quotes\"","segments":[{"text":"a { b ] c"},{"text":"second"},{"text":"cut of"""
        val items = text.chunked(3).flatMap { parser.feed(it) }
        assertEquals(listOf("a { b ] c", "second"), items.map { it.second.getString("text") })
        assertEquals("Braces } and \"quotes\"", parser.string("videoTitle"))
        assertNull(parser.boolean("reachedEndOfVideo"))
    }

    @Test fun `times in a line become a place in the video`() {
        assertEquals(StampedText("Sleep matters", 252_000L), VideoStudy.stamped("Sleep matters [4:12]"))
        assertEquals(StampedText("Late point", 3_729_000L), VideoStudy.stamped("Late point (1:02:09)"))
        assertEquals(StampedText("No time here", null), VideoStudy.stamped("No time here"))
        assertEquals("4:12", YouTubeMoments.stamp(252_000L))
    }

    @Test fun `what the person wrote is theirs and what the AI wrote is not`() {
        fun block(source: BlockSource, edited: Boolean) =
            NoteBlock("b", "n", 0, NoteBlockType.PARAGRAPH, RichText.plain("x"), source = source, isUserEdited = edited)
        assertTrue(VideoStudy.isTheirs(block(BlockSource.USER, false)))
        assertTrue(VideoStudy.isTheirs(block(BlockSource.AI, true)))
        assertFalse(VideoStudy.isTheirs(block(BlockSource.AI, false)))
    }

    @Test fun `moments survive being kept in a note`() {
        val moments = listOf(YouTubeMoment("A", "b", 5_000L))
        assertEquals(moments, YouTubeMoments.decode(YouTubeMoments.encode(moments)))
        assertEquals(emptyList<YouTubeMoment>(), YouTubeMoments.decode("not json"))
    }

    @Test fun `the world knows what was said and where to walk next`() {
        val moments = listOf(YouTubeMoment("A", "", 10_000), YouTubeMoment("B", "", 90_000))
        assertEquals(listOf(12_000L), VideoWorld.saidAround(listOf(1_000L to "x", 12_000L to "y", 80_000L to "z"), 10_000).map { it.first })
        assertEquals(1, VideoWorld.nextUnfound(moments, setOf(10_000L), 0))
        assertNull(VideoWorld.nextUnfound(moments, setOf(10_000L, 90_000L), 0))
        assertTrue(VideoWorld.allFound(moments, setOf(10_000L, 90_000L)))
        assertFalse(VideoWorld.allFound(emptyList(), emptySet()))
    }

    @Test fun `a preview needs a title`() {
        assertEquals("Talk", YouTubePreviews.parse("abc", """{"title":"Talk","author_name":"Ada"}""")?.title)
        assertNull(YouTubePreviews.parse("abc", "{}"))
    }
}
