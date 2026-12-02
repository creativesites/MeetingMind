package com.craftflowtechnologies.meetingmind.feature.notes.ai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/**
 * Zuri in notes: one sheet for the AI actions that fit this note's space.
 * What Zuri writes lands as blocks the person can edit or remove; the integrator runs [onAction] and [onAsk].
 * [busyAction] is the tile currently running; its tile shows a progress indicator and the grid pauses.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteZuriSheet(
    menu: ZuriMenu,
    companionName: String,
    contextLine: String,
    onThisPhone: Boolean,
    busyAction: ZuriAction?,
    onAsk: (String) -> Unit,
    onAction: (ZuriAction) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = c.surface
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MM.space.xl)
                .padding(bottom = MM.space.xl)
                .navigationBarsPadding()
        ) {
            // Header: companion dot, name, context line, and where the AI runs.
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    Modifier
                        .padding(top = MM.space.xs)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(c.accent)
                )
                Column(Modifier.padding(start = MM.space.s).weight(1f)) {
                    Text(companionName, style = MM.type.bodyStrong, color = c.ink)
                    Text(contextLine, style = MM.type.caption, color = c.inkSecondary)
                }
                Surface(
                    shape = MM.radius.pill,
                    color = c.accentWash,
                    border = BorderStroke(MMSize.hairline, c.lineSoft)
                ) {
                    Text(
                        if (onThisPhone) "On this phone" else "Cloud",
                        style = MM.type.caption,
                        color = c.accent,
                        modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.xs)
                    )
                }
            }

            AskField(placeholder = menu.askHint, onAsk = onAsk)

            Text(
                menu.heading,
                style = MM.type.overline,
                color = c.inkMuted,
                modifier = Modifier.padding(top = MM.space.l, bottom = MM.space.s)
            )

            menu.first.chunked(2).forEach { pair ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MM.space.s)
                ) {
                    pair.forEach { tile ->
                        FirstTile(
                            tile = tile,
                            running = tile.action == busyAction,
                            enabled = busyAction == null,
                            modifier = Modifier.weight(1f),
                            onClick = { onAction(tile.action) }
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.size(MM.space.s))
            }

            if (menu.change.isNotEmpty()) {
                Text(
                    "Change this note",
                    style = MM.type.overline,
                    color = c.inkMuted,
                    modifier = Modifier.padding(top = MM.space.m, bottom = MM.space.s)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    menu.change.forEach { tile ->
                        Chip(
                            label = tile.label,
                            running = tile.action == busyAction,
                            enabled = busyAction == null,
                            onClick = { onAction(tile.action) }
                        )
                    }
                }
            }

            if (menu.across.isNotEmpty()) {
                Text(
                    "Across notes",
                    style = MM.type.overline,
                    color = c.inkMuted,
                    modifier = Modifier.padding(top = MM.space.m, bottom = MM.space.xs)
                )
                menu.across.forEach { row ->
                    AcrossRow(
                        row = row,
                        running = row.action == busyAction,
                        enabled = busyAction == null,
                        onClick = { onAction(row.action) }
                    )
                }
            }

            Text(
                "What $companionName writes lands as blocks you can edit or remove, with times back to the recording.",
                style = MM.type.caption,
                color = c.inkMuted,
                modifier = Modifier.padding(top = MM.space.l)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AskField(placeholder: String, onAsk: (String) -> Unit) {
    val c = MM.colors
    var question by remember { mutableStateOf("") }
    fun submit() {
        val trimmed = question.trim()
        if (trimmed.isNotEmpty()) onAsk(trimmed)
    }
    OutlinedTextField(
        value = question,
        onValueChange = { question = it },
        textStyle = MM.type.body,
        shape = MM.radius.card,
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
        keyboardActions = KeyboardActions(onSend = { submit() }),
        placeholder = { Text(placeholder, style = MM.type.body, color = c.inkMuted) },
        trailingIcon = {
            IconButton(
                onClick = ::submit,
                enabled = question.isNotBlank(),
                modifier = Modifier.heightIn(min = MMSize.minTouch).semantics { contentDescription = "Ask" }
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = if (question.isNotBlank()) c.accent else c.inkMuted,
                    modifier = Modifier.size(MMSize.iconSmall)
                )
            }
        },
        modifier = Modifier.fillMaxWidth().padding(top = MM.space.m).testTag("note_zuri_ask")
    )
}

@Composable
private fun FirstTile(
    tile: ZuriTile,
    running: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val c = MM.colors
    Surface(
        shape = MM.radius.card,
        color = c.surfaceRaised,
        border = BorderStroke(MMSize.hairline, c.lineSoft),
        modifier = modifier
            .heightIn(min = 88.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .testTag("note_zuri_tile_${tile.action.name}")
    ) {
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(MM.space.m)) {
            Column(verticalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(end = if (running) MM.space.l else 0.dp)) {
                Text(tile.label, style = MM.type.bodyStrong, color = if (enabled) c.ink else c.inkMuted)
                Text(tile.hint, style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs))
            }
            if (running) {
                CircularProgressIndicator(
                    color = c.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.align(Alignment.TopEnd).size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun Chip(label: String, running: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        shape = MM.radius.pill,
        color = c.surfaceRaised,
        border = BorderStroke(MMSize.hairline, c.line),
        modifier = Modifier
            .heightIn(min = MMSize.minTouch)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    ) {
        Row(
            Modifier.heightIn(min = MMSize.minTouch).padding(horizontal = MM.space.m),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MM.type.bodyStrong, color = if (enabled) c.ink else c.inkMuted)
            if (running) {
                CircularProgressIndicator(
                    color = c.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.padding(start = MM.space.s).size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun AcrossRow(row: ZuriRow, running: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.card)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(row.label, style = MM.type.bodyStrong, color = if (enabled) c.ink else c.inkMuted)
            Text(row.hint, style = MM.type.caption, color = c.inkSecondary)
        }
        if (running) {
            CircularProgressIndicator(
                color = c.accent,
                strokeWidth = 2.dp,
                modifier = Modifier.padding(start = MM.space.s).size(16.dp)
            )
        } else if (row.pro) {
            Surface(shape = MM.radius.pill, color = c.goldWash) {
                Text(
                    "PRO",
                    style = MM.type.caption,
                    color = c.goldInk,
                    modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.xs)
                )
            }
        }
    }
}
