package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import com.craftflowtechnologies.meetingmind.core.notify.DeepLink
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** What a seed is. */
enum class SeedKind(val label: String, val packet: String) {
    IDEA("An idea", "IDEA"),
    TRY("Something to try", "TO TRY"),
    DREAM("A dream", "DREAM"),
    HABIT("A habit to grow", "HABIT")
}

/** When to come back to a seed. */
enum class SeedCheck(val label: String) { WEEK("In a week"), TWO_WEEKS("In 2 weeks"), MONTH("In a month"), NONE("Never") }

/** One watering: a note, a photo or a voice note added later, with when. */
data class SeedWater(
    val at: Long,
    val text: String? = null,
    val path: String? = null,
    val kind: String? = null,
    val durationMs: Long? = null,
    /** A voice water, written out ("Write it out"). */
    val said: String? = null
) {
    val isPhoto: Boolean get() = kind == PHOTO
    val isVoice: Boolean get() = kind == VOICE

    companion object {
        const val PHOTO = "photo"
        const val VOICE = "voice"
    }
}

/** A seed's details beyond its name and words, kept in the note's metadata. */
data class SeedDetails(
    val kind: SeedKind = SeedKind.IDEA,
    val tags: List<String> = emptyList(),
    val checkOn: LocalDate? = null,
    val link: String? = null,
    val photo: String? = null,
    val voice: String? = null,
    val voiceMs: Long? = null,
    val waters: List<SeedWater> = emptyList(),
    /** The voice note, written out ("Write it out"); the person can edit it. */
    val voiceText: String? = null
)

/** A seed as its card shows it. */
data class SeedUi(
    val id: String,
    val title: String,
    val details: String,
    val plantedAt: Long,
    val d: SeedDetails
)

/** Metadata keys and their (de)coding. Pure, so it is tested on the JVM. */
object SeedKeys {
    const val KIND = "seed_kind"
    const val TAGS = "seed_tags"
    const val CHECK = "seed_check"
    const val LINK = "seed_link"
    const val PHOTO = "seed_photo"
    const val VOICE = "seed_voice"
    const val VOICE_MS = "seed_voice_ms"
    const val WATERS = "seed_waters"
    const val VOICE_TEXT = "seed_voice_text"
    /** The name a seed said out loud gets until its words are written out and name it. */
    const val SPOKEN_TITLE = "A seed you said"

    /** A name from what was said: the first few words, up to the first sentence's end. */
    fun nameFrom(said: String): String? {
        val first = said.trim().split(Regex("(?<=[.!?])\\s+")).firstOrNull()?.trim().orEmpty()
        val words = first.trimEnd('.', '!', '?', ',').split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val name = words.take(7).joinToString(" ")
        return (if (words.size > 7) "$name…" else name).replaceFirstChar { it.uppercase() }
    }

    const val MAX_TAGS = 6
    const val MAX_TAG = 24

    fun read(m: Map<String, String>): SeedDetails = SeedDetails(
        kind = SeedKind.entries.firstOrNull { it.name == m[KIND] } ?: SeedKind.IDEA,
        tags = tags(m[TAGS]),
        checkOn = m[CHECK]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        link = m[LINK]?.trim()?.takeIf { it.isNotEmpty() },
        photo = m[PHOTO]?.takeIf { it.isNotEmpty() },
        voice = m[VOICE]?.takeIf { it.isNotEmpty() },
        voiceMs = m[VOICE_MS]?.toLongOrNull(),
        waters = waters(m[WATERS]),
        voiceText = m[VOICE_TEXT]?.trim()?.takeIf { it.isNotEmpty() }
    )

    /** The metadata for [d] (empty values clear a key). */
    fun write(d: SeedDetails): Map<String, String> = mapOf(
        KIND to d.kind.name,
        TAGS to cleanTags(d.tags).joinToString(","),
        CHECK to d.checkOn?.toString().orEmpty(),
        LINK to d.link?.trim().orEmpty(),
        PHOTO to d.photo.orEmpty(),
        VOICE to d.voice.orEmpty(),
        VOICE_MS to d.voiceMs?.toString().orEmpty(),
        WATERS to encodeWaters(d.waters),
        VOICE_TEXT to d.voiceText?.trim().orEmpty()
    )

    fun tags(raw: String?): List<String> = cleanTags(raw?.split(',').orEmpty())

    /** Trimmed, without a leading #, no duplicates (ignoring case), at most [MAX_TAGS]. */
    fun cleanTags(tags: List<String>): List<String> =
        tags.map { it.trim().removePrefix("#").replace(",", " ").trim().take(MAX_TAG) }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.take(MAX_TAGS)

    fun waters(raw: String?): List<SeedWater> {
        val a = raw?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            SeedWater(
                at = o.optLong("at"),
                text = o.optString("text").takeIf { it.isNotBlank() },
                path = o.optString("path").takeIf { it.isNotBlank() },
                kind = o.optString("kind").takeIf { it.isNotBlank() },
                durationMs = o.optLong("ms").takeIf { it > 0 },
                said = o.optString("said").takeIf { it.isNotBlank() }
            ).takeIf { it.at > 0 && (it.text != null || it.path != null) }
        }.sortedBy { it.at }
    }

    fun encodeWaters(waters: List<SeedWater>): String = JSONArray().apply {
        waters.forEach { w ->
            put(JSONObject().apply {
                put("at", w.at)
                w.text?.let { put("text", it) }
                w.path?.let { put("path", it) }
                w.kind?.let { put("kind", it) }
                w.durationMs?.let { put("ms", it) }
                w.said?.let { put("said", it) }
            })
        }
    }.toString()

    fun checkDate(c: SeedCheck, today: LocalDate): LocalDate? = when (c) {
        SeedCheck.WEEK -> today.plusWeeks(1)
        SeedCheck.MONTH -> today.plusMonths(1)
        SeedCheck.TWO_WEEKS -> today.plusWeeks(2)
        SeedCheck.NONE -> null
    }

    fun ui(note: Note): SeedUi = SeedUi(
        id = note.id, title = note.title.trim(), details = note.plainText.trim().removePrefix(note.title.trim()).trim(),
        plantedAt = note.createdAt, d = read(note.metadata)
    )

    /** How tall the packet's sprout grows: a little with each watering, full at eight. */
    fun growth(waters: Int): Float = (0.2f + waters.coerceAtMost(8) * 0.1f).coerceAtMost(1f)
}

/** The "check on it" notification for a seed. */
object SeedReminders {
    fun schedule(context: Context, noteId: String, on: LocalDate?, zone: ZoneId = ZoneId.systemDefault()) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        val name = "seed-check-$noteId"
        if (on == null) { wm.cancelUniqueWork(name); return }
        val at = on.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val request = OneTimeWorkRequestBuilder<SeedCheckWorker>()
            .setInitialDelay((at - Instant.now().toEpochMilli()).coerceAtLeast(60_000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(SeedCheckWorker.KEY_NOTE to noteId))
            .build()
        wm.enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    }
}

class SeedCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_NOTE) ?: return Result.success()
        // Only that a seed is waiting, never what it is (lock-screen privacy).
        AppNotifications.personalReminder(applicationContext, 960 + (id.hashCode() and 0x3F), "A seed to check on", "You asked to come back to one of your seeds. Give it some water?", DeepLink.Seeds)
        return Result.success()
    }

    companion object { const val KEY_NOTE = "note_id" }
}
