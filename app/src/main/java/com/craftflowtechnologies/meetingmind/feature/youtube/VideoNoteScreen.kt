package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport
import com.craftflowtechnologies.meetingmind.core.practice.Rhythm
import com.craftflowtechnologies.meetingmind.core.youtube.VideoNoteStyle
import com.craftflowtechnologies.meetingmind.core.youtube.VideoStudy
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoments
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeSource
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.MM

@Composable
fun VideoNoteScreen(
    viewModel: VideoNoteViewModel,
    noteId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit
) {
    LaunchedEffect(noteId) { viewModel.load(noteId) }
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    VideoNoteContent(
        state = state,
        onBack = onBack,
        onEdit = onEdit,
        onPlay = { ms -> state.video?.let { YouTubeSource.open(context, it, ms) } },
        onStyle = viewModel::choose,
        onAsk = viewModel::ask,
        onPlant = viewModel::plant,
        onRemind = viewModel::remindToReview,
        onFind = viewModel::find
    )
}

@Composable
internal fun VideoNoteContent(
    state: VideoNoteState,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onPlay: (Long) -> Unit,
    onStyle: (VideoNoteStyle) -> Unit,
    onAsk: (String) -> Unit,
    onPlant: (String, Rhythm) -> Unit,
    onRemind: () -> Unit,
    onFind: (Long) -> Unit = {}
) {
    val c = MM.colors
    var walking by rememberSaveable { mutableStateOf(false) }
    if (walking && state.moments.isNotEmpty()) {
        androidx.activity.compose.BackHandler { walking = false }
        VideoWorldScreen(state, { walking = false }, onPlay, onFind, onPlant)
        return
    }
    Column(Modifier.fillMaxSize().background(c.background).imePadding().testTag("video_note")) {
        SkyHeader(state, onBack, onEdit)
        when {
            state.loading -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = c.accent) }
            state.missing -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("This note is no longer here.", style = MM.type.body, color = c.inkSecondary) }
            else -> {
                StyleRow(state.style, onStyle)
                Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                    NoteBody(state, onPlay, onStyle, onPlant, onRemind, onWalk = { walking = true })
                    // A beam of light crosses the page as its wording changes.
                    Sweep(state.style to state.rewrites[state.style])
                }
                AskBar(state, onAsk, onPlay)
            }
        }
    }
}

@Composable
private fun SkyHeader(state: VideoNoteState, onBack: () -> Unit, onEdit: () -> Unit) {
    val palette = stagePalette()
    Box(Modifier.fillMaxWidth().height(148.dp).clipToBounds()) {
        GardenScene(palette, fireflies = 4, animate = !MM.motion.reduced, modifier = Modifier.fillMaxSize())
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = palette.glass, border = BorderStroke(1.dp, palette.glassLine)) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = palette.ink) }
                }
                Spacer(Modifier.weight(1f))
                Surface(shape = CircleShape, color = palette.glass, border = BorderStroke(1.dp, palette.glassLine)) {
                    IconButton(onClick = onEdit, modifier = Modifier.testTag("video_note_edit")) { Icon(Icons.Rounded.Edit, contentDescription = "Edit note", tint = palette.ink) }
                }
            }
            Text(
                state.title, style = MM.type.title, color = palette.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp).semantics { heading() }
            )
            state.channel?.let { Text(it, style = MM.type.caption, color = palette.inkSoft, maxLines = 1, modifier = Modifier.padding(horizontal = 10.dp)) }
        }
    }
}

@Composable
private fun StyleRow(chosen: VideoNoteStyle, onStyle: (VideoNoteStyle) -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        VideoNoteStyle.entries.forEach { style ->
            FilterChip(
                selected = style == chosen,
                onClick = { onStyle(style) },
                label = { Text(style.label, style = MM.type.secondary) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = c.surface, labelColor = c.inkSecondary,
                    selectedContainerColor = c.accentWash, selectedLabelColor = c.ink
                ),
                modifier = Modifier.testTag("video_style_${style.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun NoteBody(
    state: VideoNoteState,
    onPlay: (Long) -> Unit,
    onStyle: (VideoNoteStyle) -> Unit,
    onPlant: (String, Rhythm) -> Unit,
    onRemind: () -> Unit,
    onWalk: () -> Unit
) {
    val c = MM.colors
    val rewrite = state.rewrites[state.style]
    val blocks = remember(state.style, rewrite, state.blocks) {
        when (state.style) {
            VideoNoteStyle.FULL -> state.blocks
            VideoNoteStyle.SPOKEN -> emptyList()
            else -> rewrite?.let { MarkdownImport.parse(it, "view", com.craftflowtechnologies.meetingmind.core.model.BlockSource.AI) }.orEmpty()
        }
    }
    // A rewrite never replaces what the person wrote: their lines lead it, word for word.
    val theirs = remember(state.style, state.blocks) {
        if (state.style.brief == null) emptyList() else state.blocks.filter { VideoStudy.isTheirs(it) }
    }
    LazyColumn(
        Modifier.fillMaxSize().testTag("video_note_body"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.partial) item {
            Text("This video is very long: the note covers the first part of it.", style = MM.type.caption, color = c.warning)
        }
        if (state.style == VideoNoteStyle.FULL && state.moments.isNotEmpty()) item(key = "world") {
            WorldPortal(state.moments.count { it.startMs in state.found }, state.moments.size, onWalk)
        }
        if (theirs.isNotEmpty()) {
            item { Text("YOUR LINES", style = MM.type.overline, color = c.inkMuted) }
            items(theirs, key = { "mine_" + it.id }) { BlockLine(it, true, onPlay) }
        }
        when {
            state.style == VideoNoteStyle.SPOKEN -> items(state.spoken) { (ms, text) ->
                Row {
                    TimeChip(ms, onPlay)
                    Spacer(Modifier.width(8.dp))
                    Text(text, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
                }
            }
            state.style.brief != null && rewrite == null -> item {
                if (state.problem != null) Column {
                    Text(state.problem, style = MM.type.body, color = c.ink)
                    TextButton(onClick = { onStyle(state.style) }) { Text("Try again", color = c.accent) }
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), color = c.accent, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Rewriting it for you…", style = MM.type.secondary, color = c.inkSecondary)
                }
            }
            else -> items(blocks, key = { it.id }) { BlockLine(it, state.style == VideoNoteStyle.FULL && VideoStudy.isTheirs(it), onPlay) }
        }
        if (state.style == VideoNoteStyle.FULL) {
            if (state.toTry.isNotEmpty()) {
                item {
                    Text("Put it to use", style = MM.type.title, color = c.ink, modifier = Modifier.padding(top = 12.dp).semantics { heading() })
                    Text("Plant one and it grows in your garden as you do it.", style = MM.type.caption, color = c.inkSecondary)
                }
                items(state.toTry, key = { "seed_$it" }) { SeedPacket(it, it in state.planted, onPlant) }
            }
            state.moments.firstOrNull()?.let { m -> item { ReviewCard(m.title, m.detail, state.reviewSet, onRemind) } }
            item {
                Text(
                    "From ${state.channel ?: "the video"} on YouTube. Times open the video there.",
                    style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(vertical = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun TimeChip(ms: Long, onPlay: (Long) -> Unit) {
    AssistChip(
        onClick = { onPlay(ms) },
        label = { Text(YouTubeMoments.stamp(ms), style = MM.type.caption, color = MM.colors.accent) },
        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = "Play from", tint = MM.colors.accent, modifier = Modifier.size(16.dp)) },
        modifier = Modifier.testTag("video_time")
    )
}

@Composable
private fun BlockLine(block: NoteBlock, theirs: Boolean, onPlay: (Long) -> Unit) {
    val c = MM.colors
    val stamped = VideoStudy.stamped(block.content.text)
    val at = block.payload[NoteBlock.PAYLOAD_START_MS]?.toLongOrNull() ?: stamped.atMs
    if (block.type == NoteBlockType.DIVIDER || stamped.text.isBlank()) return
    val style = when (block.type) {
        NoteBlockType.HEADING_1, NoteBlockType.HEADING_2 -> MM.type.title
        NoteBlockType.HEADING_3 -> MM.type.bodyStrong
        else -> MM.type.body
    }
    val prefix = when (block.type) {
        NoteBlockType.BULLET -> "•  "
        NoteBlockType.CHECKLIST -> if (block.checked) "☑  " else "☐  "
        NoteBlockType.QUOTE -> "“"
        else -> ""
    }
    Column(
        if (theirs) Modifier.fillMaxWidth().background(c.accentWash, MM.radius.card).padding(10.dp).testTag("video_your_line")
        else Modifier.fillMaxWidth()
    ) {
        Text(
            prefix + stamped.text + if (block.type == NoteBlockType.QUOTE) "”" else "",
            style = style,
            color = c.ink,
            textDecoration = if (block.checked) TextDecoration.LineThrough else null
        )
        if (theirs) Text("Yours", style = MM.type.caption, color = c.inkSecondary)
        if (at != null) TimeChip(at, onPlay)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SeedPacket(title: String, planted: Boolean, onPlant: (String, Rhythm) -> Unit) {
    val c = MM.colors
    var rhythm by rememberSaveable(title) { mutableStateOf(Rhythm.THREE_A_WEEK) }
    val grown by animateFloatAsState(if (planted) 1f else 0f, tween(if (MM.motion.reduced) 0 else 1200), label = "grow")
    Surface(shape = MM.radius.card, color = c.surface, border = BorderStroke(1.dp, c.line), modifier = Modifier.fillMaxWidth().testTag("video_seed")) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MM.type.bodyStrong, color = c.ink)
                if (planted) {
                    Text("Planted. It's in your garden.", style = MM.type.caption, color = c.success)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(Rhythm.DAILY, Rhythm.THREE_A_WEEK, Rhythm.WEEKLY).forEach { r ->
                            FilterChip(selected = r == rhythm, onClick = { rhythm = r }, label = { Text(r.label, style = MM.type.caption) })
                        }
                    }
                    TextButton(onClick = { onPlant(title, rhythm) }, modifier = Modifier.testTag("video_plant")) {
                        Text("Plant it", style = MM.type.bodyStrong, color = c.accent)
                    }
                }
            }
            if (planted) Plant(
                PlantLook(leaves = 2 + (grown * 4f).toInt(), bloom = grown > 0.8f, glowing = true),
                animate = !MM.motion.reduced,
                modifier = Modifier.size(width = 64.dp, height = 84.dp).graphicsLayer {
                    scaleY = 0.3f + 0.7f * grown
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                }
            )
        }
    }
}

/** A card with the question on one face and the answer on the other; it turns over in 3D. */
@Composable
private fun ReviewCard(question: String, answer: String, reminderSet: Boolean, onRemind: () -> Unit) {
    val c = MM.colors
    var flipped by rememberSaveable { mutableStateOf(false) }
    val turn by animateFloatAsState(if (flipped) 180f else 0f, tween(if (MM.motion.reduced) 0 else 500), label = "flip")
    val back = turn > 90f
    Surface(
        onClick = { flipped = !flipped },
        shape = MM.radius.card,
        color = if (back) c.accentWash else c.surface,
        border = BorderStroke(1.dp, c.line),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .graphicsLayer { rotationY = turn; cameraDistance = 14f * density }
            .testTag("video_review_card")
            .semantics { contentDescription = if (flipped) "Answer. Tap to turn back." else "Question. Tap to see the answer." }
    ) {
        Column(Modifier.graphicsLayer { if (back) rotationY = 180f }.padding(16.dp)) {
            Text(if (back) "THE ANSWER" else "DO YOU REMEMBER?", style = MM.type.overline, color = c.inkMuted)
            Spacer(Modifier.height(6.dp))
            Text(if (back) answer else "What did they say about: $question?", style = MM.type.body, color = c.ink)
            Spacer(Modifier.height(6.dp))
            if (reminderSet) Text("I'll bring this back in 2 days.", style = MM.type.caption, color = c.success)
            else TextButton(onClick = onRemind, contentPadding = PaddingValues(0.dp), modifier = Modifier.testTag("video_remind")) {
                Text("Ask me again in 2 days", style = MM.type.secondary, color = c.accent)
            }
        }
    }
}

@Composable
private fun Sweep(key: Any) {
    if (MM.motion.reduced) return
    val c = MM.colors
    val across = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) { first = false; return@LaunchedEffect }
        across.snapTo(0f)
        across.animateTo(1f, tween(900))
    }
    Canvas(Modifier.fillMaxSize()) {
        if (across.value >= 1f) return@Canvas
        val x = -size.width * 0.4f + size.width * 1.8f * across.value
        drawRect(
            Brush.linearGradient(
                listOf(c.accent.copy(alpha = 0f), c.accent.copy(alpha = 0.22f), c.accent.copy(alpha = 0f)),
                start = Offset(x - size.width * 0.25f, 0f), end = Offset(x + size.width * 0.25f, size.height * 0.3f)
            )
        )
    }
}

@Composable
private fun AskBar(state: VideoNoteState, onAsk: (String) -> Unit, onPlay: (Long) -> Unit) {
    val c = MM.colors
    var question by rememberSaveable { mutableStateOf("") }
    fun send() { if (question.isNotBlank()) { onAsk(question); question = "" } }
    Surface(color = c.surface, shadowElevation = 8.dp) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
            state.answers.lastOrNull()?.let { a ->
                Column(Modifier.testTag("video_answer")) {
                    Text(a.question, style = MM.type.caption, color = c.inkMuted)
                    if (a.answer == null) Text("Looking through the video…", style = MM.type.secondary, color = c.inkSecondary)
                    else {
                        val stamped = VideoStudy.stamped(a.answer)
                        Text(stamped.text, style = MM.type.secondary, color = if (a.failed) c.danger else c.ink, maxLines = 6, overflow = TextOverflow.Ellipsis)
                        stamped.atMs?.let { TimeChip(it, onPlay) }
                    }
                }
            }
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                singleLine = true,
                placeholder = { Text("Ask about this video", style = MM.type.body, color = c.inkMuted) },
                trailingIcon = {
                    IconButton(onClick = ::send, modifier = Modifier.testTag("video_ask_send")) {
                        Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Ask", tint = c.accent)
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = c.ink, unfocusedTextColor = c.ink,
                    focusedBorderColor = c.accent, unfocusedBorderColor = c.line, cursorColor = c.accent
                ),
                modifier = Modifier.fillMaxWidth().testTag("video_ask_field")
            )
        }
    }
}
