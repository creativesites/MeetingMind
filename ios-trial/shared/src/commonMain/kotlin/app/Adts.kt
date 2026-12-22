package trial.app

import java.io.File
import kotlinx.io.Source
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/** What an `.aac` recording really holds, read from its frames rather than from what the recorder said. */
data class AdtsInfo(val start: Long, val end: Long, val frames: Long, val sampleRate: Int, val hasBrokenTail: Boolean) {
    val durationMs: Long get() = if (sampleRate > 0) frames * SAMPLES_PER_FRAME * 1000 / sampleRate else 0
}

private const val SAMPLES_PER_FRAME = 1024L
private const val HEADER = 7
private val SAMPLE_RATES = intArrayOf(96_000, 88_200, 64_000, 48_000, 44_100, 32_000, 24_000, 22_050, 16_000, 12_000, 11_025, 8_000, 7_350)

/**
 * Reads and cuts raw AAC (ADTS) recordings. Every frame carries its own header, so a recording cut off
 * by a crash or a flat battery still plays up to its last whole frame, and a long one can be split
 * without decoding it. The rules match the Android app's AdtsAudioInspector.
 */
object Adts {
    fun inspect(file: File): AdtsInfo {
        var frames = 0L
        var rate = 0
        var start = 0L
        var end = 0L
        walk(file) { offset, header ->
            if (frames == 0L) { start = offset; rate = header.sampleRate }
            frames++
            end = offset + header.length
            true
        }
        return AdtsInfo(start, end, frames, rate, hasBrokenTail = end < file.length())
    }

    /** Copies the frames that play between [startMs] and [endMs] to [target]. Returns false if there are none. */
    fun cut(file: File, startMs: Long, endMs: Long, target: File): Boolean {
        var index = 0L
        var from = -1L
        var to = -1L
        walk(file) { offset, header ->
            val at = index++ * SAMPLES_PER_FRAME * 1000 / header.sampleRate
            if (at >= endMs) return@walk false
            if (at >= startMs) {
                if (from < 0) from = offset
                to = offset + header.length
            }
            true
        }
        if (from < 0) return false
        copy(file, from, to, target)
        return true
    }

    /** Drops a half-written last frame, so players and the transcription service see a clean file. */
    fun repair(file: File): AdtsInfo {
        val info = inspect(file)
        if (info.frames == 0L || (info.start == 0L && !info.hasBrokenTail)) return info
        val clean = File(file.path + ".clean")
        copy(file, info.start, info.end, clean)
        SystemFileSystem.atomicMove(Path(clean.path), Path(file.path))
        return inspect(file)
    }

    private class Header(val sampleRate: Int, val length: Int)

    /** Calls [onFrame] for each whole frame in order, until it returns false or the frames stop. */
    private inline fun walk(file: File, onFrame: (offset: Long, header: Header) -> Boolean) {
        val size = file.length()
        if (!file.exists() || size < HEADER) return
        SystemFileSystem.source(Path(file.path)).buffered().use { source ->
            var offset = firstFrame(source, size) ?: return
            source.skip(offset)
            while (offset + HEADER <= size) {
                val header = parse(source.peekBytes(HEADER), 0) ?: return
                if (offset + header.length > size) return
                if (!onFrame(offset, header)) return
                source.skip(header.length.toLong())
                offset += header.length
            }
        }
    }

    /** A frame only counts as the first when another follows it, or it ends the file: 0xFFF alone can be chance. */
    private fun firstFrame(source: Source, size: Long): Long? {
        val probe = source.peekBytes(minOf(size, 16_384L).toInt())
        for (i in 0..probe.size - HEADER) {
            val header = parse(probe, i) ?: continue
            val next = i + header.length
            if (next.toLong() == size || (next + HEADER <= probe.size && parse(probe, next) != null)) return i.toLong()
        }
        return null
    }

    private fun Source.peekBytes(count: Int): ByteArray {
        val bytes = ByteArray(count)
        peek().use { peeked ->
            var read = 0
            while (read < count) {
                val n = peeked.readAtMostTo(bytes, read, count)
                if (n < 0) return bytes.copyOf(read)
                read += n
            }
        }
        return bytes
    }

    private fun parse(data: ByteArray, at: Int): Header? {
        if (at + HEADER > data.size) return null
        fun byte(i: Int) = data[at + i].toInt() and 0xFF
        if (byte(0) != 0xFF || (byte(1) and 0xF6) != 0xF0) return null
        val rate = SAMPLE_RATES.getOrNull((byte(2) ushr 2) and 0x0F) ?: return null
        val length = ((byte(3) and 0x03) shl 11) or (byte(4) shl 3) or ((byte(5) ushr 5) and 0x07)
        val headerLength = if (byte(1) and 0x01 == 1) 7 else 9
        return if (length < headerLength) null else Header(rate, length)
    }

    private fun copy(file: File, from: Long, to: Long, target: File) {
        SystemFileSystem.source(Path(file.path)).buffered().use { source ->
            source.skip(from)
            SystemFileSystem.sink(Path(target.path)).buffered().use { it.write(source, to - from) }
        }
    }
}
