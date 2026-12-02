package com.craftflowtechnologies.meetingmind.feature.learn

import com.craftflowtechnologies.meetingmind.core.learning.SubjectDomain

/*
 * The study studio's content, as plain data (founder approval 2026-12-02, design canvas
 * "MeetingMind: Learning homes redesign", page "Study studio"; mockups in design/learning-homes/).
 *
 * A lesson section carries [StudyBlock]s (a chart, a formula, a table, a timeline...) and [StudyCheck]s
 * (exam-style questions). Which blocks and checks a lecture gets follows its subject's [SubjectStyle]:
 * worked problems for maths, explain-why and graphs for sciences, arguments and evidence for humanities.
 *
 * Every block and check must be grounded in the lecture: [sourceMs] or a quote. The generator drops
 * anything it cannot ground. Nothing here is invented filler.
 */

/** How a subject is examined. Picks the lesson blocks and the question mix. */
enum class SubjectStyle {
    /** Maths, statistics, engineering, accounting, economics: worked problems with steps, read a graph. */
    QUANTITATIVE,
    /** Biology, chemistry, medicine: explain why, cause and effect, read a graph, some calculation. */
    SCIENCE,
    /** History, law, philosophy, literature: argue a point with evidence, compare views, put in order. */
    HUMANITIES,
    /** Programming: trace the code, predict the output, spot the bug. */
    CODE,
    /** Anything else: a mix of explain, apply and recall. Definitions only where the lecturer stressed a term. */
    GENERAL
}

fun SubjectDomain.style(): SubjectStyle = when (this) {
    SubjectDomain.MATH_QUANT, SubjectDomain.ENGINEERING, SubjectDomain.ACCOUNTING_FINANCE,
    SubjectDomain.ECONOMICS -> SubjectStyle.QUANTITATIVE
    SubjectDomain.CHEMISTRY, SubjectDomain.SCIENCES_MED -> SubjectStyle.SCIENCE
    SubjectDomain.HUMANITIES_LAW -> SubjectStyle.HUMANITIES
    SubjectDomain.PROGRAMMING_CS -> SubjectStyle.CODE
    SubjectDomain.GENERAL, SubjectDomain.HIGH_SCHOOL -> SubjectStyle.GENERAL
}

/** One piece of study content inside a section, drawn by the studio. */
sealed interface StudyBlock {
    /** Where in the recording it comes from, when known. Tapping "as drawn at 58:10" plays from here. */
    val sourceMs: Long?

    /** A chart from the lecture. Points are in the chart's own units; the studio scales them. */
    data class Chart(
        val title: String,
        val xLabel: String,
        val yLabel: String,
        val series: List<ChartSeries>,
        /** Labelled guide lines, e.g. "Km" at x = 2 or "Vmax" at y = 100. */
        val guides: List<ChartGuide> = emptyList(),
        /** When true, a slider moves a point along the first series and shows its x and y. */
        val explorable: Boolean = false,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** A formula, written plainly (e.g. "v = Vmax·[S] / (Km + [S])"), with each symbol explained. */
    data class Formula(
        val expression: String,
        val symbols: List<FormulaSymbol> = emptyList(),
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** A comparison table. [rows] each have a header and one cell per column. */
    data class Table(
        val caption: String?,
        val columns: List<String>,
        val rows: List<TableRow>,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** Dated events in order. The studio shows one at a time; tapping a date shows what happened. */
    data class Timeline(
        val events: List<TimelineEvent>,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** People, groups or parts and what each wanted or does ("Who wanted what"). */
    data class Cards(
        val title: String,
        val items: List<CardItem>,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** Opposing views side by side, e.g. two historians or two schools of thought. */
    data class Views(
        val items: List<ViewItem>,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** A worked example from the lecture: the problem, then numbered steps. */
    data class WorkedExample(
        val problem: String,
        val steps: List<String>,
        val answer: String,
        override val sourceMs: Long? = null
    ) : StudyBlock

    /** Code shown in the lecture. */
    data class Code(
        val language: String?,
        val code: String,
        override val sourceMs: Long? = null
    ) : StudyBlock
}

data class ChartSeries(val label: String, val points: List<ChartPoint>, val dashed: Boolean = false)
data class ChartPoint(val x: Float, val y: Float)
/** A guide line at [x] (vertical) or [y] (horizontal); exactly one is set. */
data class ChartGuide(val label: String, val x: Float? = null, val y: Float? = null)
data class FormulaSymbol(val symbol: String, val meaning: String)
data class TableRow(val header: String, val cells: List<String>)
data class TimelineEvent(val date: String, val title: String, val body: String, val sourceMs: Long? = null)
data class CardItem(val name: String, val line: String)
data class ViewItem(val source: String, val claim: String, val line: String)

/** The kinds of exam-style question the studio and Practice can ask. */
enum class CheckKind {
    /** A calculation: type a number, checked against [StudyCheck.numericAnswer] within a tolerance; steps follow. */
    WORKED,
    /** Pick one option. */
    CHOICE,
    /** Read the chart or table above and answer: a choice with a "how you can tell" reason. */
    READ_GRAPH,
    /** Explain why, in a few sentences, marked against [StudyCheck.rubric]. */
    EXPLAIN,
    /** Argue a point with evidence, marked out of [StudyCheck.marks] against [StudyCheck.rubric]. */
    ARGUE,
    /** Put [StudyCheck.items] in order; [StudyCheck.items] is the right order, shown shuffled. */
    ORDER,
    /** A short recall answer. Only for terms the lecturer stressed. */
    RECALL,
    /** Predict what a piece of code prints or returns. */
    CODE_TRACE
}

/** One exam-style question in a section. */
data class StudyCheck(
    val id: String,
    val kind: CheckKind,
    val prompt: String,
    /** The model answer, in words. Always set. */
    val answer: String,
    val options: List<String> = emptyList(),
    val correctIndex: Int? = null,
    val numericAnswer: Double? = null,
    val unit: String? = null,
    /** Accepted distance from [numericAnswer]. */
    val tolerance: Double? = null,
    /** Worked steps, shown after Check or on "Show steps". */
    val steps: List<String> = emptyList(),
    /** What a full-mark answer contains, one point per line. */
    val rubric: List<String> = emptyList(),
    val marks: Int? = null,
    val items: List<String> = emptyList(),
    val conceptId: String? = null,
    /** Where in the lecture the answer is; "Lecture 47:20 says exactly this". */
    val sourceMs: Long? = null
)

/** The result of marking a written answer (EXPLAIN or ARGUE). */
data class MarkResult(
    val score: Int,
    val outOf: Int,
    /** One line: "4 of 6. A solid answer." */
    val headline: String,
    /** Rubric points the answer met. */
    val met: List<String>,
    /** What would earn the missing marks, each pointing to the lecture where it can. */
    val toImprove: List<String>
)

/** Marks a written answer against the lecture. Implemented in ai/learning; faked in tests. */
interface AnswerMarker {
    suspend fun mark(check: StudyCheck, answer: String, lectureText: String): Result<MarkResult>
}

/** A lesson section's state on the "lecture in parts" map. */
enum class PartState(val label: String) { SOLID("Solid"), CURRENT("You're here"), SHAKY("Shaky"), NEW("New") }
