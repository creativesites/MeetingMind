package com.craftflowtechnologies.meetingmind.feature.work.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteBar
import com.craftflowtechnologies.meetingmind.core.work.stats.ByteKind
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkByte
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.ui.theme.ByteTone
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.WorkSkyPalette
import kotlinx.coroutines.launch

/** The colours of a Byte, by its kind. */
internal fun byteToneOf(kind: ByteKind): ByteTone = when (kind) {
    ByteKind.COMMITMENT -> WorkSkyPalette.Commitment
    ByteKind.RISK -> WorkSkyPalette.Risk
    ByteKind.DRIFTING -> WorkSkyPalette.Drifting
    ByteKind.DECISION -> WorkSkyPalette.Decision
    ByteKind.UNBLOCKED -> WorkSkyPalette.Unblocked
    ByteKind.FOCUS -> WorkSkyPalette.Focus
}

/** Two letters for a Byte's avatar: the first letters of its kicker's first two words ("Billing v2" gives "BV"). */
internal fun byteInitials(kicker: String): String =
    kicker.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/**
 * The Bytes row on Work home: one round avatar per Byte, scrolled sideways. Tapping one opens the viewer at that
 * Byte. [actionLabel] is "See all" (it opens the Needs-you list beside the row) or "Hide" once that list is open.
 */
@Composable
internal fun WorkBytesSection(
    bytes: List<WorkByte>,
    onOpen: (Int) -> Unit,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(Modifier.testTag("work_home_bytes")) {
        SectionHeader("Bytes", count = bytes.size.takeIf { it > 0 }, actionLabel = actionLabel, onAction = onAction)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.m), contentPadding = PaddingValues(vertical = MM.space.xs)) {
            itemsIndexed(bytes, key = { _, b -> b.id }) { i, b ->
                WorkByteAvatar(b, onClick = { onOpen(i) })
            }
        }
    }
}

@Composable
private fun WorkByteAvatar(byte: WorkByte, onClick: () -> Unit) {
    val tone = byteToneOf(byte.kind)
    Column(
        Modifier.width(64.dp).clip(MM.radius.small).clickable(role = Role.Button, onClick = onClick)
            .padding(MM.space.xs).testTag("work_home_byte_${byte.id}"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        Box(
            Modifier.size(58.dp).border(2.dp, tone.accent, CircleShape).padding(3.dp).clip(CircleShape).background(tone.background),
            contentAlignment = Alignment.Center
        ) {
            Text(byteInitials(byte.kicker), style = MM.type.caption, color = FixedWhite)
        }
        Text(
            byte.kicker, style = MM.type.caption, color = MM.colors.ink, maxLines = 1,
            overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
        )
    }
}

/**
 * The full-screen Bytes viewer: one Byte per page, the page's action at the foot, "Later" for the next one. Swipe or
 * tap "Later" to move on, and the close button leaves the viewer. The background follows the Byte's kind.
 */
@Composable
internal fun WorkByteViewer(
    bytes: List<WorkByte>,
    startIndex: Int,
    onAction: (WorkByte) -> Unit,
    onClose: () -> Unit
) {
    if (bytes.isEmpty()) return
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, bytes.lastIndex)) { bytes.size }
    val scope = rememberCoroutineScope()
    val current = bytes[pager.currentPage.coerceIn(0, bytes.lastIndex)]
    val background by animateColorAsState(byteToneOf(current.kind).background, tween(400), label = "byteBackground")

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(background).statusBarsPadding().testTag("work_byte_viewer")) {
            // One segment per Byte: the ones passed are full, the current one is half-filled.
            Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                bytes.forEachIndexed { i, _ ->
                    Box(Modifier.weight(1f).height(3.dp).clip(MM.radius.pill).background(FixedWhite.copy(alpha = 0.3f))) {
                        val fraction = when {
                            i < pager.currentPage -> 1f
                            i == pager.currentPage -> 0.5f
                            else -> 0f
                        }
                        Box(Modifier.fillMaxWidth(fraction).height(3.dp).background(FixedWhite))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(MM.colors.accentWash), contentAlignment = Alignment.Center) {
                    Text(byteInitials(current.kicker), style = MM.type.caption, color = MM.colors.accent)
                }
                Column(Modifier.weight(1f).padding(start = MM.space.s)) {
                    Text(current.kicker, style = MM.type.bodyStrong, color = FixedWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(current.sourceLabel, style = MM.type.caption, color = FixedWhite.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("work_byte_close")) {
                    Icon(Icons.Rounded.Close, "Close Bytes", tint = FixedWhite)
                }
            }

            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                ByteBody(bytes[page], byteToneOf(bytes[page].kind))
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(bottom = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Box(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).clip(CircleShape).background(FixedWhite)
                        .clickable(role = Role.Button) { onAction(current) }.padding(horizontal = MM.space.l).testTag("work_byte_action"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(current.actionLabel, style = MM.type.bodyStrong, color = WorkSkyPalette.ActionInk)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Box(
                        Modifier.weight(1f).heightIn(min = MMSize.minTouch).clip(CircleShape)
                            .border(1.dp, FixedWhite.copy(alpha = 0.4f), CircleShape)
                            .clickable(role = Role.Button) {
                                if (pager.currentPage < bytes.lastIndex) scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } else onClose()
                            }.testTag("work_byte_later"),
                        contentAlignment = Alignment.Center
                    ) { Text("Later", style = MM.type.bodyStrong, color = FixedWhite) }
                }
                Text(
                    "${pager.currentPage + 1} of ${bytes.size} · swipe for the next one",
                    style = MM.type.caption, color = FixedWhite.copy(alpha = 0.75f), textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/** One Byte's body: its label, the headline, why it matters, a small bar chart, and where it came from. */
@Composable
private fun ByteBody(byte: WorkByte, tone: ByteTone) {
    Column(Modifier.fillMaxSize().padding(horizontal = MM.space.xl).testTag("work_byte_page"), verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
        Text(byte.label, style = MM.type.overline, color = FixedWhite.copy(alpha = 0.85f))
        Text(byte.headline, style = MM.type.display, color = FixedWhite)
        Text(byte.why, style = MM.type.body, color = FixedWhite.copy(alpha = 0.9f))
        if (byte.bars.isNotEmpty()) ByteBars(byte.bars, tone)
        Row(
            Modifier.clip(MM.radius.small).background(FixedWhite.copy(alpha = 0.16f)).padding(horizontal = MM.space.s, vertical = MM.space.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(byte.sourceLabel, style = MM.type.caption, color = FixedWhite)
        }
    }
}

/** The bars scale to the largest value; a zero value keeps a thin stub so the bar is still there. */
@Composable
private fun ByteBars(bars: List<ByteBar>, tone: ByteTone) {
    val max = bars.maxOf { it.value }.coerceAtLeast(1)
    Row(
        Modifier.fillMaxWidth().height(140.dp).clip(MM.radius.card).background(FixedWhite.copy(alpha = 0.12f)).padding(MM.space.m),
        horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalAlignment = Alignment.Bottom
    ) {
        bars.forEach { b ->
            Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(
                    Modifier.fillMaxWidth().height((96f * b.value / max).coerceAtLeast(4f).dp)
                        .clip(MM.radius.small).background(if (b.value == max) FixedWhite else tone.accent)
                )
                Text(b.label, style = MM.type.caption, color = FixedWhite.copy(alpha = 0.85f), modifier = Modifier.padding(top = MM.space.xs), maxLines = 1)
            }
        }
    }
}
