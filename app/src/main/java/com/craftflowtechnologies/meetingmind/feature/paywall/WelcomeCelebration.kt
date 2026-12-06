package com.craftflowtechnologies.meetingmind.feature.paywall

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** One piece of the burst: where it starts, which way it flies, and how it looks. Pure data so it can be tested. */
internal data class Spark(val angle: Float, val speed: Float, val size: Float, val spin: Float, val colorIndex: Int, val round: Boolean)

/** The burst after a purchase: [count] sparks fanned upward from the sun, the same every time for a given [seed]. */
internal fun celebrationSparks(count: Int = 70, seed: Int = 61): List<Spark> {
    val r = Random(seed)
    return List(count) {
        Spark(
            // Mostly upward: -165..-15 degrees, so the sparks rise out of the horizon and fall back.
            angle = (-165f + r.nextFloat() * 150f) * (PI.toFloat() / 180f),
            speed = 0.45f + r.nextFloat() * 0.75f,
            size = 4f + r.nextFloat() * 6f,
            spin = (r.nextFloat() - 0.5f) * 720f,
            colorIndex = r.nextInt(SparkColors.size),
            round = r.nextFloat() < 0.35f
        )
    }
}

private val SparkColors = listOf(
    PaywallColors.Sun, PaywallColors.SunCore, PaywallColors.Beacon, PaywallColors.Window,
    PaywallColors.DawnTop, PaywallColors.DawnMid, PaywallColors.OnSky
)

/**
 * Sparks thrown up from the sunrise once, then gone (about 2.6 s). Draws nothing and takes no touches, so the page under
 * it stays usable from the first frame. Skipped when the phone's animations are off.
 */
@Composable
internal fun CelebrationBurst(modifier: Modifier = Modifier, animate: Boolean = true) {
    if (!animate) return
    val sparks = remember { celebrationSparks() }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2600, easing = LinearEasing)) }
    if (t.value >= 1f) return
    Canvas(modifier.clearAndSetSemantics { }.testTag("paywall_welcome_burst")) {
        val origin = Offset(size.width / 2f, size.height * 0.62f)
        val reach = size.maxDimension * 0.75f
        val p = t.value
        // Out fast, then drift down under gravity and fade over the last 40 %.
        val travel = 1f - (1f - p) * (1f - p)
        val alpha = if (p < 0.6f) 1f else (1f - (p - 0.6f) / 0.4f).coerceIn(0f, 1f)
        sparks.forEach { s ->
            val d = reach * s.speed * travel
            val x = origin.x + cos(s.angle) * d
            val y = origin.y + sin(s.angle) * d + (p * p) * size.height * 0.35f
            val c = SparkColors[s.colorIndex].copy(alpha = alpha)
            val px = s.size.dp.toPx()
            if (s.round) drawCircle(c, radius = px / 2f, center = Offset(x, y))
            else rotate(s.spin * p, pivot = Offset(x, y)) {
                drawRect(c, topLeft = Offset(x - px / 2f, y - px / 4f), size = Size(px, px / 2f))
            }
        }
    }
}

/** The gold seal on the Welcome sky: it lands with a small bounce. */
@Composable
internal fun ProSeal(label: String, animate: Boolean = true, modifier: Modifier = Modifier) {
    val scale = remember { Animatable(if (animate) 0.4f else 1f) }
    LaunchedEffect(Unit) {
        if (animate) scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    Row(
        modifier
            .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
            .clip(MM.radius.pill)
            .background(Brush.horizontalGradient(listOf(PaywallColors.Sun, PaywallColors.Beacon, PaywallColors.Sun)))
            .border(MMSize.hairline, PaywallColors.SunCore, MM.radius.pill)
            .padding(horizontal = 14.dp, vertical = 7.dp)
            .testTag("paywall_welcome_seal"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = PaywallColors.Warm, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label.uppercase(), color = PaywallColors.TowerBase, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.2.sp)
    }
}

/** "Unlocked now": what Pro gives this person, with a tick each, and the cloud allowance when the service has said it. */
@Composable
internal fun UnlockedList(rows: List<String>, modifier: Modifier = Modifier) {
    val c = MM.colors
    Column(
        modifier.fillMaxWidth().clip(MM.radius.card).background(PaywallColors.AccentSoft).padding(MM.space.m).testTag("paywall_welcome_unlocked"),
        verticalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Text("Unlocked now", style = MM.type.bodyStrong, color = PaywallColors.AccentInk)
        rows.forEach { line ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).clip(MM.radius.pill).background(PaywallColors.Save), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = PaywallColors.OnSky, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(MM.space.s))
                Text(line, style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** The ticks on the Welcome page: the cloud allowance (only once known) and the paid things for the person's space. */
internal fun unlockedLines(outcomeRows: List<String>, audioLimitSeconds: Long?): List<String> =
    listOfNotNull(
        audioLimitSeconds?.takeIf { it >= 3600 }?.let { "${it / 3600} hours of cloud AI every month" }
    ) + outcomeRows
