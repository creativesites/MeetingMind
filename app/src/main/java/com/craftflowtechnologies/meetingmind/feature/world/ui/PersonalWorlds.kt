package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.feature.personal.tea.rememberTeaTable
import com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaHere
import com.craftflowtechnologies.meetingmind.feature.personal.tea.ZuriSays
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NightsStay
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import com.craftflowtechnologies.meetingmind.core.personal.PersonalSanctuaryLock
import com.craftflowtechnologies.meetingmind.feature.personal.PersonalUiState
import com.craftflowtechnologies.meetingmind.feature.personal.SanctuaryUiState
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLockGate
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalViewModel
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingDoc
import com.craftflowtechnologies.meetingmind.feature.personal.journal.ReadingDocs
import com.craftflowtechnologies.meetingmind.feature.personal.journal.journalItemLocked
import com.craftflowtechnologies.meetingmind.feature.personal.seeds.SeedIdeaUi
import com.craftflowtechnologies.meetingmind.feature.personal.sky.SkyUiState
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PrivacyData
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenStop
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.KeepsakesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PracticesScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.PrivacyScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.QuietGardenScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SeedsScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.SkyScene
import java.time.Instant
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
    val context = LocalContext.current
    var wild by remember { mutableStateOf(WorldToys.wild(context)) }
    var pouring by remember { mutableStateOf(false) }
    var stop by rememberSaveable { mutableStateOf(GardenStop.GATE) }
    var wandering by remember { mutableStateOf(false) }
    val handle = rememberWorldHandle()
    fun walk(to: GardenStop) { stop = to; wandering = false; handle.act("walk:${to.name}") }
    if (pouring) androidx.activity.compose.BackHandler { pouring = false; handle.act("pour-done") }
    else if (stop != GardenStop.GATE || wandering) androidx.activity.compose.BackHandler { walk(GardenStop.GATE) }
    val facts = remember(state.plants) { state.plants.map { "Small practice: ${it.title}" + if (it.tendedToday) " (done today)" else "" } }
    val tea = rememberTeaTable(TeaHere(facts, garden = true))
    val data = remember(state.plants, state.lights, state.ideas, wild, tea.paperWaiting) { gardenData(state, wild).copy(paperWaiting = tea.paperWaiting) }
    val scene = remember(data, state.answeredToday, stop) { QuietGardenScene(data, state.answeredToday, stop) }
    val tended = state.plants.count { it.tendedToday }
    val summary = when {
        !state.loaded -> ""
        state.plants.isEmpty() -> "Nothing planted yet."
        state.plants.size > QuietGardenScene.MAX_PLANTS -> "$tended of ${state.plants.size} tended today. The beds hold ${QuietGardenScene.MAX_PLANTS}."
        else -> "$tended of ${count(state.plants.size, "plant")} tended today"
    }
    val card = gardenCard(
        stop = stop, pouring = pouring, question = state.question, answered = state.answeredToday,
        summary = summary, empty = state.plants.isEmpty(), aside = tea.aside?.line,
        onWalk = ::walk, onAnswerAloud = onAnswerAloud, onWrite = onWrite, onPlant = onPlant,
        onPour = { pouring = true; stop = GardenStop.GATE; wandering = false; handle.act("pour") },
        onPourDone = { pouring = false; handle.act("pour-done") },
        onPlantOne = { handle.act("plant-one") }, onFeed = { handle.act("feed") }, lookUp = lookUpAction(), wandering = wandering
    )
    WorldPlace(
        name = "garden", scene = scene, menu = menu, handle = handle, zuri = tea, card = card,
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.PLANT -> onOpenPlant(tap.id)
                WorldTap.Kind.NEW_PLANT -> onPlant()
                WorldTap.Kind.QUESTION -> onAnswerAloud()
                WorldTap.Kind.WILD -> { WorldToys.saveWild(context, tap.id); wild = WorldToys.wild(context) }
                WorldTap.Kind.TEA -> tea.open()
                WorldTap.Kind.PAPER -> tea.openPaper()
                WorldTap.Kind.SPOT -> {
                    wandering = tap.id == QuietGardenScene.WANDERING
                    stop = GardenStop.entries.firstOrNull { it.name == tap.id } ?: GardenStop.GATE
                }
                else -> Unit
            }
        },
        onPin = { id ->
            when {
                id.startsWith("go:") -> GardenStop.entries.firstOrNull { it.name == id.removePrefix("go:") }?.let(::walk)
                id.startsWith("plant:") -> onOpenPlant(id.removePrefix("plant:"))
                id == "new" -> onPlant()
                id == "lantern" -> onAnswerAloud()
                id == "tea" -> if (tea.paperWaiting) tea.openPaper() else tea.open()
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
    val lookUp = lookUpAction()
    val actions = buildList {
        if (selected != null) {
            if (!selected.tendedToday && !selected.bloomed) add(WorldAction("I did it today", "world_tend", Icons.Rounded.Check, primary = true) { onTend(selected.id) })
            add(WorldAction("Open", "world_open", Icons.Rounded.Spa, onClick = { onOpenPlant(selected.id) }))
        }
        add(WorldAction("Plant something new", "world_plant", Icons.Rounded.Add, primary = selected == null, onClick = onPlant))
        lookUp?.let(::add)
    }
    val tea = rememberTeaTable(
        TeaHere(
            facts = remember(state.plants) { state.plants.map { "Small practice: ${it.title}" + if (it.tendedToday) " (done today)" else "" } },
            aside = if (state.loaded) ZuriSays.practices(state.plants.count { it.tendedToday }, state.plants.firstOrNull()?.title) else null
        )
    )
    WorldPlace(
        name = "practices", scene = scene, onBack = onBack, zuri = tea,
        card = WorldCard(
            slim = true,
            title = selected?.title ?: "Practices",
            line = selected?.let { listOf(it.rhythmLabel, it.windowLine).filter(String::isNotBlank).joinToString(" · ") }
                ?: if (state.plants.isEmpty()) "What would you like more of? Plant it here." else "Hold a bed to tend it, or tap to choose it.",
            actions = actions
        ),
        onTap = { tap ->
            when (tap.kind) {
                // A first tap chooses the bed; a second opens it.
                WorldTap.Kind.PRACTICE -> if (selectedId == tap.id) onOpenPlant(tap.id) else selectedId = tap.id
                WorldTap.Kind.TEND -> onTend(tap.id)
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
    var readingId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = ideas.firstOrNull { it.id == selectedId }
    val story = ideas.firstOrNull { it.id == readingId }
    if (story != null && worldAvailable()) {
        val doc = remember(story) {
            ReadingDocs.seed(story.id, story.title, story.story, Instant.ofEpochMilli(story.createdAt).atZone(ZoneId.systemDefault()).toLocalDate(), story.waters)
        }
        ReadingBoard(doc, onClose = { readingId = null }, tools = listOf(ReadingTool("Open and add a thought", "reading_open", primary = true) { onOpen(story.id) }))
        return
    }
    val data = remember(ideas, selected?.id) { seedsData(ideas, selected?.id) }
    val scene = remember(data) { SeedsScene(data) }
    val handle = rememberWorldHandle()
    val lookUp = lookUpAction()
    val actions = buildList {
        if (selected != null) {
            // The board formats dates the Android 8 way.
            val story = Build.VERSION.SDK_INT >= 26
            if (story) add(WorldAction("Read its story", "world_story", Icons.AutoMirrored.Rounded.MenuBook, primary = true) { readingId = selected.id })
            add(WorldAction("Open", "world_open", Icons.Rounded.Spa, primary = !story) { onOpen(selected.id) })
        }
        add(WorldAction("Plant an idea", "world_plant", Icons.Rounded.Add, primary = selected == null, onClick = onPlant))
        add(WorldAction("Say it", "world_say", Icons.Rounded.Mic, onClick = onSay))
        add(WorldAction("Toss a seed", "world_toss", Icons.Rounded.LocalFlorist) { handle.act("toss") })
        lookUp?.let(::add)
    }
    val sorting = if (toSort > 0) " ${count(toSort, "note")} waiting to be sorted." else ""
    val tea = rememberTeaTable(TeaHere(remember(ideas) { ideas.take(12).map { "Idea: ${it.title}" } }, aside = ZuriSays.seeds(ideas.size)))
    WorldPlace(
        name = "seeds", scene = scene, onBack = onBack, handle = handle, zuri = tea,
        card = WorldCard(
            slim = true,
            title = selected?.title ?: "Seed jar",
            line = selected?.let { if (it.waters == 0) "Planted. Add a thought and it sprouts." else "Watered ${count(it.waters, "time")}." }
                ?: ((if (ideas.isEmpty()) "Nothing here yet. Say an idea before it slips away." else "${count(ideas.size, "idea")}, left to grow.") + sorting),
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
    var up by rememberSaveable { mutableStateOf(WorldMemory.takeLookUp()) }
    val context = LocalContext.current
    var own by remember { mutableStateOf(WorldToys.stars(context)) }
    var drawing by remember { mutableStateOf(false) }
    val data = remember(state.constellations, state.entries, state.selected, own) { skyData(state, LocalDate.now(), ZoneId.systemDefault(), own) }
    val scene = remember(data, up) { SkyScene(data, up) }
    val handle = rememberWorldHandle()
    val place = rememberWorldPlaceState("sky")
    val selected = state.selected
    var reading by rememberSaveable { mutableStateOf(false) }
    if (reading && !place.showingClassic && worldAvailable()) {
        if (selected != null && state.selectedEntries.isNotEmpty()) {
            val doc = remember(selected.name, state.selectedEntries) { ReadingDocs.stars(selected.name, state.selectedEntries, ZoneId.systemDefault()) }
            // Reflections are journal content: the gate also keeps them out of the recent-apps preview.
            JournalLockGate(onBack = { reading = false }) {
                ReadingBoard(doc, onClose = { reading = false }, tools = listOf(ReadingTool("Open in the sky", "reading_open", primary = true) { reading = false; place.openClassic() }))
            }
            return
        }
        reading = false
    }
    fun stopDrawing() { handle.act("draw-done"); drawing = false }
    if (up && !place.showingClassic) androidx.activity.compose.BackHandler { if (drawing) stopDrawing() else up = false }
    val tea = rememberTeaTable(TeaHere(aside = ZuriSays.sky(state.entries.size), holdsPages = true))
    WorldPlace(
        name = "sky", scene = scene, onBack = onBack, handle = handle, state = place, zuri = tea,
        card = if (up && drawing) WorldCard(
            slim = true,
            title = "Draw your own",
            line = "Drag or tap across the sky to hang stars.",
            actions = listOf(
                WorldAction("Done", "world_stars_done", Icons.Rounded.Check, primary = true) { stopDrawing() },
                WorldAction("Add a star", "world_add_star", Icons.Rounded.NightsStay) { handle.act("star") },
                WorldAction("Start again", "world_stars_again", Icons.Rounded.History) { handle.act("draw") }
            ),
            everything = null
        ) else if (up) WorldCard(
            slim = true,
            title = selected?.name?.replaceFirstChar(Char::uppercase) ?: "Your sky",
            line = selected?.let { "${count(it.entryIds.size, "reflection")} keep coming back to it." }
                ?: if (state.constellations.isEmpty()) "Write about something a few times and it gets its own stars." else "Tap a star to see what it holds.",
            actions = listOfNotNull(
                if (selected != null) WorldAction("Read them", "world_read", Icons.AutoMirrored.Rounded.MenuBook, primary = true) { reading = true } else null,
                WorldAction("Back down", "world_down", Icons.Rounded.KeyboardArrowDown, primary = selected == null) { up = false },
                WorldAction("Draw your own", "world_draw", Icons.Rounded.EditNote) { drawing = true; handle.act("draw") },
                WorldAction("Catch a star", "world_catch", Icons.Rounded.NightsStay) { handle.act("catch") }
            )
        ) else WorldCard(
            slim = true,
            title = "Sky",
            line = "Every reflection you keep is a star. Look up.",
            actions = listOf(
                WorldAction("Look up", "world_up", Icons.Rounded.NightsStay, primary = true) { up = true },
                WorldAction("Make a splash", "world_splash", Icons.Rounded.WaterDrop) { handle.act("spray") }
            )
        ),
        onTap = { tap ->
            if (tap.kind == WorldTap.Kind.STAR) {
                if (tap.id == "up") up = true
                else tap.id.toIntOrNull()?.let { state.constellations.getOrNull(it) }?.let { onSelect(it.name) }
            }
            if (tap.kind == WorldTap.Kind.OWN_STARS) { WorldToys.saveStars(context, tap.id); own = WorldToys.stars(context) }
        },
        classic = classic
    )
}

/** The journal's part of Keepsakes, each null when there is nothing to read. */
private class KeptPages(val lines: ReadingDoc?, val thisDay: ReadingDoc?) {
    companion object { val NONE = KeptPages(null, null) }
}

/** Call only past the journal lock: it loads journal pages. */
@Composable
private fun rememberKeptPages(): KeptPages {
    val journal: JournalViewModel = viewModel()
    val state by journal.state.collectAsStateWithLifecycle()
    return remember(state.entries) {
        val today = LocalDate.now()
        KeptPages(
            lines = if (ReadingDocs.keptPages(state.entries, today).isEmpty()) null else ReadingDocs.keptLines(state.entries, today),
            thisDay = ReadingDocs.onThisDay(state.entries, today)?.let { ReadingDocs.page(it, today) }
        )
    }
}

/** Keepsakes and Privacy. The other garden pages keep their classic screens. */
@Composable
fun SanctuaryWorld(
    place: GardenPlace,
    ui: SanctuaryUiState,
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
    val world = place == GardenPlace.KEEPSAKES || place == GardenPlace.PRIVACY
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
        GardenPlace.KEEPSAKES -> {
            Here(PlaceId.KEEPSAKES)
            val capsules = ui.timeCapsules
            val data = remember(capsules) {
                keepsakesData(capsules.map { Triple(it.id, it.title, it.metadata[PersonalNoteMeta.CAPSULE_UNLOCK_AT_MS]?.toLongOrNull() ?: 0L) }, System.currentTimeMillis())
            }
            // The lines kept from journal pages. The journal needs Android 8, so before it there are none.
            val journal = if (Build.VERSION.SDK_INT >= 26) rememberKeptPages() else KeptPages.NONE
            var reading by rememberSaveable { mutableStateOf<String?>(null) }
            val shown = reading
            if (shown != null && !state.showingClassic) {
                val letter = shown.removePrefix("letter:").takeIf { shown.startsWith("letter:") }?.let { id -> capsules.firstOrNull { it.id == id } }
                // Only a letter whose day has come is ever handed to the board.
                val ready = letter != null && data.capsules.any { it.id == letter.id && it.ready }
                val doc = when {
                    letter != null && ready -> remember(letter) {
                        ReadingDocs.letter(letter.id, letter.title, letter.plainText, Instant.ofEpochMilli(letter.createdAt).atZone(ZoneId.systemDefault()).toLocalDate())
                    }
                    shown == "lines" && journal.lines != null -> journal.lines
                    shown == "day" && journal.thisDay != null -> journal.thisDay
                    else -> null
                }
                if (doc != null) {
                    // Journal content: the gate also keeps it out of the recent-apps preview.
                    JournalLockGate(onBack = { reading = null }) {
                        ReadingBoard(
                            doc, onClose = { reading = null }, aboveBar = false,
                            tools = listOfNotNull(letter?.let { n -> ReadingTool("Open the letter", "reading_open", primary = true) { onOpenNote(n.id) } })
                        )
                    }
                    return
                }
            }
            val scene = remember(data) { KeepsakesScene(data) }
            val handle = rememberWorldHandle()
            fun openLetter(id: String) { if (Build.VERSION.SDK_INT >= 26) reading = "letter:$id" else onOpenNote(id) }
            val ready = data.capsules.firstOrNull { it.ready }
            val lookUp = lookUpAction()
            val waiting = data.capsules.count { !it.ready }
            val tea = rememberTeaTable(TeaHere(aside = ZuriSays.keepsakes(ready?.label), holdsPages = true))
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state, handle = handle, zuri = tea,
                card = WorldCard(
            slim = true,
                    title = "Keepsakes",
                    line = if (data.capsules.isEmpty()) "Write to a later you. It stays shut until the day you pick." else
                        "$waiting waiting for their day · ${data.capsules.size - waiting} ready to open.",
                    actions = listOfNotNull(
                        ready?.let { WorldAction("Open “${it.label}”", "world_open", primary = true) { openLetter(it.id) } },
                        journal.thisDay?.let { WorldAction("On this day", "world_on_this_day", Icons.Rounded.History, primary = ready == null) { reading = "day" } },
                        journal.lines?.let { WorldAction("Lines you kept", "world_lines", Icons.AutoMirrored.Rounded.MenuBook) { reading = "lines" } },
                        WorldAction("Seal something", "world_seal", Icons.Rounded.Add, primary = ready == null && journal.thisDay == null, onClick = state::openClassic),
                        if (data.capsules.isEmpty()) null else WorldAction("Give it a shake", "world_shake") { handle.act("shake") },
                        lookUp
                    )
                ),
                onTap = { tap ->
                    if (tap.kind == WorldTap.Kind.CAPSULE) {
                        val capsule = data.capsules.firstOrNull { it.id == tap.id }
                        if (capsule == null) state.openClassic() else if (capsule.ready) openLetter(capsule.id)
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
            val handle = rememberWorldHandle()
            val tea = rememberTeaTable(TeaHere(aside = ZuriSays.privacy(lock)))
            WorldPlace(
                name = place.name, scene = scene, aboveBar = false, onBack = onBack, menu = menu, state = state, handle = handle, zuri = tea,
                card = WorldCard(
            slim = true,
                    title = "Yours alone",
                    line = "Lock ${if (lock) "on" else "off"} · Hidden in recent apps ${if (shield) "on" else "off"}.",
                    actions = listOfNotNull(WorldAction("Change", "world_privacy", primary = true, onClick = state::openClassic), WorldAction("Throw the ball", "world_throw") { handle.act("throw") }, lookUpAction())
                ),
                onTap = { if (it.kind == WorldTap.Kind.GATE) state.openClassic() },
                classic = classic
            )
        }
    }
}
