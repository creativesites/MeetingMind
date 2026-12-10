package com.craftflowtechnologies.meetingmind.feature.work.drop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.work.DropProject
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.ScreenHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.ClipboardPaste
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** "Drop it in": paste or share a messy pile, split it into pieces, review, file (or undo). */
@Composable
fun DropItInScreen(viewModel: DropItInViewModel, onNavigateBack: () -> Unit, projectId: String? = null) {
    val state by viewModel.state.collectAsState()
    // Opened from a project: the paste is read against what is already in it.
    androidx.compose.runtime.LaunchedEffect(projectId) { viewModel.readAgainst(projectId) }
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxSize()
            .background(MM.colors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MM.space.l, vertical = MM.space.s),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        ScreenHeader(
            title = if (state.inHand != null) "Hand it to Zuri" else "Drop it in",
            leading = {
                Text(
                    "Back", style = MM.type.bodyStrong, color = MM.colors.accent,
                    modifier = Modifier.heightIn(min = MMSize.minTouch).clickable(onClick = onNavigateBack).padding(vertical = MM.space.s)
                )
            }
        )
        Text(
            DropCopy.lead(state.inHand?.name),
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
        if (state.step == DropStep.IDLE) state.notice?.let { Text(it, style = MM.type.caption, color = MM.colors.inkSecondary) }
        when (state.step) {
            DropStep.IDLE -> PasteStep(
                text = state.text,
                projectCount = state.projects.size,
                onText = viewModel::setText,
                onPaste = { ClipboardPaste.text(context)?.let(viewModel::setText) },
                onSplit = viewModel::split
            )
            DropStep.READING -> ReadingStep(words = state.text.trim().split(Regex("\\s+")).size)
            DropStep.REVIEW -> ReviewStep(
                pieces = state.pieces,
                selected = state.selected,
                projects = state.projects,
                notice = state.notice,
                summary = state.summary,
                question = state.question,
                inHand = state.inHand,
                dropped = state.dropped.map { it.reason },
                freeLeft = state.freeLeft,
                filedAtOnce = state.filedAtOnce,
                onUndo = viewModel::undo,
                onToggle = viewModel::toggle,
                onProject = viewModel::setProject,
                onFile = viewModel::file,
                onOneNote = viewModel::keepAsOneNote,
                onStartOver = viewModel::backToPaste
            )
            DropStep.DONE -> DoneStep(filed = state.filed, handled = state.filedAtOnce > 0, pagesUpdated = state.pagesUpdated, skipped = state.skipped.map { it.reason }, onUndo = viewModel::undo, onDone = onNavigateBack)
            DropStep.UNDONE -> UndoneStep(onDone = onNavigateBack)
        }
    }
}

@Composable
private fun PasteStep(
    text: String,
    projectCount: Int,
    onText: (String) -> Unit,
    onPaste: () -> Unit,
    onSplit: () -> Unit
) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 220.dp)
            .clip(MM.radius.card)
            .background(MM.colors.surfaceSunk)
            .padding(MM.space.m)
    ) {
        if (text.isEmpty()) {
            Text(
                "Output from another AI tool, a chat log, an email, meeting notes. Paste it here.",
                style = MM.type.body, color = MM.colors.inkMuted
            )
        }
        BasicTextField(
            value = text,
            onValueChange = onText,
            textStyle = MM.type.body.copy(color = MM.colors.ink),
            cursorBrush = SolidColor(MM.colors.accent),
            modifier = Modifier.fillMaxWidth().heightIn(min = 200.dp)
        )
    }
    Text(
        if (projectCount == 0) "Pieces will go to your Work inbox." else "Pieces can go to $projectCount ${if (projectCount == 1) "project" else "projects"}. Confidential projects stay on your phone.",
        style = MM.type.caption, color = MM.colors.inkSecondary
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        SecondaryButton("Paste from clipboard", onPaste, Modifier.weight(1f))
        PrimaryButton("Make sense of it", onSplit, Modifier.weight(1f), enabled = text.isNotBlank())
    }
}

@Composable
private fun ReadingStep(words: Int) {
    Column(Modifier.fillMaxWidth().padding(vertical = MM.space.xl), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
        CircularProgressIndicator(color = MM.colors.accent)
        Text(
            "Reading $words words against what you already have. Finding the notes, tasks and decisions in it.",
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
    }
}

@Composable
private fun ReviewStep(
    pieces: List<Change>,
    selected: Set<String>,
    projects: List<DropProject>,
    notice: String?,
    summary: String?,
    question: String?,
    inHand: DropProject?,
    dropped: List<String>,
    freeLeft: Int?,
    filedAtOnce: Int = 0,
    onUndo: () -> Unit = {},
    onToggle: (String) -> Unit,
    onProject: (String, String?) -> Unit,
    onFile: () -> Unit,
    onOneNote: () -> Unit,
    onStartOver: () -> Unit
) {
    val names = projects.associate { it.id to it.name }
    val chosen = pieces.count { it.id in selected }
    if (filedAtOnce > 0) {
        Column(
            Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.accentWash).padding(MM.space.m).testTag("drop_handled"),
            verticalArrangement = Arrangement.spacedBy(MM.space.xs)
        ) {
            Text("Filed $filedAtOnce new ${if (filedAtOnce == 1) "thing" else "things"}", style = MM.type.bodyStrong, color = MM.colors.ink)
            Text(DropItInViewModel.HANDLED, style = MM.type.secondary, color = MM.colors.inkSecondary)
            Text("Undo", style = MM.type.bodyStrong, color = MM.colors.accent, modifier = Modifier.clickable(onClick = onUndo).testTag("drop_handled_undo"))
        }
    }
    if (pieces.isEmpty() && filedAtOnce > 0) {
        // Everything that could be filed is filed; only Zuri's question is left on the screen.
    } else if (pieces.isEmpty()) {
        Text("Nothing to file from that. Keep it as one note instead, or start over.", style = MM.type.body, color = MM.colors.ink)
    } else {
        Text("Here is what I made of it", style = MM.type.title, color = MM.colors.ink)
        summary?.let { Text(it, style = MM.type.body, color = MM.colors.ink) }
        Text(
            if (filedAtOnce > 0) DropRows.countLine(pieces) + ". " + DropItInViewModel.HANDLED_REST
            else DropRows.countLine(pieces) + ". Untick anything that is wrong, then file. Nothing changes until you do.",
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
    }
    question?.let { q ->
        Column(
            Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.accentWash).padding(MM.space.m).testTag("drop_question"),
            verticalArrangement = Arrangement.spacedBy(MM.space.xs)
        ) {
            Text("ONE THING I WAS NOT SURE ABOUT", style = MM.type.overline, color = MM.colors.accent)
            Text(q, style = MM.type.body, color = MM.colors.ink)
        }
    }
    notice?.let { Text(it, style = MM.type.caption, color = MM.colors.inkSecondary) }
    freeLeft?.let { Text("Free plan: $it ${if (it == 1) "paste" else "pastes"} left this month.", style = MM.type.caption, color = MM.colors.inkSecondary) }

    val (updates, fresh) = pieces.partition(DropRows::isUpdate)
    fresh.groupBy { DropRows.projectOf(it) }.forEach { (projectId, group) ->
        Text(
            (projectId?.let { names[it] } ?: "No project").uppercase(),
            style = MM.type.overline, color = MM.colors.inkSecondary
        )
        group.forEach { change ->
            PieceRow(
                change = change,
                checked = change.id in selected,
                whereLabel = projectId?.let { names[it] } ?: "No project",
                projects = projects,
                allowNone = change !is Change.CreateItem,
                onToggle = { onToggle(change.id) },
                onProject = { onProject(change.id, it) }
            )
        }
    }
    if (updates.isNotEmpty()) {
        Text(
            "UPDATES TO WHAT IS ALREADY IN ${(inHand?.name ?: "the project").uppercase()}",
            style = MM.type.overline, color = MM.colors.inkSecondary
        )
        updates.forEach { change ->
            PieceRow(
                change = change,
                checked = change.id in selected,
                whereLabel = null,
                projects = projects,
                allowNone = false,
                onToggle = { onToggle(change.id) },
                onProject = {}
            )
        }
    }

    if (dropped.isNotEmpty()) {
        Text(
            "${dropped.size} ${if (dropped.size == 1) "piece was" else "pieces were"} left out. ${dropped.first()}",
            style = MM.type.caption, color = MM.colors.inkSecondary
        )
    }

    PrimaryButton(
        if (chosen == 1) "File 1 piece" else "File $chosen pieces",
        onFile, Modifier.fillMaxWidth(), enabled = chosen > 0
    )
    SecondaryButton("Keep it as one note instead", onOneNote, Modifier.fillMaxWidth())
    Text(
        "Start over", style = MM.type.bodyStrong, color = MM.colors.accent,
        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).clickable(onClick = onStartOver).padding(vertical = MM.space.s)
    )
}

@Composable
private fun PieceRow(
    change: Change,
    checked: Boolean,
    /** The project a new piece goes to. Null for an update, which stays where its row is. */
    whereLabel: String?,
    projects: List<DropProject>,
    allowNone: Boolean,
    onToggle: () -> Unit,
    onProject: (String?) -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.card)
            .background(MM.colors.surface)
            .clickable(onClick = onToggle)
            .padding(horizontal = MM.space.m, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (checked) MM.colors.accent else MM.colors.surface)
                .then(if (checked) Modifier else Modifier.border(MMSize.hairline, MM.colors.line, RoundedCornerShape(8.dp))),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Icon(Icons.Filled.Check, null, tint = MM.colors.onAccent, modifier = Modifier.size(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(DropRows.kindLabel(change), style = MM.type.overline, color = MM.colors.inkSecondary, maxLines = 1)
            Text(DropRows.titleOf(change), style = MM.type.body, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (whereLabel != null) Box {
            Text(
                whereLabel, style = MM.type.caption, color = MM.colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clip(MM.radius.pill).background(MM.colors.accentWash).clickable { menu = true }.padding(horizontal = MM.space.s, vertical = MM.space.xs)
            )
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                if (allowNone) {
                    DropdownMenuItem(text = { Text("No project", style = MM.type.body) }, onClick = { menu = false; onProject(null) })
                }
                projects.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name, style = MM.type.body) }, onClick = { menu = false; onProject(p.id) })
                }
            }
        }
    }
}

@Composable
private fun DoneStep(filed: Int, handled: Boolean = false, pagesUpdated: Int, skipped: List<String>, onUndo: () -> Unit, onDone: () -> Unit) {
    Text("Filed $filed ${if (filed == 1) "piece" else "pieces"}", style = MM.type.title, color = MM.colors.ink)
    if (handled) Text(DropItInViewModel.HANDLED, style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.testTag("drop_handled_done"))
    if (pagesUpdated > 0) {
        Text(
            "Brought $pagesUpdated project ${if (pagesUpdated == 1) "page" else "pages"} up to date.",
            style = MM.type.body, color = MM.colors.ink, modifier = Modifier.testTag("drop_pages_updated")
        )
    }
    Text(
        "Undo puts every piece back the way it was.",
        style = MM.type.secondary, color = MM.colors.inkSecondary
    )
    if (skipped.isNotEmpty()) {
        Text("${skipped.size} ${if (skipped.size == 1) "piece was" else "pieces were"} not filed. ${skipped.first()}", style = MM.type.caption, color = MM.colors.inkSecondary)
    }
    SecondaryButton("Undo", onUndo, Modifier.fillMaxWidth())
    PrimaryButton("Done", onDone, Modifier.fillMaxWidth())
}

@Composable
private fun UndoneStep(onDone: () -> Unit) {
    Text("Undone. Nothing was filed.", style = MM.type.title, color = MM.colors.ink)
    PrimaryButton("Done", onDone, Modifier.fillMaxWidth())
}

/** The words of the paste screen that depend on where it was opened from. */
object DropCopy {
    fun lead(projectName: String?): String =
        if (projectName == null) "Paste it, share it, forget it. I'll put each piece where it belongs."
        else "Paste anything. I read it against what is already in $projectName, add to what is there, and put each new part where it belongs."
}
