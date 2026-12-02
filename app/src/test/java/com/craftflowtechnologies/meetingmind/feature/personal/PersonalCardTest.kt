package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPhase
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Personal card that every home shows: the question, practices to tick, idea, journal and jar. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class PersonalCardTest {
    @get:Rule val rule = createComposeRule()

    private val plants = listOf(
        GardenPlantUi("a", "Protect the first hour", PlantLook(leaves = 3), false, false, false, emptyList(), "2 days this week", "Weekdays", null, null, "", false),
        GardenPlantUi("b", "Ten minutes of reading", PlantLook(leaves = 4, bud = true), true, false, false, emptyList(), "3 days this week", "3 times a week", null, null, "", false),
        GardenPlantUi("c", "Evening walk", PlantLook(leaves = 2), false, false, false, emptyList(), "1 day this week", "Every day", null, null, "", false)
    )
    private fun state(phase: GardenPhase, withPlants: Boolean = true) = PersonalUiState(
        phase = phase, whenLine = "Wednesday afternoon", question = "What would make today feel well spent?", lights = 3,
        ideas = if (withPlants) 4 else 0, plants = if (withPlants) plants else emptyList(), loaded = true
    )

    private val taps = mutableListOf<String>()
    private val actions = PersonalCardActions(
        onOpenGarden = { taps += "garden" }, onAnswer = { taps += "answer" }, onTend = { id, d -> taps += "tend:$id:$d" },
        onIdea = { taps += "idea" }, onJournal = { taps += "journal" }, onSeedJar = { taps += "jar" }
    )

    @Test fun `every part of the card goes where it says`() {
        rule.setContent { MMPreviewFrame(false) { PersonalCard(state(GardenPhase.DAY), actions) } }
        listOf("personal_card_garden", "personal_card_question", "personal_card_tend_a", "personal_card_tend_b", "personal_card_idea", "personal_card_journal", "personal_card_jar")
            .forEach { rule.onNodeWithTag(it).performClick() }
        // Two practices at most, so the card stays a card.
        rule.onNodeWithTag("personal_card_tend_c").assertDoesNotExist()
        assertEquals(listOf("garden", "answer", "tend:a:true", "tend:b:false", "idea", "journal", "jar"), taps)
    }

    @Test fun `with nothing growing it invites a first practice`() {
        rule.setContent { MMPreviewFrame(false) { PersonalCard(state(GardenPhase.DAY, withPlants = false), actions) } }
        rule.onNodeWithTag("personal_card_plant").performClick()
        assertEquals(listOf("garden"), taps)
    }

    private fun shoot(name: String, dark: Boolean, phase: GardenPhase, withPlants: Boolean = true) {
        rule.setContent { MMPreviewFrame(dark) { Box(Modifier.padding(16.dp)) { PersonalCard(state(phase, withPlants), actions) } } }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/personal/card_${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun card_day_light() = shoot("day", false, GardenPhase.DAY)
    @Test fun card_dusk_dark() = shoot("dusk", true, GardenPhase.DUSK)
    @Test fun card_empty_light() = shoot("empty", false, GardenPhase.DAWN, withPlants = false)
}
