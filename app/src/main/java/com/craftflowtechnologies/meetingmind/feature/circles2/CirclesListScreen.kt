package com.craftflowtechnologies.meetingmind.feature.circles2

import com.craftflowtechnologies.meetingmind.feature.world.ui.CirclesSeaWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldReturn
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.border
import androidx.compose.ui.unit.sp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import com.craftflowtechnologies.meetingmind.core.circles2.InvitePreview
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import kotlinx.coroutines.flow.first
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.Circles2
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesFailure
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesListState
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

fun circleSpace(c: Circle): String = when {
    c.isWork -> "Work"
    c.isLearning -> "Study"
    c.space.equals("community", ignoreCase = true) || c.space.equals("general", ignoreCase = true) -> "Community"
    else -> "Faith"
}

@Composable
fun spaceTint(c: Circle): Color = when (circleSpace(c)) {
    "Work" -> MM.colors.accent
    "Study" -> MM.colors.speaker2
    "Faith" -> MM.colors.gold
    else -> MM.colors.speaker3
}

fun spaceIcon(c: Circle): ImageVector = when (circleSpace(c)) {
    "Work" -> Icons.Rounded.BusinessCenter
    "Study" -> Icons.Rounded.School
    "Faith" -> Icons.Rounded.VolunteerActivism
    else -> Icons.Rounded.Groups
}

/** Entry point: wires the view model. [initialCode] comes from a tapped invite link. */
@Composable
fun CirclesListScreen(
    onBack: () -> Unit,
    onOpenCircle: (String) -> Unit,
    onCreate: () -> Unit,
    initialCode: String? = null,
    onInitialCodeHandled: () -> Unit = {},
    onCreateInSpace: ((String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val repo = remember { Circles2.repository(context) }
    val vm: CirclesListViewModel = viewModel(factory = CirclesListViewModel.Factory(repo))
    val list by vm.list.collectAsStateWithLifecycle()
    val join by vm.join.collectAsStateWithLifecycle()
    val account: AccountViewModel = viewModel(factory = AccountViewModel.Factory(repo))
    val accountState by account.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationAsk()
    var showJoin by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.refreshEngagement() }
    // Circles uses the app's profile photo until the person picks one in Circles.
    LaunchedEffect(Unit) {
        val path = runCatching {
            com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context).preferencesFlow.first().identity.avatarPath
        }.getOrNull()
        val file = path?.let { java.io.File(it) }?.takeIf { it.isFile } ?: return@LaunchedEffect
        repo.syncAppAvatar("${file.absolutePath}@${file.lastModified()}") {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { avatarJpeg(file.readBytes()) }.getOrNull() }
        }
    }
    LaunchedEffect(initialCode) {
        if (initialCode != null) { vm.onPaste(initialCode); showJoin = true; onInitialCodeHandled() }
    }
    // What's new per circle (from my server read cursors) and my notification settings, for the rows.
    val unread by vm.unread.collectAsStateWithLifecycle()
    val notifyVm: NotifySettingsViewModel = viewModel(key = "circles_notify", factory = NotifySettingsViewModel.Factory(repo))
    val notifyState by notifyVm.state.collectAsStateWithLifecycle()
    var showNotify by rememberSaveable { mutableStateOf(false) }
    if (showNotify) CirclesNotificationSettingsDialog(
        notifyVm, circles = (list as? CirclesListState.Ready)?.circles.orEmpty(), onDismiss = { showNotify = false }
    )
    val content: @Composable () -> Unit = {
        CirclesListContent(
            unread = unread, notify = notifyState.prefs, onNotificationSettings = { showNotify = true },
            state = list, join = join, showJoin = showJoin,
            onBack = onBack, onOpen = onOpenCircle, onCreate = onCreate,
            onShowJoin = { showJoin = true }, onHideJoin = { showJoin = false; vm.resetJoin() },
            onPaste = vm::onPaste, onJoinName = vm::onJoinName,
            // The first circle is when "tell me when something happens" makes sense, so that is when we ask.
            onJoin = { vm.join { id -> showJoin = false; vm.resetJoin(); if (repo.isFirstCircle()) askNotifications { onOpenCircle(id) } else onOpenCircle(id) } },
            onRefresh = vm::refresh,
            account = accountState, onLink = account::link, onSwitch = account::switchAccount, onDismissConflict = account::dismissConflict,
            onCreateInSpace = onCreateInSpace
        )
    }
    // Your circles as islands, with the same list over them. Nothing to show as islands until they've loaded.
    val ready = list as? CirclesListState.Ready
    var classicView by rememberSaveable { mutableStateOf(false) }
    when {
        ready == null || !worldAvailable() -> content()
        !classicView -> CirclesSeaWorld(ready.circles, unread, onOpen = onOpenCircle, onClassic = { classicView = true }) { content() }
        else -> Box(Modifier.fillMaxSize()) {
            content()
            WorldReturn(Modifier.align(Alignment.BottomStart)) { classicView = false }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CirclesListContent(
    state: CirclesListState,
    join: JoinUiState,
    showJoin: Boolean,
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    onCreate: () -> Unit,
    onShowJoin: () -> Unit,
    onHideJoin: () -> Unit,
    onPaste: (String) -> Unit,
    onJoinName: (String) -> Unit,
    onJoin: () -> Unit,
    onRefresh: () -> Unit,
    account: AccountUiState? = null,
    onLink: (android.content.Context) -> Unit = {},
    onSwitch: () -> Unit = {},
    onDismissConflict: () -> Unit = {},
    onCreateInSpace: ((String?) -> Unit)? = null,
    unread: Map<String, com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread> = emptyMap(),
    notify: com.craftflowtechnologies.meetingmind.core.circles2.NotifyPrefs? = null,
    onNotificationSettings: (() -> Unit)? = null
) {
    val canAct = state !is CirclesListState.NotConnected
    val hasManyCircles = (state as? CirclesListState.Ready)?.circles?.let { it.size >= 3 } == true
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedSpace by rememberSaveable { mutableStateOf("All") }
    val createForActiveSpace: () -> Unit = {
        val mapped = when (selectedSpace) {
            "Work" -> "work"
            "Study" -> "learning"
            "Faith" -> "faith"
            "Community" -> "general"
            else -> null
        }
        if (onCreateInSpace != null) onCreateInSpace(mapped) else onCreate()
    }
    var isRefreshing by remember { mutableStateOf(false) }
    var ringSpin by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()
    val ready = state as? CirclesListState.Ready
    Column(Modifier.fillMaxSize().background(MM.colors.background).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = MM.space.xs, end = MM.space.s, top = MM.space.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = MM.colors.ink) }
            Text(
                "Circles", color = MM.colors.ink, fontFamily = com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily,
                fontWeight = FontWeight.SemiBold, fontSize = 28.sp, modifier = Modifier.weight(1f).semantics { heading() }
            )
            if (canAct && hasManyCircles) {
                CirclesHeaderAction(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, if (searchOpen) "Close search" else "Search circles") {
                    searchOpen = !searchOpen
                    if (!searchOpen) searchQuery = ""
                }
                com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
            }
            if (canAct && onNotificationSettings != null && ready?.circles?.isNotEmpty() == true) {
                CirclesHeaderAction(Icons.Rounded.NotificationsNone, "Circles notification settings", onNotificationSettings)
            }
        }
        // One quiet line when something is new, never a dashboard: which circles, and how much.
        ready?.circles?.let { cs -> unreadSummary(cs, unread) }?.let { line ->
            Text(
                line, style = MM.type.secondary, color = MM.colors.inkSecondary,
                modifier = Modifier.padding(horizontal = MM.space.l).padding(bottom = MM.space.xs).semantics { liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite }
            )
        }
        if (canAct) {
            Row(Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.xs, bottom = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Row(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape).background(MM.colors.ink)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Start a circle", onClick = createForActiveSpace)
                        .padding(start = 14.dp, end = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Add, null, tint = MM.colors.background, modifier = Modifier.size(18.dp))
                    Text("New circle", color = MM.colors.background, style = MM.type.bodyStrong, modifier = Modifier.padding(start = 4.dp))
                }
                Box(
                    Modifier.heightIn(min = 44.dp).clip(CircleShape).border(1.dp, MM.colors.line, CircleShape)
                        .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onShowJoin).padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) { Text("Join with a code", color = MM.colors.ink, style = MM.type.bodyStrong) }
            }
        }
        AnimatedVisibility(
            visible = searchOpen && hasManyCircles,
            enter = fadeIn(MM.motion.quick()) + expandVertically(MM.motion.standard()),
            exit = fadeOut(MM.motion.quick()) + shrinkVertically(MM.motion.standard())
        ) {
            Box(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
                CircleField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = "Search circles",
                    placeholder = "Name or description",
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MM.colors.inkMuted) }
                )
            }
        }
        when (state) {
            CirclesListState.NotConnected -> EmptyState(
                title = "Circles isn't connected yet",
                body = "Circles lets small groups share updates, resources, and chat together. This build isn't linked to the Circles service yet, so there's nothing to join or create. Everything else in MeetingMind works as normal.",
                modifier = Modifier.padding(horizontal = MM.space.l).navigationBarsPadding(),
                illustration = { Icon(Icons.Rounded.Groups, null, tint = MM.colors.inkMuted, modifier = Modifier.padding(top = MM.space.xl)) }
            )
            CirclesListState.Loading -> Column(
                Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s).navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(MM.space.l)
            ) {
                if (account != null) CirclesAccountCard(account, 0, onLink, onSwitch, onDismissConflict)
                CircleListSkeleton()
            }
            is CirclesListState.Ready -> if (state.circles.isEmpty()) {
                // Signed out and empty is where a reinstall or a new phone lands: sign-in comes first, then the welcome.
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState())
                        .padding(horizontal = MM.space.l).padding(top = MM.space.s, bottom = circlesBottomInset()),
                    verticalArrangement = Arrangement.spacedBy(MM.space.l)
                ) {
                    state.note?.let { Note(it, onRefresh) }
                    if (account != null) CirclesReveal(0) { CirclesAccountCard(account, state.earlier, onLink, onSwitch, onDismissConflict) }
                    CirclesReveal(1) { CirclesWelcome(onStart = createForActiveSpace, onJoin = onShowJoin) }
                }
            } else {
                val filteredCircles = remember(state.circles, selectedSpace, searchQuery) {
                    val q = searchQuery.trim()
                    val spaceFiltered = if (selectedSpace == "All") state.circles
                    else state.circles.filter { circleSpace(it) == selectedSpace }
                    if (q.isBlank()) spaceFiltered
                    else spaceFiltered.filter { c ->
                        c.name.contains(q, ignoreCase = true) || c.description.contains(q, ignoreCase = true)
                    }
                }
                val spacesInUse = remember(state.circles) { listOf("Work", "Study", "Faith", "Community").filter { sp -> state.circles.any { circleSpace(it) == sp } } }
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = {
                        scope.launch {
                            isRefreshing = true
                            ringSpin++
                            onRefresh()
                            kotlinx.coroutines.delay(600)
                            isRefreshing = false
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = circlesListPadding(),
                        verticalArrangement = Arrangement.spacedBy(MM.space.l)
                    ) {
                        state.note?.let { n -> item { Note(n, onRefresh) } }
                        if (account != null) item(key = "account") {
                            CirclesReveal(0) { CirclesAccountCard(account, state.earlier, onLink, onSwitch, onDismissConflict) }
                        }
                        if (spacesInUse.size > 1) {
                            item(key = "spaces") {
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(MM.space.s)
                                ) {
                                    (listOf("All") + spacesInUse).forEach { spaceName ->
                                        val count = if (spaceName == "All") state.circles.size else state.circles.count { circleSpace(it) == spaceName }
                                        SpaceTab(spaceName, count, selected = selectedSpace == spaceName) { selectedSpace = spaceName }
                                    }
                                }
                            }
                        }
                        if (filteredCircles.isEmpty()) {
                            item(key = "empty_circles_filter") {
                                Box(Modifier.animateItem()) {
                                    if (searchQuery.isNotBlank()) {
                                        EmptyState(
                                            title = "No circles found",
                                            body = "Nothing matches \"$searchQuery\". Check the spelling or clear the search.",
                                            modifier = Modifier.padding(vertical = MM.space.l)
                                        )
                                    } else {
                                        EmptyState(
                                            title = "No $selectedSpace circles",
                                            body = "You're not in a $selectedSpace circle yet. Start one, or join with an invite code.",
                                            modifier = Modifier.padding(vertical = MM.space.l)
                                        )
                                    }
                                }
                            }
                        } else {
                            val featured = filteredCircles.first()
                            // The ring: all my circles at a glance, when there are enough to make one.
                            if (filteredCircles.size >= 3 && searchQuery.isBlank()) item(key = "ring") {
                                CirclesRing(filteredCircles, unread, onOpen, spinKey = ringSpin)
                            }
                            item(key = "featured_${featured.id}") {
                                CirclesReveal(1, Modifier.animateItem()) { FeaturedCircleCard(featured, unread = unread[featured.id], muted = notify?.forCircle(featured.id)?.mode == com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode.Muted) { onOpen(featured.id) } }
                            }
                            if (filteredCircles.size > 1) {
                                item(key = "all_circles") {
                                    CirclesReveal(2, Modifier.animateItem()) {
                                        Column {
                                            CirclesSectionTitle(if (selectedSpace == "All") "All circles" else "$selectedSpace circles")
                                            filteredCircles.drop(1).forEachIndexed { i, c ->
                                                if (i > 0) CirclesRowDivider(startInset = 56.dp + 14.dp)
                                                CircleRow(c, unread[c.id], notify?.forCircle(c.id)?.mode == com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode.Muted) { onOpen(c.id) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showJoin) JoinSheet(
        join, onHideJoin, onPaste, onJoinName, onJoin,
        account = account, onLink = onLink, onSwitch = onSwitch, onDismissConflict = onDismissConflict
    )
}

@Composable
private fun Note(f: CirclesFailure, onRefresh: () -> Unit) {
    StatusLine(StatusKind.Warning, f.message, actionLabel = "Retry", onAction = onRefresh)
}

/** While the list loads: a static cover block and three row shapes (no shimmer, no idle animation). */
@Composable
private fun CircleListSkeleton() {
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = "Loading your circles" },
        verticalArrangement = Arrangement.spacedBy(MM.space.l)
    ) {
        Box(Modifier.fillMaxWidth().height(184.dp).background(MM.colors.surfaceSunk, MM.radius.card))
        repeat(3) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                Box(Modifier.size(44.dp).background(MM.colors.surfaceSunk, MM.radius.small))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Box(Modifier.fillMaxWidth(0.5f).height(MM.space.m).background(MM.colors.surfaceSunk, MM.radius.small))
                    Box(Modifier.fillMaxWidth(0.3f).height(MM.space.s + MM.space.xs).background(MM.colors.surfaceSunk, MM.radius.small))
                }
            }
        }
    }
}

/** A space filter: "All · 4", tinted when chosen. */
@Composable
private fun SpaceTab(label: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    val c = MM.colors
    Box(
        Modifier.heightIn(min = 40.dp).clip(CircleShape).background(if (selected) c.accentWash else Color.Transparent)
            .clickable(role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }.padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            if (selected) "$label · $count" else label, style = MM.type.bodyStrong.copy(fontSize = 13.sp),
            color = if (selected) c.accent else c.inkSecondary
        )
    }
}

/** "Faith · Cell group · 6 members", in the space's own colour. */
private fun circleKindLine(c: Circle): String =
    "${circleSpace(c)} · ${c.groupWord} · ${if (c.memberCount == 1) "1 member" else "${c.memberCount} members"}"

/**
 * The circle you were last in leads, as a living card: its cover edge to edge (the painted field
 * when none is set) with the name and kind over it, and its description below.
 */
@Composable
private fun FeaturedCircleCard(c: Circle, modifier: Modifier = Modifier, unread: com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread? = null, muted: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(26.dp),
        color = MM.colors.surface,
        border = BorderStroke(1.dp, MM.colors.line),
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) { }
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(196.dp)) {
                CircleCoverImage(c.coverPath, c.template, c.space, c.id, Modifier.fillMaxSize(), contentDescription = null)
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(0.4f to Color.Transparent, 1f to MM.colors.scrim.copy(alpha = 0.78f))
                    )
                )
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        c.name, color = FixedWhite, fontFamily = com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily,
                        fontWeight = FontWeight.SemiBold, fontSize = 24.sp, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Text(circleKindLine(c), style = MM.type.caption, color = FixedWhite.copy(alpha = 0.9f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                val news = unread?.label()
                Text(
                    news ?: c.description.ifBlank { "Open ${c.name}" }, style = if (news != null) MM.type.bodyStrong else MM.type.secondary,
                    color = if (news != null) MM.colors.ink else MM.colors.inkSecondary,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                if (muted) Icon(Icons.Rounded.NotificationsOff, "Muted", tint = MM.colors.inkMuted, modifier = Modifier.size(16.dp).padding(end = 2.dp))
                if (unread != null && unread.any) UnreadPill(unread, muted) else Icon(Icons.Rounded.ChevronRight, null, tint = MM.colors.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
            }
        }
    }
}

/** One circle: a 56 dp cover, its name, its kind in the space's colour and one quiet line. */
@Composable
private fun CircleRow(c: Circle, unread: com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread? = null, muted: Boolean = false, onClick: () -> Unit) {
    val news = unread?.label()
    Row(
        Modifier.fillMaxWidth().clip(MM.radius.small).clickable(onClick = onClick).heightIn(min = 80.dp).padding(vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CircleCoverImage(c.coverPath, c.template, c.space, c.id, Modifier.size(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)), thumb = true)
        Column(Modifier.weight(1f)) {
            Text(
                c.name, style = MM.type.bodyStrong.copy(fontSize = 16.sp, fontWeight = if (news != null) FontWeight.Bold else FontWeight.SemiBold),
                color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            Text(circleKindLine(c), style = MM.type.caption, fontWeight = FontWeight.SemiBold, color = spaceInk(c), maxLines = 1, overflow = TextOverflow.Ellipsis)
            // What's new takes the description's place; with nothing new the row is calm.
            if (news != null) {
                Text(news, style = MM.type.secondary, fontWeight = FontWeight.SemiBold, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            } else if (c.description.isNotBlank()) {
                Text(c.description, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (muted) Icon(Icons.Rounded.NotificationsOff, "Muted", tint = MM.colors.inkMuted, modifier = Modifier.size(16.dp))
        if (unread != null && unread.any) UnreadPill(unread, muted)
        else Icon(Icons.Rounded.ChevronRight, null, tint = MM.colors.inkFaint, modifier = Modifier.size(MMSize.iconSmall))
    }
}

/** The space's colour as readable text: gold ink for faith, the accent for work. */
@Composable
private fun spaceInk(c: Circle): Color = when (circleSpace(c)) {
    "Faith" -> MM.colors.goldInk
    else -> spaceTint(c)
}

/** What a code leads to, shown before the person joins. A pack cover shows as is; an uploaded one needs membership, so the type's picture stands in. */
@Composable
private fun JoinPreviewCard(p: InvitePreview) {
    MMCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            CircleCoverImage(p.coverPath, p.template, p.space, circleId = null, modifier = Modifier.size(56.dp).clip(MM.radius.card), thumb = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                Text(p.name, style = MM.type.heading, color = MM.colors.ink)
                Text(
                    "${spaceLabel(p.space)} · ${p.memberCount} ${if (p.memberCount == 1) "member" else "members"}",
                    style = MM.type.caption,
                    color = MM.colors.inkSecondary
                )
                p.inviterName?.let { Text("Invited by $it", style = MM.type.secondary, color = MM.colors.inkSecondary) }
            }
        }
    }
}

@Composable
fun JoinSheet(
    join: JoinUiState,
    onDismiss: () -> Unit,
    onPaste: (String) -> Unit,
    onName: (String) -> Unit,
    onJoin: () -> Unit,
    account: AccountUiState? = null,
    onLink: (android.content.Context) -> Unit = {},
    onSwitch: () -> Unit = {},
    onDismissConflict: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    CircleSheet(onDismiss) {
        Text("Join a circle", style = MM.type.title, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
        Text("Paste the code, the link, or the whole message you were sent.", style = MM.type.secondary, color = MM.colors.inkSecondary)
        if (account != null && !account.linked) {
            CirclesSignInPrompt(account, "Joining from a new phone? Sign in first and your other circles come with you.", onLink, onSwitch, onDismissConflict)
        }
        CircleField(
            join.input, onPaste, "Invite code or message", placeholder = "GRACE-7K2Q", minLines = 2, maxLines = 4,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextAction("Paste from clipboard", { clipboard.getText()?.text?.let(onPaste) })
        }
        if (join.input.isNotBlank()) {
            if (join.code != null) StatusLine(StatusKind.Info, "Found the code ${join.code}.")
            else StatusLine(StatusKind.Warning, "No code found yet. A code looks like GRACE-7K2Q.")
        }
        join.preview?.let { JoinPreviewCard(it) }
        join.previewError?.let { StatusLine(StatusKind.Warning, it) }
        CircleField(join.name, onName, "Your name in this circle", placeholder = "How should people see you?")
        join.error?.let { StatusLine(StatusKind.Error, it) }
        if (join.pending) StatusLine(StatusKind.Info, "Request sent. An admin will let you in once they've checked it.")
        if (!join.pending) PrimaryButton(if (join.busy) "Joining..." else "Join", onJoin, enabled = join.canJoin, modifier = Modifier.fillMaxWidth())
    }
}

/** "New in 2 circles: 5 messages, 1 post". Null when nothing is new, so the line disappears. */
internal fun unreadSummary(circles: List<Circle>, unread: Map<String, com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread>): String? {
    val news = circles.mapNotNull { unread[it.id]?.takeIf { u -> u.any } }
    if (news.isEmpty()) return null
    val msgs = news.sumOf { it.chat }; val posts = news.sumOf { it.posts }
    val more = news.any { it.chatMore || it.postsMore }
    val parts = buildList {
        if (msgs > 0) add(if (msgs == 1) "1 message" else "$msgs messages")
        if (posts > 0) add(if (posts == 1) "1 post" else "$posts posts")
    }.joinToString(", ") + if (more) " and more" else ""
    return if (news.size == 1) "New in 1 circle: $parts" else "New in ${news.size} circles: $parts"
}

/**
 * How much is new, as a small pill. Messages for me (mentions, replies) use the accent; everything else is quiet,
 * and a muted circle's count is quieter still. Never red: these are invitations, not alarms.
 */
@Composable
internal fun UnreadPill(u: com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread, muted: Boolean) {
    val strong = u.forMe > 0 || (!muted && u.chat > 0)
    val n = u.total
    val text = if (u.chatMore || u.postsMore || n > 99) "99+".takeIf { n > 99 } ?: "$n+" else "$n"
    Surface(
        shape = MM.radius.pill,
        color = if (strong) MM.colors.accent else MM.colors.surfaceSunk,
        modifier = Modifier.semantics { contentDescription = (u.label() ?: "") + if (u.forMe > 0) ", including ${u.forMe} for you" else "" }
    ) {
        Text(
            if (u.forMe > 0) "@ $text" else text,
            style = MM.type.caption, fontWeight = FontWeight.SemiBold,
            color = if (strong) MM.colors.onAccent else MM.colors.inkSecondary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}
