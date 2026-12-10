package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.craftflowtechnologies.meetingmind.feature.personal.StillFrame
import com.craftflowtechnologies.meetingmind.feature.personal.journal.VoiceRecUi
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/** Plant a seed and the seed card, in both themes, with the taps that matter. Record with -Proborazzi.test.record=true. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class SeedScreensScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, dark: Boolean) =
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/seed_${name}_${if (dark) "dark" else "light"}.png")

    private fun at(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d).atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val seed = SeedUi(
        id = "s1", title = "Learn to make kenkey like Grandma",
        details = "Ask Auntie Efua for the real recipe before Christmas. Two days of fermenting, so start on a Friday. Film her hands while she wraps them.",
        plantedAt = at(2026, 12, 2),
        d = SeedDetails(
            kind = SeedKind.TRY, tags = listOf("family", "food"), checkOn = LocalDate.of(2026, 12, 16),
            voice = "/seed.m4a", voiceMs = 21_000,
            voiceText = "Grandma's kenkey, the proper way. Corn dough, two days, wrapped in the dried leaves.",
            waters = listOf(
                SeedWater(at(2026, 12, 3), path = "/nowhere.m4a", kind = SeedWater.VOICE, durationMs = 48_000, text = "The market lady says use older maize, not fresh."),
                SeedWater(at(2026, 12, 5), text = "Auntie said yes! Sunday the 20th. She laughed at me for writing it down.")
            )
        )
    )

    private fun plant(dark: Boolean) {
        var planted: SeedForm? = null
        rule.setContent {
            StillFrame(dark) {
                PlantSeedScreen(
                    knownTags = listOf("family", "food", "travel"), photo = null, voice = VoiceRecUi(), voiceKept = 48_000, dark = dark,
                    onBack = {}, onPhoto = {}, onClearPhoto = {}, onVoice = {}, onStopVoice = {}, onClearVoice = {}, onPlant = { planted = it }
                )
            }
        }
        rule.onNodeWithTag("seed_name").performTextInput("Learn to make kenkey")
        rule.onNodeWithTag("seed_kind_try").performScrollTo().performClick()
        rule.onNodeWithTag("seed_suggest_family").performScrollTo().performClick()
        shot("plant", dark)
        rule.onNodeWithTag("seed_plant_it").performClick()
        assertEquals("Learn to make kenkey", planted?.name)
        assertEquals(SeedKind.TRY, planted?.kind)
        assertEquals(listOf("family"), planted?.tags)
        assertEquals(SeedCheck.TWO_WEEKS, planted?.check)
    }

    @Test fun plant_light() = plant(false)
    @Test fun plant_dark() = plant(true)

    private fun card(dark: Boolean) {
        val did = mutableListOf<String>()
        rule.setContent {
            StillFrame(dark) {
                SeedCardScreen(
                    seed = seed, dark = dark, voice = VoiceRecUi(), playing = null, onBack = {},
                    onWater = { did += "water:$it" }, onWaterPhoto = {}, onWaterVoice = {}, onStopVoice = {}, onPlay = {},
                    onGrow = { did += "grow" }, onTask = { did += "task" }, onLetGo = { did += "go" }, onOpenNote = {}
                )
            }
        }
        shot("card", dark)
        rule.onNodeWithTag("seed_water_field").performScrollTo().performTextInput("Bought the maize.")
        rule.onNodeWithTag("seed_water_save").performScrollTo().performClick()
        rule.onNodeWithTag("seed_grow").performScrollTo().performClick()
        rule.onNodeWithTag("seed_let_go").performScrollTo().performClick()
        rule.onNodeWithTag("seed_let_go_yes").performScrollTo().performClick()
        assertEquals(listOf("water:Bought the maize.", "grow", "go"), did)
    }

    @Test fun `a voice water offers Write it out, and the written words can be edited`() {
        val asked = mutableListOf<String>()
        rule.setContent {
            StillFrame(false) {
                SeedCardScreen(
                    seed = seed, dark = false, voice = VoiceRecUi(), playing = null, onBack = {},
                    onWater = {}, onWaterPhoto = {}, onWaterVoice = {}, onStopVoice = {}, onPlay = {},
                    onGrow = {}, onTask = {}, onLetGo = {}, onOpenNote = {},
                    onWriteOut = { path, _ -> asked += "write:$path" }, onEditWords = { path, text -> asked += "edit:$path:$text" }
                )
            }
        }
        rule.onNodeWithTag("seed_water_${seed.d.waters.first().at}_write_out").performScrollTo().performClick()
        rule.onNodeWithTag("seed_voice_words_edit").performScrollTo().performClick()
        rule.onNodeWithTag("seed_voice_words_field").performTextInput("Mum's ")
        rule.onNodeWithTag("seed_voice_words_save").performScrollTo().performClick()
        assertEquals("write:/nowhere.m4a", asked[0])
        assertEquals(true, asked[1].startsWith("edit:/seed.m4a:") && asked[1].contains("Mum's") && asked[1].contains("kenkey"))
    }

    @Test fun `a seed can be planted by voice alone`() {
        var planted: SeedForm? = null
        rule.setContent {
            StillFrame(false) {
                PlantSeedScreen(
                    knownTags = emptyList(), photo = null, voice = VoiceRecUi(), voiceKept = 9_000, dark = false,
                    onBack = {}, onPhoto = {}, onClearPhoto = {}, onVoice = {}, onStopVoice = {}, onClearVoice = {}, onPlant = { planted = it }
                )
            }
        }
        rule.onNodeWithTag("seed_auto_write").performScrollTo().assertExists()
        rule.onNodeWithTag("seed_plant_it").performClick()
        assertEquals(SeedKeys.SPOKEN_TITLE, planted?.name)
    }

    @Test fun card_light() = card(false)
    @Test fun card_dark() = card(true)
}
