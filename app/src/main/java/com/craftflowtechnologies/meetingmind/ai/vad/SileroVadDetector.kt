package com.craftflowtechnologies.meetingmind.ai.vad

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.SherpaEngineManager
import com.craftflowtechnologies.meetingmind.core.audio.AudioFormatConverter
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.SpeechSegment
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File

/**
 * Real Silero VAD via sherpa-onnx's [com.k2fsa.sherpa.onnx.Vad]. Decodes the actual recording
 * to 16 kHz mono PCM (see [AudioFormatConverter]) and feeds real audio frames through the
 * model — no synthetic/time-based speech detection.
 */
class SileroVadDetector(
    private val modelStorage: ModelStorage,
    private val modelId: String = ModelCatalog.sileroVad.id
) : VoiceActivityDetector {

    override suspend fun detectSpeechIntervals(
        audioFile: File,
        totalDurationMs: Long
    ): AiResult<List<SpeechInterval>> {
        if (!modelStorage.isInstalled(modelId)) {
            return AiResult.ModelUnavailable(modelId, "No local voice activity detection model is installed on this device.")
        }

        val modelFile = File(modelStorage.getModelDirectory(modelId), VAD_MODEL_FILE_NAME)
        if (!modelFile.exists()) {
            return AiResult.ModelUnavailable(modelId, "VAD model file is missing from local storage.")
        }

        return try {
            val audio = com.craftflowtechnologies.meetingmind.core.audio.PreparedAudio.open(audioFile)
            if (audio.sampleCount == 0L) {
                return AiResult.Success(emptyList())
            }
            val audioMs = audio.durationMs
            var regions = runVad(modelFile, audio, SPEECH_THRESHOLD)
            // A quiet or distant recording can sit under the normal threshold for whole minutes.
            // When the detector heard much less speech than there is clear sound, listen again more
            // sensitively before deciding what to transcribe.
            val energetic = com.craftflowtechnologies.meetingmind.core.audio.LevelAnalysis.energeticRegions(audio.frameRms)
            val energeticMs = energetic.sumOf { it.last + 1 - it.first }
            if (energeticMs >= MIN_ENERGY_FOR_RETRY_MS && SpeechCoverage.speechMs(regions) < energeticMs * RETRY_BELOW_FRACTION) {
                regions = SpeechCoverage.union(regions, runVad(modelFile, audio, QUIET_SPEECH_THRESHOLD))
            }
            // Whatever loud stretch the detector still missed is transcribed anyway: a speech model
            // hearing a little noise costs far less than a sentence silently missing from the notes.
            AiResult.Success(SpeechCoverage.withMissedEnergy(regions, energetic, audioMs))
        } catch (e: Exception) {
            AiResult.Failed(e.message ?: "Voice activity detection failed.", e)
        }
    }

    private suspend fun runVad(
        modelFile: File,
        audio: com.craftflowtechnologies.meetingmind.core.audio.PcmAudio,
        threshold: Float
    ): List<SpeechInterval> {
        val config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = modelFile.absolutePath,
                threshold = threshold,
                minSilenceDuration = MIN_SILENCE_DURATION_SEC,
                minSpeechDuration = MIN_SPEECH_DURATION_SEC,
                windowSize = WINDOW_SIZE_SAMPLES,
                maxSpeechDuration = MAX_SPEECH_DURATION_SEC
            ),
            sampleRate = AudioFormatConverter.TARGET_SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu"
        )
        // Keyed by threshold too: the cached detector carries its threshold and its stream state.
        val vad = SherpaEngineManager.getOrCreateVad("$modelId@$threshold", config)
        vad.reset()
        val intervals = mutableListOf<SpeechInterval>()
        var offset = 0L
        // Read the recording in blocks, never whole.
        val block = WINDOW_SIZE_SAMPLES * 320L
        while (offset < audio.sampleCount) {
            val samples = audio.read(offset, offset + block)
            var i = 0
            while (i + WINDOW_SIZE_SAMPLES <= samples.size) {
                vad.acceptWaveform(samples.copyOfRange(i, i + WINDOW_SIZE_SAMPLES))
                drainSegments(vad, intervals)
                i += WINDOW_SIZE_SAMPLES
            }
            offset += samples.size.toLong()
            if (samples.isEmpty()) break
        }
        vad.flush()
        drainSegments(vad, intervals)
        return intervals
    }

    private fun drainSegments(vad: com.k2fsa.sherpa.onnx.Vad, out: MutableList<SpeechInterval>) {
        while (!vad.empty()) {
            out.add(toSpeechInterval(vad.front()))
            vad.pop()
        }
    }

    private fun toSpeechInterval(segment: SpeechSegment): SpeechInterval {
        val sampleRate = AudioFormatConverter.TARGET_SAMPLE_RATE
        val startMs = segment.start.toLong() * 1000L / sampleRate
        val endMs = (segment.start.toLong() + segment.samples.size.toLong()) * 1000L / sampleRate
        return SpeechInterval(startMs = startMs, endMs = endMs, confidence = null)
    }

    private companion object {
        const val VAD_MODEL_FILE_NAME = "silero_vad.onnx"
        const val SPEECH_THRESHOLD = 0.5f
        // How long silence must persist before the current speech interval is closed. The
        // library/example default (0.25s) is tuned for short voice commands and is far too eager
        // for continuous speech: people pause a few hundred milliseconds mid-sentence constantly,
        // so at 0.25s a single spoken thought was being cut into a stack of fragments — sometimes
        // a couple of words each — since one VAD interval becomes exactly one transcript segment
        // (see SherpaParakeetSpeechRecognizer). 0.7s sits above ordinary mid-thought hesitation
        // but still below a real turn-taking pause. Fragments that survive this are additionally
        // regrouped by TranscriptStructureEngine after diarization; both layers matter, because
        // longer intervals also give the ASR more acoustic context per decode. Deliberately NOT
        // raised further to compensate for remaining fragmentation — that is the structure
        // engine's job, so it works regardless of exactly where this threshold sits.
        const val MIN_SILENCE_DURATION_SEC = 0.7f
        const val MIN_SPEECH_DURATION_SEC = 0.25f
        const val WINDOW_SIZE_SAMPLES = 512
        // Meeting speech turns run much longer than short voice-command style utterances;
        // the sherpa-onnx example default is 5s, which is far too aggressive for meetings.
        const val MAX_SPEECH_DURATION_SEC = 30.0f
        /** The sensitive second pass for quiet or distant speech. */
        const val QUIET_SPEECH_THRESHOLD = 0.3f
        /** Listen again when speech found is under this share of the clearly loud audio. */
        const val RETRY_BELOW_FRACTION = 0.6
        const val MIN_ENERGY_FOR_RETRY_MS = 5_000L
    }
}
