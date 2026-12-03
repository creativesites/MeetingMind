package com.craftflowtechnologies.meetingmind.core.ui.mm.glow

import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawWithContent
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.ui.theme.GlowColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Glow, the AI time orb (design/ai-meter/Orb.dc.html). One glass orb of liquid light: the level is the
 * time left, the colour is how comfortable that is ([GlowMood]), and it moves only when [animate] is on.
 * Working ([working]) quickens the waves and rises bubbles. Tests pass `animate = false`: infinite
 * animations keep Compose from going idle (TESTING.md, gotcha 2).
 */
@Composable
fun GlowOrb(
    time: AiTime,
    size: Dp,
    working: Boolean,
    modifier: Modifier = Modifier,
    animate: Boolean = !rememberGlowReducedMotion(),
    showLabel: Boolean = true
) {
    val dark = MM.colors.isDark
    val mood = time.mood
    // Before the service has said (first launch, offline, own key), Glow is a calm, still, full orb marked "AI",
    // never a blank white disc.
    val liquid = mood != GlowMood.RESTING
    val still = mood == GlowMood.TESTING || mood == GlowMood.UNKNOWN
    val pulsing = animate && mood == GlowMood.NEARLY_OUT
    val moving = animate && liquid && !still
    val phase = rememberGlowPhase(moving = moving, working = working && liquid, pulsing = pulsing)
    val tint = liquidFor(mood)
    val frac = when {
        mood == GlowMood.UNKNOWN -> 1f
        liquid -> time.fractionLeft.coerceIn(0f, 1f)
        else -> 0f
    }
    val glass = if (dark) GlowColors.glassDark else GlowColors.glassLight
    val rim = if (dark) GlowColors.rimDark else GlowColors.rimLight
    val ring = if (dark) GlowColors.ringDark else GlowColors.ringLight
    val big = size >= 64.dp
    val label = time.orbLabel
    val unit = unitOf(time)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .semantics(mergeDescendants = true) { contentDescription = time.spoken }
    ) {
        Canvas(Modifier.matchParentSize()) {
            val side = this.size.minDimension
            val r = side / 2f
            val rin = r - maxOf(1f, side * 0.03f)
            val center = Offset(r, r)
            val rimWidth = maxOf(1f, side * 0.012f)

            drawCircle(color = glass, radius = rin, center = center)

            if (pulsing) {
                val alpha = 0.35f * phase.pulse
                drawCircle(color = tint.top.copy(alpha = alpha), radius = rin, center = center, style = Stroke(width = maxOf(2f, side * 0.05f)))
            }

            if (liquid) {
                drawContext.canvas.save()
                drawContext.canvas.clipPath(Path().apply { addOval(Rect(center, rin)) })
                val lambda = side / 2f
                val amp = maxOf(1.2f, side * (if (working) 0.045f else 0.03f)) * (if (still) 0f else 1f)
                val level = side * (1f - frac) + (if (frac >= 0.999f) -side * 0.05f else 0f)
                val frontShift = if (moving) phase.wave * lambda else 0f
                val backShift = if (moving) phase.back * lambda else 0f
                drawPath(
                    path = wavePath(side, level + amp * 0.6f, amp * 0.8f, lambda, backShift),
                    color = tint.top.copy(alpha = 0.45f)
                )
                drawPath(
                    path = wavePath(side, level, amp, lambda, frontShift),
                    brush = Brush.verticalGradient(listOf(tint.top, tint.bottom), startY = level - amp, endY = side)
                )
                if (working) {
                    val bubbleR = maxOf(0.8f, side * 0.022f)
                    val rise = maxOf(4f, side - level - side * 0.08f)
                    val base = side * 0.92f
                    val xs = listOf(side * 0.38f, side * 0.55f, side * 0.66f)
                    val offsets = listOf(0f, 0.35f, 0.65f)
                    xs.forEachIndexed { i, x ->
                        val t = (phase.bubble + offsets[i]) % 1f
                        drawCircle(
                            color = GlowColors.bubble.copy(alpha = 0.85f * sin(PI.toFloat() * t)),
                            radius = bubbleR,
                            center = Offset(x, base - t * rise)
                        )
                    }
                }
                drawContext.canvas.restore()
            }

            if (mood == GlowMood.RESTING) {
                val dash = maxOf(2f, side * 0.04f)
                drawCircle(
                    color = ring, radius = rin, center = center,
                    style = Stroke(width = maxOf(1f, side * 0.015f), pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)))
                )
            }
            if (mood == GlowMood.UNKNOWN) {
                drawCircle(color = ring, radius = rin, center = center, style = Stroke(width = maxOf(1f, side * 0.015f)))
            }

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.75f), Color.Transparent),
                    center = Offset(side * 0.32f, side * 0.26f),
                    radius = side * 0.4f
                ),
                radius = rin,
                center = center
            )
            drawCircle(color = rim, radius = rin, center = center, style = Stroke(width = rimWidth))
        }

        if (showLabel && (label.isNotEmpty() || (big && unit.isNotEmpty()))) {
            val fs = (size.value * (if (big) 0.27f else 0.4f)).sp
            val labelBlock: @Composable (Color) -> Unit = { color ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (label.isNotEmpty()) {
                        Text(
                            text = label,
                            style = MM.type.display.copy(fontSize = fs, lineHeight = fs, color = color, textAlign = TextAlign.Center)
                        )
                    }
                    if (big && unit.isNotEmpty()) {
                        Text(
                            text = unit,
                            style = MM.type.caption.copy(fontSize = (size.value * 0.085f).sp, color = color.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                        )
                    }
                }
            }
            // The label is written twice and split at the water line: dry ink above it, light ink in the liquid,
            // so the number reads at every level, like text seen through water.
            val dryInk = when {
                !liquid -> if (dark) GlowColors.inkEmptyDark else GlowColors.inkEmptyLight
                else -> if (dark) GlowColors.inkDark else GlowColors.inkLight
            }
            val fullyWet = mood == GlowMood.TESTING || mood == GlowMood.PRO && frac > 0.95f
            if (!liquid) {
                labelBlock(dryInk)
            } else if (fullyWet) {
                labelBlock(GlowColors.inkOnLiquid)
            } else {
                Box(Modifier.matchParentSize(), contentAlignment = Alignment.Center) { labelBlock(dryInk) }
                Box(
                    Modifier.matchParentSize().drawWithContent {
                        val level = this.size.minDimension * (1f - frac)
                        clipRect(top = level) { this@drawWithContent.drawContent() }
                    },
                    contentAlignment = Alignment.Center
                ) { labelBlock(GlowColors.inkOnLiquid) }
            }
        }
    }
}

/** The orb's phases, each a 0..1 loop (or a constant when the orb is still). */
private class GlowPhase(val wave: Float, val back: Float, val bubble: Float, val pulse: Float)

@Composable
private fun rememberGlowPhase(moving: Boolean, working: Boolean, pulsing: Boolean): GlowPhase {
    // No infinite transition unless something moves: it would keep Compose from going idle.
    if (!moving && !pulsing) return GlowPhase(wave = 0f, back = 0f, bubble = 0f, pulse = 0.8f)
    val transition = rememberInfiniteTransition(label = "glow")
    val wave = transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (working) 1400 else 3600, easing = LinearEasing)), label = "glow wave"
    )
    val back = transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(if (working) 2200 else 5500, easing = LinearEasing)), label = "glow back"
    )
    val bubble = transition.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing)), label = "glow bubble"
    )
    val pulse = transition.animateFloat(
        0.55f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "glow pulse"
    )
    return GlowPhase(wave.value, back.value, bubble.value, pulse.value)
}

/** One sine-edged liquid surface from [level] down to the bottom of the orb, shifted by [shift] px. */
private fun wavePath(side: Float, level: Float, amp: Float, lambda: Float, shift: Float): Path {
    val path = Path()
    val start = -lambda
    val end = side + lambda
    val bottom = side + 4f
    fun y(x: Float): Float = level + amp * sin((2.0 * PI * (x + shift) / lambda)).toFloat()
    path.moveTo(start, y(start))
    var x = start + WAVE_STEP
    while (x <= end) {
        path.lineTo(x, y(x))
        x += WAVE_STEP
    }
    path.lineTo(end, bottom)
    path.lineTo(start, bottom)
    path.close()
    return path
}

private const val WAVE_STEP = 3f

private fun liquidFor(mood: GlowMood): GlowColors.Liquid = when (mood) {
    GlowMood.PRO -> GlowColors.indigo
    GlowMood.TESTING -> GlowColors.gold
    GlowMood.NEARLY_OUT -> GlowColors.coral
    GlowMood.LOW -> GlowColors.amber
    else -> GlowColors.teal
}

/** The line under the number: minutes, hours, the refill date, or nothing. */
internal fun unitOf(time: AiTime): String = when (time.mood) {
    GlowMood.PRO -> "left"
    GlowMood.RESTING -> glowRefillDate(time.refillsAtMs)?.let { "till $it" } ?: "till refill"
    GlowMood.UNKNOWN, GlowMood.TESTING -> ""
    else -> "min left"
}

/** "1 Jan" for [ms] in the phone's locale, or null when unknown. */
internal fun glowRefillDate(ms: Long): String? =
    if (ms <= 0L) null else SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(ms))

/**
 * Whether the orb should hold still. The companion's override wins (screenshot tests set it), then the
 * system animator scale: 0 is the "remove animations" setting.
 */
@Composable
fun rememberGlowReducedMotion(): Boolean {
    val forced = LocalCompanionReducedMotion.current
    if (forced != null) return forced
    val context = LocalContext.current
    return remember(context) {
        runCatching { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
            .getOrDefault(false)
    }
}
