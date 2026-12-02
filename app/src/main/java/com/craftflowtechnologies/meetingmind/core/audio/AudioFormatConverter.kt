package com.craftflowtechnologies.meetingmind.core.audio

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteOrder

/** Decoded audio, always normalized to [AudioFormatConverter.TARGET_SAMPLE_RATE] Hz, mono, in [-1, 1]. */
data class DecodedAudio(val samples: FloatArray, val sampleRate: Int)

/**
 * Real audio preparation layer:
 *
 * ```
 * Recorded/imported file -> MediaExtractor+MediaCodec decode -> mono downmix
 *   -> linear resample to 16 kHz -> normalized Float32 PCM
 * ```
 *
 * Every local AI model in this app (VAD, ASR) expects 16 kHz mono PCM. Rather than assume
 * recordings/imports are already in that format, this class explicitly decodes and converts
 * whatever container/codec/channel-layout/sample-rate the source file actually has. The
 * original recording file is never modified — this only ever reads it and produces new,
 * separate in-memory sample data.
 */
object AudioFormatConverter {
    const val TARGET_SAMPLE_RATE = 16000
    private const val DEQUEUE_TIMEOUT_US = 10_000L
    /** Far longer than any healthy decode goes without a buffer moving; a real recording never gets near it. */
    private const val DECODE_STALL_LIMIT_NS = 30_000_000_000L

    /**
     * The whole recording as 16 kHz mono floats, level-corrected. Decoded through [PreparedAudio],
     * which reads the decoder's real output format and keeps the decoded copy for later stages.
     * Prefer [PreparedAudio.open] and windowed reads: this holds the whole recording in memory.
     */
    fun decodeToMono16k(audioFile: File): DecodedAudio =
        PreparedAudio.open(audioFile).use { DecodedAudio(it.readAll(), TARGET_SAMPLE_RATE) }

    internal fun downmixToMono(interleaved: ShortArray, channelCount: Int): ShortArray {
        if (channelCount <= 1) return interleaved
        val frameCount = interleaved.size / channelCount
        val mono = ShortArray(frameCount)
        for (frame in 0 until frameCount) {
            var sum = 0
            for (channel in 0 until channelCount) {
                sum += interleaved[frame * channelCount + channel]
            }
            mono[frame] = (sum / channelCount).toInt().toShort()
        }
        return mono
    }

    /** Simple, real linear-interpolation resampler — adequate for VAD/ASR feature extraction. */
    internal fun linearResample(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate == toRate) return input
        val ratio = toRate.toDouble() / fromRate.toDouble()
        val outputLength = (input.size * ratio).toInt().coerceAtLeast(1)
        val output = ShortArray(outputLength)
        for (i in output.indices) {
            val sourcePosition = i / ratio
            val sourceIndex = sourcePosition.toInt()
            val fraction = sourcePosition - sourceIndex
            val sample0 = input[sourceIndex.coerceIn(0, input.size - 1)]
            val sample1 = input[(sourceIndex + 1).coerceIn(0, input.size - 1)]
            output[i] = (sample0 + (sample1 - sample0) * fraction).toInt().toShort()
        }
        return output
    }
}
