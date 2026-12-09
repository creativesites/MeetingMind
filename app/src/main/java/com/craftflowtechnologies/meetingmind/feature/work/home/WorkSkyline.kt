package com.craftflowtechnologies.meetingmind.feature.work.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectHealth
import com.craftflowtechnologies.meetingmind.core.work.stats.Skyline
import com.craftflowtechnologies.meetingmind.core.work.stats.SkylineTower
import com.craftflowtechnologies.meetingmind.feature.today.home.rememberHomeReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkSkyPalette
import com.craftflowtechnologies.meetingmind.ui.theme.WorkShape

/**
 * The skyline's geometry in its own units (360 by 200), so it is tested without a canvas. Towers stand on a ground
 * line; height is the project's scope relative to the largest shown tower; lit rows are the share of work done.
 */
internal object SkylineLayout {
    const val WIDTH = 360f
    const val HEIGHT = 200f
    const val GROUND_Y = 168f
    const val MAX_TOWER = 128f
    /** How far the side face reaches back, in the same units. */
    const val DEPTH = 14f
    /** A project with almost no scope still stands this tall, so it is visible. */
    const val MIN_FRACTION = 0.2f
    private const val PAD = 22f
    private const val MAX_WIDTH = 66f

    data class Placed(
        val projectId: String,
        val name: String,
        val health: ProjectHealth,
        val left: Float,
        val width: Float,
        val height: Float,
        /** The lit part of the height: the share of work done. */
        val lit: Float,
        val cloud: Boolean
    )

    /** Up to [Skyline.MAX_TOWERS] towers, evenly spaced, in the order given (the stats already rank them). */
    fun place(towers: List<SkylineTower>): List<Placed> {
        val shown = towers.take(Skyline.MAX_TOWERS)
        if (shown.isEmpty()) return emptyList()
        val slot = (WIDTH - 2 * PAD) / shown.size
        val width = minOf(MAX_WIDTH, slot * 0.7f)
        return shown.mapIndexed { i, t ->
            val fraction = t.heightFraction.coerceIn(MIN_FRACTION, 1f)
            val height = MAX_TOWER * fraction
            Placed(
                projectId = t.projectId,
                name = t.name,
                health = t.health,
                left = PAD + i * slot + (slot - width) / 2,
                width = width,
                height = height,
                lit = height * t.litFraction.coerceIn(0f, 1f),
                cloud = t.cloud
            )
        }
    }

    /** The tower under a point in skyline units, or null. Looser than the tower by a few units, so it is easy to tap. */
    fun hit(placed: List<Placed>, x: Float, y: Float): Placed? = placed.firstOrNull { p ->
        x >= p.left - 4f && x <= p.left + p.width + DEPTH && y >= GROUND_Y - p.height - 20f && y <= GROUND_Y
    }
}

/**
 * The project skyline: a night city where each active project is a tower. Height is scope, lit windows are work done,
 * and a cloud sits over a project that is drifting or at risk. Tap a tower to open that project; TalkBack gets one
 * custom action per tower. Motion: the towers rise once and the clouds drift, both still under reduced motion.
 */
@Composable
internal fun WorkSkyline(
    towers: List<SkylineTower>,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = rememberHomeReducedMotion() || LocalCompanionReducedMotion.current == true
    val placed = remember(towers) { SkylineLayout.place(towers) }
    val rise = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!reduced) rise.animateTo(1f, tween(durationMillis = 1000, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)))
    }
    val drift = if (reduced) 0f else {
        val transition = rememberInfiniteTransition(label = "skyline")
        transition.animateFloat(
            0f, 1f, infiniteRepeatable(tween(durationMillis = 7000, easing = LinearEasing), RepeatMode.Reverse), label = "drift"
        ).value
    }
    val measurer = rememberTextMeasurer()
    val description = if (placed.isEmpty()) "Projects: none active yet"
        else "Project skyline: " + placed.joinToString(". ") { "${it.name}, ${it.health.label}" }
    val actions = placed.map { p -> CustomAccessibilityAction("Open ${p.name}") { onOpenProject(p.projectId); true } }

    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(SkylineLayout.WIDTH / SkylineLayout.HEIGHT)
            .pointerInput(placed) {
                detectTapGestures { offset ->
                    val s = size.width / SkylineLayout.WIDTH
                    SkylineLayout.hit(placed, offset.x / s, offset.y / s)?.let { onOpenProject(it.projectId) }
                }
            }
            .semantics { contentDescription = description; customActions = actions }
            .testTag("work_home_skyline_canvas")
    ) {
        val s = size.width / SkylineLayout.WIDTH
        val g = SkylineLayout.GROUND_Y
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawRect(
                Brush.verticalGradient(listOf(WorkSkyPalette.SkyTop, WorkSkyPalette.SkyMid, WorkSkyPalette.SkyBottom), 0f, SkylineLayout.HEIGHT),
                size = Size(SkylineLayout.WIDTH, SkylineLayout.HEIGHT)
            )
            listOf(60f to 40f, 250f to 86f, 330f to 30f, 120f to 70f, 30f to 110f).forEach { (x, y) ->
                drawCircle(WorkSkyPalette.Star, radius = 1.6f, center = Offset(x, y), alpha = 0.6f)
            }
            // Sun, with a soft glow, at the top right.
            val sun = Offset(SkylineLayout.WIDTH - 48f, 34f)
            drawCircle(WorkSkyPalette.SunGlow, radius = 26f, center = sun)
            drawCircle(WorkSkyPalette.SunMid, radius = 13f, center = sun)
            drawCircle(WorkSkyPalette.SunCore, radius = 8f, center = sun.copy(x = sun.x - 2f, y = sun.y - 2f))
            drawRect(WorkSkyPalette.Ground, topLeft = Offset(0f, g), size = Size(SkylineLayout.WIDTH, SkylineLayout.HEIGHT - g))

            placed.forEach { p ->
                val (front, side, top) = if (p.cloud) Triple(WorkSkyPalette.WarmFront, WorkSkyPalette.WarmSide, WorkSkyPalette.WarmTop)
                    else Triple(WorkSkyPalette.CoolFront, WorkSkyPalette.CoolSide, WorkSkyPalette.CoolTop)
                val h = p.height * rise.value
                val lit = p.lit * rise.value
                val x = p.left
                val w = p.width
                val topY = g - h
                val d = SkylineLayout.DEPTH
                drawPath(Path().apply {
                    moveTo(x + w, topY); lineTo(x + w + d, topY - d * 0.6f); lineTo(x + w + d, g - d * 0.6f); lineTo(x + w, g); close()
                }, side)
                drawPath(Path().apply {
                    moveTo(x, topY); lineTo(x + w, topY); lineTo(x + w + d, topY - d * 0.6f); lineTo(x + d, topY - d * 0.6f); close()
                }, top)
                drawRect(front, topLeft = Offset(x, topY), size = Size(w, h))
                // Windows: a grid, lit from the bottom up in step with the share of work done.
                val rowH = 14f
                val cols = maxOf(2, (w / 14f).toInt())
                val colW = w / cols
                val rows = (h / rowH).toInt()
                for (r in 0 until rows) {
                    val isLit = (r + 1) * rowH <= lit
                    for (c in 0 until cols) {
                        drawRect(
                            if (isLit) WorkSkyPalette.WindowLit else WorkSkyPalette.WindowDim,
                            topLeft = Offset(x + c * colW + colW * 0.3f, g - (r + 1) * rowH + 4f),
                            size = Size(colW * 0.4f, 6f)
                        )
                    }
                }
                if (p.cloud) {
                    val cx = x + w / 2 + (drift - 0.5f) * 10f
                    val cy = topY - 12f
                    val cloud = WorkSkyPalette.Cloud
                    drawCircle(cloud, radius = 8f, center = Offset(cx - 10f, cy))
                    drawCircle(cloud, radius = 10f, center = Offset(cx, cy - 4f))
                    drawCircle(cloud, radius = 8f, center = Offset(cx + 10f, cy))
                    listOf(-6f, 4f).forEach { dx ->
                        drawLine(WorkSkyPalette.Rain, Offset(cx + dx, cy + 12f + drift * 4f), Offset(cx + dx - 1f, cy + 18f + drift * 4f), strokeWidth = 1.6f)
                    }
                }
            }
        }

        // Names sit in the ground band, drawn in pixels so the text keeps its size.
        val measured = placed.map { p ->
            val slotPx = (p.width + 8f) * s
            p to measurer.measure(
                p.name,
                TextStyle(color = WorkSkyPalette.GroundLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = slotPx.toInt().coerceAtLeast(1))
            )
        }
        measured.forEach { (p, layout: TextLayoutResult) ->
            val centre = (p.left + p.width / 2) * s
            drawText(layout, topLeft = Offset(centre - layout.size.width / 2f, (g + 8f) * s))
        }
    }
}

/** The dark sky card at the top of Work home: the skyline, with what to do on it. */
@Composable
internal fun WorkSkylineHeader(
    towers: List<SkylineTower>,
    onOpenProject: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.fillMaxWidth().clip(WorkShape.sky)
            .background(Brush.verticalGradient(listOf(WorkSkyPalette.SkyTop, WorkSkyPalette.SkyMid, WorkSkyPalette.SkyBottom)))
            .padding(horizontal = MM.space.m, vertical = MM.space.m)
            .testTag("work_home_skyline")
    ) {
        Text("PROJECTS", style = MM.type.overline, color = WorkSkyPalette.GroundLabel)
        WorkSkyline(towers, onOpenProject, Modifier.padding(top = MM.space.xs))
        Text(
            if (towers.isEmpty()) "Your projects rise here as towers. Start one and it appears."
            else "Tap a building. Height is the project's scope; lit windows are work done.",
            style = MM.type.caption, color = WorkSkyPalette.GroundLabel, modifier = Modifier.padding(top = MM.space.xs)
        )
    }
}
