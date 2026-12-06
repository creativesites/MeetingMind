package com.craftflowtechnologies.meetingmind.ai.benchmark

import com.craftflowtechnologies.meetingmind.ai.asr.SherpaOmnilingualSpeechRecognizer
import com.craftflowtechnologies.meetingmind.ai.asr.SherpaParakeetSpeechRecognizer
import com.craftflowtechnologies.meetingmind.ai.asr.SherpaWhisperSpeechRecognizer
import com.craftflowtechnologies.meetingmind.ai.asr.SpeechRecognizer
import com.craftflowtechnologies.meetingmind.ai.asr.TranscriptionOptions
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import com.craftflowtechnologies.meetingmind.ai.transcript.AsrWindowReconciler
import com.craftflowtechnologies.meetingmind.ai.vad.SileroVadDetector
import com.craftflowtechnologies.meetingmind.ai.vad.SpeechCoverage
import com.craftflowtechnologies.meetingmind.core.audio.PreparedAudio
import java.io.File
import java.util.Locale

/**
 * Transcript accuracy on real recordings, run on a phone with the installed models.
 *
 * Next to each recording `name.m4a` (or .wav, .mp3…), put `name.ref.txt`: what was said, typed by
 * a person who listened. Punctuation and case are ignored. The report gives word error rate, how
 * much of the audio the voice detector kept, and speed, per recording and overall. Judge a change
 * to transcription against the previous report on the same recordings. Written to
 * `transcript-report.md` in the same folder.
 */
object TranscriptGoldenSet {

    data class Result(
        val name: String,
        val modelId: String,
        val referenceWords: Int,
        val errors: Int,
        val hypothesisWords: Int,
        val audioMs: Long,
        val vadSpeechMs: Long,
        val elapsedMs: Long,
        val failure: String? = null
    ) {
        val wer: Double get() = if (referenceWords == 0) 0.0 else errors.toDouble() / referenceWords
    }

    private val AUDIO_EXTENSIONS = setOf("m4a", "wav", "mp3", "aac", "ogg", "opus", "flac", "3gp", "mp4", "webm")

    fun words(text: String): List<String> =
        text.split(Regex("\\s+")).map { AsrWindowReconciler.normalize(it) }.filter { it.isNotEmpty() }

    /** Word-level edit distance in two rows of memory: a 40-minute recording has thousands of words. */
    fun wordErrors(reference: List<String>, hypothesis: List<String>): Int {
        var previous = IntArray(hypothesis.size + 1) { it }
        var current = IntArray(hypothesis.size + 1)
        for (i in 1..reference.size) {
            current[0] = i
            for (j in 1..hypothesis.size) {
                val sub = previous[j - 1] + if (reference[i - 1] == hypothesis[j - 1]) 0 else 1
                current[j] = minOf(sub, previous[j] + 1, current[j - 1] + 1)
            }
            val t = previous; previous = current; current = t
        }
        return previous[hypothesis.size]
    }

    /** Pairs of (recording, reference text) in [dir]. */
    fun cases(dir: File): List<Pair<File, File>> =
        dir.listFiles().orEmpty()
            .filter { it.extension.lowercase(Locale.US) in AUDIO_EXTENSIONS }
            .mapNotNull { audio -> File(dir, audio.nameWithoutExtension + ".ref.txt").takeIf { it.exists() }?.let { audio to it } }
            .sortedBy { it.first.name }

    suspend fun runFolder(dir: File, modelStorage: ModelStorage, language: String? = null): String {
        val cases = cases(dir)
        if (cases.isEmpty()) return "## Transcript accuracy\n\nNo recordings with a `name.ref.txt` reference in this folder.\n"
        val model = AsrModelResolver.resolve(modelStorage, selectedId = null, language = language)
            ?: return "## Transcript accuracy\n\nNo speech model is installed.\n"
        val recognizer = recognizerFor(modelStorage, model.id)
        val vad = SileroVadDetector(modelStorage)
        val results = cases.map { (audio, ref) -> runOne(audio, ref.readText(), model.id, recognizer, vad, language) }
        return report(results).also { runCatching { File(dir, "transcript-report.md").writeText(it) } }
    }

    private suspend fun runOne(
        audio: File,
        referenceText: String,
        modelId: String,
        recognizer: SpeechRecognizer,
        vad: SileroVadDetector,
        language: String?
    ): Result {
        val reference = words(referenceText)
        val start = System.currentTimeMillis()
        return try {
            val audioMs = PreparedAudio.open(audio).durationMs
            val regions = (vad.detectSpeechIntervals(audio, audioMs) as? AiResult.Success)?.value.orEmpty()
            val options = TranscriptionOptions(modelId = modelId, language = language ?: "auto")
            when (val r = recognizer.transcribe(audio, audioMs, "benchmark-${audio.nameWithoutExtension}", regions, options) { _, _ -> }) {
                is AiResult.Success -> {
                    val hypothesis = r.value.flatMap { words(it.text) }
                    Result(audio.name, modelId, reference.size, wordErrors(reference, hypothesis), hypothesis.size,
                        audioMs, SpeechCoverage.speechMs(regions), System.currentTimeMillis() - start)
                }
                else -> Result(audio.name, modelId, reference.size, reference.size, 0, audioMs, SpeechCoverage.speechMs(regions),
                    System.currentTimeMillis() - start, failure = r.toString().take(200))
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result(audio.name, modelId, reference.size, reference.size, 0, 0, 0, System.currentTimeMillis() - start, failure = e.message)
        } finally {
            runCatching { PreparedAudio.evict(audio) }
        }
    }

    fun report(results: List<Result>): String = buildString {
        appendLine("## Transcript accuracy")
        appendLine()
        val refWords = results.sumOf { it.referenceWords }
        val errors = results.sumOf { it.errors }
        val audioMs = results.sumOf { it.audioMs }
        val elapsed = results.sumOf { it.elapsedMs }
        appendLine("Model: ${results.map { it.modelId }.distinct().joinToString()}")
        appendLine("Overall word error rate: ${pct(if (refWords == 0) 0.0 else errors.toDouble() / refWords)} over $refWords words")
        if (audioMs > 0) appendLine("Speed: ${String.format(Locale.US, "%.2f", elapsed.toDouble() / audioMs)}× real time")
        appendLine()
        appendLine("| Recording | WER | Ref words | Got words | Speech kept | Time |")
        appendLine("|---|---|---|---|---|---|")
        results.forEach { r ->
            val kept = if (r.audioMs > 0) pct(r.vadSpeechMs.toDouble() / r.audioMs) else "–"
            appendLine("| ${r.name} | ${r.failure?.let { "failed" } ?: pct(r.wer)} | ${r.referenceWords} | ${r.hypothesisWords} | $kept | ${r.elapsedMs / 1000}s |")
        }
        results.filter { it.failure != null }.forEach { appendLine("\n${it.name}: ${it.failure}") }
    }

    private fun pct(d: Double) = String.format(Locale.US, "%.1f%%", d * 100)

    private fun recognizerFor(modelStorage: ModelStorage, modelId: String): SpeechRecognizer = when (modelId) {
        ModelCatalog.omnilingualAsr300mInt8.id, ModelCatalog.omnilingualAsr1bInt8.id ->
            SherpaOmnilingualSpeechRecognizer(modelStorage, modelId)
        ModelCatalog.whisperLargeV3Int8.id, ModelCatalog.whisperTurboInt8.id ->
            SherpaWhisperSpeechRecognizer(modelStorage, modelId)
        else -> SherpaParakeetSpeechRecognizer(modelStorage, modelId)
    }
}
