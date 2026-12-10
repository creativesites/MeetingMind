package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File

/** What "Write it out" came back with. */
sealed interface SeedWriteOutcome {
    data class Written(val text: String, val cloud: Boolean) : SeedWriteOutcome
    /** Nothing can write it out: cloud AI is off for notes and the phone has no speech model. */
    data object NoModel : SeedWriteOutcome
    data object Failed : SeedWriteOutcome
}

/** One way to turn a voice note into words. Returns null when this way is not set up. */
fun interface SeedSpeechEngine {
    suspend fun words(audio: File, durationMs: Long): AiResult<List<CanonicalWord>>?
}

/**
 * Writes a seed's voice note out, the way the journal writes out a spoken page: in the cloud when
 * the person's notes use cloud AI (and the journal is not set to stay on the phone), otherwise with
 * the phone's own speech model. If the cloud can't answer, the phone tries.
 */
class SeedVoiceWriter(private val cloud: SeedSpeechEngine, private val phone: SeedSpeechEngine) {

    suspend fun write(audio: File, durationMs: Long): SeedWriteOutcome {
        if (!audio.exists() || audio.length() == 0L) return SeedWriteOutcome.Failed
        var tried = false
        cloud.words(audio, durationMs)?.let { r ->
            tried = true
            text(r)?.let { return SeedWriteOutcome.Written(it, cloud = true) }
        }
        val local = phone.words(audio, durationMs)
        if (local != null && local !is AiResult.ModelUnavailable) {
            tried = true
            text(local)?.let { return SeedWriteOutcome.Written(it, cloud = false) }
        }
        return if (tried) SeedWriteOutcome.Failed else SeedWriteOutcome.NoModel
    }

    companion object {
        /** Words to a sentence: joined by spaces, with no space before punctuation. Null when nothing was heard. */
        fun join(words: List<CanonicalWord>): String? = words.joinToString(" ") { it.text.trim() }
            .replace(Regex("\\s+([,.!?;:])"), "$1")
            .replace(Regex("\\s+"), " ")
            .trim()
            .replaceFirstChar { it.uppercase() }
            .takeIf { it.isNotEmpty() }

        private fun text(r: AiResult<List<CanonicalWord>>): String? = (r as? AiResult.Success)?.value?.let(::join)

        fun forApp(context: Context): SeedVoiceWriter = SeedVoiceWriter(CloudSeedSpeech(context.applicationContext), PhoneSeedSpeech(context.applicationContext))
    }
}

/** Gemini, when the person's notes use cloud AI and the journal is not phone only. */
class CloudSeedSpeech(private val context: Context) : SeedSpeechEngine {
    override suspend fun words(audio: File, durationMs: Long): AiResult<List<CanonicalWord>>? {
        val allowed = runCatching {
            !com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHelpersStore.read(context).phoneOnly &&
                com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context)
                    .preferencesFlow.first().processingProfile == ProcessingProfile.INTERNET
        }.getOrDefault(false)
        if (!allowed) return null
        val transport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(context)
        if (!runCatching { transport.refreshConfigured() }.getOrDefault(false)) return null
        val engine = com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTranscriptionEngine(transport)
        val result = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
            runCatching { engine.transcribe(audio, durationMs) }.getOrElse { AiResult.Failed(it.message ?: "failed", it) }
        } ?: AiResult.Failed("no answer in time")
        if (result !is AiResult.Success) {
            com.craftflowtechnologies.meetingmind.core.diagnostics.Breadcrumbs.log("seeds", "cloud write-out: ${result::class.simpleName}")
        }
        return when (result) {
            is AiResult.Success -> AiResult.Success(result.value.words)
            is AiResult.Failed -> result
            else -> AiResult.Failed(result::class.simpleName ?: "failed")
        }
    }

    private companion object { const val CLOUD_TIMEOUT_MS = 90_000L }
}

/** The phone's own speech model (the one meetings use), when it is downloaded. */
class PhoneSeedSpeech(private val context: Context) : SeedSpeechEngine {
    override suspend fun words(audio: File, durationMs: Long): AiResult<List<CanonicalWord>> = withContext(Dispatchers.Default) {
        val storage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context)
        val recognizer = com.craftflowtechnologies.meetingmind.ai.asr.SherpaParakeetSpeechRecognizer(storage)
        runCatching {
            recognizer.transcribe(
                audioFile = audio,
                totalDurationMs = durationMs,
                meetingId = "seed_${audio.nameWithoutExtension}",
                speechRegions = emptyList(),
                options = com.craftflowtechnologies.meetingmind.ai.asr.TranscriptionOptions(),
                onProgress = { _, _ -> }
            )
        }.getOrElse { AiResult.Failed(it.message ?: "failed", it) }
    }
}

/** "Write out my voice notes": on unless the person turned it off. */
object SeedVoicePrefs {
    private const val FILE = "seeds"
    private const val AUTO = "auto_write_out"
    fun autoWrite(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(AUTO, true)
    fun setAutoWrite(context: Context, on: Boolean) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(AUTO, on).apply()
}
