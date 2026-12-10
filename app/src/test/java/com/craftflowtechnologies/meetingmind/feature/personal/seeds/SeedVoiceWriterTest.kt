package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.transcript.CanonicalWord
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** "Write it out": cloud first when the person's notes use it, the phone otherwise, and never invented words. */
class SeedVoiceWriterTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun audio(): File = tmp.newFile("v.m4a").apply { writeBytes(ByteArray(64) { 1 }) }
    private fun words(vararg w: String) = w.mapIndexed { i, t -> CanonicalWord(id = "w$i", text = t, startMs = i * 300L, endMs = i * 300L + 250) }
    private val off = SeedSpeechEngine { _, _ -> null }

    @Test fun the_cloud_writes_it_out_when_allowed() = runBlocking {
        var phoneAsked = false
        val w = SeedVoiceWriter(
            cloud = { _, _ -> AiResult.Success(words("learn", "to", "make", "kenkey", ".")) },
            phone = { _, _ -> phoneAsked = true; AiResult.Success(words("no")) }
        )
        assertEquals(SeedWriteOutcome.Written("Learn to make kenkey.", cloud = true), w.write(audio(), 2_000))
        assertEquals(false, phoneAsked)
    }

    @Test fun the_phone_tries_when_the_cloud_fails() = runBlocking {
        val w = SeedVoiceWriter(cloud = { _, _ -> AiResult.Failed("down") }, phone = { _, _ -> AiResult.Success(words("call", "grandma")) })
        assertEquals(SeedWriteOutcome.Written("Call grandma", cloud = false), w.write(audio(), 2_000))
    }

    @Test fun nothing_set_up_says_so() = runBlocking {
        val w = SeedVoiceWriter(cloud = off, phone = { _, _ -> AiResult.ModelUnavailable("parakeet", "not downloaded") })
        assertEquals(SeedWriteOutcome.NoModel, w.write(audio(), 2_000))
    }

    @Test fun nothing_heard_is_a_failure_not_empty_words() = runBlocking {
        val w = SeedVoiceWriter(cloud = off, phone = { _, _ -> AiResult.Success(emptyList()) })
        assertEquals(SeedWriteOutcome.Failed, w.write(audio(), 2_000))
    }

    @Test fun a_missing_file_fails_without_asking_anyone() = runBlocking {
        var asked = false
        val w = SeedVoiceWriter(cloud = { _, _ -> asked = true; null }, phone = { _, _ -> asked = true; null })
        assertEquals(SeedWriteOutcome.Failed, w.write(File(tmp.root, "gone.m4a"), 1_000))
        assertEquals(false, asked)
    }

    @Test fun the_words_name_a_seed_said_out_loud() {
        assertEquals("Open a small bakery on our street", SeedKeys.nameFrom("open a small bakery on our street. Mum could help."))
        assertEquals("Maybe we could take the kids to…", SeedKeys.nameFrom("maybe we could take the kids to the coast in April"))
        assertNull(SeedKeys.nameFrom("  "))
    }

    @Test fun written_words_round_trip_through_metadata() {
        val d = SeedDetails(voice = "/v.m4a", voiceMs = 3_000, voiceText = "Learn kenkey", waters = listOf(SeedWater(5, path = "/w.m4a", kind = SeedWater.VOICE, durationMs = 900, said = "It worked")))
        val back = SeedKeys.read(SeedKeys.write(d))
        assertEquals("Learn kenkey", back.voiceText)
        assertEquals("It worked", back.waters.single().said)
    }
}
