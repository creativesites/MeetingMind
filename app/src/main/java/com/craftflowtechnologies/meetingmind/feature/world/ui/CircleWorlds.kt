package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.IconButton
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import com.craftflowtechnologies.meetingmind.core.circles2.CHAT_EMOJI
import com.craftflowtechnologies.meetingmind.core.circles2.MessageReaction
import com.craftflowtechnologies.meetingmind.core.circles2.PollState
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.ReactionKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.feature.circles2.HomeNav
import com.craftflowtechnologies.meetingmind.feature.circles2.relativeTime
import com.craftflowtechnologies.meetingmind.feature.circles2.rememberHeaderFold
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleLook
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSceneData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSpot
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.SeaScene
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import com.craftflowtechnologies.meetingmind.feature.circles2.LocalReadingPost
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * A live island that fills the screen. Closed, a small card and [dock] sit under it. [open], the
 * app's own page fills the screen under a window on the island, which folds away as the page scrolls
 * or while typing ([keyboardUp]), so reading and writing are never squeezed.
 */
@Composable
fun WorldShell(
    scene: WorldScene,
    open: Boolean,
    onClose: () -> Unit,
    onTap: (WorldTap) -> Unit,
    tag: String,
    pageTitle: String,
    modifier: Modifier = Modifier,
    handle: WorldHandle? = null,
    keyboardUp: Boolean = false,
    /** How much of the island shows above an open page. */
    windowHeight: Dp = 150.dp,
    top: @Composable RowScope.() -> Unit,
    card: @Composable () -> Unit,
    dock: @Composable () -> Unit = {},
    pageActions: @Composable RowScope.() -> Unit = {},
    page: @Composable ColumnScope.() -> Unit
) {
    BackHandler(open, onClose)
    var cardHeight by remember { mutableStateOf(0) }
    BoxWithConstraints(modifier.fillMaxSize().background(MM.colors.background).testTag(tag)) {
        val density = LocalDensity.current
        val statusTop = with(density) { WindowInsets.statusBars.getTop(this).toDp() }
        val window = statusTop + windowHeight
        val fold = rememberHeaderFold(windowHeight)
        val covered = if (open) 0f else with(density) { cardHeight.toDp() } / maxHeight
        // The camera frames for where the card is, so what matters stays above it.
        WorldView(scene, Modifier.fillMaxSize(), cardShare = covered.coerceIn(0f, .55f), handle = handle, onTap = onTap)
        if (!open) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = top
            )
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { cardHeight = it.height }) {
                card()
                dock()
            }
        } else {
            val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
            val shown = if (keyboardUp) statusTop + 4.dp else window - windowHeight * fold.fraction
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(maxHeight - shown)
                    .shadow(14.dp, shape).clip(shape).background(MM.colors.background).testTag("world_page")
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose, modifier = Modifier.testTag("world_close")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back to the island", tint = MM.colors.ink)
                    }
                    Text(pageTitle, style = MM.type.heading, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).semantics { heading() })
                    pageActions()
                }
                // The page starts below the status bar already, so it must not leave room for it again.
                Column(Modifier.fillMaxWidth().weight(1f).consumeWindowInsets(WindowInsets.statusBars).nestedScroll(fold.connection), content = page)
            }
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

/** One circle: its island, the card for the place you are standing at, and its pages full screen. */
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
    homeNav: HomeNav,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    keyboardUp: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onInvite: (() -> Unit)?,
    menu: @Composable (tint: Color) -> Unit,
    dock: @Composable (onTab: (CircleTab) -> Unit) -> Unit,
    page: @Composable ColumnScope.(onTab: (CircleTab) -> Unit) -> Unit,
    /** The words in the message box, shown only on my own big screen. */
    draft: String = ""
) {
    val circle = state.circle ?: return
    val handle = rememberWorldHandle()
    val reduced = LocalCompanionReducedMotion.current ?: (MM.motion.reduced || rememberSystemAnimationScale() == 0f)

    // Where the person last walked to from here. A change from anywhere else (a notification, search, a
    // "See all") is someone asking for the page, so it opens.
    var walked by rememberSaveable(circle.id) { mutableStateOf(CircleTab.Home) }
    LaunchedEffect(tab) { if (tab != walked) { walked = tab; onOpen(true) } }
    fun walk(to: CircleTab) { walked = to; onTab(to) }
    fun openPage(to: CircleTab) { walk(to); onOpen(true) }
    /** The dock: go to a place; touch it again (or while a page is open) for its page. */
    fun pick(to: CircleTab) { if (open || to == tab) openPage(to) else walk(to) }

    var homeAt by rememberSaveable(circle.id) { mutableStateOf(0) }
    var postAt by rememberSaveable(circle.id) { mutableStateOf(0) }
    var personAt by rememberSaveable(circle.id) { mutableStateOf(0) }
    var atScreen by rememberSaveable(circle.id) { mutableStateOf(false) }
    var light by rememberSaveable(circle.id) { mutableStateOf<DayTime?>(null) }

    val dayOf: (Long) -> String = { CircleHomeDigest.daysUntil(now, it).replaceFirstChar(Char::uppercase) }
    val ago: (Long) -> String = { relativeTime(now, it) }
    val slides = homeSlides(state, now, ago, dayOf)
    val slide = slides[homeAt.mod(slides.size)]
    val posts = boardPosts(state)
    val post = posts.getOrNull(postAt.mod(maxOf(1, posts.size)))
    val others = state.members.filter { it.uid != state.myUid }.sortedWith(compareBy({ !it.role.canModerate }, { it.displayName.lowercase() }))
    val person = others.getOrNull(personAt.mod(maxOf(1, others.size)))

    // The chat on the big screen: the newest unless the person has stepped back. A new one waits for its letter to land.
    val talk = chat.messages.filter { !it.deleted }
    val newest = talk.lastOrNull()?.id
    var landed by remember(circle.id) { mutableStateOf<String?>(null) }
    var picked by remember(circle.id) { mutableStateOf<String?>(null) }
    var playing by remember(circle.id) { mutableStateOf(false) }
    LaunchedEffect(newest) {
        if (landed != null && !reduced) delay(1_500)
        landed = newest
        if (!playing) picked = null
    }
    val at = talk.indexOfFirst { it.id == (picked ?: landed) }.let { if (it < 0) talk.lastIndex else it }
    val said = talk.getOrNull(at)

    var poll by remember(said?.pollId) { mutableStateOf<PollState?>(null) }
    val pollId = said?.pollId?.takeIf { tab == CircleTab.Chat }
    if (pollId != null) LaunchedEffect(pollId) { chatActions.pollFor(pollId).collect { if (it is DataState.Ready) poll = it.value } }
    // The newest prayer chain (or the one on the screen), so its hours can be candles round the fire. Only on Chat.
    val chainId = if (tab == CircleTab.Chat) said?.chainId ?: talk.lastOrNull { it.kind == MessageKind.Chain }?.chainId else null
    var chain by remember(chainId) { mutableStateOf<ChainState?>(null) }
    if (chainId != null) LaunchedEffect(chainId) { chatActions.chainFor(chainId).collect { if (it is DataState.Ready) chain = it.value } }
    var reactions by remember(said?.id) { mutableStateOf<List<MessageReaction>>(emptyList()) }
    val reactingTo = said?.id?.takeIf { tab == CircleTab.Chat }
    if (reactingTo != null) LaunchedEffect(reactingTo) { chatActions.reactionsFor(reactingTo).collect { reactions = it } }

    fun speak(i: Int) {
        val m = talk.getOrNull(i.mod(maxOf(1, talk.size))) ?: return
        picked = m.id
        handle.act("speak:${m.authorUid}")
    }
    LaunchedEffect(playing, at) {
        if (!playing) return@LaunchedEffect
        delay(2_600)
        if (tab != CircleTab.Chat || open || at >= talk.lastIndex) playing = false else speak(at + 1)
    }

    // The screen is repainted when typing pauses, not on every letter.
    var shownDraft by remember(circle.id) { mutableStateOf("") }
    LaunchedEffect(draft) { if (draft.isNotBlank() && !reduced) delay(300); shownDraft = draft.trim() }

    val data = circleSceneData(state, chat, tab, now, chain, dayOf) ?: return
    val screen = when {
        tab == CircleTab.Chat && said != null -> messageCard(said, at, talk.size, said.authorUid == state.myUid, ago(said.createdAt), poll, chain).copy(
            talk = talkLines(talk, at, state.myUid),
            draft = if (at == talk.lastIndex) shownDraft else "",
            note = if (at == talk.lastIndex) typingLine(chat.typing) else ""
        )
        else -> slide.card
    }
    // With Updates open, the board and the tree follow the post being read.
    var readingId by remember(circle.id) { mutableStateOf<String?>(null) }
    val reading = if (open && tab == CircleTab.Updates) posts.firstOrNull { it.post.id == readingId } else null
    val onBoard = reading ?: post
    val board = onBoard?.takeIf { tab == CircleTab.Updates }?.let { postCard(it, posts.indexOf(it), posts.size, ago(it.post.createdAt)) }
    val look = CircleLook(
        screen = screen, board = board, speaker = said?.authorUid?.takeIf { tab == CircleTab.Chat }, person = person?.uid,
        post = onBoard?.post?.id, reader = reading?.post?.takeUnless { it.anonymous }?.authorUid, atScreen = atScreen && tab == CircleTab.Home && !open, window = open, light = light
    )
    val scene = remember(data, look) { CircleScene(data, look) }

    // The island answers what just happened. Nothing fires while the circle is still loading.
    val settled = !state.loading && !chat.loading
    var last by remember(circle.id) { mutableStateOf<Pair<CircleSceneData, Boolean>?>(null) }
    LaunchedEffect(data, settled) {
        last?.let { (before, wasSettled) -> circleReaction(before, data, wasSettled && settled)?.let(handle::act) }
        last = data to settled
    }

    val pageTitle = when (tab) {
        CircleTab.Home -> circle.name
        CircleTab.Updates -> "Updates"
        CircleTab.Chat -> "Chat"
        CircleTab.People -> "People"
    }

    @Composable
    fun card() {
        val page = CardAction("Open $pageTitle", tag = "world_open") { openPage(tab) }
        when (tab) {
            CircleTab.Home -> {
                val actions = buildList {
                    val p = slide.post
                    val e = slide.event
                    when {
                        e != null -> add(CardAction("See the gathering", main = true) { feed.onOpenEvent(e) })
                        p == null -> add(CardAction("Say hello", main = true) { feed.onStartPost(PostType.Note) })
                        p.type == PostType.Prayer && !p.isResolved -> {
                            val prayed = posts.firstOrNull { it.post.id == p.id }?.prayedByMe == true
                            add(CardAction(if (prayed) "Praying ✓" else "I’m praying", main = true) { feed.onPray(p) })
                        }
                        else -> {
                            val kind = if (circle.isWork) ReactionKind.Ack else ReactionKind.Celebrate
                            val mine = posts.firstOrNull { it.post.id == p.id }?.myReaction == kind
                            add(CardAction(if (mine) "Sent ✓" else if (circle.isWork) "On it" else "Celebrate", main = true) { feed.onReact(p, kind) })
                        }
                    }
                    if (p != null) add(CardAction("Reply") { feed.onOpenThread(p) })
                    add(CardAction(if (atScreen) "Whole island" else "Big screen", tag = "world_screen") { atScreen = !atScreen })
                    add(CardAction("Catch me up") { homeNav.onCatchUp() })
                }
                val many = slides.size > 1
                StationCard(
                    title = slide.card.kicker, position = if (many) "${homeAt.mod(slides.size) + 1} of ${slides.size}" else "",
                    line = listOf(slide.card.by, slide.card.body).filter { it.isNotEmpty() }.joinToString(": "),
                    onPrevious = if (many) ({ homeAt-- }) else null, onNext = if (many) ({ homeAt++ }) else null,
                    actions = actions, more = CardAction("Open ${circle.name}", tag = "world_open") { openPage(tab) },
                    extra = {
                        val name = when (light) { null -> "Clock"; DayTime.DAY -> "Day"; DayTime.DUSK -> "Dusk"; DayTime.NIGHT -> "Night" }
                        ReactionPill("Light: $name", light != null) { light = if (light == null) DayTime.DAY else DayTime.entries.getOrNull(light!!.ordinal + 1) }
                    }
                )
            }
            CircleTab.Updates -> if (post == null) StationCard(
                title = "Updates", line = "Nothing posted yet. The first one hangs here.",
                actions = listOf(CardAction("New post", main = true) { feed.onNewPost() }), more = page
            ) else {
                val p = post.post
                val prayer = p.type == PostType.Prayer && !p.isResolved
                val kind = if (circle.isWork) ReactionKind.Ack else ReactionKind.Celebrate
                StationCard(
                    title = "Updates", position = "${postAt.mod(posts.size) + 1} of ${posts.size}",
                    line = "${board?.by} · ${board?.kicker}. It’s on the board above the tree.",
                    onPrevious = if (posts.size > 1) ({ postAt-- }) else null, onNext = if (posts.size > 1) ({ postAt++ }) else null,
                    actions = listOf(
                        if (prayer) CardAction(if (post.prayedByMe) "Praying ✓" else "I’m praying", main = true) { feed.onPray(p) }
                        else CardAction(if (post.myReaction == kind) "Sent ✓" else if (circle.isWork) "On it" else "Celebrate", main = true) { feed.onReact(p, kind) },
                        CardAction("Reply") { feed.onOpenThread(p) }, CardAction("New post") { feed.onNewPost() }
                    ), more = page
                )
            }
            CircleTab.Chat -> if (said == null) StationCard(
                title = "Chat", line = if (chat.loading) "Opening the chat…" else "No messages yet. Pull up a seat.",
                actions = listOf(CardAction("Write something", main = true) { openPage(tab) }), more = page
            ) else StationCard(
                title = screen.by, position = "${at + 1} of ${talk.size}", line = screen.body,
                onPrevious = if (talk.size > 1) ({ playing = false; speak(at - 1) }) else null,
                onNext = if (talk.size > 1) ({ playing = false; speak(at + 1) }) else null,
                extra = {
                    CHAT_EMOJI.take(4).forEach { emoji ->
                        ReactionPill(emoji, reactions.firstOrNull { it.mine }?.emoji == emoji) {
                            chatActions.onToggleReaction(said.id, emoji, reactions)
                            handle.act("react")
                        }
                    }
                },
                actions = listOf(
                    CardAction("Reply", main = true) { chatActions.onReply(said); openPage(tab) },
                    CardAction(if (playing) "Pause" else "Play", tag = "world_play") {
                        playing = !playing
                        if (playing) speak(if (at >= talk.lastIndex) 0 else at)
                    }
                ),
                more = CardAction("All messages", tag = "world_open") { openPage(tab) }
            )
            CircleTab.People -> {
                val waiting = if (state.isAdmin) state.joinRequests.firstOrNull() else null
                val actions = buildList {
                    if (person != null) {
                        add(CardAction("👋 Wave", main = true) { handle.act("wave:${person.uid}") })
                        add(CardAction("Message") { chatActions.onDraft("@${person.displayName} "); openPage(CircleTab.Chat) })
                        add(CardAction("Profile") { members.onMemberClick(person) })
                    }
                    // Someone at the door comes first after saying hello, so it is never scrolled out of sight.
                    if (waiting != null) add(minOf(1, size), CardAction("Let ${waiting.displayName.substringBefore(' ')} in", main = person == null) { members.onDecideJoin(waiting, true) })
                    if (onInvite != null) add(CardAction("Invite") { onInvite() })
                }
                val many = others.size > 1
                StationCard(
                    title = person?.displayName ?: "People", position = if (many) "${personAt.mod(others.size) + 1} of ${others.size}" else "",
                    line = listOfNotNull(
                        person?.let { it.title?.takeIf(String::isNotBlank) ?: it.role.label } ?: "It’s just you so far.",
                        person?.let { m -> posts.count { it.post.authorUid == m.uid && !it.post.anonymous } }?.takeIf { it > 0 }?.let { if (it == 1) "1 post" else "$it posts" },
                        waiting?.let { "${it.displayName} is waiting to join" }
                    ).joinToString(" · "),
                    onPrevious = if (many) ({ personAt-- }) else null, onNext = if (many) ({ personAt++ }) else null,
                    actions = actions, more = page
                )
            }
        }
    }

    WorldShell(
        scene = scene, open = open, onClose = { onOpen(false) }, handle = handle, keyboardUp = keyboardUp, tag = "world_circle",
        // Home looks out on the big screen and Updates on the tree, so their windows are taller.
        windowHeight = if (tab == CircleTab.Home || tab == CircleTab.Updates) 220.dp else 150.dp,
        pageTitle = pageTitle,
        onTap = { tap ->
            when (tap.kind) {
                WorldTap.Kind.SPOT -> CircleSpot.entries.firstOrNull { it.name == tap.id }?.let { pick(it.tab()) }
                WorldTap.Kind.SCREEN -> if (tab == CircleTab.Chat) openPage(tab) else if (tab == CircleTab.Home) { if (open) homeAt++ else atScreen = !atScreen }
                // Dragging the screen: rightwards goes back through what was said, leftwards forward again.
                WorldTap.Kind.NEWER -> if (tab == CircleTab.Chat) { playing = false; if (at > 0) speak(at - 1) } else if (tab == CircleTab.Home) homeAt--
                WorldTap.Kind.OLDER -> if (tab == CircleTab.Chat) { playing = false; if (at < talk.lastIndex) speak(at + 1) } else if (tab == CircleTab.Home) homeAt++
                WorldTap.Kind.POST -> state.posts.firstOrNull { it.post.id == tap.id }?.let {
                    postAt = posts.indexOfFirst { p -> p.post.id == tap.id }.coerceAtLeast(0); walk(CircleTab.Updates); feed.onOpenThread(it.post)
                }
                WorldTap.Kind.FACE -> state.members.firstOrNull { it.uid == tap.id }?.let { m ->
                    val mine = talk.lastOrNull { it.authorUid == m.uid }
                    val i = others.indexOfFirst { it.uid == m.uid }
                    when {
                        tab == CircleTab.People && i >= 0 && m.uid != person?.uid -> personAt = i
                        tab == CircleTab.Chat && mine != null && !open -> speak(talk.indexOf(mine))
                        else -> members.onMemberClick(m)
                    }
                }
                WorldTap.Kind.EVENT -> state.events.firstOrNull { it.id == tap.id }?.let(feed.onOpenEvent)
                else -> Unit
            }
        },
        top = {
            WorldGlass(Icons.AutoMirrored.Rounded.ArrowBack, "Back", "world_back", onBack)
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(MM.colors.surface.copy(alpha = .9f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(circle.name, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() })
                Text(
                    if (circle.memberCount == 1) "${circle.groupWord} · 1 member" else "${circle.groupWord} · ${circle.memberCount} members",
                    style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            WorldGlass(Icons.Rounded.Search, "Search in circle", "world_search", onSearch)
            Row(Modifier.clip(CircleShape).background(MM.colors.surface.copy(alpha = .9f))) { menu(MM.colors.ink) }
        },
        card = { card() },
        dock = { dock(::pick) },
        pageActions = {
            IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search in circle", tint = MM.colors.ink) }
            menu(MM.colors.ink)
        },
        page = {
            CompositionLocalProvider(LocalIslandPage provides true, LocalReadingPost provides { id: String? -> readingId = id }) {
                if (tab == CircleTab.Home) Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val next = state.events.filter { !it.cancelled && it.endsAt >= now }.minByOrNull { it.startsAt }
                    PageTile(if (state.unreadFeedCount > 0) "${state.unreadFeedCount} new" else "${posts.size}", "Updates", "world_tile_updates") { openPage(CircleTab.Updates) }
                    PageTile(if (chat.unread > 0) "${chat.unread} new" else "${talk.size}", "Chat", "world_tile_chat") { openPage(CircleTab.Chat) }
                    PageTile("${state.members.size}", "People", "world_tile_people") { openPage(CircleTab.People) }
                    if (next != null) PageTile(dayOf(next.startsAt), "Next up", "world_tile_event") { feed.onOpenEvent(next) }
                    // The button for what tapping or dragging the screen above does.
                    if (slides.size > 1) PageTile("${homeAt.mod(slides.size) + 1}/${slides.size}", "Screen ›", "world_tile_screen") { homeAt++ }
                }
                page(::pick)
            }
        }
    )
}

/** A shortcut on a circle's Home page. */
@Composable
private fun RowScope.PageTile(value: String, label: String, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(MM.colors.accentWash)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(label, style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1)
    }
}

/** Your circles as islands: step from one to the next, or open the whole list. */
@Composable
fun CirclesSeaWorld(
    circles: List<Circle>,
    unread: Map<String, CircleUnread>,
    onOpen: (String) -> Unit,
    onClassic: () -> Unit,
    list: @Composable ColumnScope.() -> Unit
) {
    var at by rememberSaveable { mutableStateOf(0) }
    var listOpen by rememberSaveable { mutableStateOf(false) }
    val shown = circles.take(SeaScene.MAX_ISLES)
    val i = if (shown.isEmpty()) -1 else at.mod(shown.size)
    // With no circles yet, the list is where creating and joining one lives.
    val open = listOpen || circles.isEmpty()
    val data = seaData(circles, unread).copy(selected = if (open) -1 else i, window = open)
    val scene = remember(data) { SeaScene(data) }
    WorldShell(
        scene = scene, open = open, onClose = { listOpen = false }, tag = "world_circles", pageTitle = "Your circles",
        onTap = { tap -> if (tap.kind == WorldTap.Kind.CIRCLE && circles.any { it.id == tap.id }) onOpen(tap.id) },
        top = {
            Spacer(Modifier.weight(1f))
            WorldGlass(Icons.Rounded.ViewAgenda, "Classic view", "world_classic", onClassic)
        },
        card = {
            val circle = shown.getOrNull(i)
            if (circle != null) {
                val fresh = unread[circle.id]?.total ?: 0
                StationCard(
                    title = circle.name, position = if (shown.size > 1) "${i + 1} of ${shown.size}" else "",
                    line = listOfNotNull(
                        circle.groupWord,
                        if (circle.memberCount == 1) "1 member" else "${circle.memberCount} members",
                        if (fresh > 0) "$fresh new" else null
                    ).joinToString(" · "),
                    onPrevious = if (shown.size > 1) ({ at-- }) else null, onNext = if (shown.size > 1) ({ at++ }) else null,
                    actions = listOf(CardAction("Step ashore", main = true, tag = "world_enter") { onOpen(circle.id) }),
                    more = CardAction("All circles", tag = "world_open") { listOpen = true }
                )
                Spacer(Modifier.navigationBarsPadding().height(12.dp))
            }
        },
        page = list
    )
}
