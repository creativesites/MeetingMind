package com.craftflowtechnologies.meetingmind.feature.faith.sermons

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.ai.faith.SermonShape
import com.craftflowtechnologies.meetingmind.ai.scene.Scene
import com.craftflowtechnologies.meetingmind.ai.scene.SceneBuilder
import com.craftflowtechnologies.meetingmind.ai.scene.SemanticActivity
import com.craftflowtechnologies.meetingmind.core.faith.SermonGroupBy
import com.craftflowtechnologies.meetingmind.core.faith.SermonRecord
import com.craftflowtechnologies.meetingmind.core.faith.SermonShelf
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldAction
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldCard
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldPlace
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.text.DateFormat
import java.util.Date

private fun day(ms: Long): String = DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

/** The service as one strip of colour, first part on the left. */
@Composable
fun ServiceBand(shares: List<Pair<Int, Float>>, modifier: Modifier = Modifier) {
    if (shares.isEmpty()) return
    Row(modifier.fillMaxWidth().height(MM.space.s).clip(CircleShape).clearAndSetSemantics {}) {
        shares.forEach { (colour, share) -> Box(Modifier.weight(share.coerceAtLeast(.004f)).height(MM.space.s).background(Color(colour or OPAQUE))) }
    }
}

private const val OPAQUE = 0xFF000000.toInt()

/**
 * Sermons, as a church: each of the latest is a window. The card under it records a new one, and
 * "All sermons" is the whole library by church, gathering, preacher, series or book.
 */
@Composable
fun SermonsScreen(viewModel: SermonsViewModel, onRecord: () -> Unit, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) { viewModel.refresh() }
    val scene = remember(state.sermons) { churchScene(state.sermons) }
    val latest = state.sermons.firstOrNull()?.entry
    val count = state.sermons.size
    WorldPlace(
        name = "faith_church", scene = scene, aboveBar = false, onBack = onBack,
        card = WorldCard(
            title = when { !state.loaded -> "Sermons"; count == 0 -> "No sermons yet"; count == 1 -> "1 sermon, kept" else -> "$count sermons, kept" },
            line = latest?.let { "Latest: ${it.title}, ${day(it.heldAt)}. Tap a window to open it." } ?: "Record one, and it gets a window here.",
            actions = listOf(WorldAction("Record a sermon", "sermons_record", Icons.Rounded.Mic, primary = true, onClick = onRecord)),
            everything = "All sermons"
        ),
        onTap = { if (it.kind == WorldTap.Kind.WINDOW) onOpen(it.id) }
    ) {
        SermonList(viewModel, state, onRecord, onOpen, onBack)
    }
}

/** The library as a list: what a phone that can't draw the church shows, and what "All sermons" opens. */
@Composable
internal fun SermonList(viewModel: SermonsViewModel, state: SermonsState, onRecord: () -> Unit, onOpen: (String) -> Unit, onBack: () -> Unit) {
    val c = MM.colors
    var by by rememberSaveable { mutableStateOf(SermonGroupBy.CHURCH) }
    var query by rememberSaveable { mutableStateOf("") }
    var learned by remember { mutableStateOf<String?>(null) }
    val records = state.sermons.associateBy { it.entry.noteId }
    val groups = SermonShelf.group(SermonShelf.search(state.sermons.map { it.entry }, query), by)
    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().testTag("sermon_list"),
        contentPadding = PaddingValues(MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.inkSecondary) }
                Text("Sermons", style = MM.type.title, color = c.ink, modifier = Modifier.semantics { heading() })
            }
        }
        item { PrimaryButton("Record a sermon", onRecord, Modifier.fillMaxWidth(), leadingIcon = Icons.Rounded.Mic) }
        item {
            OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("A word, a verse, a preacher") }, modifier = Modifier.fillMaxWidth().testTag("sermon_search"))
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                SermonGroupBy.entries.forEach { g -> MMChip(g.title, selected = by == g, onClick = { by = g }) }
            }
        }
        if (state.loaded && state.sermons.isEmpty()) item { Text("Nothing kept yet. Your first recording appears here.", style = MM.type.secondary, color = c.inkSecondary) }
        else if (state.loaded && groups.isEmpty()) item { Text("Nothing matches that.", style = MM.type.secondary, color = c.inkSecondary) }
        groups.forEach { group ->
            item(key = "group_${group.name}") {
                Row(Modifier.fillMaxWidth().padding(top = MM.space.m), verticalAlignment = Alignment.CenterVertically) {
                    Text(group.name, style = MM.type.heading, color = c.ink, modifier = Modifier.weight(1f).semantics { heading() })
                    if (by == SermonGroupBy.CHURCH && group.name != by.none) TextButton(onClick = { learned = group.name }) { Text("What it has learned") }
                }
            }
            items(group.sermons, key = { it.noteId }) { e ->
                Surface(onClick = { onOpen(e.noteId) }, shape = MM.radius.card, color = c.surface, modifier = Modifier.fillMaxWidth().testTag("sermon_${e.noteId}")) {
                    Column(Modifier.padding(MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        Text(e.title, style = MM.type.bodyStrong, color = c.ink)
                        Text(listOf(e.reference, e.preacher, e.gathering, day(e.heldAt)).filter { it.isNotBlank() }.joinToString(" · "), style = MM.type.caption, color = c.inkSecondary)
                        ServiceBand(bandShares(records[e.noteId]?.scenes))
                    }
                }
            }
        }
    }
    learned?.let { church -> LearnedDialog(viewModel, church) { learned = null } }
}

/** What the app knows about one church, all of it the person's to change or forget. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LearnedDialog(viewModel: SermonsViewModel, church: String, onDone: () -> Unit) {
    val profile = remember(church) { viewModel.profile(church) }
    var shape by remember { mutableStateOf(profile.choices.shape) }
    var names by remember { mutableStateOf(profile.choices.names) }
    var use by remember { mutableStateOf(!profile.choices.forgotten) }
    val c = MM.colors
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(church) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text("Read from ${if (profile.sermons == 1) "1 sermon" else "${profile.sermons} sermons"} kept here.", style = MM.type.caption, color = c.inkMuted)
                listOf("Gatherings" to profile.gatherings, "Preachers" to profile.preachers, "Languages" to profile.languages)
                    .filter { it.second.isNotEmpty() }.forEach { (label, values) -> Text("$label: ${values.joinToString()}", style = MM.type.secondary, color = c.ink) }
                Text(profile.usualShape?.let { "Usually preached: ${it.title.lowercase()}" } ?: "No usual way of preaching yet.", style = MM.type.secondary, color = c.ink)
                Text("Lay its sermons out", style = MM.type.bodyStrong, color = c.ink)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    MMChip("However each is preached", selected = shape == null, onClick = { shape = null })
                    SermonShape.entries.forEach { s -> MMChip(s.title, selected = shape == s, onClick = { shape = s }) }
                }
                OutlinedTextField(names, { names = it }, label = { Text("Names and words to spell right") }, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Use this when writing notes", style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
                    Switch(checked = use, onCheckedChange = { use = it })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                viewModel.choose(church, com.craftflowtechnologies.meetingmind.core.faith.ChurchChoices(shape, names, forgotten = !use)); onDone()
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

/** One sermon: what it was, how the service went, and what to do with it. */
@Composable
fun SermonPageScreen(
    viewModel: SermonsViewModel,
    noteId: String,
    onReadNotes: (String) -> Unit,
    onListen: (meetingId: String, atMs: Long?) -> Unit,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(noteId) { viewModel.refresh() }
    val record = state.sermons.firstOrNull { it.entry.noteId == noteId }
    var details by remember { mutableStateOf(false) }
    val c = MM.colors
    LazyColumn(
        Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().testTag("sermon_page"),
        contentPadding = PaddingValues(MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.inkSecondary) }
                Icon(Icons.Rounded.Church, null, tint = c.accent, modifier = Modifier.padding(end = MM.space.s))
                Text("Sermon", style = MM.type.title, color = c.ink)
            }
        }
        if (record == null) {
            item { Text(if (state.loaded) "This sermon is no longer here." else "Opening…", style = MM.type.secondary, color = c.inkSecondary) }
            return@LazyColumn
        }
        val e = record.entry
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Text(e.title, style = MM.type.heading, color = c.ink, modifier = Modifier.semantics { heading() })
                Text(listOf(e.reference, e.preacher, e.church, e.gathering, day(e.heldAt)).filter { it.isNotBlank() }.joinToString(" · "), style = MM.type.secondary, color = c.inkSecondary)
                if (e.languages.isNotEmpty()) Text(e.languages.joinToString(" and "), style = MM.type.caption, color = c.inkMuted)
                e.shape?.let { Text("Laid out as: ${it.title.lowercase()}", style = MM.type.caption, color = c.inkMuted) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                PrimaryButton("Read the notes", { onReadNotes(noteId) }, Modifier.fillMaxWidth())
                record.meetingId?.let { id -> SecondaryButton("Listen and see every word", { onListen(id, null) }, Modifier.fillMaxWidth()) }
                TextButton(onClick = { details = true }) { Text("Church, preacher and series") }
            }
        }
        val scenes = record.scenes?.scenes.orEmpty()
        if (scenes.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Text("How the service went", style = MM.type.heading, color = c.ink, modifier = Modifier.padding(top = MM.space.m).semantics { heading() })
                    ServiceBand(bandShares(record.scenes))
                    Text("Tap a part to say what it really was.", style = MM.type.caption, color = c.inkMuted)
                }
            }
            items(scenes, key = { it.startMs }) { scene -> PartRow(viewModel, record, scene, onListen) }
            if (scenes.any { it.labelledBy == Scene.BY_PERSON }) item {
                PrimaryButton(
                    if (state.writing) "Writing…" else "Write the notes again", { viewModel.writeAgain(record) },
                    Modifier.fillMaxWidth().testTag("sermon_write_again"), enabled = !state.writing
                )
            }
        }
        state.message?.let { item { Text(it, style = MM.type.secondary, color = c.ink) } }
    }
    if (details && record != null) DetailsDialog(record, onSave = { church, gathering, preacher, series ->
        viewModel.setDetails(noteId, church, gathering, preacher, series); details = false
    }, onDismiss = { details = false })
}

@Composable
private fun PartRow(viewModel: SermonsViewModel, record: SermonRecord, scene: Scene, onListen: (String, Long?) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    val c = MM.colors
    Surface(onClick = { picking = true }, shape = MM.radius.card, color = c.surface, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(MM.space.m), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Box(Modifier.size(MM.space.m).clip(CircleShape).background(Color(partColour(scene.activity) or OPAQUE)))
            Column(Modifier.weight(1f)) {
                Text(listOfNotNull(partName(scene.activity), scene.label).distinct().joinToString(": "), style = MM.type.bodyStrong, color = c.ink)
                val minutes = maxOf(1, (scene.durationMs + 30_000) / 60_000)
                Text((listOf("$minutes min") + scene.languages).joinToString(" · "), style = MM.type.caption, color = c.inkSecondary)
                if (unsure(scene)) Text("Not sure about this one. Is it right?", style = MM.type.caption, color = c.accent)
            }
            record.meetingId?.let { id -> TextButton(onClick = { onListen(id, scene.startMs) }) { Text(SceneBuilder.mmss(scene.startMs)) } }
            DropdownMenu(expanded = picking, onDismissRequest = { picking = false }) {
                SERVICE_KINDS.forEach { kind: SemanticActivity ->
                    DropdownMenuItem(
                        text = { Text(partName(kind) + if (kind == scene.activity) " (yes)" else "") },
                        onClick = { picking = false; viewModel.say(record, scene.startMs, kind) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailsDialog(record: SermonRecord, onSave: (String, String, String, String) -> Unit, onDismiss: () -> Unit) {
    var church by remember { mutableStateOf(record.entry.church) }
    var gathering by remember { mutableStateOf(record.entry.gathering) }
    var preacher by remember { mutableStateOf(record.entry.preacher) }
    var series by remember { mutableStateOf(record.entry.series) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Where this was") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                OutlinedTextField(church, { church = it }, singleLine = true, label = { Text("Church or event") })
                OutlinedTextField(gathering, { gathering = it }, singleLine = true, label = { Text("Gathering") })
                OutlinedTextField(preacher, { preacher = it }, singleLine = true, label = { Text("Preacher") })
                OutlinedTextField(series, { series = it }, singleLine = true, label = { Text("Series") })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(church, gathering, preacher, series) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
