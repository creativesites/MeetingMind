package com.craftflowtechnologies.meetingmind.feature.paywall

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * The paywall's painted sky (design/paywall): a dusk sky, or the same skyline at sunrise after a purchase. One tower per
 * recording the person kept, grown in on open; the latest carries a pulsing beacon. Stars twinkle. Under reduced motion
 * the towers still grow (a short, one-off move) but nothing keeps animating.
 */
@Composable
internal fun PaywallSky(
    heights: List<Int>,
    dawn: Boolean,
    height: Dp,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reduced = LocalCompanionReducedMotion.current == true || MM.motion.reduced
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val grow by animateFloatAsState(if (started) 1f else 0f, MM.motion.enter(), label = "paywall-towers")
    val twinkle = if (reduced) 0f else {
        val transition = rememberInfiniteTransition(label = "paywall-sky")
        transition.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(durationMillis = 3200, easing = LinearEasing)),
            label = "paywall-twinkle"
        ).value
    }

    Box(modifier.fillMaxWidth().height(height)) {
        Canvas(Modifier.matchParentSize()) {
            drawSky(dawn)
            drawStars(twinkle, reduced)
            drawTowers(heights, grow, dawn, twinkle, reduced)
        }
        content()
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSky(dawn: Boolean) {
    val colors = if (dawn) {
        listOf(PaywallColors.DawnTop, PaywallColors.DawnMid, PaywallColors.DawnLow)
    } else {
        listOf(PaywallColors.SkyTop, PaywallColors.SkyMid, PaywallColors.SkyDusk, PaywallColors.SkyGlow, PaywallColors.Horizon)
    }
    drawRect(Brush.verticalGradient(colors, startY = 0f, endY = size.height))
    if (dawn) {
        // The sun, low over the skyline.
        val center = Offset(size.width * 0.5f, size.height * 0.86f)
        drawCircle(Brush.radialGradient(listOf(PaywallColors.Sun, androidx.compose.ui.graphics.Color.Transparent), center = center, radius = size.width * 0.5f), radius = size.width * 0.5f, center = center)
        drawCircle(PaywallColors.SunCore, radius = size.width * 0.08f, center = center)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStars(twinkle: Float, reduced: Boolean) {
    // Fixed positions from the design (the same stars every time); only the brightness moves.
    for (i in 0 until STAR_COUNT) {
        val x = ((i * 97 + 31) % 400) / 400f * size.width
        val y = ((i * 53 + 17) % 170) / 170f * size.height * 0.62f + 6.dp.toPx()
        val alpha = if (reduced) 0.6f else 0.25f + 0.65f * (0.5f + 0.5f * sin(2.0 * PI * (twinkle + i * 0.07)).toFloat())
        drawCircle(PaywallColors.OnSky.copy(alpha = alpha), radius = 1.dp.toPx(), center = Offset(x, y))
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTowers(
    heights: List<Int>,
    grow: Float,
    dawn: Boolean,
    twinkle: Float,
    reduced: Boolean
) {
    val base = size.height
    // The skyline sits in the bottom 120 dp, like the design; the sheet covers its foot.
    if (heights.isEmpty()) {
        // No recordings yet: a small empty skyline, a line of ground with the first tower still to come.
        drawRect(PaywallColors.OnSky.copy(alpha = 0.35f), topLeft = Offset(0f, base - 2.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
        return
    }
    val n = heights.size
    val gap = 6.dp.toPx()
    val slot = min(44.dp.toPx(), (size.width - 24.dp.toPx() - gap * (n - 1)) / n)
    val total = slot * n + gap * (n - 1)
    val start = (size.width - total) / 2f
    val corner = CornerRadius(6.dp.toPx())
    heights.forEachIndexed { i, hDp ->
        // Staggered growth: each tower starts a little after the one before it.
        val p = (grow * (1f + 0.06f * n) - i * 0.06f).coerceIn(0f, 1f)
        val h = hDp.dp.toPx() * p
        if (h <= 0f) return@forEachIndexed
        val left = start + i * (slot + gap)
        val latest = i == n - 1
        val top = base - h
        val body = if (latest) PaywallColors.TowerLit else PaywallColors.Tower
        drawRoundRect(
            Brush.verticalGradient(listOf(body, PaywallColors.TowerBase), startY = top, endY = base),
            topLeft = Offset(left, top), size = Size(slot, h), cornerRadius = corner
        )
        // Lit windows: rows of short bars, as in the design.
        val windowAlpha = if (dawn || latest) 0.95f else 0.6f
        var y = top + 8.dp.toPx()
        val barWidth = max(6.dp.toPx(), slot - 12.dp.toPx())
        while (y < base - 6.dp.toPx()) {
            drawRect(PaywallColors.Window.copy(alpha = windowAlpha), topLeft = Offset(left + (slot - barWidth) / 2f, y), size = Size(barWidth, 3.dp.toPx()))
            y += 10.dp.toPx()
        }
        if (latest && !dawn) {
            val pulse = if (reduced) 1f else 0.35f + 0.65f * (0.5f + 0.5f * sin(2.0 * PI * twinkle).toFloat())
            val beacon = Offset(left + slot / 2f, top - 8.dp.toPx())
            drawCircle(PaywallColors.Beacon.copy(alpha = 0.35f * pulse), radius = 8.dp.toPx() * pulse, center = beacon)
            drawCircle(PaywallColors.Beacon.copy(alpha = pulse), radius = 3.5.dp.toPx(), center = beacon)
        }
    }
    drawRect(PaywallColors.OnSky.copy(alpha = 0.35f), topLeft = Offset(0f, base - 2.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
}

private const val STAR_COUNT = 14
