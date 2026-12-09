package com.craftflowtechnologies.meetingmind.ai.companion

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNote
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayOrigin
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWho
import kotlin.random.Random
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// Test-only sample notes: they never reach the app.
class CompanionPlayEngineTest {
    private val now = 1_800_000_000_000L
    private val who = PlayWho("Zuri", "Thandi", "Wednesday 9 December")
    private val notes = listOf(
        PlayNote("a", "Pricing review", "We agreed the pricing page should lead with the yearly plan. Mwila will rewrite the comparison table before Friday.", "Meeting", now - 1000),
        PlayNote("b", "On patience", "The speaker said patience is not waiting, it is how you behave while you wait.", "Sermon", now - 2000, faith = true)
    )

    private class FakeTransport(private val configured: Boolean, private val answer: () -> AiResult<String>) : GeminiTransport {
        val requests = mutableListOf<GeminiRequest>()
        override suspend fun execute(request: GeminiRequest): AiResult<String> { requests += request; return answer() }
        override fun isConfigured(): Boolean = configured
    }

    private fun engine(transport: GeminiTransport, preferLocal: Boolean = false, keep: Boolean = false, contract: String = "") = CompanionPlayEngine(
        transport = transport, preferLocal = preferLocal, keepOnDevice = { keep }, faithContract = { contract },
        whenLabel = { "yesterday" }, random = Random(2)
    )

    @Test
    fun aGroundedCloudAnswerIsShownAsCloud() = runTest {
        val t = FakeTransport(true) { AiResult.Success("""{"say":"You agreed to lead with the yearly plan. What if monthly sells better?","sources":[1]}""") }
        val r = engine(t).play(PlayKind.LATELY, notes, who, now = now)
        assertEquals(PlayOrigin.CLOUD, r.origin)
        assertEquals(1, t.requests.size)
        assertTrue("Zuri" in t.requests[0].systemInstruction)
    }

    @Test
    fun anAnswerThatQuotesWhatWasNeverWrittenIsReplacedByTheNotesThemselves() = runTest {
        val t = FakeTransport(true) { AiResult.Success("""{"say":"You wrote “we will triple the price next quarter”. Brave."}""") }
        val r = engine(t).play(PlayKind.LATELY, notes, who, now = now)
        assertEquals(PlayOrigin.NOTES, r.origin)
        assertFalse("triple" in r.text)
    }

    @Test
    fun withoutCloudAiItStillAnswersFromTheNotes() = runTest {
        val t = FakeTransport(false) { error("must not be called") }
        val r = engine(t).play(PlayKind.LATELY, notes, who, now = now)
        assertEquals(PlayOrigin.NOTES, r.origin)
        assertTrue(r.text.isNotBlank() && t.requests.isEmpty())
    }

    @Test
    fun nothingGoesToTheCloudWhenANoteMustStayOnThePhoneOrTheProfileIsOffline() = runTest {
        val t = FakeTransport(true) { AiResult.Success("""{"say":"Hello."}""") }
        assertEquals(PlayOrigin.NOTES, engine(t, keep = true).play(PlayKind.LATELY, notes, who, now = now).origin)
        assertEquals(PlayOrigin.NOTES, engine(t, preferLocal = true).play(PlayKind.LATELY, notes, who, now = now).origin)
        assertTrue(t.requests.isEmpty())
    }

    @Test
    fun aFailedCloudCallFallsBackInsteadOfFailing() = runTest {
        val t = FakeTransport(true) { throw IllegalStateException("offline") }
        assertEquals(PlayOrigin.NOTES, engine(t).play(PlayKind.CHALLENGE, notes, who, now = now).origin)
    }

    @Test
    fun withNoNotesNoModelIsAsked() = runTest {
        val t = FakeTransport(true) { AiResult.Success("""{"say":"I remember your trip to Lusaka."}""") }
        val r = engine(t).play(PlayKind.SURPRISE, emptyList(), who, now = now)
        assertTrue(t.requests.isEmpty())
        assertFalse("Lusaka" in r.text)
    }

    @Test
    fun aFaithNoteBringsTheFaithContract() = runTest {
        val t = FakeTransport(true) { AiResult.Success("""{"say":"Patience came up."}""") }
        engine(t, contract = "FAITH-CONTRACT").play(PlayKind.LATELY, notes, who, now = now)
        assertTrue(t.requests[0].systemInstruction.startsWith("FAITH-CONTRACT"))
    }
}
