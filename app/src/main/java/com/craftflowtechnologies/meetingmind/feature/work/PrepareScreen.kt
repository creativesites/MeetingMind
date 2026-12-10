package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Prepare as a full screen, the same design as the sheet ([AlivePrepareContent]). It reads the same [PrepPack];
 * every line opens its source; the agenda is labelled as a suggestion and is built only from open items. The
 * red Record button starts a recording of the same meeting. With nothing on record yet, it shows the first-meeting state.
 */
@Composable
fun PrepareScreen(
    target: PrepTarget,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    onRecordInto: (noteId: String, type: RecordingType, title: String) -> Unit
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
    var source by remember { mutableStateOf<SourceRef?>(null) }
    var recordPicker by remember { mutableStateOf(false) }
    val setStatus = rememberAlivePrepareStatusSetter()

    val headline = when (target) {
        is PrepTarget.Event -> target.event.title.ifBlank { "Meeting" }
        is PrepTarget.Entity -> pack?.title?.takeIf { it.isNotBlank() } ?: "Prepare"
    }
    val clock = when (target) {
        is PrepTarget.Event -> clockTimeOf(target.event.begin)
        is PrepTarget.Entity -> null
    }
    val notebookId = when (target) {
        is PrepTarget.Entity -> if (target.type == ContextType.PROJECT) target.id else null
        is PrepTarget.Event -> projectId
    }

    PrepareContent(
        target = target, headline = headline, clock = clock, pack = pack, material = material,
        onNavigateBack = onNavigateBack, onOpenMeeting = onOpenMeeting, onOpenNote = onOpenNote,
        onSource = { source = it }, onRecord = { recordPicker = true }, onSetStatus = setStatus,
        ownAgenda = { OwnAgendaSlot(target, headline, projectId, onOpenNote = onOpenNote) }
    )

    source?.let { s ->
        SourceSheet(
            source = s,
            onOpenInTranscript = { meetingId, at -> source = null; onOpenMeeting(meetingId, at) },
            onDismiss = { source = null }
        )
    }
    if (recordPicker) RecordTypeSheet(
        startsFor(settings.profile).filter { Workflows.isRecordable(it.type) },
        onPick = { type ->
            recordPicker = false
            viewModel.newNote(type, notebookId) { id -> onRecordInto(id, type, "${type.displayName} · $headline") }
        },
        onDismiss = { recordPicker = false }
    )
}

/**
 * The Prepare page without its data: the headline, the pack and the material. Stateless, so it can be shot in tests;
 * [PrepareScreen] reads the data and owns the source sheet and the record picker. The lines open their sources
 * through [onSource], which can play the moment. [clock] and [onOpenMeeting] are kept for the callers and the tests.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun PrepareContent(
    target: PrepTarget,
    headline: String,
    clock: String?,
    pack: PrepPack?,
    material: List<Note>,
    onNavigateBack: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    onSource: (SourceRef) -> Unit,
    onRecord: () -> Unit,
    onSetStatus: (ItemEntity, ItemStatus) -> Unit = { _, _ -> },
    ownAgenda: (@Composable () -> Unit)? = null
) {
    AlivePrepareContent(
        target = target,
        headline = headline,
        pack = pack,
        material = material,
        prose = null,
        isSheet = false,
        onBack = onNavigateBack,
        onOpenFull = null,
        onOpenLast = { last ->
            onSource(SourceRef(itemId = last.itemId, meetingId = last.meetingId, startMs = last.startMs, title = last.title, quote = last.quote))
        },
        onOpenItem = { itemId, meetingId -> onSource(SourceRef(itemId = itemId, meetingId = meetingId)) },
        onOpenNote = onOpenNote,
        onSetStatus = onSetStatus,
        onRecord = onRecord,
        ownAgenda = ownAgenda
    )
}

private fun clockTimeOf(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
