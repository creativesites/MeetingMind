package com.craftflowtechnologies.meetingmind.feature.personal

import com.craftflowtechnologies.meetingmind.feature.world.ui.GardenWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.PracticesWorld
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantingCeremony
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale

/** Where Personal's screens send the person. Kept in one place so the garden and its lists agree. */
data class PersonalNav(
    val onAnswerAloud: (question: String) -> Unit,
    val onOpenNote: (String) -> Unit,
    val onOpenSeedJar: () -> Unit,
    val onCaptureIdea: () -> Unit,
    val onOpenSky: () -> Unit,
    val onOpenPractices: () -> Unit,
    val onBack: () -> Unit,
    /** Leaves Personal for the main home. */
    val onHome: () -> Unit = onBack,
    /** Moves between Personal's places from its bar. */
    val onPlace: (PersonalPlace) -> Unit = {},
    /** Opens the garden from elsewhere in the app (the homes' Personal card). */
    val onOpenGarden: () -> Unit = {},
    /** Opens a route: the Sanctuary's garden pages ([com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace.route]). */
    val onOpenRoute: (String) -> Unit = {},
    /** Opens the journal on today's page; with a question, straight to writing its answer. */
    val onOpenJournal: (question: String?) -> Unit = {},
    /** The journal's kept pages. */
    val onOpenJournalHome: () -> Unit = {}
)

/** The Plant sheet's opening: blank, from a note's line, or a practice planted again. */
private data class PlantDraft(val title: String, val source: PlantSource?)

/**
 * A plant to open when the garden next shows: set by Today's "To tend" before it opens the garden,
 * and taken once by the garden, so a tap on a plant lands on that plant's sheet.
 */
object GardenRequests {
    val openPlant = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    /** A seed growing into a practice: the Plant sheet opens with its name, linked to the seed. */
    val plantFrom = kotlinx.coroutines.flow.MutableStateFlow<PlantSource?>(null)
}

/** Personal's home, "Your garden", with its view model and sheets, for the nav graph. */
@Composable
fun PersonalHost(nav: PersonalNav, vm: PersonalViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val sheets = rememberPersonalSheets()
    val requested by GardenRequests.openPlant.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(requested) {
        requested?.let { sheets.openId = it; GardenRequests.openPlant.value = null }
    }
    val fromSeed by GardenRequests.plantFrom.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(fromSeed) {
        fromSeed?.let { sheets.plant(it.title, it); GardenRequests.plantFrom.value = null }
    }
    val youTube = LocalYouTubeSheet.current
    GardenWorld(
        state = state,
        onAnswerAloud = { nav.onAnswerAloud(state.question) },
        onWrite = { nav.onOpenJournal(state.question) },
        onPlant = { sheets.plant("") },
        onOpenPlant = { sheets.openId = it },
        menu = { PersonalMenuButton(MM.colors.ink) }
    ) { PersonalHomeScreen(
        state = state,
        animate = rememberSystemAnimationScale() > 0f,
        onAnswerAloud = { nav.onAnswerAloud(state.question) },
        onWriteAnswer = { nav.onOpenJournal(state.question) },
        onOpenPlant = { sheets.openId = it },
        onPlantNew = { sheets.plant("") },
        onOpenSeedJar = nav.onOpenSeedJar,
        onCaptureIdea = nav.onCaptureIdea,
        onOpenSky = nav.onOpenSky,
        onOpenPractices = nav.onOpenPractices,
        onOpenNote = nav.onOpenNote,
        onPlantSeed = { noteId, noteTitle, line -> sheets.plant(line, PlantSource(noteId, noteTitle)) },
        onTalkNotes = { youTube.open(NotebookSpace.PERSONAL) },
        onTend = { id, done -> vm.tend(id, done) },
        onOpenJournal = nav.onOpenJournalHome,
        menuButton = { tint -> PersonalMenuButton(tint) },
        // The seed jar is Personal's own screen now; the Sanctuary's other pages stay one tap away.
        places = com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace.entries
            .filter { it != com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace.SEED_JAR },
        onOpenPlace = { nav.onOpenRoute(it.route) }
    ) }
    // Outside the place, so a sheet opens over the world as it does over the garden.
    PersonalSheetsHost(sheets, state, vm, nav.onOpenNote)
}

/** Every practice, growing, bloomed and let go, with the same sheets as the garden. */
@Composable
fun PracticesHost(nav: PersonalNav, vm: PersonalViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val sheets = rememberPersonalSheets()
    PracticesWorld(
        state = state,
        onOpenPlant = { sheets.openId = it },
        onPlant = { sheets.plant("") },
        onTend = { vm.tend(it, true) },
        onBack = nav.onBack
    ) {
        PracticesScreen(
            state = state,
            onBack = nav.onBack,
            onOpenPlant = { sheets.openId = it },
            onPlantNew = { sheets.plant("") },
            onPlantAgain = { item -> sheets.plant(item.title, item.sourceNoteId?.let { PlantSource(it, item.sourceTitle ?: "") }) }
        )
    }
    PersonalSheetsHost(sheets, state, vm, nav.onOpenNote)
}

/** The app menu, opened on Personal's group first, sized to sit in the garden's glass button. */
@Composable
fun PersonalMenuButton(tint: Color, modifier: Modifier = Modifier) {
    AppMenuButton(focus = NotebookSpace.PERSONAL, modifier = modifier, tint = tint)
}

/** Which sheet is open. The open and adjusting plant survive rotation; a half-typed draft does not. */
private class PersonalSheets(open: MutableState<String?>, adjust: MutableState<String?>) {
    var draft by mutableStateOf<PlantDraft?>(null)
    /** The title just planted, while its planting plays. */
    var planted by mutableStateOf<String?>(null)
    var openId by open
    var adjustId by adjust
    fun plant(title: String, source: PlantSource? = null) { draft = PlantDraft(title, source) }
}

@Composable
private fun rememberPersonalSheets(): PersonalSheets {
    val open = rememberSaveable { mutableStateOf<String?>(null) }
    val adjust = rememberSaveable { mutableStateOf<String?>(null) }
    return remember { PersonalSheets(open, adjust) }
}

@Composable
private fun PersonalSheetsHost(sheets: PersonalSheets, state: PersonalUiState, vm: PersonalViewModel, onOpenNote: (String) -> Unit) {
    sheets.draft?.let { d ->
        PlantSheet(
            initialTitle = d.title, source = d.source,
            onDismiss = { sheets.draft = null },
            onPlant = { vm.plant(it); sheets.draft = null; sheets.planted = it.title }
        )
    }
    sheets.planted?.let { title ->
        val dark = MM.colors.isDark
        Dialog(
            onDismissRequest = { sheets.planted = null },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            PlantingCeremony(
                title = title, palette = GardenColors.palette(state.phase, dark), life = GardenColors.life(state.phase, dark),
                animate = rememberSystemAnimationScale() > 0f, onDone = { sheets.planted = null }
            )
        }
    }
    state.plants.firstOrNull { it.id == sheets.adjustId }?.let { plant ->
        AdjustSheet(plant, onDismiss = { sheets.adjustId = null }, onSave = { r, n -> vm.adjust(plant.id, r, n); sheets.adjustId = null })
        return
    }
    state.plants.firstOrNull { it.id == sheets.openId }?.let { plant ->
        PracticeSheet(
            plant = plant,
            onDismiss = { sheets.openId = null },
            onTend = { vm.tend(plant.id, it) },
            onKeepGoing = { vm.keepGoing(plant.id) },
            onBloom = { vm.bloom(plant.id) },
            onLetGo = { vm.letGo(plant.id); sheets.openId = null },
            onOpenSource = { sheets.openId = null; onOpenNote(it) },
            onAdjust = { sheets.openId = null; sheets.adjustId = plant.id }
        )
    }
}
