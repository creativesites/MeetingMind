package com.craftflowtechnologies.meetingmind.feature.notes.editor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.AccentWash
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk

/**
 * "Take it with you": one sheet for getting a note, its transcript or both out of the app.
 * Pick what, then how. Copy is a single button; otherwise the person sends it to an app or saves a copy.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TakeItSheet(
    title: String,
    hasRecording: Boolean,
    hasAudioFile: Boolean,
    isPrivate: Boolean,
    busy: Boolean,
    initialWhat: TakeWhat = TakeWhat.NOTE,
    onCopy: (TakeWhat) -> Unit,
    onSave: (TakeWhat, TakeHow) -> Unit,
    onShare: (TakeWhat, TakeHow) -> Unit,
    onDismiss: () -> Unit
) {
    var what by remember { mutableStateOf(initialWhat) }
    var picked by remember { mutableStateOf<TakeHow?>(null) }
    val whats = TakeItOptions.whatsFor(hasRecording)
    val current = if (what in whats) what else TakeWhat.NOTE
    val formats = TakeItOptions.formatsFor(current, hasRecording, hasAudioFile, isPrivate)
    // Keep the chosen format when it still applies to the new kind; otherwise take the first one offered.
    val how = picked?.takeIf { it in formats } ?: formats.firstOrNull()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
            SheetTitle("Take it with you")
            Text(title, fontSize = 13.sp, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (whats.size > 1) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    whats.forEach { option ->
                        TakeChip(option.label, selected = option == current, modifier = Modifier.weight(1f)) { what = option }
                    }
                }
            }

            formats.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { option ->
                        FormatTile(option, selected = option == how, modifier = Modifier.weight(1f)) { picked = option }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            if (isPrivate) {
                Text(
                    "Private: stays out of Circles and pictures.",
                    fontSize = 12.sp, color = InkMuted, modifier = Modifier.padding(top = 14.dp)
                )
            }

            if (how == TakeHow.COPY) {
                TakeButton("Copy", primary = true, busy = busy, modifier = Modifier.padding(top = 20.dp)) { onCopy(current) }
            } else if (how != null) {
                TakeButton("Send to an app", primary = true, busy = busy, modifier = Modifier.padding(top = 20.dp)) { onShare(current, how) }
                TakeButton("Save a copy", primary = false, busy = busy, modifier = Modifier.padding(top = 10.dp)) { onSave(current, how) }
            }
        }
    }
}

/** A segmented choice for the kind of take. Tall enough to tap comfortably. */
@Composable
private fun TakeChip(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) AccentWash else SurfaceSunk
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
            Text(
                label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                color = if (selected) Accent else InkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** One format: its label and a short line about it. The chosen tile is washed in the accent colour. */
@Composable
private fun FormatTile(how: TakeHow, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        modifier = modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) AccentWash else SurfaceSunk
    ) {
        Column(Modifier.heightIn(min = 72.dp).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(how.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Accent else Ink)
            Text(TakeItOptions.subtitle(how), fontSize = 12.sp, color = InkMuted)
        }
    }
}

/** A full-width action. [primary] is the accent fill; otherwise an outline. Shows a spinner and disables while [busy]. */
@Composable
private fun TakeButton(label: String, primary: Boolean, busy: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(50),
        color = if (primary) Accent else SurfaceBase,
        border = if (primary) null else BorderStroke(1.dp, Line),
        modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)
    ) {
        Row(
            Modifier.padding(vertical = 14.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = if (primary) OnInk else Ink)
                Spacer(Modifier.width(8.dp))
            }
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (primary) OnInk else Ink)
        }
    }
}
