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
import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON for the study-content parts of a [com.craftflowtechnologies.meetingmind.feature.learn.StudyKit]: blocks
 * (tagged by "type"), exam-style checks and the subject style. Unknown block types and checks read as absent, so
 * a newer kit still loads on an older build, minus what it does not understand.
 */
internal object StudyContentJson {

    fun encodeStyle(style: SubjectStyle?): Any = style?.name ?: JSONObject.NULL

    fun decodeStyle(json: JSONObject): SubjectStyle? =
        if (json.isNull("style") || !json.has("style")) null
        else SubjectStyle.entries.firstOrNull { it.name == json.getString("style") }

    fun encodeBlocks(blocks: List<StudyBlock>): JSONArray = JSONArray().apply { blocks.forEach { put(encodeBlock(it)) } }

    fun decodeBlocks(arr: JSONArray?): List<StudyBlock> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i)?.let(::decodeBlock) }.filterNotNull()
    }

    fun encodeChecks(checks: List<StudyCheck>): JSONArray = JSONArray().apply { checks.forEach { put(encodeCheck(it)) } }

    fun decodeChecks(arr: JSONArray?): List<StudyCheck> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i)?.let(::decodeCheck) }.filterNotNull()
    }

    fun encodeBlock(block: StudyBlock): JSONObject = JSONObject().apply {
        put("sourceMs", block.sourceMs.orNull())
        when (block) {
            is StudyBlock.Chart -> {
                put("type", "CHART")
                put("title", block.title)
                put("xLabel", block.xLabel)
                put("yLabel", block.yLabel)
                put("explorable", block.explorable)
                put("series", JSONArray().apply {
                    block.series.forEach { s ->
                        put(JSONObject().apply {
                            put("label", s.label)
                            put("dashed", s.dashed)
                            put("points", JSONArray().apply {
                                s.points.forEach { p -> put(JSONObject().apply { put("x", p.x.toDouble()); put("y", p.y.toDouble()) }) }
                            })
                        })
                    }
                })
                put("guides", JSONArray().apply {
                    block.guides.forEach { g ->
                        put(JSONObject().apply {
                            put("label", g.label)
                            put("x", g.x?.toDouble().orNull())
                            put("y", g.y?.toDouble().orNull())
                        })
                    }
                })
            }
            is StudyBlock.Formula -> {
                put("type", "FORMULA")
                put("expression", block.expression)
                put("symbols", JSONArray().apply {
                    block.symbols.forEach { put(JSONObject().apply { put("symbol", it.symbol); put("meaning", it.meaning) }) }
                })
            }
            is StudyBlock.Table -> {
                put("type", "TABLE")
                put("caption", block.caption.orNull())
                put("columns", JSONArray(block.columns))
                put("rows", JSONArray().apply {
                    block.rows.forEach { r ->
                        put(JSONObject().apply { put("header", r.header); put("cells", JSONArray(r.cells)) })
                    }
                })
            }
            is StudyBlock.Timeline -> {
                put("type", "TIMELINE")
                put("events", JSONArray().apply {
                    block.events.forEach { e ->
                        put(JSONObject().apply {
                            put("date", e.date)
                            put("title", e.title)
                            put("body", e.body)
                            put("sourceMs", e.sourceMs.orNull())
                        })
                    }
                })
            }
            is StudyBlock.Cards -> {
                put("type", "CARDS")
                put("title", block.title)
                put("items", JSONArray().apply {
                    block.items.forEach { put(JSONObject().apply { put("name", it.name); put("line", it.line) }) }
                })
            }
            is StudyBlock.Views -> {
                put("type", "VIEWS")
                put("items", JSONArray().apply {
                    block.items.forEach {
                        put(JSONObject().apply { put("source", it.source); put("claim", it.claim); put("line", it.line) })
                    }
                })
            }
            is StudyBlock.WorkedExample -> {
                put("type", "WORKED_EXAMPLE")
                put("problem", block.problem)
                put("steps", JSONArray(block.steps))
                put("answer", block.answer)
            }
            is StudyBlock.Code -> {
                put("type", "CODE")
                put("language", block.language.orNull())
                put("code", block.code)
            }
        }
    }

    fun decodeBlock(o: JSONObject): StudyBlock? {
        val sourceMs = o.optLongOrNull("sourceMs")
        return when (o.optString("type")) {
            "CHART" -> StudyBlock.Chart(
                title = o.getString("title"),
                xLabel = o.optString("xLabel"),
                yLabel = o.optString("yLabel"),
                series = o.optObjects("series") { s ->
                    ChartSeries(
                        label = s.optString("label"),
                        points = s.optObjects("points") { p ->
                            ChartPoint(p.getDouble("x").toFloat(), p.getDouble("y").toFloat())
                        },
                        dashed = s.optBoolean("dashed", false)
                    )
                },
                guides = o.optObjects("guides") { g ->
                    ChartGuide(g.getString("label"), x = g.optFloatOrNull("x"), y = g.optFloatOrNull("y"))
                },
                explorable = o.optBoolean("explorable", false),
                sourceMs = sourceMs
            )
            "FORMULA" -> StudyBlock.Formula(
                expression = o.getString("expression"),
                symbols = o.optObjects("symbols") { FormulaSymbol(it.getString("symbol"), it.getString("meaning")) },
                sourceMs = sourceMs
            )
            "TABLE" -> StudyBlock.Table(
                caption = o.optStringOrNull("caption"),
                columns = o.optStrings("columns"),
                rows = o.optObjects("rows") { r -> TableRow(r.getString("header"), r.optStrings("cells")) },
                sourceMs = sourceMs
            )
            "TIMELINE" -> StudyBlock.Timeline(
                events = o.optObjects("events") { e ->
                    TimelineEvent(
                        date = e.getString("date"),
                        title = e.getString("title"),
                        body = e.optString("body"),
                        sourceMs = e.optLongOrNull("sourceMs")
                    )
                },
                sourceMs = sourceMs
            )
            "CARDS" -> StudyBlock.Cards(
                title = o.getString("title"),
                items = o.optObjects("items") { CardItem(it.getString("name"), it.getString("line")) },
                sourceMs = sourceMs
            )
            "VIEWS" -> StudyBlock.Views(
                items = o.optObjects("items") { ViewItem(it.getString("source"), it.getString("claim"), it.getString("line")) },
                sourceMs = sourceMs
            )
            "WORKED_EXAMPLE" -> StudyBlock.WorkedExample(
                problem = o.getString("problem"),
                steps = o.optStrings("steps"),
                answer = o.optString("answer"),
                sourceMs = sourceMs
            )
            "CODE" -> StudyBlock.Code(
                language = o.optStringOrNull("language"),
                code = o.getString("code"),
                sourceMs = sourceMs
            )
            else -> null
        }
    }

    fun encodeCheck(c: StudyCheck): JSONObject = JSONObject().apply {
        put("id", c.id)
        put("kind", c.kind.name)
        put("prompt", c.prompt)
        put("answer", c.answer)
        put("options", JSONArray(c.options))
        put("correctIndex", c.correctIndex.orNull())
        put("numericAnswer", c.numericAnswer.orNull())
        put("unit", c.unit.orNull())
        put("tolerance", c.tolerance.orNull())
        put("steps", JSONArray(c.steps))
        put("rubric", JSONArray(c.rubric))
        put("marks", c.marks.orNull())
        put("items", JSONArray(c.items))
        put("conceptId", c.conceptId.orNull())
        put("sourceMs", c.sourceMs.orNull())
    }

    fun decodeCheck(o: JSONObject): StudyCheck? {
        val kind = CheckKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return null
        return StudyCheck(
            id = o.optString("id"),
            kind = kind,
            prompt = o.optString("prompt"),
            answer = o.optString("answer"),
            options = o.optStrings("options"),
            correctIndex = o.optIntOrNull("correctIndex"),
            numericAnswer = o.optDoubleOrNull("numericAnswer"),
            unit = o.optStringOrNull("unit"),
            tolerance = o.optDoubleOrNull("tolerance"),
            steps = o.optStrings("steps"),
            rubric = o.optStrings("rubric"),
            marks = o.optIntOrNull("marks"),
            items = o.optStrings("items"),
            conceptId = o.optStringOrNull("conceptId"),
            sourceMs = o.optLongOrNull("sourceMs")
        )
    }

    private fun Any?.orNull(): Any = this ?: JSONObject.NULL

    private fun JSONObject.optStringOrNull(key: String): String? =
        if (isNull(key) || !has(key)) null else getString(key)

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (isNull(key) || !has(key)) null else getLong(key)

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (isNull(key) || !has(key)) null else getInt(key)

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (isNull(key) || !has(key)) null else getDouble(key)

    private fun JSONObject.optFloatOrNull(key: String): Float? =
        if (isNull(key) || !has(key)) null else getDouble(key).toFloat()

    private fun JSONObject.optStrings(key: String): List<String> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { i -> arr.optString(i) }
    }

    /** Objects under [key], each read by [map]; a missing array reads as empty. */
    private fun <T> JSONObject.optObjects(key: String, map: (JSONObject) -> T): List<T> {
        val arr = optJSONArray(key) ?: return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i)?.let(map) }.filterNotNull()
    }
}
