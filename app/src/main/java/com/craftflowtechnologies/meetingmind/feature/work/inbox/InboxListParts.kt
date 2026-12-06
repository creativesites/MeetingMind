package com.craftflowtechnologies.meetingmind.feature.work.inbox

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.database.InboxItemEntity
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.Filing
import com.craftflowtechnologies.meetingmind.core.work.FilingAction
import com.craftflowtechnologies.meetingmind.core.work.FilingTarget
import com.craftflowtechnologies.meetingmind.core.work.InboxStatus
import com.craftflowtechnologies.meetingmind.feature.work.InboxLinkedMeeting
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEmpty
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTileShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.feature.work.formatInboxDisplayTitle
import com.craftflowtechnologies.meetingmind.feature.work.formatSource
import com.craftflowtechnologies.meetingmind.feature.work.kindMeta
import com.craftflowtechnologies.meetingmind.feature.work.relativeTimeLabel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlinx.coroutines.launch

/**
 * The four ways in: Voice note, Scan, Paste, File. Each opens the thing it names; nothing is saved until the
 * person has chosen it. Four equal tiles in the Work palette, each with its icon and a short label.
 */
@Composable
internal fun InboxCaptureTiles(
    onVoice: () -> Unit,
    onScan: () -> Unit,
    onPaste: () -> Unit,
    onFile: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CaptureTile(Icons.Filled.GraphicEq, "Voice note", MM.colors.recording, Modifier.weight(1f), onVoice)
        CaptureTile(Icons.Filled.DocumentScanner, "Scan", WorkAliveColors.KindChange, Modifier.weight(1f), onScan)
        CaptureTile(Icons.Filled.ContentPaste, "Paste", MM.colors.accent, Modifier.weight(1f), onPaste)
        CaptureTile(Icons.AutoMirrored.Filled.InsertDriveFile, "File", WorkAliveColors.KindDecision, Modifier.weight(1f), onFile)
    }
}

@Composable
private fun CaptureTile(icon: ImageVector, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .clip(AliveTileShape)
            .background(aliveWash(color))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = WorkAliveColors.OnScene, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MM.type.secondary,
            fontWeight = FontWeight.SemiBold,
            color = aliveInk(color),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

/**
 * One open item on the list: a typed thumbnail (PDF, SCAN, VOICE, LINK, DOC), the title, a meta line, a progress bar
 * while it is being read or transcribed, the state in plain words, and a suggestion row with a one-tap File when the
 * model has suggested a project. Other actions are small row actions. Filing animates the card away; the Undo
 * snackbar is the caller's.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InboxItemCard(
    item: InboxItemEntity,
    linked: InboxLinkedMeeting?,
    suggestion: Filing?,
    onOpen: () -> Unit,
    onFile: (Filing) -> Unit,
    onChange: () -> Unit,
    onDismiss: () -> Unit,
    /** Starts transcription for a recording or a YouTube link that has not started yet; null when not applicable. */
    onTranscribe: (() -> Unit)? = null
) {
    val kind = kindMeta(item.kind)
    val source = formatSource(item.source) ?: kind.label
    val summary = InboxRules.summaryOf(item, linked)
    val state = InboxRules.stateLine(item)
    val fraction = InboxRules.readingFraction(item)
    val pages = item.pageCount?.takeIf { InboxRules.isDocument(item) && it > 0 }?.let { InboxRules.pagesLabel(it) }
    val meta = listOfNotNull(source, pages, relativeTimeLabel(item.createdAt)).joinToString(" · ")
    val proposal = suggestion?.takeIf {
        item.status == InboxStatus.PROPOSED.name && it.target == FilingTarget.PROJECT && !it.targetLabel.isNullOrBlank()
    }

    val reduced = rememberAliveReducedMotion()
    val scope = rememberCoroutineScope()
    val leave = remember(item.id) { Animatable(0f) }
    // The card flies off to the side, then the filing is made. With reduced motion it is made at once.
    fun fileNow(filing: Filing) {
        if (reduced) {
            onFile(filing)
        } else {
            scope.launch {
                leave.animateTo(1f, tween(520))
                onFile(filing)
            }
        }
    }

    AliveCard(
        Modifier
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .graphicsLayer {
                val p = leave.value
                alpha = 1f - p
                translationX = p * 120.dp.toPx()
                translationY = -p * 40.dp.toPx()
                rotationZ = p * 8f
                scaleX = 1f - 0.6f * p
                scaleY = 1f - 0.6f * p
            },
        onClick = onOpen,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Thumbnail(InboxRules.badgeOf(item))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    displayTitle(item, linked),
                    style = MM.type.bodyStrong,
                    color = MM.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    meta,
                    style = MM.type.caption,
                    color = MM.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                summary?.let {
                    Text(
                        it,
                        style = MM.type.secondary,
                        color = MM.colors.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                fraction?.let { f ->
                    LinearProgressIndicator(
                        progress = { f },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(CircleShape),
                        color = MM.colors.accent,
                        trackColor = MM.colors.surfaceSunk
                    )
                }
                state?.let {
                    Text(
                        it.text,
                        style = MM.type.caption,
                        color = if (it.problem) MM.colors.danger else MM.colors.inkSecondary,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }
        }

        proposal?.let { p ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(AliveTileShape)
                    .background(MM.colors.surfaceSunk)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AliveDot(color = p.targetId?.let { projectColor(it) } ?: MM.colors.accent, size = 10.dp)
                Text(
                    suggestionLine(p),
                    style = MM.type.secondary,
                    color = MM.colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 6.dp)
                )
                AliveRowAction("File", onClick = { fileNow(p) }, filled = true)
            }
        }

        FlowRow(
            Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            onTranscribe?.let { start -> AliveRowAction("Transcribe", onClick = start) }
            AliveRowAction("Choose a project", onClick = onChange)
            AliveRowAction("Dismiss", onClick = onDismiss)
        }
    }
}

/** A typed tile: the badge in its colour, on a soft tint of that colour. */
@Composable
private fun Thumbnail(badge: String) {
    val color = badgeColor(badge)
    Box(
        Modifier
            .size(width = 52.dp, height = 60.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(aliveWash(color))
            .padding(6.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            badge,
            color = aliveInk(color),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun badgeColor(badge: String): Color = when (badge) {
    "PDF" -> WorkAliveColors.KindFile
    "SCAN", "IMG" -> WorkAliveColors.KindChange
    "VOICE", "VIDEO" -> MM.colors.recording
    "LINK", "TEXT" -> MM.colors.accent
    else -> WorkAliveColors.KindDecision
}

/** "Kestrel onboarding, because mentions Kestrel". The reason is a sentence; it reads after "because" in lower case. */
internal fun suggestionLine(filing: Filing): String {
    val name = filing.targetLabel.orEmpty()
    val why = filing.reason?.trim()?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.lowercase() }
    return if (why == null) name else "$name, because $why"
}

/** The title to show: the stored title, cleaned of machine file codes, or the start of a pasted note. */
internal fun displayTitle(item: InboxItemEntity, linked: InboxLinkedMeeting?): String {
    val title = formatInboxDisplayTitle(item.title, item.kind, formatSource(item.source), linked?.title?.takeIf { item.title.isNullOrBlank() })
    if (title != "Untitled") return title
    return item.text?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim()?.take(80) ?: kindMeta(item.kind).label
}

/** A filed item, in the Filed list. Tapping it opens its item screen, which holds Open project and Undo. */
@Composable
internal fun InboxFiledRow(item: InboxItemEntity, onOpen: () -> Unit) {
    val target = InboxRules.suggestion(item)?.let { destinationName(it) } ?: "a note"
    AliveCard(
        Modifier.padding(horizontal = 16.dp, vertical = 5.dp),
        onClick = onOpen,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MM.colors.success, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    displayTitle(item, null),
                    style = MM.type.bodyStrong,
                    color = MM.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Filed to $target · ${relativeTimeLabel(item.processedAt ?: item.createdAt)}",
                    style = MM.type.caption,
                    color = MM.colors.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Nothing is waiting: "Inbox clear", what the Inbox is for, and a way to the filed items. */
@Composable
internal fun InboxEmptyState(onSeeFiled: () -> Unit) {
    AliveEmpty(
        title = "Inbox clear",
        line = "Nothing is waiting for you. MeetingMind suggests where each thing belongs; you decide.",
        action = "See filed",
        onAction = onSeeFiled
    )
}

/** The project or organisation or person a filing goes to, in words. */
internal fun destinationName(filing: Filing): String = when (filing.action) {
    FilingAction.DECISION -> "Decision in ${filing.targetLabel ?: "Inbox"}"
    FilingAction.CONTACT -> "Person ${filing.contactName ?: filing.contactEmail.orEmpty()}".trim()
    else -> filing.targetLabel ?: "Keep as a note"
}

/** Whether a filing goes to a person's page, which the item screen calls a recognised person. */
internal fun isPersonTarget(filing: Filing): Boolean = filing.target == FilingTarget.PERSON
