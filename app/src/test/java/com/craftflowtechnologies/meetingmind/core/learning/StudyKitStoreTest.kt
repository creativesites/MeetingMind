package com.craftflowtechnologies.meetingmind.core.learning

import com.craftflowtechnologies.meetingmind.feature.learn.CardItem
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide
import com.craftflowtechnologies.meetingmind.feature.learn.ChartPoint
import com.craftflowtechnologies.meetingmind.feature.learn.ChartSeries
import com.craftflowtechnologies.meetingmind.feature.learn.FormulaSymbol
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import com.craftflowtechnologies.meetingmind.feature.learn.TableRow
import com.craftflowtechnologies.meetingmind.feature.learn.TimelineEvent
import com.craftflowtechnologies.meetingmind.feature.learn.ViewItem
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.LessonTerm
import com.craftflowtechnologies.meetingmind.feature.learn.OptionWhy
import com.craftflowtechnologies.meetingmind.feature.learn.QuickCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StressReason
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment
import com.craftflowtechnologies.meetingmind.feature.learn.StudyKit
import com.craftflowtechnologies.meetingmind.feature.learn.TimeRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [34])
class StudyKitStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun kit(sessionId: String = "sess-1") = StudyKit(
        sessionId = sessionId,
        summary = "Enzymes speed reactions. Inhibitors block the active site.",
        stressed = listOf(
            StressedMoment(20_000, 30_000, "Remember this for the exam.", StressReason.NAMED_EXAM, conceptId = "c1"),
            StressedMoment(60_000, 61_000, "Key idea.", StressReason.CALLED_IMPORTANT, conceptId = null)
        ),
        sections = listOf(
            LessonSection(
                index = 0,
                title = "Inhibition",
                body = "Competitive inhibitors bind to the active site.",
                terms = listOf(LessonTerm("active site", "c1")),
                quickCheck = QuickCheck("What do inhibitors block?", "Substrate binding", conceptId = "c1"),
                startMs = 10_000L
            ),
            LessonSection(index = 1, title = "Rates", body = "Vmax is the maximum rate.", startMs = null)
        ),
        hardToHear = listOf(TimeRange(20_000, 30_000)),
        optionWhys = listOf(OptionWhy("act-1", 1, "Heat is not an inhibitor here.")),
        rightWhys = mapOf("act-1" to "Inhibitors occupy the active site."),
        modelId = "model-x",
        createdAt = 1_234_567L
    )

    @Test
    fun `a kit round-trips through its file unchanged`() {
        val store = StudyKitStore(File(folder.root, "study/kits"))
        val original = kit()

        assertTrue(store.save(original))
        val loaded = store.load("sess-1")

        assertEquals(original, loaded)
    }

    @Test
    fun `a missing kit reads as absent, and delete removes it`() {
        val store = StudyKitStore(File(folder.root, "kits"))
        assertNull(store.load("nope"))
        store.save(kit("sess-2"))
        store.delete("sess-2")
        assertNull(store.load("sess-2"))
    }

    @Test
    fun `a kit with another schema version or a broken file reads as absent`() {
        val dir = File(folder.root, "kits")
        val store = StudyKitStore(dir)
        store.save(kit("sess-3"))
        val file = store.fileFor("sess-3")
        file.writeText(file.readText().replace("\"version\":1", "\"version\":99"))
        assertNull(store.load("sess-3"))

        file.writeText("{ not json")
        assertNull(store.load("sess-3"))
        assertFalse(File(dir, "sess-3.json.tmp").exists())
    }

    @Test
    fun `file names are safe for any session id`() {
        val store = StudyKitStore(File(folder.root, "kits"))
        assertEquals("a_b_c.json", store.fileFor("a/b c").name)
        assertTrue(store.fileFor("../escape").parentFile!!.canonicalPath.startsWith(folder.root.canonicalPath))
    }

    /** A kit with every block type and a check of each kind the studio shows. */
    private fun studioKit(): StudyKit = StudyKit(
        sessionId = "studio-1",
        summary = "Summary.",
        stressed = emptyList(),
        sections = listOf(
            LessonSection(
                index = 0,
                title = "Rates",
                body = "Body.",
                startMs = 1_000L,
                endMs = 9_000L,
                blocks = listOf(
                    StudyBlock.Chart(
                        title = "Saturation",
                        xLabel = "[S]",
                        yLabel = "v",
                        series = listOf(ChartSeries("E", listOf(ChartPoint(0f, 0f), ChartPoint(2f, 50.5f), ChartPoint(4f, 66.25f)), dashed = true)),
                        guides = listOf(ChartGuide("Km", x = 2f), ChartGuide("Vmax", y = 100f)),
                        explorable = true,
                        sourceMs = 2_000L
                    ),
                    StudyBlock.Formula(expression = "v = Vmax·[S]", symbols = listOf(FormulaSymbol("v", "speed")), sourceMs = 2_000L),
                    StudyBlock.Table(caption = "On the exam", columns = listOf("A", "B"), rows = listOf(TableRow("Binds", listOf("x", "y"))), sourceMs = 3_000L),
                    StudyBlock.Timeline(
                        events = listOf(TimelineEvent("1 June", "Start", "Begins", 4_000L), TimelineEvent("2 June", "End", "Ends", null)),
                        sourceMs = 4_000L
                    ),
                    StudyBlock.Cards(title = "Who wanted what", items = listOf(CardItem("Germany", "Support")), sourceMs = 5_000L),
                    StudyBlock.Views(items = listOf(ViewItem("Fischer, 1961", "Planned it", "Leaders saw a win.")), sourceMs = 6_000L),
                    StudyBlock.WorkedExample(problem = "Problem?", steps = listOf("one", "two"), answer = "42", sourceMs = 7_000L),
                    StudyBlock.Code(language = null, code = "val x = 1", sourceMs = 8_000L)
                ),
                checks = listOf(
                    StudyCheck(
                        id = "w", kind = CheckKind.WORKED, prompt = "p", answer = "75", numericAnswer = 75.0, unit = "µmol/min",
                        tolerance = 0.5, steps = listOf("a", "b"), conceptId = "km", sourceMs = 2_500L
                    ),
                    StudyCheck(id = "o", kind = CheckKind.ORDER, prompt = "p", answer = "a", items = listOf("a", "b", "c"), sourceMs = 5_500L),
                    StudyCheck(id = "ar", kind = CheckKind.ARGUE, prompt = "p", answer = "a", rubric = listOf("r1", "r2"), marks = 6, sourceMs = 6_500L),
                    StudyCheck(id = "ch", kind = CheckKind.CHOICE, prompt = "p", answer = "b", options = listOf("a", "b"), correctIndex = 1, sourceMs = 6_600L)
                )
            )
        ),
        style = SubjectStyle.QUANTITATIVE,
        modelId = "m",
        createdAt = 9L
    )

    @Test
    fun `studio content round-trips through the file unchanged`() {
        val store = StudyKitStore(File(folder.root, "study/kits"))
        val original = studioKit()

        assertTrue(store.save(original))
        assertEquals(original, store.load("studio-1"))
    }

    @Test
    fun `a kit saved before studio content loads with empty blocks and checks and no style`() {
        val store = StudyKitStore(File(folder.root, "kits"))
        store.fileFor("old-1").apply { parentFile!!.mkdirs() }.writeText(
            """{"version":1,"sessionId":"old-1","summary":"Old summary.","modelId":"m","createdAt":5,
              "stressed":[{"startMs":1,"endMs":2,"quote":"q","reason":"REPEATED","conceptId":null}],
              "sections":[{"index":0,"title":"T","body":"B","startMs":null,"terms":[],
                "quickCheck":{"prompt":"What?","answer":"That.","conceptId":null}}],
              "hardToHear":[],"optionWhys":[],"rightWhys":{}}"""
        )

        val kit = store.load("old-1")!!
        assertEquals("Old summary.", kit.summary)
        assertNull(kit.style)
        val section = kit.sections.single()
        assertTrue(section.blocks.isEmpty())
        assertTrue(section.checks.isEmpty())
        assertNull(section.endMs)
        assertEquals("What?", section.quickCheck!!.prompt)
    }

    @Test
    fun `an unknown block type, check kind or style is skipped rather than failing the kit`() {
        val store = StudyKitStore(File(folder.root, "kits"))
        store.fileFor("new-1").apply { parentFile!!.mkdirs() }.writeText(
            """{"version":1,"sessionId":"new-1","summary":"S.","modelId":"m","createdAt":5,"style":"ASTROLOGY",
              "stressed":[],
              "sections":[{"index":0,"title":"T","body":"B","startMs":null,"terms":[],"quickCheck":null,"endMs":12,
                "blocks":[{"type":"HOLOGRAM","sourceMs":1},{"type":"CODE","sourceMs":5,"code":"x"}],
                "checks":[{"kind":"TELEPATHY","prompt":"p","answer":"a"},
                          {"kind":"CHOICE","prompt":"p","answer":"a","options":["a","b"],"correctIndex":1,"sourceMs":7}]}],
              "hardToHear":[],"optionWhys":[],"rightWhys":{}}"""
        )

        val kit = store.load("new-1")!!
        assertNull(kit.style)
        val section = kit.sections.single()
        assertEquals(12L, section.endMs)
        assertEquals(listOf(StudyBlock.Code(null, "x", sourceMs = 5L)), section.blocks)
        assertEquals(listOf(CheckKind.CHOICE), section.checks.map { it.kind })
        assertEquals(1, section.checks.single().correctIndex)
    }
}
