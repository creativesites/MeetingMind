package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------- on the page

/** "0:12", "2:34". */
internal fun clipClock(ms: Long?): String {
    val s = ((ms ?: 0L) / 1000).toInt()
    return "%d:%02d".format(s / 60, s % 60)
}

/**
 * Everything taped into a page: photos and video as polaroids, voice notes, the song of the day
 * and the stickers. Laid out on the paper under the words.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PageKeepsakes(
    entry: JournalEntry, c: JournalUi, voice: ClipState, onPlayVoice: (PageMedia) -> Unit, onOpen: (PageMedia) -> Unit
) {
    val pictures = entry.media.filter { it.isPicture || it.kind == PageMediaKind.VIDEO }
    val voices = entry.media.filter { it.kind == PageMediaKind.VOICE }
    if (pictures.isNotEmpty()) {
        FlowRow(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).testTag("journal_page_pictures"),
            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            pictures.forEachIndexed { i, m ->
                val tilt = if (i % 2 == 0) -2.5f else 2f
                if (m.kind == PageMediaKind.VIDEO) VideoPolaroid(m, tilt) { onOpen(m) } else TapedPicture(m, tilt) { onOpen(m) }
            }
        }
    }
    voices.forEach { m -> VoiceNote(m, voice.playing == m.id, if (voice.playing == m.id) voice.progress else 0f, c, { onPlayVoice(m) }, { onOpen(m) }) }
    entry.extras.song?.let { SongLine(it, c) }
    if (entry.extras.stickers.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().testTag("journal_page_stickers"), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)) {
            entry.extras.stickers.forEachIndexed { i, s ->
                JournalStickerArt(s, Modifier.size(40.dp).rotate(((i * 37) % 21 - 10).toFloat()))
            }
        }
    }
}

/** A photo, doodle or ticket on a polaroid, taped on with washi tape. */
@Composable
internal fun TapedPicture(m: PageMedia, tilt: Float, onClick: () -> Unit) {
    val ticket = m.kind == PageMediaKind.TICKET
    Box(Modifier.rotate(tilt)) {
        Column(
            Modifier.padding(top = 8.dp).width(if (ticket) 168.dp else 140.dp).shadow(4.dp, RoundedCornerShape(2.dp)).background(JournalColors.Polaroid)
                .clickable(role = Role.Button, onClickLabel = "Look closer", onClick = onClick)
                .semantics { contentDescription = m.caption ?: m.kind.name.lowercase() }
                .testTag("journal_media_${m.id}").padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 4.dp)
        ) {
            AsyncImage(
                File(m.path), contentDescription = null, contentScale = if (m.kind == PageMediaKind.DOODLE) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().aspectRatio(if (ticket) 1.7f else 1f).background(JournalColors.PaperEdge)
            )
            Text(
                m.caption ?: when (m.kind) { PageMediaKind.DOODLE -> "a doodle"; PageMediaKind.TICKET -> "kept this"; else -> " " },
                color = JournalColors.InkSoft, fontFamily = CaveatFamily, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Box(Modifier.align(Alignment.TopCenter).width(54.dp).height(16.dp).rotate(-tilt * 1.5f).background(JournalColors.Washi))
    }
}

/** A video's first frame on a polaroid, with its length. */
@Composable
private fun VideoPolaroid(m: PageMedia, tilt: Float, onClick: () -> Unit) {
    val frame by produceState<ImageBitmap?>(null, m.path) { value = videoFrame(m.path) }
    Column(
        Modifier.rotate(tilt).padding(top = 8.dp).width(140.dp).shadow(4.dp, RoundedCornerShape(2.dp)).background(JournalColors.Polaroid)
            .clickable(role = Role.Button, onClickLabel = "Play the video", onClick = onClick)
            .semantics { contentDescription = "Video, ${clipClock(m.durationMs)}" }
            .testTag("journal_media_${m.id}").padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 4.dp)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).background(JournalColors.Band), contentAlignment = Alignment.Center) {
            frame?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
            LiveVideoPreview(m.id, m.path, Modifier.fillMaxSize())
            Box(Modifier.size(38.dp).clip(CircleShape).background(JournalColors.Shadow), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = null, tint = JournalColors.Paper)
            }
        }
        Text(
            (m.caption?.let { "$it, " } ?: "") + clipClock(m.durationMs), color = JournalColors.InkSoft, fontFamily = CaveatFamily, fontSize = 17.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
        )
    }
}

private suspend fun videoFrame(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    if (!File(path).exists()) return@withContext null
    runCatching {
        val r = MediaMetadataRetriever()
        try { r.setDataSource(path); r.getFrameAtTime(0)?.asImageBitmap() } finally { r.release() }
    }.getOrNull()
}

/** A voice note: play, a little waveform, its length. */
@Composable
private fun VoiceNote(m: PageMedia, playing: Boolean, progress: Float, c: JournalUi, onPlay: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.accentSoft).padding(6.dp).testTag("journal_voice_${m.id}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.accent)
                .clickable(role = Role.Button, onClickLabel = if (playing) "Pause the voice note" else "Play the voice note", onClick = onPlay),
            contentAlignment = Alignment.Center
        ) { Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null, tint = c.onAccent) }
        Canvas(Modifier.weight(1f).height(28.dp)) {
            val bars = 34; val step = size.width / bars
            (0 until bars).forEach { i ->
                val h = (0.25f + kotlin.math.abs(sin(i * 1.7f + m.id.length)) * 0.75f) * size.height
                val done = i.toFloat() / bars < progress
                drawLine(if (done) c.accent else c.accent.copy(alpha = 0.4f), Offset(i * step + step / 2, (size.height - h) / 2), Offset(i * step + step / 2, (size.height + h) / 2), step * 0.5f, StrokeCap.Round)
            }
        }
        Text(clipClock(m.durationMs), color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
        IconButton(onClick = onMore, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.Delete, contentDescription = "Remove the voice note", tint = c.paperInkSoft, modifier = Modifier.size(18.dp)) }
    }
}

@Composable
private fun SongLine(song: String, c: JournalUi) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.chip).padding(horizontal = 12.dp, vertical = 10.dp).testTag("journal_page_song"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(Icons.Outlined.MusicNote, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        Column {
            Text("SONG OF THE DAY", color = c.inkSoft, fontFamily = InterFamily, fontSize = 10.sp, letterSpacing = 1.2.sp)
            Text(song, color = c.ink, fontFamily = FrauncesFamily, fontSize = 15.sp)
        }
    }
}

/** The postmark in the page's corner: where, and the weather. */
@Composable
internal fun PageStamp(extras: PageExtras, c: JournalUi, modifier: Modifier = Modifier) {
    if (!extras.hasStamp) return
    val ink = if (c.isDark) c.paperInkSoft else JournalColors.Ribbon
    val desc = listOfNotNull(extras.place, extras.temperature, extras.weather?.label).joinToString(", ")
    Box(modifier.size(84.dp).rotate(-8f).semantics { contentDescription = "Postmark: $desc" }.testTag("journal_page_stamp"), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2 - 2.dp.toPx()
            drawCircle(ink.copy(alpha = 0.75f), r, style = Stroke(1.6.dp.toPx()))
            drawCircle(ink.copy(alpha = 0.5f), r - 5.dp.toPx(), style = Stroke(0.8.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
            extras.place?.let { Text(it.uppercase(), color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 8.5.sp, letterSpacing = 0.8.sp, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 10.sp) }
            extras.temperature?.let { Text(it, color = ink, fontFamily = FrauncesFamily, fontSize = 15.sp) }
            extras.weather?.let { Text(it.label.uppercase(), color = ink, fontFamily = InterFamily, fontSize = 8.sp, letterSpacing = 0.8.sp) }
        }
    }
}

// ---------------------------------------------------------------- stickers

/** A die-cut sticker, drawn (no image files), so it is sharp at any size and in either theme. */
@Composable
fun JournalStickerArt(s: JournalSticker, modifier: Modifier = Modifier) {
    Canvas(modifier.semantics { contentDescription = "${s.label} sticker" }) {
        val ink = JournalColors.sticker(s.name)
        val r = size.minDimension / 2
        val o = Offset(size.width / 2, size.height / 2)
        drawCircle(JournalColors.Shadow.copy(alpha = 0.12f), r * 0.96f, o + Offset(0f, r * 0.06f))
        drawCircle(JournalColors.Polaroid, r * 0.94f, o)
        val k = r * 0.62f
        when (s) {
            JournalSticker.SUN -> {
                drawCircle(ink, k * 0.55f, o)
                (0 until 8).forEach { i ->
                    val a = i * Math.PI.toFloat() / 4
                    drawLine(ink, o + Offset(cos(a), sin(a)) * k * 0.75f, o + Offset(cos(a), sin(a)) * k, k * 0.14f, StrokeCap.Round)
                }
            }
            JournalSticker.LEAF -> {
                val p = Path().apply {
                    moveTo(o.x - k * 0.8f, o.y + k * 0.8f)
                    cubicTo(o.x - k * 0.9f, o.y - k * 0.6f, o.x + k * 0.3f, o.y - k, o.x + k * 0.85f, o.y - k * 0.85f)
                    cubicTo(o.x + k * 0.9f, o.y + k * 0.1f, o.x + k * 0.1f, o.y + k * 0.95f, o.x - k * 0.8f, o.y + k * 0.8f)
                }
                drawPath(p, ink)
                drawLine(JournalColors.Polaroid, Offset(o.x - k * 0.6f, o.y + k * 0.6f), Offset(o.x + k * 0.6f, o.y - k * 0.6f), k * 0.08f, StrokeCap.Round)
            }
            JournalSticker.HEART -> drawPath(heart(o, k), ink)
            JournalSticker.RAIN -> {
                drawCircle(ink.copy(alpha = 0.55f), k * 0.42f, o + Offset(-k * 0.3f, -k * 0.2f))
                drawCircle(ink.copy(alpha = 0.55f), k * 0.5f, o + Offset(k * 0.2f, -k * 0.35f))
                drawRoundRect(ink.copy(alpha = 0.55f), o + Offset(-k * 0.72f, -k * 0.2f), Size(k * 1.4f, k * 0.45f), androidx.compose.ui.geometry.CornerRadius(k * 0.22f))
                listOf(-0.45f, 0f, 0.45f).forEach { x -> drawLine(ink, o + Offset(k * x, k * 0.45f), o + Offset(k * (x - 0.12f), k * 0.85f), k * 0.12f, StrokeCap.Round) }
            }
            JournalSticker.STAR -> drawPath(star(o, k, k * 0.45f), ink)
            JournalSticker.TEA -> {
                drawRoundRect(ink, o + Offset(-k * 0.6f, -k * 0.2f), Size(k * 1.05f, k * 0.9f), androidx.compose.ui.geometry.CornerRadius(k * 0.2f))
                drawCircle(ink, k * 0.25f, o + Offset(k * 0.5f, k * 0.2f), style = Stroke(k * 0.12f))
                listOf(-0.3f, 0.05f).forEach { x ->
                    drawLine(ink.copy(alpha = 0.6f), o + Offset(k * x, -k * 0.35f), o + Offset(k * (x + 0.1f), -k * 0.8f), k * 0.09f, StrokeCap.Round)
                }
            }
            JournalSticker.MOON -> {
                val full = Path().apply { addOval(androidx.compose.ui.geometry.Rect(o, k * 0.8f)) }
                val bite = Path().apply { addOval(androidx.compose.ui.geometry.Rect(o + Offset(k * 0.4f, -k * 0.25f), k * 0.7f)) }
                drawPath(Path().apply { op(full, bite, PathOperation.Difference) }, ink)
            }
            JournalSticker.FLOWER -> {
                (0 until 5).forEach { i ->
                    val a = i * 2 * Math.PI.toFloat() / 5 - Math.PI.toFloat() / 2
                    drawCircle(ink, k * 0.36f, o + Offset(cos(a), sin(a)) * k * 0.5f)
                }
                drawCircle(JournalColors.sticker("SUN"), k * 0.28f, o)
            }
        }
    }
}

private fun heart(o: Offset, k: Float) = Path().apply {
    moveTo(o.x, o.y + k * 0.8f)
    cubicTo(o.x - k * 1.1f, o.y, o.x - k * 0.6f, o.y - k * 0.95f, o.x, o.y - k * 0.35f)
    cubicTo(o.x + k * 0.6f, o.y - k * 0.95f, o.x + k * 1.1f, o.y, o.x, o.y + k * 0.8f)
    close()
}

private fun star(o: Offset, outer: Float, inner: Float) = Path().apply {
    (0 until 10).forEach { i ->
        val r = if (i % 2 == 0) outer else inner
        val a = i * Math.PI.toFloat() / 5 - Math.PI.toFloat() / 2
        val p = o + Offset(cos(a), sin(a)) * r
        if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

// ---------------------------------------------------------------- a voice note playing

data class ClipState(val playing: String? = null, val progress: Float = 0f)

/** Plays one voice note at a time, from the page's folder. */
class JournalClipPlayer {
    private var player: MediaPlayer? = null
    private val _state = MutableStateFlow(ClipState())
    val state: StateFlow<ClipState> = _state.asStateFlow()

    fun toggle(m: PageMedia) {
        if (_state.value.playing == m.id) { stop(); return }
        stop()
        player = runCatching {
            MediaPlayer().apply {
                setDataSource(m.path); prepare(); start()
                setOnCompletionListener { stop() }
            }
        }.getOrNull()
        if (player != null) _state.value = ClipState(m.id, 0f)
    }

    fun tick() {
        val p = player ?: return
        runCatching { if (p.duration > 0) _state.value = _state.value.copy(progress = p.currentPosition.toFloat() / p.duration) }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        _state.value = ClipState()
    }
}

@Composable
internal fun rememberClipPlayer(): JournalClipPlayer {
    val player = remember { JournalClipPlayer() }
    val state by player.state.collectAsState()
    LaunchedEffect(state.playing) { while (state.playing != null) { player.tick(); delay(200) } }
    DisposableEffect(Unit) { onDispose { player.stop() } }
    return player
}

// ---------------------------------------------------------------- looking closer

/** A picture or video full screen, with Remove from page. */
@Composable
internal fun MediaViewer(m: PageMedia, onClose: () -> Unit, onRemove: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(JournalColors.Band).statusBarsPadding().navigationBarsPadding().testTag("journal_media_viewer")) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = JournalColors.Paper) }
                Text(m.caption ?: "", color = JournalColors.Paper, fontFamily = CaveatFamily, fontSize = 22.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { confirm = true }, modifier = Modifier.size(48.dp).testTag("journal_media_remove")) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Remove from the page", tint = JournalColors.Paper)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                when (m.kind) {
                    PageMediaKind.VIDEO -> AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                setVideoPath(m.path)
                                setMediaController(MediaController(ctx).also { it.setAnchorView(this) })
                                setOnPreparedListener { start() }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    PageMediaKind.VOICE -> Icon(Icons.Outlined.Mic, contentDescription = null, tint = JournalColors.Paper, modifier = Modifier.size(64.dp))
                    else -> AsyncImage(File(m.path), contentDescription = m.caption, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
            }
            if (confirm) {
                Row(
                    Modifier.fillMaxWidth().background(JournalColors.Paper).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Take this off the page? It is deleted from the phone.", color = JournalColors.Ink, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    val c = JournalColors.ui(false)
                    JournalPill("Keep", c, "journal_media_keep", PillKind.QUIET) { confirm = false }
                    JournalPill("Remove", c.copy(accent = c.danger), "journal_media_remove_yes", PillKind.ACCENT) { onRemove() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- the Add to page sheet

/** What the sheet can add; the host turns each into a picker, the camera or a panel. */
enum class AddKind(val label: String, val icon: ImageVector) {
    PHOTOS("Photos", Icons.Outlined.PhotoLibrary),
    CAMERA("Camera", Icons.Outlined.PhotoCamera),
    VIDEO("Video", Icons.Outlined.Videocam),
    VOICE("Voice", Icons.Outlined.Mic),
    DOODLE("Doodle", Icons.Outlined.Draw),
    PLACE("Place", Icons.Outlined.Place),
    WEATHER("Weather", Icons.Outlined.WbSunny),
    SONG("Song", Icons.Outlined.MusicNote),
    TICKET("Ticket", Icons.Outlined.ConfirmationNumber),
    FLOWER("Flower", Icons.Outlined.LocalFlorist)
}

/** The voice recorder's state, shown in the sheet. */
data class VoiceRecUi(val recording: Boolean = false, val elapsedMs: Long = 0, val denied: Boolean = false)

/**
 * Add to this page: photos and video from the phone, the camera, a voice note, a doodle, the place
 * and weather (a postmark), the song of the day, a ticket, and a sheet of stickers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun JournalAddSheet(
    entry: JournalEntry,
    voice: VoiceRecUi,
    onPick: (AddKind) -> Unit,
    onStopVoice: (keep: Boolean) -> Unit,
    onStickers: (List<JournalSticker>) -> Unit,
    onStamp: (String?, JournalWeather?, String?) -> Unit,
    onSong: (String?) -> Unit,
    onDismiss: () -> Unit,
    blooms: List<JournalBloom> = emptyList(),
    onBloom: (String?) -> Unit = {}
) {
    val c = JournalColors.ui(MM.colors.isDark)
    ModalBottomSheet(onDismissRequest = { if (!voice.recording) onDismiss() }, containerColor = c.paper) {
        JournalAddContent(entry, voice, c, onPick, onStopVoice, onStickers, onStamp, onSong, blooms = blooms, onBloom = onBloom)
    }
}

/** The sheet's content, stateless apart from which panel is open, so it is screenshot-tested. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun JournalAddContent(
    entry: JournalEntry,
    voice: VoiceRecUi,
    c: JournalUi,
    onPick: (AddKind) -> Unit,
    onStopVoice: (keep: Boolean) -> Unit,
    onStickers: (List<JournalSticker>) -> Unit,
    onStamp: (String?, JournalWeather?, String?) -> Unit,
    onSong: (String?) -> Unit,
    startPanel: AddKind? = null,
    blooms: List<JournalBloom> = emptyList(),
    onBloom: (String?) -> Unit = {}
) {
    var panel by rememberSaveable { mutableStateOf(startPanel) }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).testTag("journal_add_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Add to this page", color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 22.sp)
            Text("tape it in", color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 19.sp)
        }
        if (voice.recording || voice.denied) {
            VoicePanel(voice, c, onStopVoice)
        } else when (panel) {
            AddKind.PLACE, AddKind.WEATHER -> StampPanel(entry.extras, c, { p, w, t -> onStamp(p, w, t); panel = null }) { panel = null }
            AddKind.SONG -> SongPanel(entry.extras.song, c, { onSong(it); panel = null }) { panel = null }
            AddKind.FLOWER -> FlowerPanel(entry, blooms, c, { onBloom(it); panel = null }) { panel = null }
            else -> {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 5) {
                    AddKind.entries.filter { it != AddKind.FLOWER || blooms.isNotEmpty() }.forEach { k ->
                        Column(
                            Modifier.width(58.dp).clip(RoundedCornerShape(14.dp))
                                .clickable(role = Role.Button, onClickLabel = "Add ${k.label.lowercase()}") {
                                    if (k in Panels) panel = k else onPick(k)
                                }
                                .testTag("journal_add_${k.name.lowercase()}").padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val tint = when (k) {
                                AddKind.DOODLE, AddKind.FLOWER -> JournalColors.Ribbon
                                AddKind.PLACE, AddKind.WEATHER -> JournalColors.SeedGreen
                                AddKind.SONG, AddKind.TICKET -> JournalColors.moodInk("TIRED", false)
                                else -> JournalColors.Indigo
                            }
                            Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(tint.copy(alpha = if (c.isDark) 0.28f else 0.12f)), contentAlignment = Alignment.Center) {
                                Icon(k.icon, contentDescription = null, tint = if (c.isDark) c.paperInk else tint, modifier = Modifier.size(22.dp))
                            }
                            Text(k.label, color = c.paperInk, fontFamily = InterFamily, fontSize = 11.5.sp, maxLines = 1)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("STICKERS", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 11.sp, letterSpacing = 1.2.sp, modifier = Modifier.weight(1f))
                    Text("up to ${PageKeys.MAX_STICKERS} on a page", color = c.paperInkSoft, fontFamily = CaveatFamily, fontSize = 16.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JournalSticker.entries.forEach { s ->
                        val on = s in entry.extras.stickers
                        Box(
                            Modifier.size(52.dp).clip(CircleShape)
                                .then(if (on) Modifier.border(2.dp, c.accent, CircleShape) else Modifier)
                                .selectable(selected = on, role = Role.Checkbox) {
                                    val now = entry.extras.stickers
                                    onStickers(if (on) now - s else (now + s).takeLast(PageKeys.MAX_STICKERS))
                                }
                                .testTag("journal_sticker_${s.name.lowercase()}").padding(5.dp)
                        ) { JournalStickerArt(s, Modifier.fillMaxSize()) }
                    }
                }
                Text(
                    "Kept inside your journal on this phone and in your backups. Videos up to a minute. Nothing is uploaded unless you turn on sync.",
                    color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    }
}

/** The kinds that open a panel in the sheet rather than a picker. */
private val Panels = setOf(AddKind.PLACE, AddKind.WEATHER, AddKind.SONG, AddKind.FLOWER)

private val BloomDay: java.time.format.DateTimeFormatter = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", java.util.Locale.ENGLISH)

/** Press a flower from the garden: each practice that bloomed, the one from this page's day first. */
@Composable
private fun FlowerPanel(entry: JournalEntry, blooms: List<JournalBloom>, c: JournalUi, onPress: (String?) -> Unit, onCancel: () -> Unit) {
    val ordered = blooms.sortedByDescending { it.day == entry.date }
    Column(Modifier.fillMaxWidth().testTag("journal_flower_panel"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Press a flower from your garden", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        ordered.take(8).forEachIndexed { i, b ->
            val on = entry.bloom == b.title
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (on) c.accentSoft else c.chip)
                    .selectable(selected = on, role = Role.RadioButton) { onPress(if (on) null else b.title) }
                    .testTag("journal_flower_$i").padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PressedBloom(b.title, small = true)
                Column(Modifier.weight(1f)) {
                    Text(b.title, color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val when_ = when {
                        b.day == entry.date -> "bloomed this day"
                        b.day != null -> "bloomed " + b.day.format(BloomDay)
                        else -> "bloomed"
                    }
                    Text(when_, color = if (b.day == entry.date) c.accent else c.paperInkSoft, fontFamily = CaveatFamily, fontSize = 17.sp)
                }
                if (on) Text("Take it out", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
            }
        }
        JournalPill("Back", c.copy(ink = c.paperInk), "journal_flower_back", PillKind.QUIET, onClick = onCancel)
    }
}

@Composable
private fun VoicePanel(v: VoiceRecUi, c: JournalUi, onStop: (Boolean) -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.accentSoft).padding(16.dp).testTag("journal_voice_panel"),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (v.denied) {
            Text("The microphone is off for MeetingMind. Turn it on in Settings to add a voice note.", color = c.paperInk, fontFamily = InterFamily, fontSize = 14.sp, textAlign = TextAlign.Center)
            JournalPill("OK", c, "journal_voice_ok", PillKind.QUIET) { onStop(false) }
            return@Column
        }
        Text(clipClock(v.elapsedMs), color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 32.sp)
        Text("Recording a voice note for this page", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JournalPill("Cancel", c.copy(ink = c.paperInk), "journal_voice_cancel", PillKind.QUIET) { onStop(false) }
            JournalPill("Stop and keep", c, "journal_voice_keep", PillKind.ACCENT, Icons.Outlined.Stop) { onStop(true) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StampPanel(extras: PageExtras, c: JournalUi, onSave: (String?, JournalWeather?, String?) -> Unit, onCancel: () -> Unit) {
    var place by rememberSaveable { mutableStateOf(extras.place.orEmpty()) }
    var temp by rememberSaveable { mutableStateOf(extras.temperature.orEmpty()) }
    var weather by rememberSaveable { mutableStateOf(extras.weather) }
    Column(Modifier.fillMaxWidth().testTag("journal_stamp_panel"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("A postmark for the page", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        JournalField(place, { place = it.take(40) }, "Where were you? (River path)", c, "journal_place_field")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalWeather.entries.forEach { w ->
                val on = weather == w
                Box(
                    Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.accent else c.chip)
                        .selectable(selected = on, role = Role.RadioButton) { weather = if (on) null else w }
                        .testTag("journal_weather_${w.name.lowercase()}").padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) { Text(w.label, color = if (on) c.onAccent else c.ink, fontFamily = InterFamily, fontSize = 13.sp) }
            }
        }
        JournalField(temp, { temp = it.take(8) }, "Temperature (27°)", c, "journal_temp_field")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JournalPill("Back", c.copy(ink = c.paperInk), "journal_stamp_back", PillKind.QUIET, onClick = onCancel)
            JournalPill("Stamp it", c, "journal_stamp_save", PillKind.ACCENT) {
                onSave(place.trim().ifEmpty { null }, weather, temp.trim().ifEmpty { null })
            }
        }
    }
}

@Composable
private fun SongPanel(song: String?, c: JournalUi, onSave: (String?) -> Unit, onCancel: () -> Unit) {
    var text by rememberSaveable { mutableStateOf(song.orEmpty()) }
    Column(Modifier.fillMaxWidth().testTag("journal_song_panel"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("The song of the day", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        JournalField(text, { text = it.take(80) }, "Song, and who it's by", c, "journal_song_field")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            JournalPill("Back", c.copy(ink = c.paperInk), "journal_song_back", PillKind.QUIET, onClick = onCancel)
            JournalPill("Add the song", c, "journal_song_save", PillKind.ACCENT) { onSave(text.trim().ifEmpty { null }) }
        }
    }
}

@Composable
internal fun JournalField(value: String, onChange: (String) -> Unit, placeholder: String, c: JournalUi, tag: String, minHeight: Int = 52, singleLine: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = singleLine,
        modifier = Modifier.fillMaxWidth().heightIn(min = minHeight.dp).testTag(tag),
        placeholder = { Text(placeholder, color = c.paperInkSoft) },
        textStyle = MM.type.body.copy(color = c.paperInk),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.paperRule, cursorColor = c.accent)
    )
}

// ---------------------------------------------------------------- the doodle pad

private data class Line(val points: List<Offset>, val color: Color, val width: Float)

/** A page to draw on with a finger: four inks, undo, keep. Kept as a picture on the page. */
@Composable
internal fun DoodlePad(onKeep: (Bitmap) -> Unit, onCancel: () -> Unit) {
    val c = JournalColors.ui(MM.colors.isDark)
    val inks = listOf(JournalColors.Ink, JournalColors.Indigo, JournalColors.Ribbon, JournalColors.SeedGreen)
    var ink by remember { mutableStateOf(inks.first()) }
    val lines = remember { mutableStateListOf<Line>() }
    var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_doodle")) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) { Icon(Icons.Outlined.Close, contentDescription = "Close without keeping", tint = c.ink) }
                Text("Doodle", color = c.ink, fontFamily = FrauncesFamily, fontSize = 22.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { if (lines.isNotEmpty()) lines.removeAt(lines.lastIndex) }, enabled = lines.isNotEmpty(), modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Outlined.Undo, contentDescription = "Undo", tint = if (lines.isNotEmpty()) c.ink else c.line)
                }
            }
            Box(
                Modifier.weight(1f).fillMaxWidth().padding(16.dp).shadow(6.dp, RoundedCornerShape(6.dp)).background(JournalColors.Paper)
                    .onSizeChanged { area = it }
                    .pointerInput(ink) {
                        detectDragGestures(
                            onDragStart = { current = listOf(it) },
                            onDrag = { change, _ -> current = current + change.position },
                            onDragEnd = { if (current.size > 1) lines.add(Line(current, ink, 4.dp.toPx())); current = emptyList() },
                            onDragCancel = { current = emptyList() }
                        )
                    }
                    .semantics { contentDescription = "Drawing area" }
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    lines.forEach { drawLine(it) }
                    if (current.size > 1) drawLine(Line(current, ink, 4.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                inks.forEachIndexed { i, k ->
                    Box(
                        Modifier.size(40.dp).clip(CircleShape).background(k)
                            .then(if (ink == k) Modifier.border(3.dp, c.gold, CircleShape) else Modifier)
                            .selectable(selected = ink == k, role = Role.RadioButton) { ink = k }
                            .semantics { contentDescription = listOf("Black ink", "Blue ink", "Red ink", "Green ink")[i] }
                    )
                }
                Spacer(Modifier.weight(1f))
                JournalPill("Keep it", c, "journal_doodle_keep", PillKind.GOLD, enabled = lines.isNotEmpty()) {
                    if (area.width > 0 && area.height > 0) onKeep(renderDoodle(lines, area))
                }
            }
        }
    }
}

private fun DrawScope.drawLine(l: Line) {
    val p = Path().apply { l.points.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
    drawPath(p, l.color, style = Stroke(l.width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Draws the lines onto paper at most 1080 pixels wide. */
private fun renderDoodle(lines: List<Line>, area: IntSize): Bitmap {
    val scale = minOf(1f, 1080f / area.width)
    val bmp = Bitmap.createBitmap((area.width * scale).toInt().coerceAtLeast(1), (area.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    canvas.drawColor(JournalColors.Paper.toArgb())
    lines.forEach { l ->
        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = l.color.toArgb(); style = android.graphics.Paint.Style.STROKE; strokeWidth = l.width * scale
            strokeCap = android.graphics.Paint.Cap.ROUND; strokeJoin = android.graphics.Paint.Join.ROUND
        }
        val path = android.graphics.Path()
        l.points.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x * scale, o.y * scale) else path.lineTo(o.x * scale, o.y * scale) }
        canvas.drawPath(path, paint)
    }
    return bmp
}

// ---------------------------------------------------------------- wiring for a page's host

/** Everything a page's host needs to add to the page: pickers, camera, recorder, doodle pad, viewer. */
internal class PageMediaActions(
    private val noteId: String,
    private val journal: JournalViewModel,
    private val context: android.content.Context,
    private val player: JournalClipPlayer,
    private val recorder: JournalVoiceRecorder,
    private val launch: (AddKind) -> Unit
) {
    var sheet by mutableStateOf(false)
    var viewing by mutableStateOf<PageMedia?>(null)
    var doodling by mutableStateOf(false)
    var rec by mutableStateOf(VoiceRecUi())
    var recFile: File? = null
    var voiceState: ClipState = ClipState()

    fun openSheet() { sheet = true }
    fun open(m: PageMedia) { viewing = m }
    fun playVoice(m: PageMedia) = player.toggle(m)

    fun pick(k: AddKind) {
        when (k) {
            AddKind.DOODLE -> { sheet = false; doodling = true }
            AddKind.VOICE -> launch(k)
            else -> { sheet = false; launch(k) }
        }
    }

    fun startVoice() {
        val (file, _) = journal.captureTarget(noteId, "m4a")
        recFile = file
        if (recorder.start(file)) rec = VoiceRecUi(recording = true) else { file.delete(); rec = VoiceRecUi(denied = true) }
    }

    fun stopVoice(keep: Boolean) {
        val file = recFile
        recFile = null
        if (!rec.recording) { rec = VoiceRecUi(); return }
        val length = if (keep) recorder.stop() else { recorder.cancel(); null }
        rec = VoiceRecUi()
        if (file == null) return
        if (length != null) journal.adopt(noteId, file, "audio/mp4", PageMedia.VOICE) else file.delete()
        sheet = false
    }

    @Composable
    fun Overlays(entry: JournalEntry, blooms: List<JournalBloom> = emptyList()) {
        LaunchedEffect(rec.recording) {
            val started = System.currentTimeMillis()
            while (rec.recording) {
                rec = rec.copy(elapsedMs = System.currentTimeMillis() - started)
                if (rec.elapsedMs >= JournalVoiceRecorder.MAX_VOICE_MS) { stopVoice(true); break }
                delay(250)
            }
        }
        if (sheet) JournalAddSheet(
            entry = entry, voice = rec, onPick = ::pick, onStopVoice = ::stopVoice,
            onStickers = { journal.setStickers(noteId, it) },
            onStamp = { p, w, t -> journal.setStamp(noteId, p, w, t) },
            onSong = { journal.setSong(noteId, it) },
            onDismiss = { sheet = false },
            blooms = blooms,
            onBloom = { journal.setBloom(noteId, it) }
        )
        viewing?.let { m -> MediaViewer(m, onClose = { viewing = null }) { journal.removeMedia(noteId, m.id); viewing = null } }
        if (doodling) DoodlePad(onKeep = { journal.addDoodle(noteId, it); doodling = false }, onCancel = { doodling = false })
        val notice by journal.notice.collectAsState()
        notice?.let { n ->
            LaunchedEffect(n) { android.widget.Toast.makeText(context, n, android.widget.Toast.LENGTH_LONG).show(); journal.clearNotice() }
        }
    }
}

/** A camera video limited to a minute, so it fits on a page. */
private class CaptureShortVideo : androidx.activity.result.contract.ActivityResultContracts.CaptureVideo() {
    override fun createIntent(context: android.content.Context, input: android.net.Uri): android.content.Intent =
        super.createIntent(context, input).putExtra(android.provider.MediaStore.EXTRA_DURATION_LIMIT, 60)
}

@Composable
internal fun rememberPageMediaActions(noteId: String, journal: JournalViewModel): PageMediaActions {
    val context = androidx.compose.ui.platform.LocalContext.current
    val player = rememberClipPlayer()
    val recorder = remember { JournalVoiceRecorder(context) }
    var pending by remember { mutableStateOf<Pair<File, String>?>(null) }
    var actions: PageMediaActions? = null
    val photos = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) journal.addMedia(noteId, uris)
    }
    val ticket = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) journal.addMedia(noteId, listOf(uri), PageMedia.TICKET)
    }
    val camera = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.TakePicture()) { ok ->
        pending?.let { (f, mime) -> if (ok) journal.adopt(noteId, f, mime) else f.delete() }
        pending = null
    }
    val video = androidx.activity.compose.rememberLauncherForActivityResult(CaptureShortVideo()) { ok ->
        pending?.let { (f, mime) -> if (ok) journal.adopt(noteId, f, mime) else f.delete() }
        pending = null
    }
    val mic = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        actions?.let { if (granted) it.startVoice() else it.rec = VoiceRecUi(denied = true) }
    }
    val made = remember(noteId) {
        PageMediaActions(noteId, journal, context, player, recorder) { k ->
            val visual = androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            when (k) {
                AddKind.PHOTOS -> photos.launch(visual)
                AddKind.TICKET -> ticket.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                AddKind.CAMERA -> runCatching {
                    val (f, uri) = journal.captureTarget(noteId, "jpg"); pending = f to "image/jpeg"; camera.launch(uri)
                }
                AddKind.VIDEO -> runCatching {
                    val (f, uri) = journal.captureTarget(noteId, "mp4"); pending = f to "video/mp4"; video.launch(uri)
                }
                AddKind.VOICE -> {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) actions?.startVoice() else mic.launch(android.Manifest.permission.RECORD_AUDIO)
                }
                else -> Unit
            }
        }
    }
    actions = made
    val clip by player.state.collectAsState()
    made.voiceState = clip
    DisposableEffect(made) { onDispose { recorder.cancel(); made.recFile?.takeIf { made.rec.recording }?.delete() } }
    return made
}
