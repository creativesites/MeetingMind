package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.style.TextOverflow
import com.craftflowtechnologies.meetingmind.core.circles2.ChainState
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread
import com.craftflowtechnologies.meetingmind.core.circles2.DataState
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatActions
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeDigest
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleTab
import com.craftflowtechnologies.meetingmind.feature.circles2.FeedActions
import com.craftflowtechnologies.meetingmind.feature.circles2.MemberActions
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSceneData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSpot
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.SeaScene
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** How far up the page is pulled over the island. */
enum class SheetStop(val share: Float, val word: String) {
    PEEK(.4f, "Mostly the island"), HALF(.62f, "Half and half"), FULL(1f, "Mostly the page");

    fun up() = entries[minOf(ordinal + 1, entries.lastIndex)]
    fun down() = entries[maxOf(ordinal - 1, 0)]
    /** What a tap on the handle does: the next stop up, and round again from the top. */
    fun next() = if (this == FULL) PEEK else up()
}

/**
 * A live island with a real page over it. The page is the app's own, not a copy: it sits in a sheet
 * that can be pulled up to read and write, or down to look around. [keyboardUp] opens it fully, so
 * typing is never squeezed.
 */
@Composable
fun WorldSheetScaffold(
    scene: WorldScene,
    stop: SheetStop,
    onStop: (SheetStop) -> Unit,
    onTap: (WorldTap) -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    handle: WorldHandle? = null,
    keyboardUp: Boolean = false,
    top: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(modifier.fillMaxSize().background(MM.colors.background).testTag(tag)) {
        // Room is always left above the page for the status bar and the buttons.
        val statusTop = with(androidx.compose.ui.platform.LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() }
        val tallest = maxHeight - statusTop - 60.dp
        val wanted = if (keyboardUp || stop == SheetStop.FULL) tallest else maxOf(maxHeight * stop.share, minOf(360.dp, tallest))
        val share by animateFloatAsState(wanted / maxHeight, MM.motion.standard(), label = "sheet")
        // The camera frames for where the sheet is going, not for every frame on the way.
        WorldView(scene, Modifier.fillMaxSize(), cardShare = (wanted / maxHeight).coerceAtMost(.62f), handle = handle, onTap = onTap)
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = top
        )
        val latestStop by rememberUpdatedState(stop)
        val latestOnStop by rememberUpdatedState(onStop)
        val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight * share)
                .shadow(14.dp, shape).clip(shape).background(MM.colors.background)
        ) {
            Box(
                Modifier.fillMaxWidth().height(28.dp)
                    .pointerInput(Unit) {
                        var pulled = 0f
                        detectVerticalDragGestures(
                            onDragStart = { pulled = 0f },
                            onDragEnd = {
                                if (pulled < -24.dp.toPx()) latestOnStop(latestStop.up())
                                else if (pulled > 24.dp.toPx()) latestOnStop(latestStop.down())
                            }
                        ) { change, amount -> change.consume(); pulled += amount }
                    }
                    .clickable(role = Role.Button, onClickLabel = "Move the page") { latestOnStop(latestStop.next()) }
                    .semantics { contentDescription = "Page handle"; stateDescription = stop.word }
                    .testTag("world_sheet_handle"),
                contentAlignment = Alignment.Center
            ) { Box(Modifier.width(40.dp).height(5.dp).clip(CircleShape).background(MM.colors.line)) }
            // The page starts below the status bar already, so it must not leave room for it again.
            Column(Modifier.fillMaxWidth().weight(1f).consumeWindowInsets(WindowInsets.statusBars), content = content)
        }
    }
}

/** A round button that sits on the sky. */
@Composable
fun WorldGlass(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(MM.colors.surface.copy(alpha = .9f))
            .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = MM.colors.ink, modifier = Modifier.size(20.dp)) }
}

/** One circle: its island behind, and the tab's own page (with the dock) pulled up over it. */
@Composable
fun CircleWorld(
    state: CircleHomeUiState,
    chat: ChatUiState,
    tab: CircleTab,
    onTab: (CircleTab) -> Unit,
    now: Long,
    feed: FeedActions,
    chatActions: ChatActions,
    members: MemberActions,
    stop: SheetStop,
    onStop: (SheetStop) -> Unit,
    keyboardUp: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onInvite: (() -> Unit)?,
    menu: @Composable (tint: Color) -> Unit,
    page: @Composable ColumnScope.() -> Unit
) {
    val circle = state.circle ?: return
    // The newest prayer chain, so its hours can be candles round the fire. Only listened to on Chat.
    val chainId = if (tab == CircleTab.Chat) chat.messages.lastOrNull { it.kind == MessageKind.Chain && !it.deleted }?.chainId else null
    var chain by remember(chainId) { mutableStateOf<ChainState?>(null) }
    if (chainId != null) LaunchedEffect(chainId) {
        chatActions.chainFor(chainId).collect { if (it is DataState.Ready) chain = it.value }
    }
    val data = circleSceneData(state, chat, tab, now, chain) { CircleHomeDigest.daysUntil(now, it).replaceFirstChar(Char::uppercase) } ?: return
    val scene = remember(data) { CircleScene(data) }
    val handle = rememberWorldHandle()

    // The island answers what just happened. Nothing fires while the circle is still loading.
    val settled = !state.loading && !chat.loading
    var last by remember(circle.id) { mutableStateOf<Pair<CircleSceneData, Boolean>?>(null) }
    LaunchedEffect(data, settled) {
        last?.let { (before, wasSettled) -> circleReaction(before, data, wasSettled && settled)?.let(handle::act) }
        last = data to settled
    }

    fun go(to: CircleTab) {
        onStop(if (stop == SheetStop.FULL || stop == SheetStop.PEEK) SheetStop.HALF else stop)
        onTab(to)
    }
    WorldSheetScaffold(
        scene = scene, stop = stop, onStop = onStop, handle = handle, keyboardUp = keyboardUp, tag = "world_circle",
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.SPOT -> CircleSpot.entries.firstOrNull { it.name == tap.id }?.let { go(it.tab()) }
                WorldTap.Kind.POST -> state.posts.firstOrNull { it.post.id == tap.id }?.let { go(CircleTab.Updates); feed.onOpenThread(it.post) }
                WorldTap.Kind.FACE -> state.members.firstOrNull { it.uid == tap.id }?.let(members.onMemberClick)
                WorldTap.Kind.EVENT -> state.events.firstOrNull { it.id == tap.id }?.let(feed.onOpenEvent)
                else -> Unit
            }
        },
        top = {
            WorldGlass(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "world_back", onBack)
            Column(
                Modifier.weight(1f, fill = false).clip(RoundedCornerShape(16.dp)).background(MM.colors.surface.copy(alpha = .9f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(circle.name, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                Text(
                    if (circle.memberCount == 1) "${circle.groupWord} · 1 member" else "${circle.groupWord} · ${circle.memberCount} members",
                    style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.weight(.01f))
            WorldGlass(Icons.Rounded.Search, "Search in circle", "world_search", onSearch)
            if (onInvite != null) WorldGlass(Icons.Rounded.PersonAdd, "Invite", "world_invite", onInvite)
            Row(Modifier.clip(CircleShape).background(MM.colors.surface.copy(alpha = .9f))) { menu(MM.colors.ink) }
        },
        content = page
    )
}

/** Your circles as islands, with the list itself pulled up over them. */
@Composable
fun CirclesSeaWorld(
    circles: List<Circle>,
    unread: Map<String, CircleUnread>,
    onOpen: (String) -> Unit,
    onClassic: () -> Unit,
    list: @Composable ColumnScope.() -> Unit
) {
    val data = seaData(circles, unread)
    val scene = remember(data) { SeaScene(data) }
    var stop by rememberSaveable { mutableStateOf(SheetStop.HALF) }
    WorldSheetScaffold(
        scene = scene, stop = stop, onStop = { stop = it }, tag = "world_circles",
        onTap = { tap -> if (tap.kind == WorldTap.Kind.CIRCLE && circles.any { it.id == tap.id }) onOpen(tap.id) },
        top = {
            Spacer(Modifier.weight(1f))
            WorldGlass(Icons.Rounded.ViewAgenda, "Classic view", "world_classic", onClassic)
        },
        content = list
    )
}
