package com.craftflowtechnologies.meetingmind.ai.voiceprint

import com.craftflowtechnologies.meetingmind.core.audio.DecodedAudio
import java.io.File
import java.nio.file.Files
import kotlin.math.abs
import kotlin.math.sqrt
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoicePrintsTest {

    private fun assertClose(expected: Float, actual: Float) = assertTrue("expected $expected but was $actual", abs(expected - actual) < 1e-5f)

    @Test
    fun cosineOfIdenticalVectorsIsOne() {
        assertClose(1f, VoiceMath.cosine(floatArrayOf(1f, 2f, 3f), floatArrayOf(1f, 2f, 3f)))
    }

    @Test
    fun cosineOfOrthogonalVectorsIsZero() {
        assertClose(0f, VoiceMath.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 5f)))
    }

    @Test
    fun cosineIgnoresScale() {
        assertClose(1f, VoiceMath.cosine(floatArrayOf(1f, 1f), floatArrayOf(10f, 10f)))
    }

    @Test
    fun cosineIsZeroForMismatchedOrEmptyOrZeroVectors() {
        assertClose(0f, VoiceMath.cosine(floatArrayOf(1f, 2f), floatArrayOf(1f)))
        assertClose(0f, VoiceMath.cosine(floatArrayOf(), floatArrayOf()))
        assertClose(0f, VoiceMath.cosine(floatArrayOf(0f, 0f), floatArrayOf(1f, 1f)))
    }

    @Test
    fun unitVectorHasLengthOne() {
        val u = VoiceMath.unit(floatArrayOf(3f, 4f))
        assertClose(0.6f, u[0])
        assertClose(0.8f, u[1])
    }

    @Test
    fun runningMeanOfSamplesIsTheirAverage() {
        var mean = floatArrayOf(1f, 0f)
        mean = VoiceMath.runningMean(mean, 1, floatArrayOf(0f, 1f))
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), mean, 1e-6f)
        mean = VoiceMath.runningMean(mean, 2, floatArrayOf(0f, 1f))
        assertArrayEquals(floatArrayOf(1f / 3f, 2f / 3f), mean, 1e-6f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun runningMeanRejectsDifferentSizes() {
        VoiceMath.runningMean(floatArrayOf(1f), 1, floatArrayOf(1f, 2f))
    }

    @Test
    fun voicePrintFoldsClipsAsUnitVectors() {
        val first = VoicePrint("ama", "Amara", floatArrayOf(1f, 0f), 1)
        val second = first.withClip("amara", floatArrayOf(0f, 7f))
        assertEquals(2, second.count)
        assertEquals("amara", second.name)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), second.embedding, 1e-6f)
    }

    @Test
    fun bestMatchReturnsClosestPersonAboveThreshold() {
        val prints = listOf(
            VoicePrint("a", "Ada", floatArrayOf(1f, 0f, 0f), 1),
            VoicePrint("b", "Ben", floatArrayOf(0f, 1f, 0f), 1)
        )
        val match = VoiceMath.bestMatch(floatArrayOf(0.9f, 0.1f, 0f), prints)
        assertEquals("Ada", match?.print?.name)
        assertTrue(match!!.score >= VOICE_MATCH_THRESHOLD)
    }

    @Test
    fun bestMatchIsNullBelowThreshold() {
        val prints = listOf(VoicePrint("a", "Ada", floatArrayOf(1f, 0f), 1))
        // cosine of (1,3) with (1,0) is about 0.316: below 0.6.
        assertNull(VoiceMath.bestMatch(floatArrayOf(1f, 3f), prints))
    }

    @Test
    fun thresholdIsInclusive() {
        val prints = listOf(VoicePrint("a", "Ada", floatArrayOf(1f, 0f), 1))
        // A query whose cosine is exactly the threshold (1.0) still matches.
        assertEquals("Ada", VoiceMath.bestMatch(floatArrayOf(1f, 0f), prints, threshold = 1f)?.print?.name)
    }

    @Test
    fun bestMatchSkipsPrintsOfAnotherSize() {
        val prints = listOf(VoicePrint("a", "Ada", floatArrayOf(1f, 0f, 0f), 1))
        assertNull(VoiceMath.bestMatch(floatArrayOf(1f, 0f), prints))
    }

    @Test
    fun clipForTakesSpansInTimeOrderAndCapsTheTotal() {
        val sr = 1000
        val samples = FloatArray(10_000) { it.toFloat() }
        // Spans given out of order; the clip follows time order.
        val clip = VoiceMath.clipFor(listOf(5000L to 6000L, 1000L to 2000L), samples, sr)
        assertEquals(2000, clip.size)
        assertEquals(1000f, clip[0])
        assertEquals(5000f, clip[1000])

        // Cap at 1.5 s of a 1 s-per-span recording: the second span is cut short.
        val capped = VoiceMath.clipFor(listOf(0L to 1000L, 2000L to 3000L), samples, sr, maxMs = 1500)
        assertEquals(1500, capped.size)
        assertEquals(2000f, capped[1000])
    }

    @Test
    fun clipForClampsSpansToTheRecordingAndSkipsEmptyOnes() {
        val samples = FloatArray(1000)
        assertEquals(0, VoiceMath.clipFor(listOf(5000L to 9000L), samples, 1000).size)
        assertEquals(0, VoiceMath.clipFor(listOf(300L to 300L), samples, 1000).size)
        assertEquals(700, VoiceMath.clipFor(listOf(300L to 9000L), samples, 1000).size)
    }

    @Test
    fun personKeyIgnoresCaseAndSpacing() {
        assertEquals(VoiceMath.personKey("Amara"), VoiceMath.personKey("  amara "))
    }

    @Test
    fun codecRoundTripsPrints() {
        val prints = listOf(
            VoicePrint("amara", "Amara", floatArrayOf(0.25f, -0.5f, 0.125f), 3),
            VoicePrint("ben", "Ben", floatArrayOf(1f, 0f, 0f), 1)
        )
        assertEquals(prints, VoicePrintCodec.decode(VoicePrintCodec.encode(prints)))
    }

    @Test
    fun codecReadsNothingFromBadOrUnknownInput() {
        assertTrue(VoicePrintCodec.decode(null).isEmpty())
        assertTrue(VoicePrintCodec.decode("").isEmpty())
        assertTrue(VoicePrintCodec.decode("not json").isEmpty())
        assertTrue(VoicePrintCodec.decode("""{"v":99,"prints":[]}""").isEmpty())
    }

    private fun tempFile(): File = Files.createTempDirectory("voiceprints").toFile().resolve("voice_prints.json")

    @Test
    fun storeKeepsARunningMeanPerPerson() {
        val store = FileVoicePrintStore(tempFile())
        store.addSample("amara", "Amara", floatArrayOf(1f, 0f))
        store.addSample("amara", "Amara K", floatArrayOf(0f, 1f))
        store.addSample("ben", "Ben", floatArrayOf(1f, 0f))

        val all = store.all().associateBy { it.personKey }
        assertEquals(2, all.size)
        assertEquals(2, all.getValue("amara").count)
        assertEquals("Amara K", all.getValue("amara").name)
        assertArrayEquals(floatArrayOf(0.5f, 0.5f), all.getValue("amara").embedding, 1e-6f)
    }

    @Test
    fun storeIgnoresSamplesOfAnotherSizeForAnExistingPerson() {
        val store = FileVoicePrintStore(tempFile())
        store.addSample("amara", "Amara", floatArrayOf(1f, 0f))
        store.addSample("amara", "Amara", floatArrayOf(1f, 0f, 0f))
        assertEquals(1, store.all().single().count)
    }

    @Test
    fun storeClearDeletesEverything() {
        val file = tempFile()
        val store = FileVoicePrintStore(file)
        store.addSample("amara", "Amara", floatArrayOf(1f, 0f))
        assertTrue(file.exists())
        store.clear()
        assertFalse(file.exists())
        assertTrue(store.all().isEmpty())
    }

    /** Embeds a clip as a fixed vector chosen by its first sample, so tests control the match. */
    private class FakeEmbedder(private val vectorFor: (FloatArray) -> FloatArray?) : VoiceEmbedder {
        override suspend fun embed(samples: FloatArray, sampleRate: Int): FloatArray? = vectorFor(samples)
    }

    /** Ten seconds of audio where each second holds a constant value equal to its index. */
    private fun audio(): DecodedAudio = DecodedAudio(FloatArray(10 * 16_000) { (it / 16_000).toFloat() }, 16_000)

    @Test
    fun enrolFilesTheSpeakersClipUnderTheTypedName() = runBlocking {
        val store = FileVoicePrintStore(tempFile())
        val engine = VoiceRecognitionEngine(store, FakeEmbedder { floatArrayOf(it.first(), 1f) }, decode = { audio() })
        val ok = engine.enrol(File("unused.wav"), listOf(3_000L to 4_000L), "  Amara ")
        assertTrue(ok)
        val print = store.all().single()
        assertEquals("amara", print.personKey)
        assertEquals("Amara", print.name)
    }

    @Test
    fun enrolReturnsFalseWhenNothingCanBeEmbedded() = runBlocking {
        val store = FileVoicePrintStore(tempFile())
        val engine = VoiceRecognitionEngine(store, FakeEmbedder { null }, decode = { audio() })
        assertFalse(engine.enrol(File("unused.wav"), listOf(0L to 1_000L), "Amara"))
        assertTrue(store.all().isEmpty())
        assertFalse(engine.enrol(File("unused.wav"), emptyList(), "Amara"))
    }

    @Test
    fun suggestMatchesUnnamedSpeakersToStoredNames() = runBlocking {
        val store = FileVoicePrintStore(tempFile())
        store.addSample("amara", "Amara", floatArrayOf(1f, 0f))
        // Speaker s1 sounds like Amara; speaker s2 matches nobody.
        val embedder = FakeEmbedder { clip -> if (clip.first() < 1f) floatArrayOf(1f, 0.05f) else floatArrayOf(0f, 1f) }
        val engine = VoiceRecognitionEngine(store, embedder, decode = { audio() })
        val hints = engine.suggest(
            File("unused.wav"),
            mapOf("s1" to listOf(0L to 1_000L), "s2" to listOf(2_000L to 3_000L))
        )
        assertEquals(mapOf("s1" to "Amara"), hints)
    }

    @Test
    fun suggestDoesNotDecodeWhenNoPrintsAreStored() = runBlocking {
        var decoded = false
        val engine = VoiceRecognitionEngine(FileVoicePrintStore(tempFile()), FakeEmbedder { floatArrayOf(1f) }, decode = { decoded = true; audio() })
        assertEquals(emptyMap<String, String>(), engine.suggest(File("unused.wav"), mapOf("s1" to listOf(0L to 1_000L))))
        assertFalse(decoded)
    }

    @Test
    fun embeddingsAreComparableWhenTheyAreNormalised() {
        val a = VoiceMath.unit(floatArrayOf(2f, 2f, 0f))
        val b = VoiceMath.unit(floatArrayOf(1f, 1f, 0.1f))
        assertTrue(VoiceMath.cosine(a, b) > 0.99f)
        assertClose(1f, sqrt(a.sumOf { (it * it).toDouble() }).toFloat())
    }
}
