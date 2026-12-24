package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoomColors

internal enum class Tone { PLAIN, OK, WARN, BAD }

@Composable
private fun Tone.colour(): Color = when (this) {
    Tone.PLAIN -> room.soft
    Tone.OK -> room.ok
    Tone.WARN -> room.warn
    Tone.BAD -> room.bad
}

/** Where things stand, in one sentence, under a few words that say what this is. */
@Composable
internal fun Lead(
    kicker: String, lede: String, under: String? = null, tone: Tone = Tone.PLAIN,
    /** Said only beside the 3D scene, because it explains the scene. */
    scenery: String? = null,
    /** What Professional marks above the words, when the kicker is only a count. Blank for no mark. */
    mark: String = kicker
) {
    if (room.pro) {
        Column(Modifier.fillMaxWidth().padding(bottom = 14.dp)) {
            if (tone != Tone.PLAIN && mark.isNotBlank()) { Pill(mark, tone); Spacer(Modifier.height(8.dp)) }
            Text(lede, style = inter(16), color = room.ink, modifier = Modifier.testTag("room_lede"))
            if (!under.isNullOrBlank()) Text(under, style = inter(14), color = room.soft, modifier = Modifier.padding(top = 4.dp))
        }
        return
    }
    Column(Modifier.fillMaxWidth().padding(start = 2.dp, end = 2.dp, bottom = 16.dp)) {
        Text(kicker.uppercase(), style = inter(12, FontWeight.SemiBold).copy(letterSpacing = 1.sp), color = tone.colour())
        Spacer(Modifier.height(6.dp))
        Text(
            lede, color = room.ink,
            style = androidx.compose.ui.text.TextStyle(fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 25.sp, lineHeight = 31.sp),
            modifier = Modifier.semantics { heading() }.testTag("room_lede")
        )
        listOfNotNull(under, scenery).filter { it.isNotBlank() }.forEach { Text(it, style = inter(15), color = room.soft, modifier = Modifier.padding(top = 8.dp)) }
    }
}

internal enum class Button { PRIMARY, QUIET, TEXT }

/** The page's one thing to do is filled; the others are outlines or words. */
@Composable
internal fun RoomButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: Button = Button.PRIMARY,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    val c = room
    val shape = RoundedCornerShape(if (c.pro) 9.dp else 23.dp)
    val ink = when (kind) { Button.PRIMARY -> c.onPrimary; Button.QUIET -> c.ink; Button.TEXT -> c.accent }
    Row(
        modifier.heightIn(min = 48.dp).clip(shape)
            .background(if (kind == Button.PRIMARY) c.primary.copy(alpha = if (enabled) 1f else .45f) else Color.Transparent)
            .then(if (kind == Button.QUIET) Modifier.border(BorderStroke(1.5.dp, c.line), shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (kind == Button.TEXT) 8.dp else if (c.pro) 16.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = ink, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(label, style = inter(15, FontWeight.SemiBold), color = ink, maxLines = 1)
    }
}

/** A small word that does something, at the end of a row or a heading. */
@Composable
internal fun RoomLink(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, style = inter(14, FontWeight.SemiBold), color = room.accent, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Cta(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
}

@Composable
internal fun Section(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 22.dp)) {
        val pro = room.pro
        Row(Modifier.fillMaxWidth().padding(horizontal = if (pro) 0.dp else 4.dp).heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = if (pro) inter(16, FontWeight.SemiBold) else outfit(17), color = room.ink, modifier = Modifier.weight(1f).semantics { heading() })
            if (action != null) RoomLink(action, onAction)
        }
        if (pro) HorizontalDivider(color = room.line)
        Spacer(Modifier.height(if (pro) 2.dp else 6.dp))
        content()
    }
}

internal enum class CardTone { PLAIN, HERO, ALERT }

@Composable
internal fun RoomCard(modifier: Modifier = Modifier, tone: CardTone = CardTone.PLAIN, padding: androidx.compose.ui.unit.Dp = 16.dp, content: @Composable ColumnScope.() -> Unit) {
    val c = room
    val shape = RoundedCornerShape(if (c.pro) 10.dp else 20.dp)
    Column(
        modifier.fillMaxWidth().then(if (c.pro) Modifier else Modifier.shadow(3.dp, shape)).clip(shape)
            .background(if (tone == CardTone.ALERT) c.warnBg else c.card)
            .then(if (tone == CardTone.HERO) Modifier.border(1.5.dp, c.accent, shape) else if (c.pro) Modifier.border(1.dp, c.line, shape) else Modifier)
            .padding(padding),
        content = content
    )
}

/** Rows on one card, a hairline between each. */
@Composable
internal fun <T> RowList(items: List<T>, modifier: Modifier = Modifier, row: @Composable (T) -> Unit) {
    if (room.pro) {
        Column(modifier.fillMaxWidth()) {
            items.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(color = room.line)
                row(item)
            }
        }
        return
    }
    RoomCard(modifier, padding = 0.dp) {
        Column(Modifier.padding(horizontal = 12.dp)) {
            items.forEachIndexed { i, item ->
                if (i > 0) HorizontalDivider(color = room.line)
                row(item)
            }
        }
    }
}

/**
 * One line of a list: a dot, a face or a tick, the thing, a line about it, and at most one action.
 * Late is said in red words, not by colour alone.
 */
@Composable
internal fun LineRow(
    title: String,
    sub: String? = null,
    modifier: Modifier = Modifier,
    late: Boolean = false,
    done: Boolean = false,
    dot: Color? = null,
    face: Pair<String, Color>? = null,
    onTick: (() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val c = room
    // Professional shows more at once: shorter rows, and the second line beside the first where there is room.
    val beside = c.pro && LocalWide.current && !sub.isNullOrBlank()
    Row(modifier.fillMaxWidth().heightIn(min = if (c.pro) 50.dp else 60.dp), verticalAlignment = Alignment.CenterVertically) {
        when {
            onTick != null -> Box(
                Modifier.offset(x = (-8).dp).size(44.dp).clip(CircleShape)
                    .toggleable(value = done, role = Role.Checkbox) { onTick() }
                    .semantics { contentDescription = if (done) "Done: $title" else "Mark done: $title" },
                contentAlignment = Alignment.Center
            ) {
                val mark = if (c.pro) RoundedCornerShape(7.dp) else CircleShape
                Box(Modifier.size(if (c.pro) 22.dp else 26.dp).clip(mark).background(if (done) c.ok else Color.Transparent).then(if (done) Modifier else Modifier.border(if (c.pro) 1.5.dp else 2.dp, c.soft, mark)), contentAlignment = Alignment.Center) {
                    if (done) Icon(Icons.Outlined.Check, null, tint = c.card, modifier = Modifier.size(16.dp))
                }
            }
            dot != null -> { Box(Modifier.size(12.dp).clip(CircleShape).background(dot)); Spacer(Modifier.width(12.dp)) }
            face != null -> { Face(face.first, face.second); Spacer(Modifier.width(12.dp)) }
        }
        Column(
            Modifier.weight(1f).then(if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick) else Modifier)
                .padding(vertical = if (c.pro) 7.dp else 10.dp)
        ) {
            Text(
                title, style = inter(15, FontWeight.Medium).copy(lineHeight = 20.sp, textDecoration = if (done) TextDecoration.LineThrough else null),
                color = if (done) c.soft else c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis
            )
            if (!sub.isNullOrBlank() && !beside) Text(sub, style = inter(13, if (late) FontWeight.SemiBold else FontWeight.Normal), color = if (late) c.bad else c.soft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (beside) Text(sub.orEmpty(), style = inter(14, if (late) FontWeight.SemiBold else FontWeight.Normal), color = if (late) c.bad else c.soft, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 16.dp).widthIn(max = 280.dp))
        if (trailing != null) { Spacer(Modifier.width(6.dp)); trailing() }
    }
}

@Composable
internal fun Face(name: String, colour: Color, size: androidx.compose.ui.unit.Dp = 36.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(colour), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase(), style = outfit(15), color = WorkRoomColors.OnFace)
    }
}

@Composable
internal fun Pill(text: String, tone: Tone) {
    val colour = tone.colour()
    Text(text, style = inter(12, FontWeight.SemiBold), color = colour, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(if (room.pro) 6.dp else 12.dp)).background(colour.copy(alpha = .13f)).padding(horizontal = 10.dp, vertical = 4.dp))
}

@Composable
internal fun <K> Chips(options: List<Pair<K, String>>, selected: K?, onSelect: (K) -> Unit, modifier: Modifier = Modifier, tag: String = "chips") {
    val c = room
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 2.dp).testTag(tag), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (key, label) ->
            val on = key == selected
            val shape = RoundedCornerShape(if (c.pro) 9.dp else 20.dp)
            Box(
                Modifier.heightIn(min = 44.dp).clip(shape).background(if (on) c.ink else Color.Transparent)
                    .then(if (on) Modifier else Modifier.border(1.5.dp, c.line, shape))
                    .clickable(role = Role.Tab) { onSelect(key) }
                    .semantics { this.selected = on }
                    .padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, style = inter(14, FontWeight.SemiBold), color = if (on) c.paper else c.ink, maxLines = 1) }
        }
    }
}

@Composable
internal fun RoomSwitch(checked: Boolean, onToggle: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    val c = room
    val x by animateDpAsState(if (checked) 20.dp else 0.dp, label = "switch")
    Box(
        modifier.size(width = 56.dp, height = 44.dp).clip(RoundedCornerShape(22.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onToggle)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(width = 50.dp, height = 30.dp).clip(RoundedCornerShape(15.dp)).background(if (checked) c.ok else c.line)) {
            Box(Modifier.padding(3.dp).offset(x = x).size(24.dp).shadow(1.dp, CircleShape).clip(CircleShape).background(WorkRoomColors.SwitchThumb))
        }
    }
}

/** The words something came from, and the moment they were said. */
@Composable
internal fun Quote(text: String, source: String, onPlay: (() -> Unit)?, modifier: Modifier = Modifier) {
    val c = room
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (onPlay != null) Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.accent.copy(alpha = .14f)).clickable(role = Role.Button, onClick = onPlay)
                .semantics { contentDescription = "Play this moment" },
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.PlayArrow, null, tint = c.accent) }
        else Box(Modifier.width(3.dp).height(36.dp).clip(RoundedCornerShape(2.dp)).background(c.accent.copy(alpha = .5f)))
        Column {
            Text("“${text.trim().trim('“', '”', '"')}”", color = c.ink, style = androidx.compose.ui.text.TextStyle(fontFamily = FrauncesFamily, fontSize = 16.sp, lineHeight = 23.sp))
            Text(source, style = inter(13), color = c.soft, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

internal data class Tile(val key: String, val title: String, val sub: String, val icon: ImageVector)

@Composable
internal fun Tiles(tiles: List<Tile>, onClick: (String) -> Unit, modifier: Modifier = Modifier) {
    val c = room
    Column(modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(if (c.pro) 0.dp else 10.dp)) {
        val across = if (c.pro) 1 else 2
        tiles.chunked(across).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { tile ->
                    if (c.pro) {
                        LineRow(tile.title, tile.sub, Modifier.weight(1f).testTag("tile_${tile.key}"), onClick = { onClick(tile.key) }, trailing = { Icon(tile.icon, null, tint = c.soft, modifier = Modifier.size(20.dp)) })
                        return@forEach
                    }
                    val shape = RoundedCornerShape(18.dp)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().shadow(3.dp, shape).clip(shape).background(c.card)
                            .clickable(role = Role.Button) { onClick(tile.key) }.testTag("tile_${tile.key}")
                            .heightIn(min = 88.dp).padding(14.dp)
                    ) {
                        Icon(tile.icon, null, tint = c.accent, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(tile.title, style = outfit(15), color = c.ink)
                        if (tile.sub.isNotBlank()) Text(tile.sub, style = inter(12), color = c.soft)
                    }
                }
                if (pair.size < across) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun Quiet(text: String, modifier: Modifier = Modifier) {
    Text(text, style = inter(14), color = room.soft, modifier = modifier.padding(horizontal = 4.dp, vertical = 6.dp))
}

@Composable
internal fun RoomField(
    value: String,
    onValue: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    maxLines: Int = if (minLines > 1) 12 else 1
) {
    val c = room
    OutlinedTextField(
        value = value, onValueChange = onValue, modifier = modifier.fillMaxWidth(), minLines = minLines, maxLines = maxLines, singleLine = maxLines == 1,
        placeholder = { Text(placeholder, style = inter(15), color = c.soft) },
        textStyle = inter(15).copy(color = c.ink), shape = RoundedCornerShape(if (c.pro) 9.dp else 14.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.line, cursorColor = c.accent)
    )
}

/** A drawer of less common things, so that no page has to carry them all the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoomSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val c = room
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = c.paper) {
        androidx.compose.runtime.CompositionLocalProvider(LocalRoom provides c) {
            Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 28.dp).testTag("room_sheet")) {
                Text(title, style = outfit(20), color = c.ink, modifier = Modifier.padding(bottom = 10.dp).semantics { heading() })
                content()
            }
        }
    }
}
