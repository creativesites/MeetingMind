package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationCity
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldGestures
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldView
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoom
import com.craftflowtechnologies.meetingmind.ui.theme.WorkRoomColors

/** The five places at the foot of every Work page. */
enum class RoomTab(val label: String, val icon: ImageVector) {
    WORK("Work", Icons.Outlined.LocationCity),
    PROJECTS("Projects", Icons.Outlined.Apartment),
    ADD("Add", Icons.Outlined.Add),
    MEETINGS("Meetings", Icons.Outlined.Groups),
    PROMISES("Promises", Icons.Outlined.Flag)
}

/** Where the foot of a page leads. [late] puts a dot on Promises. */
data class RoomNav(
    val open: (RoomTab) -> Unit = {},
    val ask: () -> Unit = {},
    val paste: () -> Unit = {},
    val late: Boolean = false
)

internal val LocalRoom = staticCompositionLocalOf<WorkRoom> { WorkRoomColors.of(false) }

/** The page's paper colours. */
internal val room: WorkRoom @Composable get() = LocalRoom.current

@Composable
internal fun RoomTheme(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalRoom provides WorkRoomColors.of(MM.colors.isDark), content = content)

internal fun inter(size: Int, weight: FontWeight = FontWeight.Normal) =
    androidx.compose.ui.text.TextStyle(fontFamily = InterFamily, fontWeight = weight, fontSize = size.sp, lineHeight = (size * 1.45f).sp)

internal fun outfit(size: Int) =
    androidx.compose.ui.text.TextStyle(fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = size.sp, lineHeight = (size * 1.3f).sp)

private val SheetTop = 26.dp

/**
 * The shape every Work page shares (design/work-next): a window onto the page's own small world,
 * and a sheet of paper over it that starts with where things stand. Without the world (an old
 * phone, or a test) the window is not there and the paper starts at the top; nothing is only in
 * the picture.
 */
@Composable
internal fun RoomPage(
    title: String,
    tag: String,
    scene: WorldScene? = null,
    tab: RoomTab? = null,
    nav: RoomNav? = null,
    onBack: (() -> Unit)? = null,
    onSceneTap: (String) -> Unit = {},
    windowShare: Float = .36f,
    askLabel: String = "Ask Zuri anything",
    scroll: ScrollState = rememberScrollState(),
    topCentre: (@Composable () -> Unit)? = null,
    topEnd: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = RoomTheme {
    val c = room
    BoxWithConstraints(Modifier.fillMaxSize().background(c.paper).testTag(tag)) {
        val full = maxHeight
        val window: Dp = if (scene != null && worldAvailable()) full * windowShare else 0.dp
        Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
            if (window > 0.dp && scene != null) {
                WorldView(
                    scene, Modifier.fillMaxWidth().height(window).testTag("room_window"), gestures = WorldGestures.IN_PAGE,
                    onTap = { if (it.kind == WorldTap.Kind.OPEN) onSceneTap(it.id) }
                )
            }
            val lift = if (window > 0.dp) SheetTop else 0.dp
            Column(
                Modifier.fillMaxWidth()
                    .overlap(lift)
                    .heightIn(min = full - window + lift)
                    .then(if (window > 0.dp) Modifier.shadow(10.dp, RoundedCornerShape(topStart = SheetTop, topEnd = SheetTop)) else Modifier)
                    .clip(RoundedCornerShape(topStart = lift, topEnd = lift))
                    .background(c.paper)
                    .then(if (window > 0.dp) Modifier else Modifier.statusBarsPadding().padding(top = 60.dp))
                    .padding(start = 18.dp, end = 18.dp, top = 18.dp, bottom = if (nav != null) 176.dp else 48.dp)
                    .navigationBarsPadding(),
                content = content
            )
        }

        // ---- the bar over the window: back, and the title once the page has scrolled past it
        val past = with(LocalDensity.current) { (window - 64.dp).toPx().coerceAtLeast(8f) }
        val solid by remember(past) { derivedStateOf { scroll.value > past } }
        val bar by animateColorAsState(if (solid || window == 0.dp) c.paper else c.paper.copy(alpha = 0f), label = "bar")
        Row(
            Modifier.fillMaxWidth().background(bar).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onBack != null) RoundButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack, Modifier.testTag("room_back"), flat = solid)
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (solid || window == 0.dp) {
                    Text(title, style = outfit(18), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().semantics { heading() })
                } else topCentre?.invoke()
            }
            topEnd?.invoke(this)
        }

        if (nav != null) RoomFoot(tab, nav, askLabel, Modifier.align(Alignment.BottomCenter))
    }
}

/** Draws this [by] higher and takes that much less room, so the sheet laps over the window. */
private fun Modifier.overlap(by: Dp) = layout { measurable, constraints ->
    val placed = measurable.measure(constraints)
    val lift = by.roundToPx()
    layout(placed.width, (placed.height - lift).coerceAtLeast(0)) { placed.place(0, -lift) }
}

@Composable
internal fun RoundButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, flat: Boolean = false, filled: Boolean = false) {
    val c = room
    Box(
        modifier.size(46.dp)
            .then(if (flat) Modifier else Modifier.shadow(4.dp, CircleShape))
            .clip(CircleShape)
            .background(if (filled) c.primary else if (flat) Color.Transparent else c.card)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { Icon(icon, null, tint = if (filled) c.onPrimary else c.ink, modifier = Modifier.size(22.dp)) }
}

/** The ask field, the paste button and the five places. */
@Composable
private fun RoomFoot(tab: RoomTab?, nav: RoomNav, askLabel: String, modifier: Modifier = Modifier) {
    val c = room
    Column(
        modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to c.paper.copy(alpha = 0f), .24f to c.paper, 1f to c.paper))
            .navigationBarsPadding().imePadding()
            .padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.widthIn(max = 520.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.weight(1f).heightIn(min = 46.dp).shadow(4.dp, CircleShape).clip(CircleShape).background(c.card)
                    .clickable(role = Role.Button, onClick = nav.ask).testTag("room_ask").padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart
            ) { Text(askLabel, style = inter(15), color = c.soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            RoundButton(Icons.Outlined.ContentPaste, "Paste something", nav.paste, Modifier.testTag("room_paste"), filled = true)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().shadow(6.dp, RoundedCornerShape(24.dp)).clip(RoundedCornerShape(24.dp)).background(c.card).padding(5.dp)
        ) {
            RoomTab.entries.forEach { t ->
                val on = t == tab
                val tone = if (on) c.onPrimary else c.soft
                Box(
                    Modifier.weight(1f).heightIn(min = 50.dp).clip(RoundedCornerShape(19.dp)).background(if (on) c.primary else Color.Transparent)
                        .clickable(role = Role.Tab) { nav.open(t) }
                        .testTag("room_tab_${t.name.lowercase()}")
                        .semantics { selected = on; if (t == RoomTab.PROMISES && nav.late) contentDescription = "Promises, something is late" },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(t.icon, null, tint = if (t == RoomTab.ADD && !on) c.accent else tone, modifier = Modifier.size(if (t == RoomTab.ADD) 24.dp else 20.dp))
                        Text(t.label, style = inter(11, FontWeight.SemiBold), color = tone, maxLines = 1)
                    }
                    if (t == RoomTab.PROMISES && nav.late) Box(Modifier.align(Alignment.TopCenter).padding(start = 26.dp, top = 8.dp).size(8.dp).clip(CircleShape).background(c.bad))
                }
            }
        }
    }
}
