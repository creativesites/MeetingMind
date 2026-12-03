package com.craftflowtechnologies.meetingmind.ai.voiceprint

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.sqrt

/**
 * Pure parts of "Recognise voices I have named" (on this phone only). No Android, no native code:
 * everything here runs in plain JVM tests. The native embedding call lives behind [VoiceEmbedder].
 */

/**
 * Cosine similarity at or above which an unnamed speaker is suggested as a name someone has
 * already given. Chosen conservatively: a suggestion is only ever a pre-filled answer the person
 * still has to tap, so a false suggestion costs one tap, while a missed one costs nothing. 0.6 sits
 * well above the 0.72 clustering cut used by the diarizer, so suggestions need clearly closer
 * voices than the diarizer needed to group segments into one speaker.
 */
const val VOICE_MATCH_THRESHOLD = 0.6f

/** Most audio used to make one voice print. Enough for a stable embedding; keeps decode and compute short. */
const val VOICE_CLIP_MAX_MS = 30_000L

/**
 * One person's voice print: a running mean of unit-length embeddings, plus how many clips it averages.
 * The mean is kept unit-length so it compares by cosine like the samples it came from.
 */
class VoicePrint(val personKey: String, val name: String, val embedding: FloatArray, val count: Int) {
    init { require(count >= 1) { "A voice print averages at least one clip" } }

    /** The print after one more clip, as a running mean of unit-length vectors. [name] is the latest spelling typed. */
    fun withClip(name: String, clip: FloatArray): VoicePrint {
        val unit = VoiceMath.unit(clip)
        return VoicePrint(personKey, name, VoiceMath.runningMean(embedding, count, unit), count + 1)
    }

    override fun equals(other: Any?): Boolean = other is VoicePrint &&
        other.personKey == personKey && other.name == name && other.count == count && other.embedding.contentEquals(embedding)

    override fun hashCode(): Int = ((personKey.hashCode() * 31 + name.hashCode()) * 31 + count) * 31 + embedding.contentHashCode()
}

data class VoiceMatch(val print: VoicePrint, val score: Float)

object VoiceMath {
    /** Cosine similarity; 0 for mismatched sizes, empty or zero vectors. */
    fun cosine(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i].toDouble() * b[i]
            magA += a[i].toDouble() * a[i]
            magB += b[i].toDouble() * b[i]
        }
        val denom = sqrt(magA) * sqrt(magB)
        return if (denom > 0.0) (dot / denom).coerceIn(-1.0, 1.0).toFloat() else 0f
    }

    fun unit(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        val norm = sqrt(sum).toFloat()
        return if (norm > 0f) FloatArray(v.size) { v[it] / norm } else v.copyOf()
    }

    /** Running mean after [count] existing samples whose mean is [mean], adding [sample]. */
    fun runningMean(mean: FloatArray, count: Int, sample: FloatArray): FloatArray {
        require(mean.size == sample.size) { "Embedding sizes differ: ${mean.size} vs ${sample.size}" }
        val n = count + 1
        return FloatArray(mean.size) { i -> mean[i] + (sample[i] - mean[i]) / n }
    }

    /**
     * The stored person whose print is closest to [query], if that closeness reaches [threshold].
     * Prints of a different size than [query] are skipped rather than compared. Ties keep the
     * first print given, so the answer is deterministic for a given store.
     */
    fun bestMatch(query: FloatArray, prints: Collection<VoicePrint>, threshold: Float = VOICE_MATCH_THRESHOLD): VoiceMatch? {
        var best: VoiceMatch? = null
        for (p in prints) {
            if (p.embedding.size != query.size) continue
            val score = cosine(query, p.embedding)
            if (score >= threshold && (best == null || score > best.score)) best = VoiceMatch(p, score)
        }
        return best
    }

    /**
     * Picks audio for one voice print: the speaker's spans in time order, cut so the total is at
     * most [maxMs]. Spans are clamped to the recording. Returns an empty array when nothing usable.
     */
    fun clipFor(
        spans: List<Pair<Long, Long>>,
        samples: FloatArray,
        sampleRate: Int,
        maxMs: Long = VOICE_CLIP_MAX_MS
    ): FloatArray {
        val out = ArrayList<Float>()
        var budget = sampleRate.toLong() * maxMs / 1000
        for ((startMs, endMs) in spans.sortedBy { it.first }) {
            if (budget <= 0) break
            val from = (startMs * sampleRate / 1000).coerceIn(0, samples.size.toLong()).toInt()
            val to = (endMs * sampleRate / 1000).coerceIn(0, samples.size.toLong()).toInt()
            if (to <= from) continue
            val take = minOf((to - from).toLong(), budget).toInt()
            for (i in from until from + take) out.add(samples[i])
            budget -= take
        }
        return out.toFloatArray()
    }

    /** The key a person's voice print is stored under: the name as typed, trimmed and case-folded. */
    fun personKey(name: String): String = name.trim().lowercase(Locale.ROOT)
}

/** The on-disk form of the store: versioned JSON, so a later format can be read or ignored safely. */
object VoicePrintCodec {
    private const val VERSION = 1

    fun encode(prints: Collection<VoicePrint>): String = JSONObject().apply {
        put("v", VERSION)
        put("prints", JSONArray().also { arr ->
            prints.forEach { p ->
                arr.put(JSONObject().apply {
                    put("key", p.personKey)
                    put("name", p.name)
                    put("count", p.count)
                    put("e", JSONArray().also { e -> p.embedding.forEach { e.put(it.toDouble()) } })
                })
            }
        })
    }.toString()

    /** Unreadable or unknown-version input gives an empty store, never a crash. */
    fun decode(raw: String?): List<VoicePrint> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val o = JSONObject(raw)
            if (o.optInt("v", -1) != VERSION) return@runCatching emptyList()
            val arr = o.getJSONArray("prints")
            (0 until arr.length()).mapNotNull { i ->
                val p = arr.getJSONObject(i)
                val e = p.getJSONArray("e")
                val emb = FloatArray(e.length()) { e.getDouble(it).toFloat() }
                val count = p.getInt("count")
                if (emb.isEmpty() || count < 1) null else VoicePrint(p.getString("key"), p.getString("name"), emb, count)
            }
        }.getOrDefault(emptyList())
    }
}
