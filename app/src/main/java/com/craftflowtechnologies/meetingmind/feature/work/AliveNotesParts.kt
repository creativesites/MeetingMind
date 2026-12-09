package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCardShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEmpty
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlin.math.floor
import kotlin.math.sin

/*
 * AliveNotes: the parts of the Work Notes tab (design/work-alive/Notes.dc.html). The search field, the paper cards for
 * pinned notes, the waveform and shimmer of an audio note, and the loading, error and empty states. Every action goes
 * through [NotesActions]; nothing here decides anything by itself.
 */

/** A search field in a rounded pill. [modifier] carries the caller's test tag. */
@Composable
internal fun AliveNotesSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(c.surfaceRaised)
            .border(1.dp, c.line, CircleShape)
            .padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(18.dp), tint = c.inkMuted)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) Text("Search notes", color = c.inkMuted, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
            BasicTextField(
                value, onValueChange, singleLine = true,
                textStyle = TextStyle(color = c.ink, fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Search notes" }
            )
        }
        if (value.isNotEmpty()) {
            IconButton(onClick = { onValueChange("") }) { Icon(Icons.Rounded.Close, "Clear search", tint = c.inkMuted) }
        }
    }
}

/** The overflow menu of a note: pin, move, share, delete. Every entry is one tap and the action does the rest. */
@Composable
internal fun AliveNotesMenu(item: WorkNoteItem, actions: NotesActions, tint: Color) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Actions for ${item.displayTitle}", tint = tint) }
        DropdownMenu(open, { open = false }, containerColor = MM.colors.surfaceRaised, shape = MM.radius.card) {
            @Composable fun entry(label: String, icon: ImageVector, run: () -> Unit) = DropdownMenuItem(
                text = { Text(label, style = MM.type.body, color = MM.colors.ink) },
                leadingIcon = { Icon(icon, null, tint = MM.colors.inkSecondary) },
                onClick = { open = false; run() }
            )
            entry(if (item.pinned) "Unpin" else "Pin", Icons.Rounded.PushPin) { actions.onPin(item) }
            entry("Move to project", Icons.Rounded.FolderOpen) { actions.onMove(item) }
            entry("Share", Icons.Rounded.Share) { actions.onShare(item) }
            entry("Delete", Icons.Rounded.Delete) { actions.onDelete(item) }
        }
    }
}

/**
 * Bar heights (0..1) for a note's waveform. The recording's loudness is not stored, so the bars are not the audio's
 * shape: they come from the note id, so the same note always draws the same bars and two notes differ. Only the key
 * moment ticks on the waveform are real, at their true positions in the recording.
 */
internal fun aliveWaveHeights(id: String, count: Int = 40): List<Float> {
    var seed = 17L
    for (ch in id) seed = seed * 31L + ch.code
    val base = Math.floorMod(seed, 9973L).toDouble()
    return List(count) { i ->
        val x = sin(i * 12.9898 + base * 78.233) * 43758.5453
        (0.2 + 0.8 * (x - floor(x))).toFloat()
    }
}

/**
 * The waveform of an audio note, in a soft wash of its project colour. [keyMoments] are fractions 0..1 of the recording;
 * each draws a tick at its place along the bars.
 */
@Composable
internal fun AliveNoteWaveform(id: String, color: Color, modifier: Modifier = Modifier, keyMoments: List<Float> = emptyList()) {
    val heights = remember(id) { aliveWaveHeights(id) }
    val tick = WorkAliveColors.NotesKeyMoment
    Box(
        modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(14.dp)).background(aliveWash(color)).padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val gap = 2.dp.toPx()
            val barWidth = (size.width - gap * (heights.size - 1)) / heights.size
            heights.forEachIndexed { i, h ->
                val barHeight = size.height * h
                drawRoundRect(
                    color = color.copy(alpha = 0.75f),
                    topLeft = Offset(i * (barWidth + gap), (size.height - barHeight) / 2f),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(barWidth / 2f)
                )
            }
            val width = 2.dp.toPx()
            keyMoments.forEach { f ->
                val x = (size.width * f.coerceIn(0f, 1f)).coerceIn(0f, size.width - width)
                drawRoundRect(
                    color = tick,
                    topLeft = Offset(x, 0f),
                    size = Size(width, size.height),
                    cornerRadius = CornerRadius(width / 2f)
                )
            }
        }
    }
}

/** A thin bar that shimmers while a note is being written. With reduced motion it stays still at rest. */
@Composable
internal fun AliveNoteShimmer(color: Color, modifier: Modifier = Modifier) {
    val track = MM.colors.surfaceSunk
    if (rememberAliveReducedMotion()) {
        Box(modifier.height(6.dp).clip(CircleShape).background(track)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.42f).clip(CircleShape).background(color.copy(alpha = 0.6f)))
        }
    } else {
        val transition = rememberInfiniteTransition(label = "notes-shimmer")
        val sweep by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(animation = tween(1600, easing = LinearEasing), repeatMode = RepeatMode.Restart),
            label = "notes-shimmer-sweep"
        )
        Box(modifier.height(6.dp).clip(CircleShape).background(track)) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .offset(x = maxWidth * (sweep * 1.4f - 0.4f))
                        .fillMaxHeight()
                        .width(maxWidth * 0.42f)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent)))
                )
            }
        }
    }
}

/** A placeholder card while the first page loads. Static: no shimmer, no idle animation. */
@Composable
internal fun AliveNotesSkeleton(modifier: Modifier = Modifier) {
    val c = MM.colors
    Column(
        modifier.fillMaxWidth().padding(vertical = 5.dp).clip(AliveCardShape).background(c.surfaceRaised)
            .border(1.dp, c.lineSoft, AliveCardShape).padding(16.dp).semantics { contentDescription = "Loading" },
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.fillMaxWidth(0.3f).height(10.dp).clip(CircleShape).background(c.surfaceSunk))
        Box(Modifier.fillMaxWidth(0.7f).height(16.dp).clip(CircleShape).background(c.surfaceSunk))
        Box(Modifier.fillMaxWidth(0.9f).height(12.dp).clip(CircleShape).background(c.surfaceSunk))
    }
}

/** The first page failed and there is nothing to show. */
@Composable
internal fun AliveNotesError(onRetry: () -> Unit) {
    AliveCard(Modifier.padding(top = 16.dp)) {
        Text("Couldn't load your notes.", color = MM.colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        AliveRowAction("Retry", onRetry, Modifier.align(Alignment.End).padding(top = 6.dp), filled = true)
    }
}

/** Nothing to show: either no notes at all, or the search and filters hide them all. */
@Composable
internal fun AliveNotesEmpty(query: NotesQuery, actions: NotesActions) {
    if (query.isSearching || query.isFiltered) {
        AliveEmpty(
            title = if (query.isSearching) "Nothing matches “${query.search.trim()}”" else "No notes match these filters",
            line = "Try fewer filters, or search for a different word.",
            state = CompanionState.IDLE,
            action = "Clear filters",
            onAction = actions.onClearFilters
        )
    } else {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            AliveEmpty(
                title = "Your meeting notes live here",
                line = "Record a meeting or write a note. We'll keep decisions and tasks linked to what was said.",
                state = CompanionState.IDLE,
                action = "Record",
                onAction = actions.onRecord
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AliveRowAction("Write note", actions.onWriteNote)
                actions.onPasteNote?.let { paste -> AliveRowAction("Paste notes", paste) }
            }
        }
    }
}

/** A pinned note as a paper card: slightly tilted, a project eyebrow, the title, and its time and menu. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun AliveNotesPaperCard(
    item: WorkNoteItem, now: Long, project: String?, color: Color, tilt: Float, selecting: Boolean, isSelected: Boolean,
    actions: NotesActions, modifier: Modifier = Modifier
) {
    val c = MM.colors
    val ink = WorkAliveColors.NotesPaperInk
    val paper = if (c.isDark) WorkAliveColors.NotesPaperNight else WorkAliveColors.NotesPaperDay
    Column(
        modifier
            .width(176.dp)
            .graphicsLayer { rotationZ = tilt }
            .shadow(if (c.isDark) 0.dp else 14.dp, PaperShape, ambientColor = ink.copy(alpha = 0.2f), spotColor = ink.copy(alpha = 0.3f))
            .clip(PaperShape)
            .background(paper)
            .then(if (isSelected) Modifier.border(2.dp, c.accent, PaperShape) else Modifier)
            .semantics { selected = isSelected }
            .combinedClickable(
                role = Role.Button,
                onClick = { if (selecting) actions.onSelect(item) else actions.onOpen(item) },
                onLongClick = { actions.onSelect(item) }
            )
            .heightIn(min = 128.dp)
            .padding(start = 14.dp, top = 14.dp, end = 4.dp, bottom = 4.dp)
    ) {
        Text(
            (project ?: item.workflow.displayName).uppercase(), color = aliveInk(color), fontSize = 11.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis
        )
        Text(
            item.displayTitle, color = ink, fontSize = 14.5.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp)
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                noteTimeLabel(item.at, now), color = ink.copy(alpha = 0.7f), fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f)
            )
            if (selecting) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    if (isSelected) Icon(Icons.Rounded.Check, "Selected", tint = c.accent)
                }
            } else {
                AliveNotesMenu(item, actions, tint = ink.copy(alpha = 0.7f))
            }
        }
    }
}

private val PaperShape = RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp)

/** The pinned shelf at the top of the list: a label and a row of paper cards that scrolls sideways. */
@Composable
internal fun AliveNotesShelf(
    pinned: List<WorkNoteItem>, now: Long, projectNames: Map<String, String>, projectColors: Map<String, Color>,
    fallback: Color, selected: Set<String>, actions: NotesActions
) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        AliveLabel("Pinned", Modifier.padding(start = 4.dp, bottom = 10.dp).semantics { heading() })
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            pinned.forEachIndexed { i, item ->
                val id = item.notebookId
                AliveNotesPaperCard(
                    item = item,
                    now = now,
                    project = id?.let { projectNames[it] },
                    color = id?.let { projectColors[it] } ?: fallback,
                    tilt = if (i % 2 == 0) -1.5f else 1.2f,
                    selecting = selected.isNotEmpty(),
                    isSelected = item.id in selected,
                    actions = actions,
                    modifier = Modifier.aliveRise(i)
                )
            }
        }
    }
}
