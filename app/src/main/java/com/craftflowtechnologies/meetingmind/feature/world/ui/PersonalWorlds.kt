package com.craftflowtechnologies.meetingmind.feature.world.ui

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import com.craftflowtechnologies.meetingmind.core.personal.PersonalSanctuaryLock
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalUiState
import com.craftflowtechnologies.meetingmind.feature.personal.SanctuaryUiState
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace
import com.craftflowtechnologies.meetingmind.feature.personal.journal.journalItemLocked
import com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedIdeaUi
import com.craftflowtechnologies.meetingmind.feature.personal.sky.SkyUiState
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PrivacyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.JourneysScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.KeepsakesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PracticesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PrivacyScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.RitualsScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SeedsScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SkyScene
import java.time.LocalDate
import java.time.ZoneId

/*
 * Personal's places as worlds. Each takes the same state its classic screen takes, and every write
 * or navigation goes through the callbacks the screen already uses.
 */

private fun count(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

@Composable
fun GardenWorld(
    state: PersonalUiState,
    onAnswerAloud: () -> Unit,
    onWrite: () -> Unit,
    onPlant: () -> Unit,
    onOpenPlant: (String) -> Unit,
    menu: @Composable () -> Unit,
    classic: @Composable () -> Unit
) {
    Here(PlaceId.GARDEN)
    val data = remember(state.plants, state.lights, state.ideas) { gardenData(state) }
    val scene = remember(data) { GardenScene(data) }
    val tended = state.plants.count { it.tendedToday }
    val summary = when {
        !state.loaded -> ""
        state.plants.isEmpty() -> "Nothing planted yet."
        else -> "$tended of ${count(state.plants.size, "plant")} tended today"
    }
    WorldPlace(
        name = "garden", scene = scene, menu = menu,
        card = WorldCard(
            title = state.question.ifBlank { "Your garden" },
            line = summary,
            actions = listOf(
                WorldAction("Answer aloud", "world_answer", Icons.Rounded.Mic, primary = true, onClick = onAnswerAloud),
                WorldAction("Write", "world_write", Icons.Rounded.EditNote, onClick = onWrite),
                WorldAction("Plant", "world_plant", Icons.Rounded.LocalFlorist, onClick = onPlant)
            )
        ),
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.PLANT -> onOpenPlant(tap.id)
                WorldTap.Kind.NEW_PLANT -> onPlant()
                WorldTap.Kind.QUESTION -> onAnswerAloud()
                else -> Unit
            }
        },
        classic = classic
    )
}

@Composable
fun PracticesWorld(
    state: PersonalUiState,
    onOpenPlant: (String) -> Unit,
    onPlant: () -> Unit,
    onTend: (String) -> Unit,
    onBack: () -> Unit,
    classic: @Composable () -> Unit
) {
    Here(PlaceId.PRACTICES)
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = state.plants.firstOrNull { it.id == selectedId }
    val data = remember(state.plants, selected?.id) { practicesData(state, selected?.id) }
    val scene = remember(data) { PracticesScene(data) }
    val actions = buildList {
        if (selected != null) {
            if (!selected.tendedToday && !selected.bloomed) add(WorldAction("I did it today", "world_tend", Icons.Rounded.Check, primary = true) { onTend(selected.id) })
            add(WorldAction("Open", "world_open", onClick = { onOpenPlant(selected.id) }))
        }
        add(WorldAction("Plant something new", "world_plant", Icons.Rounded.Add, primary = selected == null, onClick = onPlant))
    }
    WorldPlace(
        name = "practices", scene = scene, onBack = onBack,
        card = WorldCard(
            title = selected?.title ?: "Practices",
            line = selected?.let { listOf(it.rhythmLabel, it.windowLine).filter(String::isNotBlank).joinToString(" · ") }
                ?: if (state.plants.isEmpty()) "Nothing planted yet. Plant something you'd like to do more of." else "Tap a bed to choose a practice.",
            actions = actions
        ),
        onTap = { tap ->
            when (tap.kind) {
                // A first tap chooses the bed; a second opens it.
                WorldTap.Kind.PRACTICE -> if (selectedId == tap.id) onOpenPlant(tap.id) else selectedId = tap.id
                WorldTap.Kind.NEW_PLANT -> onPlant()
                else -> Unit
            }
        },
        classic = classic
    )
}

@Composable
fun SeedJarWorld(
    ideas: List<SeedIdeaUi>,
    toSort: Int,
    onOpen: (String) -> Unit,
    onPlant: () -> Unit,
    onSay: () -> Unit,
    onBack: () -> Unit,
    classic: @Composable () -> Unit
) {
    Here(PlaceId.SEEDS)
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = ideas.firstOrNull { it.id == selectedId }
    val data = remember(ideas, selected?.id) { seedsData(ideas, selected?.id) }
    val scene = remember(data) { SeedsScene(data) }
    val actions = buildList {
        if (selected != null) add(WorldAction("Open", "world_open", Icons.Rounded.Spa, primary = true) { onOpen(selected.id) })
        add(WorldAction("Plant an idea", "world_plant", Icons.Rounded.Add, primary = selected == null, onClick = onPlant))
        add(WorldAction("Say it", "world_say", Icons.Rounded.Mic, onClick = onSay))
    }
    val sorting = if (toSort > 0) " ${count(toSort, "note")} waiting to be sorted." else ""
    WorldPlace(
        name = "seeds", scene = scene, onBack = onBack,
        card = WorldCard(
            title = selected?.title ?: "Seed jar",
            line = selected?.let { if (it.waters == 0) "Planted, not watered yet." else "Watered ${count(it.waters, "time")}." }
                ?: ((if (ideas.isEmpty()) "No ideas planted yet." else "${count(ideas.size, "idea")}, left to grow.") + sorting),
            actions = actions
        ),
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.SEED -> if (selectedId == tap.id) onOpen(tap.id) else selectedId = tap.id
                WorldTap.Kind.NEW_SEED -> onPlant()
                else -> Unit
            }
        },
        classic = classic
    )
}

/** Call only past the journal lock: constellations are made of reflections. */
@Composable
fun SkyWorld(
    state: SkyUiState,
    onSelect: (String) -> Unit,
    onBack: () -> Unit,
    classic: @Composable () -> Unit
) {
    Here(PlaceId.SKY)
    var up by rememberSaveable { mutableStateOf(false) }
    val data = remember(state.constellations, state.entries, state.selected) { skyData(state, LocalDate.now(), ZoneId.systemDefault()) }
    val scene = remember(data, up) { SkyScene(data, up) }
    val handle = rememberWorldHandle()
    val place = rememberWorldPlaceState("sky")
    val selected = state.selected
    if (up && !place.showingClassic) androidx.activity.compose.BackHandler { up = false }
    WorldPlace(
        name = "sky", scene = scene, onBack = onBack, handle = handle, state = place,
        card = if (up) WorldCard(
            title = selected?.name?.replaceFirstChar(Char::uppercase) ?: "Your sky",
            line = selected?.let { "${count(it.entryIds.size, "reflection")} keep coming back to it." }
                ?: if (state.constellations.isEmpty()) "Constellations appear as themes come back in your reflections." else "Tap a star to see what it holds.",
            actions = listOfNotNull(
                if (selected != null) WorldAction("Read them", "world_read", primary = true, onClick = place::openClassic) else null,
                WorldAction("Back down", "world_down", primary = selected == null) { up = false }
            )
        ) else WorldCard(
            title = "Sky",
            line = "Stand still and look up.",
            actions = listOf(
                WorldAction("Look up", "world_up", Icons.Rounded.NightsStay, primary = true) { up = true },
                WorldAction("Make a splash", "world_splash") { handle.act("spray") }
            )
        ),
        onTap = { tap ->
            if (tap.kind == WorldTap.Kind.STAR) {
                if (tap.id == "up") up = true
                else tap.id.toIntOrNull()?.let { state.constellations.getOrNull(it) }?.let { onSelect(it.name) }
            }
        },
        classic = classic
    )
}

/** Rituals, Journeys, Keepsakes and Privacy. The other garden pages keep their classic screens. */
@Composable
fun SanctuaryWorld(
    place: GardenPlace,
    ui: SanctuaryUiState,
    onStartRoutine: (String, Boolean) -> Unit,
    onOpenNote: (String) -> Unit,
    onBack: () -> Unit,
    menu: @Composable () -> Unit,
    classic: @Composable () -> Unit
) {
    val context = LocalContext.current
    val unlocked by PersonalSanctuaryLock.sessionUnlocked.collectAsState()
    // A locked sanctuary shows nothing until the classic screen's own gate has been passed.
    val locked = PersonalSanctuaryLock.isLockEnabled(context) && !unlocked
    val state = rememberWorldPlaceState(place.name)
    val world = place == GardenPlace.RITUALS || place == GardenPlace.JOURNEYS || place == GardenPlace.KEEPSAKES || place == GardenPlace.PRIVACY
    if (!world || locked || !worldAvailable()) {
        classic()
        return
    }
    // Keepsakes hold journal pages: behind the journal lock, as the classic screen is.
    if (place == GardenPlace.KEEPSAKES && journalItemLocked(place, { "JOURNAL" }, onBack)) return
    // The screen shield the classic screen applies covers the world too.
    val activity = LocalActivity.current
    val shield = PersonalSanctuaryLock.isRecentsShieldEnabled(context)
    DisposableEffect(activity, shield, state.showingClassic) {
        val on = shield && !state.showingClassic
        if (on) activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (on) activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    when (place) {
        GardenPlace.RITUALS -> {
            Here(PlaceId.RITUALS)
            val data = remember(ui.routines, ui.todayCompletions) { ritualsData(ui.routines, ui.todayCompletions) }
            val scene = remember(data) { RitualsScene(data) }
            val next = data.routines.firstOrNull { !it.doneToday }
            val done = data.routines.count { it.doneToday }
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state,
                card = WorldCard(
                    title = next?.title ?: "Rituals",
                    line = if (data.routines.isEmpty()) "No rituals yet." else "$done of ${count(data.routines.size, "ritual")} done today.",
                    actions = if (next != null) listOf(
                        WorldAction("Begin", "world_begin", Icons.Rounded.PlayArrow, primary = true) { onStartRoutine(next.id, false) },
                        WorldAction("Short version", "world_short") { onStartRoutine(next.id, true) }
                    ) else listOf(WorldAction("Make a ritual", "world_new", Icons.Rounded.Add, primary = data.routines.isEmpty(), onClick = state::openClassic))
                ),
                onTap = { if (it.kind == WorldTap.Kind.ROUTINE) onStartRoutine(it.id, false) },
                classic = classic
            )
        }
        GardenPlace.JOURNEYS -> {
            Here(PlaceId.JOURNEYS)
            val data = remember(ui.activeJourneys, ui.activeChallenges) { journeyData(ui.activeJourneys, ui.activeChallenges) }
            val scene = remember(data) { JourneysScene(data) }
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state,
                card = WorldCard(
                    title = data.title,
                    line = if (data.id == null) "Choose one when you like. One day at a time." else "Day ${data.step} of ${data.total}. No hurry.",
                    actions = listOf(WorldAction(if (data.id == null) "Choose a journey" else "Open journey", "world_journey", primary = true, onClick = state::openClassic))
                ),
                onTap = { if (it.kind == WorldTap.Kind.JOURNEY_STEP) state.openClassic() },
                classic = classic
            )
        }
        GardenPlace.KEEPSAKES -> {
            Here(PlaceId.KEEPSAKES)
            val capsules = ui.timeCapsules
            val data = remember(capsules) {
                keepsakesData(capsules.map { Triple(it.id, it.title, it.metadata[PersonalNoteMeta.CAPSULE_UNLOCK_AT_MS]?.toLongOrNull() ?: 0L) }, System.currentTimeMillis())
            }
            val scene = remember(data) { KeepsakesScene(data) }
            val ready = data.capsules.firstOrNull { it.ready }
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state,
                card = WorldCard(
                    title = "Keepsakes",
                    line = if (data.capsules.isEmpty()) "Nothing sealed yet." else
                        "${data.capsules.count { !it.ready }} waiting for their day · ${data.capsules.count { it.ready }} ready to open.",
                    actions = listOfNotNull(
                        ready?.let { WorldAction("Open “${it.label}”", "world_open", primary = true) { onOpenNote(it.id) } },
                        WorldAction("Seal something", "world_seal", Icons.Rounded.Add, primary = ready == null, onClick = state::openClassic)
                    )
                ),
                onTap = { tap ->
                    if (tap.kind == WorldTap.Kind.CAPSULE) {
                        val capsule = data.capsules.firstOrNull { it.id == tap.id }
                        if (capsule == null) state.openClassic() else if (capsule.ready) onOpenNote(capsule.id)
                    }
                },
                classic = classic
            )
        }
        else -> {
            Here(PlaceId.PRIVACY)
            val lock = PersonalSanctuaryLock.isLockEnabled(context)
            val data = PrivacyData(lock, shield)
            val scene = remember(data) { PrivacyScene(data) }
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state,
                card = WorldCard(
                    title = "Yours alone",
                    line = "Lock ${if (lock) "on" else "off"} · Hidden in recent apps ${if (shield) "on" else "off"}.",
                    actions = listOf(WorldAction("Change", "world_privacy", primary = true, onClick = state::openClassic))
                ),
                onTap = { if (it.kind == WorldTap.Kind.GATE) state.openClassic() },
                classic = classic
            )
        }
    }
}
