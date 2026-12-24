package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** A button on a station's card. The first one given as [main] stands out. */
data class CardAction(val label: String, val main: Boolean = false, val tag: String? = null, val onClick: () -> Unit)

/**
 * The small card under a world: what the big screen is showing, a few things to do about it, and the
 * way to the full page. It stays small so the island is what you look at.
 */
@Composable
fun StationCard(
    title: String,
    line: String,
    modifier: Modifier = Modifier,
    position: String = "",
    onPrevious: (() -> Unit)? = null,
    onNext: (() -> Unit)? = null,
    actions: List<CardAction> = emptyList(),
    more: CardAction? = null,
    extra: (@Composable RowScope.() -> Unit)? = null
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).shadow(10.dp, shape).clip(shape).background(MM.colors.surface)
            .animateContentSize(MM.motion.standard()).padding(horizontal = 16.dp, vertical = 12.dp).testTag("world_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MM.type.heading, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).semantics { heading() })
                if (position.isNotEmpty()) Text(position, style = MM.type.caption, color = MM.colors.inkMuted, maxLines = 1)
            }
            if (onPrevious != null) Step(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous", "world_previous", onPrevious)
            if (onNext != null) Step(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next", "world_next", onNext)
        }
        if (line.isNotEmpty()) Text(line, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (extra != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = extra)
        if (actions.isNotEmpty()) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) { actions.forEach { Pill(it) } }
        if (more != null) Box(
            Modifier.fillMaxWidth().heightIn(min = 36.dp).clickable(role = Role.Button, onClick = more.onClick).testTag(more.tag ?: "world_open"),
            contentAlignment = Alignment.Center
        ) { Text("${more.label} ›", style = MM.type.bodyStrong, color = MM.colors.inkSecondary) }
    }
}

@Composable
private fun Step(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(MM.colors.surfaceSunk)
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = MM.colors.ink) }
}

@Composable
private fun Pill(action: CardAction) {
    Box(
        Modifier.height(42.dp).clip(CircleShape).background(if (action.main) MM.colors.accent else MM.colors.surfaceSunk)
            .clickable(role = Role.Button, onClick = action.onClick).testTag(action.tag ?: "world_action").padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center
    ) { Text(action.label, style = MM.type.bodyStrong, color = if (action.main) MM.colors.onAccent else MM.colors.ink, maxLines = 1) }
}

/** One reaction, big enough to hit. */
@Composable
fun RowScope.ReactionPill(emoji: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).height(40.dp).clip(CircleShape).background(if (on) MM.colors.accentWash else MM.colors.surfaceSunk)
            .clickable(role = Role.Button, onClickLabel = "React $emoji", onClick = onClick)
            .semantics { contentDescription = "React $emoji"; selected = on },
        contentAlignment = Alignment.Center
    ) { Text(emoji, style = MM.type.heading, color = MM.colors.ink) }
}
