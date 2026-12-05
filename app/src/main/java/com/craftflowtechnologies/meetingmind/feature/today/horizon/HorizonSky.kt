package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.ui.zIndex
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.timeline.SkyPhase
import com.craftflowtechnologies.meetingmind.core.timeline.TimeOfDaySky
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.displayName
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionVisible
import com.craftflowtechnologies.meetingmind.ui.theme.BentoColors
import com.craftflowtechnologies.meetingmind.ui.theme.HorizonColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.random.Random

// ---------------------------------------------------------------------------------------------
// The Horizon hero: a living sky with the page rising out of it. Design units are a 412 x 470
// box: x is scaled to the width, y is used as dp directly. Every layer is its own Canvas or Box
// so it can move at its own parallax rate. Tilt and scroll are read only inside graphicsLayer and
// draw lambdas, so scrolling never recomposes.
// ---------------------------------------------------------------------------------------------

private const val DesignWidth = 412f
private const val DesignHeight = 470f
private val ScrollFadeDistance = 300.dp
private val TiltFullScale = (20.0 * PI / 180.0).toFloat()
private const val TiltSmoothing = 0.12f

private val ConstellationPoints = listOf(
    188f to 252f, 226f to 214f, 262f to 226f, 300f to 196f, 338f to 214f, 150f to 226f
)

private class StarDot(val x: Float, val y: Float, val radius: Float, val phase: Float)

/** 42 deterministic stars: x as a share of the width, y in dp from the top, radius in dp. */
private val StarField: List<StarDot> = List(42) { i ->
    val r = Random(i)
    StarDot(
        x = r.nextFloat(),
        y = r.nextFloat() * 330f,
        radius = 0.5f + r.nextFloat() * 1.1f,
        phase = r.nextFloat()
    )
}

/** 6:00 at the left edge, midnight at the right; returns (x, y) in design units of a 412-wide, 470-tall hero. */
internal fun lanternPoint(hour: Float): Pair<Float, Float> {
    val t = laneT(hour)
    return Pair(DesignWidth * t, 436f - 140f * t * (1f - t))
}

private fun laneT(hour: Float): Float = ((hour - 6f) / 18f).coerceIn(0.04f, 0.96f)

@Composable
internal fun rememberHorizonReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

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

@Composable
fun HorizonSky(
    model: HorizonSkyModel,
    /** Pixels the page has scrolled past the top; read only inside graphicsLayer/draw lambdas. */
    scrollOffset: () -> Int,
    onSearch: () -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** Beside search: Glow, the AI time orb (design/ai-meter). */
    glow: @Composable () -> Unit = {}
) {
    val sky = remember(model.hour, model.minute, model.warm) {
        TimeOfDaySky.at(model.hour, model.minute, model.warm)
    }
    val reduced = rememberHorizonReducedMotion()
    val tilt = rememberHorizonTilt(!reduced)
    val localDensity = LocalDensity.current
    val fadePx = with(localDensity) { ScrollFadeDistance.toPx() }
    val companionShown = rememberCompanionVisible(CompanionPage.HOME)
    val settings by rememberCompanionSettings()
    val companionName = settings.form?.let { settings.displayName(it) } ?: "Zuri"
    val scope = rememberCoroutineScope()

    // Ambient loops. Readers live in draw code, so each frame redraws only what moves.
    val infinite = rememberInfiniteTransition(label = "horizon_sky")
    val twinkle = infinite.animateFloat(
        0f, 1f, infiniteRepeatable(tween(4_000, easing = LinearEasing), RepeatMode.Restart), label = "twinkle"
    )
    val driftA = infinite.animateFloat(
        -26f, 26f, infiniteRepeatable(tween(26_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift_a"
    )
    val driftB = infinite.animateFloat(
        -26f, 26f, infiniteRepeatable(tween(38_000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "drift_b"
    )
    val pulse = infinite.animateFloat(
        0f, 1f, infiniteRepeatable(tween(2_200, easing = LinearEasing), RepeatMode.Restart), label = "pulse"
    )
    val bob = infinite.animateFloat(
        -8f, 8f, infiniteRepeatable(tween(5_200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob"
    )

    // Entrances: the sun rises, the companion pops in, the bubble rises. Reduced motion starts at rest.
    val sunRise = remember { Animatable(if (reduced) 0f else 70f) }
    val companionScale = remember { Animatable(if (reduced) 1f else 0.4f) }
    val companionAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    val bubbleAlpha = remember { Animatable(if (reduced) 1f else 0f) }
    val bubbleRise = remember { Animatable(if (reduced) 0f else 14f) }
    val hop = remember { Animatable(0f) }
    LaunchedEffect(reduced) {
        if (reduced) return@LaunchedEffect
        launch { sunRise.animateTo(0f, tween(1_400, easing = FastOutSlowInEasing)) }
        launch {
            delay(450)
            launch { companionScale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
            companionAlpha.animateTo(1f, tween(400))
        }
        launch {
            delay(1_200)
            launch { bubbleRise.animateTo(0f, tween(600)) }
            bubbleAlpha.animateTo(1f, tween(600))
        }
    }

    var lineIndex by rememberSaveable { mutableStateOf(0) }
    val lineCount = model.lines.size
    val currentLine = if (lineCount == 0) 0 else lineIndex.mod(lineCount)
    fun hopCompanion() {
        if (reduced) return
        scope.launch {
            hop.animateTo(-22f, tween(180))
            hop.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMediumLow))
        }
    }

    var lanternKey by rememberSaveable { mutableStateOf<String?>(null) }
    var starKey by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedLantern = model.lanterns.firstOrNull { it.key == lanternKey }
        ?: model.lanterns.firstOrNull { !it.past }
        ?: model.lanterns.lastOrNull()
    val showConstellation = sky.phase == SkyPhase.NIGHT && model.stars.isNotEmpty()
    val starSlots = model.stars.take(ConstellationPoints.size).zip(ConstellationPoints)
    val activeStar = starSlots.firstOrNull { it.first.key == starKey }

    val nowHour = model.hour + model.minute / 60f
    val nowPoint = lanternPoint(nowHour)
    val nowT = laneT(nowHour)
    val nowColor = if (sky.isMoon) HorizonColors.NowMoon else HorizonColors.NowSun

    val (backColor, midColor) = hillColors(sky.phase)
    val frontColor = MM.colors.background
    val skyTop = Color(sky.skyTop)
    val skyBottom = Color(sky.skyBottom)
    val bodyGlow = Color(sky.glow)
    val bodyLight = Color(sky.orbLight)
    val bodyFull = Color(sky.orbBody)
    val cloudColor = cloudTint(sky.phase)
    val companionCloud = if (sky.phase == SkyPhase.NIGHT) HorizonColors.CloudNight.copy(alpha = 0.9f)
    else HorizonColors.Cloud.copy(alpha = 0.9f)
    val bubbleBackground = if (sky.phase == SkyPhase.NIGHT || sky.phase == SkyPhase.DUSK) {
        HorizonColors.BubbleNight
    } else {
        HorizonColors.BubbleDay
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(470.dp)
            .clipToBounds()
            .testTag("horizon_sky")
    ) {
        val widthDp = maxWidth

        // 1. Sky.
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.verticalGradient(listOf(skyTop, skyBottom)))
        }

        // 2. Stars, only once the sky has any night in it.
        if (sky.stars > 0f) {
            Canvas(Modifier.matchParentSize().horizonLayer(tilt, scrollOffset, -4f, 0.55f)) {
                val w = size.width
                StarField.forEach { star ->
                    val twink = if (reduced) {
                        0.7f
                    } else {
                        0.35f + 0.65f * (0.5f + 0.5f * sin(2.0 * PI * ((twinkle.value + star.phase) % 1f)).toFloat())
                    }
                    drawCircle(
                        color = HorizonColors.Star.copy(alpha = (sky.stars * twink).coerceIn(0f, 1f)),
                        radius = star.radius.dp.toPx(),
                        center = Offset(star.x * w, star.y.dp.toPx())
                    )
                }
            }
        }

        // 3. The sun or the moon on its arc.
        Canvas(Modifier.matchParentSize().horizonLayer(tilt, scrollOffset, -8f, 0.5f)) {
            val w = size.width
            val cx = 30.dp.toPx() + sky.arc * (w - 90.dp.toPx())
            val cy = 210.dp.toPx() - sky.elevation * 150.dp.toPx() + sunRise.value.dp.toPx()
            val c = Offset(cx, cy)
            val r = 30.dp.toPx()
            val glowRadius = 100.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(bodyGlow.copy(alpha = 0.55f), Color.Transparent),
                    center = c,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = c
            )
            drawCircle(
                brush = Brush.radialGradient(listOf(bodyLight, bodyFull), center = c, radius = r),
                radius = r,
                center = c
            )
            if (sky.isMoon) {
                // A crescent: a sky-coloured disc laid over the moon, offset up and right.
                val skyHere = lerp(skyTop, skyBottom, (cy / size.height).coerceIn(0f, 1f))
                drawCircle(
                    color = skyHere.copy(alpha = 0.85f),
                    radius = r,
                    center = c + Offset(12.dp.toPx(), -6.dp.toPx())
                )
            }
        }

        // 4. Two clouds, drifting.
        Canvas(Modifier.matchParentSize().horizonLayer(tilt, scrollOffset, -12f, 0.42f)) {
            val a = if (reduced) 0f else driftA.value
            val b = if (reduced) 0f else driftB.value
            drawCloud((196f + a).dp.toPx(), 34.dp.toPx(), 96.dp.toPx(), cloudColor)
            drawCloud((-10f + b).dp.toPx(), 300.dp.toPx(), 130.dp.toPx(), cloudColor)
        }

        // 5. The back hill.
        Canvas(Modifier.matchParentSize().horizonLayer(tilt, scrollOffset, -6f, 0.3f)) {
            drawPath(backHill(), backColor)
        }

        // 6-8. The mid hill, the day path, the lanterns and the night constellation share one parallax.
        Box(Modifier.matchParentSize().horizonLayer(tilt, scrollOffset, -11f, 0.18f)) {
            Canvas(Modifier.matchParentSize()) {
                drawPath(midHill(), midColor)
                drawPath(
                    dayPath(),
                    HorizonColors.PathAhead,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()), 0f)
                    )
                )
                drawPath(
                    walkedPath(nowT),
                    HorizonColors.PathPast,
                    style = Stroke(width = 2.5f.dp.toPx(), cap = StrokeCap.Round)
                )
                if (showConstellation) {
                    drawPath(
                        constellationPath(),
                        HorizonColors.ConstellationLine,
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 4.dp.toPx()), 0f)
                        )
                    )
                }
                // The now pin, with its pulse.
                val center = Offset(px(nowPoint.first), py(nowPoint.second))
                if (!reduced) {
                    val p = pulse.value
                    drawCircle(
                        color = nowColor.copy(alpha = 0.6f * (1f - p)),
                        radius = 6.dp.toPx() * (1f + 1.6f * p),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
                drawCircle(nowColor, radius = 6.dp.toPx(), center = center)
                drawCircle(
                    HorizonColors.LanternRing,
                    radius = 5.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            model.lanterns.forEach { lantern ->
                val (lx, ly) = lanternPoint(lantern.hour)
                val selected = lantern.key == selectedLantern?.key
                LanternMarker(
                    lantern = lantern,
                    selected = selected,
                    x = widthDp * (lx / DesignWidth),
                    y = ly.dp,
                    onTap = {
                        if (selected) lantern.onClick() else lanternKey = lantern.key
                    }
                )
            }
            if (selectedLantern != null) {
                val (sx, sy) = lanternPoint(selectedLantern.hour)
                val left = (widthDp * (sx / DesignWidth) - 95.dp).coerceIn(8.dp, widthDp - 190.dp - 8.dp)
                LanternPill(lantern = selectedLantern, left = left, top = sy.dp - 60.dp)
            }

            if (showConstellation) {
                starSlots.forEach { (star, point) ->
                    val (dx, dy) = point
                    StarMarker(
                        star = star,
                        selected = star.key == starKey,
                        x = widthDp * (dx / DesignWidth),
                        y = dy.dp,
                        onTap = {
                            if (star.key == starKey) star.onClick() else starKey = star.key
                        }
                    )
                }
                if (activeStar != null) {
                    val (star, point) = activeStar
                    val (dx, dy) = point
                    StarCard(
                        star = star,
                        left = (widthDp * (dx / DesignWidth) - 85.dp).coerceIn(8.dp, widthDp - 170.dp - 8.dp),
                        top = dy.dp - 84.dp
                    )
                }
            }
        }

        // 9. The front hill: the page rising out of the sky.
        Canvas(Modifier.matchParentSize()) {
            drawPath(frontHill(), frontColor)
        }

        // 10. Top row: date pill, search, Glow, menu. Fades as the page scrolls. Drawn above the companion and the
        // bubble (zIndex) so Zuri's cloud, which bobs up under it, never takes a tap meant for these buttons.
        Row(
            Modifier
                .zIndex(2f)
                .fillMaxWidth()
                .padding(start = 16.dp, top = 12.dp, end = 8.dp)
                .graphicsLayer { alpha = scrollFade(scrollOffset, fadePx) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(HorizonColors.SkyGlass)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = HorizonColors.SkyInk
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = model.dateLine,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = HorizonColors.SkyInk,
                    maxLines = 1
                )
            }
            Spacer(Modifier.weight(1f))
            IconButton(
                onClick = onSearch,
                modifier = Modifier.size(48.dp).testTag("horizon_search")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = HorizonColors.SkyInk
                )
            }
            glow()
            avatar()
        }

        // 11. Greeting: moves least, so it reads as the closest thing to the page.
        Column(
            Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 64.dp)
                .width(if (companionShown) widthDp * 0.6f else widthDp - 40.dp)
                .horizonLayer(tilt, scrollOffset, 5f, 0.1f, fadePx)
        ) {
            Text(
                text = model.greeting,
                fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 34.sp,
                lineHeight = 36.sp,
                color = HorizonColors.SkyInk,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            model.contextLine?.let { line ->
                Text(
                    text = line,
                    fontSize = 14.sp,
                    color = HorizonColors.SkyInk.copy(alpha = 0.88f),
                    modifier = Modifier.padding(top = 10.dp)
                )
            }
            model.verse?.let { verse ->
                Box(
                    Modifier
                        .padding(top = 4.dp)
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(onClick = model.onVerse),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = verse,
                        fontSize = 12.5.sp,
                        fontStyle = FontStyle.Italic,
                        color = HorizonColors.SkyInk.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // 12. The companion, floating on a small cloud, leaning with the tilt.
        if (companionShown) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 14.dp, top = 56.dp)
                    .horizonLayer(tilt, scrollOffset, 16f, 0.22f, fadePx)
            ) {
                Box(
                    Modifier.graphicsLayer {
                        translationY = (bob.value + hop.value) * density
                        rotationZ = tilt.value.x * 5f
                        scaleX = companionScale.value
                        scaleY = companionScale.value
                        alpha = companionAlpha.value
                    }
                ) {
                    Canvas(Modifier.align(Alignment.BottomCenter).size(120.dp, 60.dp)) {
                        drawCloud(0f, 6.dp.toPx(), 120.dp.toPx(), companionCloud)
                    }
                    ZuriSlot(
                        page = CompanionPage.HOME,
                        size = 116.dp,
                        state = model.companionState
                    )
                }
            }
        }

        // 13. The bubble: what the companion says. Tap for the next line.
        if (model.lines.isNotEmpty()) {
            val line = model.lines[currentLine]
            Column(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 16.dp, end = 16.dp, top = 234.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = bubbleAlpha.value * scrollFade(scrollOffset, fadePx)
                        translationY = bubbleRise.value * density
                    }
                    .clip(RoundedCornerShape(22.dp))
                    .background(bubbleBackground)
                    .border(1.dp, HorizonColors.SkyGlassEdge, RoundedCornerShape(22.dp))
                    .clickable {
                        lineIndex = (currentLine + 1) % lineCount
                        hopCompanion()
                    }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(6.dp).clip(CircleShape).background(bodyFull))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = companionName.uppercase(),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = HorizonColors.SkyInk.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                AnimatedContent(
                    targetState = currentLine,
                    transitionSpec = {
                        if (reduced) {
                            (EnterTransition.None togetherWith ExitTransition.None)
                        } else {
                            (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 3 }) togetherWith
                                (fadeOut(tween(200)) + slideOutVertically(tween(200)) { -it / 3 })
                        }
                    },
                    label = "bubble_line"
                ) { index ->
                    val text = model.lines[index.coerceIn(0, model.lines.lastIndex)].text
                    Text(
                        text = text,
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 14.5.sp,
                        lineHeight = 20.sp,
                        color = HorizonColors.SkyInk
                    )
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val cta = line.cta
                    if (cta != null) {
                        Box(
                            Modifier
                                .heightIn(min = 48.dp)
                                .clickable { line.onCta?.invoke() },
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Row(
                                Modifier
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(HorizonColors.Light)
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = BentoColors.Ink
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = cta,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BentoColors.Ink
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    model.lines.indices.forEach { i ->
                        if (i > 0) Spacer(Modifier.width(5.dp))
                        Box(
                            Modifier
                                .width(if (i == currentLine) 16.dp else 6.dp)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(
                                    HorizonColors.SkyInk.copy(alpha = if (i == currentLine) 1f else 0.45f)
                                )
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Lanterns, the pill, constellation stars and their card.
// ---------------------------------------------------------------------------------------------

@Composable
private fun LanternMarker(
    lantern: HorizonLantern,
    selected: Boolean,
    x: Dp,
    y: Dp,
    onTap: () -> Unit
) {
    val dot by animateDpAsState(if (selected) 18.dp else 12.dp, tween(250), label = "lantern_dot")
    Box(
        Modifier
            .offset(x = x - 24.dp, y = y - 24.dp)
            .size(48.dp)
            .semantics { contentDescription = "${lantern.time}, ${lantern.title}" }
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(48.dp)) {
            val r = dot.toPx() / 2f
            val fill = if (lantern.past) lantern.color.copy(alpha = 0.75f) else lantern.color
            val glow = if (lantern.past) HorizonColors.LanternPast else lantern.color.copy(alpha = 0.5f)
            val glowRadius = 24.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(listOf(glow.copy(alpha = 0.5f), Color.Transparent), center = center, radius = glowRadius),
                radius = glowRadius,
                center = center
            )
            drawCircle(fill, radius = r, center = center)
            drawCircle(
                HorizonColors.LanternRing,
                radius = r - 1.25f.dp.toPx(),
                center = center,
                style = Stroke(width = 2.5f.dp.toPx())
            )
        }
    }
}

@Composable
private fun LanternPill(lantern: HorizonLantern, left: Dp, top: Dp) {
    val animatedLeft by animateDpAsState(left, tween(320), label = "pill_left")
    Row(
        Modifier
            .offset(x = animatedLeft, y = top)
            .width(190.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(HorizonColors.LanternTip)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(lantern.color))
        Spacer(Modifier.width(6.dp))
        Text(
            text = lantern.time,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = HorizonColors.SkyInk,
            maxLines = 1
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = lantern.title,
            fontSize = 12.sp,
            color = HorizonColors.SkyInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StarMarker(
    star: HorizonStar,
    selected: Boolean,
    x: Dp,
    y: Dp,
    onTap: () -> Unit
) {
    val dot by animateDpAsState(if (selected) 9.dp else 6.dp, tween(250), label = "star_dot")
    Box(
        Modifier
            .offset(x = x - 24.dp, y = y - 24.dp)
            .size(48.dp)
            .semantics { contentDescription = "${star.kind}, ${star.title}" }
            .clickable(onClick = onTap),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(48.dp)) {
            val glowRadius = 12.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(star.color.copy(alpha = 0.6f), Color.Transparent),
                    center = center,
                    radius = glowRadius
                ),
                radius = glowRadius,
                center = center
            )
            drawCircle(HorizonColors.Star, radius = dot.toPx() / 2f, center = center)
        }
    }
}

@Composable
private fun StarCard(star: HorizonStar, left: Dp, top: Dp) {
    Column(
        Modifier
            .offset(x = left, y = top)
            .width(170.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(HorizonColors.NightCard.copy(alpha = 0.85f))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = star.kind.uppercase(),
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = HorizonColors.NightInkSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = star.title,
            fontSize = 13.sp,
            color = HorizonColors.SkyInk,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Drawing helpers. Design x scales to the width; design y is dp.
// ---------------------------------------------------------------------------------------------

private fun DrawScope.px(designX: Float): Float = designX * size.width / DesignWidth

private fun DrawScope.py(designY: Float): Float = designY.dp.toPx()

private fun DrawScope.backHill(): Path = Path().apply {
    moveTo(px(-20f), py(368f))
    cubicTo(px(70f), py(334f), px(150f), py(344f), px(210f), py(354f))
    cubicTo(px(270f), py(364f), px(330f), py(316f), px(432f), py(344f))
    lineTo(px(432f), py(DesignHeight))
    lineTo(px(-20f), py(DesignHeight))
    close()
}

private fun DrawScope.midHill(): Path = Path().apply {
    moveTo(px(-20f), py(398f))
    cubicTo(px(90f), py(370f), px(170f), py(380f), px(240f), py(390f))
    cubicTo(px(310f), py(400f), px(360f), py(370f), px(432f), py(386f))
    lineTo(px(432f), py(DesignHeight))
    lineTo(px(-20f), py(DesignHeight))
    close()
}

private fun DrawScope.frontHill(): Path = Path().apply {
    moveTo(px(0f), py(454f))
    cubicTo(px(120f), py(434f), px(260f), py(466f), px(412f), py(446f))
    lineTo(px(412f), py(DesignHeight))
    lineTo(px(0f), py(DesignHeight))
    close()
}

/** The day path: 6:00 at the left, midnight at the right. Same curve as [lanternPoint]. */
private fun DrawScope.dayPath(): Path = Path().apply {
    moveTo(px(0f), py(436f))
    quadraticBezierTo(px(206f), py(366f), px(412f), py(436f))
}

/** The walked part of the day path, sampled from 6:00 to [nowT]. */
private fun DrawScope.walkedPath(nowT: Float): Path = Path().apply {
    moveTo(px(0f), py(436f))
    for (i in 1..48) {
        val s = nowT * i / 48f
        lineTo(px(DesignWidth * s), py(436f - 140f * s * (1f - s)))
    }
}

private fun DrawScope.constellationPath(): Path = Path().apply {
    ConstellationPoints.forEachIndexed { i, (x, y) ->
        if (i == 0) moveTo(px(x), py(y)) else lineTo(px(x), py(y))
    }
}

/** One cloud: three circles and a rounded base, drawn from the 120 x 50 design in a box [width] wide. */
private fun DrawScope.drawCloud(left: Float, top: Float, width: Float, color: Color) {
    val s = width / 120f
    fun at(x: Float, y: Float) = Offset(left + x * s, top + y * s)
    drawCircle(color, radius = 16f * s, center = at(35f, 32f))
    drawCircle(color, radius = 21f * s, center = at(62f, 24f))
    drawCircle(color, radius = 15f * s, center = at(88f, 32f))
    drawRoundRect(
        color = color,
        topLeft = at(30f, 30f),
        size = Size(62f * s, 18f * s),
        cornerRadius = CornerRadius(9f * s)
    )
}

private fun hillColors(phase: SkyPhase): Pair<Color, Color> = when (phase) {
    SkyPhase.NIGHT -> HorizonColors.NightHillBack to HorizonColors.NightHillMid
    SkyPhase.DAWN -> HorizonColors.DawnHillBack to HorizonColors.DawnHillMid
    SkyPhase.MORNING -> HorizonColors.MorningHillBack to HorizonColors.MorningHillMid
    SkyPhase.DAY -> HorizonColors.DayHillBack to HorizonColors.DayHillMid
    SkyPhase.GOLDEN -> HorizonColors.GoldenHillBack to HorizonColors.GoldenHillMid
    SkyPhase.DUSK -> HorizonColors.DuskHillBack to HorizonColors.DuskHillMid
}

/** Clouds are white by day, warm at dawn, golden and dusk, and dim blue at night (half alpha). */
private fun cloudTint(phase: SkyPhase): Color = when (phase) {
    SkyPhase.NIGHT -> HorizonColors.CloudNight.copy(alpha = 0.5f)
    SkyPhase.DAWN, SkyPhase.GOLDEN, SkyPhase.DUSK -> HorizonColors.CloudWarm.copy(alpha = 0.9f)
    SkyPhase.MORNING, SkyPhase.DAY -> HorizonColors.Cloud.copy(alpha = 0.9f)
}

/** Scroll fade: 1 at the top, 0 once the page has moved [fadePx] up. */
private fun scrollFade(scrollOffset: () -> Int, fadePx: Float): Float =
    (1f - scrollOffset() / fadePx).coerceIn(0f, 1f)

/**
 * A layer's parallax: tilt moves it by [k] dp, and the page's scroll moves it by [s] of the
 * scroll. With [fadePx], the layer also fades as the page scrolls away.
 */
private fun Modifier.horizonLayer(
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
