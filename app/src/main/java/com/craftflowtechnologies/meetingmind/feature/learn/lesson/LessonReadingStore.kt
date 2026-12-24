package com.craftflowtechnologies.meetingmind.feature.learn.lesson

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Where the reader is in one lecture: the chapter open, the chapters finished, and the person's own
 * highlights and notes. Kept on the phone, one entry per lecture note.
 */
data class LessonReading(
    val chapter: Int = 0,
    val chapterCount: Int = 0,
    val read: Set<Int> = emptySet(),
    /** Highlighted paragraphs, each a [key]: the chapter and the paragraph's own words, not its position. */
    val marks: Set<String> = emptySet(),
    /** The person's note on a paragraph, keyed like [marks]. */
    val notes: Map<String, String> = emptyMap(),
    /** The words of each marked or noted paragraph, so a note survives the lesson being made again. */
    val passages: Map<String, String> = emptyMap(),
    /** When a chapter was last finished, for "done today". */
    val finishedAt: Long = 0L,
    val openedAt: Long = 0L
) {
    val progress: Float get() = if (chapterCount <= 0) 0f else (read.count { it < chapterCount }.toFloat() / chapterCount)

    /** The chapter to carry on with: the open one, or the first unfinished one after it. */
    val nextChapter: Int
        get() {
            if (chapterCount <= 0) return 0
            if (chapter !in read) return chapter.coerceIn(0, chapterCount - 1)
            return (0 until chapterCount).firstOrNull { it !in read } ?: 0
        }

    companion object {
        fun key(chapter: Int, passage: String) = "$chapter:${passage.hashCode()}"
    }
}

class LessonReadingStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("lesson_reading", Context.MODE_PRIVATE)

    fun load(noteId: String): LessonReading {
        val raw = prefs.getString(noteId, null) ?: return LessonReading()
        return runCatching {
            val o = JSONObject(raw)
            LessonReading(
                chapter = o.optInt("chapter"),
                chapterCount = o.optInt("count"),
                read = o.optJSONArray("read").let { a -> if (a == null) emptySet() else (0 until a.length()).map { a.getInt(it) }.toSet() },
                marks = o.optJSONArray("marks").let { a -> if (a == null) emptySet() else (0 until a.length()).map { a.getString(it) }.toSet() },
                notes = o.optJSONObject("notes").strings(),
                passages = o.optJSONObject("passages").strings(),
                finishedAt = o.optLong("finishedAt"),
                openedAt = o.optLong("openedAt")
            )
        }.getOrDefault(LessonReading())
    }

    private fun JSONObject?.strings(): Map<String, String> =
        this?.keys()?.asSequence()?.associateWith { getString(it) } ?: emptyMap()

    fun save(noteId: String, reading: LessonReading) {
        prefs.edit().putString(
            noteId,
            JSONObject()
                .put("chapter", reading.chapter)
                .put("count", reading.chapterCount)
                .put("read", JSONArray(reading.read.toList()))
                .put("marks", JSONArray(reading.marks.toList()))
                .put("notes", JSONObject(reading.notes as Map<*, *>))
                .put("passages", JSONObject(reading.passages as Map<*, *>))
                .put("finishedAt", reading.finishedAt)
                .put("openedAt", reading.openedAt)
                .toString()
        ).apply()
    }
}

/** An idea to open as soon as its lesson appears: a star or a name tapped outside the lesson. */
object PendingConcept {
    private var pending: Pair<String, String>? = null

    fun set(noteId: String, conceptId: String) {
        pending = noteId to conceptId
    }

    /** The idea waiting for [noteId], once. */
    fun take(noteId: String): String? = pending?.takeIf { it.first == noteId }?.second?.also { pending = null }
}
