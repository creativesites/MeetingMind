package com.craftflowtechnologies.meetingmind.feature.work.alive

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/*
 * Work, alive: the shared parts every Work page is built from (design/work-alive/). Cards with a hairline and a long soft
 * shadow, uppercase section labels, pill chips, a segmented control, the pulse strip of figures, a quote you can play,
 * and the dark toast. Theme roles come from MM.colors so light and dark both work.
 */

/** The corner radius of a Work card. */
val AliveCardShape = RoundedCornerShape(22.dp)
/** The corner radius of a smaller tile or row card. */
val AliveTileShape = RoundedCornerShape(18.dp)

/** True when the system asks for no animation. Entrances then start at rest. */
@Composable
fun rememberAliveReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false)
    }
}

/** A colour's wash: a soft background tinted by [color], readable under its own [aliveInk]. */
@Composable
fun aliveWash(color: Color): Color = if (MM.colors.isDark) color.copy(alpha = 0.22f) else color.copy(alpha = 0.12f)

/** Text in [color] that keeps its contrast on the page and on [aliveWash]. */
@Composable
fun aliveInk(color: Color): Color = if (MM.colors.isDark) lerp(color, WorkAliveColors.OnScene, 0.45f) else lerp(color, Color.Black, 0.22f)

/**
 * Rises into place once, [index] steps after the first (60 ms apart): fades in from 18 dp below. With reduced motion it
 * is already there.
 */
@Composable
fun Modifier.aliveRise(index: Int = 0): Modifier {
    val reduced = rememberAliveReducedMotion()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            kotlinx.coroutines.delay(60L * index.coerceIn(0, 10))
            progress.animateTo(1f, tween(500))
        }
    }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 18.dp.toPx()
    }
}

/** A Work card: surface, hairline and a long soft shadow. Tappable when [onClick] is set. */
@Composable
fun AliveCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    color: Color = MM.colors.surfaceRaised,
    shape: androidx.compose.ui.graphics.Shape = AliveCardShape,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = MM.colors
    Column(
        modifier
            .fillMaxWidth()
            .shadow(if (c.isDark) 0.dp else 10.dp, shape, ambientColor = c.ink.copy(alpha = 0.06f), spotColor = c.ink.copy(alpha = 0.10f))
            .clip(shape)
            .background(color)
            .border(BorderStroke(1.dp, c.lineSoft), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(contentPadding),
        content = content
    )
}

/** An uppercase section label, with an optional count or note on the right. */
@Composable
fun AliveLabel(text: String, modifier: Modifier = Modifier, color: Color = MM.colors.inkMuted, trailing: String? = null, trailingColor: Color = MM.colors.inkMuted) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(), color = color, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.96.sp,
            modifier = Modifier.weight(1f, fill = false)
        )
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            Text(trailing, color = trailingColor, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A page title in the Work display face. */
@Composable
fun AliveTitle(text: String, modifier: Modifier = Modifier, color: Color = MM.colors.ink, size: Int = 26) {
    Text(text, modifier = modifier, color = color, style = MM.type.title.copy(fontSize = size.sp, lineHeight = (size * 1.12f).sp, fontWeight = FontWeight.Bold))
}

/** A small uppercase line above a title ("Project · Kestrel Foods"). */
@Composable
fun AliveEyebrow(text: String, modifier: Modifier = Modifier, color: Color = MM.colors.inkMuted) {
    Text(text.uppercase(), modifier = modifier, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

enum class AliveChipTone { NEUTRAL, SELECTED, ACCENT, RECORD }

/** A pill chip, at least 44 dp tall. [dot] draws a colour dot first (a project, a kind). */
@Composable
fun AliveChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: AliveChipTone = AliveChipTone.NEUTRAL,
    dot: Color? = null,
    icon: ImageVector? = null,
    count: String? = null
) {
    val c = MM.colors
    val (bg, fg, border) = when (tone) {
        AliveChipTone.NEUTRAL -> Triple(c.surfaceRaised, c.ink, c.line)
        AliveChipTone.SELECTED -> Triple(c.ink, c.background, Color.Transparent)
        AliveChipTone.ACCENT -> Triple(c.accent, c.onAccent, Color.Transparent)
        AliveChipTone.RECORD -> Triple(c.recording, WorkAliveColors.OnScene, Color.Transparent)
    }
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { selected = tone == AliveChipTone.SELECTED }
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (dot != null) Box(Modifier.size(8.dp).clip(CircleShape).background(if (tone == AliveChipTone.SELECTED) c.background else dot))
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        if (count != null) Text(count, color = fg.copy(alpha = 0.7f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** A horizontally scrolling row of chips, with the page's side padding. */
@Composable
fun AliveChipRow(modifier: Modifier = Modifier, sidePadding: Dp = 16.dp, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = sidePadding),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

/** Two to four equal options in a sunken track; the chosen one is a raised card. */
@Composable
fun AliveSegmented(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surfaceSunk).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .then(if (on) Modifier.shadow(4.dp, RoundedCornerShape(14.dp)) else Modifier)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (on) c.surfaceRaised else Color.Transparent)
                    .clickable(role = Role.Tab) { onSelect(i) }
                    .semantics { this.selected = on },
                contentAlignment = Alignment.Center
            ) {
                Text(label, color = if (on) c.ink else c.inkSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 6.dp))
            }
        }
    }
}

/** One figure in a pulse strip: "2 / they owe". */
data class AliveStat(val value: String, val label: String, val color: Color? = null, val onClick: (() -> Unit)? = null)

/** The pulse strip: a scrolling row of figure tiles that overlaps the hero above it. */
@Composable
fun AlivePulseStrip(stats: List<AliveStat>, modifier: Modifier = Modifier, sidePadding: Dp = 16.dp) {
    val c = MM.colors
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = sidePadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        stats.forEachIndexed { i, s ->
            Column(
                Modifier
                    .aliveRise(i)
                    .widthIn(min = 88.dp)
                    .shadow(if (c.isDark) 0.dp else 8.dp, AliveTileShape, spotColor = c.ink.copy(alpha = 0.12f))
                    .clip(AliveTileShape)
                    .background(c.surfaceRaised)
                    .border(1.dp, c.lineSoft, AliveTileShape)
                    .then(if (s.onClick != null) Modifier.clickable(onClick = s.onClick) else Modifier)
                    .padding(12.dp)
            ) {
                Text(s.value, color = s.color ?: c.ink, style = MM.type.title.copy(fontSize = 22.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold))
                Spacer(Modifier.size(5.dp))
                Text(s.label, color = c.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/** A quote from a recording with a play button: where a fact came from. [from] is "Client call · today · 31:04". */
@Composable
fun AliveSourceQuote(from: String, quote: String, modifier: Modifier = Modifier, onPlay: (() -> Unit)? = null, highlighted: Boolean = false) {
    val c = MM.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceSunk)
            .border(1.dp, if (highlighted) c.accent else Color.Transparent, RoundedCornerShape(14.dp))
            .then(if (onPlay != null) Modifier.clickable(onClick = onPlay) else Modifier)
            .padding(10.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (onPlay != null) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Play this moment", tint = c.onAccent, modifier = Modifier.size(18.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            if (from.isNotBlank()) Text(from, color = c.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("“$quote”", color = c.ink, fontSize = 13.5.sp, lineHeight = 19.sp, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** A quote set off with a coloured rule, without a play button (the last thing someone said). */
@Composable
fun AliveQuoteLine(quote: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier) {
        Box(Modifier.width(3.dp).heightIn(min = 18.dp).clip(RoundedCornerShape(2.dp)).background(color))
        Text(
            "“$quote”", color = MM.colors.inkSecondary, fontSize = 13.5.sp, lineHeight = 20.sp,
            fontStyle = FontStyle.Italic, modifier = Modifier.padding(start = 10.dp)
        )
    }
}

/** A filled pill button, 52 dp tall. */
@Composable
fun AlivePrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = MM.colors.accent, contentColor: Color = MM.colors.onAccent, icon: ImageVector? = null, enabled: Boolean = true) {
    Row(
        modifier
            .defaultMinSize(minHeight = 52.dp)
            .clip(CircleShape)
            .background(if (enabled) color else MM.colors.surfaceSunk)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, null, tint = if (enabled) contentColor else MM.colors.inkMuted, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = if (enabled) contentColor else MM.colors.inkMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** A quiet pill button on the sunken colour, 52 dp tall. */
@Composable
fun AliveSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null) =
    AlivePrimaryButton(text, onClick, modifier, color = MM.colors.surfaceSunk, contentColor = MM.colors.ink, icon = icon)

/** A small outlined action button inside a row ("Nudge", "File"), 36 dp tall inside a 44 dp touch area. */
@Composable
fun AliveRowAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val c = MM.colors
    Box(modifier.heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            text, color = if (filled) c.onAccent else c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(CircleShape)
                .background(if (filled) c.accent else c.surfaceRaised)
                .border(1.dp, if (filled) Color.Transparent else c.line, CircleShape)
                .padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

/** The top row of a Work page: back, an optional title, and actions on the right. Every target is 44 dp. */
@Composable
fun AliveTopBar(onBack: (() -> Unit)?, modifier: Modifier = Modifier, title: String? = null, tint: Color = MM.colors.ink, backLabel: String = "Back", showMenu: Boolean = true, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = backLabel, tint = tint) }
        }
        if (title != null) {
            Text(title, color = tint, style = MM.type.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(start = 4.dp))
        } else {
            Spacer(Modifier.weight(1f))
        }
        actions()
        // Every page header has the app menu (founder, 2026-12-03).
        if (showMenu) com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = tint)
    }
}

/** A round avatar with initials on a soft colour. */
@Composable
fun AliveAvatar(initials: String, color: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Box(modifier.size(size).clip(CircleShape).background(aliveWash(color)), contentAlignment = Alignment.Center) {
        Text(initials.take(2).uppercase(), color = aliveInk(color), fontSize = (size.value * 0.31f).sp, fontWeight = FontWeight.Bold)
    }
}

/** Initials for a name: "Thandi Mokoena" -> "TM". */
fun aliveInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2)
        else -> "${parts.first().first()}${parts.last().first()}"
    }.uppercase()
}

/** A small kind pill: "Decision", "They owe", "Date". */
@Composable
fun AliveKindPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text, color = aliveInk(color), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1,
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(aliveWash(color)).padding(horizontal = 8.dp, vertical = 4.dp)
    )
}

/** A dot of colour (a project, a speaker). */
@Composable
fun AliveDot(color: Color, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

/** The companion at a size, in the given mood. It hides itself when the person has hidden the companion. */
@Composable
fun AliveZuri(size: Dp, modifier: Modifier = Modifier, state: CompanionState = CompanionState.IDLE, page: CompanionPage = CompanionPage.EMPTY) {
    ZuriSlot(page = page, size = size, modifier = modifier, state = state)
}

/** A line from the companion, beside it, in a card. */
@Composable
fun AliveZuriLine(text: String, modifier: Modifier = Modifier, state: CompanionState = CompanionState.IDLE, trailing: @Composable ColumnScope.() -> Unit = {}) {
    AliveCard(modifier) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            AliveZuri(44.dp, state = state)
            Column(Modifier.weight(1f)) {
                Text(text, color = MM.colors.ink, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium)
                trailing()
            }
        }
    }
}

/** An empty or finished state: the companion, a title and a line, with an optional action. */
@Composable
fun AliveEmpty(title: String, line: String, modifier: Modifier = Modifier, state: CompanionState = CompanionState.CELEBRATING, action: String? = null, onAction: () -> Unit = {}) {
    Column(modifier.fillMaxWidth().padding(horizontal = 30.dp, vertical = 28.dp).aliveRise(), horizontalAlignment = Alignment.CenterHorizontally) {
        AliveZuri(96.dp, state = state)
        Text(title, color = MM.colors.ink, style = MM.type.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold), textAlign = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
        Text(line, color = MM.colors.inkSecondary, fontSize = 14.sp, lineHeight = 21.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 6.dp))
        if (action != null) AliveRowAction(action, onAction, Modifier.padding(top = 10.dp))
    }
}

/** The dark Work toast, used as a SnackbarHost: message, and the action in a soft blue. */
@Composable
fun AliveSnackbarHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(state, modifier) { data -> AliveToast(data) }
}

@Composable
private fun AliveToast(data: SnackbarData) {
    Surface(
        color = WorkAliveColors.Toast, shape = AliveTileShape, shadowElevation = 6.dp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().semantics { contentDescription = data.visuals.message }
    ) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(data.visuals.message, color = WorkAliveColors.OnScene, fontSize = 13.5.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f).padding(vertical = 10.dp))
            data.visuals.actionLabel?.let { label ->
                Box(Modifier.heightIn(min = 44.dp).clickable { data.performAction() }.padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = WorkAliveColors.ToastAction, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
