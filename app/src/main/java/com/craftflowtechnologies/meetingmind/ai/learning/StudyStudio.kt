package com.craftflowtechnologies.meetingmind.ai.learning

import com.craftflowtechnologies.meetingmind.feature.learn.CardItem
import com.craftflowtechnologies.meetingmind.feature.learn.CheckKind
import com.craftflowtechnologies.meetingmind.feature.learn.ChartGuide
import com.craftflowtechnologies.meetingmind.feature.learn.ChartPoint
import com.craftflowtechnologies.meetingmind.feature.learn.ChartSeries
import com.craftflowtechnologies.meetingmind.feature.learn.FormulaSymbol
import com.craftflowtechnologies.meetingmind.feature.learn.StudyBlock
import com.craftflowtechnologies.meetingmind.feature.learn.StudyCheck
import com.craftflowtechnologies.meetingmind.feature.learn.TableRow
import com.craftflowtechnologies.meetingmind.feature.learn.TimelineEvent
import com.craftflowtechnologies.meetingmind.feature.learn.ViewItem
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** One section's study content as the model wrote it, before [StudyStudioRules] checks it. */
internal class StudioSection(val title: String, val blocks: List<StudyBlock>, val checks: List<StudyCheck>)

/**
 * Reads the study-content reply: blocks and exam-style checks per section. Lenient about shape, so a
 * slightly wrong item is parsed and then dropped by [StudyStudioRules], never half-kept.
 */
internal object StudyStudioParser {

    /**
     * Sections in the reply. [conceptIdFor] maps a concept name to its id (null when unknown); [newId] gives each check an id.
     */
    fun sections(root: JSONObject, conceptIdFor: (String) -> String?, newId: () -> String): List<StudioSection> =
        objects(root.optJSONArray("sections")).mapNotNull { s ->
            val title = s.text("title") ?: return@mapNotNull null
            StudioSection(
                title = title,
                blocks = objects(s.optJSONArray("blocks")).mapNotNull { block(it) },
                checks = objects(s.optJSONArray("checks")).mapNotNull { check(it, conceptIdFor, newId) }
            )
        }

    /** One block by its "type" tag, or null when the type is unknown or a required field is missing. */
    fun block(o: JSONObject): StudyBlock? = when (o.text("type")?.uppercase()) {
        "CHART" -> chart(o)
        "FORMULA" -> o.text("expression")?.let { expression ->
            StudyBlock.Formula(
                expression = expression,
                symbols = objects(o.optJSONArray("symbols")).map { FormulaSymbol(it.text("symbol").orEmpty(), it.text("meaning").orEmpty()) },
                sourceMs = sourceMs(o)
            )
        }
        "TABLE" -> StudyBlock.Table(
            caption = o.text("caption"),
            columns = strings(o.optJSONArray("columns")),
            rows = objects(o.optJSONArray("rows")).map { r ->
                TableRow(header = r.text("header").orEmpty(), cells = cellsKeepingBlank(r.optJSONArray("cells")))
            },
            sourceMs = sourceMs(o)
        )
        "TIMELINE" -> StudyBlock.Timeline(
            events = objects(o.optJSONArray("events")).map { e ->
                TimelineEvent(
                    date = e.text("date").orEmpty(),
                    title = e.text("title").orEmpty(),
                    body = e.text("body").orEmpty(),
                    sourceMs = sourceMs(e)
                )
            },
            sourceMs = sourceMs(o)
        )
        "CARDS" -> o.text("title")?.let { title ->
            StudyBlock.Cards(
                title = title,
                items = objects(o.optJSONArray("items")).map { CardItem(it.text("name").orEmpty(), it.text("line").orEmpty()) },
                sourceMs = sourceMs(o)
            )
        }
        "VIEWS" -> StudyBlock.Views(
            items = objects(o.optJSONArray("items")).map {
                ViewItem(it.text("source").orEmpty(), it.text("claim").orEmpty(), it.text("line").orEmpty())
            },
            sourceMs = sourceMs(o)
        )
        "WORKED_EXAMPLE" -> o.text("problem")?.let { problem ->
            StudyBlock.WorkedExample(
                problem = problem,
                steps = strings(o.optJSONArray("steps")),
                answer = o.text("answer").orEmpty(),
                sourceMs = sourceMs(o)
            )
        }
        "CODE" -> o.text("code")?.let { code ->
            StudyBlock.Code(language = o.text("language"), code = code, sourceMs = sourceMs(o))
        }
        else -> null
    }

    /** One check by its "kind", or null when the kind is unknown or the prompt is missing. */
    fun check(o: JSONObject, conceptIdFor: (String) -> String?, newId: () -> String): StudyCheck? {
        val kind = o.text("kind")?.uppercase()?.let { name -> CheckKind.entries.firstOrNull { it.name == name } } ?: return null
        val prompt = o.text("prompt") ?: return null
        return StudyCheck(
            id = newId(),
            kind = kind,
            prompt = prompt,
            answer = o.text("answer").orEmpty(),
            options = strings(o.optJSONArray("options")),
            correctIndex = if (o.has("correctIndex") && !o.isNull("correctIndex")) o.optInt("correctIndex", -1) else null,
            numericAnswer = optDouble(o, "numericAnswer"),
            unit = o.text("unit"),
            tolerance = optDouble(o, "tolerance"),
            steps = strings(o.optJSONArray("steps")),
            rubric = strings(o.optJSONArray("rubric")),
            marks = if (o.has("marks") && !o.isNull("marks")) o.optInt("marks", -1) else null,
            items = strings(o.optJSONArray("items")),
            conceptId = o.text("conceptName")?.let(conceptIdFor),
            sourceMs = sourceMs(o)
        )
    }

    private fun chart(o: JSONObject): StudyBlock.Chart? {
        val title = o.text("title") ?: return null
        return StudyBlock.Chart(
            title = title,
            xLabel = o.text("xLabel").orEmpty(),
            yLabel = o.text("yLabel").orEmpty(),
            series = objects(o.optJSONArray("series")).map { s ->
                ChartSeries(
                    label = s.text("label").orEmpty(),
                    points = objects(s.optJSONArray("points")).map { p -> ChartPoint(number(p, "x"), number(p, "y")) },
                    dashed = s.optBoolean("dashed", false)
                )
            },
            guides = objects(o.optJSONArray("guides")).mapNotNull { g ->
                val label = g.text("label") ?: return@mapNotNull null
                ChartGuide(label, x = optFloat(g, "x"), y = optFloat(g, "y"))
            },
            explorable = o.optBoolean("explorable", false),
            sourceMs = sourceMs(o)
        )
    }

    /** Lecture time of the item, or null. A negative or missing value is no time at all. */
    private fun sourceMs(o: JSONObject): Long? =
        if (o.has("sourceMs") && !o.isNull("sourceMs")) o.optLong("sourceMs", -1L).takeIf { it >= 0 } else null

    /** NaN when missing or not a number, so [StudyStudioRules] drops the point. */
    private fun number(o: JSONObject, key: String): Float = o.optDouble(key, Double.NaN).toFloat()

    private fun optFloat(o: JSONObject, key: String): Float? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key, Double.NaN).toFloat() else null

    private fun optDouble(o: JSONObject, key: String): Double? =
        if (o.has(key) && !o.isNull(key)) o.optDouble(key, Double.NaN).takeIf { it.isFinite() } else null

    private fun JSONObject.text(key: String): String? = optString(key, "").trim().takeIf { it.isNotEmpty() }

    private fun objects(arr: JSONArray?): List<JSONObject> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i) }.filterNotNull()
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotEmpty() }
    }

    /** Table cells keep their blanks, so a row's cell count still lines up with its columns. */
    private fun cellsKeepingBlank(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i).trim() }
    }
}

/**
 * The validation rules for study content (PLAN: every question points to where the lecture answers it, or is
 * dropped). Pure functions: the generator applies them to whatever the model wrote.
 */
internal object StudyStudioRules {
    const val MAX_BLOCKS_PER_SECTION = 4
    const val MAX_CHECKS_PER_SECTION = 2
    const val MIN_CHART_POINTS = 3
    const val MIN_TIMELINE_EVENTS = 3
    const val MIN_ORDER_ITEMS = 3
    const val MAX_ORDER_ITEMS = 6
    const val MIN_RUBRIC_POINTS = 2
    const val MIN_WORKED_STEPS = 2

    /** Default tolerance for a worked answer when the model gave none: half a percent of the answer. */
    const val DEFAULT_TOLERANCE_SHARE = 0.005

    /** Whether [ms] is a time inside the recording (0 to the lecture's end). */
    fun inRecording(ms: Long?, lectureEndMs: Long): Boolean = ms != null && ms in 0..lectureEndMs

    /** The section's blocks and checks that pass the rules, capped per section. */
    fun section(
        blocks: List<StudyBlock>,
        checks: List<StudyCheck>,
        lectureEndMs: Long,
        stressedConceptIds: Set<String>
    ): Pair<List<StudyBlock>, List<StudyCheck>> =
        blocks.mapNotNull { block(it, lectureEndMs) }.take(MAX_BLOCKS_PER_SECTION) to
            checks.mapNotNull { check(it, lectureEndMs, stressedConceptIds) }.take(MAX_CHECKS_PER_SECTION)

    /** A block that passes, cleaned, or null. Every block needs a time inside the recording. */
    fun block(b: StudyBlock, lectureEndMs: Long): StudyBlock? {
        if (!inRecording(b.sourceMs, lectureEndMs)) return null
        return when (b) {
            is StudyBlock.Chart -> chart(b)
            is StudyBlock.Formula -> b.takeIf { it.expression.isNotBlank() }?.copy(
                symbols = b.symbols.filter { it.symbol.isNotBlank() && it.meaning.isNotBlank() }
            )
            is StudyBlock.Table -> table(b)
            is StudyBlock.Timeline -> {
                val events = b.events.filter { e ->
                    e.date.isNotBlank() && e.title.isNotBlank() && (e.sourceMs == null || inRecording(e.sourceMs, lectureEndMs))
                }
                if (events.size >= MIN_TIMELINE_EVENTS) b.copy(events = events) else null
            }
            is StudyBlock.Cards -> {
                val items = b.items.filter { it.name.isNotBlank() && it.line.isNotBlank() }
                if (b.title.isNotBlank() && items.size >= 2) b.copy(items = items) else null
            }
            is StudyBlock.Views -> {
                val items = b.items.filter { it.source.isNotBlank() && it.claim.isNotBlank() && it.line.isNotBlank() }
                if (items.size >= 2) b.copy(items = items) else null
            }
            is StudyBlock.WorkedExample -> {
                val steps = b.steps.filter { it.isNotBlank() }
                if (b.problem.isNotBlank() && b.answer.isNotBlank() && steps.size >= MIN_WORKED_STEPS) b.copy(steps = steps) else null
            }
            is StudyBlock.Code -> b.takeIf { it.code.isNotBlank() }
        }
    }

    private fun chart(b: StudyBlock.Chart): StudyBlock.Chart? {
        if (b.title.isBlank()) return null
        val series = b.series.filter { s ->
            s.points.size >= MIN_CHART_POINTS && s.points.all { it.x.isFinite() && it.y.isFinite() }
        }
        if (series.isEmpty()) return null
        val guides = b.guides.filter { g ->
            g.label.isNotBlank() && ((g.x == null) != (g.y == null)) && (g.x ?: g.y)?.isFinite() == true
        }
        return b.copy(series = series, guides = guides)
    }

    private fun table(b: StudyBlock.Table): StudyBlock.Table? {
        val columns = b.columns.filter { it.isNotBlank() }
        if (columns.size < 2 || columns.size != b.columns.size) return null
        val rows = b.rows.filter { r -> r.header.isNotBlank() && r.cells.size == columns.size }
        if (rows.isEmpty()) return null
        return b.copy(columns = columns, rows = rows)
    }

    /**
     * A check that passes, cleaned, or null. Every check needs a time inside the recording and an answer.
     * RECALL is kept only for a concept the lecturer stressed ([stressedConceptIds]).
     */
    fun check(c: StudyCheck, lectureEndMs: Long, stressedConceptIds: Set<String>): StudyCheck? {
        if (c.prompt.isBlank() || c.answer.isBlank()) return null
        if (!inRecording(c.sourceMs, lectureEndMs)) return null
        val steps = c.steps.filter { it.isNotBlank() }
        val options = c.options.map { it.trim() }.filter { it.isNotEmpty() }
        val rubric = c.rubric.map { it.trim() }.filter { it.isNotEmpty() }
        return when (c.kind) {
            CheckKind.WORKED -> {
                val n = c.numericAnswer?.takeIf { it.isFinite() } ?: return null
                if (steps.size < MIN_WORKED_STEPS) return null
                val tolerance = c.tolerance?.takeIf { it.isFinite() && it >= 0.0 } ?: (abs(n) * DEFAULT_TOLERANCE_SHARE)
                c.copy(numericAnswer = n, tolerance = tolerance, steps = steps)
            }
            CheckKind.CHOICE, CheckKind.READ_GRAPH -> {
                val index = c.correctIndex ?: return null
                if (options.size !in 2..5 || distinctIgnoringCase(options) != options.size || index !in options.indices) return null
                c.copy(options = options, correctIndex = index, steps = steps)
            }
            CheckKind.ORDER -> {
                val items = c.items.map { it.trim() }.filter { it.isNotEmpty() }
                if (items.size !in MIN_ORDER_ITEMS..MAX_ORDER_ITEMS || distinctIgnoringCase(items) != items.size) return null
                c.copy(items = items)
            }
            CheckKind.ARGUE, CheckKind.EXPLAIN -> {
                if (rubric.size < MIN_RUBRIC_POINTS) return null
                val marks = c.marks ?: rubric.size
                if (marks < 1) return null
                c.copy(rubric = rubric, marks = marks, steps = steps)
            }
            CheckKind.RECALL -> c.takeIf { it.conceptId != null && it.conceptId in stressedConceptIds }
            CheckKind.CODE_TRACE -> c.copy(steps = steps)
        }
    }

    private fun distinctIgnoringCase(values: List<String>): Int = values.map { it.lowercase() }.distinct().size
}
