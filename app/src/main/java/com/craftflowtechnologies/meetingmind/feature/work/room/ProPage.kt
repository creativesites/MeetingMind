package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** True where Professional has room for a side menu, two columns and tables. */
internal val LocalWide = staticCompositionLocalOf { false }

/** A page of the Professional view: a plain title, where things stand, and the page. The menu is at the foot, or at the side when there is room. */
@Composable
internal fun ProPage(
    title: String,
    tag: String,
    tab: RoomTab?,
    nav: RoomNav?,
    onBack: (() -> Unit)?,
    askLabel: String,
    scroll: ScrollState,
    topCentre: (@Composable () -> Unit)?,
    topEnd: (@Composable RowScope.() -> Unit)?,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = room
    BoxWithConstraints(Modifier.fillMaxSize().background(c.paper).testTag(tag)) {
        val wide = maxWidth >= 840.dp
        val side = if (wide) 32.dp else 16.dp
        val past = with(LocalDensity.current) { 44.dp.toPx() }
        val solid by remember(past) { derivedStateOf { scroll.value > past } }
        CompositionLocalProvider(LocalWide provides wide) {
            Row(Modifier.fillMaxSize()) {
                if (wide && nav != null) ProSide(tab, nav, askLabel)
                Column(Modifier.weight(1f).fillMaxHeight().imePadding()) {
                    Row(
                        Modifier.fillMaxWidth().statusBarsPadding().heightIn(min = 56.dp).padding(start = if (onBack != null) 4.dp else side, end = side - 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onBack != null) RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, Modifier.testTag("room_back"), flat = true)
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (solid && topCentre == null) Text(title, style = inter(17, FontWeight.SemiBold), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            else topCentre?.invoke()
                        }
                        topEnd?.invoke(this)
                    }
                    if (solid) HorizontalDivider(color = c.line)
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                        Column(Modifier.widthIn(max = 1060.dp).fillMaxWidth().padding(start = side, end = side, top = 4.dp, bottom = 40.dp)) {
                            Text(title, style = outfit(if (wide) 30 else 26), color = c.ink, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 6.dp).semantics { heading() }.testTag("room_title"))
                            content()
                        }
                        if (nav == null || wide) Box(Modifier.navigationBarsPadding())
                    }
                    if (!wide && nav != null) ProFoot(tab, nav, askLabel)
                }
            }
        }
    }
}

/** What a place says to someone who can't see the dot on it. */
internal fun RoomTab.words(nav: RoomNav, askLabel: String): String? = when {
    this == RoomTab.TASKS && nav.late -> "Tasks, something is late"
    this == RoomTab.ZURI -> askLabel
    else -> null
}

internal fun RoomNav.go(t: RoomTab) = if (t == RoomTab.ZURI) ask() else open(t)

@Composable
private fun ProFoot(tab: RoomTab?, nav: RoomNav, askLabel: String) {
    val c = room
    Column(Modifier.fillMaxWidth().background(c.paper).navigationBarsPadding()) {
        HorizontalDivider(color = c.line)
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp)) {
            RoomTab.entries.forEach { t ->
                val on = t == tab
                Box(
                    Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(8.dp)).clickable(role = Role.Tab) { nav.go(t) }
                        .testTag("room_tab_${t.name.lowercase()}").semantics { selected = on; t.words(nav, askLabel)?.let { contentDescription = it } },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.icon, null, tint = if (on || t == RoomTab.ADD) c.accent else c.soft, modifier = Modifier.size(22.dp))
                        Text(t.label, style = inter(12, if (on) FontWeight.SemiBold else FontWeight.Medium), color = if (on) c.accent else c.soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (t == RoomTab.TASKS && nav.late) Box(Modifier.align(Alignment.TopCenter).padding(start = 28.dp, top = 6.dp).size(8.dp).clip(CircleShape).background(c.bad))
                }
            }
        }
    }
}

@Composable
private fun ProSide(tab: RoomTab?, nav: RoomNav, askLabel: String) {
    val c = room
    Row(Modifier.fillMaxHeight()) {
        Column(Modifier.width(204.dp).fillMaxHeight().background(c.fill).statusBarsPadding().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Work", style = outfit(19), color = c.ink, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
            (listOf(RoomTab.ADD) + (RoomTab.entries - RoomTab.ADD)).forEach { t ->
                val on = t == tab
                val add = t == RoomTab.ADD
                Row(
                    Modifier.padding(bottom = if (add) 10.dp else 0.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(9.dp))
                        .background(if (add) c.primary else if (on) c.accent.copy(alpha = .12f) else Color.Transparent)
                        .clickable(role = Role.Tab) { nav.go(t) }
                        .testTag("room_tab_${t.name.lowercase()}").semantics { selected = on; t.words(nav, askLabel)?.let { contentDescription = it } }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    val tint = if (add) c.onPrimary else if (on) c.accent else c.ink
                    Icon(t.icon, null, tint = tint, modifier = Modifier.size(21.dp))
                    Text(t.label, style = inter(15, FontWeight.SemiBold), color = tint, modifier = Modifier.weight(1f), maxLines = 1)
                    if (t == RoomTab.TASKS && nav.late) Box(Modifier.size(8.dp).clip(CircleShape).background(c.bad))
                }
            }
        }
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
    }
}

/** Two columns where there is room for them; otherwise one after the other. */
@Composable
internal fun Halves(first: @Composable ColumnScope.() -> Unit, second: @Composable ColumnScope.() -> Unit) {
    if (LocalWide.current) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(40.dp)) {
        Column(Modifier.weight(1.5f), content = first)
        Column(Modifier.weight(1f), content = second)
    } else Column(Modifier.fillMaxWidth()) { first(); second() }
}
