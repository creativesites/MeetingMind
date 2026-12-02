package com.craftflowtechnologies.meetingmind.feature.learn.ui.lesson

import com.craftflowtechnologies.meetingmind.feature.learn.CardItem
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide
import com.craftflowtechnologies.meetingmind.feature.learn.ChartPoint
import com.craftflowtechnologies.meetingmind.feature.learn.ChartSeries
import com.craftflowtechnologies.meetingmind.feature.learn.FormulaSymbol
import com.craftflowtechnologies.meetingmind.feature.learn.LessonKitStatus
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.LessonState
import com.craftflowtechnologies.meetingmind.feature.learn.LessonTerm
import com.craftflowtechnologies.meetingmind.feature.learn.StressReason
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.StudyKit
import com.craftflowtechnologies.meetingmind.feature.learn.SubjectStyle
import com.craftflowtechnologies.meetingmind.feature.learn.TableRow
import com.craftflowtechnologies.meetingmind.feature.learn.TimelineEvent
import com.craftflowtechnologies.meetingmind.feature.learn.ViewItem

/*
 * Test-only lesson kits for the study studio, one quantitative (biochemistry) and one humanities (history) lecture,
 * built from the approved mockups (design/learning-homes/StudioMath and StudioHistory). Kept here, not in StudySamples,
 * so the screenshots are fixed whatever the previews change.
 */
internal object StudioKits {
    private const val MINUTE = 60_000L

    val biochem: LessonState = lessonState(
        title = "Enzyme kinetics and inhibition",
        courseName = "BIOC 201",
        metaLine = "Tue 12 Nov · 1 h 14 min · your recording",
        kit = StudyKit(
            sessionId = "lecture-7",
            summary = "Enzymes speed up until every active site is busy. Km tells you how much substrate it takes to reach " +
                "half speed. Inhibitors slow things in two ways, and each leaves a different fingerprint on the graph.",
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
                )
            ),
            sections = listOf(
                LessonSection(
                    index = 1,
                    title = "Michaelis–Menten",
                    body = "Reaction speed rises with substrate, then levels off at Vmax when every enzyme is busy. " +
                        "Km is the substrate level that gives half of Vmax.",
                    terms = listOf(LessonTerm("substrate", "substrate"), LessonTerm("Vmax", "vmax"), LessonTerm("Km", "km")),
                    startMs = 0L,
                    endMs = 31 * MINUTE + 40_000L,
                    blocks = listOf(
                        StudyBlock.Chart(
                            title = "Speed against substrate",
                            xLabel = "[S] mM",
                            yLabel = "Speed",
                            series = listOf(
                                ChartSeries(
                                    label = "Speed",
                                    points = (0..10).map { s -> ChartPoint(s.toFloat(), 100f * s / (2f + s)) }
                                )
                            ),
                            guides = listOf(
                                ChartGuide(label = "Km", x = 2f),
                                ChartGuide(label = "Vmax", y = 100f)
                            ),
                            explorable = true,
                            sourceMs = 14 * MINUTE + 2_000L
                        ),
                        StudyBlock.Formula(
                            expression = "v = Vmax·[S] / (Km + [S])",
                            symbols = listOf(
                                FormulaSymbol("v", "the speed of the reaction"),
                                FormulaSymbol("Vmax", "the top speed, when every enzyme is busy"),
                                FormulaSymbol("[S]", "the substrate concentration"),
                                FormulaSymbol("Km", "the substrate level that gives half of Vmax")
                            )
                        )
                    ),
                    checks = listOf(
                        StudyCheck(
                            id = "worked-km",
                            kind = CheckKind.WORKED,
                            prompt = "An enzyme has Km = 2 mM and Vmax = 100 µmol/min. How fast does it run when [S] = 6 mM?",
                            answer = "75 µmol/min. [S] is 3 × Km, so the speed is ¾ of Vmax.",
                            numericAnswer = 75.0,
                            unit = "µmol/min",
                            tolerance = 0.5,
                            steps = listOf("v = 100 × 6 ÷ (2 + 6)", "v = 600 ÷ 8", "v = 75 µmol/min"),
                            conceptId = "km",
                            sourceMs = 14 * MINUTE + 2_000L
                        )
                    ),
                    quickCheck = null
                ),
                LessonSection(
                    index = 2,
                    title = "Inhibition",
                    body = "Two kinds, told apart by what happens when you add more substrate.",
                    terms = listOf(LessonTerm("competitive", "competitive")),
                    startMs = 31 * MINUTE + 40_000L,
                    blocks = listOf(
                        StudyBlock.Table(
                            caption = "Competitive and non-competitive inhibitors",
                            columns = listOf("Competitive", "Non-competitive"),
                            rows = listOf(
                                TableRow("Binds", listOf("Active site", "Elsewhere")),
                                TableRow("Km", listOf("Goes up", "Same")),
                                TableRow("Vmax", listOf("Same", "Goes down")),
                                TableRow("More substrate", listOf("Wins it back", "Doesn't help"))
                            )
                        )
                    ),
                    checks = listOf(
                        StudyCheck(
                            id = "read-graph",
                            kind = CheckKind.READ_GRAPH,
                            prompt = "Line B crosses line A on the 1/v axis. What kind of inhibitor made line B, and how can you tell?",
                            answer = "Competitive. Same y-intercept means the same Vmax, and only Km changed.",
                            options = listOf("Competitive", "Non-competitive"),
                            correctIndex = 0,
                            sourceMs = 47 * MINUTE + 20_000L,
                            conceptId = "competitive"
                        )
                    )
                )
            ),
            modelId = "sample",
            createdAt = 0L
        )
    )

    val history: LessonState = lessonState(
        title = "The July Crisis, 1914",
        courseName = "HIST 210",
        metaLine = "Thu 14 Nov · 52 min · YouTube lecture",
        playheadMs = 0L,
        kit = StudyKit(
            sessionId = "lecture-4",
            summary = "One murder in Sarajevo became a world war in 37 days. Each step was someone's decision. The exam " +
                "question is whose decisions mattered most.",
            stressed = listOf(
                StressedMoment(
                    startMs = 31 * MINUTE + 20_000L,
                    endMs = 31 * MINUTE + 30_000L,
                    quote = "Don't write that the war just happened. Examiners want decisions, and the people who made them.",
                    reason = StressReason.NAMED_EXAM
                )
            ),
            style = SubjectStyle.HUMANITIES,
            sections = listOf(
                LessonSection(
                    index = 1,
                    title = "37 days, step by step",
                    body = "Tap a date to see what was decided.",
                    terms = emptyList(),
                    startMs = 0L,
                    endMs = 31 * MINUTE + 20_000L,
                    blocks = listOf(
                        StudyBlock.Timeline(
                            events = listOf(
                                TimelineEvent("28 Jun", "Franz Ferdinand is shot in Sarajevo", "A Bosnian Serb student kills the heir to Austria-Hungary. Vienna blames Serbia.", 4 * MINUTE + 10_000L),
                                TimelineEvent("5 Jul", "The blank cheque", "Germany promises Austria full support against Serbia, whatever Russia does.", 12 * MINUTE + 35_000L),
                                TimelineEvent("23 Jul", "Austria’s ultimatum", "Ten demands, written to be refused. Serbia accepts nearly all of them.", 19 * MINUTE + 50_000L),
                                TimelineEvent("30 Jul", "Russia mobilises", "The Tsar orders full mobilisation. Germany treats it as a step to war.", 27 * MINUTE + 5_000L),
                                TimelineEvent("4 Aug", "Britain declares war", "Germany invades Belgium. Britain enters to defend Belgian neutrality.", 33 * MINUTE + 40_000L)
                            )
                        ),
                        StudyBlock.Cards(
                            title = "Who wanted what",
                            items = listOf(
                                CardItem("Austria-Hungary", "Wanted to crush Serbia before it grew stronger."),
                                CardItem("Germany", "Promised Austria full support, whatever came."),
                                CardItem("Russia", "Backed Serbia and mobilised first, on 30 July."),
                                CardItem("Britain", "Hesitated, then went to war over Belgium.")
                            )
                        )
                    ),
                    checks = listOf(
                        StudyCheck(
                            id = "order",
                            kind = CheckKind.ORDER,
                            prompt = "Tap these in the order they happened.",
                            answer = "The blank cheque (5 July), the ultimatum (23 July), then Russia's mobilisation (30 July).",
                            items = listOf("Germany's blank cheque", "Austria's ultimatum to Serbia", "Russia mobilises")
                        )
                    )
                ),
                LessonSection(
                    index = 2,
                    title = "Who was to blame?",
                    body = "Historians have answered this differently for sixty years.",
                    terms = emptyList(),
                    startMs = 31 * MINUTE + 20_000L,
                    blocks = listOf(
                        StudyBlock.Views(
                            items = listOf(
                                ViewItem("Fischer, 1961", "Germany planned it", "Leaders saw a war to win early, and used the crisis."),
                                ViewItem("Clark, 2012", "Sleepwalkers", "Every power took risks. The blame is shared.")
                            )
                        )
                    ),
                    checks = listOf(
                        StudyCheck(
                            id = "argue",
                            kind = CheckKind.ARGUE,
                            prompt = "“Germany bears the main responsibility.” Give one point for and one against, using this lecture.",
                            answer = "For: the blank cheque on 5 July. Against: Russia mobilised first, on 30 July.",
                            rubric = listOf(
                                "A point for, with evidence: the blank cheque, 5 July",
                                "A point against: Russia's early mobilisation",
                                "A named historian for full marks: Fischer or Clark"
                            ),
                            marks = 6
                        )
                    )
                )
            ),
            modelId = "sample",
            createdAt = 0L
        )
    )

    private fun lessonState(
        title: String,
        courseName: String,
        metaLine: String,
        kit: StudyKit,
        playheadMs: Long = 31 * MINUTE + 40_000L
    ) = LessonState(
        sessionId = kit.sessionId,
        noteId = "note-${kit.sessionId}",
        meetingId = "meeting-${kit.sessionId}",
        title = title,
        courseName = courseName,
        metaLine = metaLine,
        durationMs = 74 * MINUTE,
        kit = kit,
        status = LessonKitStatus.Ready,
        concepts = StudySamples.concepts,
        waveform = StudySamples.waveform,
        playheadMs = playheadMs,
        practiceCount = 8,
        isPlaying = false
    )
}
