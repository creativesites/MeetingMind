package com.craftflowtechnologies.meetingmind.feature.personal.garden

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenLife
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The garden is designed on a 390 by 640 board; everything scales from it. */
private const val DESIGN_W = 390f
private const val DESIGN_H = 640f

/** Fixed star positions on the design board, so the sky is the same every time: x, y, radius, twinkle offset. */
private val STARS = listOf(
    floatArrayOf(30f, 40f, 1.2f, 0f), floatArrayOf(88f, 22f, 0.9f, 0.4f), floatArrayOf(140f, 60f, 1.4f, 0.2f),
    floatArrayOf(214f, 30f, 1.0f, 0.7f), floatArrayOf(258f, 84f, 1.1f, 0.5f), floatArrayOf(362f, 140f, 1.0f, 0.9f),
    floatArrayOf(22f, 128f, 1.0f, 0.1f), floatArrayOf(190f, 118f, 0.8f, 0.6f), floatArrayOf(330f, 20f, 1.2f, 0.3f),
    floatArrayOf(110f, 170f, 0.9f, 0.8f), floatArrayOf(300f, 200f, 1.0f, 0.15f), floatArrayOf(60f, 250f, 0.8f, 0.55f)
)

/** Where fireflies hover, on the design board, and how each one drifts: x, y, speed, phase. */
private val FLIES = listOf(
    floatArrayOf(60f, 410f, 1.0f, 0f), floatArrayOf(150f, 380f, 0.8f, 0.2f), floatArrayOf(250f, 430f, 1.1f, 0.45f),
    floatArrayOf(330f, 395f, 0.9f, 0.6f), floatArrayOf(110f, 470f, 1.2f, 0.33f), floatArrayOf(290f, 480f, 0.7f, 0.8f),
    floatArrayOf(200f, 455f, 1.0f, 0.12f), floatArrayOf(30f, 440f, 0.9f, 0.7f)
)

/**
 * The painted garden behind the Personal home: sky, sun or moon, stars, three hills and the
 * fireflies. [fireflies] is how many reflections the person kept this week (at most eight show).
 * With [life] the garden lives: drifting clouds, light rays, birds, butterflies, pollen and grass
 * that bends as a gust passes. Everything reads the garden's one [time]; with [animate] off
 * (reduced motion, tests) it all holds still.
 */
@Composable
fun GardenScene(
    palette: GardenPalette,
    fireflies: Int,
    animate: Boolean,
    modifier: Modifier = Modifier,
    life: GardenLife? = null,
    time: State<Float>? = null
) {
    val clock = time ?: rememberGardenTime(animate)
    val hills = remember { HillPaths() }
    val scratch = remember { Path() }
    Canvas(modifier) {
        val t = clock.value
        val sx = size.width / DESIGN_W
        val sy = size.height / DESIGN_H
        val drift = if (life != null) 0.04f * Wind.wave(t, 26f) else 0f
        drawRect(
            Brush.verticalGradient(
                0f to palette.skyTop, (0.48f + drift) to palette.skyMid, (0.78f + drift / 2f) to palette.skyLow, 1f to palette.skyLow
            )
        )
        if (palette.stars > 0f) drawStars(palette.star, palette.stars, t, sx, sy)
        if (life != null && life.rays > 0f) drawRays(palette, life.rays, t, sx, scratch)
        drawSun(palette, sx, sy, if (life != null) 1f + 0.12f * (0.5f + 0.5f * Wind.wave(t, 6f)) else 1f)
        if (life != null) {
            drawClouds(life, t, sx, sy)
            if (life.birds > 0f) drawBirds(life, t, sx, sy, scratch)
        }
        hills.draw(this, palette, sx, sy)
        if (life != null) {
            drawGrass(life, t, sx, sy, scratch)
            if (life.motes > 0f) drawMotes(life, t, sx, sy)
            if (life.butterflies > 0f) drawButterflies(life.butterflies, t, sx, sy)
        }
        if (palette.fireflies > 0f && fireflies > 0) drawFireflies(fireflies.coerceAtMost(FLIES.size), palette.fireflies, t, sx, sy)
    }
}

private val TWO_PI = 2f * PI.toFloat()

private fun DrawScope.drawStars(colour: Color, strength: Float, t: Float, sx: Float, sy: Float) {
    STARS.forEachIndexed { i, (x, y, r, off) ->
        // Each star keeps its own time, 2.6 to 5 s, so the sky never blinks in step.
        val period = 2.6f + (i * 0.37f) % 2.4f
        val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * Wind.wave(t, period, off))
        drawCircle(colour.copy(alpha = strength * twinkle), radius = r * 1.3f * sx, center = Offset(x * sx, y * sy))
    }
}

private fun DrawScope.drawSun(p: GardenPalette, sx: Float, sy: Float, pulse: Float) {
    val c = Offset(p.sunX * size.width, p.sunY * size.height)
    val r = 32f * sx
    val glow = r * 3.2f * pulse
    drawCircle(Brush.radialGradient(listOf(p.sunGlow, Color.Transparent), center = c, radius = glow), radius = glow, center = c)
    drawCircle(p.sun, radius = r, center = c)
}

/** Long soft rays turning slowly round the sun, one turn in two minutes. */
private fun DrawScope.drawRays(p: GardenPalette, strength: Float, t: Float, sx: Float, path: Path) {
    val c = Offset(p.sunX * size.width, p.sunY * size.height)
    val reach = 300f * sx
    val brush = Brush.radialGradient(listOf(p.sunGlow.copy(alpha = strength), Color.Transparent), center = c, radius = reach)
    rotate(degrees = (t / 120f) * 360f, pivot = c) {
        for (i in 0 until 9) {
            val a = i * (TWO_PI / 9f)
            val w = 0.07f + 0.03f * (i % 3)
            path.reset()
            path.moveTo(c.x, c.y)
            path.lineTo(c.x + reach * cos(a - w), c.y + reach * sin(a - w))
            path.lineTo(c.x + reach * cos(a + w), c.y + reach * sin(a + w))
            path.close()
            drawPath(path, brush)
        }
    }
}

/** Three clouds drifting right, at their own pace (90, 120 and 140 s across). */
private fun DrawScope.drawClouds(life: GardenLife, t: Float, sx: Float, sy: Float) {
    if (life.cloudAlpha <= 0f) return
    CLOUDS.forEach { (period, phase, y, scale) ->
        val k = ((t / period + phase) % 1f + 1f) % 1f
        val x = -90f + k * (DESIGN_W + 180f)
        val colour = life.cloud.copy(alpha = life.cloudAlpha * 0.9f)
        val s = scale * sx
        val cx = x * sx
        val cy = y * sy
        drawCircle(colour, radius = 16f * s, center = Offset(cx - 18f * s, cy + 2f * s))
        drawCircle(colour, radius = 22f * s, center = Offset(cx, cy - 6f * s))
        drawCircle(colour, radius = 15f * s, center = Offset(cx + 20f * s, cy + 1f * s))
        drawRoundRect(
            colour, topLeft = Offset(cx - 34f * s, cy), size = androidx.compose.ui.geometry.Size(68f * s, 16f * s),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(8f * s)
        )
    }
}

/** Two birds crossing the sky every 28 s, wings beating twice a second. */
private fun DrawScope.drawBirds(life: GardenLife, t: Float, sx: Float, sy: Float, path: Path) {
    val stroke = Stroke(width = 1.6f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
    for (i in 0 until 2) {
        val k = ((t / 28f + i * 0.08f) % 1f + 1f) % 1f
        val x = (-40f + k * (DESIGN_W + 80f) + i * 22f) * sx
        val y = (118f + i * 12f + 8f * Wind.wave(t, 6f, i * 0.3f)) * sy
        val flap = Wind.wave(t, 0.5f, i * 0.4f)
        val span = (7f - i) * sx
        path.reset()
        path.moveTo(x - span, y - flap * 4f * sx)
        path.quadraticTo(x - span / 2f, y - 2f * sx, x, y)
        path.quadraticTo(x + span / 2f, y - 2f * sx, x + span, y - flap * 4f * sx)
        drawPath(path, life.bird.copy(alpha = 0.75f * life.birds), style = stroke)
    }
}

/** Where the front ground's top edge is at [x] on the design board. */
private fun groundY(x: Float): Float {
    val u = (x / DESIGN_W).coerceIn(0f, 1f)
    val v = 1f - u
    return v * v * v * 560f + 3f * v * v * u * 535f + 3f * v * u * u * 535f + u * u * u * 555f
}

/** Grass along the front ground: each blade sways on its own, and bends as the gust runs through. */
private fun DrawScope.drawGrass(life: GardenLife, t: Float, sx: Float, sy: Float, path: Path) {
    val colours = arrayOf(life.grassA, life.grassB, life.grassC)
    BLADES.forEach { (x, h, lean, period) ->
        val i = x.toInt()
        val baseY = groundY(x) + 3f
        val idle = Wind.swing(t, period, -3f, 3f, (i % 17) / 17f)
        val bend = idle + 8f * Wind.gust(t, x / DESIGN_W)
        val rad = bend * PI.toFloat() / 180f
        val tipX = x + lean + h * sin(rad)
        val tipY = baseY - h * cos(rad)
        path.reset()
        path.moveTo((x - 1.8f) * sx, baseY * sy)
        path.quadraticTo((x - 0.4f + lean * 0.3f) * sx, (baseY - h * 0.55f) * sy, tipX * sx, tipY * sy)
        path.quadraticTo((x + 1.2f + lean * 0.3f) * sx, (baseY - h * 0.5f) * sy, (x + 1.8f) * sx, baseY * sy)
        path.close()
        drawPath(path, colours[i % 3])
    }
}

/** Pollen rising in the sun, each mote on its own 7 to 12 s climb. */
private fun DrawScope.drawMotes(life: GardenLife, t: Float, sx: Float, sy: Float) {
    for (i in 0 until 10) {
        val period = 7f + (i * 0.53f) % 5f
        val k = ((t / period + i * 0.137f) % 1f + 1f) % 1f
        val x = (30f + i * 36f + 10f * Wind.wave(t, period / 2f, i * 0.21f)) * sx
        val y = (520f - k * 240f) * sy
        val a = life.motes * sin(PI.toFloat() * k)
        drawCircle(life.mote.copy(alpha = 0.5f * a), radius = 4.5f * sx, center = Offset(x, y))
        drawCircle(life.mote.copy(alpha = a), radius = 1.6f * sx, center = Offset(x, y))
    }
}

/** Two butterflies on loops of 15 and 19 s, wings beating every quarter second. */
private fun DrawScope.drawButterflies(strength: Float, t: Float, sx: Float, sy: Float) {
    for (i in 0 until 2) {
        val period = if (i == 0) 15f else 19f
        val a = TWO_PI * (t / period + i * 0.4f)
        val cx = (if (i == 0) 120f else 270f) + 80f * sin(a)
        val cy = (if (i == 0) 330f else 300f) + 34f * sin(2f * a + i)
        val heading = cos(a)
        val flap = 0.3f + 0.7f * abs(sin(TWO_PI * t / 0.26f + i))
        val c = Offset(cx * sx, cy * sy)
        val s = 1.1f * sx
        val wing = if (i == 0) GardenColors.WingGold else GardenColors.WingRose
        withTransform({
            rotate(degrees = 12f * heading, pivot = c)
        }) {
            for (side in intArrayOf(-1, 1)) {
                val w = 6f * s * flap
                drawOval(wing.copy(alpha = strength), topLeft = Offset(c.x + if (side < 0) -w else 0f, c.y - 6.5f * s), size = androidx.compose.ui.geometry.Size(w, 6.5f * s))
                drawOval(wing.copy(alpha = 0.85f * strength), topLeft = Offset(c.x + if (side < 0) -w * 0.75f else 0f, c.y - 0.5f * s), size = androidx.compose.ui.geometry.Size(w * 0.75f, 4.5f * s))
            }
            drawLine(GardenColors.WingVein.copy(alpha = 0.9f * strength), Offset(c.x, c.y - 5f * s), Offset(c.x, c.y + 4f * s), strokeWidth = 1.2f * s, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawFireflies(count: Int, strength: Float, t: Float, sx: Float, sy: Float) {
    for (i in 0 until count) {
        val (x, y, speed, phase) = FLIES[i]
        // Each one wanders on its own 13 to 19 s loop and blinks every 2.2 to 3.8 s.
        val wander = 13f + 6f * ((speed + phase) % 1f)
        val blink = 2.2f + 1.6f * ((phase * 7f) % 1f)
        val a = TWO_PI * (t / wander + phase)
        val c = Offset((x + 14f * sin(a)) * sx, (y - 14f * (0.5f + 0.5f * cos(a * 1.3f))) * sy)
        val glow = strength * (0.3f + 0.7f * (0.5f + 0.5f * Wind.wave(t, blink, phase)))
        drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.75f * glow), Color.Transparent), center = c, radius = 9f * sx), radius = 9f * sx, center = c)
        drawCircle(GardenColors.Ember.copy(alpha = glow), radius = 2.4f * sx, center = c)
    }
}

/** Clouds: seconds to cross, phase, height, size. */
private val CLOUDS = listOf(
    floatArrayOf(90f, 0.15f, 84f, 1.0f), floatArrayOf(120f, 0.55f, 150f, 0.75f), floatArrayOf(140f, 0.85f, 46f, 0.6f)
)

/** Grass blades along the front ground: x, height, lean, idle period (2.8 to 4.6 s). Fixed, so every garden looks the same. */
private val BLADES: List<FloatArray> = List(34) { i ->
    val x = 4f + i * 11.4f + ((i * 37) % 7) - 3f
    val h = 13f + ((i * 53) % 13)
    val lean = ((i * 29) % 11) - 5f
    val period = 2.8f + ((i * 0.61f) % 1.8f)
    floatArrayOf(x, h, lean, period)
}

/** The three hills, rebuilt only when the size changes. */
private class HillPaths {
    private var key = Offset.Zero
    private val far = Path()
    private val near = Path()
    private val ground = Path()

    fun draw(scope: DrawScope, p: GardenPalette, sx: Float, sy: Float) = with(scope) {
        val k = Offset(sx, sy)
        if (k != key) {
            key = k
            build(far, sx, sy, size.height, floatArrayOf(0f, 450f, 60f, 400f, 120f, 420f, 170f, 390f, 230f, 355f, 300f, 400f, 390f, 370f))
            build(near, sx, sy, size.height, floatArrayOf(0f, 500f, 80f, 460f, 150f, 490f, 220f, 460f, 290f, 430f, 340f, 470f, 390f, 450f))
            build(ground, sx, sy, size.height, floatArrayOf(0f, 560f, 90f, 535f, 300f, 535f, 390f, 555f))
        }
        drawPath(far, p.hillFar)
        drawPath(near, p.hillNear)
        drawPath(ground, p.ground)
    }

    /** A start point then cubic segments (control, control, end), closed down to the bottom. */
    private fun build(path: Path, sx: Float, sy: Float, bottom: Float, pts: FloatArray) {
        path.reset()
        path.moveTo(pts[0] * sx, pts[1] * sy)
        var i = 2
        while (i + 5 < pts.size) {
            path.cubicTo(pts[i] * sx, pts[i + 1] * sy, pts[i + 2] * sx, pts[i + 3] * sy, pts[i + 4] * sx, pts[i + 5] * sy)
            i += 6
        }
        path.lineTo(DESIGN_W * sx, bottom)
        path.lineTo(0f, bottom)
        path.close()
    }
}
