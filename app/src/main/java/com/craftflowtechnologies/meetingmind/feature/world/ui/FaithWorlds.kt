package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.scripture.PassageResult
import com.craftflowtechnologies.meetingmind.feature.faith.FaithExtrasViewModel
import com.craftflowtechnologies.meetingmind.feature.faith.FaithViewModel
import com.craftflowtechnologies.meetingmind.feature.faith.FaithWeek
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithMapScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithPlace
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithWorldData
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.faithScene
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** The Faith world with the person's own data. Every place opens a screen the app already has. */
@Composable
fun FaithWorldRoute(viewModel: FaithViewModel, onOpen: (FaithDoor) -> Unit, onBack: () -> Unit) {
    val extras: FaithExtrasViewModel = viewModel()
    val bibleVm: com.craftflowtechnologies.meetingmind.feature.bible.BibleHomeViewModel = viewModel()
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { extras.refresh(); bibleVm.refresh() }
    val bible by bibleVm.state.collectAsStateWithLifecycle()
    val plans by extras.plans.collectAsStateWithLifecycle()
    val votd by viewModel.verseOfTheDay.collectAsStateWithLifecycle()
    val devotional by viewModel.todayDevotional.collectAsStateWithLifecycle()
    val requests by viewModel.openRequests.collectAsStateWithLifecycle()
    val answered by viewModel.answeredCount.collectAsStateWithLifecycle()
    val notes by viewModel.faithNotes.collectAsStateWithLifecycle()
    val plan = plans.firstOrNull { !it.finished }
    val data = FaithWorldData(
        verse = votd?.takeIf { it.passage is PassageResult.Found }?.reference?.display(),
        reading = bible.place?.display(),
        devotional = devotional?.devotional?.title,
        week = FaithWeek.lastSevenDays(notes.map { it.createdAt }, System.currentTimeMillis()).map { it.kept },
        requests = requests.map { it.title.ifBlank { "A prayer request" } },
        answered = answered,
        plan = plan?.plan?.name,
        planPercent = plan?.percent ?: 0
    )
    FaithWorld(data, onOpen, onBack)
}

/** The places and the map. Which one you are in is kept while you visit a screen and come back. */
@Composable
fun FaithWorld(data: FaithWorldData, onOpen: (FaithDoor) -> Unit, onBack: () -> Unit) {
    // Without a world (a phone that can't draw it) there is nothing to show here.
    if (!worldAvailable()) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    var name by rememberSaveable { mutableStateOf(FaithPlace.FAITH.name) }
    var onMap by rememberSaveable { mutableStateOf(false) }
    val place = FaithPlace.valueOf(name)
    fun go(p: FaithPlace) { name = p.name; onMap = false }
    fun tapped(tap: WorldTap) {
        when (tap.kind) {
            WorldTap.Kind.OPEN -> onOpen(FaithDoor.valueOf(tap.id))
            WorldTap.Kind.FAITH_PLACE -> go(FaithPlace.valueOf(tap.id))
            else -> Unit
        }
    }
    BackHandler(enabled = onMap) { onMap = false }
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val menu: @Composable () -> Unit = {
        androidx.compose.material3.IconButton(onClick = { menuOpen = true }, modifier = Modifier.testTag("faith_menu_button")) {
            androidx.compose.material3.Icon(Icons.Rounded.Menu, contentDescription = "Everything in Faith", tint = MM.colors.ink)
        }
    }
    if (menuOpen) FaithMenuSheet(onPick = { menuOpen = false; onOpen(it) }, onDismiss = { menuOpen = false })
    if (onMap) {
        val scene = remember(place) { FaithMapScene(place) }
        CompositionLocalProvider(LocalOpenWorldMap provides null) {
            WorldPlace(
                name = "faith_map", scene = scene, aboveBar = false, onBack = { onMap = false },
                card = WorldCard("Your Faith world", "Tap a place to go there.", listOf(WorldAction("Back to ${place.title}", "faith_back_here", primary = true) { onMap = false }), everything = null),
                onTap = ::tapped, classic = {}
            )
        }
    } else {
        val scene = remember(place, data) { faithScene(place, data) }
        CompositionLocalProvider(LocalOpenWorldMap provides { onMap = true }) {
            WorldPlace(
                name = "faith_${place.name.lowercase()}", scene = scene, aboveBar = false, onBack = onBack,
                card = faithCard(place, data, onOpen) { PlaceChips(place, ::go) }, menu = menu,
                onTap = ::tapped, classic = {}
            )
        }
    }
}

/** What each place's card says, with the same words as the screens it opens. */
internal fun faithCard(place: FaithPlace, data: FaithWorldData, onOpen: (FaithDoor) -> Unit, extra: @Composable () -> Unit = {}): WorldCard {
    fun action(label: String, door: FaithDoor, primary: Boolean = true) =
        WorldAction(label, "faith_open_${door.name.lowercase()}", primary = primary) { onOpen(door) }
    val (title, line, actions) = when (place) {
        FaithPlace.FAITH -> Triple("Faith", data.verse?.let { "Verse of the day: $it" } ?: "Where today begins.",
            listOf(action("Open Faith home", FaithDoor.HOME), action("Today’s devotional", FaithDoor.DEVOTIONAL, false)))
        FaithPlace.BIBLE -> Triple("Bible", data.reading?.let { "Continue at $it." } ?: "Read, and stay a while.",
            listOf(action("Open the Bible", FaithDoor.BIBLE), action("Study", FaithDoor.STUDY, false)))
        FaithPlace.DEVOTIONAL -> Triple(data.devotional ?: "Today’s devotional", "A few quiet minutes.",
            listOf(action("Open today’s devotional", FaithDoor.DEVOTIONAL), action("Pray with me", FaithDoor.PRAY, false)))
        FaithPlace.PRAYER -> Triple("Pray with me", "Out loud, your way.",
            listOf(action("Come and pray", FaithDoor.PRAY), action("Short ways", FaithDoor.WAYS, false), action("Praying for", FaithDoor.PRAYER_LIST, false)))
        FaithPlace.PLANS -> Triple(data.plan ?: "Reading plans", if (data.plan != null) "${data.planPercent}% read." else "Start when you’re ready.",
            listOf(action("Open reading plans", FaithDoor.PLANS)))
        FaithPlace.REMEMBRANCE -> Triple("Wall of Remembrance",
            when (data.answered) { 0 -> "Answered prayers and testimonies are kept here."; 1 -> "1 answered prayer."; else -> "${data.answered} answered prayers." },
            listOf(action("Open the wall", FaithDoor.REMEMBRANCE)))
        FaithPlace.SERMON -> Triple("Sermon", "Record it, and keep every one.",
            listOf(action("Go inside", FaithDoor.SERMONS), action("Record a sermon", FaithDoor.SERMON, false)))
        FaithPlace.CIRCLES -> Triple("Circles", "Pray, study and share.", listOf(action("Open Circles", FaithDoor.CIRCLES)))
    }
    return WorldCard(title, line, actions, everything = null, extra = extra)
}

@Composable
private fun PlaceChips(here: FaithPlace, onGo: (FaithPlace) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).testTag("faith_places"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FaithPlace.entries.forEach { p ->
            val on = p == here
            Box(
                Modifier.clip(CircleShape).then(if (on) Modifier.background(GardenColors.Gold) else Modifier.border(1.dp, MM.colors.line, CircleShape))
                    .clickable(role = Role.Tab) { onGo(p) }.semantics { selected = on }.heightIn(min = 40.dp).padding(horizontal = 14.dp).testTag("faith_place_${p.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) { Text(p.title, color = if (on) GardenColors.OnGold else MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
        }
    }
}
