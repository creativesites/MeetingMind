package com.craftflowtechnologies.meetingmind.ai.learning

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.learning.SubjectDomain
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.feature.learn.CardItem
import com.craftflowtechnologies.meetingmind.feature.learn.ChartPoint
import com.craftflowtechnologies.meetingmind.feature.learn.ChartSeries
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.StressReason
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import com.craftflowtechnologies.meetingmind.feature.learn.TimelineEvent
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class StudyStudioTest {

    private val end = 40_000L

    private fun check(
        kind: CheckKind,
        prompt: String = "A question?",
        answer: String = "An answer.",
        sourceMs: Long? = 10_000L,
        conceptId: String? = null,
        block: StudyCheck.() -> StudyCheck = { this }
    ): StudyCheck = StudyCheck(
        id = "c", kind = kind, prompt = prompt, answer = answer, sourceMs = sourceMs, conceptId = conceptId
    ).block()

    private fun validCheck(kind: CheckKind, block: StudyCheck.() -> StudyCheck = { this }) = StudyStudioRules.check(
        check(kind, block = block), end, stressedConceptIds = setOf("c1")
    )

    // ------------------------------------------------------------- checks

    @Test
    fun `a worked check needs a number and at least two steps, and gets a default tolerance`() {
        assertNull(validCheck(CheckKind.WORKED) { copy(numericAnswer = null, steps = listOf("a", "b")) })
        assertNull(validCheck(CheckKind.WORKED) { copy(numericAnswer = 75.0, steps = listOf("only one")) })
        val kept = validCheck(CheckKind.WORKED) { copy(numericAnswer = 75.0, steps = listOf("v = 600 ÷ 8", "v = 75")) }
        assertNotNull(kept)
        assertEquals(75.0, kept!!.numericAnswer!!, 0.0)
        assertEquals(0.375, kept.tolerance!!, 1e-9)
    }

    @Test
    fun `a check with no answer, or no time inside the recording, is dropped`() {
        assertNull(validCheck(CheckKind.EXPLAIN) { copy(answer = "  ") })
        assertNull(validCheck(CheckKind.EXPLAIN) { copy(sourceMs = null) })
        assertNull(validCheck(CheckKind.EXPLAIN) { copy(sourceMs = end + 1) })
        assertNull(validCheck(CheckKind.EXPLAIN) { copy(sourceMs = -5) })
    }

    @Test
    fun `choice and read-the-graph need two to five distinct options and a valid correct index`() {
        assertNull(validCheck(CheckKind.CHOICE) { copy(options = listOf("Only"), correctIndex = 0) })
        assertNull(validCheck(CheckKind.CHOICE) { copy(options = listOf("a", "b", "c", "d", "e", "f"), correctIndex = 0) })
        assertNull(validCheck(CheckKind.READ_GRAPH) { copy(options = listOf("a", "b"), correctIndex = 2) })
        assertNull(validCheck(CheckKind.READ_GRAPH) { copy(options = listOf("Same", "same"), correctIndex = 0) })
        assertNull(validCheck(CheckKind.READ_GRAPH) { copy(options = listOf("a", "b"), correctIndex = null) })
        assertNotNull(validCheck(CheckKind.READ_GRAPH) { copy(options = listOf("Competitive", "Non-competitive"), correctIndex = 1) })
    }

    @Test
    fun `order needs three to six distinct items`() {
        assertNull(validCheck(CheckKind.ORDER) { copy(items = listOf("a", "b")) })
        assertNull(validCheck(CheckKind.ORDER) { copy(items = listOf("a", "b", "c", "d", "e", "f", "g")) })
        assertNull(validCheck(CheckKind.ORDER) { copy(items = listOf("a", "a", "c")) })
        assertEquals(3, validCheck(CheckKind.ORDER) { copy(items = listOf("a", "b", "c")) }!!.items.size)
    }

    @Test
    fun `argue and explain need two rubric points and marks default to one per point`() {
        assertNull(validCheck(CheckKind.ARGUE) { copy(rubric = listOf("only one")) })
        val kept = validCheck(CheckKind.ARGUE) { copy(rubric = listOf("for", "against")) }
        assertEquals(2, kept!!.marks)
        assertEquals(6, validCheck(CheckKind.EXPLAIN) { copy(rubric = listOf("a", "b"), marks = 6) }!!.marks)
    }

    @Test
    fun `recall is kept only for a concept the lecturer stressed`() {
        assertNull(validCheck(CheckKind.RECALL) { copy(conceptId = "other") })
        assertNull(validCheck(CheckKind.RECALL) { copy(conceptId = null) })
        assertNotNull(validCheck(CheckKind.RECALL) { copy(conceptId = "c1") })
    }

    @Test
    fun `a section keeps at most two checks and four blocks`() {
        val checks = List(5) { check(CheckKind.EXPLAIN, prompt = "Q$it") { copy(rubric = listOf("a", "b")) } }
        val blocks = List(6) { StudyBlock.Code(null, "x = $it", sourceMs = 10_000L) }
        val (keptBlocks, keptChecks) = StudyStudioRules.section(blocks, checks, end, emptySet())
        assertEquals(StudyStudioRules.MAX_BLOCKS_PER_SECTION, keptBlocks.size)
        assertEquals(StudyStudioRules.MAX_CHECKS_PER_SECTION, keptChecks.size)
    }

    // ------------------------------------------------------------- blocks

    @Test
    fun `a chart keeps only series with three finite points and drops bad guides`() {
        val chart = StudyBlock.Chart(
            title = "Saturation",
            xLabel = "[S]",
            yLabel = "v",
            series = listOf(
                ChartSeries("ok", listOf(ChartPoint(0f, 0f), ChartPoint(1f, 1f), ChartPoint(2f, 2f))),
                ChartSeries("short", listOf(ChartPoint(0f, 0f), ChartPoint(1f, 1f))),
                ChartSeries("nan", listOf(ChartPoint(0f, 0f), ChartPoint(1f, Float.NaN), ChartPoint(2f, 2f)))
            ),
            guides = listOf(
                com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide("Km", x = 2f),
                com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide("both", x = 1f, y = 1f),
                com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide("neither")
            ),
            sourceMs = 10_000L
        )
        val kept = StudyStudioRules.block(chart, end) as StudyBlock.Chart
        assertEquals(listOf("ok"), kept.series.map { it.label })
        assertEquals(listOf("Km"), kept.guides.map { it.label })
    }

    @Test
    fun `a chart with no valid series is dropped`() {
        val chart = StudyBlock.Chart(
            title = "Empty",
            xLabel = "x",
            yLabel = "y",
            series = listOf(ChartSeries("short", listOf(ChartPoint(0f, 0f)))),
            sourceMs = 10_000L
        )
        assertNull(StudyStudioRules.block(chart, end))
    }

    @Test
    fun `a timeline needs three events and drops events dated outside the recording`() {
        val event = { i: Int, ms: Long? -> TimelineEvent("Day $i", "Event $i", "Body $i", ms) }
        val two = StudyBlock.Timeline(listOf(event(1, 1_000L), event(2, 2_000L)), sourceMs = 1_000L)
        assertNull(StudyStudioRules.block(two, end))
        val three = StudyBlock.Timeline(
            listOf(event(1, 1_000L), event(2, 2_000L), event(3, end + 5), event(4, null)),
            sourceMs = 1_000L
        )
        val kept = StudyStudioRules.block(three, end) as StudyBlock.Timeline
        assertEquals(listOf("Day 1", "Day 2", "Day 4"), kept.events.map { it.date })
    }

    @Test
    fun `a table row must have one cell per column`() {
        val table = StudyBlock.Table(
            caption = null,
            columns = listOf("Competitive", "Non-competitive"),
            rows = listOf(
                com.craftflowtechnologies.meetingmind.feature.learn.TableRow("Binds", listOf("Active site", "Elsewhere")),
                com.craftflowtechnologies.meetingmind.feature.learn.TableRow("Km", listOf("Goes up"))
            ),
            sourceMs = 10_000L
        )
        val kept = StudyStudioRules.block(table, end) as StudyBlock.Table
        assertEquals(listOf("Binds"), kept.rows.map { it.header })
    }

    @Test
    fun `a block without a time in the recording is dropped whatever its content`() {
        val cards = StudyBlock.Cards("Who wanted what", listOf(CardItem("A", "x"), CardItem("B", "y")), sourceMs = null)
        assertNull(StudyStudioRules.block(cards, end))
        assertNotNull(StudyStudioRules.block(cards.copy(sourceMs = 20_000L), end))
    }

    // ------------------------------------------------------------- parsing

    @Test
    fun `the reply parses into blocks by type, unknown types are dropped, and checks get their concept id`() {
        val root = JSONObject(
            """{"sections": [{"title": "Inhibition", "blocks": [
                {"type": "TIMELINE", "sourceMs": 10000, "events": [{"date": "1", "title": "a", "body": "b"}]},
                {"type": "MYSTERY", "sourceMs": 10000},
                {"type": "CODE", "sourceMs": 11000, "language": "kotlin", "code": "val x = 1"}
              ], "checks": [
                {"kind": "RECALL", "conceptName": "Competitive inhibition", "prompt": "What is it?", "answer": "A blocker", "sourceMs": 10000},
                {"kind": "NOT_A_KIND", "prompt": "p", "answer": "a", "sourceMs": 10000}
              ]}]}"""
        )
        var ids = 0
        val sections = StudyStudioParser.sections(root, { name -> if (name == "Competitive inhibition") "c1" else null }, { "id-${ids++}" })
        val section = sections.single()
        assertEquals(listOf("Timeline", "Code"), section.blocks.map { it::class.simpleName })
        assertEquals(listOf("id-0"), section.checks.map { it.id })
        assertEquals("c1", section.checks.single().conceptId)
        assertEquals(CheckKind.RECALL, section.checks.single().kind)
        assertEquals(10_000L, section.blocks.first().sourceMs)
        assertEquals("val x = 1", (section.blocks[1] as StudyBlock.Code).code)
    }

    // ------------------------------------------------------------- generator

    private val lectureText = "Competitive inhibitors bind to the active site and block substrate."

    private fun segments(): List<TranscriptSegment> = listOf(
        TranscriptSegment(id = "s1", meetingId = "m1", startMs = 0, endMs = 10_000, text = "Enzymes lower the activation energy."),
        TranscriptSegment(id = "s2", meetingId = "m1", startMs = 10_000, endMs = 20_000, text = lectureText),
        TranscriptSegment(id = "s3", meetingId = "m1", startMs = 20_000, endMs = 30_000, text = "Remember this for the exam, it will be tested."),
        TranscriptSegment(id = "s4", meetingId = "m1", startMs = 30_000, endMs = 40_000, text = "Vmax is the maximum rate.")
    )

    private val reading = """{
  "concepts": [{"name": "Competitive inhibition", "definition": "Binds the active site.", "emphasis": "", "relationships": [], "startMs": 10000, "endMs": 20000, "quote": "$lectureText"}],
  "sections": [{"title": "Inhibition", "startMs": 10000, "body": "$lectureText", "terms": [{"text": "active site", "conceptName": "Competitive inhibition"}]}],
  "stressed": [{"startMs": 20000, "endMs": 30000, "quote": "Remember this for the exam, it will be tested.", "reason": "NAMED_EXAM", "conceptName": "Competitive inhibition"}]
}"""

    private val studio = """{"sections": [{"title": "Inhibition", "blocks": [
      {"type": "TIMELINE", "sourceMs": 10000, "events": [{"date": "1", "title": "a", "body": "x", "sourceMs": 10000}, {"date": "2", "title": "b", "body": "y", "sourceMs": 12000}, {"date": "3", "title": "c", "body": "z", "sourceMs": 14000}]},
      {"type": "CHART", "sourceMs": 99999, "title": "outside the recording", "xLabel": "x", "yLabel": "y", "series": [{"label": "s", "points": [{"x": 1, "y": 1}, {"x": 2, "y": 2}, {"x": 3, "y": 3}]}]},
      {"type": "CHART", "sourceMs": 30000, "title": "too few points", "xLabel": "x", "yLabel": "y", "series": [{"label": "s", "points": [{"x": 1, "y": 1}]}]}
    ], "checks": [
      {"kind": "ORDER", "prompt": "Put these in order", "answer": "a then b then c", "items": ["a", "b", "c"], "sourceMs": 10000, "conceptName": "Competitive inhibition"},
      {"kind": "ARGUE", "prompt": "Argue it", "answer": "x", "rubric": ["one point"], "sourceMs": 10000},
      {"kind": "RECALL", "prompt": "What does the active site do?", "answer": "It binds the inhibitor", "conceptName": "Competitive inhibition", "sourceMs": 10000},
      {"kind": "WORKED", "prompt": "p", "answer": "75", "numericAnswer": 75, "steps": ["one step"], "sourceMs": 10000}
    ]}]}"""

    private inner class FakeModel(private val readingReply: String = reading, private val studioReply: String = studio) : LanguageModel {
        val prompts = mutableListOf<String>()

        override suspend fun generate(prompt: String, maxOutputTokens: Int): AiResult<String> {
            prompts += prompt
            return AiResult.Success(
                when {
                    prompt.contains("part of a lecture transcript") -> readingReply
                    prompt.contains("Make study content") -> studioReply
                    prompt.contains("quick checks") -> """{"activities": []}"""
                    prompt.contains("Write a summary") -> """{"summary": "Inhibitors block the active site."}"""
                    else -> "{}"
                }
            )
        }
    }

    private fun generate(model: LanguageModel, domain: SubjectDomain, segs: List<TranscriptSegment> = segments()): StudyKitResult.Ready {
        var counter = 0
        return runBlocking {
            StudyKitGenerator(model, "model-x", contextLengthTokens = 4096, now = { 1L }, newId = { "id-${counter++}" }, domain = domain)
                .generate(StudyLectureInput("sess", "m1", segs))
        } as? StudyKitResult.Ready ?: error("expected a ready kit")
    }

    @Test
    fun `study content is grounded, validated and attached to its section`() {
        val content = generate(FakeModel(), SubjectDomain.HUMANITIES_LAW).content
        val kit = content.kit
        assertEquals(SubjectStyle.HUMANITIES, kit.style)

        val section = kit.sections.single()
        assertEquals(40_000L, section.endMs)
        assertEquals(listOf("Timeline"), section.blocks.map { it::class.simpleName })
        assertEquals(3, (section.blocks.single() as StudyBlock.Timeline).events.size)
        assertEquals(
            listOf(CheckKind.ORDER, CheckKind.RECALL),
            section.checks.map { it.kind }
        )
        assertEquals(
            kit.stressed.single().conceptId,
            section.checks.single { it.kind == CheckKind.RECALL }.conceptId
        )
        assertEquals(StressReason.NAMED_EXAM, kit.stressed.single().reason)
    }

    @Test
    fun `a recall check is dropped when its concept was not stressed`() {
        val nothingStressed = reading.replace(Regex("\"stressed\": \\[.*\\]"), "\"stressed\": []")
        val kit = generate(FakeModel(readingReply = nothingStressed), SubjectDomain.HUMANITIES_LAW).content.kit
        assertEquals(listOf(CheckKind.ORDER), kit.sections.single().checks.map { it.kind })
    }

    @Test
    fun `the subject shapes the studio prompt`() {
        val humanities = FakeModel()
        generate(humanities, SubjectDomain.HUMANITIES_LAW)
        val humanitiesPrompt = humanities.prompts.single { it.contains("Make study content") }
        assertTrue(humanitiesPrompt.contains("Who wanted what"))
        assertTrue(humanitiesPrompt.contains("Law, Business & Humanities"))

        val maths = FakeModel()
        generate(maths, SubjectDomain.MATH_QUANT)
        val mathsPrompt = maths.prompts.single { it.contains("Make study content") }
        assertTrue(mathsPrompt.contains("worked by calculation"))
        assertFalse(mathsPrompt.contains("Who wanted what"))
    }

    @Test
    fun `a long lecture stays within six model calls`() {
        val long = (0 until 300).map { i ->
            TranscriptSegment(id = "x$i", meetingId = "m1", startMs = i * 1_000L, endMs = i * 1_000L + 900, text = "Lecture sentence number $i about enzymes and rates.")
        }
        val model = FakeModel()
        generate(model, SubjectDomain.HUMANITIES_LAW, long)
        assertTrue("calls ${model.prompts.size}", model.prompts.size <= 6)
    }
}
