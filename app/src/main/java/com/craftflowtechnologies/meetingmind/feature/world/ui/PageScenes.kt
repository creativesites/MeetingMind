package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.personal.GrowthEnrollment
import com.craftflowtechnologies.meetingmind.feature.personal.GardenPlantUi
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalEntry
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalMood
import com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedUi
import com.craftflowtechnologies.meetingmind.feature.world.kit.FoundMotif
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.scene.CapsuleVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.JourneyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.JourneyVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.PracticeVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.WriteVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.ParagraphVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.SeedVignette
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.journal.PageScene
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import java.time.LocalDate

/*
 * The small scenes that stand on full pages. They decorate the page: all of the words are still
 * the page's own, and without the world the page is exactly as before.
 */

@Composable
private fun InPage(scene: WorldScene, height: Dp, tag: String, handle: WorldHandle? = null) {
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(20.dp)).background(MM.colors.surface).testTag(tag)) {
        WorldView(scene, Modifier.fillMaxWidth().height(height), gestures = WorldGestures.IN_PAGE, handle = handle)
    }
}

/** What a journal page speaks of, standing at its top. Show only past the page's own lock and seal. */
@Composable
fun PageWorld(entry: JournalEntry) {
    if (!worldAvailable() || entry.isSealed(LocalDate.now()) || entry.text.isBlank()) return
    val scene = remember(entry.id, entry.text, entry.shownMood) { PageVignette(pageItem(entry, LocalDate.now())) }
    InPage(scene, 220.dp, "page_world")
}

/** The paragraphs of a page that get a scene of their own, by index. */
@Composable
fun rememberParagraphScenes(paragraphs: List<String>): Map<Int, List<FoundMotif>> {
    val on = worldAvailable()
    return remember(paragraphs, on) { if (on) ParagraphVignette.choose(paragraphs) else emptyMap() }
}

@Composable
fun ParagraphWorld(entry: JournalEntry, index: Int, found: List<FoundMotif>) {
    val scene = remember(entry.id, index, found.map { it.motif.id }) {
        ParagraphVignette(found, "${entry.id}-$index", PageScene.skyOf(pageItem(entry, LocalDate.now())))
    }
    InPage(scene, 160.dp, "paragraph_world_$index")
}

/** The page being written: what it names stands up as the words arrive. */
@Composable
fun WritingWorld(text: String, mood: JournalMood?) {
    if (!worldAvailable()) return
    // Looked at again when the writing pauses, not on every letter.
    var settled by remember { mutableStateOf(text to mood) }
    LaunchedEffect(text, mood) {
        delay(if (settled.second != mood) 0 else 600)
        settled = text to mood
    }
    val found = remember(settled.first) { motifsIn(settled.first) }
    val sky = settled.second?.let { PageScene.skyOf(PageItem("draft", "", "", "", settled.first, it.ordinal)) }
    val scene = remember(found.map { it.motif.id }, sky) { WriteVignette(found, sky) }
    InPage(scene, 170.dp, "writing_world")
}

/** A practice's bed on its own sheet. */
@Composable
fun PracticeWorld(plant: GardenPlantUi) {
    if (!worldAvailable()) return
    val item = remember(plant) { plant.toItem() }
    val scene = remember(item, plant.windowLine) { PracticeVignette(item, plant.windowLine) }
    InPage(scene, 180.dp, "practice_world")
}

/** A journey's river on its detail sheet. */
@Composable
fun JourneyWorld(enrollment: GrowthEnrollment) {
    if (!worldAvailable()) return
    val scene = remember(enrollment.id, enrollment.currentStepOrDay, enrollment.targetStepsOrDays) {
        JourneyVignette(JourneyData(enrollment.id, enrollment.title, enrollment.currentStepOrDay, enrollment.targetStepsOrDays))
    }
    InPage(scene, 170.dp, "journey_world")
}

/** An opened capsule, on the page that shows what was inside. */
@Composable
fun CapsuleWorld(id: String) {
    if (!worldAvailable()) return
    val scene = remember(id) { CapsuleVignette(id) }
    InPage(scene, 180.dp, "capsule_world")
}

/** A seed in its pot on its own page. A new note waters it, and the pot shows it. */
@Composable
fun SeedWorld(seed: SeedUi) {
    if (!worldAvailable()) return
    val waters = seed.d.waters.size
    val scene = remember(seed.id, seed.title, seed.details, waters) { SeedVignette(seed.id, seed.title, waters, seed.details) }
    val handle = rememberWorldHandle()
    var seen by remember(seed.id) { mutableIntStateOf(waters) }
    InPage(scene, 250.dp, "seed_world", handle)
    LaunchedEffect(waters) {
        if (waters > seen) handle.act("water")
        seen = waters
    }
}
