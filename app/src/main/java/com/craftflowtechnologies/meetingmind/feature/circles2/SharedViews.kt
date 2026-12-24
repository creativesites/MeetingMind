package com.craftflowtechnologies.meetingmind.feature.circles2

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.Circles2
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesResult
import com.craftflowtechnologies.meetingmind.core.circles2.MediaAttachment
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.ShareBridge
import com.craftflowtechnologies.meetingmind.core.circles2.ShareInfo
import com.craftflowtechnologies.meetingmind.core.circles2.ShareKind
import com.craftflowtechnologies.meetingmind.core.circles2.SharedRecording
import com.craftflowtechnologies.meetingmind.core.circles2.SharedThing
import com.craftflowtechnologies.meetingmind.core.circles2.openShared
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackController
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackPhase
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material.icons.rounded.Church
import androidx.compose.runtime.collectAsState
import com.craftflowtechnologies.meetingmind.core.circles2.shareFile
import com.craftflowtechnologies.meetingmind.core.circles2.shareRecording
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.launch

/**
 * Which shared things this phone already kept, by the file's storage path (the same in a post and a chat card).
 * Remembers the kept note's id, so the card says "In your devotionals" and Undo knows what to take back.
 */
/** The open circle's name, for "Shared by Ruth · Tuesday group" on chat cards. */
val LocalCircleName = androidx.compose.runtime.staticCompositionLocalOf { "" }
/** The open circle's id, for shared cards drawn where only the post is at hand. */
val LocalCircleId = androidx.compose.runtime.staticCompositionLocalOf { "" }

internal object KeptShares {
    private fun prefs(context: Context) = context.getSharedPreferences("circles_kept_shares", Context.MODE_PRIVATE)
    fun noteFor(context: Context, path: String): String? = prefs(context).getString(path, null)
    fun remember(context: Context, path: String, noteId: String) = prefs(context).edit().putString(path, noteId).apply()
    fun forget(context: Context, path: String) = prefs(context).edit().remove(path).apply()
}

internal fun ShareKind.icon(): ImageVector = when (this) {
    ShareKind.Devotional, ShareKind.Plan -> Icons.AutoMirrored.Rounded.MenuBook
    ShareKind.Sermon -> Icons.Rounded.Church
    ShareKind.Meeting, ShareKind.Lesson -> Icons.Rounded.EventNote
    ShareKind.Cards -> Icons.Rounded.Style
    ShareKind.Verse, ShareKind.Prayer -> Icons.Rounded.FormatQuote
    ShareKind.Note -> Icons.AutoMirrored.Rounded.Notes
}

/** Where kept things go, for the "In your …" line. */
private fun ShareKind.shelf(): String = when (this) {
    ShareKind.Devotional -> "In your devotionals"
    ShareKind.Sermon -> "In your sermons"
    ShareKind.Meeting -> "In your meetings"
    else -> "In your notes"
}

/**
 * Downloads, reads and keeps a shared file; remembers the result; Undo takes it back to the Trash. One per card.
 */
private class KeepState(private val context: Context, private val circleId: String, val file: MediaAttachment, private val recording: MediaAttachment?) {
    var keptNoteId by mutableStateOf(KeptShares.noteFor(context, file.path))
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    /** Bumped on each fresh keep, to play the booklet-to-shelf motion once. */
    var keptPulse by mutableIntStateOf(0)

    suspend fun open(): CirclesResult<SharedThing> =
        Circles2.repository(context).openShared(circleId, file) { cid, path -> CircleMediaCache.fetch(context, cid, path) }

    suspend fun keep(from: String) {
        if (busy || keptNoteId != null) return
        busy = true; error = null
        try {
            when (val opened = open()) {
                is CirclesResult.Err -> error = opened.failure.message
                is CirclesResult.Ok -> {
                    val voice = recording?.let { r -> CircleMediaCache.fetch(context, circleId, r.path)?.let { SharedRecording(it, r.mime, r.durationMs) } }
                    val id = ShareBridge(context).keep(opened.value, from, voice)
                    if (id == null) error = "Couldn't save it here. Please try again."
                    else { KeptShares.remember(context, file.path, id); keptNoteId = id; keptPulse++ }
                }
            }
        } catch (e: Exception) {
            error = "Couldn't save it here. Please try again."
        } finally { busy = false }
    }

    suspend fun undo() {
        val id = keptNoteId ?: return
        runCatching { ShareBridge(context).undo(id) }
        KeptShares.forget(context, file.path)
        keptNoteId = null
    }
}

/**
 * The card for something shared from the app, inside a post: what it is, its title and one line, then Open and
 * Keep ("Add to my devotionals", "Save to my meetings"). Keeping plays a short booklet-to-shelf motion (a fade when
 * the phone asks for less motion) and leaves "In your devotionals · Undo".
 */
@Composable
fun SharedPostCard(circleId: String, circleName: String, post: Post, who: String, mine: Boolean, modifier: Modifier = Modifier) {
    val info = post.meta?.share ?: return
    val file = post.shareFile ?: return
    SharedCardBody(circleId, circleName, info, file, post.shareRecording, who, mine, modifier)
}

/** The same card for a chat message of kind share: the title is the file's name until it is opened. */
@Composable
fun SharedChatCard(circleId: String, circleName: String, file: MediaAttachment, who: String, mine: Boolean) {
    val context = LocalContext.current
    var info by remember(file.path) { mutableStateOf<ShareInfo?>(null) }
    LaunchedEffect(file.path) {
        // The card line comes from the file itself (chat messages carry no card), read once and cached by path.
        val opened = Circles2.repository(context).openShared(circleId, file) { cid, path -> CircleMediaCache.fetch(context, cid, path) }
        if (opened is CirclesResult.Ok) info = com.craftflowtechnologies.meetingmind.core.circles2.SharePayload.infoFor(opened.value)
    }
    val shown = info ?: ShareInfo(ShareKind.Note, file.name ?: "Shared from MeetingMind")
    SharedCardBody(circleId, circleName, shown, file, null, who, mine, Modifier.width(260.dp), loading = info == null)
}

@Composable
private fun SharedCardBody(
    circleId: String, circleName: String, info: ShareInfo, file: MediaAttachment, recording: MediaAttachment?,
    who: String, mine: Boolean, modifier: Modifier, loading: Boolean = false
) {
    val c = MM.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keep = remember(file.path) { KeepState(context, circleId, file, recording) }
    var viewing by remember { mutableStateOf(false) }
    val reduced = rememberSystemAnimationScale() == 0f
    val from = if (circleName.isBlank()) who else "$who · $circleName"
    val listens = info.kind == ShareKind.Devotional || info.kind == ShareKind.Sermon

    Surface(
        shape = MM.radius.card, color = c.surfaceSunk, border = BorderStroke(MMSize.hairline, c.line),
        modifier = modifier.fillMaxWidth().clip(MM.radius.card).clickable(enabled = !loading) { viewing = true }
    ) {
        Column(Modifier.padding(MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Booklet(info.kind, keep.keptPulse, reduced)
                Column(Modifier.weight(1f)) {
                    Text(info.kind.label.uppercase(), style = MM.type.overline, color = c.accent)
                    Text(info.title, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            info.summary?.let { Text(it, style = MM.type.secondary, color = c.inkSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis) }
            info.detail().takeIf { it.isNotEmpty() }?.let { Text(it, style = MM.type.caption, color = c.inkMuted) }
            if (info.kind == ShareKind.Meeting) Text("Only the words were shared. The recording stays on ${if (mine) "your" else "their"} phone.", style = MM.type.caption, color = c.inkMuted)
            keep.error?.let { StatusLine(StatusKind.Error, it) }
            if (!mine) {
                val kept = keep.keptNoteId != null
                AnimatedVisibility(kept, enter = fadeIn(), exit = fadeOut()) {
                    Row(
                        Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(info.kind.shelf(), style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.success, modifier = Modifier.weight(1f))
                        Text(
                            "Undo", style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent,
                            modifier = Modifier.clip(MM.radius.small).clickable { scope.launch { keep.undo() } }.heightIn(min = MMSize.minTouch).padding(horizontal = MM.space.s, vertical = MM.space.s)
                        )
                    }
                }
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    if (listens) ListenButton(circleId, info, keep, recording, from, enabled = !loading)
                    else if (!kept) SecondaryButton("Open", { viewing = true }, enabled = !loading)
                    if (!kept) {
                        val label = if (keep.busy) "Saving…" else info.kind.keepLabel
                        if (listens) SecondaryButton(label, { scope.launch { keep.keep(from) } }, enabled = !keep.busy && !loading)
                        else PrimaryButton(label, { scope.launch { keep.keep(from) } }, enabled = !keep.busy && !loading)
                    }
                }
            } else if (listens) {
                ListenButton(circleId, info, keep, recording, from, enabled = !loading)
            } else {
                SecondaryButton("Open", { viewing = true }, enabled = !loading)
            }
        }
    }
    if (viewing) SharedViewerSheet(circleId, info, keep, recording, from, mine, onDismiss = { viewing = false })
}

/**
 * "Listen" on a shared devotional or sermon: the sharer's recording if they sent one, otherwise this phone reads it.
 * While the voice is being made it says so, with how far it has got.
 */
@Composable
private fun ListenButton(
    circleId: String, info: ShareInfo, keep: KeepState, recording: MediaAttachment?, from: String,
    modifier: Modifier = Modifier, enabled: Boolean = true
) {
    val context = LocalContext.current
    val listen by SharedListen.state.collectAsState()
    val playback by PlaybackController.state.collectAsState()
    val path = keep.file.path
    val preparing = listen.preparing[path]
    val playing = playback.recordingId == SharedListen.playbackId(path) && playback.phase == PlaybackPhase.PLAYING
    val label = when {
        preparing != null -> "Getting the voice… ${(preparing * 100).toInt()}%"
        playing -> "Pause"
        else -> "Listen"
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
        PrimaryButton(
            label, { SharedListen.toggle(context, circleId, keep.file, recording, info.title, from) { keep.open() } },
            enabled = enabled && preparing == null, modifier = if (modifier == Modifier) Modifier else Modifier.fillMaxWidth()
        )
        listen.failed[path]?.let { StatusLine(StatusKind.Error, it) }
    }
}

/** A small booklet that lifts and settles onto a shelf line when kept; a fade instead under reduced motion. */
@Composable
private fun Booklet(kind: ShareKind, pulse: Int, reduced: Boolean) {
    val c = MM.colors
    val lift = remember { Animatable(0f) }
    LaunchedEffect(pulse) {
        if (pulse == 0) return@LaunchedEffect
        if (reduced) { lift.snapTo(1f); lift.animateTo(0f, tween(250)); return@LaunchedEffect }
        lift.snapTo(0f)
        lift.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
        lift.animateTo(0f, tween(420, easing = FastOutSlowInEasing))
    }
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(40.dp).background(c.accentWash, MM.radius.small))
        Icon(
            kind.icon(), null, tint = c.accent,
            modifier = Modifier.size(22.dp).graphicsLayer {
                val t = lift.value
                if (reduced) { alpha = 1f - 0.6f * t } else {
                    translationY = -14.dp.toPx() * t
                    rotationZ = -8f * t
                    scaleX = 1f - 0.15f * t; scaleY = 1f - 0.15f * t
                }
            }
        )
    }
}

/** Reads a shared thing in full: a devotional, a meeting (Summary · Transcript · Actions) or written words. */
@Composable
private fun SharedViewerSheet(circleId: String, info: ShareInfo, keep: KeepState, recording: MediaAttachment?, from: String, mine: Boolean, onDismiss: () -> Unit) {
    val c = MM.colors
    val scope = rememberCoroutineScope()
    var thing by remember { mutableStateOf<SharedThing?>(null) }
    var failure by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(attempt) {
        failure = null
        when (val r = keep.open()) {
            is CirclesResult.Ok -> thing = r.value
            is CirclesResult.Err -> failure = r.failure.message
        }
    }
    CircleSheet(onDismiss) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(info.kind.label.uppercase(), style = MM.type.overline, color = c.accent)
                Text(info.title, style = MM.type.title.copy(fontWeight = FontWeight.Bold), color = c.ink)
                Text("Shared by ${if (mine) "you" else from}", style = MM.type.caption, color = c.inkMuted)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "Close", tint = c.inkSecondary) }
        }
        val t = thing
        when {
            failure != null -> {
                StatusLine(StatusKind.Error, failure!!)
                SecondaryButton("Try again", { attempt++ })
            }
            t == null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = c.accent)
                Text("Opening…", style = MM.type.secondary, color = c.inkSecondary)
            }
            else -> {
                if (recording != null) VoiceBubble(circleId, recording)
                else if (info.kind == ShareKind.Devotional || info.kind == ShareKind.Sermon) {
                    ListenButton(circleId, info, keep, null, from, modifier = Modifier.fillMaxWidth())
                }
                Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) { SharedContent(t) } }
                }
                keep.error?.let { StatusLine(StatusKind.Error, it) }
                if (!mine) {
                    if (keep.keptNoteId != null) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(info.kind.shelf(), style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.success, modifier = Modifier.weight(1f))
                        SecondaryButton("Undo", { scope.launch { keep.undo() } })
                    } else SecondaryButton(if (keep.busy) "Saving…" else info.kind.keepLabel, { scope.launch { keep.keep(from) } }, enabled = !keep.busy, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun SharedContent(t: SharedThing) {
    val c = MM.colors
    @Composable fun heading(s: String) = Text(s, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.padding(top = MM.space.s))
    @Composable fun para(s: String) = Text(s, style = MM.type.body, color = c.ink)
    when (t) {
        is SharedThing.Devotional -> {
            if (t.scripture.isNotEmpty()) Text(t.scripture.joinToString(" · "), style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
            t.keyText?.let { Text(it, style = MM.type.body.copy(fontStyle = FontStyle.Italic), color = c.inkSecondary) }
            t.motivation?.let { para(it) }
            t.reflection.forEach { para(it) }
            if (t.application.isNotEmpty()) { heading("Apply it"); t.application.forEach { para("• $it") } }
            t.liveItToday?.let { heading("Live it today"); para(it) }
            t.prayer?.let { heading("Prayer"); para(it) }
            t.question?.let { heading("To think about"); para(it) }
            if (t.label.isNotBlank()) Text(t.label, style = MM.type.caption, color = c.inkMuted)
            if (t.voice != null) Text("Comes with the reader's voice settings. Your phone reads it in that voice.", style = MM.type.caption, color = c.inkMuted)
        }
        is SharedThing.Sermon -> {
            if (t.scripture.isNotEmpty()) Text(t.scripture.joinToString(" · "), style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent)
            t.mainMessage?.let { heading("Main message"); para(it) }
            if (t.keyPoints.isNotEmpty()) { heading("Key points"); t.keyPoints.forEachIndexed { i, p -> para("${i + 1}. $p") } }
            t.outline.forEach { b ->
                when (b.type) { "h" -> heading(b.text); "bullet" -> para("• ${b.text}"); "quote" -> Text(b.text, style = MM.type.body.copy(fontStyle = FontStyle.Italic), color = c.inkSecondary); else -> para(b.text) }
            }
            if (t.quotes.isNotEmpty()) {
                heading("Words worth keeping")
                t.quotes.forEach { Text("“${it.trim('“', '”', '"')}”", style = MM.type.body.copy(fontStyle = FontStyle.Italic), color = c.inkSecondary) }
            }
            t.application?.let { heading("Apply it"); para(it) }
            if (t.questions.isNotEmpty()) { heading("To think about"); t.questions.forEach { para("• $it") } }
            if (t.prayerPoints.isNotEmpty()) { heading("Prayer points"); t.prayerPoints.forEach { para("• $it") } }
            if (t.notes.isNotEmpty()) { heading("Their notes"); t.notes.forEach { para(it) } }
            t.transcript?.let { heading("Transcript"); para(it) }
            Text("Notes on what was preached. The recording stays on the sharer's phone.", style = MM.type.caption, color = c.inkMuted)
        }
        is SharedThing.Meeting -> {
            var tab by remember { mutableIntStateOf(0) }
            val tabs = listOfNotNull("Summary", "Transcript".takeIf { t.transcript != null }, "Actions (${t.actions.size})".takeIf { t.actions.isNotEmpty() })
            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                tabs.forEachIndexed { i, label -> MMChip(label, tab == i, { tab = i }) }
            }
            when (tabs.getOrNull(tab)) {
                "Transcript" -> para(t.transcript.orEmpty())
                null, "Summary" -> if (t.summary.isEmpty()) Text("No summary was shared.", style = MM.type.secondary, color = c.inkMuted) else t.summary.forEach { para(it) }
                else -> t.actions.forEach { a ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                        Icon(if (a.done) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, if (a.done) "Done" else "Open", tint = c.inkSecondary, modifier = Modifier.size(20.dp))
                        para(a.text)
                    }
                }
            }
            Text("The recording stays on the sharer's phone. Only the words were shared.", style = MM.type.caption, color = c.inkMuted)
        }
        is SharedThing.Written -> {
            t.verseRef?.let { Text(it, style = MM.type.secondary.copy(fontWeight = FontWeight.SemiBold), color = c.accent) }
            if (t.blocks.isEmpty()) Text("Nothing to show.", style = MM.type.secondary, color = c.inkMuted)
            t.blocks.forEach { b ->
                when (b.type) {
                    "h" -> heading(b.text)
                    "bullet" -> para("• ${b.text}")
                    "todo" -> para((if (b.checked) "☑ " else "☐ ") + b.text)
                    "quote" -> Text(b.text, style = MM.type.body.copy(fontStyle = FontStyle.Italic), color = c.inkSecondary)
                    else -> para(b.text)
                }
            }
        }
    }
    Spacer(Modifier.size(MM.space.xs))
}

/** The empty-state line for a list with no circles to share into. */
@Composable
internal fun NoCirclesForShare(kind: ShareKind, onCreate: () -> Unit) {
    Column(Modifier.padding(vertical = MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Icon(Icons.Rounded.Groups, null, tint = MM.colors.inkMuted)
            Text(
                when (kind) {
                    ShareKind.Meeting -> "None of your circles take meetings yet. Work and study circles do."
                    ShareKind.Devotional, ShareKind.Sermon, ShareKind.Prayer, ShareKind.Verse -> "None of your circles take ${kind.label.lowercase()}s yet. Faith and family circles do."
                    else -> "You're not in a circle that takes this yet."
                },
                style = MM.type.body, color = MM.colors.inkSecondary
            )
        }
        PrimaryButton("Start a circle", onCreate)
    }
}

/**
 * A small candle for "I'm praying": unlit until you pray, then its flame grows in and keeps a soft flicker.
 * Under reduced motion it is simply lit.
 */
@Composable
internal fun PrayingCandle(lit: Boolean, modifier: Modifier = Modifier) {
    val c = MM.colors
    val reduced = rememberSystemAnimationScale() == 0f
    val grow = remember { Animatable(if (lit) 1f else 0f) }
    LaunchedEffect(lit) { if (reduced) grow.snapTo(if (lit) 1f else 0f) else grow.animateTo(if (lit) 1f else 0f, tween(if (lit) 420 else 200, easing = FastOutSlowInEasing)) }
    val flicker = if (lit && !reduced) {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "candle")
        t.animateFloat(0.92f, 1.06f, androidx.compose.animation.core.infiniteRepeatable(tween(700, easing = FastOutSlowInEasing), androidx.compose.animation.core.RepeatMode.Reverse), label = "flicker").value
    } else 1f
    val wax = c.surfaceSunk
    val wick = c.inkMuted
    val flame = c.gold
    val glow = c.goldWash
    androidx.compose.foundation.Canvas(modifier.size(14.dp, 18.dp)) {
        val w = size.width; val h = size.height
        val bodyTop = h * 0.45f
        drawRoundRect(wax, topLeft = androidx.compose.ui.geometry.Offset(w * 0.22f, bodyTop), size = androidx.compose.ui.geometry.Size(w * 0.56f, h - bodyTop), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
        drawRoundRect(wick, topLeft = androidx.compose.ui.geometry.Offset(w * 0.22f, bodyTop), size = androidx.compose.ui.geometry.Size(w * 0.56f, h - bodyTop), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
        drawLine(wick, androidx.compose.ui.geometry.Offset(w / 2, bodyTop), androidx.compose.ui.geometry.Offset(w / 2, bodyTop - h * 0.08f), strokeWidth = 1.dp.toPx())
        val g = grow.value
        if (g > 0f) {
            val fh = h * 0.36f * g * flicker
            val fw = w * 0.34f * g
            val base = bodyTop - h * 0.06f
            drawCircle(glow, radius = fh * 0.9f, center = androidx.compose.ui.geometry.Offset(w / 2, base - fh * 0.45f))
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(w / 2, base - fh)
                quadraticTo(w / 2 + fw, base - fh * 0.35f, w / 2, base)
                quadraticTo(w / 2 - fw, base - fh * 0.35f, w / 2, base - fh)
                close()
            }
            drawPath(path, flame)
        }
    }
}
