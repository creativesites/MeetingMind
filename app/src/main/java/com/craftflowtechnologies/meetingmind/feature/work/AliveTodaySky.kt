package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.navigation.MenuSection
import com.craftflowtechnologies.meetingmind.core.timeline.SkyPhase
import com.craftflowtechnologies.meetingmind.core.timeline.TimeOfDaySky
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuri
import com.craftflowtechnologies.meetingmind.feature.work.alive.DaySkyline
import com.craftflowtechnologies.meetingmind.feature.work.alive.SkyTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.SkylineMath
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/** The sky hero: the day's towers stand on a gradient that follows the time of day. */
private val SkyHeroHeight = 404.dp
private val SkylineBandHeight = 176.dp
private val SkyHeroHeightQuiet = 300.dp
private val SkylineBandHeightQuiet = 72.dp

/**
 * The sky behind the Today header. The gradient is [TimeOfDaySky] at the time now; the towers are today's meetings
 * (see [SkyTower]). Tapping a tower shows a small tooltip with its title and time. The top row, the greeting and
 * Zuri's line sit on the sky above the towers.
 */
@Composable
internal fun AliveTodaySky(
    towers: List<SkyTower>,
    nowMin: Int,
    greeting: String,
    zuriLine: String,
    topBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** Tapping Zuri or her line opens the conversation. Null leaves them as they are. */
    onZuri: (() -> Unit)? = null
) {
    val sky = remember(nowMin) { TimeOfDaySky.at(nowMin / 60, nowMin % 60) }
    val night = sky.phase == SkyPhase.NIGHT || sky.phase == SkyPhase.DUSK
    var picked by remember { mutableStateOf<String?>(null) }
    val tower = towers.firstOrNull { it.key == picked }
    val ink = WorkAliveColors.OnScene
    val textShadow = Shadow(color = Color.Black.copy(alpha = 0.28f), offset = Offset(0f, 2f), blurRadius = 8f)

    Box(
        // A day without meetings has no towers, so the sky is shorter and shows only the far city.
        modifier.fillMaxWidth().height(if (towers.isEmpty()) SkyHeroHeightQuiet else SkyHeroHeight)
            .background(Brush.verticalGradient(listOf(Color(sky.skyTop), Color(sky.skyBottom))))
            .testTag("work_home_sky")
    ) {
        DaySkyline(
            towers = towers, nowMin = nowMin, night = night,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(if (towers.isEmpty()) SkylineBandHeightQuiet else SkylineBandHeight),
            onTower = { t -> picked = if (picked == t.key) null else t.key }
        )
        if (tower != null) {
            // The tooltip sits over its tower: its centre follows the tower's place across the day.
            val mid = (tower.startMin + tower.endMin) / 2
            val bias = (SkylineMath.x(mid, 1000f) / 1000f * 2f - 1f).coerceIn(-0.7f, 0.7f)
            SkyTooltip(tower, Modifier.align(BiasAlignment(bias, 1f)).padding(bottom = SkylineBandHeight + 12.dp))
        }
        Column(Modifier.fillMaxSize().padding(horizontal = MM.space.l)) {
            topBar()
            Spacer(Modifier.height(MM.space.m))
            Text(greeting, style = MM.type.title.copy(shadow = textShadow), color = ink)
            Row(
                Modifier.fillMaxWidth().padding(top = MM.space.m)
                    .then(if (onZuri != null) Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Ask Zuri", onClick = onZuri) else Modifier)
                    .testTag("work_home_zuri_line"),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                AliveZuri(size = 64.dp, page = CompanionPage.HOME)
                SkyBubble(zuriLine, Modifier.weight(1f))
            }
        }
    }
}

/** A meeting's title, time and state, in a small dark pill over its tower. Taps pass through it. */
@Composable
private fun SkyTooltip(t: SkyTower, modifier: Modifier = Modifier) {
    val state = when {
        t.live -> "Now"
        t.recorded -> "Recorded"
        else -> ""
    }
    Row(
        modifier.clip(CircleShape).background(Color.Black.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .testTag("work_home_tower_tip"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(t.title, style = MM.type.caption, color = WorkAliveColors.OnScene, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
        Text(
            " · " + WorkHomeRules.towerTime(t.startMin, t.endMin) + (if (state.isEmpty()) "" else " · $state"),
            style = MM.type.caption, color = WorkAliveColors.OnScene, maxLines = 1
        )
    }
}

/** Zuri's line, in a light card on the sky. */
@Composable
private fun SkyBubble(text: String, modifier: Modifier = Modifier) {
    val c = MM.colors
    Box(
        modifier.clip(MM.radius.card).background(c.surfaceRaised.copy(alpha = 0.94f))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(text, style = MM.type.secondary, color = c.ink)
    }
}

/**
 * The Today top row on the sky: "Work · Thu 3 Dec", search, the Inbox with its count, New, and the menu. The Inbox
 * is one 48 dp target; the count sits on the icon's corner.
 */
@Composable
internal fun WorkTodayTopRow(
    dateLabel: String,
    onSearch: () -> Unit,
    inboxCount: Int,
    onOpenInbox: (() -> Unit)?,
    addActions: List<WorkMenuAction>,
    moreActions: List<WorkMenuAction>,
    menuSection: (() -> MenuSection)?,
    modifier: Modifier = Modifier
) {
    val ink = WorkAliveColors.OnScene
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Work · $dateLabel", style = MM.type.bodyStrong, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onSearch, modifier = Modifier.size(MMSize.minTouch)) {
            Icon(Icons.Rounded.Search, "Search Work", tint = ink)
        }
        if (onOpenInbox != null) InboxBadgeButton(inboxCount, onOpenInbox, ink)
        MenuButton(Icons.Rounded.Add, "New", addActions, tint = ink)
        if (menuSection != null) AppMenuButton(focus = NotebookSpace.WORK, tint = ink, local = menuSection)
        else {
            MenuButton(Icons.Rounded.MoreHoriz, "More", moreActions, tint = ink)
            AppMenuButton(focus = NotebookSpace.WORK, tint = ink)
        }
    }
}

@Composable
private fun InboxBadgeButton(count: Int, onOpen: () -> Unit, tint: Color) {
    val c = MM.colors
    IconButton(onClick = onOpen, modifier = Modifier.semantics {
        contentDescription = if (count > 0) "Work Inbox, $count waiting" else "Work Inbox"
    }) {
        Box {
            Icon(Icons.Rounded.Inbox, null, tint = tint)
            if (count > 0) {
                Box(
                    Modifier.align(Alignment.TopEnd).defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                        .clip(CircleShape).background(c.accent).padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (count > 99) "99+" else count.toString(), style = MM.type.caption, color = c.onAccent)
                }
            }
        }
    }
}
