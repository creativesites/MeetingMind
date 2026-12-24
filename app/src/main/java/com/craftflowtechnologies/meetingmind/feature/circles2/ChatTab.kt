package com.craftflowtechnologies.meetingmind.feature.circles2

import com.craftflowtechnologies.meetingmind.ui.theme.LocalIslandColors
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Forward
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Poll
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Reply
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.CHAT_EMOJI
import com.craftflowtechnologies.meetingmind.core.circles2.ChainState
import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.DataState
import com.craftflowtechnologies.meetingmind.core.circles2.MediaKind
import com.craftflowtechnologies.meetingmind.core.circles2.Member
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.MessageReaction
import com.craftflowtechnologies.meetingmind.core.circles2.PollState
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class ChatActions(
    val onDraft: (String) -> Unit = {},
    val onSend: () -> Unit = {},
    val onReply: (ChatMessage) -> Unit = {},
    val onCancelReply: () -> Unit = {},
    val onEdit: (ChatMessage) -> Unit = {},
    val onCancelEdit: () -> Unit = {},
    val onDelete: (ChatMessage) -> Unit = {},
    val onReport: (ChatMessage) -> Unit = {},
    val reactionsFor: (String) -> Flow<List<MessageReaction>> = { flowOf(emptyList()) },
    val onToggleReaction: (String, String, List<MessageReaction>) -> Unit = { _, _, _ -> },
    val pollFor: (String) -> Flow<DataState<PollState>> = { flowOf(DataState.Loading) },
    val onVote: (PollState, String) -> Unit = { _, _ -> },
    val onClosePoll: (String) -> Unit = {},
    val chainFor: (String) -> Flow<DataState<ChainState>> = { flowOf(DataState.Loading) },
    val onClaim: (String, Int) -> Unit = { _, _ -> },
    val onRelease: (String, Int) -> Unit = { _, _ -> },
    val onNewPoll: () -> Unit = {},
    val onShareCard: () -> Unit = {},
    val onStartChain: () -> Unit = {},
    val onCelebrate: () -> Unit = {},
    val onForward: (ChatMessage) -> Unit = {},
    val onCancelForward: () -> Unit = {},
    val onPin: (ChatMessage) -> Unit = {},
    val onUnpin: () -> Unit = {},
    /** A photo, video, file or voice note from the device, sent as a message. */
    val onSendAttachment: (MediaKind, PickedFile) -> Unit = { _, _ -> },
    val onCancelUpload: () -> Unit = {},
    /** A one-line notice for the snackbar. */
    val onNotice: (String) -> Unit = {},
    val onPromoteToPost: (ChatMessage, PostType) -> Unit = { _, _ -> },
    /** Ids of the messages on screen while the app is in front, and whether the newest one is among them. */
    val onSeen: (List<String>, Boolean) -> Unit = { _, _ -> }
) { companion object { val None = ChatActions() } }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatTab(
    state: ChatUiState,
    draft: String,
    now: Long,
    actions: ChatActions,
    modifier: Modifier = Modifier,
    isFaith: Boolean = true,
    space: String = "faith",
    scrollToMessageId: String? = null,
    onScrollHandled: () -> Unit = {}
) {
    val listState = rememberLazyListState()
    var sheetFor by remember { mutableStateOf<ChatMessage?>(null) }
    var highlightedId by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val recorder = remember { VoiceRecorder(context) }
    var recording by remember { mutableStateOf(false) }
    var stagedAttachment by remember { mutableStateOf<Pair<MediaKind, PickedFile>?>(null) }
    DisposableEffect(Unit) { onDispose { recorder.cancel() } }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val file = readPickedAsync(context, uri)
                if (file == null) actions.onNotice("That photo couldn't be read.") else stagedAttachment = Pair(MediaKind.Image, file)
            }
        }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val file = readPickedAsync(context, uri)
                if (file == null) {
                    actions.onNotice("That video couldn't be read or exceeds 50 MB.")
                } else if (file.name.orEmpty().endsWith(".mov", ignoreCase = true) || file.name.orEmpty().endsWith(".3gp", ignoreCase = true) || file.mime.contains("quicktime") || file.mime.contains("3gpp")) {
                    actions.onNotice("MOV and 3GPP formats are not supported yet. Please select an MP4 or WebM video.")
                } else {
                    stagedAttachment = Pair(MediaKind.Video, file)
                }
            }
        }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val file = readPickedAsync(context, uri)
                if (file == null) actions.onNotice("That file couldn't be read.") else stagedAttachment = Pair(MediaKind.File, file)
            }
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) actions.onNotice("Allow the microphone to record a voice note.")
        else if (recorder.start()) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            recording = true
        }
        else actions.onNotice("The microphone isn't available right now.")
    }
    // Where the list sits. On opening: at the first unread message if there is one, else at the newest. After that a
    // new message pulls the list down only when I was already at the bottom, or it's mine; otherwise the "N new"
    // pill appears and my place is kept.
    var positioned by remember { mutableStateOf(false) }
    var lastCount by remember { mutableStateOf(0) }
    LaunchedEffect(state.messages.size, state.loading, scrollToMessageId) {
        val msgs = state.messages
        if (msgs.isEmpty() || state.loading || scrollToMessageId != null) { lastCount = msgs.size; return@LaunchedEffect }
        if (!positioned) {
            positioned = true
            val firstNew = msgs.indexOfFirst { it.createdAt > state.dividerAt && it.authorUid != state.myUid && !it.deleted }
            if (firstNew > 0) listState.scrollToItem(firstNew - 1) else listState.scrollToItem(msgs.lastIndex)
        } else if (msgs.size > lastCount) {
            val wasAtBottom = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index?.let { it >= lastCount - 2 } ?: true
            if (wasAtBottom || msgs.last().authorUid == state.myUid) listState.animateScrollToItem(msgs.lastIndex)
        }
        lastCount = msgs.size
    }
    // The keyboard: when it opens (or closes) while I'm at the newest message, keep the newest message in view.
    val density = androidx.compose.ui.platform.LocalDensity.current
    val imeBottom = androidx.compose.foundation.layout.WindowInsets.ime.getBottom(density)
    var atBottomBeforeIme by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        androidx.compose.runtime.snapshotFlow { !listState.canScrollForward }.collect { atBottomBeforeIme = it }
    }
    LaunchedEffect(imeBottom) {
        if (atBottomBeforeIme && state.messages.isNotEmpty()) listState.scrollToItem(state.messages.lastIndex)
    }
    // Read state: report the messages actually on screen, only while the app is in front.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    val latestMessages by androidx.compose.runtime.rememberUpdatedState(state.messages)
    val latestOnSeen by androidx.compose.runtime.rememberUpdatedState(actions.onSeen)
    LaunchedEffect(listState, lifecycle) {
        kotlinx.coroutines.flow.combine(
            androidx.compose.runtime.snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key } },
            lifecycle.currentStateFlow
        ) { keys, life -> if (life.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) keys else emptyList() }
            .collect { keys ->
                val ids = keys.filterIsInstance<String>()
                if (ids.isEmpty()) return@collect
                val newestId = latestMessages.lastOrNull()?.id
                latestOnSeen(ids, newestId != null && newestId in ids)
            }
    }
    LaunchedEffect(scrollToMessageId, state.messages.size) {
        if (scrollToMessageId != null) {
            val idx = state.messages.indexOfFirst { it.id == scrollToMessageId }
            if (idx >= 0) {
                positioned = true
                listState.animateScrollToItem(idx)
                highlightedId = scrollToMessageId
                onScrollHandled()
                delay(1200L)
                if (highlightedId == scrollToMessageId) highlightedId = null
            } else if (!state.loading && state.messages.isNotEmpty()) {
                // Deleted, or older than what's loaded: say so, and open the chat as usual instead.
                onScrollHandled()
                actions.onNotice("That message isn't in the chat any more.")
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        state.failure?.let { Column(Modifier.padding(horizontal = MM.space.l)) { StatusLine(StatusKind.Warning, it.message) } }
        state.pinned?.let { p ->
            Surface(
                Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.xs),
                shape = MM.radius.card,
                color = MM.colors.surfaceSunk
            ) {
                Row(
                    Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = MM.colors.inkMuted, modifier = Modifier.size(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Pinned by ${p.authorName}", style = MM.type.caption, color = MM.colors.inkMuted)
                        Text((p.card?.text ?: p.text).ifBlank { "Pinned message" }, style = MM.type.secondary, color = MM.colors.ink, maxLines = 2)
                    }
                    if (state.isAdmin) IconButton(onClick = actions.onUnpin) { Icon(Icons.Rounded.Close, "Unpin", tint = MM.colors.inkMuted) }
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MM.colors.background)
        ) {
            if (state.messages.isEmpty() && !state.loading) {
                val emptyBody = when (space) {
                    "work" -> "Say hello, share an update, or start a poll to align with the team."
                    "learning", "study" -> "Say hello, ask a study question, or start a poll to schedule a study session."
                    "faith" -> "Say hello, ask a question, or start a poll to pick a night for your next meeting."
                    else -> "Say hello, share a thought, or start a poll to pick a time for your next hangout."
                }
                Box(Modifier.fillMaxSize()) {
                    EmptyState(
                        title = "No messages yet",
                        body = emptyBody,
                        modifier = Modifier
                            .padding(horizontal = MM.space.l)
                            .align(Alignment.Center)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.s),
                    verticalArrangement = Arrangement.Top
                ) {
                    // Messages are oldest first. A day label starts each day; a divider marks where new messages begin.
                    val firstNew = state.messages.indexOfFirst { it.createdAt > state.dividerAt && it.authorUid != state.myUid && !it.deleted }
                    val lastOwn = state.messages.indexOfLast { it.authorUid == state.myUid && !it.deleted }
                    itemsIndexed(state.messages, key = { _, m -> m.id }) { i, m ->
                        val prev = state.messages.getOrNull(i - 1)
                        val isNewDay = prev == null || !sameDay(prev.createdAt, m.createdAt)
                        val isUnread = (i == firstNew)
                        val isContinued = prev != null && continues(prev, m) && !isNewDay && !isUnread
                        val topSpacing = when {
                            prev == null -> 0.dp
                            isNewDay || isUnread -> 10.dp
                            isContinued -> 2.dp
                            else -> 10.dp
                        }
                        val highlightOverlay by animateColorAsState(
                            targetValue = if (m.id == highlightedId) MM.colors.accentWash.copy(alpha = 0.35f) else Color.Transparent,
                            animationSpec = tween(300),
                            label = "highlight_${m.id}"
                        )
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .background(highlightOverlay, shape = MM.radius.card)
                                .padding(top = topSpacing)
                        ) {
                            if (isNewDay) {
                                DayDivider(dayLabel(m.createdAt, now))
                                Spacer(Modifier.height(4.dp))
                            }
                            if (isUnread) {
                                UnreadDivider()
                                Spacer(Modifier.height(4.dp))
                            }
                            // "Seen by" is shown under my latest message: members who have read the chat since it was sent.
                            val seen = if (i == lastOwn) seenBy(state.members, m) else emptyList()
                            MessageItem(
                                m = m,
                                state = state,
                                now = now,
                                actions = actions,
                                continued = isContinued,
                                seen = seen,
                                isHighlighted = (m.id == highlightedId),
                                space = space,
                                onScrollToMessage = { targetId ->
                                    val targetIdx = state.messages.indexOfFirst { it.id == targetId }
                                    if (targetIdx >= 0) {
                                        coroutineScope.launch {
                                            listState.animateScrollToItem(targetIdx)
                                            highlightedId = targetId
                                            delay(1200L)
                                            if (highlightedId == targetId) highlightedId = null
                                        }
                                    }
                                },
                                onLongPress = { sheetFor = m }
                            )
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = listState.canScrollForward,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = MM.space.l, bottom = MM.space.m)
            ) {
                AnimatedContent(
                    targetState = state.unread > 0,
                    transitionSpec = {
                        (fadeIn(tween(150)) + scaleIn(tween(150))).togetherWith(fadeOut(tween(150)) + scaleOut(tween(150)))
                    },
                    label = "jump_fab_badge"
                ) { hasUnread ->
                    if (hasUnread) {
                        Surface(
                            onClick = {
                                coroutineScope.launch {
                                    if (state.messages.isNotEmpty()) {
                                        listState.animateScrollToItem(state.messages.lastIndex)
                                    }
                                }
                            },
                            shape = MM.radius.pill,
                            color = MM.colors.ink,
                            shadowElevation = MM.elevation.floating,
                            modifier = Modifier.height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = MM.space.m),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
                            ) {
                                Text(
                                    text = "${state.unread} new",
                                    style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
                                    color = MM.colors.onInk
                                )
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Jump to latest",
                                    tint = MM.colors.onInk,
                                    modifier = Modifier.size(MMSize.iconSmall)
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                coroutineScope.launch {
                                    if (state.messages.isNotEmpty()) {
                                        listState.animateScrollToItem(state.messages.lastIndex)
                                    }
                                }
                            },
                            shape = MM.radius.pill,
                            color = MM.colors.surfaceRaised,
                            border = BorderStroke(MMSize.hairline, MM.colors.lineSoft),
                            shadowElevation = MM.elevation.floating,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Jump to latest",
                                    tint = MM.colors.ink,
                                    modifier = Modifier.size(MMSize.icon)
                                )
                            }
                        }
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = state.typing.isNotEmpty(),
            enter = fadeIn(tween(200)) + expandVertically(),
            exit = fadeOut(tween(150)) + shrinkVertically()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MM.colors.background)
            ) {
                TypingIndicatorBubble(names = state.typing)
            }
        }
        if (state.uploading) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MM.colors.background)
                    .padding(horizontal = MM.space.l)
            ) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Uploading…", style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.weight(1f))
                    TextAction("Cancel", actions.onCancelUpload)
                }
            }
        }
        ChatInput(
            state = state,
            draft = draft,
            actions = actions,
            recording = recording,
            isFaith = isFaith && space == "faith",
            space = space,
            stagedAttachment = stagedAttachment,
            onSampleAmplitude = { recorder.amplitude() },
            onClearAttachment = { stagedAttachment = null },
            onAttachPhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onAttachVideo = { pickVideo.launch("video/*") },
            onAttachFile = { pickFile.launch("application/pdf") },
            onMicStart = { micPermission.launch(android.Manifest.permission.RECORD_AUDIO) },
            onMicStop = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                val file = recorder.stop()
                recording = false
                if (file == null) actions.onNotice("That was too short to keep.") else actions.onSendAttachment(MediaKind.Voice, file)
            },
            onMicCancel = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                recorder.cancel()
                recording = false
            }
        )
    }
    sheetFor?.let { m ->
        MessageActionsSheet(
            m, mine = m.authorUid == state.myUid, isAdmin = state.isAdmin, canModerate = state.canModerate || state.isAdmin, actions = actions,
            reactions = actions.reactionsFor(m.id), pinnedId = state.pinned?.id, space = space, onDismiss = { sheetFor = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
private const val GROUP_MS = 5 * 60_000L
private const val DAY_MS = 86_400_000L

private fun dayKey(t: Long): String = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.getDefault()).format(java.util.Date(t))
private fun sameDay(a: Long, b: Long): Boolean = dayKey(a) == dayKey(b)

/** Same person, within a few minutes, same day, and neither is a celebration or a deleted message. */
private fun continues(prev: ChatMessage, m: ChatMessage): Boolean =
    prev.authorUid == m.authorUid && !prev.deleted && !m.deleted &&
        prev.kind != MessageKind.Celebration && m.kind != MessageKind.Celebration &&
        m.createdAt >= prev.createdAt && m.createdAt - prev.createdAt < GROUP_MS && sameDay(prev.createdAt, m.createdAt)

private fun dayLabel(t: Long, now: Long): String = when {
    sameDay(t, now) -> "Today"
    sameDay(t, now - DAY_MS) -> "Yesterday"
    else -> java.text.SimpleDateFormat("EEEE d MMMM", java.util.Locale.getDefault()).format(java.util.Date(t))
}

@Composable
private fun DayDivider(label: String) {
    // A quiet label between days: no pill, no border.
    Text(
        label,
        style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
        color = MM.colors.inkMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = MM.space.s).semantics { heading() }
    )
}

/** Who has read the chat since [m] was sent, from each member's own read mark. */
internal fun seenBy(members: List<Member>, m: ChatMessage): List<Member> =
    members.filter { it.uid != m.authorUid && maxOf(it.lastReadAt, it.readChatAt) >= maxOf(1L, m.createdAt) }

/** "Seen by" with the faces of the people who have, the first few of them. */
@Composable
private fun SeenBy(circleId: String, seen: List<Member>) {
    val names = seen.joinToString { it.displayName }
    Row(
        Modifier.padding(top = 2.dp).clearAndSetSemantics { contentDescription = "Seen by $names" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(if (seen.size == 1) "Seen" else "Seen by ${seen.size}", style = MM.type.caption, color = MM.colors.inkSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy((-5).dp)) {
            seen.take(5).forEach { MemberAvatar(circleId = circleId, uid = it.uid, name = it.displayName, avatarVersion = it.avatarVersion, size = 18.dp) }
        }
    }
}

/**
 * A few things one might answer to what was just said. Tapping one only puts it in the box; sending is still a tap of
 * its own. Nothing is offered after my own message.
 */
internal fun replyIdeas(messages: List<ChatMessage>, myUid: String?, space: String): List<String> {
    val m = messages.lastOrNull { !it.deleted } ?: return listOf("Hello everyone!")
    if (m.authorUid == myUid) return emptyList()
    val text = m.text.lowercase()
    return when {
        m.kind == MessageKind.Chain -> listOf("Praying with you.", "I’ll take an hour")
        m.kind == MessageKind.Celebration -> listOf("So proud of you!", "Congratulations! 🎉")
        m.kind == MessageKind.Poll -> emptyList()
        '?' in text -> listOf("Yes, I can", "Not today, sorry", "Let me check")
        Regex("\\blate\\b").containsMatchIn(text) -> listOf("No rush", "See you soon")
        Regex("\\b(at (one|two|seven|\\d+)|sunday|monday|tuesday|wednesday|thursday|friday|saturday|room|session|review|lunch)\\b").containsMatchIn(text) ->
            listOf("I’ll be there", "Can’t make it", "Thanks for the heads up")
        else -> when (space) {
            "work" -> listOf("On it", "Thanks!")
            "learning", "study" -> listOf("Thank you!", "Same here")
            "faith" -> listOf("Amen", "Praying with you")
            else -> listOf("Love it!", "Thank you!")
        }
    }
}

@Composable
private fun UnreadDivider() {
    Row(Modifier.fillMaxWidth().padding(vertical = MM.space.xs), verticalAlignment = Alignment.CenterVertically) {
        HorizontalDivider(Modifier.weight(1f), thickness = MMSize.hairline, color = MM.colors.accent.copy(alpha = 0.4f))
        Text(
            // It stays where it was when the chat opened while I read on, so it carries no count that would go stale.
            "New messages",
            style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
            color = MM.colors.accent,
            modifier = Modifier.padding(horizontal = MM.space.s)
        )
        HorizontalDivider(Modifier.weight(1f), thickness = MMSize.hairline, color = MM.colors.accent.copy(alpha = 0.4f))
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun MessageItem(
    m: ChatMessage,
    state: ChatUiState,
    now: Long,
    actions: ChatActions,
    continued: Boolean = false,
    seen: List<Member> = emptyList(),
    isHighlighted: Boolean = false,
    space: String = "faith",
    onScrollToMessage: (String) -> Unit = {},
    onLongPress: () -> Unit
) {
    val c = MM.colors
    val coroutineScope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val maxDragPx = with(density) { 64.dp.toPx() }
    val thresholdPx = with(density) { 48.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    var hapticTriggered by remember { mutableStateOf(false) }
    val reactions by remember(m.id) { actions.reactionsFor(m.id) }.collectAsState(emptyList())
    var showBurst by remember { mutableStateOf(false) }

    val quickEmoji = when (space) {
        "work" -> "👍"
        "learning", "study" -> "💡"
        "faith" -> "🙏"
        else -> "❤️"
    }

    LaunchedEffect(showBurst) {
        if (showBurst) {
            delay(650L)
            showBurst = false
        }
    }

    val mine = m.authorUid == state.myUid
    // Your own text, replies and voice notes sit in the ink bubble; everything else on the plain surface. No blue.
    val isAccentBubble = mine && (m.kind == MessageKind.Text || m.kind == MessageKind.Reply || m.kind == MessageKind.Voice)
    // Photos and videos with no caption float on the chat with no bubble behind them (founder: videos have no background).
    val bareMedia = (m.kind == MessageKind.Image || m.kind == MessageKind.Video) && m.attachment != null
    val bubble = chatBubbleColors(isAccentBubble)
    val targetBubbleBg = when {
        bareMedia -> Color.Transparent
        isHighlighted -> androidx.compose.ui.graphics.lerp(bubble.container, c.accent, 0.12f)
        else -> bubble.container
    }
    val bubbleBg by animateColorAsState(
        targetValue = targetBubbleBg,
        animationSpec = MM.motion.standard(),
        label = "bubbleBg_${m.id}"
    )
    val bubbleFg = bubble.content
    val bubbleShape = if (mine) {
        RoundedCornerShape(topStart = MM.space.l, topEnd = MM.space.l, bottomStart = MM.space.l, bottomEnd = MM.space.xs)
    } else {
        RoundedCornerShape(topStart = MM.space.xs, topEnd = MM.space.l, bottomStart = MM.space.l, bottomEnd = MM.space.l)
    }

    val swipeModifier = if (m.deleted) Modifier else Modifier.pointerInput(m.id) {
        detectHorizontalDragGestures(
            onDragStart = { hapticTriggered = false },
            onDragEnd = {
                if (offsetX.value >= thresholdPx) {
                    actions.onReply(m)
                }
                coroutineScope.launch {
                    offsetX.animateTo(0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
                }
                hapticTriggered = false
            },
            onDragCancel = {
                coroutineScope.launch {
                    offsetX.animateTo(0f, animationSpec = spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow))
                }
                hapticTriggered = false
            },
            onHorizontalDrag = { change, dragAmount ->
                change.consume()
                val newOffset = (offsetX.value + dragAmount).coerceIn(0f, maxDragPx)
                if (newOffset >= thresholdPx && !hapticTriggered) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    hapticTriggered = true
                } else if (newOffset < thresholdPx && hapticTriggered) {
                    hapticTriggered = false
                }
                coroutineScope.launch {
                    offsetX.snapTo(newOffset)
                }
            }
        )
    }

    when {
        m.deleted -> Text(
            "Message removed",
            style = MM.type.caption.copy(fontStyle = FontStyle.Italic),
            color = c.inkMuted,
            modifier = Modifier.fillMaxWidth().padding(vertical = MM.space.xs)
        )
        m.kind == MessageKind.Celebration -> CelebrationMessage(m, onLongPress)
        else -> Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!mine) {
                if (!continued) {
                    val avatarVersion = state.members.firstOrNull { it.uid == m.authorUid }?.avatarVersion
                    MemberAvatar(state.circleId, m.authorUid, m.authorName, avatarVersion, size = 32.dp)
                } else {
                    Spacer(Modifier.width(32.dp))
                }
                Spacer(Modifier.width(MM.space.s))
            }
            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
                if (!mine && !continued) {
                    val authorColor = if (c.isDark) c.accent else CirclesPalette.avatarColors(m.authorName).second
                    Text(
                        text = m.authorName,
                        style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = authorColor,
                        modifier = Modifier.padding(bottom = 2.dp, start = 4.dp, end = 4.dp)
                    )
                }
                Box(
                    modifier = Modifier.then(swipeModifier),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (offsetX.value > 0f) {
                        val progress = (offsetX.value / thresholdPx).coerceIn(0f, 1f)
                        Surface(
                            shape = CircleShape,
                            color = if (offsetX.value >= thresholdPx) c.accent else c.accentWash,
                            modifier = Modifier
                                .size(32.dp)
                                .graphicsLayer {
                                    scaleX = 0.5f + 0.5f * progress
                                    scaleY = 0.5f + 0.5f * progress
                                    alpha = progress
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Reply,
                                    contentDescription = "Reply",
                                    tint = if (offsetX.value >= thresholdPx) c.onAccent else c.accent,
                                    modifier = Modifier.size(MMSize.iconSmall)
                                )
                            }
                        }
                    }
                    Surface(
                        shape = bubbleShape,
                        color = bubbleBg,
                        border = null,
                        modifier = Modifier
                            .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                            .widthIn(max = MM.space.xxl * 10)
                            .combinedClickable(
                                onClick = {},
                                onDoubleClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actions.onToggleReaction(m.id, quickEmoji, reactions)
                                    showBurst = true
                                },
                                onLongClick = onLongPress,
                                onLongClickLabel = "Message actions"
                            )
                    ) {
                        Box {
                            if (m.kind == MessageKind.Image || m.kind == MessageKind.Video) {
                            // Media floats on the chat: no bubble, no backdrop. A caption gets its own bubble underneath.
                            val captionBubble = chatBubbleColors(mine)
                            val stamp = (if (m.editedAt != null) "Edited · " else "") + relativeTime(now, m.createdAt)
                            Column(horizontalAlignment = if (mine) Alignment.End else Alignment.Start, verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                                val quoted = state.byId(m.replyTo)
                                if (m.replyTo != null && quoted != null) {
                                    Surface(
                                        shape = MM.radius.small,
                                        color = captionBubble.container,
                                        modifier = Modifier.clickable { onScrollToMessage(quoted.id) }
                                    ) {
                                        Row(Modifier.height(IntrinsicSize.Min)) {
                                            Box(Modifier.width(3.dp).fillMaxHeight().background(captionBubble.quoteBar))
                                            Text(
                                                "${quoted.authorName}: ${if (quoted.deleted) "Message removed" else quoted.text.ifBlank { "Card" }}",
                                                style = MM.type.caption,
                                                color = captionBubble.secondary,
                                                maxLines = 2,
                                                modifier = Modifier.padding(horizontal = MM.space.s, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                m.attachment?.let { a ->
                                    if (m.kind == MessageKind.Image) {
                                        Box(Modifier.widthIn(max = 280.dp).heightIn(max = 280.dp).clip(MM.radius.card)) {
                                            MediaImage(
                                                circleId = state.circleId,
                                                path = a.path,
                                                modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp),
                                                contentDescription = "Photo from ${m.authorName}",
                                                allowFullscreen = true
                                            )
                                            if (m.text.isBlank()) {
                                                Text(
                                                    stamp,
                                                    style = MM.type.caption,
                                                    color = FixedWhite,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(MM.space.s)
                                                        .clip(MM.radius.pill)
                                                        .background(c.scrim)
                                                        .padding(horizontal = MM.space.s, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    } else {
                                        VideoBubble(state.circleId, a)
                                    }
                                }
                                if (m.text.isNotBlank()) {
                                    Surface(shape = bubbleShape, color = captionBubble.container) {
                                        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)) {
                                            Text(mentionText(m.text, state.members, captionBubble.link), style = MM.type.body, color = captionBubble.content)
                                            Text(stamp, style = MM.type.caption, color = captionBubble.secondary, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))
                                        }
                                    }
                                } else if (m.kind == MessageKind.Video) {
                                    Text(stamp, style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(horizontal = MM.space.xs))
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)
                            ) {
                                val quoted = state.byId(m.replyTo)
                                if (m.kind == MessageKind.Reply && m.replyTo != null) {
                                    Surface(
                                        shape = MM.radius.small,
                                        color = bubble.quoteFill,
                                        modifier = Modifier
                                            .clickable { onScrollToMessage(m.replyTo) }
                                            .padding(bottom = 6.dp)
                                    ) {
                                        Row(Modifier.height(IntrinsicSize.Min)) {
                                            Box(
                                                Modifier
                                                    .width(3.dp)
                                                    .fillMaxHeight()
                                                    .background(bubble.quoteBar)
                                            )
                                            Text(
                                                quoted?.let { "${it.authorName}: ${if (it.deleted) "Message removed" else it.text.ifBlank { "Card" }}" } ?: "Earlier message",
                                                style = MM.type.caption,
                                                color = bubble.secondary,
                                                maxLines = 2,
                                                modifier = Modifier.padding(horizontal = MM.space.s, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                when (m.kind) {
                                    MessageKind.Voice -> m.attachment?.let { VoiceBubble(state.circleId, it, bubbleInk = bubble.content, bubbleFill = bubble.container) }
                                    MessageKind.File -> m.attachment?.let { FileBubble(state.circleId, it) }
                                    MessageKind.Share -> m.attachment?.let { SharedChatCard(state.circleId, LocalCircleName.current, it, m.authorName, m.authorUid == state.myUid) }
                                    MessageKind.Card -> m.card?.let { ChatCard(it) }
                                    MessageKind.Poll -> m.pollId?.let { PollCard(m, actions) } ?: Text(m.text, style = MM.type.body, color = bubbleFg)
                                    MessageKind.Chain -> m.chainId?.let { ChainCard(m, actions) } ?: Text(m.text, style = MM.type.body, color = bubbleFg)
                                    else -> Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                                        if (m.forwardedFrom != null) {
                                            Text(
                                                "Forwarded",
                                                style = MM.type.caption.copy(fontStyle = FontStyle.Italic),
                                                color = bubble.secondary
                                            )
                                        }
                                        Text(mentionText(m.text, state.members, bubble.link), style = MM.type.body, color = bubbleFg)
                                    }
                                }
                                val isTextOrReplyOrMedia = m.kind == MessageKind.Text || m.kind == MessageKind.Reply ||
                                    m.kind == MessageKind.Voice || m.kind == MessageKind.File
                                if (isTextOrReplyOrMedia) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = (if (m.editedAt != null) "Edited · " else "") + relativeTime(now, m.createdAt),
                                        style = MM.type.caption,
                                        color = bubble.secondary,
                                        modifier = Modifier.align(Alignment.End)
                                    )
                                }
                            }
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showBurst,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(100)),
                            exit = scaleOut(tween(200)) + fadeOut(tween(200)),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Surface(
                                shape = MM.radius.pill,
                                color = c.surfaceRaised.copy(alpha = 0.95f),
                                border = BorderStroke(MMSize.hairline, c.accent),
                                shadowElevation = MM.elevation.floating
                            ) {
                                Text(
                                    text = quickEmoji,
                                    style = MM.type.title,
                                    modifier = Modifier.padding(horizontal = MM.space.m, vertical = MM.space.xs)
                                )
                            }
                        }
                    }
                }
            }
            ReactionRow(m.id, actions, mine, reactions)
            if (seen.isNotEmpty()) SeenBy(state.circleId, seen)
        }
    }
}
}

@Composable
private fun ReactionRow(messageId: String, actions: ChatActions, mine: Boolean, reactions: List<MessageReaction>) {
    if (reactions.isEmpty()) return
    Row(
        modifier = Modifier.padding(top = MM.space.xs),
        horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        reactions.forEach { r ->
            val bg = if (r.mine) MM.colors.track else MM.colors.surface
            val border = if (r.mine) null else BorderStroke(MMSize.hairline, MM.colors.lineSoft)
            val textColor = if (r.mine) MM.colors.ink else MM.colors.inkSecondary
            Surface(
                onClick = { actions.onToggleReaction(messageId, r.emoji, reactions) },
                shape = MM.radius.pill,
                color = bg,
                border = border
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${r.emoji} ${r.count}",
                        style = MM.type.caption.copy(fontWeight = if (r.mine) FontWeight.SemiBold else FontWeight.Normal),
                        color = textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatInput(
    state: ChatUiState,
    draft: String,
    actions: ChatActions,
    recording: Boolean,
    isFaith: Boolean = true,
    space: String = "faith",
    stagedAttachment: Pair<MediaKind, PickedFile>?,
    onSampleAmplitude: () -> Float = { 0f },
    onClearAttachment: () -> Unit,
    onAttachPhoto: () -> Unit,
    onAttachVideo: () -> Unit,
    onAttachFile: () -> Unit,
    onMicStart: () -> Unit,
    onMicStop: () -> Unit,
    onMicCancel: () -> Unit = {}
) {
    val c = MM.colors
    var plus by remember { mutableStateOf(false) }

    val mentionQuery = remember(draft) {
        val atIndex = draft.lastIndexOf('@')
        if (atIndex >= 0) {
            val query = draft.substring(atIndex + 1)
            if (!query.any { it.isWhitespace() } && (atIndex == 0 || draft[atIndex - 1].isWhitespace())) {
                query
            } else null
        } else null
    }

    val mentionMatches = remember(mentionQuery, state.members, state.myUid) {
        if (mentionQuery != null) {
            state.members.filter {
                it.uid != state.myUid && it.displayName.isNotBlank() &&
                    (mentionQuery.isEmpty() || it.displayName.contains(mentionQuery, ignoreCase = true))
            }.take(4)
        } else emptyList()
    }

    Column(
        Modifier
            .fillMaxWidth()
            .background(c.background)
            .navigationBarsPadding()
            .imePadding()
    ) {

        val bar = state.editing?.let { Triple("Editing your message", it.text.take(60), actions.onCancelEdit) }
            ?: state.forwarding?.let { Triple("Forwarding ${it.authorName}'s message", it.text.take(60), actions.onCancelForward) }
            ?: state.replyTo?.let { Triple("Replying to ${it.authorName}", it.text.take(60), actions.onCancelReply) }
        AnimatedVisibility(
            visible = bar != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            if (bar != null) {
                Surface(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MM.space.m, vertical = MM.space.xs),
                    shape = MM.radius.card,
                    color = c.surfaceSunk
                ) {
                    Row(Modifier.height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(3.dp).fillMaxHeight().background(c.inkMuted))
                        Column(Modifier.weight(1f).padding(horizontal = MM.space.m, vertical = 6.dp)) {
                            Text(bar.first, style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.ink, maxLines = 1)
                            if (bar.second.isNotBlank()) {
                                Text(bar.second, style = MM.type.caption, color = c.inkSecondary, maxLines = 1)
                            }
                        }
                        IconButton(onClick = bar.third) { Icon(Icons.Rounded.Close, "Cancel", tint = c.inkSecondary) }
                    }
                }
            }
        }

        // Staged attachment preview card
        AnimatedVisibility(
            visible = stagedAttachment != null,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            if (stagedAttachment != null) {
                val (kind, file) = stagedAttachment
                val thumbBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, stagedAttachment) {
                    value = if (kind == MediaKind.Image) {
                        withContext(Dispatchers.Default) {
                            BitmapFactory.decodeByteArray(file.bytes, 0, file.bytes.size)?.asImageBitmap()
                        }
                    } else null
                }
                Surface(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = MM.space.m, vertical = MM.space.xs),
                    shape = MM.radius.card,
                    color = c.surfaceSunk
                ) {
                    Row(
                        Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MM.space.s)
                    ) {
                        if (thumbBitmap != null) {
                            Image(
                                bitmap = thumbBitmap!!,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp).clip(MM.radius.small),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                when (kind) {
                                    MediaKind.Image -> Icons.Rounded.Image
                                    MediaKind.Video -> Icons.Rounded.Videocam
                                    else -> Icons.Rounded.InsertDriveFile
                                },
                                contentDescription = null,
                                tint = c.inkSecondary,
                                modifier = Modifier.size(MMSize.icon)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(file.name.orEmpty().ifBlank { "Attachment" }, style = MM.type.bodyStrong, color = c.ink, maxLines = 1)
                            Text(
                                listOfNotNull(file.durationMs?.takeIf { it > 0 }?.let(::formatDuration), formatBytes(file.bytes.size.toLong())).joinToString(" · "),
                                style = MM.type.caption,
                                color = c.inkSecondary
                            )
                        }
                        IconButton(onClick = onClearAttachment, modifier = Modifier.size(MMSize.icon)) {
                            Icon(Icons.Rounded.Close, "Remove attachment", tint = c.inkSecondary, modifier = Modifier.size(MMSize.iconSmall))
                        }
                    }
                }
            }
        }

        // @mention Autocomplete suggestions
        AnimatedVisibility(
            visible = mentionMatches.isNotEmpty(),
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MM.space.m, vertical = MM.space.xs),
                shape = MM.radius.card,
                color = c.surfaceRaised,
                shadowElevation = MM.elevation.floating
            ) {
                Column {
                    mentionMatches.forEachIndexed { index, member ->
                        if (index > 0) HorizontalDivider(color = c.lineSoft)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val atIndex = draft.lastIndexOf('@')
                                    if (atIndex >= 0) {
                                        val newDraft = draft.substring(0, atIndex) + "@${member.displayName} "
                                        actions.onDraft(newDraft)
                                    }
                                }
                                .padding(horizontal = MM.space.m, vertical = MM.space.s),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MM.space.s)
                        ) {
                            MemberAvatar(
                                circleId = state.circleId,
                                uid = member.uid,
                                name = member.displayName,
                                avatarVersion = member.avatarVersion,
                                size = 28.dp
                            )
                            Text(
                                member.displayName,
                                style = MM.type.bodyStrong,
                                color = c.ink,
                                modifier = Modifier.weight(1f)
                            )
                            member.title?.let { title ->
                                if (title.isNotBlank()) {
                                    Text(title, style = MM.type.caption, color = c.inkSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }

        val ideas = if (draft.isEmpty() && bar == null && stagedAttachment == null && !recording && !state.loading) replyIdeas(state.messages, state.myUid, space) else emptyList()
        if (ideas.isNotEmpty()) Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = MM.space.m).testTag("chat_ideas"),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            ideas.forEach { idea ->
                Surface(onClick = { actions.onDraft(idea) }, shape = MM.radius.pill, color = c.surfaceSunk) {
                    Text(idea, style = MM.type.secondary.copy(fontWeight = FontWeight.Medium), color = c.ink, modifier = Modifier.padding(horizontal = MM.space.l, vertical = 10.dp))
                }
            }
        }

        if (recording) {
            var elapsedSeconds by remember(recording) { mutableIntStateOf(0) }
            LaunchedEffect(recording) {
                elapsedSeconds = 0
                while (true) {
                    kotlinx.coroutines.delay(1000L)
                    elapsedSeconds++
                }
            }
            val minutes = elapsedSeconds / 60
            val seconds = elapsedSeconds % 60
            val timerText = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)

            val infiniteTransition = rememberInfiniteTransition(label = "recording pulse")
            val dotAlpha by infiniteTransition.animateFloat(
                initialValue = 1f,
                targetValue = 0.2f,
                animationSpec = infiniteRepeatable(
                    animation = tween(600),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "pulse"
            )

            val amplitudes = remember { mutableStateListOf<Float>() }
            LaunchedEffect(recording) {
                amplitudes.clear()
                repeat(28) { amplitudes.add(0.08f) }
                while (true) {
                    kotlinx.coroutines.delay(70L)
                    val sample = onSampleAmplitude().coerceIn(0f, 1f)
                    if (amplitudes.size >= 28) {
                        amplitudes.removeAt(0)
                    }
                    amplitudes.add(sample)
                }
            }

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = MM.space.m, vertical = MM.space.s)
                    .heightIn(min = 38.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                Box(
                    Modifier
                        .size(MM.space.s)
                        .background(c.recording.copy(alpha = dotAlpha), CircleShape)
                )
                Text(timerText, style = MM.type.caption.copy(fontWeight = FontWeight.Bold), color = c.ink)
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(28.dp)
                        .padding(horizontal = MM.space.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    amplitudes.forEach { amp ->
                        val barHeight = (4.dp + (20.dp * amp)).coerceIn(4.dp, 24.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(barHeight)
                                .clip(MM.radius.pill)
                                .background(c.ink.copy(alpha = (0.25f + amp * 0.65f).coerceIn(0.2f, 1f)))
                        )
                    }
                }
                IconButton(onClick = onMicCancel) {
                    Icon(
                        Icons.Rounded.DeleteOutline,
                        contentDescription = "Cancel recording",
                        tint = c.inkSecondary
                    )
                }
                IconButton(
                    onClick = onMicStop,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(c.ink)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send",
                        tint = c.onInk,
                        modifier = Modifier.size(MMSize.iconSmall)
                    )
                }
            }
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = MM.space.xs, end = MM.space.m, top = MM.space.s, bottom = MM.space.s),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
            ) {
                Surface(
                    onClick = { plus = true },
                    shape = MM.radius.pill,
                    color = c.surfaceSunk,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = "More: photo, video, PDF, poll, card, prayer chain, celebrate",
                            tint = c.inkSecondary,
                            modifier = Modifier.size(MMSize.icon)
                        )
                    }
                }

                val placeholderText = if (stagedAttachment != null) "Add a caption…" else "Message…"
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = if (c.isDark) c.surfaceRaised else c.surface,
                    border = BorderStroke(MMSize.hairline, c.line),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = MM.space.l, vertical = 11.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = placeholderText,
                                style = MM.type.body,
                                color = c.inkMuted
                            )
                        }
                        BasicTextField(
                            value = draft,
                            onValueChange = actions.onDraft,
                            textStyle = MM.type.body.copy(color = c.ink),
                            cursorBrush = SolidColor(c.accent),
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                val canSend = draft.isNotBlank() || stagedAttachment != null
                AnimatedContent(
                    targetState = canSend,
                    transitionSpec = {
                        (scaleIn(animationSpec = tween(150)) + fadeIn(animationSpec = tween(150)))
                            .togetherWith(scaleOut(animationSpec = tween(150)) + fadeOut(animationSpec = tween(150)))
                    },
                    label = "mic_send_toggle"
                ) { sendable ->
                    if (!sendable) {
                        Surface(
                            onClick = onMicStart,
                            shape = MM.radius.pill,
                            color = c.surfaceSunk,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Mic,
                                    contentDescription = "Record a voice note",
                                    tint = c.inkSecondary,
                                    modifier = Modifier.size(MMSize.iconSmall)
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                if (stagedAttachment != null) {
                                    val (kind, file) = stagedAttachment
                                    onClearAttachment()
                                    actions.onSendAttachment(kind, file)
                                } else {
                                    actions.onSend()
                                }
                            },
                            shape = MM.radius.pill,
                            color = LocalIslandColors.current?.key ?: c.ink,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = LocalIslandColors.current?.onKey ?: c.onInk,
                                    modifier = Modifier.size(MMSize.iconSmall)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (plus) {
            AttachmentTraySheet(
                isFaith = isFaith,
                onAttachPhoto = { plus = false; onAttachPhoto() },
                onAttachVideo = { plus = false; onAttachVideo() },
                onAttachFile = { plus = false; onAttachFile() },
                onNewPoll = { plus = false; actions.onNewPoll() },
                onShareCard = { plus = false; actions.onShareCard() },
                onCelebrate = { plus = false; actions.onCelebrate() },
                onStartChain = { plus = false; actions.onStartChain() },
                onDismiss = { plus = false }
            )
        }
    }
}

private class AttachmentOption(
    val label: String,
    val icon: ImageVector,
    val bg: Color,
    val fg: Color,
    val onClick: () -> Unit
)

@Composable
private fun AttachmentTraySheet(
    isFaith: Boolean,
    onAttachPhoto: () -> Unit,
    onAttachVideo: () -> Unit,
    onAttachFile: () -> Unit,
    onNewPoll: () -> Unit,
    onShareCard: () -> Unit,
    onCelebrate: () -> Unit,
    onStartChain: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    CircleSheet(onDismiss = onDismiss) {
        Text(
            "Share to the chat",
            style = MM.type.title,
            color = c.ink,
            modifier = Modifier.padding(bottom = MM.space.xs).semantics { heading() }
        )
        // One quiet tile style for every option: the label carries the meaning, not a rainbow of fills.
        val items = remember(isFaith, onAttachPhoto, onAttachVideo, onAttachFile, onNewPoll, onShareCard, onCelebrate, onStartChain) {
            listOfNotNull(
                AttachmentOption("Photo", Icons.Rounded.Image, Color.Unspecified, Color.Unspecified, onAttachPhoto),
                AttachmentOption("Video", Icons.Rounded.Videocam, Color.Unspecified, Color.Unspecified, onAttachVideo),
                AttachmentOption("PDF", Icons.Rounded.PictureAsPdf, Color.Unspecified, Color.Unspecified, onAttachFile),
                AttachmentOption("Poll", Icons.Rounded.Poll, Color.Unspecified, Color.Unspecified, onNewPoll),
                AttachmentOption("Card", Icons.Rounded.Style, Color.Unspecified, Color.Unspecified, onShareCard),
                AttachmentOption("Celebrate", Icons.Rounded.Celebration, Color.Unspecified, Color.Unspecified, onCelebrate),
                if (isFaith) AttachmentOption("Prayer chain", Icons.Rounded.VolunteerActivism, Color.Unspecified, Color.Unspecified, onStartChain) else null
            )
        }

        items.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                rowItems.forEach { opt ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(72.dp)
                            .clip(MM.radius.card)
                            .clickable {
                                onDismiss()
                                opt.onClick()
                            }
                            .padding(vertical = MM.space.xs)
                    ) {
                        Surface(
                            shape = MM.radius.card,
                            color = c.surfaceSunk,
                            modifier = Modifier.size(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    opt.icon,
                                    contentDescription = null,
                                    tint = c.ink,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            opt.label,
                            style = MM.type.caption.copy(fontWeight = FontWeight.Medium),
                            color = c.ink,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                repeat(4 - rowItems.size) {
                    Spacer(Modifier.width(72.dp))
                }
            }
        }
    }
}

@Composable
private fun TypingIndicatorBubble(
    names: List<String>,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val dot1 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, delayMillis = 0),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d1"
    )
    val dot2 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, delayMillis = 140),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d2"
    )
    val dot3 by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, delayMillis = 280),
            repeatMode = RepeatMode.Reverse
        ),
        label = "d3"
    )

    Surface(
        shape = MM.radius.pill,
        color = chatBubbleColors(false).container,
        modifier = modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MM.space.m, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(dot1, dot2, dot3).forEach { offset ->
                    Box(
                        Modifier
                            .offset(y = offset.dp)
                            .size(6.dp)
                            .background(c.inkMuted, CircleShape)
                    )
                }
            }
            Text(
                typingText(names),
                style = MM.type.caption,
                color = c.inkSecondary
            )
        }
    }
}

@Composable
private fun PlusItem(text: String, icon: ImageVector, onClick: () -> Unit) =
    DropdownMenuItem(
        text = { Text(text, style = MM.type.body, color = MM.colors.ink) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = MM.colors.accent, modifier = Modifier.size(MMSize.iconSmall))
        },
        onClick = onClick
    )

/** Long-press sheet (`message_actions.html`): circular emoji bar + icon action rows + destructive Delete. */
@Composable
fun MessageActionsSheet(
    m: ChatMessage,
    mine: Boolean,
    isAdmin: Boolean,
    actions: ChatActions,
    reactions: Flow<List<MessageReaction>>,
    pinnedId: String? = null,
    canModerate: Boolean = isAdmin,
    space: String = "faith",
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val current by remember(m.id) { reactions }.collectAsState(emptyList())
    val text = m.card?.text ?: m.text
    val quickEmojis = remember(space) {
        when (space) {
            "work" -> listOf("👍", "🙌", "🎯", "🚀", "💡", "🔥")
            "learning", "study" -> listOf("💡", "👏", "🎯", "📚", "👍", "🔥")
            "faith" -> CHAT_EMOJI
            else -> listOf("👍", "❤️", "😂", "🎉", "🙌", "🔥")
        }
    }
    CircleSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            quickEmojis.forEach { e ->
                val selected = current.any { it.mine && it.emoji == e }
                Surface(
                    shape = CircleShape,
                    color = if (selected) MM.colors.accentWash else MM.colors.surfaceSunk,
                    border = if (selected) BorderStroke(1.5.dp, MM.colors.accent) else null,
                    modifier = Modifier.size(44.dp).clickable { actions.onToggleReaction(m.id, e, current); onDismiss() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(e, style = MM.type.title)
                    }
                }
            }
        }
        HorizontalDivider(color = MM.colors.line)
        ActionSheetRow(Icons.Rounded.Reply, "Reply") { actions.onReply(m); onDismiss() }
        if (text.isNotBlank()) ActionSheetRow(Icons.Rounded.ContentCopy, "Copy text") { clipboard.setText(AnnotatedString(text)); onDismiss() }
        if (mine && (m.kind == MessageKind.Text || m.kind == MessageKind.Reply)) ActionSheetRow(Icons.Rounded.Edit, "Edit") { actions.onEdit(m); onDismiss() }
        if (m.kind == MessageKind.Text || m.kind == MessageKind.Reply) ActionSheetRow(Icons.Rounded.Forward, "Forward") { actions.onForward(m); onDismiss() }
        if (space == "work" && !m.deleted && m.text.isNotBlank()) {
            ActionSheetRow(Icons.Rounded.CheckCircle, "Create action item") { actions.onPromoteToPost(m, PostType.Task); onDismiss() }
            ActionSheetRow(Icons.Rounded.CheckCircleOutline, "Log decision") { actions.onPromoteToPost(m, PostType.Decision); onDismiss() }
            ActionSheetRow(Icons.Rounded.WarningAmber, "Flag blocker") { actions.onPromoteToPost(m, PostType.Blocker); onDismiss() }
        }
        // Faith & general spaces: turn a chat message into a post. Plain text only; system, poll, chain and deleted messages are excluded.
        if (space != "work" && !m.deleted && m.text.isNotBlank() && (m.kind == MessageKind.Text || m.kind == MessageKind.Reply)) {
            Text(
                "Make it a post",
                style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold),
                color = MM.colors.inkSecondary,
                modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.xs)
            )
            ActionSheetRow(Icons.Rounded.VolunteerActivism, "Prayer request") { actions.onPromoteToPost(m, PostType.Prayer); onDismiss() }
            ActionSheetRow(Icons.Rounded.Celebration, "Testimony") { actions.onPromoteToPost(m, PostType.Testimony); onDismiss() }
            ActionSheetRow(Icons.Rounded.Favorite, "Encouragement") { actions.onPromoteToPost(m, PostType.Encouragement); onDismiss() }
        }
        if (isAdmin) ActionSheetRow(Icons.Rounded.PushPin, if (pinnedId == m.id) "Unpin" else "Pin to top") { if (pinnedId == m.id) actions.onUnpin() else actions.onPin(m); onDismiss() }
        if (!mine) ActionSheetRow(Icons.Rounded.Flag, "Report") { actions.onReport(m); onDismiss() }
        if (mine || canModerate) {
            ActionSheetRow(Icons.Rounded.DeleteOutline, "Delete", destructive = true) { actions.onDelete(m); onDismiss() }
        }
    }
}

@Composable
private fun ActionSheetRow(icon: ImageVector, label: String, destructive: Boolean = false, onClick: () -> Unit) {
    val fg = if (destructive) MM.colors.danger else MM.colors.ink
    val iconBg = if (destructive) MM.colors.dangerWash else MM.colors.surfaceSunk
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MM.radius.card)
            .clickable(onClick = onClick)
            .padding(horizontal = MM.space.s, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Surface(shape = MM.radius.small, color = iconBg, modifier = Modifier.size(34.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
            }
        }
        Text(label, style = MM.type.bodyStrong.copy(fontWeight = FontWeight.Medium), color = fg)
    }
}

/** "@Name" in a message, highlighted when it names a member. */
@Composable
private fun mentionText(text: String, members: List<Member>, highlightColor: Color): androidx.compose.ui.text.AnnotatedString {
    val names = members.map { it.displayName }.filter { it.isNotBlank() }.sortedByDescending { it.length }
    val highlight = highlightColor
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            val at = text.indexOf('@', i)
            if (at < 0) { append(text.substring(i)); break }
            append(text.substring(i, at))
            val hit = names.firstOrNull { text.regionMatches(at + 1, it, 0, it.length, ignoreCase = true) }
            if (hit != null) {
                pushStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = highlight))
                append(text.substring(at, at + 1 + hit.length))
                pop()
                i = at + 1 + hit.length
            } else {
                append("@")
                i = at + 1
            }
        }
    }
}

private fun typingText(names: List<String>): String = when (names.size) {
    1 -> "${names[0]} is typing…"
    2 -> "${names[0]} and ${names[1]} are typing…"
    else -> "${names.size} people are typing…"
}
