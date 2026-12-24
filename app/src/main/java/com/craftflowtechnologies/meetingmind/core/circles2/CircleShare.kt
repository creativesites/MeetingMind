package com.craftflowtechnologies.meetingmind.core.circles2

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

/**
 * What can be shared from the app into a circle, and the card a shared post shows before anyone opens it.
 * The Worker keeps the same list (server/circles-api src/logic.js SHARE_KINDS and SHARE_KINDS_BY_SPACE).
 * Journal pages, seeds and the sky are personal and are never shared: there is no kind for them.
 */
enum class ShareKind(val wire: String, val label: String, val keepLabel: String, val keptLine: String) {
    Devotional("devotional", "Devotional", "Keep a copy", "Added to your devotionals"),
    Sermon("sermon", "Sermon", "Keep a copy", "Added to your sermons"),
    Prayer("prayer", "Prayer request", "Save to my notes", "Saved to your notes"),
    Plan("plan", "Reading plan", "Save to my notes", "Saved to your notes"),
    Verse("verse", "Verse card", "Save to my notes", "Saved to your notes"),
    Meeting("meeting", "Meeting", "Save to my meetings", "Saved to your meetings"),
    Cards("cards", "Practice cards", "Save to my notes", "Saved to your notes"),
    Lesson("lesson", "Lesson", "Save to my notes", "Saved to your notes"),
    Note("note", "Note", "Save to my notes", "Saved to your notes");

    companion object {
        fun from(wire: String?): ShareKind? = entries.firstOrNull { it.wire == wire }

        /** What each kind of circle takes. An unknown space is treated as faith, as the Worker does. */
        fun forSpace(space: String?): List<ShareKind> = when (space?.lowercase()) {
            "work" -> listOf(Meeting, Note)
            "learning" -> listOf(Meeting, Cards, Lesson, Plan, Note)
            else -> listOf(Devotional, Sermon, Prayer, Plan, Verse, Note)
        }

        fun allowedIn(kind: ShareKind, space: String?): Boolean = kind in forSpace(space)
    }
}

/** The card on a shared post (meta.share). The thing itself is an uploaded JSON file. */
@Immutable
data class ShareInfo(
    val kind: ShareKind,
    val title: String,
    val summary: String? = null,
    val v: Int = SharePayload.VERSION,
    val minutes: Int? = null,
    val count: Int? = null,
    /** A devotional that carries the sharer's own recording. */
    val voice: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("kind", kind.wire)
        put("title", title.trim().take(MAX_TITLE))
        summary?.trim()?.takeIf { it.isNotEmpty() }?.let { put("summary", it.take(MAX_SUMMARY)) }
        put("v", v)
        minutes?.let { put("minutes", it.coerceIn(0, 600)) }
        count?.let { put("count", it.coerceIn(0, 10_000)) }
        if (voice) put("voice", true)
    }

    /** "12 min · with a recording", "24 cards". Empty when there is nothing to say. */
    fun detail(): String = listOfNotNull(
        minutes?.takeIf { it > 0 }?.let { "$it min" },
        count?.takeIf { it > 0 }?.let { n -> when (kind) { ShareKind.Cards -> "$n cards"; ShareKind.Meeting -> "$n actions"; ShareKind.Sermon -> if (n == 1) "1 point" else "$n points"; else -> null } },
        if (voice) "with a recording" else null
    ).joinToString(" · ")

    companion object {
        const val MAX_TITLE = 120
        const val MAX_SUMMARY = 280

        fun from(m: Map<String, Any?>?): ShareInfo? {
            if (m == null) return null
            val kind = ShareKind.from(m["kind"] as? String) ?: return null
            val title = (m["title"] as? String)?.trim()?.ifBlank { null } ?: return null
            fun int(k: String) = (m[k] as? Number)?.toInt()
            return ShareInfo(kind, title.take(MAX_TITLE), (m["summary"] as? String)?.ifBlank { null }, int("v") ?: 1, int("minutes"), int("count"), m["voice"] == true)
        }
    }
}

/** A shared devotional's reading voice. Only the settings travel; the receiver's phone does the reading. */
@Immutable
data class SharedVoice(val style: String, val gender: String, val rate: Float, val speakPrayer: Boolean)

@Immutable
data class SharedAction(val text: String, val done: Boolean = false, val owner: String? = null)

/** One block of a shared note: a kind ("h", "p", "bullet", "todo", "quote") and its words. */
@Immutable
data class SharedBlock(val type: String, val text: String, val checked: Boolean = false)

/** What a shared file holds, once opened. Words only: recordings and private notes never go in it. */
sealed interface SharedThing {
    val kind: ShareKind
    val title: String

    @Immutable
    data class Devotional(
        override val title: String,
        /** The day it was written for, yyyy-MM-dd. */
        val day: String,
        val scripture: List<String>,
        val keyText: String? = null,
        val reflection: List<String> = emptyList(),
        val application: List<String> = emptyList(),
        val liveItToday: String? = null,
        val prayer: String? = null,
        val motivation: String? = null,
        val question: String? = null,
        /** The honest "written by" line it carried ("Written with AI", "From Morning and Evening"). */
        val label: String = "",
        val origin: String? = null,
        val voice: SharedVoice? = null
    ) : SharedThing { override val kind get() = ShareKind.Devotional }

    /**
     * A sermon's notes: what the preacher said, as the sharer's phone wrote it up. The recording, and the sharer's
     * private response and prayer, are never in it.
     */
    @Immutable
    data class Sermon(
        override val title: String,
        val date: Long? = null,
        val scripture: List<String> = emptyList(),
        val mainMessage: String? = null,
        val keyPoints: List<String> = emptyList(),
        val quotes: List<String> = emptyList(),
        val application: String? = null,
        val prayerPoints: List<String> = emptyList(),
        val questions: List<String> = emptyList(),
        /** A fuller written outline, when the sharer's notes have one. */
        val outline: List<SharedBlock> = emptyList(),
        /** The sharer's own notes on it, only when they chose to send them. */
        val notes: List<String> = emptyList(),
        val transcript: String? = null
    ) : SharedThing {
        override val kind get() = ShareKind.Sermon

        /** Whether there is anything here to read besides the title. */
        val isEmpty: Boolean
            get() = scripture.isEmpty() && mainMessage == null && keyPoints.isEmpty() && quotes.isEmpty() && application == null &&
                prayerPoints.isEmpty() && questions.isEmpty() && outline.isEmpty() && notes.isEmpty() && transcript == null
    }

    @Immutable
    data class Meeting(
        override val title: String,
        val date: Long? = null,
        val minutes: Int? = null,
        val summary: List<String> = emptyList(),
        val actions: List<SharedAction> = emptyList(),
        /** Speaker-labelled text, when the sharer included it. The recording itself stays on their phone. */
        val transcript: String? = null,
        val lecture: Boolean = false
    ) : SharedThing { override val kind get() = ShareKind.Meeting }

    @Immutable
    data class Written(
        override val kind: ShareKind,
        override val title: String,
        val blocks: List<SharedBlock>,
        val verseRef: String? = null
    ) : SharedThing
}

/**
 * The JSON file of a shared thing, version 1: `{"v":1,"kind":"devotional","title":…,…}`. Reading is lenient:
 * unknown fields are ignored and a missing optional field is simply absent. A newer major version than this
 * phone knows is refused with a plain line rather than shown half-understood.
 */
object SharePayload {
    const val VERSION = 1
    const val MIME = "application/json"
    /** The Worker's limit for a share file. */
    const val MAX_BYTES = 2_000_000
    /** A transcript is cut to this many characters so the file stays well under the limit. */
    const val MAX_TRANSCRIPT = 600_000

    class TooNew : Exception("This was shared from a newer version of MeetingMind. Update the app to open it.")
    class Unreadable : Exception("This shared item couldn't be opened.")

    fun encode(t: SharedThing): ByteArray = toJson(t).toString().toByteArray(Charsets.UTF_8)

    fun toJson(t: SharedThing): JSONObject = JSONObject().apply {
        put("v", VERSION)
        put("kind", t.kind.wire)
        put("title", t.title.take(200))
        when (t) {
            is SharedThing.Devotional -> {
                put("day", t.day)
                put("scripture", JSONArray(t.scripture))
                t.keyText?.let { put("keyText", it) }
                put("reflection", JSONArray(t.reflection))
                if (t.application.isNotEmpty()) put("application", JSONArray(t.application))
                t.liveItToday?.let { put("liveItToday", it) }
                t.prayer?.let { put("prayer", it) }
                t.motivation?.let { put("motivation", it) }
                t.question?.let { put("question", it) }
                put("label", t.label)
                t.origin?.let { put("origin", it) }
                t.voice?.let { v ->
                    put("voice", JSONObject().put("style", v.style).put("gender", v.gender).put("rate", v.rate.toDouble()).put("speakPrayer", v.speakPrayer))
                }
            }
            is SharedThing.Sermon -> {
                t.date?.let { put("date", it) }
                put("scripture", JSONArray(t.scripture))
                t.mainMessage?.let { put("mainMessage", it) }
                put("keyPoints", JSONArray(t.keyPoints))
                put("quotes", JSONArray(t.quotes))
                t.application?.let { put("application", it) }
                put("prayerPoints", JSONArray(t.prayerPoints))
                put("questions", JSONArray(t.questions))
                if (t.outline.isNotEmpty()) put("outline", blocksJson(t.outline))
                if (t.notes.isNotEmpty()) put("notes", JSONArray(t.notes))
                t.transcript?.let { put("transcript", it.take(MAX_TRANSCRIPT)) }
            }
            is SharedThing.Meeting -> {
                t.date?.let { put("date", it) }
                t.minutes?.let { put("minutes", it) }
                put("summary", JSONArray(t.summary))
                put("actions", JSONArray(t.actions.map { a -> JSONObject().put("text", a.text).put("done", a.done).apply { a.owner?.let { put("owner", it) } } }))
                t.transcript?.let { put("transcript", it.take(MAX_TRANSCRIPT)) }
                if (t.lecture) put("lecture", true)
            }
            is SharedThing.Written -> {
                put("blocks", blocksJson(t.blocks))
                t.verseRef?.let { put("verseRef", it) }
            }
        }
    }

    private fun blocksJson(blocks: List<SharedBlock>) =
        JSONArray(blocks.map { b -> JSONObject().put("t", b.type).put("text", b.text).apply { if (b.checked) put("checked", true) } })

    fun decode(bytes: ByteArray): SharedThing {
        val text = bytes.toString(Charsets.UTF_8).trimStart('﻿').trim()
        val o = runCatching { JSONObject(text) }.getOrElse { throw Unreadable() }
        val v = o.optInt("v", 1)
        if (v > VERSION) throw TooNew()
        val kind = ShareKind.from(o.optString("kind")) ?: throw Unreadable()
        val title = o.optString("title").trim().ifEmpty { kind.label }
        fun str(k: String): String? = if (o.has(k) && !o.isNull(k)) o.optString(k).trim().ifEmpty { null } else null
        fun list(k: String): List<String> = o.optJSONArray(k)?.let { a -> (0 until a.length()).mapNotNull { a.optString(it).trim().ifEmpty { null } } }.orEmpty()
        fun blocks(k: String): List<SharedBlock> = o.optJSONArray(k)?.let { a ->
            (0 until a.length()).mapNotNull { i ->
                val bo = a.optJSONObject(i) ?: return@mapNotNull null
                val t = bo.optString("text").trim()
                if (t.isEmpty()) null else SharedBlock(bo.optString("t", "p").ifEmpty { "p" }, t, bo.optBoolean("checked"))
            }
        }.orEmpty()
        return when (kind) {
            ShareKind.Sermon -> SharedThing.Sermon(
                title = title,
                date = if (o.has("date")) o.optLong("date").takeIf { it > 0 } else null,
                scripture = list("scripture"),
                mainMessage = str("mainMessage"),
                keyPoints = list("keyPoints"),
                quotes = list("quotes"),
                application = str("application"),
                prayerPoints = list("prayerPoints"),
                questions = list("questions"),
                outline = blocks("outline"),
                notes = list("notes"),
                transcript = str("transcript")
            )
            ShareKind.Devotional -> SharedThing.Devotional(
                title = title,
                day = str("day") ?: java.time.LocalDate.now().toString(),
                scripture = list("scripture"),
                keyText = str("keyText"),
                reflection = list("reflection"),
                application = list("application"),
                liveItToday = str("liveItToday"),
                prayer = str("prayer"),
                motivation = str("motivation"),
                question = str("question"),
                label = str("label").orEmpty(),
                origin = str("origin"),
                voice = o.optJSONObject("voice")?.let { vo ->
                    SharedVoice(vo.optString("style"), vo.optString("gender"), vo.optDouble("rate", 1.0).toFloat().coerceIn(0.8f, 1.2f), vo.optBoolean("speakPrayer", true))
                }
            )
            ShareKind.Meeting -> SharedThing.Meeting(
                title = title,
                date = if (o.has("date")) o.optLong("date").takeIf { it > 0 } else null,
                minutes = if (o.has("minutes")) o.optInt("minutes").takeIf { it > 0 } else null,
                summary = list("summary"),
                actions = o.optJSONArray("actions")?.let { a ->
                    (0 until a.length()).mapNotNull { i ->
                        val ao = a.optJSONObject(i) ?: return@mapNotNull null
                        val t = ao.optString("text").trim().ifEmpty { return@mapNotNull null }
                        SharedAction(t, ao.optBoolean("done"), ao.optString("owner").trim().ifEmpty { null })
                    }
                }.orEmpty(),
                transcript = str("transcript"),
                lecture = o.optBoolean("lecture")
            )
            else -> SharedThing.Written(
                kind = kind,
                title = title,
                blocks = blocks("blocks"),
                verseRef = str("verseRef")
            )
        }
    }

    /** The card for [t]: a title, one line of summary, and a few numbers. */
    fun infoFor(t: SharedThing, withRecording: Boolean = false): ShareInfo = when (t) {
        is SharedThing.Devotional -> ShareInfo(
            ShareKind.Devotional, t.title,
            summary = (t.scripture.firstOrNull()?.let { "$it · " }.orEmpty() + (t.motivation ?: t.reflection.firstOrNull() ?: t.keyText).orEmpty()).trim().trimEnd('·', ' ').take(ShareInfo.MAX_SUMMARY).ifBlank { null },
            minutes = readingMinutes((t.reflection + t.application + listOfNotNull(t.prayer, t.motivation, t.keyText, t.liveItToday)).joinToString(" ")),
            voice = withRecording
        )
        is SharedThing.Sermon -> ShareInfo(
            ShareKind.Sermon, t.title,
            summary = (t.scripture.firstOrNull()?.let { "$it · " }.orEmpty() + (t.mainMessage ?: t.keyPoints.firstOrNull() ?: t.outline.firstOrNull()?.text).orEmpty()).trim().trimEnd('·', ' ').take(ShareInfo.MAX_SUMMARY).ifBlank { null },
            minutes = readingMinutes((t.keyPoints + t.quotes + t.prayerPoints + t.questions + t.notes + t.outline.map { it.text } + listOfNotNull(t.mainMessage, t.application)).joinToString(" ")),
            count = t.keyPoints.size.takeIf { it > 0 }
        )
        is SharedThing.Meeting -> ShareInfo(
            ShareKind.Meeting, t.title,
            summary = t.summary.firstOrNull()?.take(ShareInfo.MAX_SUMMARY),
            minutes = t.minutes, count = t.actions.size.takeIf { it > 0 }
        )
        is SharedThing.Written -> ShareInfo(
            t.kind, t.title,
            summary = (listOfNotNull(t.verseRef) + t.blocks.filter { it.type != "h" }.take(2).map { it.text }).joinToString(" · ").take(ShareInfo.MAX_SUMMARY).ifBlank { null },
            count = if (t.kind == ShareKind.Cards) t.blocks.count { it.type == "card" }.takeIf { it > 0 } else null
        )
    }

    /** About 200 words a minute, at least one. */
    fun readingMinutes(text: String): Int = (text.split(Regex("\\s+")).count { it.isNotBlank() } / 200).coerceAtLeast(1)
}

/** The circle's kind for sharing, worked out the way its home is (template as a fallback for older circles). */
val Circle.shareSpace: String get() = when {
    isWork -> "work"
    isLearning -> "learning"
    isGeneral -> "general"
    else -> "faith"
}

/** Whether [kind] can be shared into this circle. */
fun Circle.takes(kind: ShareKind): Boolean = ShareKind.allowedIn(kind, shareSpace)
