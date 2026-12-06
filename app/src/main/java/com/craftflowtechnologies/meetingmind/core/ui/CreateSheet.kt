package com.craftflowtechnologies.meetingmind.core.ui

import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.OnAccent

enum class CreateAction { RECORD, NOTE, MEDIA, IMPORT, YOUTUBE }

/**
 * What the bar's New action opens. Record comes first and largest: it is still the thing people
 * reach for most, and it must stay one tap from the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateSheet(onPick: (CreateAction) -> Unit, onDismiss: () -> Unit) {
    // The navigation bar read from the app's window: inside the sheet's own window the insets can come
    // through as zero (3-button navigation on some phones), which drew the last line under the bar.
    val appNavBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        // Open all the way: half-open, the YouTube card and the last line sat under the navigation bar.
        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceBase,
        // The content pads for the navigation bar itself (below), so the sheet adds none.
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        val sheetNavBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 20.dp + maxOf(appNavBar, sheetNavBar))) {
            Text("Create", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink, letterSpacing = (-0.3).sp)
            Spacer(Modifier.height(14.dp))
            Surface(onClick = { onPick(CreateAction.RECORD) }, shape = RoundedCornerShape(20.dp), color = Accent, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = OnAccent.copy(alpha = 0.16f), modifier = Modifier.size(46.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Filled.Mic, contentDescription = null, tint = OnAccent, modifier = Modifier.size(22.dp)) }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Record", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = OnAccent)
                        Text("A meeting, sermon, lecture or thought", fontSize = 13.sp, color = OnAccent.copy(alpha = 0.72f))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // Equal heights: "Photos & video" wraps to two lines and made its tile taller than the others.
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                CreateTile("Write a note", Icons.Filled.EditNote, Modifier.weight(1f).fillMaxHeight()) { onPick(CreateAction.NOTE) }
                CreateTile("Photos & video", Icons.Filled.PhotoLibrary, Modifier.weight(1f).fillMaxHeight()) { onPick(CreateAction.MEDIA) }
                CreateTile("Import a file", Icons.Filled.FileUpload, Modifier.weight(1f).fillMaxHeight()) { onPick(CreateAction.IMPORT) }
            }
            Spacer(Modifier.height(10.dp))
            // Notes from a YouTube link: its own card, so it is never hidden behind "Import".
            YouTubeNotesCard(onClick = { onPick(CreateAction.YOUTUBE) }, modifier = Modifier.testTag("create_youtube"))
            Text(
                "Every recording gets its own note, so what you write and what was said stay together.",
                fontSize = 12.sp, color = InkMuted, modifier = Modifier.padding(top = 14.dp, start = 2.dp)
            )
        }
    }
}

@Composable
private fun CreateTile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(18.dp), color = SurfaceSunk, border = BorderStroke(1.dp, Line), modifier = modifier) {
        Column(Modifier.padding(vertical = 16.dp, horizontal = 12.dp)) {
            Icon(icon, contentDescription = null, tint = Accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(10.dp))
            Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = InkSecondary)
        }
    }
}
