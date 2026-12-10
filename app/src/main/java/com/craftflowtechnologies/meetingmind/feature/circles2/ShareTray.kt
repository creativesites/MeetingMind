package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.ShareKind
import com.craftflowtechnologies.meetingmind.core.circles2.shareKindOf
import com.craftflowtechnologies.meetingmind.core.circles2.takes
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.devotional.DailyDevotional
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository
import com.craftflowtechnologies.meetingmind.core.devotional.LocalDay
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** What the tray offers from the app, worked out once when it opens. */
private data class TrayItems(val devotional: DailyDevotional?, val notes: List<Pair<Note, ShareKind>>)

/**
 * The dock's ＋: write a post, or share something from the app that this kind of circle takes (today's devotional
 * in a faith or family circle, a meeting in a work or study circle, a note anywhere). Journal pages never appear.
 */
@Composable
fun ShareTraySheet(circle: Circle, onDismiss: () -> Unit, onWrite: () -> Unit, onShare: (ShareSource) -> Unit) {
    val c = MM.colors
    val context = LocalContext.current
    var items by remember { mutableStateOf<TrayItems?>(null) }
    LaunchedEffect(circle.id) {
        items = withContext(Dispatchers.IO) {
            val devotional = if (circle.takes(ShareKind.Devotional)) runCatching {
                DevotionalRepository(context).find(LocalDay.of(java.time.LocalDate.now()))
            }.getOrNull() else null
            val notes = runCatching {
                NoteRepository(context, MeetMindDatabase.getInstance(context)).observeNotes().first()
                    .asSequence()
                    .filter { it.deletedAt == null && it.archivedAt == null && it.workflow != com.craftflowtechnologies.meetingmind.core.model.RecordingType.DEVOTIONAL }
                    .mapNotNull { n -> shareKindOf(n)?.takeIf { circle.takes(it) }?.let { n to it } }
                    .filter { (n, _) -> n.title.isNotBlank() || n.plainText.isNotBlank() }
                    .sortedByDescending { it.first.updatedAt }
                    .take(8).toList()
            }.getOrDefault(emptyList())
            TrayItems(devotional, notes)
        }
    }
    CircleSheet(onDismiss) {
        Text("Add to ${circle.name}", style = MM.type.title.copy(fontWeight = FontWeight.Bold), color = c.ink)
        TrayRow(Icons.Rounded.Edit, "Write a post", "A prayer, an update, a question") { onDismiss(); onWrite() }
        val loaded = items
        if (loaded == null) {
            Text("Looking for things to share…", style = MM.type.secondary, color = c.inkMuted)
        } else if (loaded.devotional != null || loaded.notes.isNotEmpty()) {
            SectionHeader("Share from MeetingMind")
            Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                loaded.devotional?.let { d ->
                    TrayRow(ShareKind.Devotional.icon(), "Today's devotional", d.devotional.title) { onDismiss(); onShare(ShareSource.Devotional(d)) }
                }
                loaded.notes.forEach { (n, kind) ->
                    TrayRow(kind.icon(), n.title.ifBlank { n.workflow.displayName }, "${kind.label} · ${n.workflow.displayName}") { onDismiss(); onShare(ShareSource.FromNote(n)) }
                }
            }
        } else {
            Text(
                if (circle.isWork || circle.isLearning) "Record or write a meeting, lecture or note, and it can be shared here."
                else "Today's devotional and your notes can be shared here once you have them.",
                style = MM.type.secondary, color = c.inkMuted
            )
        }
    }
}

@Composable
private fun TrayRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().clip(MM.radius.small).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = MMSize.minTouch).padding(vertical = MM.space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Box(Modifier.size(40.dp).background(c.accentWash, MM.radius.small), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = c.accent, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MM.type.caption, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
