package com.craftflowtechnologies.meetingmind.feature.personal.lantern

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Wind
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.LanternPalette
import kotlin.math.PI
import kotlin.math.sin

/** How the lantern burns this frame. */
class LanternFlame {
    /** Garden time, seconds. */
    var t = 0f
    /** Smoothed voice level, 0 to 1. */
    var level = 0f
    /** Burning (false: a small pilot flame, before the microphone starts). */
    var lit = true
    /** Someone is speaking: a quick flicker, a brighter glow, motes rising. */
    var listening = false
    /** 0 to 1: the flame has left the lantern (it is rising to the sky). */
    var gone = 0f
    var animate = true
}

/**
 * A small glass lantern centred on [c], [h] tall: a handle, a cap, the glass with a flame inside
 * and a base. The flame breathes slowly at rest; while someone speaks it flickers every half
 * second, swells with their voice, and five motes rise from the cap.
 */
fun DrawScope.drawLantern(c: Offset, h: Float, p: LanternPalette, f: LanternFlame, path: Path) {
    val w = h * 0.5f
    val glassTop = c.y - h * 0.28f
    val glassBottom = c.y + h * 0.3f
    val metal = GardenColors.GoldDeep
    val line = Stroke(width = h * 0.018f, cap = StrokeCap.Round)

    // The glow on the room around it.
    val voice = if (f.listening) f.level else 0f
    val breath = if (f.animate) 0.5f + 0.5f * Wind.wave(f.t, if (f.listening) 0.5f else 3.2f) else 0.5f
    val glowR = h * (1.05f + 0.35f * voice + 0.06f * breath) * (1f - 0.6f * f.gone)
    val glowA = (if (!f.lit) 0.25f else if (f.listening) 0.5f + 0.3f * voice else 0.4f) * (1f - 0.7f * f.gone)
    drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = glowA), Color.Transparent), center = c, radius = glowR), radius = glowR, center = c)

    // Handle and cap.
    path.reset()
    path.moveTo(c.x - w * 0.28f, glassTop - h * 0.1f)
    path.cubicTo(c.x - w * 0.3f, glassTop - h * 0.36f, c.x + w * 0.3f, glassTop - h * 0.36f, c.x + w * 0.28f, glassTop - h * 0.1f)
    drawPath(path, metal, style = line)
    path.reset()
    path.moveTo(c.x - w * 0.62f, glassTop)
    path.lineTo(c.x - w * 0.34f, glassTop - h * 0.1f)
    path.lineTo(c.x + w * 0.34f, glassTop - h * 0.1f)
    path.lineTo(c.x + w * 0.62f, glassTop)
    path.close()
    drawPath(path, metal)

    // The glass, lit from within.
    val glassSize = Size(w, glassBottom - glassTop)
    val glassAt = Offset(c.x - w / 2f, glassTop)
    drawRoundRect(
        Brush.verticalGradient(listOf(GardenColors.Ember.copy(alpha = 0.1f + 0.22f * glowA), GardenColors.EmberGlow.copy(alpha = 0.06f + 0.3f * glowA)), startY = glassTop, endY = glassBottom),
        topLeft = glassAt, size = glassSize, cornerRadius = CornerRadius(w * 0.18f)
    )
    drawRoundRect(p.line, topLeft = glassAt, size = glassSize, cornerRadius = CornerRadius(w * 0.18f), style = Stroke(width = h * 0.01f))
    drawLine(metal.copy(alpha = 0.7f), Offset(c.x - w / 2f, c.y), Offset(c.x + w / 2f, c.y), strokeWidth = h * 0.006f)

    // The flame.
    if (f.gone < 1f) {
        val base = Offset(c.x, glassBottom - h * 0.08f)
        val size = (if (!f.lit) 0.45f else 0.75f + 0.35f * voice) * (1f - f.gone)
        val flicker = if (f.animate && f.listening) 1f + 0.07f * Wind.wave(f.t, 0.5f) + 0.04f * Wind.wave(f.t, 0.23f, 0.3f)
        else if (f.animate) 1f + 0.03f * Wind.wave(f.t, 3.2f) else 1f
        val fh = h * 0.3f * size * flicker
        val fw = h * 0.1f * size * (2f - flicker)
        val lean = if (f.animate) fw * 0.25f * Wind.wave(f.t, if (f.listening) 0.7f else 4f, 0.1f) else 0f
        path.reset()
        path.moveTo(base.x, base.y)
        path.cubicTo(base.x - fw, base.y - fh * 0.1f, base.x - fw * 0.8f, base.y - fh * 0.6f, base.x + lean, base.y - fh)
        path.cubicTo(base.x + fw * 0.8f, base.y - fh * 0.6f, base.x + fw, base.y - fh * 0.1f, base.x, base.y)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(GardenColors.Ember, GardenColors.Gold, GardenColors.GoldDeep), startY = base.y - fh, endY = base.y))
        drawCircle(GardenColors.Ember.copy(alpha = 0.85f), radius = fw * 0.42f, center = Offset(base.x + lean * 0.2f, base.y - fh * 0.28f))
    }

    // The base.
    drawRoundRect(metal, topLeft = Offset(c.x - w * 0.6f, glassBottom), size = Size(w * 1.2f, h * 0.06f), cornerRadius = CornerRadius(h * 0.02f))

    // Motes rising from the cap while someone speaks.
    if (f.listening && f.animate && f.gone == 0f) {
        for (i in 0 until 5) {
            val period = 2.2f + i * 0.31f
            val k = ((f.t / period + i * 0.21f) % 1f + 1f) % 1f
            val x = c.x + w * 0.35f * sin(2f * PI.toFloat() * (i * 0.27f + k * 0.6f))
            val y = glassTop - h * 0.12f - k * h * 0.55f
            drawCircle(GardenColors.Ember.copy(alpha = (1f - k) * (0.5f + 0.5f * voice)), radius = h * 0.011f, center = Offset(x, y))
        }
    }
}

/**
 * The keep: the flame rises out of the lantern as a light ([rise], 0 to 1 over 2.2 s) and becomes
 * a new star ([born], 0 to 1 over 2.1 s) joined to the constellation already in the sky.
 */
fun DrawScope.drawKeptLight(from: Offset, star: Offset, rise: Float, born: Float, sky: List<Offset>, starColour: Color) {
    // The constellation already there, faint.
    sky.forEach { drawCircle(starColour.copy(alpha = 0.55f), radius = 2.2f * density, center = it) }
    for (i in 1 until sky.size) drawLine(GardenColors.GoldDeep.copy(alpha = 0.35f), sky[i - 1], sky[i], strokeWidth = 1.2f * density)
    if (rise > 0f && born < 1f) {
        val k = 1f - (1f - rise) * (1f - rise)
        val x = from.x + (star.x - from.x) * k + 18f * density * sin(rise * PI.toFloat() * 2f)
        val y = from.y + (star.y - from.y) * k
        val c = Offset(x, y)
        val r = 10f * density * (1f - 0.4f * born)
        drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.7f), Color.Transparent), center = c, radius = r * 3f), radius = r * 3f, center = c)
        drawCircle(GardenColors.Ember, radius = r * 0.45f, center = c)
    }
    if (born > 0f) {
        val last = sky.lastOrNull()
        if (last != null) {
            val e = Offset(last.x + (star.x - last.x) * born, last.y + (star.y - last.y) * born)
            drawLine(GardenColors.Gold.copy(alpha = 0.8f), last, e, strokeWidth = 1.4f * density)
        }
        val pop = if (born < 0.4f) born / 0.4f * 1.4f else 1.4f - 0.4f * ((born - 0.4f) / 0.6f)
        drawCircle(Brush.radialGradient(listOf(GardenColors.Gold.copy(alpha = 0.5f), Color.Transparent), center = star, radius = 18f * density * pop), radius = 18f * density * pop, center = star)
        drawCircle(GardenColors.Gold, radius = 4f * density * pop, center = star)
        val ray = 12f * density * pop
        drawLine(GardenColors.Ember.copy(alpha = 0.8f), Offset(star.x - ray, star.y), Offset(star.x + ray, star.y), strokeWidth = 1f * density)
        drawLine(GardenColors.Ember.copy(alpha = 0.8f), Offset(star.x, star.y - ray), Offset(star.x, star.y + ray), strokeWidth = 1f * density)
    }
}
