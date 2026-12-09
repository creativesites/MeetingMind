package com.craftflowtechnologies.meetingmind.core.work.pages

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** The reply the composer parsed: an optional title and the components it could read. */
data class ParsedPage(val title: String?, val components: List<PageComponent>, val dropped: Int)

/**
 * Reads a page spec, from a model reply or from storage. Lenient about shape: a part with an
 * unknown type, an unknown binding or a missing required field is dropped and counted, never
 * half-kept. [PageRules] then checks what is left.
 */
object PageSpecParser {

    fun parse(root: JSONObject, newId: () -> String = { UUID.randomUUID().toString() }): ParsedPage {
        val arr = root.optJSONArray("components")
        var dropped = 0
        val components = objects(arr).mapNotNull { o ->
            val part = component(o, newId)
            if (part == null) dropped++
            part
        }
        return ParsedPage(title = root.text("title"), components = components, dropped = dropped)
    }

    /** One part, or null when the type or binding is unknown. */
    fun component(o: JSONObject, newId: () -> String): PageComponent? {
        val type = o.text("type")?.uppercase()?.let { name -> ComponentType.entries.firstOrNull { it.name == name } } ?: return null
        val bindingText = o.text("binding")
        val binding = if (bindingText == null) null else Binding.entries.firstOrNull { it.name == bindingText.uppercase() } ?: return null
        val chart = o.text("chart")?.uppercase()?.let { name -> ChartKind.entries.firstOrNull { it.name == name } }
        val filterObj = o.optJSONObject("filter")
        val window = filterObj?.text("window")?.uppercase()?.let { name -> PageWindow.entries.firstOrNull { it.name == name } } ?: PageWindow.ALL
        return PageComponent(
            id = o.text("id") ?: newId(),
            type = type,
            title = o.text("title").orEmpty(),
            binding = binding,
            filter = BindingFilter(window = window, ownerName = filterObj?.text("ownerName")),
            chart = chart,
            text = o.text("text").orEmpty(),
            citations = strings(o.optJSONArray("citations"))
        )
    }

    /** The components as the stored JSON. Read back by [parse]. */
    fun encodeComponents(components: List<PageComponent>): String {
        val arr = JSONArray()
        components.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("type", c.type.name)
                put("title", c.title)
                c.binding?.let { put("binding", it.name) }
                put("filter", JSONObject().apply {
                    put("window", c.filter.window.name)
                    c.filter.ownerName?.let { put("ownerName", it) }
                })
                c.chart?.let { put("chart", it.name) }
                put("text", c.text)
                put("citations", JSONArray(c.citations))
            })
        }
        return JSONObject().put("components", arr).toString()
    }

    /** Stored components. A corrupt row reads as no components rather than crashing the page. */
    fun decodeStored(json: String): List<PageComponent> = runCatching {
        parse(JSONObject(json)).components
    }.getOrDefault(emptyList())

    private fun JSONObject.text(key: String): String? = optString(key, "").trim().takeIf { it.isNotEmpty() }

    private fun objects(arr: JSONArray?): List<JSONObject> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i) }.filterNotNull()
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotEmpty() }
    }
}

/**
 * The checks every page passes (plan §5: "unknown types, unknown bindings and uncited claims are
 * dropped"). Pure: the composer and the refresh both run it on whatever the model wrote.
 */
object PageRules {
    const val MAX_COMPONENTS = 12
    const val MAX_PROSE_CHARS = 600
    const val MAX_TITLE_CHARS = 80

    /**
     * The components that pass, in their order. [knownCitations] are the evidence ids that exist for
     * this project; a prose part keeps only those, and is dropped when none remain.
     */
    fun check(components: List<PageComponent>, knownCitations: Set<String>): List<PageComponent> {
        val seen = mutableSetOf<String>()
        return components.mapNotNull { c -> clean(c, knownCitations) }
            .filter { seen.add(it.id) }
            .take(MAX_COMPONENTS)
    }

    private fun clean(c: PageComponent, known: Set<String>): PageComponent? {
        val title = c.title.trim().take(MAX_TITLE_CHARS)
        return when (c.type) {
            ComponentType.WHERE_IT_STANDS, ComponentType.CALLOUT, ComponentType.QUOTE -> {
                val text = c.text.trim().take(MAX_PROSE_CHARS)
                val cited = c.citations.filter { it in known }.distinct()
                if (text.isBlank() || cited.isEmpty()) null else c.copy(title = title, text = text, citations = cited)
            }
            ComponentType.CHART -> {
                val b = c.binding ?: return null
                if (!b.allowedFor(c.type)) return null
                val chart = when {
                    c.chart == ChartKind.DONUT && b.isTimeSeries -> ChartKind.BAR
                    else -> c.chart ?: if (b.isTimeSeries) ChartKind.LINE else ChartKind.BAR
                }
                c.copy(title = title, chart = chart, text = "", citations = emptyList())
            }
            ComponentType.STATUS_HEADER, ComponentType.METRIC_TILES, ComponentType.TASK_LIST,
            ComponentType.DECISION_LOG, ComponentType.RISKS, ComponentType.TIMELINE,
            ComponentType.PEOPLE, ComponentType.TABLE -> {
                val b = c.binding ?: return null
                if (!b.allowedFor(c.type)) return null
                c.copy(title = title, chart = null, text = "", citations = emptyList())
            }
        }
    }
}
