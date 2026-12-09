package com.craftflowtechnologies.meetingmind.feature.companionplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayMood
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayOrigin
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayQuiz
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayReply
import com.craftflowtechnologies.meetingmind.core.companion.play.PlaySource
import com.craftflowtechnologies.meetingmind.ai.live.LiveSessionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The companion's stage (design/home-first-light), drawn from fixed state: no model, no voice, no database. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class CompanionStageScreenshotTest {
    @get:Rule val compose = createComposeRule()

    // Test-only sample content: it never reaches the app.
    private val source = PlaySource("a", "Pricing review", 1_800_000_000_000L)
    private val surprise = PlayReply(
        PlayKind.SURPRISE, "From “Pricing review”, on Monday: “Nobody wants a third tier until the second one sells.” Still true?",
        PlayOrigin.NOTES, listOf(source), mood = PlayMood.CURIOUS
    )
    private val quiz = PlayReply(
        PlayKind.QUIZ, "Who is rewriting the comparison table?", PlayOrigin.CLOUD, listOf(source),
        PlayQuiz(listOf("Mwila", "Thandi", "Nobody yet"), 0, "Mwila, before Friday."), PlayMood.CURIOUS
    )
    private val conversation = StageState(
        turns = listOf(
            StageTurn(1, false, "What shall we get into, Thandi?"),
            StageTurn(2, true, "Surprise me."),
            StageTurn(3, false, surprise.text, surprise),
            StageTurn(4, true, "Let's play a quick quiz."),
            StageTurn(5, false, quiz.text, quiz)
        ),
        noteCount = 12, mood = PlayMood.CURIOUS
    )
    private val empty = StageState(
        turns = listOf(StageTurn(1, false, "I'm Zuri. I haven't read anything of yours yet, so I've nothing clever to say. Record something or write a note, and I'll have questions.")),
        noteCount = 0
    )

    private class Calls {
        val plays = mutableListOf<PlayKind>(); val asked = mutableListOf<String>(); val answers = mutableListOf<Pair<Int, Int>>()
        val opened = mutableListOf<PlaySource>(); var closed = 0; var voice: Boolean? = null; var mic = 0; var record = 0; var ended = 0
        val actions = StageActions(
            onClose = { closed++ }, onPlay = { plays += it }, onAsk = { asked += it }, onQuizAnswer = { t, i -> answers += t to i },
            onVoice = { voice = it }, onOpenSource = { opened += it }, onMic = { mic++ }, onMute = {}, onEndLive = { ended++ }, onRecord = { record++ }
        )
    }

    @Composable
    private fun Stage(dark: Boolean, state: StageState, calls: Calls, form: CompanionForm = CompanionForm.ZURI, live: StageLive = StageLive(), speaking: Int? = null, spoken: Int = 0) {
        CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
            MeetMindTheme(darkTheme = dark) {
                CompanionStageContent(state, form, "Zuri", live, speaking, spoken, { 0.4f }, calls.actions)
            }
        }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("build/outputs/roborazzi/stage_$name.png")

    @Test fun conversation_light() { compose.setContent { Stage(false, conversation, Calls(), speaking = 5, spoken = 18) }; compose.onNodeWithTag("companion_stage").assertIsDisplayed(); shot("conversation_light") }
    @Test fun conversation_dark() { compose.setContent { Stage(true, conversation, Calls(), speaking = 5, spoken = 18) }; shot("conversation_dark") }
    @Test fun nothingToReadYet_light() { compose.setContent { Stage(false, empty, Calls()) }; compose.onNodeWithTag("stage_record").assertIsDisplayed(); shot("empty_light") }
    @Test fun nothingToReadYet_dark() { compose.setContent { Stage(true, empty, Calls(), form = CompanionForm.NAS) }; shot("empty_dark") }
    @Test fun thinking_dark() { compose.setContent { Stage(true, conversation.copy(turns = conversation.turns.take(4), busy = PlayKind.QUIZ), Calls()) }; shot("thinking_dark") }
    @Test fun liveVoice_light() { compose.setContent { Stage(false, conversation.copy(turns = conversation.turns.take(3)), Calls(), live = StageLive(LiveSessionState.LISTENING, heard = "what did we decide about pricing")) }; compose.onNodeWithTag("stage_live").assertIsDisplayed(); shot("live_light") }
    @Test fun answeredQuiz_light() { compose.setContent { Stage(false, conversation.copy(turns = conversation.turns.dropLast(1) + conversation.turns.last().copy(picked = 1) + StageTurn(6, false, "Not quite. It was “Mwila”. Mwila, before Friday.")), Calls()) }; shot("quiz_answered_light") }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [34])
    fun smallPhone_light() { compose.setContent { Stage(false, conversation, Calls()) }; compose.onNodeWithTag("stage_input").assertIsDisplayed(); shot("small_light") }

    @Test
    fun everyControlDoesWhatItSays() {
        val calls = Calls()
        compose.setContent { Stage(false, conversation, calls) }
        compose.onNodeWithTag("stage_rail").performScrollToNode(hasTestTag("stage_play_CHALLENGE"))
        compose.onNodeWithTag("stage_play_CHALLENGE").performClick()
        compose.onNodeWithTag("stage_quiz_2").performClick()
        compose.onNodeWithTag("stage_input").performTextInput("what did we decide about pricing?")
        compose.onNodeWithTag("stage_send").performClick()
        compose.onNodeWithTag("stage_voice").performClick()
        compose.onNodeWithTag("stage_close").performClick()
        assertEquals(listOf(PlayKind.CHALLENGE), calls.plays)
        assertEquals(listOf(5 to 2), calls.answers)
        assertEquals(listOf("what did we decide about pricing?"), calls.asked)
        assertEquals(false, calls.voice)
        assertEquals(1, calls.closed)
    }

    @Test
    fun whereTheWordsCameFromIsAlwaysSaid() {
        compose.setContent { Stage(false, conversation.copy(turns = conversation.turns.take(3)), Calls()) }
        compose.onNodeWithText(PlayOrigin.NOTES.label, substring = true).assertIsDisplayed()
        compose.onNodeWithText("Pricing review ·", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun withNothingToRead_thePlaysAreNotOffered() {
        val calls = Calls()
        compose.setContent { Stage(false, empty, calls) }
        compose.onNodeWithTag("stage_rail").assertDoesNotExist()
        compose.onNodeWithTag("stage_record").performClick()
        assertEquals(1, calls.record)
    }
}
