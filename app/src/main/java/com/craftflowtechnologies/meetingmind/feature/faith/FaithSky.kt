package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Wind
import com.craftflowtechnologies.meetingmind.ui.theme.FaithSkyPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Faith's sky over the hills: the sun with slow rays (or the moon and stars at night), drifting
 * clouds, a few birds, motes of light, three lavender hills and the week's seven lamps along the
 * near one. Everything that moves reads [time] in the draw phase, so a frame never recomposes.
 *
 * [week] lights a lamp for each kept day; the last one is today and wears a ring. An empty week
 * draws no lamps. [bottomInset] is how much of the foot the sheet covers.
 */
@Composable
internal fun FaithSky(
    palette: FaithSkyPalette,
    week: List<WeekDay>,
    time: State<Float>,
    modifier: Modifier = Modifier,
    bottomInset: Float = 28f
) {
    Canvas(modifier) {
        val t = time.value
        val p = palette
        drawRect(Brush.verticalGradient(0f to p.top, 0.55f to p.mid, 1f to p.low))
        if (p.stars) stars(p, t)
        if (p.sun) sun(p, t) else moon(p)
        clouds(p, t)
        if (p.birds) birds(p, t)
        motes(p, t)
        val foot = size.height - bottomInset.dp.toPx()
        hills(p, foot)
        if (week.isNotEmpty()) lamps(p, week, foot, t)
    }
}

/** Where the near hill's crest is at [x], with the scene's foot at [foot]. */
private fun DrawScope.nearCrest(x: Float, foot: Float): Float {
    val w = size.width
    val k = x / w
    return foot - 46.dp.toPx() - 12.dp.toPx() * sin(PI.toFloat() * k) + 5.dp.toPx() * sin(2.4f * PI.toFloat() * k + 0.6f)
}

private fun DrawScope.sun(p: FaithSkyPalette, t: Float) {
    val c = Offset(size.width * p.orbX, size.height * p.orbY)
    val pulse = 1f + 0.06f * Wind.wave(t, 6f)
    drawCircle(Brush.radialGradient(listOf(p.sunGlow.copy(alpha = 0.55f), p.sunGlow.copy(alpha = 0f)), c, 110.dp.toPx() * pulse), 110.dp.toPx() * pulse, c)
    if (p.rayAlpha > 0f) {
        rotate(t / 120f * 360f, c) {
            val long = 170.dp.toPx()
            val half = 0.045f
            for (i in 0 until 12) {
                val a = (i / 12f) * 2f * PI.toFloat()
                val path = Path().apply {
                    moveTo(c.x, c.y)
                    lineTo(c.x + long * cos(a - half), c.y + long * sin(a - half))
                    lineTo(c.x + long * cos(a + half), c.y + long * sin(a + half))
                    close()
                }
                drawPath(path, Brush.radialGradient(listOf(p.ray.copy(alpha = p.rayAlpha * 0.5f), p.ray.copy(alpha = 0f)), c, long))
            }
        }
    }
    drawCircle(p.sunDisc, 26.dp.toPx(), c)
    drawCircle(p.sunGlow.copy(alpha = 0.35f), 26.dp.toPx(), c, style = Stroke(3.dp.toPx()))
}

private fun DrawScope.moon(p: FaithSkyPalette) {
    val c = Offset(size.width * p.orbX, size.height * p.orbY * 0.6f)
    val r = 22.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(p.moon.copy(alpha = 0.35f), p.moon.copy(alpha = 0f)), c, r * 4f), r * 4f, c)
    // A crescent: the moon with a disc cut away, so the sky shows through whatever its colour.
    val cut = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c + Offset(r * 0.55f, -r * 0.3f), r * 0.92f)) }
    clipPath(cut, androidx.compose.ui.graphics.ClipOp.Difference) { drawCircle(p.moon, r, c) }
}

private fun DrawScope.stars(p: FaithSkyPalette, t: Float) {
    val w = size.width
    val h = size.height * 0.55f
    for (i in 0 until 34) {
        // A fixed scatter: the same sky every night.
        val x = ((i * 0.6180339f) % 1f) * w
        val y = ((i * 0.3819660f + 0.13f * (i % 3)) % 1f) * h
        val twinkle = 0.45f + 0.55f * (0.5f + 0.5f * Wind.wave(t, 3.2f + (i % 5) * 0.7f, i * 0.17f))
        val r = (if (i % 7 == 0) 1.8f else 1.1f).dp.toPx()
        drawCircle(p.star.copy(alpha = 0.85f * twinkle), r, Offset(x, y))
    }
}

private fun DrawScope.clouds(p: FaithSkyPalette, t: Float) {
    val w = size.width
    val span = w + 240.dp.toPx()
    listOf(Triple(0.10f, 0.16f, 6f), Triple(0.55f, 0.30f, 4f), Triple(0.85f, 0.10f, 5f)).forEach { (start, y, speed) ->
        val x = ((start * span + t * speed.dp.toPx()) % span) - 120.dp.toPx()
        val cy = size.height * y
        val colour = p.cloud.copy(alpha = p.cloudAlpha)
        drawOval(colour, Offset(x, cy), Size(92.dp.toPx(), 22.dp.toPx()))
        drawOval(colour, Offset(x + 18.dp.toPx(), cy - 12.dp.toPx()), Size(44.dp.toPx(), 28.dp.toPx()))
        drawOval(colour, Offset(x + 44.dp.toPx(), cy - 8.dp.toPx()), Size(38.dp.toPx(), 22.dp.toPx()))
    }
}

private fun DrawScope.birds(p: FaithSkyPalette, t: Float) {
    val w = size.width
    val span = w + 120.dp.toPx()
    for (i in 0 until 3) {
        val x = ((0.2f + i * 0.13f) * span + t * 9.dp.toPx()) % span - 60.dp.toPx()
        val y = size.height * (0.20f + i * 0.035f) + 4.dp.toPx() * Wind.wave(t, 5f, i * 0.3f)
        val flap = 3.dp.toPx() * (0.5f + 0.5f * Wind.wave(t, 0.9f, i * 0.25f))
        val s = (7 - i).dp.toPx()
        val path = Path().apply {
            moveTo(x - s, y - flap)
            quadraticTo(x - s / 2, y - flap / 2, x, y)
            quadraticTo(x + s / 2, y - flap / 2, x + s, y - flap)
        }
        drawPath(path, p.bird.copy(alpha = 0.55f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
    }
}

private fun DrawScope.motes(p: FaithSkyPalette, t: Float) {
    val w = size.width
    val h = size.height
    for (i in 0 until 10) {
        val baseX = ((i * 0.381966f + 0.07f) % 1f) * w
        val rise = ((t * 6.dp.toPx() + i * 37.dp.toPx()) % (h * 0.5f))
        val y = h * 0.78f - rise
        val x = baseX + 8.dp.toPx() * Wind.wave(t, 7f, i * 0.11f)
        val fade = 1f - rise / (h * 0.5f)
        drawCircle(p.mote.copy(alpha = 0.55f * fade), 1.6.dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.hills(p: FaithSkyPalette, foot: Float) {
    val w = size.width
    val h = size.height
    fun hill(colour: androidx.compose.ui.graphics.Color, crest: (Float) -> Float) {
        val path = Path().apply {
            moveTo(0f, h)
            var x = 0f
            val step = w / 24f
            lineTo(0f, crest(0f))
            while (x <= w) { lineTo(x, crest(x)); x += step }
            lineTo(w, crest(w))
            lineTo(w, h)
            close()
        }
        drawPath(path, colour)
    }
    val pi = PI.toFloat()
    hill(p.hillFar) { x -> foot - 112.dp.toPx() + 20.dp.toPx() * cos(2f * pi * (x / w) * 0.9f + 0.4f) }
    hill(p.hillMid) { x -> foot - 80.dp.toPx() + 14.dp.toPx() * cos(2f * pi * (x / w) * 1.1f + 2.2f) }
    hill(p.hillNear) { x -> nearCrest(x, foot) }
}

/** The week's lamps along the near hill: lit gold for a kept day; today's wears a ring. */
private fun DrawScope.lamps(p: FaithSkyPalette, week: List<WeekDay>, foot: Float, t: Float) {
    val w = size.width
    val n = week.size
    val margin = 34.dp.toPx()
    week.forEachIndexed { i, day ->
        val x = margin + (w - 2 * margin) * (if (n == 1) 0.5f else i / (n - 1f))
        val base = nearCrest(x, foot) + 4.dp.toPx()
        val top = base - 26.dp.toPx()
        drawLine(p.lampStem, Offset(x, base), Offset(x, top), 2.dp.toPx(), StrokeCap.Round)
        val head = Offset(x, top - 6.dp.toPx())
        if (day.kept) {
            val flicker = 1f + 0.08f * Wind.wave(t, 2.3f, i * 0.19f)
            drawCircle(Brush.radialGradient(listOf(p.lampGlow.copy(alpha = 0.7f), p.lampGlow.copy(alpha = 0f)), head, 20.dp.toPx() * flicker), 20.dp.toPx() * flicker, head)
            drawCircle(p.lampCore, 6.dp.toPx(), head)
        } else {
            drawCircle(p.lampStem.copy(alpha = 0.35f), 5.dp.toPx(), head)
            drawCircle(p.lampStem, 5.dp.toPx(), head, style = Stroke(1.5.dp.toPx()))
        }
        if (i == n - 1) drawCircle(p.lampRing, 11.dp.toPx(), head, style = Stroke(1.6.dp.toPx()))
    }
}
