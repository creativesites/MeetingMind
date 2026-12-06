package com.craftflowtechnologies.meetingmind.ai.voiceprint

import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelStorage
import com.craftflowtechnologies.meetingmind.core.audio.AudioFormatConverter
import com.craftflowtechnologies.meetingmind.core.audio.DecodedAudio
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor
import com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Turns a clip of speech into a voice embedding. The only native-dependent piece of voice
 * recognition; tests substitute a fake. Returns null when no embedding can be made (model not
 * installed, clip empty, or the native side produced nothing).
 */
interface VoiceEmbedder {
    suspend fun embed(samples: FloatArray, sampleRate: Int): FloatArray?
}

/**
 * sherpa-onnx's [SpeakerEmbeddingExtractor], using the CAM++ `embedding.onnx` that ships with the
 * speaker diarization model. Loads the model per call and releases it after: simple and correct,
 * at the cost of a model load per enrolment or suggestion pass.
 */
class SherpaVoiceEmbedder(
    private val modelStorage: ModelStorage,
    private val modelId: String = ModelCatalog.speakerDiarization.id
) : VoiceEmbedder {

    override suspend fun embed(samples: FloatArray, sampleRate: Int): FloatArray? = withContext(Dispatchers.IO) {
        if (samples.isEmpty() || !modelStorage.isInstalled(modelId)) return@withContext null
        val modelFile = File(modelStorage.getModelDirectory(modelId), EMBEDDING_MODEL_FILE_NAME)
        if (!modelFile.exists()) return@withContext null
        val extractor = SpeakerEmbeddingExtractor(
            config = SpeakerEmbeddingExtractorConfig(model = modelFile.absolutePath, numThreads = 2, debug = false, provider = "cpu")
        )
        try {
            val stream = extractor.createStream()
            try {
                stream.acceptWaveform(samples, sampleRate)
                stream.inputFinished()
                if (!extractor.isReady(stream)) null else extractor.compute(stream).takeIf { it.isNotEmpty() }
            } finally {
                stream.release()
            }
        } finally {
            extractor.release()
        }
    }

    private companion object {
        const val EMBEDDING_MODEL_FILE_NAME = "embedding.onnx"
    }
}

/**
 * Enrols named speakers and suggests names for unnamed ones. Audio is decoded to 16 kHz mono and
 * clipped per speaker (at most [VOICE_CLIP_MAX_MS]) before embedding. Spans are `(startMs, endMs)`
 * pairs taken from that speaker's transcript segments.
 */
class VoiceRecognitionEngine(
    private val store: VoicePrintStore,
    private val embedder: VoiceEmbedder,
    private val decode: (File) -> DecodedAudio = AudioFormatConverter::decodeToMono16k
) {
    /** Adds [spans] of [audio] to [name]'s print. Returns false when nothing usable was embedded. */
    suspend fun enrol(audio: File, spans: List<Pair<Long, Long>>, name: String): Boolean {
        val key = VoiceMath.personKey(name)
        if (key.isEmpty()) return false
        val embedding = withContext(Dispatchers.IO) {
            val decoded = decode(audio)
            val clip = VoiceMath.clipFor(spans, decoded.samples, decoded.sampleRate)
            if (clip.isEmpty()) null else embedder.embed(clip, decoded.sampleRate)
        } ?: return false
        store.addSample(key, name.trim(), embedding)
        return true
    }

    /**
     * For each unnamed speaker (id → spans), the name of a stored person whose voice matches, if any.
     * Empty when no prints are stored, so a meeting is only decoded when there is someone to match.
     */
    suspend fun suggest(audio: File, speakers: Map<String, List<Pair<Long, Long>>>): Map<String, String> {
        val prints = store.all()
        if (prints.isEmpty() || speakers.isEmpty()) return emptyMap()
        return withContext(Dispatchers.IO) {
            val decoded = decode(audio)
            speakers.mapNotNull { (speakerId, spans) ->
                val clip = VoiceMath.clipFor(spans, decoded.samples, decoded.sampleRate)
                if (clip.isEmpty()) return@mapNotNull null
                val query = embedder.embed(clip, decoded.sampleRate) ?: return@mapNotNull null
                VoiceMath.bestMatch(query, prints)?.let { speakerId to it.print.name }
            }.toMap()
        }
    }
}
