package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import com.craftflowtechnologies.meetingmind.feature.learn.CardItem
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide
import com.craftflowtechnologies.meetingmind.feature.learn.ChartPoint
import com.craftflowtechnologies.meetingmind.feature.learn.ChartSeries
import com.craftflowtechnologies.meetingmind.feature.learn.ConceptCard
import com.craftflowtechnologies.meetingmind.feature.learn.DiagramEdge
import com.craftflowtechnologies.meetingmind.feature.learn.DiagramSpec
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainMode
import com.craftflowtechnologies.meetingmind.feature.learn.ExplainState
import com.craftflowtechnologies.meetingmind.feature.learn.FormulaSymbol
import com.craftflowtechnologies.meetingmind.feature.learn.ListenState
import com.craftflowtechnologies.meetingmind.feature.learn.ListenVoice
import com.craftflowtechnologies.meetingmind.feature.learn.LessonKitStatus
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.LessonState
import com.craftflowtechnologies.meetingmind.feature.learn.LessonTerm
import com.craftflowtechnologies.meetingmind.feature.learn.QuickCheck
import com.craftflowtechnologies.meetingmind.feature.learn.ReadAlongLine
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StressReason
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StudyKit
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import com.craftflowtechnologies.meetingmind.feature.learn.TableRow
import com.craftflowtechnologies.meetingmind.feature.learn.TimeRange
import com.craftflowtechnologies.meetingmind.feature.learn.TimelineEvent
import com.craftflowtechnologies.meetingmind.feature.learn.ViewItem
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * The mockups' sample content (Enzyme kinetics, BIO 201, design/study/Lesson.dc.html and friends). Used by the
 * previews and the screenshot and behaviour tests, so they all show the same lesson.
 */
internal object StudySamples {
    private const val MINUTE = 60_000L

    /** 60 bars, each 0..1: a lecture-shaped waveform. */
    val waveform: List<Float> = List(60) { i ->
        (0.3f + 0.5f * abs(sin(i * 1.3)).toFloat() + 0.2f * abs(cos(i * 0.5)).toFloat()).coerceAtMost(1f)
    }

    const val durationMs: Long = 74 * MINUTE + 2_000L
    const val playheadMs: Long = 31 * MINUTE + 40_000L

    val km = ConceptCard(
        id = "km",
        sessionId = "lecture-7",
        name = "Km",
        subtitle = "Michaelis constant",
        definition = "The substrate concentration at which the reaction runs at half its top speed. Lower Km, tighter grip.",
        lecturerQuote = "Km is not a speed. It's a concentration. Write that down twice.",
        quoteStartMs = 14 * MINUTE + 2_000L,
        quoteEndMs = 14 * MINUTE + 11_000L,
        star = StarState.GROWING,
        courseName = "BIO 201"
    )

    val concepts: List<ConceptCard> = listOf(
        km,
        ConceptCard(
            id = "substrate", sessionId = "lecture-7", name = "Substrate",
            definition = "The molecule an enzyme acts on.", star = StarState.SHINING
        ),
        ConceptCard(
            id = "vmax", sessionId = "lecture-7", name = "Vmax",
            subtitle = "Maximum speed",
            definition = "The top speed of the reaction, reached when every enzyme is busy.", star = StarState.NEW
        ),
        ConceptCard(
            id = "competitive", sessionId = "lecture-7", name = "Competitive inhibitor",
            definition = "An inhibitor that competes with the substrate for the active site.", star = StarState.WORTH_A_LOOK
        ),
        ConceptCard(
            id = "noncompetitive", sessionId = "lecture-7", name = "Non-competitive inhibitor",
            definition = "An inhibitor that binds elsewhere and lowers Vmax.", star = StarState.NEW
        )
    )

    private val sectionOne = LessonSection(
        index = 1,
        title = "Michaelis–Menten",
        body = "Reaction speed rises with substrate concentration, then levels off at Vmax, when every enzyme is busy. " +
            "Km is the concentration that gives half of Vmax. A low Km means the enzyme grabs its substrate easily.",
        terms = listOf(
            LessonTerm("substrate", "substrate"),
            LessonTerm("Vmax", "vmax"),
            LessonTerm("Km", "km")
        ),
        quickCheck = QuickCheck(
            prompt = "What does a low Km tell you about an enzyme?",
            answer = "It grabs its substrate easily. It reaches half speed at a low concentration.",
            conceptId = "km"
        ),
        startMs = 0L,
        endMs = 31 * MINUTE + 40_000L,
        blocks = listOf(
            StudyBlock.Chart(
                title = "Speed against substrate",
                xLabel = "[S] (mM)",
                yLabel = "v (µmol/min)",
                series = listOf(
                    ChartSeries(
                        label = "Enzyme",
                        points = listOf(
                            ChartPoint(0f, 0f), ChartPoint(1f, 33.3f), ChartPoint(2f, 50f), ChartPoint(4f, 66.7f),
                            ChartPoint(6f, 75f), ChartPoint(10f, 83.3f), ChartPoint(20f, 90.9f)
                        )
                    )
                ),
                guides = listOf(ChartGuide("Km", x = 2f), ChartGuide("Vmax", y = 100f)),
                explorable = true,
                sourceMs = 14 * MINUTE + 2_000L
            ),
            StudyBlock.Formula(
                expression = "v = Vmax·[S] / (Km + [S])",
                symbols = listOf(
                    FormulaSymbol("v", "reaction speed"),
                    FormulaSymbol("Vmax", "top speed, when every enzyme is busy"),
                    FormulaSymbol("[S]", "substrate concentration"),
                    FormulaSymbol("Km", "substrate level that gives half of Vmax")
                ),
                sourceMs = 14 * MINUTE + 2_000L
            )
        ),
        checks = listOf(
            StudyCheck(
                id = "check-km-worked",
                kind = CheckKind.WORKED,
                prompt = "An enzyme has Km = 2 mM and Vmax = 100 µmol/min. How fast does it run when [S] = 6 mM?",
                answer = "75 µmol/min. [S] is 3 × Km, so the speed is ¾ of Vmax.",
                numericAnswer = 75.0,
                unit = "µmol/min",
                tolerance = 0.5,
                steps = listOf("v = 100 × 6 ÷ (2 + 6)", "v = 600 ÷ 8", "v = 75 µmol/min"),
                conceptId = "km",
                sourceMs = 14 * MINUTE + 11_000L
            )
        )
    )

    private val sectionTwo = LessonSection(
        index = 2,
        title = "Inhibition",
        body = "A competitive inhibitor sits in the active site, so more substrate can push it out. " +
            "A non-competitive inhibitor binds elsewhere and lowers Vmax however much substrate you add.",
        terms = listOf(
            LessonTerm("competitive inhibitor", "competitive"),
            LessonTerm("non-competitive inhibitor", "noncompetitive")
        ),
        quickCheck = QuickCheck(
            prompt = "Which inhibitor can be outcompeted by adding more substrate?",
            answer = "The competitive inhibitor. More substrate pushes it out of the active site.",
            conceptId = "competitive"
        ),
        startMs = 31 * MINUTE + 40_000L,
        endMs = 74 * MINUTE,
        blocks = listOf(
            StudyBlock.Table(
                caption = "On the exam",
                columns = listOf("Competitive", "Non-competitive"),
                rows = listOf(
                    TableRow("Binds", listOf("Active site", "Elsewhere")),
                    TableRow("Km", listOf("Goes up", "Same")),
                    TableRow("Vmax", listOf("Same", "Goes down")),
                    TableRow("More substrate", listOf("Wins it back", "Doesn't help"))
                ),
                sourceMs = 41 * MINUTE + 30_000L
            ),
            StudyBlock.Chart(
                title = "The double-reciprocal plot, as drawn",
                xLabel = "1/[S]",
                yLabel = "1/v",
                series = listOf(
                    ChartSeries("A", listOf(ChartPoint(0.5f, 0.02f), ChartPoint(0.25f, 0.015f), ChartPoint(0.125f, 0.0125f))),
                    ChartSeries("B", listOf(ChartPoint(0.5f, 0.03f), ChartPoint(0.25f, 0.02f), ChartPoint(0.125f, 0.015f)), dashed = true),
                    ChartSeries("C", listOf(ChartPoint(0.5f, 0.04f), ChartPoint(0.25f, 0.03f), ChartPoint(0.125f, 0.025f)))
                ),
                sourceMs = 58 * MINUTE + 10_000L
            )
        ),
        checks = listOf(
            StudyCheck(
                id = "check-graph-b",
                kind = CheckKind.READ_GRAPH,
                prompt = "Line B crosses line A on the 1/v axis. What kind of inhibitor made line B, and how can you tell?",
                answer = "Competitive. The same y-intercept means the same Vmax, and only Km changed.",
                options = listOf("Competitive", "Non-competitive", "Uncompetitive"),
                correctIndex = 0,
                conceptId = "competitive",
                sourceMs = 47 * MINUTE + 20_000L
            )
        )
    )

    /** The Biochem lecture (SCIENCE style), as the Study studio's mockup shows it. */
    val biochemKit = StudyKit(
        sessionId = "lecture-7",
        summary = "Enzymes speed reactions until every active site is busy. Km tells you how much substrate it takes " +
            "to reach half speed. Inhibitors slow things down in two different ways, and they leave different " +
            "fingerprints on the graph.",
        stressed = listOf(
            StressedMoment(
                startMs = 14 * MINUTE + 2_000L,
                endMs = 14 * MINUTE + 11_000L,
                quote = "If you only remember one thing today, it's what Km actually means.",
                reason = StressReason.REPEATED,
                conceptId = "km"
            ),
            StressedMoment(
                startMs = 41 * MINUTE + 30_000L,
                endMs = 41 * MINUTE + 38_000L,
                quote = "Competitive versus non-competitive. This will be on the exam.",
                reason = StressReason.NAMED_EXAM,
                conceptId = "competitive"
            ),
            StressedMoment(
                startMs = 58 * MINUTE + 10_000L,
                endMs = 58 * MINUTE + 20_000L,
                quote = "Drew the Lineweaver–Burk plot slowly, step by step.",
                reason = StressReason.SLOWED_DOWN
            )
        ),
        sections = listOf(sectionOne, sectionTwo),
        hardToHear = listOf(TimeRange(52 * MINUTE, 55 * MINUTE)),
        style = SubjectStyle.SCIENCE,
        modelId = "sample",
        createdAt = 0L
    )

    /** The Biochem kit under its original name, for the previews and tests that use it. */
    val kit: StudyKit = biochemKit

    /** The History lecture (HUMANITIES style): timeline, who wanted what, opposing views, an argued answer and an order check. */
    val historyKit = StudyKit(
        sessionId = "lecture-4",
        summary = "One murder in Sarajevo became a world war in 37 days. Each step was someone's decision. " +
            "The exam question is whose decisions mattered most.",
        stressed = listOf(
            StressedMoment(
                startMs = 31 * MINUTE + 20_000L,
                endMs = 31 * MINUTE + 30_000L,
                quote = "Don't write that the war just happened. Examiners want decisions, and the people who made them.",
                reason = StressReason.NAMED_EXAM
            )
        ),
        sections = listOf(
            LessonSection(
                index = 0,
                title = "37 days, step by step",
                body = "One murder in Sarajevo became a world war in 37 days. Each step was someone's decision.",
                startMs = 4 * MINUTE + 10_000L,
                endMs = 31 * MINUTE + 20_000L,
                blocks = listOf(
                    StudyBlock.Timeline(
                        events = listOf(
                            TimelineEvent("28 June", "Archduke shot in Sarajevo", "A Serbian nationalist kills the heir to the Austro-Hungarian throne.", 4 * MINUTE + 10_000L),
                            TimelineEvent("5 July", "Germany's blank cheque", "Germany promises Austria full support, whatever it does.", 9 * MINUTE + 30_000L),
                            TimelineEvent("23 July", "Austria's ultimatum to Serbia", "A harsh ultimatum, with demands Serbia is expected to refuse.", 15 * MINUTE + 5_000L),
                            TimelineEvent("28 July", "Austria declares war on Serbia", "The first declaration of war.", 18 * MINUTE + 40_000L),
                            TimelineEvent("30 July", "Russia mobilises", "Russia mobilises first, backing Serbia.", 22 * MINUTE + 15_000L)
                        ),
                        sourceMs = 4 * MINUTE + 10_000L
                    )
                )
            ),
            LessonSection(
                index = 1,
                title = "Who wanted what",
                body = "Each power had its own reason to act. Austria-Hungary wanted to crush Serbia; Germany promised it would back Austria.",
                startMs = 31 * MINUTE + 20_000L,
                endMs = 38 * MINUTE + 45_000L,
                quickCheck = QuickCheck(
                    prompt = "Which power promised Austria full support, whatever came?",
                    answer = "Germany.",
                    conceptId = null
                ),
                blocks = listOf(
                    StudyBlock.Cards(
                        title = "Who wanted what",
                        items = listOf(
                            CardItem("Austria-Hungary", "Wanted to crush Serbia before it grew stronger."),
                            CardItem("Germany", "Promised Austria full support, whatever came."),
                            CardItem("Russia", "Backed Serbia and mobilised first, on 30 July."),
                            CardItem("Britain", "Hesitated, then went to war over Belgium.")
                        ),
                        sourceMs = 31 * MINUTE + 20_000L
                    )
                )
            ),
            LessonSection(
                index = 2,
                title = "Who was to blame?",
                body = "Historians still disagree. Fischer blamed Germany's leaders; Clark says every power took risks.",
                startMs = 38 * MINUTE + 45_000L,
                endMs = 52 * MINUTE,
                blocks = listOf(
                    StudyBlock.Views(
                        items = listOf(
                            ViewItem("Fischer, 1961", "Germany planned it", "Leaders saw a war to win early, and used the crisis."),
                            ViewItem("Clark, 2012", "Sleepwalkers", "Every power took risks. The blame is shared.")
                        ),
                        sourceMs = 38 * MINUTE + 45_000L
                    )
                ),
                checks = listOf(
                    StudyCheck(
                        id = "check-blame-argue",
                        kind = CheckKind.ARGUE,
                        prompt = "\"Germany bears the main responsibility.\" Give one point for and one against, using this lecture.",
                        answer = "For: the blank cheque on 5 July let Austria push Serbia hard. Against: Russia mobilised first, on 30 July.",
                        rubric = listOf(
                            "A point for, with evidence: the blank cheque on 5 July",
                            "A point against, with evidence: Russia mobilised first, on 30 July",
                            "Names a historian and what they argue: Fischer or Clark, from 38:45"
                        ),
                        marks = 6,
                        sourceMs = 38 * MINUTE + 45_000L
                    ),
                    StudyCheck(
                        id = "check-blame-order",
                        kind = CheckKind.ORDER,
                        prompt = "Tap these in the order they happened.",
                        answer = "Germany's blank cheque (5 July), then Austria's ultimatum to Serbia (23 July), then Russia mobilises (30 July).",
                        items = listOf("Germany's blank cheque", "Austria's ultimatum to Serbia", "Russia mobilises"),
                        sourceMs = 22 * MINUTE + 15_000L
                    )
                )
            )
        ),
        style = SubjectStyle.HUMANITIES,
        modelId = "sample",
        createdAt = 0L
    )

    /** The lesson, ready. Change [status] or [kitOverride] to get the other states. */
    fun lesson(
        status: LessonKitStatus = LessonKitStatus.Ready,
        kitOverride: StudyKit? = kit,
        practiceCount: Int = 8
    ) = LessonState(
        sessionId = "lecture-7",
        noteId = "note-7",
        meetingId = "meeting-7",
        title = "Enzyme kinetics",
        courseName = "BIO 201",
        metaLine = "Tue 12 Nov · 1 h 14 min · 12 ideas",
        durationMs = durationMs,
        kit = kitOverride,
        status = status,
        concepts = concepts,
        waveform = waveform,
        playheadMs = playheadMs,
        practiceCount = practiceCount,
        isPlaying = false
    )

    /** Km with the "Draw it" result: a small flow, drawn from the diagram spec. */
    val drawnExplanation = ExplainState(
        mode = ExplainMode.DRAW,
        diagram = DiagramSpec(
            nodes = listOf("Substrate", "Enzyme–substrate complex", "Product"),
            edges = listOf(
                DiagramEdge(0, 1, "binds"),
                DiagramEdge(1, 2, "turns over")
            ),
            caption = "Km is the substrate level where half of these complexes form."
        ),
        sourceLabel = "14:02 and 16:40"
    )

    val textExplanation = ExplainState(
        mode = ExplainMode.SIMPLER,
        text = "Km is how hungry the enzyme is for its food. A small Km means it is hungry even at low amounts.",
        sourceLabel = "14:02"
    )

    val listenLines: List<ReadAlongLine> = listOf(
        ReadAlongLine("So if you flood the system with substrate, what happens to the inhibitor?", 0L, 6_000L),
        ReadAlongLine("It gets pushed out. A competitive inhibitor sits in the active site, so enough substrate wins the seat back.", 6_000L, 14_000L),
        ReadAlongLine("That's why Vmax doesn't change. Only the apparent Km goes up.", 14_000L, 19_000L),
        ReadAlongLine("Non-competitive inhibitors do something different.", 19_000L, 23_000L)
    )

    fun listen(
        isPlaying: Boolean = false,
        hasLecturerAudio: Boolean = true,
        voice: ListenVoice = ListenVoice.LECTURER
    ) = ListenState(
        title = "Enzyme kinetics",
        courseName = "BIO 201",
        sectionLabel = "02 Inhibition",
        lines = listenLines,
        currentLine = 1,
        positionMs = 41 * MINUTE + 21_000L,
        durationMs = 74 * MINUTE,
        isPlaying = isPlaying,
        speed = 1.25f,
        voice = voice,
        hasLecturerAudio = hasLecturerAudio,
        stressedAtMs = listOf(41 * MINUTE + 30_000L, 58 * MINUTE + 10_000L),
        waveform = List(64) { i -> (0.2f + 0.5f * abs(sin(i * 1.7)).toFloat()).coerceAtMost(1f) }
    )
}
