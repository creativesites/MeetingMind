package com.craftflowtechnologies.meetingmind.feature.work.alive

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/*
 * Work, alive: the skyline. A meeting is a tower (width is its length, windows light once it is recorded, the next one
 * carries a beacon); a project is a building whose floors are its meetings; the week is five towers; a person is a
 * balance. All drawn on Canvas so they scale, and all still under reduced motion.
 */

/** The pure arithmetic behind the skyline, kept apart so it can be tested. */
object SkylineMath {
    const val DAY_START_MIN = 7 * 60
    const val DAY_END_MIN = 19 * 60

    /** Where a minute of the day falls across [width], between 07:00 and 19:00 (clamped), inside [inset] on each side. */
    fun x(minute: Int, width: Float, inset: Float = 24f): Float {
        val span = (DAY_END_MIN - DAY_START_MIN).toFloat()
        val f = ((minute - DAY_START_MIN) / span).coerceIn(0f, 1f)
        return inset + f * (width - 2 * inset)
    }

    /** A tower's height as a fraction of the scene: longer meetings stand taller, between 0.38 and 0.92. */
    fun towerHeight(durationMin: Int): Float = (0.38f + min(durationMin, 120) / 120f * 0.54f).coerceIn(0.38f, 0.92f)

    /** The balance beam's tilt in degrees: 4 per item of difference, capped at 12. Positive tips toward the right. */
    fun beamTilt(left: Int, right: Int): Float = ((right - left) * 4f).coerceIn(-12f, 12f)

    /** A repeatable 0..1 pseudo-random value for scenery, so the city looks the same each time. */
    fun noise(i: Int, n: Int): Float {
        val v = sin(i * 12.9898 + n * 78.233) * 43758.5453
        return (v - kotlin.math.floor(v)).toFloat()
    }
}

/**
 * Draws one tower: a body with a soft top-to-bottom shade and a grid of windows. [lit] (0..1) is how many windows glow,
 * from the bottom up, so a tower can light one row at a time.
 */
fun DrawScope.drawTower(
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    body: Color,
    deep: Color,
    lit: Float,
    windowLit: Color = WorkAliveColors.WindowLit,
    windowDark: Color = WorkAliveColors.WindowDark,
    corner: Float = 4f
) {
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(body, deep), startY = top, endY = top + height),
        topLeft = Offset(left, top), size = Size(width, height), cornerRadius = CornerRadius(corner, corner)
    )
    val pad = max(3f, width * 0.16f)
    val cols = max(1, ((width - pad * 2) / 9f).toInt())
    val rows = max(1, ((height - pad * 2) / 11f).toInt())
    val cw = (width - pad * 2) / cols
    val rh = (height - pad * 2) / rows
    val litRows = (rows * lit.coerceIn(0f, 1f)).toInt()
    for (r in 0 until rows) {
        val fromBottom = rows - 1 - r
        val on = fromBottom < litRows
        for (cIdx in 0 until cols) {
            val wx = left + pad + cIdx * cw + cw * 0.2f
            val wy = top + pad + r * rh + rh * 0.25f
            drawRect(if (on) windowLit else windowDark, Offset(wx, wy), Size(cw * 0.6f, rh * 0.5f))
        }
    }
}

/** The far city: two rows of blocks along the bottom of the scene, the same shape every time for a [seed]. */
fun DrawScope.drawCity(far: Color, near: Color, seed: Int = 1, maxHeightFraction: Float = 0.32f) {
    var x = -6f
    var i = 0
    while (x < size.width) {
        val w = 22f + SkylineMath.noise(i, seed) * 30f
        val h = size.height * (0.12f + SkylineMath.noise(i, seed + 1) * maxHeightFraction)
        drawRect(far, Offset(x, size.height - h * 1.25f), Size(w, h * 1.25f))
        x += w + 3f
        i++
    }
    x = 10f
    i = 0
    while (x < size.width) {
        val w = 26f + SkylineMath.noise(i, seed + 7) * 34f
        val h = size.height * (0.08f + SkylineMath.noise(i, seed + 9) * maxHeightFraction * 0.7f)
        drawRect(near, Offset(x, size.height - h), Size(w, h))
        x += w + 6f
        i++
    }
}

/** A meeting on the day's skyline. Minutes are minutes since midnight. */
data class SkyTower(
    val key: String,
    val startMin: Int,
    val endMin: Int,
    val title: String,
    /** The meeting was recorded: its windows are lit. */
    val recorded: Boolean,
    /** The next meeting: it carries the beacon. */
    val next: Boolean = false,
    /** It is happening now. */
    val live: Boolean = false
)

/**
 * The day as a skyline: a far city, then one tower per meeting placed by its time, a beam at [nowMin], and a beacon on
 * the next one. Tapping a tower calls [onTower]. The background is transparent so it sits on any sky.
 */
@Composable
fun DaySkyline(
    towers: List<SkyTower>,
    nowMin: Int,
    modifier: Modifier = Modifier,
    night: Boolean = false,
    showCity: Boolean = true,
    onTower: (SkyTower) -> Unit = {}
) {
    val reduced = rememberAliveReducedMotion()
    val build = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) build.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
    val pulse = if (reduced) null else rememberInfiniteTransition(label = "beacon").animateFloat(
        0.4f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "beacon"
    )
    val label = towers.joinToString("; ") { t ->
        val h = { m: Int -> "%d:%02d".format(m / 60, m % 60) }
        "${t.title}, ${h(t.startMin)} to ${h(t.endMin)}" + when {
            t.live -> ", now"
            t.next -> ", next"
            t.recorded -> ", recorded"
            else -> ""
        }
    }.ifEmpty { "No meetings today" }
    Canvas(
        modifier
            .fillMaxWidth()
            .semantics { contentDescription = label }
            .pointerInput(towers) {
                detectTapGestures { p ->
                    val w = size.width.toFloat()
                    towers.firstOrNull { t ->
                        val l = SkylineMath.x(t.startMin, w)
                        val r = max(SkylineMath.x(t.endMin, w), l + 22f)
                        p.x in (l - 8f)..(r + 8f)
                    }?.let(onTower)
                }
            }
    ) {
        if (showCity) {
            drawCity(
                if (night) WorkAliveColors.CityFarNight else WorkAliveColors.CityFarDay,
                if (night) WorkAliveColors.CityNearNight else WorkAliveColors.CityNearDay,
                seed = 3, maxHeightFraction = 0.22f
            )
        }
        val g = build.value
        towers.forEach { t ->
            val l = SkylineMath.x(t.startMin, size.width)
            val w = max(SkylineMath.x(t.endMin, size.width) - l, 22f)
            val h = size.height * SkylineMath.towerHeight(t.endMin - t.startMin) * g
            val top = size.height - h
            val past = t.endMin <= nowMin
            drawTower(
                l, top, w, h,
                body = if (past) WorkAliveColors.TowerPast else WorkAliveColors.TowerAhead,
                deep = if (past) WorkAliveColors.TowerPastDeep else WorkAliveColors.TowerAheadDeep,
                lit = if (t.recorded) 1f else if (t.live) 0.35f else 0f
            )
            if (t.recorded) {
                drawRoundRect(WorkAliveColors.WindowGlow.copy(alpha = 0.25f), Offset(l - 3f, top - 3f), Size(w + 6f, h + 3f), CornerRadius(6f, 6f))
            }
            if (t.next || t.live) {
                val cx = l + w / 2f
                drawLine(WorkAliveColors.OnScene.copy(alpha = 0.8f), Offset(cx, top), Offset(cx, top - 12f), strokeWidth = 2f)
                val a = pulse?.value ?: 1f
                drawCircle(WorkAliveColors.BeaconGlow.copy(alpha = 0.4f * a), radius = 11f, center = Offset(cx, top - 14f))
                drawCircle(WorkAliveColors.Beacon, radius = 4.5f, center = Offset(cx, top - 14f))
            }
        }
        if (nowMin in SkylineMath.DAY_START_MIN..SkylineMath.DAY_END_MIN) {
            val nx = SkylineMath.x(nowMin, size.width)
            drawLine(
                WorkAliveColors.NowBeam, Offset(nx, 0f), Offset(nx, size.height), strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
            )
            drawCircle(WorkAliveColors.NowBeam, 4f, Offset(nx, size.height - 2f))
        }
    }
}

/** One floor of a project building: a meeting, with how many things from it are still open. */
data class BuildingFloor(val key: String, val label: String, val open: Int, val fresh: Boolean = false)

/**
 * A project as a building: each floor is a meeting (oldest at the bottom), lit by its open items, with scaffolding on
 * top when another meeting is planned. Floors drop in one by one and can be tapped.
 */
@Composable
fun ProjectBuilding(
    floors: List<BuildingFloor>,
    color: Color,
    modifier: Modifier = Modifier,
    width: Dp = 128.dp,
    floorHeight: Dp = 30.dp,
    selectedKey: String? = null,
    scaffold: Boolean = false,
    onFloor: (BuildingFloor) -> Unit = {}
) {
    val reduced = rememberAliveReducedMotion()
    val scaffoldColor = if (MM.colors.isDark) WorkAliveColors.ScaffoldNight else WorkAliveColors.Scaffold
    Column(modifier.width(width), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        if (scaffold) {
            Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                val c = scaffoldColor
                drawRoundRect(c, style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))), cornerRadius = CornerRadius(6f, 6f), size = Size(size.width, size.height + 6f))
                var x = 8f
                while (x < size.width) {
                    drawLine(c, Offset(x, 4f), Offset(x + 6f, size.height), strokeWidth = 1.5f)
                    x += 14f
                }
            }
        }
        floors.asReversed().forEachIndexed { i, f ->
            val index = floors.size - 1 - i
            val drop = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) { if (!reduced) { kotlinx.coroutines.delay(150L + index * 120L); drop.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) } }
            val on = f.key == selectedKey
            Canvas(
                Modifier
                    .fillMaxWidth()
                    .height(floorHeight)
                    .graphicsLayer { alpha = drop.value.coerceIn(0f, 1f); translationY = (1f - drop.value) * -30.dp.toPx() }
                    .clickable(role = Role.Button) { onFloor(f) }
                    .semantics { contentDescription = "${f.label}, ${f.open} open" }
            ) {
                val top = i == 0 && !scaffold
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(lerp(color, WorkAliveColors.OnScene, if (f.fresh) 0.1f else 0.25f), lerp(color, Color.Black, if (f.fresh) 0.1f else 0.2f))),
                    cornerRadius = CornerRadius(if (top) 10f else 4f)
                )
                if (on) drawRoundRect(WorkAliveColors.OnScene, style = Stroke(5f), cornerRadius = CornerRadius(4f))
                val pad = 8.dp.toPx()
                val n = max(1, ((size.width - pad * 2) / 13f).toInt())
                val step = (size.width - pad * 2) / n
                for (k in 0 until n) {
                    val litW = k < f.open * 2 || (f.open > 0 && k % 3 == 0)
                    drawRect(if (litW) WorkAliveColors.WindowLit else WorkAliveColors.WindowDark, Offset(pad + k * step + 3f, size.height * 0.27f), Size(step - 6f, size.height * 0.42f))
                }
            }
        }
    }
}

/** A small tower for a list row or a picker: a project's colour with lit windows. */
@Composable
fun MiniTower(color: Color, modifier: Modifier = Modifier, width: Dp = 34.dp, lit: Float = 1f) {
    Canvas(modifier.size(width, width * 1.35f)) {
        drawTower(0f, 0f, size.width, size.height, lerp(color, WorkAliveColors.OnScene, 0.2f), lerp(color, Color.Black, 0.15f), lit, WorkAliveColors.SceneGlassStrong, WorkAliveColors.WindowDark, corner = 8f)
    }
}

/** A project tower in the city panel: height shows activity, lit windows are open items, and a beacon marks attention. */
@Composable
fun CityTower(color: Color, activity: Float, open: Int, attention: Boolean, selected: Boolean, label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val reduced = rememberAliveReducedMotion()
    val grow by animateFloatAsState(if (selected) 1.06f else 1f, if (reduced) tween(0) else spring(Spring.DampingRatioMediumBouncy), label = "tower")
    val build = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) build.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
    Canvas(
        modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$label, $open open" + if (attention) ", needs attention" else "" }
    ) {
        val h = size.height * (0.35f + activity.coerceIn(0f, 1f) * 0.55f) * build.value * grow
        val top = size.height - h
        val lit = if (open <= 0) 0f else min(1f, 0.25f + open * 0.15f)
        drawTower(0f, top, size.width, h, lerp(color, WorkAliveColors.OnScene, 0.18f), lerp(color, Color.Black, 0.18f), lit, corner = 8f)
        if (selected) drawRoundRect(WorkAliveColors.OnScene, Offset(0f, top), Size(size.width, h), CornerRadius(8f), style = Stroke(4f))
        if (attention) {
            val cx = size.width / 2
            drawLine(WorkAliveColors.OnScene, Offset(cx, top), Offset(cx, top - 10f), strokeWidth = 2f)
            drawCircle(WorkAliveColors.BeaconGlow, 10f, Offset(cx, top - 13f))
            drawCircle(WorkAliveColors.Beacon, 4.5f, Offset(cx, top - 13f))
        }
    }
}

/**
 * The balance between you and someone: a beam on a fulcrum, your blocks on the left and theirs on the right. It tips
 * toward whoever owes more, with a soft overshoot.
 */
@Composable
fun BalanceBeam(left: Int, right: Int, leftColor: Color, rightColor: Color, modifier: Modifier = Modifier, leftLabel: String? = null, rightLabel: String? = null) {
    val reduced = rememberAliveReducedMotion()
    val tilt by animateFloatAsState(SkylineMath.beamTilt(left, right), if (reduced) tween(0) else spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "beam")
    val ink = MM.colors.ink
    val line = MM.colors.line
    Box(modifier.fillMaxWidth().height(if (leftLabel != null || rightLabel != null) 92.dp else 70.dp)) {
        Canvas(Modifier.fillMaxWidth().height(70.dp).semantics { contentDescription = "Balance: $left on your side, $right on theirs" }) {
            val cx = size.width / 2f
            val cy = 40.dp.toPx()
            val fulcrum = Path().apply {
                moveTo(cx, cy + 3f); lineTo(cx - 12.dp.toPx(), cy + 25.dp.toPx()); lineTo(cx + 12.dp.toPx(), cy + 25.dp.toPx()); close()
            }
            drawPath(fulcrum, line)
            rotate(tilt, Offset(cx, cy)) {
                val l = 24.dp.toPx()
                val r = size.width - 24.dp.toPx()
                drawRoundRect(ink, Offset(l, cy - 3.dp.toPx()), Size(r - l, 6.dp.toPx()), CornerRadius(3.dp.toPx()))
                val b = 18.dp.toPx()
                val gap = 3.dp.toPx()
                repeat(min(left, 6)) { k -> drawRoundRect(leftColor, Offset(l + 6.dp.toPx() + k * (b + gap), cy - 3.dp.toPx() - b), Size(b, b), CornerRadius(4.dp.toPx())) }
                repeat(min(right, 6)) { k -> drawRoundRect(rightColor, Offset(r - 6.dp.toPx() - b - k * (b + gap), cy - 3.dp.toPx() - b), Size(b, b), CornerRadius(4.dp.toPx())) }
            }
        }
        if (leftLabel != null) Text(leftLabel, color = aliveInk(leftColor), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.BottomStart))
        if (rightLabel != null) Text(rightLabel, color = aliveInk(rightColor), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.BottomEnd))
    }
}

/** The week built as towers, one per day, with the count of meetings above each. Drawn over a dusk sky by the caller. */
@Composable
fun WeekSkyline(days: List<Pair<String, Int>>, modifier: Modifier = Modifier) {
    val reduced = rememberAliveReducedMotion()
    val most = max(1, days.maxOfOrNull { it.second } ?: 1)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
        days.forEachIndexed { i, (day, n) ->
            val build = remember { Animatable(if (reduced) 1f else 0f) }
            LaunchedEffect(Unit) { if (!reduced) { kotlinx.coroutines.delay(100L + i * 120L); build.animateTo(1f, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow)) } }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("$n", color = WorkAliveColors.OnScene, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Canvas(
                    Modifier
                        .padding(top = 6.dp)
                        .fillMaxWidth()
                        .height((16 + 96 * n / most).dp)
                        .graphicsLayer { scaleY = build.value; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) }
                ) {
                    drawTower(0f, 0f, size.width, size.height, WorkAliveColors.WeekTower, WorkAliveColors.WeekTowerDeep, 1f, corner = 10f)
                }
                Text(day, color = WorkAliveColors.OnScene.copy(alpha = 0.85f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            }
        }
    }
}

/** The dusk sky behind the weekly review. */
@Composable
fun weekSkyBrush(): Brush = if (MM.colors.isDark) {
    Brush.verticalGradient(listOf(WorkAliveColors.WeekSkyTopNight, WorkAliveColors.WeekSkyMidNight, WorkAliveColors.WeekSkyBottomNight))
} else {
    Brush.verticalGradient(listOf(WorkAliveColors.WeekSkyTop, WorkAliveColors.WeekSkyMid, WorkAliveColors.WeekSkyBottom))
}

/** The warm sky behind a project or a person, with the far city along the bottom. */
@Composable
fun WarmSkyBackdrop(modifier: Modifier = Modifier, seed: Int = 5) {
    val dark = MM.colors.isDark
    Canvas(modifier.fillMaxSize()) {
        drawRect(
            Brush.verticalGradient(
                if (dark) listOf(WorkAliveColors.ProjectSkyTopNight, WorkAliveColors.ProjectSkyBottomNight)
                else listOf(WorkAliveColors.ProjectSkyTop, WorkAliveColors.ProjectSkyBottom)
            )
        )
        val city = if (dark) WorkAliveColors.CityWarmNight else WorkAliveColors.CityWarmDay
        drawCity(city.copy(alpha = 0.55f), city, seed = seed, maxHeightFraction = 0.2f)
    }
}

/** Ink for text on [WarmSkyBackdrop]. */
@Composable
fun warmSkyInk(): Color = if (MM.colors.isDark) WorkAliveColors.OnScene else WorkAliveColors.ProjectSkyInk
