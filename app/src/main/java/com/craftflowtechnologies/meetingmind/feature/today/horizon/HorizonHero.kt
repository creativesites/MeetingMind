package com.craftflowtechnologies.meetingmind.feature.today.horizon

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.timeline.TimeOfDaySky
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.Companion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.CompanionQuickSheet
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.displayName
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionVisible
import com.craftflowtechnologies.meetingmind.ui.theme.FirstLightColors
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// The First Light hero (design/home-first-light): one light, one sentence, one action.
//
// The sky answers to two things, the hour and the theme (FirstLightColors): paper skies in light,
// deep skies in dark. On it sit one sun or moon with a slow halo, the companion inside that light,
// and one ridge that becomes the page. Under the light: the date, a headline, the one sentence that
// matters now, the action that sentence needs and a quiet way to the companion.
//
// Scroll and tilt are read only inside graphicsLayer and draw lambdas, so scrolling never recomposes.
// ---------------------------------------------------------------------------------------------

/** The band the light lives in, under the top row. */
private val LightBand = 172.dp
private val RidgeHeight = 54.dp
private val ScrollFadeDistance = 300.dp
private val TiltFullScale = (20.0 * PI / 180.0).toFloat()
private const val TiltSmoothing = 0.12f

private class StarDot(val x: Float, val y: Float, val radius: Float, val phase: Float)

/** 28 deterministic stars: x as a share of the width, y in dp from the top, radius in dp. */
private val StarField: List<StarDot> = List(28) { i ->
    val r = Random(i * 31 + 7)
    StarDot(x = r.nextFloat(), y = 8f + r.nextFloat() * 250f, radius = 0.5f + r.nextFloat() * 0.9f, phase = r.nextFloat())
}

/**
 * Where the light sits, as a share of the hero's width: it crosses with the hour but stays inside the
 * middle band, so it never crowds the edge or the header buttons.
 */
internal fun lightX(arc: Float): Float = 0.30f + 0.44f * arc.coerceIn(0f, 1f)

/** The light's centre in dp from the top of its band: high at the top of its arc, lower near the horizon. */
internal fun lightY(elevation: Float): Float = 104f - 30f * elevation.coerceIn(0f, 1f)

/** True when motion should rest: the system's animations are off, or a host (a test, a card export) says so. */
@Composable
internal fun rememberHorizonReducedMotion(): Boolean {
    val forced = LocalCompanionReducedMotion.current
    val context = LocalContext.current
    val system = remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
    return forced ?: system
}

/** An ambient loop, or [rest] held still when motion is reduced (no clock runs then, so a still screen is idle). */
@Composable
internal fun rememberHorizonLoop(enabled: Boolean, from: Float, to: Float, millis: Int, mode: RepeatMode, easing: Easing, rest: Float): State<Float> =
    if (enabled) rememberInfiniteTransition(label = "horizon_loop").animateFloat(from, to, infiniteRepeatable(tween(millis, easing = easing), mode), label = "horizon_loop")
    else remember { mutableStateOf(rest) }

/** Device tilt, -1..1 on each axis (±20 degrees is full scale), low-passed. Zero when disabled or no sensor. */
@Composable
internal fun rememberHorizonTilt(enabled: Boolean): State<Offset> {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(enabled, context) {
        if (!enabled) {
            tilt.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) {
            tilt.value = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val listener = HorizonTiltListener(tilt)
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
    return tilt
}

private class HorizonTiltListener(private val tilt: MutableState<Offset>) : SensorEventListener {
    private val rotation = FloatArray(9)
    private val angles = FloatArray(3)
    private var fx = 0f
    private var fy = 0f

    override fun onSensorChanged(event: SensorEvent) {
        val roll: Float
        val pitch: Float
        if (event.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
            SensorManager.getRotationMatrixFromVector(rotation, event.values)
            SensorManager.getOrientation(rotation, angles)
            pitch = angles[1]
            roll = angles[2]
        } else {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            roll = atan2(x, z)
            pitch = atan2(y, z)
        }
        val tx = (roll / TiltFullScale).coerceIn(-1f, 1f)
        val ty = (pitch / TiltFullScale).coerceIn(-1f, 1f)
        fx += (tx - fx) * TiltSmoothing
        fy += (ty - fy) * TiltSmoothing
        tilt.value = Offset(fx, fy)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HorizonHero(
    model: HorizonHeroModel,
    /** Pixels the page has scrolled past the top; read only inside graphicsLayer/draw lambdas. */
    scrollOffset: () -> Int,
    onSearch: () -> Unit,
    /** The app menu button. */
    menu: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** Beside search: Glow, the AI time orb (design/ai-meter). */
    glow: @Composable () -> Unit = {}
) {
    val colors = MM.colors
    val time = remember(model.hour, model.minute) { TimeOfDaySky.at(model.hour, model.minute) }
    val target = FirstLightColors.sky(time.phase, colors.isDark)
    // A phase changes a few times a day; when it does, the sky drifts there instead of jumping.
    val top by animateColorAsState(target.top, tween(1_800), label = "sky_top")
    val middle by animateColorAsState(target.middle, tween(1_800), label = "sky_middle")
    val discLight by animateColorAsState(target.discLight, tween(1_800), label = "disc_light")
    val discBody by animateColorAsState(target.discBody, tween(1_800), label = "disc_body")
    val halo by animateColorAsState(target.halo, tween(1_800), label = "halo")
    val ridge by animateColorAsState(target.ridge, tween(1_800), label = "ridge")
    val page = colors.background

    val reduced = rememberHorizonReducedMotion()
    val tilt = rememberHorizonTilt(!reduced)
    val fadePx = with(LocalDensity.current) { ScrollFadeDistance.toPx() }

    val companionShown = rememberCompanionVisible(CompanionPage.HOME)
    val settings by rememberCompanionSettings()
    val form = settings.form.takeIf { companionShown }
    val companionName = settings.form?.let { settings.displayName(it) }
    var quickSheet by remember { mutableStateOf(false) }

    val breath = rememberHorizonLoop(!reduced, 0f, 1f, 7_000, RepeatMode.Reverse, FastOutSlowInEasing, rest = 0.5f)
    val twinkle = rememberHorizonLoop(!reduced, 0f, 1f, 5_000, RepeatMode.Restart, LinearEasing, rest = 0.3f)
    val bob = rememberHorizonLoop(!reduced, -4f, 4f, 5_200, RepeatMode.Reverse, FastOutSlowInEasing, rest = 0f)

    // Arrive once: the light rises, then the words follow. Reduced motion starts at rest.
    val rise = remember { Animatable(if (reduced) 0f else 40f) }
    val lightAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    val companionScale = remember { Animatable(if (reduced) 1f else 0.6f) }
    val words = remember { List(4) { Animatable(if (reduced) 1f else 0f) } }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        launch { rise.animateTo(0f, tween(1_200, easing = FastOutSlowInEasing)) }
        launch { lightAlpha.animateTo(1f, tween(900)) }
        launch { delay(350); companionScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
        words.forEachIndexed { i, a -> launch { delay(300L + i * 80L); a.animateTo(1f, tween(520, easing = FastOutSlowInEasing)) } }
    }
    fun Modifier.arrive(i: Int): Modifier = graphicsLayer {
        val v = words[i].value
        alpha = v * scrollFade(scrollOffset, fadePx)
        translationY = (1f - v) * 12f * density
    }

    val lx = lightX(time.arc)
    val ly = lightY(time.elevation)
    val discRadius = if (form != null) 60.dp else 42.dp

    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds().testTag("horizon_hero")) {
        val widthDp = maxWidth
        val bandTop = 56.dp

        // 1. The sky: a wash that ends in the page's own colour, so the hero has no bottom edge.
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(0f to top, 0.62f to middle, 1f to page))
        }

        // 2. Stars, on the deep skies only.
        if (target.stars > 0f) {
            Canvas(Modifier.matchParentSize().heroLayer(tilt, scrollOffset, -4f, 0.55f)) {
                StarField.forEach { star ->
                    val t = 0.35f + 0.65f * (0.5f + 0.5f * sin(2.0 * PI * ((twinkle.value + star.phase) % 1f)).toFloat())
                    drawCircle(
                        color = FirstLightColors.Star.copy(alpha = (target.stars * t * 0.8f).coerceIn(0f, 1f)),
                        radius = star.radius.dp.toPx(),
                        center = Offset(star.x * size.width, star.y.dp.toPx())
                    )
                }
            }
        }

        // 3. The light: a halo that breathes and a soft disc. It is the hero's one focal point.
        Canvas(
            Modifier.matchParentSize().heroLayer(tilt, scrollOffset, -8f, 0.45f).graphicsLayer { alpha = lightAlpha.value }
        ) {
            val c = Offset(size.width * lx, (bandTop + ly.dp).toPx() + rise.value.dp.toPx())
            val b = breath.value
            val haloRadius = discRadius.toPx() * (2.5f + 0.25f * b)
            drawCircle(
                brush = Brush.radialGradient(listOf(halo.copy(alpha = halo.alpha * (0.82f + 0.18f * b)), Color.Transparent), center = c, radius = haloRadius),
                radius = haloRadius, center = c
            )
            val r = discRadius.toPx()
            drawCircle(
                brush = Brush.radialGradient(listOf(discLight, discBody), center = c - Offset(r * 0.22f, r * 0.28f), radius = r * 1.25f),
                radius = r, center = c
            )
        }

        // 4. The far ridge, then the ridge that is the page.
        Canvas(Modifier.matchParentSize().heroLayer(tilt, scrollOffset, -5f, 0.2f)) { drawPath(farRidge(), ridge) }
        Canvas(Modifier.matchParentSize()) { drawPath(nearRidge(), page) }

        // 5. The companion, inside the light. A tap opens its stage; a long press, how often it shows up.
        if (form != null) {
            val size = 88.dp
            Box(
                Modifier
                    .offset(x = widthDp * lx - size / 2, y = bandTop + ly.dp - size / 2)
                    .heroLayer(tilt, scrollOffset, 12f, 0.3f, fadePx)
                    .graphicsLayer {
                        translationY += bob.value * density + rise.value * density
                        rotationZ = tilt.value.x * 4f
                        scaleX = companionScale.value
                        scaleY = companionScale.value
                        alpha *= lightAlpha.value
                    }
                    .size(size)
                    .clip(CircleShape)
                    .combinedClickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClickLabel = model.companionLabel,
                        onLongClickLabel = "Companion options",
                        onLongClick = { quickSheet = true },
                        onClick = model.onCompanion
                    )
                    .semantics { contentDescription = companionName ?: "Companion" }
                    .testTag("horizon_hero_companion")
            ) {
                Companion(form = form, state = model.companionState, size = size)
            }
        }

        Column(Modifier.fillMaxWidth()) {
            // The top row: the date, then search, Glow and the app menu. Above the companion (zIndex), so a
            // bobbing companion never takes a tap meant for a button.
            Row(
                Modifier
                    .zIndex(2f)
                    .fillMaxWidth()
                    .height(bandTop)
                    .padding(start = HorizonMargin, end = 8.dp)
                    .graphicsLayer { alpha = scrollFade(scrollOffset, fadePx) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = model.eyebrow.uppercase(),
                    fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp,
                    color = colors.ink.copy(alpha = 0.62f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onSearch, modifier = Modifier.size(48.dp).testTag("horizon_search")) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search", tint = colors.ink)
                }
                glow()
                menu()
            }

            Spacer(Modifier.height(LightBand))

            Column(Modifier.fillMaxWidth().padding(start = HorizonMargin, end = HorizonMargin).heroLayer(tilt, scrollOffset, 4f, 0.08f)) {
                Text(
                    text = model.headline,
                    fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold,
                    fontSize = 38.sp, lineHeight = 42.sp, letterSpacing = (-0.4).sp,
                    color = colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.arrive(0).semantics { heading() }.testTag("horizon_hero_headline")
                )
                model.lead?.let { lead ->
                    Text(
                        text = lead,
                        fontFamily = if (model.leadIsVoice) FrauncesFamily else null,
                        fontStyle = if (model.leadIsVoice) FontStyle.Italic else FontStyle.Normal,
                        fontSize = if (model.leadIsVoice) 18.sp else 15.5.sp,
                        lineHeight = if (model.leadIsVoice) 25.sp else 23.sp,
                        color = colors.inkSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 12.dp).arrive(1).testTag("horizon_hero_lead")
                    )
                }
                Row(Modifier.padding(top = 20.dp).arrive(2), verticalAlignment = Alignment.CenterVertically) {
                    HeroAction(model.primaryLabel, recording = model.primaryRecords, onClick = model.onPrimary)
                    model.companionLabel?.let { label ->
                        Spacer(Modifier.width(8.dp))
                        HeroQuietLink(label, model.onCompanion)
                    }
                }
            }
            Spacer(Modifier.height(RidgeHeight + 8.dp))
        }
    }

    if (quickSheet) CompanionQuickSheet(onDismiss = { quickSheet = false })
}

/** The hero's one filled button: ink on the sky, so it is the strongest mark in either theme. */
@Composable
private fun HeroAction(label: String, recording: Boolean, onClick: () -> Unit) {
    val colors = MM.colors
    Box(Modifier.defaultMinSize(minHeight = 48.dp), contentAlignment = Alignment.Center) {
        Row(
            Modifier
                .testTag("horizon_hero_action")
                .height(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.ink)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (recording) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(FirstLightColors.RecordDot))
                Spacer(Modifier.width(9.dp))
            }
            Text(label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.background, maxLines = 1)
        }
    }
}

/** The quiet way to the companion: words with a hairline under them, never a second button. */
@Composable
private fun HeroQuietLink(label: String, onClick: () -> Unit) {
    val colors = MM.colors
    val rule = colors.ink.copy(alpha = 0.38f)
    Box(
        Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag("horizon_hero_companion_link"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = colors.ink, maxLines = 1,
            modifier = Modifier.drawBehind {
                val y = size.height + 3.dp.toPx()
                drawLine(rule, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
            }
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing helpers and parallax.
// ---------------------------------------------------------------------------------------------

/** The ridge behind the page's edge: one long, low hill. */
private fun DrawScope.farRidge(): Path = Path().apply {
    val h = size.height
    val base = h - RidgeHeight.toPx()
    moveTo(0f, base + 20.dp.toPx())
    cubicTo(size.width * 0.28f, base - 14.dp.toPx(), size.width * 0.62f, base + 30.dp.toPx(), size.width, base - 2.dp.toPx())
    lineTo(size.width, h)
    lineTo(0f, h)
    close()
}

/** The page rising: drawn in the page's own colour, so everything below reads as one sheet. */
private fun DrawScope.nearRidge(): Path = Path().apply {
    val h = size.height
    val base = h - RidgeHeight.toPx() * 0.52f
    moveTo(0f, base)
    cubicTo(size.width * 0.3f, base - 16.dp.toPx(), size.width * 0.66f, base + 18.dp.toPx(), size.width, base - 6.dp.toPx())
    lineTo(size.width, h)
    lineTo(0f, h)
    close()
}

/** Scroll fade: 1 at the top, 0 once the page has moved [fadePx] up. */
private fun scrollFade(scrollOffset: () -> Int, fadePx: Float): Float =
    (1f - scrollOffset() / fadePx).coerceIn(0f, 1f)

/**
 * A layer's parallax: tilt moves it by [k] dp, and the page's scroll moves it by [s] of the
 * scroll. With [fadePx], the layer also fades as the page scrolls away.
 */
private fun Modifier.heroLayer(
    tilt: State<Offset>,
    scrollOffset: () -> Int,
    k: Float,
    s: Float,
    fadePx: Float? = null
): Modifier = graphicsLayer {
    translationX = tilt.value.x * k * density
    translationY = tilt.value.y * k * 0.6f * density + scrollOffset() * s
    if (fadePx != null) alpha = scrollFade(scrollOffset, fadePx)
}
