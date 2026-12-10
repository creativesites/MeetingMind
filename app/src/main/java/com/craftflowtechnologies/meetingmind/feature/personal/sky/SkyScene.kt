package com.craftflowtechnologies.meetingmind.feature.personal.sky

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * The night around the stars: the Milky Way's haze, a crescent moon, now and then a shooting star,
 * and the garden's hills on the horizon, so the sky sits over the same garden as the rest of Personal.
 * Pure drawing: [t] is a 0..1 clock (fixed when motion is off), so screenshots stay the same.
 */
internal object SkyScene {

    /** A soft diagonal band of light across the upper sky. */
    fun DrawScope.milkyWay(p: GardenPalette) {
        if (!p.darkScene) return
        val w = size.width
        val h = size.height
        rotate(-24f, Offset(w * 0.5f, h * 0.3f)) {
            val band = Size(w * 1.6f, h * 0.16f)
            val top = Offset(-w * 0.3f, h * 0.24f)
            drawOval(
                Brush.verticalGradient(
                    0f to Color.Transparent, 0.5f to GardenColors.MilkyWay, 1f to Color.Transparent,
                    startY = top.y, endY = top.y + band.height
                ),
                topLeft = top, size = band
            )
            // A brighter core, thinner.
            val core = Size(w * 1.2f, h * 0.05f)
            val coreTop = Offset(-w * 0.1f, h * 0.295f)
            drawOval(
                Brush.verticalGradient(0f to Color.Transparent, 0.5f to GardenColors.MilkyWay, 1f to Color.Transparent, startY = coreTop.y, endY = coreTop.y + core.height),
                topLeft = coreTop, size = core
            )
        }
    }

    /** A crescent moon near the top right, with a faint glow that breathes with [t]. */
    fun DrawScope.moon(p: GardenPalette, t: Float) {
        val r = size.minDimension * 0.045f
        val c = Offset(size.width * 0.7f, size.height * 0.045f)
        val breathe = 0.85f + 0.15f * sin(2f * PI.toFloat() * t)
        drawCircle(Brush.radialGradient(listOf(GardenColors.MoonGlow, Color.Transparent), center = c, radius = r * 3.4f), radius = r * 3.4f * breathe, center = c)
        // The crescent: a full disc with a second disc cut out of it, in its own layer.
        drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(c.x - r * 1.2f, c.y - r * 1.2f, c.x + r * 1.2f, c.y + r * 1.2f), androidx.compose.ui.graphics.Paint())
        drawCircle(if (p.darkScene) GardenColors.Moon else GardenColors.GoldSoft, radius = r, center = c)
        drawCircle(Color.Black, radius = r * 0.86f, center = c + Offset(r * 0.42f, -r * 0.22f), blendMode = BlendMode.Clear)
        drawContext.canvas.restore()
    }

    /**
     * A shooting star: once per cycle of [t], for the first fifth of it, a short streak runs down and
     * to the left across the upper sky, then the sky is still again.
     */
    fun DrawScope.shootingStar(t: Float) {
        val window = 0.18f
        if (t > window) return
        val k = t / window
        val start = Offset(size.width * 0.78f, size.height * 0.06f)
        val travel = Offset(-size.width * 0.42f, size.height * 0.16f)
        val head = start + travel * k
        val tail = head - travel * 0.28f
        val alpha = sin(PI.toFloat() * k)
        drawLine(
            Brush.linearGradient(listOf(Color.Transparent, GardenColors.Star.copy(alpha = 0.9f * alpha)), start = tail, end = head),
            tail, head, strokeWidth = size.minDimension * 0.006f, cap = StrokeCap.Round
        )
        drawCircle(GardenColors.Star.copy(alpha = alpha), radius = size.minDimension * 0.005f, center = head)
    }

    /** The garden at the foot of the sky: two soft hills, darker in front. */
    fun DrawScope.horizon(p: GardenPalette) {
        val w = size.width
        val h = size.height
        val far = Path().apply {
            moveTo(0f, h * 0.9f)
            cubicTo(w * 0.22f, h * 0.84f, w * 0.42f, h * 0.88f, w * 0.6f, h * 0.86f)
            cubicTo(w * 0.78f, h * 0.84f, w * 0.9f, h * 0.87f, w, h * 0.85f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(far, p.hillFar)
        val near = Path().apply {
            moveTo(0f, h * 0.95f)
            cubicTo(w * 0.3f, h * 0.91f, w * 0.55f, h * 0.97f, w, h * 0.92f)
            lineTo(w, h); lineTo(0f, h); close()
        }
        drawPath(near, p.hillNear)
    }
}
