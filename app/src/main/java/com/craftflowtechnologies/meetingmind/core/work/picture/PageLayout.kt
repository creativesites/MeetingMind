package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.PageSpecParser
import org.json.JSONArray
import org.json.JSONObject

/**
 * How the person arranged a project's page. A part is named by its key ([PagePart.key]); a chart, table or list
 * they added is a [PageComponent], keyed `x:<id>`. Once a page has been looked at its order stands: a part that
 * turns up later goes to the bottom, marked New. Pure.
 */
data class PageLayout(
    val order: List<String> = emptyList(),
    val hidden: Set<String> = emptySet(),
    val pinned: Set<String> = emptySet(),
    /** Parts the person has had on screen. */
    val seen: Set<String> = emptySet(),
    val added: List<PageComponent> = emptyList()
) {
    enum class Move { UP, DOWN, TOP, BOTTOM }

    /** [parts] is what the project has now, in the app's own order. Returns what to show, in the person's. */
    fun arrange(parts: List<String>): List<String> {
        val all = parts + added.map(::keyOf)
        val known = order.filter { it in all }
        val list = (known + all.filter { it !in known }).filter { it !in hidden }
        return list.filter { it in pinned } + list.filter { it !in pinned }
    }

    fun isNew(key: String): Boolean = seen.isNotEmpty() && key !in seen && key !in hidden

    /** The page was looked at: what is on it now is no longer new, and keeps its place. */
    fun looked(parts: List<String>): PageLayout {
        val shown = arrange(parts)
        // A part that is away for now (every question answered, say) comes back to where it was.
        val away = order.filter { it !in shown }
        return copy(order = shown + away, seen = seen + shown)
    }

    fun move(parts: List<String>, key: String, to: Move): PageLayout {
        val shown = arrange(parts).toMutableList()
        val from = shown.indexOf(key)
        if (from < 0) return this
        shown.removeAt(from)
        val at = when (to) { Move.UP -> from - 1; Move.DOWN -> from + 1; Move.TOP -> 0; Move.BOTTOM -> shown.size }
        shown.add(at.coerceIn(0, shown.size), key)
        return copy(order = shown + order.filter { it !in shown }, seen = seen + key)
    }

    fun hide(key: String): PageLayout = copy(hidden = hidden + key, pinned = pinned - key)
    fun show(key: String): PageLayout = copy(hidden = hidden - key)
    fun pin(key: String, on: Boolean): PageLayout = copy(pinned = if (on) pinned + key else pinned - key, hidden = hidden - key)
    fun add(part: PageComponent): PageLayout = copy(added = added.filter { it.id != part.id } + part, seen = seen + keyOf(part))
    fun remove(key: String): PageLayout = if (!key.startsWith(ADDED)) hide(key) else
        copy(added = added.filter { keyOf(it) != key }, order = order - key, pinned = pinned - key, hidden = hidden - key, seen = seen - key)

    fun toJson(): JSONObject = JSONObject()
        .put("order", JSONArray(order)).put("hidden", JSONArray(hidden.toList())).put("pinned", JSONArray(pinned.toList()))
        .put("seen", JSONArray(seen.toList())).put("added", JSONObject(PageSpecParser.encodeComponents(added)))

    companion object {
        const val KEY = "pageLayout"
        private const val ADDED = "x:"

        fun keyOf(part: PageComponent): String = ADDED + part.id

        fun fromJson(o: JSONObject?): PageLayout {
            if (o == null) return PageLayout()
            fun list(key: String) = o.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
            return PageLayout(
                list("order"), list("hidden").toSet(), list("pinned").toSet(), list("seen").toSet(),
                o.optJSONObject("added")?.let { PageSpecParser.decodeStored(it.toString()) }.orEmpty()
            )
        }
    }
}
