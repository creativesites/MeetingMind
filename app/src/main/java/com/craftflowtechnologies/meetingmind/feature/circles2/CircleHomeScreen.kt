package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material.icons.rounded.Public
import com.craftflowtechnologies.meetingmind.feature.world.ui.CircleWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable
import androidx.compose.runtime.Stable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.runtime.getValue
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.core.circles2.Circles2
import com.craftflowtechnologies.meetingmind.core.create.CreateChatCard
import com.craftflowtechnologies.meetingmind.core.create.CreateSeed
import com.craftflowtechnologies.meetingmind.feature.create.CreateHost
import com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesFailure
import com.craftflowtechnologies.meetingmind.core.circles2.CircleEvent
import com.craftflowtechnologies.meetingmind.core.circles2.Member
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostMeta
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.WhoCanInvite
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.ScreenHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.SegmentedControl
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.core.circles2.shareSpace
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** Entry point: wires the two view models and the sheets around [CircleHomeContent]. */
@Composable
fun CircleHomeScreen(circleId: String, onBack: () -> Unit, onOpenChurchPlans: () -> Unit = {}) {
    val context = LocalContext.current
    val repo = remember { Circles2.repository(context) }
    val home: CircleHomeViewModel = viewModel(key = "circle_home_$circleId", factory = CircleHomeViewModel.Factory(circleId, repo))
    val chat: ChatViewModel = viewModel(key = "circle_chat_$circleId", factory = ChatViewModel.Factory(circleId, repo))
    // Notification settings live on my account (shared by every circle), so one view model serves them all.
    val notifyVm: NotifySettingsViewModel = viewModel(key = "circles_notify", factory = NotifySettingsViewModel.Factory(repo))
    val notifyState by notifyVm.state.collectAsState()
    var showAllNotify by remember { mutableStateOf(false) }
    var showTray by remember { mutableStateOf(false) }
    var shareSource by remember { mutableStateOf<ShareSource?>(null) }
    val setCircleMuted: (Boolean) -> Unit = { muted ->
        notifyVm.setCircle(circleId, if (muted) com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode.Muted else com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode.All)
    }
    val state by home.state.collectAsStateWithLifecycle()
    val chatState by chat.state.collectAsStateWithLifecycle()
    val draft by chat.draft.collectAsStateWithLifecycle()
    val composer by home.composer.collectAsStateWithLifecycle()
    val savedDraft by home.savedDraft.collectAsStateWithLifecycle()
    val commentDraft by home.commentDraft.collectAsStateWithLifecycle()
    val thread by home.thread.collectAsStateWithLifecycle()
    val invite by home.invite.collectAsStateWithLifecycle()
    val pollDraft by chat.pollDraft.collectAsStateWithLifecycle()
    val settings by rememberCompanionSettings()
    val companionId = settings.form?.name?.lowercase()
    val account: AccountViewModel = viewModel(factory = AccountViewModel.Factory(repo))
    val accountState by account.state.collectAsStateWithLifecycle()
    val create = rememberCreateController()

    var tab by rememberSaveable { mutableStateOf(CircleTab.Home) }
    var updatesFilter by remember { mutableStateOf<String?>(null) }
    var showRhythm by remember { mutableStateOf(false) }
    var showMedia by remember { mutableStateOf(false) }
    var deckCards by remember { mutableStateOf<List<CircleHomeDigest.DeckCard>?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showTypes by remember { mutableStateOf(false) }
    var showInvite by remember { mutableStateOf(false) }
    var showCard by remember { mutableStateOf(false) }
    var showCelebrate by remember { mutableStateOf(false) }
    var chainTitle by remember { mutableStateOf<String?>(null) }
    var chainPost by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf<Post?>(null) }
    var updating by remember { mutableStateOf<Post?>(null) }
    var reporting by remember { mutableStateOf<Post?>(null) }
    var reportingMessage by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage?>(null) }
    var deleting by remember { mutableStateOf<Post?>(null) }
    // Asked before it happens: removing someone and deleting a comment can't be undone.
    var removingMember by remember { mutableStateOf<Member?>(null) }
    var deletingComment by remember { mutableStateOf<Pair<String, com.craftflowtechnologies.meetingmind.core.circles2.Comment>?>(null) }
    var titling by remember { mutableStateOf<Member?>(null) }
    var openingEvent by remember { mutableStateOf<CircleEvent?>(null) }
    var showEventForm by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<CircleEvent?>(null) }
    var activeVerse by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference?>(null) }
    var activeMemberInfo by remember { mutableStateOf<Member?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var targetChatMessageId by remember { mutableStateOf<String?>(null) }
    val eventRsvps by home.eventRsvps.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    // "2 min ago" and "Yesterday" move on while the page stays open: a tick each minute, only while it shows.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val minute by produceState(System.currentTimeMillis(), lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) { value = System.currentTimeMillis(); kotlinx.coroutines.delay(60_000L) }
        }
    }
    val now = remember(state.posts, chatState.messages, minute) { System.currentTimeMillis() }

    LaunchedEffect(home) { home.messages.collect { snackbar.showSnackbar(it) } }
    // The second leader of a church circle: one uninvited offer, through the paywall gate.
    LaunchedEffect(home) {
        home.churchSecondLeader.collect {
            if (com.craftflowtechnologies.meetingmind.core.billing.PaywallGate.mayShow(context, com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.CHURCH)) {
                com.craftflowtechnologies.meetingmind.core.billing.PaywallGate.markShown(context, com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.CHURCH)
                onOpenChurchPlans()
            }
        }
    }
    LaunchedEffect(chat) { chat.notices.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(circleId) {
        com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.foregroundAlerts.collect { alert ->
            if (alert.circleId == circleId) {
                val res = snackbar.showSnackbar(
                    message = "${alert.title}: ${alert.body}",
                    actionLabel = "View"
                )
                if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    tab = when {
                        alert.destination == com.craftflowtechnologies.meetingmind.core.circles2.CircleDestination.Chat -> CircleTab.Chat
                        alert.postId != null -> CircleTab.Updates
                        else -> CircleTab.Home
                    }
                    alert.postId?.let(home::openThread)
                }
            }
        }
    }
    // A tapped notification for this circle: land on the right tab, and open the post it is about.
    val target by com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.pendingTarget.collectAsState()
    LaunchedEffect(target) {
        val t = target ?: return@LaunchedEffect
        if (t.circleId != circleId) return@LaunchedEffect
        showSettings = false
        tab = when {
            t.destination == com.craftflowtechnologies.meetingmind.core.circles2.CircleDestination.Chat -> CircleTab.Chat
            t.postId != null -> CircleTab.Updates
            else -> CircleTab.Home
        }
        t.postId?.let(home::openThread)
        // A mention or reply opens the chat at that message; plain chat pushes open at the first unread one.
        t.messageId?.let { targetChatMessageId = it }
        com.craftflowtechnologies.meetingmind.core.circles2.CircleDeepLinks.consumeTarget()
    }
    // Read state follows what is on screen (ChatTab reports it); reading the chat clears its notification.
    LaunchedEffect(tab, chatState.unread) {
        if (tab == CircleTab.Chat && chatState.unread == 0) com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.cancelChat(context, circleId)
    }
    DisposableEffect(circleId, tab) {
        com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.activeCircleId = circleId
        com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.activeDestination = when (tab) {
            CircleTab.Chat -> com.craftflowtechnologies.meetingmind.core.circles2.CircleDestination.Chat
            CircleTab.Home, CircleTab.Updates, CircleTab.People -> com.craftflowtechnologies.meetingmind.core.circles2.CircleDestination.Feed
        }
        onDispose {
            if (com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.activeCircleId == circleId) {
                com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.activeCircleId = null
                com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.activeDestination = null
            }
        }
    }
    BackHandler(showSettings) { showSettings = false }

    val circle = state.circle
    // The circle's pages and sheets wear its island's colours.
    com.craftflowtechnologies.meetingmind.ui.theme.IslandTheme(circle?.shareSpace ?: "faith") {
    if (showSettings && circle != null) {
        val coverUi by home.cover.collectAsState()
        CircleSettingsContent(
            coverBusy = coverUi.busy, coverNote = coverUi.note,
            circle = circle, me = state.me, onBack = { showSettings = false },
            onSave = home::saveSettings, onCover = home::setCover, onMute = setCircleMuted, onLeave = { home.leave { CircleRhythm.clear(context, circleId); com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.cancelCircle(context, circleId); onBack() } },
            account = accountState, onLink = account::link, onSwitch = account::switchAccount, onDismissConflict = account::dismissConflict
        )
    } else {
        val feed = FeedActions(
            onPostsSeen = { ids -> com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.cancelPosts(context, circleId, home.onPostsSeen(ids)) },
            onNewPost = { showTypes = true },
            onPray = home::pray, onReact = { p, k -> home.react(p, k) },
            onOpenThread = { home.openThread(it.id) },
            onMarkAnswered = { home.markAnswered(it) },
            onTestimony = home::startTestimonyFrom,
            onUpdate = { updating = it }, onEdit = { editing = it }, onDelete = { deleting = it }, onReport = { reporting = it },
            onStartChain = { chainPost = it.id; chainTitle = it.body.take(100) },
            onApprove = home::approve, onReject = home::reject,
            onCelebrateAnswered = { p -> home.celebrateAnswered(p, companionId) },
            onPinPost = home::pinFeedPost,
            onOpenEvent = { openingEvent = it; home.openEvent(it.id) },
            onNewEvent = { editingEvent = null; showEventForm = true },
            onOpenChat = { tab = CircleTab.Chat },
            onStartPost = home::openComposer,
            onPhoto = home::addPhoto,
            onInvite = { home.createInvite(); showInvite = true },
            onOpenVerse = { activeVerse = it },
            onMemberClick = { idOrName ->
                activeMemberInfo = state.members.firstOrNull { it.uid == idOrName || it.displayName.equals(idOrName, ignoreCase = true) }
                    ?: Member(uid = idOrName, displayName = idOrName, role = com.craftflowtechnologies.meetingmind.core.circles2.Role.Member)
            },
            onPhotoRefused = { msg -> scope.launch { snackbar.showSnackbar(msg) } },
            onResumeDraft = home::resumeSavedDraft,
            onDiscardDraft = home::discardDraft,
            onSetWorkStatus = home::setWorkStatus,
            onToggleBookmark = home::toggleBookmark,
            onDismissCatchUp = home::markCatchUpSeen,
            onDismissPrompt = home::dismissTodayPrompt,
            onToggleChecklistItem = home::toggleChecklistItem,
            onSetDecisionStatus = home::setDecisionStatus,
            onReplaceDecision = home::replaceDecision,
            onClaimTask = home::claimTask
        )
        val chatActions = ChatActions(
            onDraft = chat::setDraft, onSeen = chat::onSeen, onSend = chat::send, onReply = chat::startReply, onCancelReply = chat::cancelReply,
            onEdit = chat::startEdit, onCancelEdit = chat::cancelEdit, onDelete = chat::delete, onReport = { reportingMessage = it },
            reactionsFor = chat::reactionsFor, onToggleReaction = chat::toggleReaction,
            pollFor = chat::pollFor, onVote = chat::vote, onClosePoll = chat::closePoll,
            chainFor = chat::chainFor, onClaim = chat::claimSlot, onRelease = chat::releaseSlot,
            onNewPoll = chat::openPollDraft, onShareCard = { showCard = true }, onStartChain = { chainPost = null; chainTitle = "" }, onCelebrate = { showCelebrate = true },
            onForward = chat::startForward, onCancelForward = chat::cancelForward,
            onPin = chat::pin, onUnpin = chat::unpin,
            onSendAttachment = chat::sendAttachment, onCancelUpload = chat::cancelUpload,
            onNotice = chat::notice,
            onPromoteToPost = { msg, type ->
                home.openWorkComposer(
                    type,
                    msg.text,
                    com.craftflowtechnologies.meetingmind.core.circles2.PostMeta(sourceKind = "chat", sourceId = msg.id)
                )
            }
        )
        CircleHomeContent(
            state = state, chat = chatState, draft = draft, tab = tab, onTab = { tab = it }, now = now,
            feed = feed, chatActions = chatActions,
            members = MemberActions(
                onInvite = { home.createInvite(); showInvite = true }, onSetRole = home::setRole, onRemove = { removingMember = it },
                onSetTitle = { titling = it }, onDecideJoin = home::decideJoin,
                onMemberClick = { activeMemberInfo = it },
                onUpdatePhoto = home::setProfilePhoto,
                onRemovePhoto = home::removeProfilePhoto,
                onSetExternal = home::setExternal
            ),
            snackbar = snackbar, onBack = onBack, onSettings = { showSettings = true },
            onInvite = { home.createInvite(); showInvite = true }, onSearch = { showSearch = true }, onRetry = { },
            savedDraft = savedDraft,
            targetChatMessageId = targetChatMessageId,
            onScrollHandled = { targetChatMessageId = null },
            // The dock's ＋ opens the share tray: write a post, or share something from the app this circle takes.
            onCompose = if (state.me != null) ({ showTray = true }) else null,
            homeNav = HomeNav(
                onOpenUpdates = { f -> updatesFilter = f; tab = CircleTab.Updates },
                onOpenPeople = { tab = CircleTab.People },
                onCatchUp = { deckCards = CircleHomeDigest.catchUp(state, System.currentTimeMillis()) }
            ),
            updatesFilter = updatesFilter,
            onFilterConsumed = { updatesFilter = null },
            onNotifications = { showRhythm = true },
            onMedia = { showMedia = true },
            onDecisions = { updatesFilter = "Decisions"; tab = CircleTab.Updates }
        )
    }

    // ---- sheets and dialogs ----
    if (showTypes && circle != null) PostTypeSheet(circle, state.isAdmin, onPick = { showTypes = false; home.openComposer(it) }, onDismiss = { showTypes = false })
    if (composer.open && circle != null) ComposerSheet(
        circle = circle,
        state = composer,
        onBody = home::setBody,
        onVerse = home::setVerse,
        onAnonymous = home::setAnonymous,
        onSend = home::submitPost,
        onDismiss = home::closeComposer,
        onRemovePhoto = home::removePhoto,
        onTypeChange = home::openComposer,
        onPhoto = home::addPhoto,
        onPhotoRefused = { scope.launch { snackbar.showSnackbar("That file couldn't be read or is too large.") } },
        onDiscardDraft = home::discardDraft,
        uploading = composer.uploading,
        isAdmin = state.isAdmin,
        members = state.members,
        meta = composer.meta,
        onMetaChange = home::setMeta
    )
    val threadPost = thread?.let { t -> state.posts.firstOrNull { it.post.id == t.postId }?.post }
    if (thread != null) ThreadSheet(
        post = threadPost,
        postGone = threadPost == null && !state.loading && state.circle != null,
        thread = thread,
        myUid = state.myUid,
        isAdmin = state.canModerate,
        now = now,
        // Read the thread when the tap lands: it may have closed in between, and a null here must not crash.
        onSend = { body -> thread?.postId?.let { home.comment(it, body) } },
        onDeleteComment = { c -> thread?.postId?.let { deletingComment = it to c } },
        onDismiss = home::closeThread,
        onMemberClick = { idOrName ->
            activeMemberInfo = state.members.firstOrNull { it.uid == idOrName || it.displayName.equals(idOrName, ignoreCase = true) }
                ?: Member(uid = idOrName, displayName = idOrName, role = com.craftflowtechnologies.meetingmind.core.circles2.Role.Member)
        },
        circleId = circle?.id,
        members = state.members,
        isWorkOrLearning = circle?.let { it.isWork || it.settings.space == "learning" } ?: false,
        draft = commentDraft,
        onDraftChange = home::setCommentDraft
    )
    activeMemberInfo?.let { m ->
        MemberInfoSheet(
            member = m,
            isMe = m.uid == state.myUid,
            me = state.me,
            onDismiss = { activeMemberInfo = null },
            onMessage = { _ ->
                activeMemberInfo = null
                tab = CircleTab.Chat
                chat.setDraft("@${m.displayName} ")
            },
            onSetTitle = { targetMember -> titling = targetMember; activeMemberInfo = null },
            onSetRole = { mem, role -> home.setRole(mem, role); activeMemberInfo = null },
            onRemove = { mem -> removingMember = mem; activeMemberInfo = null },
            circleId = circle?.id,
            onUpdatePhoto = home::setProfilePhoto,
            onRemovePhoto = home::removeProfilePhoto,
            isWork = circle?.isWork == true,
            onSetExternal = if (state.isAdmin && circle?.isWork == true) ({ mem, ext -> home.setExternal(mem, ext); activeMemberInfo = null }) else null
        )
    }
    activeVerse?.let { ref ->
        com.craftflowtechnologies.meetingmind.feature.scripture.VerseSheet(
            reference = ref,
            onDismiss = { activeVerse = null }
        )
    }
    if (showInvite) InviteSheet(
        state = invite,
        onCreate = home::createInvite,
        onDismiss = { showInvite = false; home.closeInvite() },
        onCreateEmailInvite = home::createEmailInvite
    )
    editing?.let { p -> TextEditSheet("Edit post", p.body, "Save", { home.editPost(p, it) }, { editing = null }) }
    updating?.let { p -> TextEditSheet("Post an update", "", "Post update", { home.addUpdate(p, it) }, { updating = null }) }
    reporting?.let { p -> ReportSheet({ home.report(p, it) }, { reporting = null }) }
    reportingMessage?.let { m -> ReportSheet({ chat.reportMessage(m, it) }, { reportingMessage = null }) }
    pollDraft?.let { d ->
        PollSheet(
            d,
            PollSheetActions(
                chat::setPollQuestion,
                chat::setPollOption,
                chat::addPollOption,
                chat::removePollOption,
                chat::setPollMulti,
                chat::createPoll,
                onCorrectOption = chat::setPollCorrectOption,
                onExplanation = chat::setPollExplanation
            ),
            chat::closePollDraft,
            space = circle?.shareSpace ?: "faith",
            onClosesAt = chat::setPollClosesAt
        )
    }
    CreateHost(create)
    titling?.let { m -> TextEditSheet("Title for ${m.displayName}", m.title.orEmpty(), "Save", { home.setTitle(m, it); titling = null }, { titling = null }) }
    val liveEvent = openingEvent?.let { o -> state.events.firstOrNull { it.id == o.id } ?: o }
    liveEvent?.let { e ->
        EventSheet(
            e, eventRsvps, state.myUid, state.canModerate,
            onRsvp = { home.rsvp(e.id, it) },
            onEdit = { openingEvent = null; home.openEvent(null); editingEvent = e; showEventForm = true },
            onCancel = { home.cancelEvent(e.id); openingEvent = null; home.openEvent(null) },
            onDismiss = { openingEvent = null; home.openEvent(null) },
            onClaimBringItem = { itemId, claim -> home.claimBringItem(e.id, itemId, claim) },
            isWork = circle?.isWork == true
        )
    }
    if (showEventForm && circle != null) {
        EventFormSheet(
            editingEvent, now,
            onSave = { d -> home.saveEvent(editingEvent?.id, d); showEventForm = false; editingEvent = null },
            onDismiss = { showEventForm = false; editingEvent = null },
            space = circle.settings.space
        )
    }
    if (showCard) ChatCardComposerSheet(space = circle?.settings?.space ?: "faith", onShare = { chat.shareCard(it) }, onDismiss = { showCard = false })
    chainTitle?.let { t -> ChainSheet(t, { chat.startChain(it, chainPost) }, { chainTitle = null; chainPost = null }) }
    if (showCelebrate) CelebrateSheet(companionId, { k, text -> chat.celebrate(k, text, companionId) }, { showCelebrate = false }, space = circle?.settings?.space ?: "faith")
    if (showSearch) {
        CircleSearchSheet(
            state = state,
            chat = chatState,
            now = now,
            onOpenPost = { post ->
                tab = CircleTab.Updates
                home.openThread(post.id)
            },
            onOpenChat = {
                tab = CircleTab.Chat
            },
            onOpenChatMessage = { messageId ->
                tab = CircleTab.Chat
                targetChatMessageId = messageId
            },
            onDismiss = { showSearch = false }
        )
    }
    if (showRhythm && circle != null) CircleRhythmSheet(
        circleId = circle.id, name = circle.name, isWork = circle.isWork, muted = state.me?.muted == true,
        onMute = setCircleMuted, onDismiss = { showRhythm = false },
        notifyContent = {
            CircleNotifyBody(
                circle.name, notifyState.prefs.forCircle(circle.id, state.me?.muted == true), notifyState.prefs, notifyState.saving,
                onOpenAll = { showRhythm = false; showAllNotify = true }, error = notifyState.error, onRetry = notifyVm::retry, standalone = false
            ) { mode, cats -> notifyVm.setCircle(circle.id, mode, cats) }
        }
    )
    if (showTray) circle?.let { c ->
        ShareTraySheet(c, onDismiss = { showTray = false }, onWrite = { home.openComposer(PostType.Note) }, onShare = { shareSource = it })
    }
    shareSource?.let { src ->
        ShareToCirclesSheet(
            source = src, preselectCircleId = circleId,
            onDismiss = { shareSource = null },
            onNavigateCreateCircle = {},
            onShared = { where -> scope.launch { snackbar.showSnackbar("Shared with $where") } }
        )
    }
    if (showAllNotify) CirclesNotificationSettingsDialog(notifyVm, circles = listOfNotNull(circle), onDismiss = { showAllNotify = false })
    // A mute made with an older version is carried into the new settings once.
    LaunchedEffect(state.me?.muted, notifyState.loading) { notifyVm.adoptLegacyMute(circleId, state.me?.muted == true) }
    if (showMedia && circle != null) {
        val allMedia = remember(state.posts) { state.posts.flatMap { it.post.attachments } }
        SharedMediaSheet(circle.id, allMedia, onDismiss = { showMedia = false })
    }
    val cards = deckCards
    if (cards != null && circle != null) {
        val closeDeck = { deckCards = null; home.markCatchUpSeen() }
        CatchUpDeckSheet(
            cards = cards, circle = circle, now = now,
            actions = FeedActions(
                onPray = home::pray,
                onReact = { p, k -> home.react(p, k) },
                onOpenThread = { p -> closeDeck(); tab = CircleTab.Updates; home.openThread(p.id) },
                onOpenEvent = { e -> closeDeck(); openingEvent = e; home.openEvent(e.id) }
            ),
            onDone = closeDeck
        )
    }
    deleting?.let { p ->
        AlertDialog(
            onDismissRequest = { deleting = null }, containerColor = MM.colors.surfaceRaised,
            title = { Text("Remove this post?", style = MM.type.heading, color = MM.colors.ink) },
            text = { Text("It disappears for everyone in the circle.", style = MM.type.body, color = MM.colors.inkSecondary) },
            confirmButton = { TextAction("Remove", { home.deletePost(p); deleting = null }) },
            dismissButton = { TextAction("Keep", { deleting = null }) }
        )
    }
    removingMember?.let { m ->
        AlertDialog(
            onDismissRequest = { removingMember = null }, containerColor = MM.colors.surfaceRaised,
            title = { Text("Remove ${m.displayName}?", style = MM.type.heading, color = MM.colors.ink) },
            text = { Text("They leave the circle and stop seeing new posts. They can join again with a new invite.", style = MM.type.body, color = MM.colors.inkSecondary) },
            confirmButton = { TextAction("Remove", { home.remove(m); removingMember = null }) },
            dismissButton = { TextAction("Keep", { removingMember = null }) }
        )
    }
    deletingComment?.let { (postId, c) ->
        AlertDialog(
            onDismissRequest = { deletingComment = null }, containerColor = MM.colors.surfaceRaised,
            title = { Text("Delete this comment?", style = MM.type.heading, color = MM.colors.ink) },
            text = { Text("It disappears for everyone in the circle.", style = MM.type.body, color = MM.colors.inkSecondary) },
            confirmButton = { TextAction("Delete", { home.deleteComment(postId, c.id); deletingComment = null }) },
            dismissButton = { TextAction("Keep", { deletingComment = null }) }
        )
    }
    }
}

/** The screen without view models: header, the active place and the thumb dock. Screenshot tests render this directly. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CircleHomeContent(
    state: CircleHomeUiState,
    chat: ChatUiState,
    draft: String,
    tab: CircleTab,
    onTab: (CircleTab) -> Unit,
    now: Long,
    feed: FeedActions,
    chatActions: ChatActions,
    members: MemberActions,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onInvite: () -> Unit,
    onRetry: () -> Unit = {},
    onSearch: () -> Unit = {},
    savedDraft: com.craftflowtechnologies.meetingmind.core.circles2.ComposerDraft? = null,
    targetChatMessageId: String? = null,
    onScrollHandled: () -> Unit = {},
    /** The dock's ＋. Null hides it (not a member yet, or still loading). */
    onCompose: (() -> Unit)? = null,
    homeNav: HomeNav = HomeNav(),
    updatesFilter: String? = null,
    onFilterConsumed: () -> Unit = {},
    onNotifications: () -> Unit = {},
    onMedia: () -> Unit = {},
    onDecisions: () -> Unit = {}
) {
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    // While typing, the dock steps aside so the message bar rides the keyboard.
    val showDock = !WindowInsets.isImeVisible
    val circle = state.circle
    val canInvite = circle != null && state.me != null && (state.isAdmin || circle.settings.whoCanInvite == WhoCanInvite.Members)
    var notifyDismissed by rememberSaveable(circle?.id) { mutableStateOf(false) }
    var notificationsEnabled by remember { mutableStateOf(com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.canPost(context)) }
    val permLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsEnabled = granted || com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier.canPost(context)
        if (!granted) {
            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(intent) }
        }
    }
    // The Home scene folds as the page scrolls up and opens again at the top (reduced motion: the same, it follows the finger).
    val fold = rememberHeaderFold(HEADER_TALL - HEADER_FOLDED)
    // The circle as a playable world: the same pages, over the circle's island. "Classic view" is one tap away.
    val worldPossible = worldAvailable() && circle != null && !state.gone
    var classicView by rememberSaveable(circle?.id) { mutableStateOf(false) }
    val world = worldPossible && !classicView
    var pageOpen by rememberSaveable(circle?.id) { mutableStateOf(false) }
    // Asked for from somewhere else while standing on the island: a message, a filter, a reply.
    LaunchedEffect(targetChatMessageId, updatesFilter, chat.replyTo?.id) {
        if (targetChatMessageId != null || updatesFilter != null || chat.replyTo != null) pageOpen = true
    }
    val menu: @Composable (tint: Color) -> Unit = { tint ->
        if (circle != null) {
            Box {
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreHoriz, "More for this ${circle.groupWord.lowercase()}", tint = tint) }
                DropdownMenu(
                    expanded = menuOpen, onDismissRequest = { menuOpen = false },
                    containerColor = MM.colors.surfaceRaised, shape = MM.radius.card
                ) {
                    CircleMenuItem(Icons.Rounded.NotificationsNone, "Notifications and daily rhythm") { menuOpen = false; onNotifications() }
                    CircleMenuItem(Icons.Rounded.PhotoLibrary, "Photos and files") { menuOpen = false; onMedia() }
                    if (circle.isWork) CircleMenuItem(Icons.Rounded.Gavel, "Decision ledger") { menuOpen = false; onDecisions() }
                    CircleMenuItem(Icons.Rounded.Settings, "Settings") { menuOpen = false; onSettings() }
                    if (worldPossible) CircleMenuItem(Icons.Rounded.Public, if (classicView) "World view" else "Classic view") {
                        menuOpen = false; classicView = !classicView
                    }
                }
            }
            com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
        }
    }
    // The page for the tab, with the dock: the same in the classic layout and over the island.
    val dock: @Composable (Circle, (CircleTab) -> Unit) -> Unit = { circle, pick ->
        // On the island with no page open nothing has been read yet, so both badges stay.
        val reading = !world || pageOpen
        CircleDock(
            tab = tab,
            isWork = circle.isWork,
            chatUnread = if (reading && tab == CircleTab.Chat) 0 else chat.unread,
            updatesUnread = if (reading && tab == CircleTab.Updates) 0 else state.unreadFeedCount,
            onTab = pick,
            onCompose = onCompose
        )
    }
    val page: @Composable ColumnScope.(Circle, (CircleTab) -> Unit) -> Unit = { circle, pick ->
        if (!notificationsEnabled && !notifyDismissed && state.me != null && !state.me.muted) {
            Box(Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
                StatusLine(
                    StatusKind.Warning,
                    "Notifications are off, so you may miss new posts here.",
                    actionLabel = "Enable",
                    onAction = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            permLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(intent) }
                        }
                        notifyDismissed = true
                    }
                )
            }
        }
        // While the keyboard is up the dock steps aside, so the page itself clears the navigation bar and the keyboard.
        val pageInsets = if (showDock) Modifier else Modifier.navigationBarsPadding().imePadding()
        when (tab) {
            CircleTab.Home -> androidx.compose.runtime.CompositionLocalProvider(LocalCircleId provides (circle?.id ?: ""), LocalCircleName provides (circle?.name ?: "")) {
                CircleHomeTab(
                    state, now, feed, homeNav, Modifier.weight(1f).nestedScroll(fold.connection).then(pageInsets),
                    talk = HomeTalk(chat.messages, chat.myUid, chat.unread) { idea -> idea?.let(chatActions.onDraft); onTab(CircleTab.Chat) }
                )
            }
            CircleTab.Updates -> FeedTab(
                state, now, feed, Modifier.weight(1f).then(pageInsets), savedDraft = savedDraft,
                homeSections = false, filterRequest = updatesFilter, onFilterConsumed = onFilterConsumed
            )
            CircleTab.Chat -> androidx.compose.runtime.CompositionLocalProvider(LocalCircleName provides (circle?.name ?: "")) { ChatTab(
                state = chat,
                draft = draft,
                now = now,
                actions = chatActions,
                modifier = Modifier.weight(1f).then(if (showDock) Modifier.consumeWindowInsets(WindowInsets.navigationBars) else Modifier),
                isFaith = circle?.let { !it.isWork && it.settings.space != "learning" } ?: true,
                space = circle?.shareSpace ?: "faith",
                scrollToMessageId = targetChatMessageId,
                onScrollHandled = onScrollHandled
            ) }
            CircleTab.People -> MembersTab(state, members, Modifier.weight(1f).then(pageInsets))
        }
        if (showDock) dock(circle, pick)
    }
    Box(Modifier.fillMaxSize().background(MM.colors.background)) {
        if (world && circle != null) {
            CircleWorld(
                state = state, chat = chat, tab = tab, onTab = onTab, now = now, feed = feed, chatActions = chatActions, members = members,
                homeNav = homeNav, open = pageOpen, onOpen = { pageOpen = it },
                // By its height, not just "visible": the page only needs the whole screen while a keyboard takes some of it.
                keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0,
                onBack = onBack, onSearch = onSearch, onInvite = if (canInvite) onInvite else null, menu = menu,
                dock = { pick -> dock(circle, pick) },
                page = { pick -> page(circle, pick) },
                draft = draft
            )
        }
        // Edge to edge: the top and the sides clear the status bar and cutouts here; the bottom is cleared by the dock
        // (or, while it steps aside for the keyboard, by the content itself), so nothing sits under 3-button navigation.
        else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))) {
            if (circle != null && !state.gone && tab == CircleTab.Home) {
                // The circle's scene, edge to edge under the status bar, on Home only.
                CircleCoverHeader(
                    circle = circle, subtitle = circleSubtitle(circle, state.isAdmin),
                    fold = fold.fraction, onBack = onBack, onSearch = onSearch,
                    onInvite = if (canInvite) onInvite else null, menu = menu
                )
            } else if (circle != null && !state.gone) {
                // Updates, Chat and People get a slim header: the room for reading and typing matters more there.
                CirclesTopBar(
                    title = circle.name,
                    subtitle = when (tab) {
                        CircleTab.Chat -> if (circle.memberCount == 1) "Chat · 1 member" else "Chat · ${circle.memberCount} members"
                        CircleTab.Updates -> "Updates"
                        else -> "People"
                    },
                    onBack = onBack,
                    leading = {
                        CircleCoverImage(
                            circle.coverPath, circle.template, circle.space, circle.id,
                            Modifier.size(36.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)), contentDescription = null, thumb = true
                        )
                    },
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                ) {
                    CirclesHeaderAction(Icons.Rounded.Search, "Search in circle", onSearch)
                    menu(MM.colors.ink)
                }
            } else {
                CirclesTopBar(
                    title = circle?.name ?: "Circle", onBack = onBack,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                )
            }
            when {
                state.gone -> EmptyState(
                    "You're not in this circle any more", "You may have been removed, or left from another phone. Ask for a new invite code to join again.",
                    action = { PrimaryButton("Back to Circles", onBack) },
                    modifier = Modifier.navigationBarsPadding()
                )
                circle == null -> Column(Modifier.padding(MM.space.l).navigationBarsPadding()) {
                    if (state.failure != null) StatusLine(StatusKind.Warning, state.failure.message, actionLabel = "Back", onAction = onBack)
                    else StatusLine(StatusKind.Info, "Opening your circle...")
                }
                else -> page(circle, onTab)
            }
        }
        // Above the 64 dp dock and the navigation bar, so a message never covers the dock or the composer.
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().imePadding().padding(start = MM.space.l, end = MM.space.l, bottom = 72.dp))
    }
}

@Composable
fun CircleSearchSheet(
    state: CircleHomeUiState,
    chat: ChatUiState,
    now: Long,
    onOpenPost: (Post) -> Unit,
    onOpenChat: () -> Unit,
    onDismiss: () -> Unit,
    onOpenChatMessage: ((String) -> Unit)? = null
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val q = query.trim()

    val matchingPosts = remember(q, state.posts, selectedCategory) {
        val matchesCategory: (Post) -> Boolean = { p ->
            when (selectedCategory) {
                "All" -> true
                "Posts" -> true
                "Messages" -> false
                "Tasks" -> p.type == PostType.Task ||
                    p.type == PostType.Blocker ||
                    p.type == PostType.Decision ||
                    p.type.name.equals("Action", ignoreCase = true) ||
                    p.type.name.equals("Question", ignoreCase = true) ||
                    (p.meta?.checklist?.isNotEmpty() == true)
                "Media" -> p.attachments.isNotEmpty()
                else -> true
            }
        }
        val matchesQuery: (Post) -> Boolean = { p ->
            if (q.isBlank()) true
            else {
                p.body.contains(q, ignoreCase = true) ||
                (p.authorName?.contains(q, ignoreCase = true) == true) ||
                p.type.label.contains(q, ignoreCase = true) ||
                (p.meta?.tags?.any { it.contains(q, ignoreCase = true) } == true) ||
                (p.meta?.checklist?.any { it.text.contains(q, ignoreCase = true) } == true) ||
                p.attachments.any { it.name?.contains(q, ignoreCase = true) == true }
            }
        }
        if (q.isBlank() && selectedCategory == "All") emptyList()
        else state.posts.map { it.post }.filter { matchesCategory(it) && matchesQuery(it) }
    }

    val matchingMessages = remember(q, chat.messages, selectedCategory) {
        val matchesCategory: (com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage) -> Boolean = { m ->
            when (selectedCategory) {
                "All" -> true
                "Posts" -> false
                "Messages" -> true
                "Tasks" -> false
                "Media" -> m.attachment != null || m.kind in listOf(MessageKind.Image, MessageKind.Video, MessageKind.Voice, MessageKind.File)
                else -> true
            }
        }
        val matchesQuery: (com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage) -> Boolean = { m ->
            if (q.isBlank()) true
            else {
                m.text.contains(q, ignoreCase = true) ||
                m.authorName.contains(q, ignoreCase = true) ||
                (m.attachment?.name?.contains(q, ignoreCase = true) == true)
            }
        }
        if (q.isBlank() && selectedCategory == "All") emptyList()
        else chat.messages.filter { matchesCategory(it) && matchesQuery(it) }
    }

    CircleSheet(onDismiss) {
        Text(
            "Search in ${state.circle?.name ?: "Circle"}",
            style = MM.type.title.copy(fontWeight = FontWeight.Bold),
            color = MM.colors.ink
        )
        CircleField(
            value = query,
            onValueChange = { query = it },
            label = "Search",
            placeholder = "Type keyword, person, or topic…",
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = MM.colors.inkSecondary) }
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("All", "Posts", "Messages", "Tasks", "Media").forEach { cat ->
                MMChip(
                    label = cat,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat }
                )
            }
        }
        val hasActiveSearch = q.isNotBlank() || selectedCategory != "All"
        if (hasActiveSearch) {
            if (matchingPosts.isEmpty() && matchingMessages.isEmpty()) {
                Text(
                    if (q.isNotBlank()) "No results found for \"$q\"" else "No $selectedCategory found",
                    style = MM.type.body,
                    color = MM.colors.inkSecondary,
                    modifier = Modifier.padding(vertical = MM.space.m)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(MM.space.s)
                ) {
                    if (matchingPosts.isNotEmpty()) {
                        item { SectionHeader("Feed Posts", count = matchingPosts.size) }
                        items(matchingPosts, key = { "post_${it.id}" }) { post ->
                            MMCard(onClick = { onOpenPost(post); onDismiss() }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(post.authorName ?: "Member", style = MM.type.bodyStrong, color = MM.colors.ink)
                                        Text(post.body.take(120), style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2)
                                    }
                                    PostTypeBadge(post.type)
                                }
                            }
                        }
                    }
                    if (matchingMessages.isNotEmpty()) {
                        item { SectionHeader("Chat Messages", count = matchingMessages.size) }
                        items(matchingMessages, key = { "msg_${it.id}" }) { msg ->
                            MMCard(onClick = {
                                if (onOpenChatMessage != null) {
                                    onOpenChatMessage(msg.id)
                                } else {
                                    onOpenChat()
                                }
                                onDismiss()
                            }) {
                                Column {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(msg.authorName, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.weight(1f))
                                        Text(relativeTime(now, msg.createdAt), style = MM.type.caption, color = MM.colors.inkMuted)
                                    }
                                    Text(msg.text.take(120), style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircleMenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, style = MM.type.body, color = MM.colors.ink) },
        leadingIcon = { Icon(icon, null, tint = MM.colors.inkSecondary, modifier = Modifier.size(MMSize.iconSmall)) },
        onClick = onClick,
        modifier = Modifier.heightIn(min = MMSize.minTouch)
    )
}

/**
 * The circle's cover as its header: the cover image when one is set, otherwise the painted field.
 * Glass buttons ride on it, and the name and kind sit at its foot. Home only: it folds to a bar as the page
 * scrolls up and opens again at the top. Updates, Chat and People use the slim top bar instead.
 */
@Composable
private fun CircleCoverHeader(
    circle: com.craftflowtechnologies.meetingmind.core.circles2.Circle,
    subtitle: String,
    /** 0 open, 1 folded to a bar. */
    fold: Float,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onInvite: (() -> Unit)?,
    menu: @Composable (tint: Color) -> Unit
) {
    val height = HEADER_TALL - (HEADER_TALL - HEADER_FOLDED) * fold
    val tall = fold < 0.5f
    val white = com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
    Box(Modifier.fillMaxWidth().height(height + WindowInsets.statusBars.asPaddingValues().calculateTopPadding())) {
        CircleCoverImage(circle.coverPath, circle.template, circle.space, circle.id, Modifier.matchParentSize(), contentDescription = null)
        Box(
            Modifier.matchParentSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to MM.colors.scrim.copy(alpha = 0.42f), 0.35f to Color.Transparent, 0.5f to Color.Transparent, 1f to MM.colors.scrim.copy(alpha = 0.8f)
                )
            )
        )
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 10.dp, end = 10.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            CoverGlass { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = white) } }
            Spacer(Modifier.weight(1f))
            CoverGlass { IconButton(onClick = onSearch) { Icon(Icons.Rounded.Search, "Search in circle", tint = white) } }
            if (onInvite != null) CoverGlass { IconButton(onClick = onInvite) { Icon(Icons.Rounded.PersonAdd, "Invite people", tint = white) } }
            CoverGlass { menu(white) }
        }
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 14.dp)) {
            Text(
                circle.name, color = white, fontFamily = com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily, fontWeight = FontWeight.SemiBold,
                fontSize = (28f - 8f * fold).sp, lineHeight = (32f - 8f * fold).sp, maxLines = if (tall) 2 else 1,
                overflow = TextOverflow.Ellipsis, modifier = Modifier.semantics { heading() }
            )
            if (fold < 0.95f) Row(Modifier.padding(top = 4.dp).graphicsLayer { alpha = 1f - fold }, verticalAlignment = Alignment.CenterVertically) {
                Text(subtitle, style = MM.type.caption, color = white.copy(alpha = 0.92f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A frosted dark circle behind a cover button, so it reads on any picture. */
@Composable
private fun CoverGlass(content: @Composable () -> Unit) {
    Box(
        // A pill, not a fixed circle: the menu slot holds two buttons, and stacked one hid the other.
        Modifier.height(44.dp).widthIn(min = 44.dp).clip(CircleShape).background(com.craftflowtechnologies.meetingmind.ui.theme.CircleCoverColors.Glass)
            .border(1.dp, com.craftflowtechnologies.meetingmind.ui.theme.CircleCoverColors.GlassLine, CircleShape),
        contentAlignment = Alignment.Center
    ) { Row(verticalAlignment = Alignment.CenterVertically) { content() } }
}

private val HEADER_TALL = 236.dp
private val HEADER_FOLDED = 112.dp

/** How far the Home scene has folded, driven by the page's own scrolling. */
@Stable
internal class HeaderFold(private val rangePx: Float) {
    var offsetPx by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set
    val fraction: Float get() = if (rangePx <= 0f) 0f else (offsetPx / rangePx).coerceIn(0f, 1f)

    /** Folds before the list scrolls up; opens only once the list is back at its top. */
    val connection = object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
        override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
            val dy = available.y
            if (dy >= 0f) return androidx.compose.ui.geometry.Offset.Zero
            val next = (offsetPx - dy).coerceIn(0f, rangePx)
            val used = next - offsetPx
            offsetPx = next
            return androidx.compose.ui.geometry.Offset(0f, -used)
        }

        override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
            val dy = available.y
            if (dy <= 0f) return androidx.compose.ui.geometry.Offset.Zero
            val next = (offsetPx - dy).coerceIn(0f, rangePx)
            val used = offsetPx - next
            offsetPx = next
            return androidx.compose.ui.geometry.Offset(0f, used)
        }
    }
}

@Composable
internal fun rememberHeaderFold(range: androidx.compose.ui.unit.Dp): HeaderFold {
    val px = with(androidx.compose.ui.platform.LocalDensity.current) { range.toPx() }
    return remember(px) { HeaderFold(px) }
}
