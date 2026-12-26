package com.craftflowtechnologies.meetingmind.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.craftflowtechnologies.meetingmind.feature.youtube.stagePalette
import com.craftflowtechnologies.meetingmind.feature.youtube.VideoScreen3D
import com.craftflowtechnologies.meetingmind.feature.youtube.LocalStudyVideo
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.importing.YouTubeClipboard
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreviews
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreview
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import android.content.Context
import android.content.ClipboardManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * "Notes from a YouTube video": the one card for it everywhere (the Create sheet, Today and every
 * home), second only to Record. A video frame with a play mark and a
 * scrubber, a benefit line and a "New" badge, on a soft accent-to-violet wash that follows the
 * theme (light, dark, any accent). One light sweep crosses it as the sheet opens; none with
 * reduced motion. No YouTube logo or red: the glyph is a generic play mark.
 *
 * It fills the width. Callers pass their own testTag and padding in [modifier]; [title] and [benefit]
 * change only the words (Faith: "Sermon from a YouTube video", Learn: "Lecture from a YouTube video").
 */
@Composable
fun YouTubeNotesCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Notes from a YouTube video",
    benefit: String = "Paste a link, get study notes with timestamps"
) {
    // A video on the clipboard takes the card over: the person sees which one it is before tapping.
    val copied = rememberCopiedVideo()
    if (copied != null) {
        CopiedVideoCard(copied, onClick, modifier)
        return
    }
    val c = MM.colors
    val motion = MM.motion
    val start = c.accent
    val end = c.speaker2
    val washAlpha = if (c.isDark) 0.20f else 0.11f
    val wash = Brush.linearGradient(listOf(start.copy(alpha = washAlpha), end.copy(alpha = washAlpha * 0.8f)))
    val edge = Brush.linearGradient(listOf(start.copy(alpha = 0.45f), end.copy(alpha = 0.30f)))
    val frame = Brush.linearGradient(listOf(start, end))
    val shape = MM.radius.card

    // Entrance: rises in just after Record; snaps into place with reduced motion.
    val enter = remember { Animatable(if (motion.reduced) 1f else 0f) }
    // One sweep of light across the card, then still.
    val sweep = remember { Animatable(if (motion.reduced) 1f else 0f) }
    // The little screen swings round to face the reader once, then rests. One-off, so nothing keeps ticking.
    val swing = remember { Animatable(if (motion.reduced) 0f else 1f) }
    LaunchedEffect(motion.reduced) {
        if (motion.reduced) return@LaunchedEffect
        enter.animateTo(1f, motion.enter())
        launch { swing.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) }
        sweep.animateTo(1f, tween(durationMillis = (SweepMs * motion.durationScale).toInt().coerceAtLeast(1), easing = LinearEasing))
    }
    // A light sheen in both themes: the page colour on light, the text colour (light) on dark.
    val shine = if (c.isDark) c.ink else c.surface

    Surface(
        onClick = onClick,
        shape = shape,
        color = c.surface,
        border = BorderStroke(1.dp, edge),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 10.dp.toPx()
            }
    ) {
        Row(
            Modifier
                .background(wash)
                .drawWithContent {
                    drawContent()
                    val p = sweep.value
                    if (p in 0.001f..0.999f) {
                        val band = size.width * 0.35f
                        val x = -band + (size.width + band * 2) * p
                        drawRect(
                            Brush.linearGradient(
                                listOf(shine.copy(alpha = 0f), shine.copy(alpha = if (c.isDark) 0.16f else 0.45f), shine.copy(alpha = 0f)),
                                start = Offset(x - band, 0f),
                                end = Offset(x + band, size.height)
                            )
                        )
                    }
                }
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // The video frame: a gradient screen, a bold play mark and a scrubber part-way along, with the
            // "New" sticker on its corner (beside the title it cut the title short).
            Box {
            Box(
                Modifier
                    .padding(top = 6.dp, start = 6.dp)
                    .size(width = 66.dp, height = 46.dp)
                    .graphicsLayer {
                        rotationY = swing.value * -42f
                        cameraDistance = 8f * density
                    }
                    .clip(MM.radius.small)
                    .background(frame)
            ) {
                // The same sun and hills as the video flow, so the card and the screen it opens belong together.
                Canvas(Modifier.matchParentSize()) {
                    drawCircle(GardenColors.Gold, radius = size.height * 0.13f, center = Offset(size.width * 0.78f, size.height * 0.27f))
                    drawCircle(GardenColors.Mound, radius = size.width * 0.5f, center = Offset(size.width * 0.2f, size.height * 1.3f))
                    drawCircle(GardenColors.Mound, radius = size.width * 0.45f, center = Offset(size.width * 0.85f, size.height * 1.35f))
                }
                Box(
                    Modifier.align(Alignment.Center).size(26.dp).clip(CircleShape).background(c.onAccent.copy(alpha = 0.22f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(20.dp))
                }
                Box(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 6.dp, vertical = 5.dp)
                        .height(3.dp).clip(CircleShape).background(c.onAccent.copy(alpha = 0.30f))
                ) {
                    Box(Modifier.fillMaxWidth(0.42f).fillMaxHeight().clip(CircleShape).background(c.onAccent.copy(alpha = 0.92f)))
                }
            }
            Box(
                Modifier.align(Alignment.TopStart).clip(MM.radius.pill).background(c.surface).padding(1.5.dp)
                    .clip(MM.radius.pill).background(frame).padding(horizontal = 6.dp)
            ) {
                Text("New", style = MM.type.caption, fontWeight = FontWeight.SemiBold, color = c.onAccent)
            }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                // The whole title always shows; at large text sizes it wraps to a second line.
                Text(title, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                Text(benefit, style = MM.type.secondary, color = c.inkSecondary)
            }
            Spacer(Modifier.width(10.dp))
            Box(Modifier.size(32.dp).clip(CircleShape).background(c.accentWash), contentAlignment = Alignment.Center) {
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private const val SweepMs = 1100

/** A video link found on the clipboard, what YouTube calls it, and whether it was already watched. */
internal class CopiedVideo(
    val videoId: String,
    val preview: YouTubePreview?,
    /** The recording made from it, when its notes already exist. */
    val meetingId: String?,
    val hide: () -> Unit,
    val stopOffering: () -> Unit
)

/**
 * The clipboard is read only when this window has focus, only when Android already calls its
 * contents a link, and once per thing copied, so Android's "pasted" notice does not repeat.
 */
@Composable
private fun rememberCopiedVideo(): CopiedVideo? {
    val context = LocalContext.current
    val focused = LocalWindowInfo.current.isWindowFocused
    var link by remember { mutableStateOf<String?>(null) }
    var hidden by remember { mutableStateOf<String?>(null) }
    var off by remember { mutableStateOf(!YouTubeClipboard.enabled(context)) }
    LaunchedEffect(focused) { if (focused && !off) link = CopiedLink.read(context) }
    val video = remember(link) { YouTubeUrlParser.parse(link) }
    val preview by produceState<YouTubePreview?>(null, video?.videoId) {
        value = null
        if (video != null) value = YouTubePreviews.fetch(video)
    }
    val meetingId by produceState<String?>(null, video?.videoId, focused) {
        value = video?.let { v ->
            runCatching { MeetMindDatabase.getInstance(context).meetingDao().getFinishedByAudioPath(v.canonicalWatchUrl)?.id }.getOrNull()
        }
    }
    val id = video?.videoId
    if (off || id == null || id == hidden || id == YouTubeClipboard.lastOffered(context)) return null
    return CopiedVideo(
        videoId = id,
        preview = preview,
        meetingId = meetingId,
        hide = { YouTubeClipboard.markOffered(context, id); hidden = id },
        stopOffering = { YouTubeClipboard.setEnabled(context, false); off = true }
    )
}

/** Remembers what was last read, by when it was copied. */
private object CopiedLink {
    private var stamp = -1L
    private var last: String? = null

    fun read(context: Context): String? {
        val copiedAt = runCatching {
            context.getSystemService(ClipboardManager::class.java)?.primaryClipDescription?.timestamp
        }.getOrNull() ?: return null
        if (copiedAt == stamp && copiedAt != 0L) return last
        val link = YouTubeClipboard.youTubeLink(context)
        // Android classifies a new clip a moment after it lands; a miss is looked at again next time.
        if (link != null) { stamp = copiedAt; last = link }
        return link
    }
}

/** The copied video, standing in its own patch of the garden. */
@Composable
internal fun CopiedVideoCard(copied: CopiedVideo, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    val palette = stagePalette()
    val study = LocalStudyVideo.current
    val watched = copied.meetingId?.takeIf { study != null }
    val open = { if (watched != null) study?.invoke(watched) ?: Unit else onClick() }
    Surface(
        shape = MM.radius.card,
        color = c.surface,
        border = BorderStroke(1.dp, c.line),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(Modifier.testTag("youtube_copied_card")) {
            Box(Modifier.fillMaxWidth().height(236.dp).clipToBounds()) {
                GardenScene(palette, fireflies = 5, animate = !MM.motion.reduced, modifier = Modifier.matchParentSize())
                Text(
                    if (watched != null) "You've watched this one" else "You copied a video",
                    style = MM.type.bodyStrong, color = palette.ink,
                    modifier = Modifier.align(Alignment.TopStart).padding(start = 16.dp, top = 12.dp)
                )
                VideoScreen3D(
                    YouTubePreviews.thumbnailUrl(copied.videoId),
                    copied.preview?.title,
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 36.dp, vertical = 16.dp)
                        .widthIn(max = 320.dp)
                        .clickable(onClickLabel = "Make notes", onClick = open),
                    tiltable = false
                )
            }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text(copied.preview?.title ?: "A YouTube video", style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                copied.preview?.channel?.let { Text(it, style = MM.type.caption, color = c.inkSecondary, maxLines = 1) }
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = open,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = GardenColors.Gold, contentColor = GardenColors.OnGold),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("youtube_copied_go")
                ) { Text(if (watched != null) "Open my notes" else "Watch it for me", style = MM.type.bodyStrong) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = copied.stopOffering) { Text("Stop showing copied links", style = MM.type.caption, color = c.inkMuted) }
                    TextButton(onClick = copied.hide, modifier = Modifier.testTag("youtube_copied_hide")) {
                        Text("Not this one", style = MM.type.caption, color = c.inkSecondary)
                    }
                }
            }
        }
    }
}
