package com.craftflowtechnologies.meetingmind.core.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.BufferedOutputStream
import java.io.Closeable
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import kotlin.math.sqrt

/**
 * A recording decoded once to 16 kHz mono 16-bit PCM on disk, read in windows.
 *
 * Speech detection, every speech model and speaker separation used to decode the whole recording
 * into memory on their own: a one-hour meeting was several hundred megabytes of arrays, made twice,
 * and long recordings ran out of memory. Now the recording is decoded once, streamed to a file in
 * the app's cache, and each stage reads only the window it is working on.
 *
 * [gain] evens out quiet recordings (a phone across the table). It is applied when samples are
 * read, never written back, and the original recording is never touched.
 */
class PcmAudio internal constructor(
    val file: File,
    /** Samples in the file (16 kHz mono). */
    val sampleCount: Long,
    /** Applied to every sample read; 1 means the recording was already at a good level. */
    val gain: Float,
    /** RMS of each [FRAME_SAMPLES]-sample frame, before [gain]. For energy checks without re-reading the file. */
    val frameRms: FloatArray
) : Closeable {

    val sampleRate: Int get() = SAMPLE_RATE
    val durationMs: Long get() = sampleCount * 1000L / SAMPLE_RATE

    /** Samples [startSample, endSample) as floats in [-1, 1], with [gain] applied. Clamped to the file. */
    @Synchronized
    fun read(startSample: Long, endSample: Long): FloatArray {
        val from = startSample.coerceIn(0L, sampleCount)
        val to = endSample.coerceIn(from, sampleCount)
        val count = (to - from).toInt()
        if (count == 0) return FloatArray(0)
        val bytes = ByteArray(count * 2)
        // Opened per read: windows are seconds long, so this costs nothing, and no file handle is
        // left open by a stage that forgets to close.
        RandomAccessFile(file, "r").use { raf ->
            raf.seek(from * 2)
            raf.readFully(bytes)
        }
        val shorts = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val out = FloatArray(count)
        for (i in 0 until count) out[i] = applyGain(shorts.get(i) / 32768f, gain)
        return out
    }

    fun readMs(startMs: Long, endMs: Long): FloatArray = read(startMs * SAMPLE_RATE / 1000L, endMs * SAMPLE_RATE / 1000L)

    /** The whole recording. Only for engines that cannot take windows; prefer [read]. */
    fun readAll(): FloatArray = read(0, sampleCount)

    override fun close() = Unit

    companion object {
        const val SAMPLE_RATE = 16_000
        /** 30 ms frames for level statistics. */
        const val FRAME_SAMPLES = 480

        /** Gain with a soft limit, so a raised quiet recording never clips into harsh distortion. */
        internal fun applyGain(sample: Float, gain: Float): Float {
            if (gain == 1f) return sample
            val x = sample * gain
            // Linear up to 0.8, then smoothly toward ±1.
            val ax = kotlin.math.abs(x)
            if (ax <= 0.8f) return x
            val limited = 0.8f + 0.2f * kotlin.math.tanh((ax - 0.8f) / 0.2f)
            return if (x < 0) -limited else limited
        }
    }
}

/** Loudness facts for one recording, from which [PreparedAudio] picks a gain. Pure, for tests. */
object LevelAnalysis {
    /** Speech at a comfortable level for speech models: about -20 dBFS RMS. */
    const val TARGET_SPEECH_RMS = 0.1f
    /** Never raise more than this: beyond it, noise is raised as much as speech. */
    const val MAX_GAIN = 8f
    /** Below this RMS the recording is treated as silence and left alone. */
    const val SILENCE_RMS = 0.0008f

    /**
     * The gain that brings the loudest part of the recording (its top 30% of frames, where speech
     * is) to [TARGET_SPEECH_RMS], limited so that the 99.9th-percentile sample stays below full
     * scale. Never lowers a recording: 1 is the minimum.
     */
    fun gainFor(frameRms: FloatArray, p999Amplitude: Float): Float {
        if (frameRms.isEmpty()) return 1f
        val sorted = frameRms.sortedArray()
        val top = sorted.copyOfRange((sorted.size * 0.7).toInt().coerceAtMost(sorted.size - 1), sorted.size)
        val speechRms = sqrt(top.fold(0.0) { acc, v -> acc + v.toDouble() * v }.div(top.size)).toFloat()
        if (speechRms < SILENCE_RMS) return 1f
        val wanted = TARGET_SPEECH_RMS / speechRms
        val headroom = if (p999Amplitude > 0f) 0.95f / p999Amplitude else MAX_GAIN
        return minOf(wanted, headroom, MAX_GAIN).coerceAtLeast(1f)
    }

    /**
     * Stretches of clear sound energy, in ms: frames at least 12 dB above the recording's noise
     * floor (its 10th-percentile frame), merged across gaps under [mergeGapMs], kept when at least
     * [minDurationMs] long. Used to catch speech the voice detector missed.
     */
    fun energeticRegions(frameRms: FloatArray, frameMs: Long = 30, minDurationMs: Long = 1_000, mergeGapMs: Long = 600): List<LongRange> {
        if (frameRms.isEmpty()) return emptyList()
        val sorted = frameRms.sortedArray()
        val floor = sorted[(sorted.size * 0.1).toInt().coerceAtMost(sorted.size - 1)].coerceAtLeast(SILENCE_RMS / 4)
        val threshold = maxOf(floor * 4f, SILENCE_RMS * 2)
        val raw = mutableListOf<LongRange>()
        var start = -1
        for (i in frameRms.indices) {
            val loud = frameRms[i] >= threshold
            if (loud && start < 0) start = i
            if (!loud && start >= 0) { raw += (start * frameMs) until (i * frameMs); start = -1 }
        }
        if (start >= 0) raw += (start * frameMs) until (frameRms.size * frameMs)
        val merged = mutableListOf<LongRange>()
        for (r in raw) {
            val last = merged.lastOrNull()
            if (last != null && r.first - (last.last + 1) <= mergeGapMs) merged[merged.lastIndex] = last.first..r.last
            else merged += r
        }
        return merged.filter { it.last + 1 - it.first >= minDurationMs }
    }
}

/**
 * Decodes recordings to [PcmAudio] once and keeps the result in the cache directory until
 * [evict]. Safe to call from every stage: the second caller gets the file the first one made.
 */
object PreparedAudio {

    /** Set by the app at start-up to its cache directory; the JVM temp directory until then. */
    @Volatile var cacheDir: File = File(System.getProperty("java.io.tmpdir") ?: "/tmp", "pcm16k")

    private val lock = Any()

    /** The decoded recording. Throws [java.io.IOException] when it cannot be decoded. */
    fun open(audioFile: File): PcmAudio = synchronized(lock) {
        val dir = cacheDir.also { it.mkdirs() }
        val key = keyFor(audioFile)
        val pcm = File(dir, "$key.pcm")
        val meta = File(dir, "$key.meta")
        val rms = File(dir, "$key.rms")
        readCached(audioFile, pcm, meta, rms)?.let { return it }
        pcm.delete(); meta.delete(); rms.delete()

        val writer = PcmWriter(pcm)
        try {
            if (WavReader.isPcm16Wav(audioFile)) WavReader.stream(audioFile, writer::accept)
            else CodecDecoder.stream(audioFile, writer::accept)
        } finally {
            writer.close()
        }
        val gain = LevelAnalysis.gainFor(writer.frameRms(), writer.percentileAmplitude(0.999))
        writeRms(rms, writer.frameRms())
        meta.writeText("${audioFile.length()},${audioFile.lastModified()},${writer.samplesWritten},$gain")
        PcmAudio(pcm, writer.samplesWritten, gain, writer.frameRms())
    }

    /** Deletes the decoded copy of [audioFile]. Called when processing of the recording ends. */
    fun evict(audioFile: File) = synchronized(lock) {
        val key = keyFor(audioFile)
        listOf("pcm", "meta", "rms").forEach { File(cacheDir, "$key.$it").delete() }
    }

    private fun readCached(source: File, pcm: File, meta: File, rms: File): PcmAudio? = runCatching {
        if (!pcm.exists() || !meta.exists() || !rms.exists()) return null
        val parts = meta.readText().split(',')
        if (parts.size != 4) return null
        if (parts[0].toLong() != source.length() || parts[1].toLong() != source.lastModified()) return null
        val samples = parts[2].toLong()
        if (pcm.length() != samples * 2) return null
        PcmAudio(pcm, samples, parts[3].toFloat(), readRms(rms))
    }.getOrNull()

    private fun keyFor(file: File): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(file.absolutePath.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }

    private fun writeRms(file: File, values: FloatArray) {
        val buf = ByteBuffer.allocate(values.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        values.forEach { buf.putFloat(it) }
        file.writeBytes(buf.array())
    }

    private fun readRms(file: File): FloatArray {
        val buf = ByteBuffer.wrap(file.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        return FloatArray(buf.remaining() / 4) { buf.getFloat() }
    }
}

/**
 * Receives decoded PCM in any channel layout and rate, and writes 16 kHz mono 16-bit to disk while
 * collecting level statistics. The resampler keeps its position between chunks, so chunk edges
 * leave no clicks or dropped samples.
 */
internal class PcmWriter(file: File) : Closeable {
    private val out = BufferedOutputStream(FileOutputStream(file), 1 shl 16)
    var samplesWritten = 0L
        private set

    private val histogram = IntArray(32_769)
    private val frames = FloatList()
    private var frameSumSq = 0.0
    private var frameCount = 0

    // Streaming linear resampler state.
    private var currentRate = -1
    private var position = 0.0
    private var previous = 0f
    private var hasPrevious = false

    /** One chunk of interleaved samples (in [-1, 1]) at [sampleRate] with [channels] channels. */
    fun accept(interleaved: FloatArray, channels: Int, sampleRate: Int) {
        if (interleaved.isEmpty() || channels <= 0 || sampleRate <= 0) return
        if (sampleRate != currentRate) {
            currentRate = sampleRate
            position = 0.0
        }
        val frameCountIn = interleaved.size / channels
        val step = sampleRate.toDouble() / PcmAudio.SAMPLE_RATE
        for (i in 0 until frameCountIn) {
            var sum = 0f
            for (c in 0 until channels) sum += interleaved[i * channels + c]
            val mono = sum / channels
            if (sampleRate == PcmAudio.SAMPLE_RATE) {
                emit(mono)
                continue
            }
            if (!hasPrevious) { previous = mono; hasPrevious = true; emit(mono); position += step; continue }
            // Emit every output sample whose source position falls between the previous input
            // sample (index -1 relative to this one) and this one.
            while (position <= 1.0) {
                emit(previous + (mono - previous) * position.toFloat())
                position += step
            }
            position -= 1.0
            previous = mono
        }
    }

    private fun emit(sample: Float) {
        val s = (sample.coerceIn(-1f, 1f) * 32767f).toInt()
        out.write(s and 0xff)
        out.write((s shr 8) and 0xff)
        samplesWritten++
        histogram[kotlin.math.abs(s).coerceAtMost(32_768)]++
        frameSumSq += sample.toDouble() * sample
        frameCount++
        if (frameCount == PcmAudio.FRAME_SAMPLES) {
            frames.add(sqrt(frameSumSq / frameCount).toFloat())
            frameSumSq = 0.0
            frameCount = 0
        }
    }

    fun frameRms(): FloatArray = frames.toArray()

    fun percentileAmplitude(p: Double): Float {
        if (samplesWritten == 0L) return 0f
        val target = (samplesWritten * p).toLong()
        var seen = 0L
        for (i in histogram.indices) {
            seen += histogram[i]
            if (seen >= target) return i / 32768f
        }
        return 1f
    }

    override fun close() {
        if (frameCount > 0) frames.add(sqrt(frameSumSq / frameCount).toFloat())
        frameCount = 0
        out.close()
    }
}

/** A growable float list without boxing. */
internal class FloatList {
    private var data = FloatArray(1024)
    var size = 0
        private set
    fun add(v: Float) {
        if (size == data.size) data = data.copyOf(size * 2)
        data[size++] = v
    }
    fun toArray(): FloatArray = data.copyOf(size)
}

/** Reads uncompressed 16-bit PCM WAV directly, without the platform codec. */
internal object WavReader {
    fun isPcm16Wav(file: File): Boolean = runCatching {
        file.inputStream().use { input ->
            val header = ByteArray(36)
            if (input.read(header) < 36) return false
            val b = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            String(header, 0, 4) == "RIFF" && String(header, 8, 4) == "WAVE" &&
                b.getShort(20).toInt() == 1 && b.getShort(34).toInt() == 16
        }
    }.getOrDefault(false)

    fun stream(file: File, sink: (FloatArray, Int, Int) -> Unit) {
        DataInputStream(file.inputStream().buffered(1 shl 16)).use { input ->
            val riff = ByteArray(12)
            input.readFully(riff)
            var channels = 1
            var rate = PcmAudio.SAMPLE_RATE
            while (true) {
                val chunkHeader = ByteArray(8)
                if (input.read(chunkHeader) < 8) return
                val hb = ByteBuffer.wrap(chunkHeader).order(ByteOrder.LITTLE_ENDIAN)
                val id = String(chunkHeader, 0, 4)
                val size = hb.getInt(4).toLong() and 0xffffffffL
                if (id == "fmt ") {
                    val fmt = ByteArray(size.toInt())
                    input.readFully(fmt)
                    val fb = ByteBuffer.wrap(fmt).order(ByteOrder.LITTLE_ENDIAN)
                    channels = fb.getShort(2).toInt().coerceAtLeast(1)
                    rate = fb.getInt(4)
                    if (size % 2 == 1L) input.skipBytes(1)
                } else if (id == "data") {
                    var remaining = if (size == 0L || size == 0xffffffffL) Long.MAX_VALUE else size
                    val buf = ByteArray(1 shl 16)
                    while (remaining > 0) {
                        val want = minOf(buf.size.toLong(), remaining).toInt() and 0x7ffffffe
                        if (want == 0) return
                        val n = input.read(buf, 0, want)
                        if (n <= 0) return
                        val usable = n and 0x7ffffffe
                        val bb = ByteBuffer.wrap(buf, 0, usable).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        val floats = FloatArray(usable / 2) { bb.get(it) / 32768f }
                        sink(floats, channels, rate)
                        remaining -= n
                    }
                    return
                } else {
                    var skip = size + (size % 2)
                    while (skip > 0) {
                        val s = input.skip(skip)
                        if (s <= 0) return
                        skip -= s
                    }
                }
            }
        }
    }
}

/**
 * Streams a compressed recording through the platform decoder. The channel count and rate are
 * taken from the decoder's own output format, which can differ from the file's track format (some
 * AAC decoders give stereo for a mono file, or a different rate). Reading them from the track, as
 * the old decoder did, played such files at the wrong speed into the speech models.
 */
internal object CodecDecoder {
    private const val TIMEOUT_US = 10_000L
    private const val STALL_LIMIT_NS = 30_000_000_000L

    fun stream(file: File, sink: (FloatArray, Int, Int) -> Unit) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(i)
                if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = i; format = candidate; break
                }
            }
            val trackFormat = format ?: throw java.io.IOException("No audio track found in ${file.name}")
            extractor.selectTrack(trackIndex)
            val mime = trackFormat.getString(MediaFormat.KEY_MIME)!!
            var channels = trackFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var rate = trackFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var floatPcm = false

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(trackFormat, null, null, 0)
                codec.start()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                var lastProgress = System.nanoTime()
                while (!outputDone) {
                    if (!inputDone) {
                        val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                        if (inIndex >= 0) {
                            lastProgress = System.nanoTime()
                            val buffer = codec.getInputBuffer(inIndex)!!
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                    if (outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f = codec.outputFormat
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        floatPcm = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                            f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                        lastProgress = System.nanoTime()
                    } else if (outIndex >= 0) {
                        lastProgress = System.nanoTime()
                        if (info.size > 0) {
                            val buf = codec.getOutputBuffer(outIndex)!!
                            buf.position(info.offset)
                            buf.limit(info.offset + info.size)
                            val ordered = buf.order(ByteOrder.nativeOrder())
                            val floats = if (floatPcm) {
                                val fb = ordered.asFloatBuffer()
                                FloatArray(fb.remaining()).also { fb.get(it) }
                            } else {
                                val sb = ordered.asShortBuffer()
                                FloatArray(sb.remaining()) { sb.get(it) / 32768f }
                            }
                            sink(floats, channels, rate)
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                    if (!outputDone && System.nanoTime() - lastProgress > STALL_LIMIT_NS) {
                        throw java.io.IOException("This recording could not be decoded: the audio codec stopped making progress")
                    }
                }
            } finally {
                runCatching { codec.stop() }
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }
}
