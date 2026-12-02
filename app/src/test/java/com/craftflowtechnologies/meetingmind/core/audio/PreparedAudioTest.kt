package com.craftflowtechnologies.meetingmind.core.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PreparedAudioTest {

    @get:Rule val tmp = TemporaryFolder()

    private fun wav(file: File, samples: ShortArray, rate: Int, channels: Int) {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort(it) }
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray()); putInt(36 + samples.size * 2); put("WAVE".toByteArray())
            put("fmt ".toByteArray()); putInt(16); putShort(1); putShort(channels.toShort())
            putInt(rate); putInt(rate * channels * 2); putShort((channels * 2).toShort()); putShort(16)
            put("data".toByteArray()); putInt(samples.size * 2)
        }
        file.writeBytes(header.array() + data.array())
    }

    private fun tone(seconds: Double, rate: Int, amplitude: Double, channels: Int = 1): ShortArray {
        val frames = (seconds * rate).toInt()
        return ShortArray(frames * channels) { i ->
            val t = (i / channels).toDouble() / rate
            (sin(2 * PI * 440 * t) * amplitude * 32767).toInt().toShort()
        }
    }

    @Test
    fun `a 48 kHz stereo wav becomes 16 kHz mono of the same length`() {
        PreparedAudio.cacheDir = tmp.newFolder("cache")
        val f = tmp.newFile("a.wav")
        wav(f, tone(2.0, 48_000, 0.3, channels = 2), 48_000, 2)
        val pcm = PreparedAudio.open(f)
        assertTrue("got ${pcm.sampleCount}", abs(pcm.sampleCount - 32_000) <= 2)
        assertEquals(2_000, pcm.durationMs)
    }

    @Test
    fun `a quiet recording is raised toward speech level and a normal one is left alone`() {
        PreparedAudio.cacheDir = tmp.newFolder("cache2")
        val quiet = tmp.newFile("quiet.wav").also { wav(it, tone(2.0, 16_000, 0.01), 16_000, 1) }
        val normal = tmp.newFile("normal.wav").also { wav(it, tone(2.0, 16_000, 0.3), 16_000, 1) }
        val q = PreparedAudio.open(quiet)
        val n = PreparedAudio.open(normal)
        assertTrue("quiet gain ${q.gain}", q.gain > 5f)
        assertEquals(1f, n.gain)
        val raised = q.read(0, 16_000).maxOf { abs(it) }
        assertTrue("raised peak $raised", raised > 0.05f && raised < 1f)
    }

    @Test
    fun `windows read back the right samples and the cache is reused`() {
        PreparedAudio.cacheDir = tmp.newFolder("cache3")
        val f = tmp.newFile("ramp.wav")
        wav(f, ShortArray(16_000) { (it - 8_000).toShort() }, 16_000, 1)
        val first = PreparedAudio.open(f)
        val window = first.read(100, 104)
        assertEquals(4, window.size)
        assertEquals((100 - 8_000) / 32768f, window[0] / first.gain, 1e-4f)
        val again = PreparedAudio.open(f)
        assertEquals(first.file, again.file)
        PreparedAudio.evict(f)
        assertTrue(!first.file.exists())
    }

    @Test
    fun `gain never lowers and is limited by headroom`() {
        assertEquals(1f, LevelAnalysis.gainFor(FloatArray(100) { 0.3f }, 0.9f))
        assertEquals(1f, LevelAnalysis.gainFor(FloatArray(100) { 0f }, 0f))
        // Speech at 0.02 RMS wants 5x, but a 0.5 peak allows only 1.9x.
        assertEquals(1.9f, LevelAnalysis.gainFor(FloatArray(100) { 0.02f }, 0.5f), 0.01f)
    }

    @Test
    fun `energetic regions find a loud stretch over a noise floor`() {
        val frames = FloatArray(200) { if (it in 50..99) 0.1f else 0.002f }
        val regions = LevelAnalysis.energeticRegions(frames)
        assertEquals(1, regions.size)
        assertEquals(1_500L, regions[0].first)
        assertEquals(3_000L, regions[0].last + 1)
    }
}
