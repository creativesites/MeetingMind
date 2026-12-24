package com.craftflowtechnologies.meetingmind.core.youtube

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** A moment worth keeping: a short title, what was meant, and when it was said. */
data class YouTubeMoment(val title: String, val detail: String, val startMs: Long = 0L)

/** Moments and things to try, as they are kept in a note's metadata. Pure. */
object YouTubeMoments {

    fun encode(moments: List<YouTubeMoment>): String = JSONArray().also { array ->
        moments.forEach { array.put(JSONObject().put("t", it.title).put("d", it.detail).put("ms", it.startMs)) }
    }.toString()

    fun decode(raw: String?): List<YouTubeMoment> = runCatching {
        val array = JSONArray(raw.orEmpty())
        (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val title = o.optString("t")
            if (title.isBlank()) null else YouTubeMoment(title, o.optString("d"), o.optLong("ms"))
        }
    }.getOrDefault(emptyList())

    fun encodeLines(lines: List<String>): String = JSONArray(lines).toString()

    fun decodeLines(raw: String?): List<String> = runCatching {
        val array = JSONArray(raw.orEmpty())
        (0 until array.length()).map { array.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    /** `4:12`, or `1:02:09` past the hour. */
    fun stamp(ms: Long): String {
        val s = (ms / 1000L).coerceAtLeast(0L)
        return if (s >= 3600) String.format(Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
        else String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }
}
