package com.craftflowtechnologies.meetingmind.core.youtube

import org.json.JSONObject

/**
 * Reads a JSON reply while it is still arriving: each object of a named array is handed out the
 * moment its closing brace is in. A reply cut off part-way therefore still yields every complete
 * line before the cut. Pure; feed it the pieces in order.
 */
class YouTubeStreamParser(private val arrays: Set<String>) {

    private val text = StringBuilder()
    private var at = 0
    private var depth = 0
    private var inString = false
    private var escaped = false
    private var stringStart = -1
    private var lastString: String? = null
    private var key: String? = null
    private var openArray: String? = null
    private var objectStart = -1

    /** The complete objects that [delta] finished, with the array each belongs to. */
    fun feed(delta: String): List<Pair<String, JSONObject>> {
        text.append(delta)
        val out = mutableListOf<Pair<String, JSONObject>>()
        while (at < text.length) {
            val c = text[at]
            if (inString) {
                when {
                    escaped -> escaped = false
                    c == '\\' -> escaped = true
                    c == '"' -> {
                        inString = false
                        if (depth == 1) lastString = text.substring(stringStart + 1, at)
                    }
                }
            } else when (c) {
                '"' -> { inString = true; stringStart = at }
                ':' -> if (depth == 1) key = lastString
                '[' -> { if (depth == 1 && key in arrays) openArray = key; depth++ }
                ']' -> { depth--; if (depth == 1) openArray = null }
                '{' -> { if (depth == 2 && openArray != null) objectStart = at; depth++ }
                '}' -> {
                    depth--
                    val name = openArray
                    if (depth == 2 && name != null && objectStart >= 0) {
                        runCatching { JSONObject(text.substring(objectStart, at + 1)) }.getOrNull()?.let { out += name to it }
                        objectStart = -1
                    }
                }
            }
            at++
        }
        return out
    }

    /** Everything received so far. */
    fun received(): String = text.toString()

    /** A top-level string value, even from a reply that never finished. */
    fun string(name: String): String? {
        val m = Regex("\"" + Regex.escape(name) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(text) ?: return null
        return runCatching { JSONObject("{\"v\":\"${m.groupValues[1]}\"}").getString("v") }.getOrNull()?.trim()?.takeIf { it.isNotEmpty() }
    }

    /** A top-level true/false value, or null when it never came. */
    fun boolean(name: String): Boolean? =
        Regex("\"" + Regex.escape(name) + "\"\\s*:\\s*(true|false)").find(text)?.groupValues?.get(1)?.toBooleanStrictOrNull()

    /** A top-level array of strings, when it arrived whole. */
    fun strings(name: String): List<String> {
        val m = Regex("\"" + Regex.escape(name) + "\"\\s*:\\s*(\\[(?:\\s*\"(?:\\\\.|[^\"\\\\])*\"\\s*,?)*\\s*])").find(text) ?: return emptyList()
        val array = runCatching { org.json.JSONArray(m.groupValues[1]) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).map { array.optString(it).trim() }.filter { it.isNotEmpty() }
    }
}
