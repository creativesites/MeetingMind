package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import com.craftflowtechnologies.meetingmind.core.work.PrepProse
import com.craftflowtechnologies.meetingmind.core.work.PulseEvent
import com.craftflowtechnologies.meetingmind.core.work.SavedAnswer
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.launch

/** What to prepare for: a calendar event, or a person, organisation or project. */
sealed interface PrepTarget {
    data class Event(val event: PulseEvent) : PrepTarget
    data class Entity(val type: ContextType, val id: String) : PrepTarget
}

/**
 * Prepare (docs/PLAN_PROFESSIONAL.md D5.4): last time, what's still open, what you owe and are owed, and a suggested
 * agenda. All from the database, so it works with no model. The sheet and the full screen render the same design
 * ([AlivePrepareContent]); the sheet is tall and closes with a cross. Every line opens the moment it came from.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrepareSheet(
    target: PrepTarget,
    viewModel: WorkViewModel,
    onOpenMeeting: (String, Long?) -> Unit,
    onDismiss: () -> Unit,
    /** Opens the full Prepare screen for the same target; the peek is then dismissed. Null hides the link. */
    onOpenFull: (() -> Unit)? = null,
    /**
     * Records a new note for the meeting, the same way the full screen does. Null: the red Record button opens
     * [onOpenFull] instead, or is hidden when there is no full screen either.
     */
    onRecordInto: ((noteId: String, type: RecordingType, title: String) -> Unit)? = null,
    /** Opens a note listed under the meeting's materials. Null: the materials can't be tapped. */
    onOpenNote: ((String) -> Unit)? = null
) {
    val settings by viewModel.settings.collectAsState()
    val pack by produceState<PrepPack?>(null, target) {
        value = when (target) {
            is PrepTarget.Event -> viewModel.prepare.forEvent(target.event)
            is PrepTarget.Entity -> viewModel.prepare.forEntity(target.type, target.id)
        }
    }
    val projectId by produceState<String?>(null, target) {
        value = when (target) {
            is PrepTarget.Entity -> if (target.type == ContextType.PROJECT) target.id else null
            is PrepTarget.Event -> viewModel.context.resolveEvent(target.event).projectId
        }
    }
    val materialFlow = remember(target, projectId) { alivePrepareMaterialFlow(viewModel, target, projectId) }
    val material by materialFlow.collectAsState(initial = emptyList())
    // The model's optional prose: one line about last time, each citing its evidence.
    val proseScope by produceState<com.craftflowtechnologies.meetingmind.core.work.PackScope?>(null, target) {
        value = when (target) {
            is PrepTarget.Entity -> com.craftflowtechnologies.meetingmind.core.work.PackScope.Entity(target.type, target.id)
            is PrepTarget.Event -> viewModel.context.resolveEvent(target.event).let { ref ->
                ref.projectId?.let { com.craftflowtechnologies.meetingmind.core.work.PackScope.Entity(ContextType.PROJECT, it) }
                    ?: ref.ids.firstOrNull()?.let { com.craftflowtechnologies.meetingmind.core.work.PackScope.Entity(ContextType.PERSON, it) }
            }
        }
    }
    val prose by produceState<PrepProse?>(null, pack, proseScope) {
        val p = pack; val sc = proseScope
        if (p != null && sc != null) value = viewModel.prepareWriter.write(sc, p)
    }
    val scope = rememberCoroutineScope()
    fun open(itemId: String?) { if (itemId != null) scope.launch { viewModel.evidenceOf(itemId)?.let { (m, at) -> onDismiss(); onOpenMeeting(m, at) } } }
    val setStatus = rememberAlivePrepareStatusSetter()
    var recordPicker by remember { mutableStateOf(false) }
    val openRecord: () -> Unit = { recordPicker = true }
    val record: (() -> Unit)? = if (onRecordInto != null) openRecord else onOpenFull
    val notebookId = (target as? PrepTarget.Entity)?.takeIf { it.type == ContextType.PROJECT }?.id ?: projectId
    val headline = alivePrepareHeadline(target, pack)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val height = LocalConfiguration.current.screenHeightDp.dp * 0.92f
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MM.colors.surface) {
        Box(Modifier.fillMaxWidth().height(height)) {
            PrepareSheetContent(
                pack = pack, prose = prose, onOpenFull = onOpenFull, onDismiss = onDismiss,
                onOpenMeeting = onOpenMeeting, open = { itemId -> open(itemId) },
                target = target, material = material, onRecord = record, onSetStatus = setStatus,
                onOpenNote = onOpenNote?.let { openNote -> { id: String -> onDismiss(); openNote(id) } },
                ownAgenda = { OwnAgendaSlot(target, headline, projectId, onOpenNote = { id -> onDismiss(); onOpenNote?.invoke(id) }) }
            )
        }
    }
    if (recordPicker && onRecordInto != null) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type ->
            recordPicker = false
            viewModel.newNote(type, notebookId) { id -> onRecordInto(id, type, "${type.displayName} · $headline") }
        },
        onDismiss = { recordPicker = false }
    )
}

/**
 * The Prepare sheet without its data: the shared design ([AlivePrepareContent]) in sheet mode. Stateless, so it can be
 * shot in tests; [PrepareSheet] loads the pack and the prose, and owns the sheet.
 */
@Composable
internal fun PrepareSheetContent(
    pack: PrepPack?,
    prose: PrepProse?,
    onOpenFull: (() -> Unit)?,
    onDismiss: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    open: (String?) -> Unit,
    target: PrepTarget? = null,
    material: List<Note> = emptyList(),
    onRecord: (() -> Unit)? = null,
    onSetStatus: (ItemEntity, ItemStatus) -> Unit = { _, _ -> },
    onOpenNote: ((String) -> Unit)? = null,
    ownAgenda: (@Composable () -> Unit)? = null
) {
    val fullScreen: (() -> Unit)? = onOpenFull?.let { full -> { onDismiss(); full() } }
    AlivePrepareContent(
        target = target,
        headline = alivePrepareHeadline(target, pack),
        pack = pack,
        material = material,
        prose = prose,
        isSheet = true,
        onBack = onDismiss,
        onOpenFull = fullScreen,
        onOpenLast = { last -> onDismiss(); onOpenMeeting(last.meetingId, last.startMs) },
        onOpenItem = { itemId, _ -> open(itemId) },
        onOpenNote = onOpenNote,
        onSetStatus = onSetStatus,
        onRecord = onRecord,
        ownAgenda = ownAgenda
    )
}

/** The headline: the event's title, else the pack's title, else a plain "Prepare". */
private fun alivePrepareHeadline(target: PrepTarget?, pack: PrepPack?): String =
    (target as? PrepTarget.Event)?.event?.title?.ifBlank { "Meeting" }
        ?: pack?.title?.ifBlank { null }
        ?: "Prepare"

/** A saved-filter chip's answer: specific lines, each opening its evidence. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedAnswerSheet(answer: SavedAnswer?, title: String, viewModel: WorkViewModel, onOpenMeeting: (String, Long?) -> Unit, onOpenPerson: (String) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 12.dp).testTag("saved_answer")) {
            Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Ink, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            when {
                answer == null -> Unit
                answer.lines.isEmpty() -> EmptyLine("Nothing here right now.")
                else -> LazyColumn {
                    items(answer.lines.size) { i ->
                        val line = answer.lines[i]
                        Column(Modifier.fillMaxWidth().clickable {
                            scope.launch {
                                val ev = line.itemId?.let { viewModel.evidenceOf(it) }
                                if (ev != null) { onDismiss(); onOpenMeeting(ev.first, ev.second) } else line.personId?.let { onDismiss(); onOpenPerson(it) }
                            }
                        }.padding(horizontal = 20.dp, vertical = 7.dp)) {
                            Text(line.text, fontSize = 15.sp, color = Ink, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            line.detail?.let { Text(it, fontSize = 12.sp, color = InkMuted) }
                        }
                    }
                }
            }
        }
    }
}

/** The four saved filters as chips, for the Work space and context pages. */
@Composable
fun SavedFilterRow(onPick: (com.craftflowtechnologies.meetingmind.core.work.SavedFilter) -> Unit) {
    androidx.compose.foundation.lazy.LazyRow(
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 12.dp).testTag("saved_filters")
    ) {
        items(com.craftflowtechnologies.meetingmind.core.work.SavedFilter.entries) { f -> Chip(f.label, false, Ink) { onPick(f) } }
    }
}

/** "Prepare" on a note made from a calendar event, built from the note's own record of the event. */
@Composable
fun NotePrepareRow(title: String, metadata: Map<String, String>, onOpenMeeting: (String, Long?) -> Unit) {
    val key = metadata[com.craftflowtechnologies.meetingmind.core.repository.NoteRepository.CALENDAR_EVENT_KEY] ?: return
    val activity = androidx.compose.ui.platform.LocalContext.current as? androidx.activity.ComponentActivity ?: return
    val work: WorkViewModel = androidx.lifecycle.viewmodel.compose.viewModel(viewModelStoreOwner = activity)
    var open by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    val begin = metadata["eventStart"]?.toLongOrNull() ?: 0L
    val event = PulseEvent(
        key, title, begin, metadata["eventEnd"]?.toLongOrNull() ?: begin,
        people = metadata["participants"]?.split(", ")?.filter { it.isNotBlank() }.orEmpty(),
        emails = metadata[com.craftflowtechnologies.meetingmind.core.work.WorkPeople.ATTENDEE_EMAILS]
            ?.let { runCatching { org.json.JSONObject(it).let { o -> o.keys().asSequence().map { k -> o.optString(k) }.toList() } }.getOrNull() }.orEmpty()
    )
    Row(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) { Pill("Prepare", onClick = { open = true }) }
    if (open) PrepareSheet(PrepTarget.Event(event), work, onOpenMeeting, onDismiss = { open = false })
}
