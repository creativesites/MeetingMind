package com.craftflowtechnologies.meetingmind.feature.today.horizon

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.today.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.HorizonColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------------------------
// The Horizon capture orb, its fan of four actions, and the compact header that replaces the sky
// once it has scrolled away. Stateless except for the orb's own gesture and animation state.
// ---------------------------------------------------------------------------------------------

private val OrbSize = 68.dp
private val FanSize = 52.dp
private const val FanRadius = 104.0
private const val RecordBeatMs = 420L
private val HeaderHeight = 60.dp

/** The sound sprout's three bars, 5 dp wide, bottom-anchored. */
private val SproutHeights = listOf(16.dp, 24.dp, 14.dp)

private fun reducedMotion(context: Context): Boolean =
    runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
        .getOrDefault(false)

/** One action in the fan. [angleDeg] is measured from the orb centre: 90 is straight up, 180 is straight left. */
private class FanSpec(
    val label: String,
    val color: Color,
    val icon: ImageVector,
    val angleDeg: Double,
    /** The label sits above the circle (the top item) instead of to its left. */
    val labelAbove: Boolean,
    val onPicked: () -> Unit
)

/** Full-screen overlay layer: place it as the last child of the screen's root Box (fillMaxSize). It draws the scrim and the fan only while open, and the orb at the bottom end, [bottomPadding] above the bottom edge. */
@Composable
fun HorizonCaptureLayer(capture: HorizonCapture, bottomPadding: Dp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val reduced = remember(context) { reducedMotion(context) }
    val accent = MM.colors.accent
    val surface = MM.colors.surface
    val ink = MM.colors.ink
    val scrim = MM.colors.scrim
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val currentCapture by rememberUpdatedState(capture)

    var open by remember { mutableStateOf(false) }
    var recording by remember { mutableStateOf(false) }
    val press = remember { Animatable(1f) }
    val recordScale by animateFloatAsState(
        targetValue = if (recording) 1.12f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "orbRecordScale"
    )
    val recordFraction by animateFloatAsState(
        targetValue = if (recording) 1f else 0f,
        animationSpec = tween(durationMillis = 260),
        label = "orbRecordColour"
    )

    BackHandler(enabled = open) { open = false }

    // Fan geometry: the orb centre sits 54 dp from the end edge (20 dp padding + half the orb) and
    // (bottomPadding + 34 dp) from the bottom. Each item's circle is placed relative to that centre.
    val fan = listOf(
        FanSpec("Record", HorizonColors.Recording, Icons.Filled.Mic, 90.0, labelAbove = true) { currentCapture.onRecord() },
        FanSpec("Note", accent, Icons.Filled.EditNote, 120.0, labelAbove = false) { currentCapture.onNote() },
        FanSpec("Import", HorizonColors.Learning, Icons.Filled.FileDownload, 150.0, labelAbove = false) { currentCapture.onImport() },
        FanSpec("Video", HorizonColors.Faith, Icons.Filled.SmartDisplay, 180.0, labelAbove = false) { currentCapture.onVideo() }
    )

    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = open,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(durationMillis = 160)),
            exit = fadeOut(tween(durationMillis = 160))
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(scrim)
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open = false }
                        .semantics { contentDescription = "Close capture options" }
                )
                fan.forEachIndexed { index, spec ->
                    val (dx, dy) = fanOffset(spec.angleDeg)
                    FanAction(
                        spec = spec,
                        dx = dx,
                        dy = dy,
                        index = index,
                        reduced = reduced,
                        surface = surface,
                        ink = ink,
                        bottomPadding = bottomPadding,
                        onPicked = {
                            open = false
                            spec.onPicked()
                        }
                    )
                }
            }
        }

        // The orb: 68 dp, bottom end.
        val orbInk = lerp(accent, Color.Black, 0.25f)
        val orbLight = lerp(accent, HorizonColors.Light, 0.55f)
        val t = recordFraction
        val hi = lerp(orbLight, HorizonColors.RecordingLight, t)
        val mid = lerp(accent, HorizonColors.Recording, t)
        val deep = lerp(orbInk, lerp(HorizonColors.Recording, Color.Black, 0.3f), t)

        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = bottomPadding)
                .size(OrbSize),
            contentAlignment = Alignment.Center
        ) {
            if (!reduced) PulseRing(color = lerp(accent, HorizonColors.Recording, t))

            Box(
                Modifier
                    .size(OrbSize)
                    .testTag("horizon_orb")
                    .semantics {
                        contentDescription = "Capture"
                        onClick(label = "Open capture options", action = {
                            open = !open
                            true
                        })
                        customActions = listOf(
                            CustomAccessibilityAction("Record now") {
                                open = false
                                currentCapture.onRecord()
                                true
                            }
                        )
                    }
                    .graphicsLayer {
                        val s = press.value * recordScale
                        scaleX = s
                        scaleY = s
                    }
                    .shadow(16.dp, CircleShape, spotColor = mid)
                    .clip(CircleShape)
                    .drawBehind {
                        val w = size.width
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(0f to hi, 0.6f to mid, 1f to deep),
                                center = Offset(w * 0.35f, w * 0.30f),
                                radius = w * 0.85f
                            )
                        )
                        // The inner highlight: a soft sheen at the upper left.
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(0f to HorizonColors.Light.copy(alpha = 0.35f), 1f to Color.Transparent),
                                center = Offset(w * 0.38f, w * 0.20f),
                                radius = w * 0.35f
                            )
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                scope.launch {
                                    press.animateTo(0.94f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                                }
                                try {
                                    tryAwaitRelease()
                                } finally {
                                    scope.launch {
                                        press.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
                                    }
                                }
                            },
                            onTap = {
                                if (!recording) open = !open
                            },
                            onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                scope.launch {
                                    open = false
                                    recording = true
                                    delay(RecordBeatMs)
                                    currentCapture.onRecord()
                                    recording = false
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (reduced) {
                    CaptureSprout { 1f }
                } else {
                    key(recording) { BreathingSprout(fast = recording) }
                }
            }
        }
    }
}

/** The fan item's place, as an offset from the orb centre (dx to the right, dy down, in dp). */
private fun fanOffset(angleDeg: Double): Pair<Float, Float> {
    val r = Math.toRadians(angleDeg)
    return (FanRadius * cos(r)).toFloat() to (-FanRadius * sin(r)).toFloat()
}

@Composable
private fun BoxScope.FanAction(
    spec: FanSpec,
    dx: Float,
    dy: Float,
    index: Int,
    reduced: Boolean,
    surface: Color,
    ink: Color,
    bottomPadding: Dp,
    onPicked: () -> Unit
) {
    // Pop in with a small overshoot, 40 ms apart. Reduced motion shows them at once.
    val pop = remember { Animatable(if (reduced) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        if (!reduced) {
            delay(index * 40L)
            pop.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    // The circle's centre is orb centre + (dx, dy). Aligned to the bottom end, the item's
    // right edge (or the label column's, 80 dp wide) is offset to that centre.
    val edgeX = if (spec.labelAbove) -14f else -28f
    val placement = Modifier
        .align(Alignment.BottomEnd)
        .offset(x = (dx + edgeX).dp, y = (dy - 8f).dp - bottomPadding)

    val circle = Modifier
        .size(FanSize)
        .graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
        }
        .shadow(10.dp, CircleShape, spotColor = spec.color)
        .clip(CircleShape)
        .background(spec.color)
        .clickable(role = Role.Button, onClick = onPicked)
        .semantics { contentDescription = spec.label }

    if (spec.labelAbove) {
        Column(placement.width(80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            FanLabel(spec.label, surface, ink)
            Spacer(Modifier.height(6.dp))
            FanCircle(circle, spec.icon)
        }
    } else {
        Row(placement, verticalAlignment = Alignment.CenterVertically) {
            FanLabel(spec.label, surface, ink)
            Spacer(Modifier.width(6.dp))
            FanCircle(circle, spec.icon)
        }
    }
}

@Composable
private fun FanCircle(modifier: Modifier, icon: ImageVector) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = null, tint = HorizonColors.Light, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun FanLabel(text: String, surface: Color, ink: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(surface)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp),
            color = ink
        )
    }
}

/** The soft ring behind the orb: accent at 45 %, scale 1 to 2.6, fading out over 2.2 s. */
@Composable
private fun PulseRing(color: Color) {
    val transition = rememberInfiniteTransition(label = "orbPulse")
    val p by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbPulseProgress"
    )
    Box(
        Modifier
            .size(OrbSize)
            .graphicsLayer {
                val s = 1f + 1.6f * p
                scaleX = s
                scaleY = s
                alpha = 0.6f * (1f - p)
            }
            .background(color.copy(alpha = 0.45f), CircleShape)
    )
}

/** The companion's sound sprout: three bars that breathe, 0.2 s apart. Faster while the orb is held. */
@Composable
private fun BreathingSprout(fast: Boolean) {
    val transition = rememberInfiniteTransition(label = "sprout")
    val half = if (fast) 210 else 800
    val levels = SproutHeights.mapIndexed { i, _ ->
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = half, easing = EaseInOut),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(i * 200)
            ),
            label = "sprout$i"
        )
    }
    CaptureSprout { i -> 0.55f + 0.57f * levels[i].value }
}

/** The three white bars. [scaleOf] gives each bar's vertical scale, read at draw time. */
@Composable
private fun CaptureSprout(scaleOf: (Int) -> Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
        SproutHeights.forEachIndexed { i, h ->
            Box(
                Modifier
                    .width(5.dp)
                    .height(h)
                    .graphicsLayer {
                        scaleY = scaleOf(i)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .clip(RoundedCornerShape(2.5.dp))
                    .background(HorizonColors.Light)
            )
        }
    }
}

/**
 * The glass header that slides in once the sky has scrolled away. [visible] is read in graphicsLayer only.
 * Below half visible it takes no touches and is hidden from TalkBack.
 */
@Composable
fun HorizonCompactHeader(
    title: String,
    subtitle: String,
    visible: () -> Float,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surface = MM.colors.surface
    val line = MM.colors.line
    val ink = MM.colors.ink
    val inkMuted = MM.colors.inkMuted
    // Recomposes only when the header crosses the half-way point, not on every frame of the slide.
    val interactive by remember { derivedStateOf { visible() >= 0.5f } }

    Row(
        modifier
            .testTag("horizon_compact_header")
            .fillMaxWidth()
            // The fade wraps the background too: before, the glass was drawn outside the layer and stayed fully
            // white over the sky (and the status bar) while only the header's content faded.
            .graphicsLayer {
                val v = visible()
                alpha = v
                translationY = (1f - v) * -8.dp.toPx()
            }
            .drawBehind {
                // Solid: at 92% the page's own text showed through under the header's title.
                drawRect(color = surface)
                val stroke = 1.dp.toPx()
                drawRect(color = line, topLeft = Offset(0f, size.height - stroke), size = Size(size.width, stroke))
            }
            .statusBarsPadding()
            .height(HeaderHeight)
            .then(if (interactive) Modifier else Modifier.clearAndSetSemantics { })
            .padding(start = 16.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ZuriSlot(
            page = CompanionPage.HOME,
            size = 36.dp,
            modifier = Modifier.ignoreTouchesWhen(blocked = !interactive)
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = TextStyle(fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
                color = ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = TextStyle(fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 11.5.sp),
                color = inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onSearch,
            enabled = interactive,
            modifier = Modifier.ignoreTouchesWhen(blocked = !interactive)
        ) {
            Icon(imageVector = Icons.Outlined.Search, contentDescription = "Search", tint = ink)
        }
        // Every header carries the full app menu (founder, 2026-12-03).
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(
            focus = null, tint = ink, modifier = Modifier.ignoreTouchesWhen(blocked = !interactive)
        )
    }
}

/**
 * Consumes pointer events in the initial pass while [blocked], so a hidden header's controls never
 * receive a tap. Consuming here, not disabling, keeps the sky underneath reachable.
 */
private fun Modifier.ignoreTouchesWhen(blocked: Boolean): Modifier =
    if (!blocked) this else this.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }
