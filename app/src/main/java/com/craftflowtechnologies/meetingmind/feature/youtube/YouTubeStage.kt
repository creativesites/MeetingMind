package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.craftflowtechnologies.meetingmind.core.companion.CompanionRoster
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.Companion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenTime
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Seconds that tick while [running], for the gentle motion on these screens. Still (0) otherwise. */
@Composable
internal fun rememberSeconds(running: Boolean = !MM.motion.reduced): androidx.compose.runtime.State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var start = 0L
        while (true) withFrameNanos { now ->
            if (start == 0L) start = now
            time.floatValue = (now - start) / 1_000_000_000f
        }
    }
    return time
}

@Composable
internal fun stagePalette(): GardenPalette {
    val phase = remember { GardenTime.phase(LocalTime.now()) }
    return GardenColors.palette(phase, MM.colors.isDark)
}

/**
 * The stage every step of the video flow stands on: the garden's living sky behind, a title on
 * it, the scene in the middle and a rounded panel of controls below.
 */
@Composable
internal fun YouTubeStage(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: ImageVector? = null,
    navigationLabel: String = "Back",
    onNavigate: () -> Unit = {},
    panel: @Composable ColumnScope.() -> Unit,
    scene: @Composable BoxScope.() -> Unit
) {
    val palette = stagePalette()
    val reduced = MM.motion.reduced
    val phase = remember { GardenTime.phase(LocalTime.now()) }
    Box(modifier.fillMaxSize().background(palette.skyTop)) {
        GardenScene(
            palette = palette,
            fireflies = 8,
            animate = !reduced,
            life = GardenColors.life(phase, MM.colors.isDark),
            modifier = Modifier.fillMaxSize()
        )
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 12.dp, top = 12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(Modifier.weight(1f)) {
                    Text(eyebrow, style = MM.type.secondary, color = palette.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        title,
                        style = MM.type.display,
                        color = palette.ink,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                if (navigationIcon != null) {
                    Surface(shape = CircleShape, color = palette.glass, border = BorderStroke(1.dp, palette.glassLine)) {
                        IconButton(onClick = onNavigate, modifier = Modifier.size(48.dp)) {
                            Icon(navigationIcon, contentDescription = navigationLabel, tint = palette.ink)
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center, content = scene)
            Surface(
                color = MM.colors.surface,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 18.dp), content = panel)
            }
        }
    }
}

/**
 * The video as an object you can hold: its picture on a card that floats, and tilts in three
 * dimensions under a finger. With no picture (offline, or not found) it draws a painted screen.
 */
@Composable
internal fun VideoScreen3D(
    thumbnailUrl: String?,
    title: String?,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    /** Off where the card sits in a scrolling page, so a drag scrolls the page. */
    tiltable: Boolean = true
) {
    val reduced = MM.motion.reduced
    val time by rememberSeconds(!reduced)
    val scope = rememberCoroutineScope()
    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    val c = MM.colors
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .pointerInput(reduced, tiltable) {
                if (reduced || !tiltable) return@pointerInput
                fun release() = scope.launchBoth(tiltX, tiltY)
                detectDragGestures(onDragEnd = { release() }, onDragCancel = { release() }) { change, drag ->
                    change.consume()
                    scope.snapBy(tiltY, drag.x / 8f, 16f)
                    scope.snapBy(tiltX, -drag.y / 8f, 12f)
                }
            }
            .graphicsLayer {
                val wave = if (reduced) 0f else sin(time * 0.9f * PI.toFloat() / 2f)
                rotationY = tiltY.value + wave * 4f
                rotationX = tiltX.value - wave * 1.5f
                translationY = wave * 5.dp.toPx()
                cameraDistance = 10f * density
            }
            .shadow(18.dp, shape)
            .clip(shape)
            .background(Brush.linearGradient(listOf(c.accent, c.speaker2)))
            .semantics { contentDescription = title?.let { "Video: $it" } ?: "The video" }
    ) {
        // Painted first, so a picture that is slow or missing still leaves a scene.
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(GardenColors.Gold, radius = size.height * 0.14f, center = Offset(size.width * 0.76f, size.height * 0.3f))
            drawCircle(GardenColors.Mound, radius = size.width * 0.5f, center = Offset(size.width * 0.2f, size.height * 1.3f))
            drawCircle(GardenColors.Mound, radius = size.width * 0.45f, center = Offset(size.width * 0.85f, size.height * 1.35f))
        }
        if (thumbnailUrl != null) {
            AsyncImage(model = thumbnailUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        Box(
            Modifier.align(Alignment.Center).size(52.dp).clip(CircleShape).background(c.surface.copy(alpha = 0.92f)),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = c.accent, modifier = Modifier.size(32.dp)) }
        // A band of light that crosses the glass now and then.
        if (!reduced) Canvas(Modifier.fillMaxSize()) {
            val k = (time % 5f) / 2f
            if (k < 1f) {
                val x = -size.width * 0.5f + size.width * 2f * k
                drawRect(
                    Brush.linearGradient(
                        listOf(c.surface.copy(alpha = 0f), c.surface.copy(alpha = 0.26f), c.surface.copy(alpha = 0f)),
                        start = Offset(x - size.width * 0.18f, 0f), end = Offset(x + size.width * 0.18f, size.height)
                    )
                )
            }
        }
        if (progress != null) {
            Canvas(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp).size(width = 0.dp, height = 5.dp)) {
                val y = size.height / 2f
                drawLine(c.surface.copy(alpha = 0.4f), Offset(0f, y), Offset(size.width, y), size.height, androidx.compose.ui.graphics.StrokeCap.Round)
                drawLine(c.surface, Offset(0f, y), Offset(size.width * progress.coerceIn(0f, 1f), y), size.height, androidx.compose.ui.graphics.StrokeCap.Round)
            }
        }
    }
}

private fun CoroutineScope.snapBy(a: Animatable<Float, AnimationVector1D>, delta: Float, limit: Float) {
    launch { a.snapTo((a.value + delta).coerceIn(-limit, limit)) }
}

private fun CoroutineScope.launchBoth(x: Animatable<Float, AnimationVector1D>, y: Animatable<Float, AnimationVector1D>) {
    val bouncy = spring<Float>(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow)
    launch { x.animateTo(0f, bouncy) }
    launch { y.animateTo(0f, bouncy) }
}

/**
 * The companion with something to say. Tapping it gets a hop and a new line. With no companion
 * chosen, only the line shows.
 */
@Composable
internal fun StageCompanion(
    say: String?,
    state: CompanionState,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp,
    quips: List<String> = listOf("Hehe, that tickles.", "I listen so you can think.", "Ask me anything about it.")
) {
    val settings by rememberCompanionSettings()
    val form = CompanionRoster.resolve(settings.form)
    val reduced = MM.motion.reduced
    val scope = rememberCoroutineScope()
    val hop = remember { Animatable(0f) }
    var quip by remember(say) { mutableStateOf<String?>(null) }
    var taps by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        val line = quip ?: say
        if (!line.isNullOrBlank()) {
            Surface(
                color = MM.colors.surface,
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp),
                shadowElevation = 6.dp,
                modifier = Modifier.widthIn(max = 220.dp).semantics { liveRegion = LiveRegionMode.Polite }
            ) { Text(line, style = MM.type.secondary, color = MM.colors.ink, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) }
            Spacer(Modifier.size(6.dp))
        }
        if (form != null) {
            Box(
                Modifier
                    .graphicsLayer { translationY = -hop.value * 18.dp.toPx() }
                    .clip(CircleShape)
                    .clickable(onClickLabel = "Play") {
                        quip = quips[taps++ % quips.size]
                        if (!reduced) scope.hopOnce(hop)
                    }
            ) { Companion(form, state, size, contentDescription = null) }
        }
    }
}

private fun CoroutineScope.hopOnce(hop: Animatable<Float, AnimationVector1D>) {
    launch {
        hop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium))
        hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
    }
}

/** A burst of garden confetti, once each time [key] changes (and never with reduced motion). */
@Composable
internal fun Confetti(key: Any?, modifier: Modifier = Modifier) {
    if (MM.motion.reduced || key == null || key == 0) return
    val colours = GardenColors.SkyTints
    val bits = remember(key) {
        val r = Random(key.hashCode())
        List(80) { floatArrayOf(r.nextFloat(), -r.nextFloat() * 0.3f, r.nextFloat() - 0.5f, 0.25f + r.nextFloat() * 0.5f, r.nextFloat() * 6f) }
    }
    val life = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { life.animateTo(1f, androidx.compose.animation.core.tween(2400, easing = androidx.compose.animation.core.LinearEasing)) }
    Canvas(modifier.fillMaxSize()) {
        val t = life.value * 2.4f
        if (life.value >= 1f) return@Canvas
        bits.forEachIndexed { i, b ->
            val x = (b[0] + b[2] * 0.12f * t) * size.width
            val y = (b[1] + b[3] * t * 0.55f) * size.height
            drawRect(
                colours[i % colours.size],
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(7.dp.toPx(), (3f + 8f * kotlin.math.abs(sin(t * 9f + b[4]))).dp.toPx()),
                alpha = (1f - life.value * life.value)
            )
        }
    }
}

/** The flow's one primary action: tall, round, unmistakable. */
@Composable
internal fun StageButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    gold: Boolean = false
) {
    val c = MM.colors
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (gold) GardenColors.Gold else c.accent,
            contentColor = if (gold) GardenColors.OnGold else c.onAccent
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 52.dp)
    ) { Text(text, style = MM.type.bodyStrong) }
}
