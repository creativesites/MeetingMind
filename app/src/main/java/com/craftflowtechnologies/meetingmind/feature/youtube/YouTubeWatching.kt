package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLive
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoments
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreviews
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The four steps the watching screen shows, and how far the work is through them. */
internal val WATCH_STAGES = listOf("Opening", "Listening", "Moments", "Writing")

internal fun watchStage(progressPercent: Int, live: YouTubeLive): Int = when {
    progressPercent >= 85 -> 3
    live.moments.isNotEmpty() -> 2
    live.lineCount > 0 -> 1
    else -> 0
}

/** The companion watches the video while its words and moments come in. */
@Composable
internal fun YouTubeWatching(
    videoId: String?,
    title: String,
    live: YouTubeLive,
    progressPercent: Int,
    stepTitle: String,
    onMinimise: () -> Unit,
    onStop: () -> Unit
) {
    val stage = watchStage(progressPercent, live)
    val last = live.lines.lastOrNull()
    var peek by remember { mutableStateOf<String?>(null) }
    YouTubeStage(
        eyebrow = live.channel ?: "Watching for you",
        title = live.title ?: title,
        modifier = Modifier.testTag("youtube_watching"),
        navigationIcon = Icons.Rounded.KeyboardArrowDown,
        navigationLabel = "Carry on without me",
        onNavigate = onMinimise,
        scene = {
            Column(Modifier.padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.weight(1f, fill = false), contentAlignment = Alignment.Center) {
                    VideoScreen3D(videoId?.let { YouTubePreviews.thumbnailUrl(it) }, live.title, progress = progressPercent / 100f)
                    MomentStars(live.moments.size, Modifier.matchParentSize())
                    // Words lift off the video as they are heard.
                    if (!MM.motion.reduced && last != null) RisingWords(last.startMs, last.text)
                }
                if (live.moments.isNotEmpty()) Row(Modifier.testTag("watching_buds"), horizontalArrangement = Arrangement.Center) {
                    live.moments.takeLast(6).forEach { m ->
                        val open = peek == m.title
                        Plant(
                            PlantLook(leaves = 3, bud = !open, bloom = open),
                            animate = !MM.motion.reduced,
                            modifier = Modifier.size(width = 48.dp, height = 60.dp)
                                .clickable(onClickLabel = "Peek at this moment") { peek = m.title }
                                .semantics { contentDescription = "Moment: ${m.title}" }
                        )
                    }
                }
                Spacer(Modifier.height(MM.space.s))
                StageCompanion(
                    say = peek ?: when (stage) {
                        0 -> "Settling in. Opening the video…"
                        1 -> "I'm listening. Here's what I'm hearing."
                        2 -> "Ooh, that's worth keeping."
                        else -> "Now I'm writing it up for you."
                    },
                    state = if (stage == 3) CompanionState.THINKING else CompanionState.LISTENING,
                    size = 88.dp
                )
            }
        },
        panel = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                WATCH_STAGES.forEachIndexed { i, name ->
                    Column(Modifier.weight(1f)) {
                        LinearProgressIndicator(
                            progress = { if (i < stage) 1f else if (i == stage) 0.5f else 0f },
                            color = MM.colors.accent,
                            trackColor = MM.colors.line,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(name, style = MM.type.caption, color = if (i == stage) MM.colors.ink else MM.colors.inkMuted)
                    }
                }
            }
            Spacer(Modifier.height(MM.space.s))
            Column(Modifier.fillMaxWidth().heightIn(min = 72.dp).testTag("youtube_ticker")) {
                if (live.lines.isEmpty()) {
                    Text(stepTitle, style = MM.type.secondary, color = MM.colors.inkSecondary)
                } else live.lines.takeLast(3).forEach { line ->
                    Row {
                        Text(YouTubeMoments.stamp(line.startMs), style = MM.type.caption, color = MM.colors.accent, modifier = Modifier.padding(end = 8.dp, top = 2.dp))
                        Text(line.text, style = MM.type.secondary, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Spacer(Modifier.height(MM.space.s))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Counter(live.lineCount, "lines heard", Modifier.weight(1f))
                Counter(live.moments.size, "moments", Modifier.weight(1f))
                Counter(live.toTry.size, "to try", Modifier.weight(1f))
            }
            if (live.part > 1) Text("A long one: reading part ${live.part}.", style = MM.type.caption, color = MM.colors.inkMuted)
            Text("You can leave. I'll keep watching and let you know.", style = MM.type.caption, color = MM.colors.inkMuted)
            TextButton(onClick = onStop, modifier = Modifier.testTag("youtube_stop")) {
                Text("Stop", style = MM.type.secondary, color = MM.colors.inkSecondary)
            }
        }
    )
}

@Composable
private fun Counter(value: Int, label: String, modifier: Modifier) {
    Surface(shape = MM.radius.card, color = MM.colors.surfaceRaised, border = BorderStroke(1.dp, MM.colors.line), modifier = modifier) {
        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value.toString(), style = MM.type.title, color = MM.colors.ink)
            Text(label, style = MM.type.caption, color = MM.colors.inkMuted)
        }
    }
}

/** One gold star per moment found, in orbit around the video: in front, then behind. */
@Composable
private fun MomentStars(count: Int, modifier: Modifier) {
    val time by rememberSeconds()
    Canvas(modifier) {
        val shown = count.coerceAtMost(12)
        repeat(shown) { i ->
            val a = time * 0.5f + i * (2f * PI.toFloat() / shown)
            val depth = sin(a)
            drawCircle(
                GardenColors.Gold,
                radius = (5f + 2.5f * depth).dp.toPx(),
                center = Offset(center.x + cos(a) * size.width * 0.54f, center.y + depth * size.height * 0.56f),
                alpha = 0.65f + 0.35f * (depth + 1f) / 2f
            )
        }
    }
}

@Composable
private fun RisingWords(at: Long, text: String) {
    val words = remember(at) { text.split(' ').filter { it.length > 3 }.take(3) }
    val rise = remember(at) { Animatable(0f) }
    LaunchedEffect(at) { rise.animateTo(1f, tween(2200)) }
    words.forEachIndexed { i, word ->
        key(at, i) {
            Surface(
                shape = CircleShape,
                color = MM.colors.surface,
                modifier = Modifier.graphicsLayer {
                    translationX = (i - (words.size - 1) / 2f) * 96.dp.toPx()
                    translationY = -(20f + rise.value * (70f + i * 16f)).dp.toPx()
                    alpha = (sin(rise.value * PI.toFloat())).coerceIn(0f, 1f)
                }
            ) { Text(word.trim(',', '.', '?', '!'), style = MM.type.caption, color = MM.colors.ink, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) }
        }
    }
}

/** The video could not be read: what happened, and what can be done. */
@Composable
internal fun YouTubeFailed(
    videoId: String?,
    title: String,
    message: String,
    needsSetup: Boolean,
    onRetry: () -> Unit,
    onSetUp: () -> Unit,
    onKeep: () -> Unit
) {
    YouTubeStage(
        eyebrow = title,
        title = "I can't open this video",
        modifier = Modifier.testTag("youtube_failed"),
        scene = {
            Column(Modifier.padding(horizontal = 36.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                VideoScreen3D(videoId?.let { YouTubePreviews.thumbnailUrl(it) }, title, Modifier.weight(1f, fill = false))
                Spacer(Modifier.height(MM.space.m))
                StageCompanion("Something stopped me. Here's what I know.", CompanionState.WORRIED, size = 88.dp)
            }
        },
        panel = {
            Text(message, style = MM.type.body, color = MM.colors.ink)
            Text("Private, members-only and age-limited videos can't be read.", style = MM.type.caption, color = MM.colors.inkMuted)
            Spacer(Modifier.height(MM.space.m))
            if (needsSetup) StageButton("Set up Google's AI", onSetUp) else StageButton("Try again", onRetry)
            TextButton(onClick = onKeep, modifier = Modifier.fillMaxWidth().testTag("youtube_keep_later")) {
                Text("Keep the link for later", style = MM.type.secondary, color = MM.colors.inkSecondary)
            }
        }
    )
}
