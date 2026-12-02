package com.craftflowtechnologies.meetingmind.feature.personal.garden

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionGarden
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenLife
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** The planting, start to finish, seconds. The card arrives at [CardAt]. */
const val PlantingSeconds = 5.2f
private const val CardAt = 4.4f
private const val ZuriJoyAt = 4f

/**
 * After "Plant it": the packet tips, the seed arcs into the soil, roots reach down, the stem rises
 * and two first leaves open in a shaft of light, and Zuri is pleased. Then a card says what comes
 * next. A tap skips to the end; with [animate] off it opens at the end.
 */
@Composable
fun PlantingCeremony(
    title: String,
    palette: GardenPalette,
    life: GardenLife,
    animate: Boolean,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val clock = remember { Animatable(if (animate) 0f else PlantingSeconds) }
    LaunchedEffect(animate) {
        if (!animate) return@LaunchedEffect
        clock.animateTo(PlantingSeconds, tween((PlantingSeconds * 1000).toInt(), easing = LinearEasing))
    }
    val garden = rememberGardenTime(animate)
    val t = remember { derivedStateOf { clock.value } }
    val scope = rememberCoroutineScope()
    PlantingScene(title, palette, life, animate, t, garden, onDone, onSkip = { scope.launch { clock.snapTo(PlantingSeconds) } }, modifier = modifier)
}

@Composable
private fun PlantingScene(
    title: String,
    palette: GardenPalette,
    life: GardenLife,
    animate: Boolean,
    t: State<Float>,
    garden: State<Float>,
    onDone: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier
) {
    val joy by remember { derivedStateOf { t.value >= ZuriJoyAt } }
    val card by remember { derivedStateOf { t.value >= CardAt } }
    Box(
        modifier.fillMaxSize()
            // A tap anywhere skips to the end. A plain gesture, so the card keeps its own semantics.
            .pointerInput(Unit) { detectTapGestures { onSkip() } }
            .testTag("personal_planting")
    ) {
        GardenScene(palette, fireflies = 3, animate = animate, life = life, time = garden, modifier = Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) { drawPlanting(t.value, palette) }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 18.dp, bottom = 40.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (joy) Text(
                stringResource(R.string.planting_zuri), color = life.bubbleInk, fontFamily = InterFamily, fontSize = 12.sp,
                modifier = Modifier.widthIn(max = 160.dp).clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                    .background(life.bubble).padding(horizontal = 12.dp, vertical = 9.dp)
            )
            CompositionLocalProvider(LocalCompanionGarden provides true) {
                ZuriSlot(
                    page = CompanionPage.HOME, size = 64.dp,
                    state = if (joy) CompanionState.CELEBRATING else CompanionState.CURIOUS,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        if (card) PlantedCard(title, palette, onDone, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun PlantedCard(title: String, p: GardenPalette, onDone: () -> Unit, modifier: Modifier) {
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, tween(520)) }
    Column(
        modifier.navigationBarsPadding().padding(16.dp).fillMaxWidth()
            .graphicsLayer { translationY = (1f - enter.value) * 60.dp.toPx(); alpha = enter.value }
            .clip(RoundedCornerShape(28.dp)).background(p.glass).border(1.dp, p.glassLine, RoundedCornerShape(28.dp))
            .padding(20.dp)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .testTag("personal_planted_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(stringResource(R.string.planting_card_kicker), color = p.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp)
        Text(title, color = p.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, textAlign = TextAlign.Center)
        Text(stringResource(R.string.planting_card_line), color = p.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
        Box(
            Modifier.padding(top = 6.dp).heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(GardenColors.Gold)
                .clickable(role = Role.Button, onClick = onDone).padding(horizontal = 22.dp).testTag("personal_planted_done"),
            contentAlignment = Alignment.Center
        ) { Text(stringResource(R.string.planting_back), color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
    }
}

/** 0 before [start], 1 after [start] + [length], linear between. */
private fun span(t: Float, start: Float, length: Float): Float = ((t - start) / length).coerceIn(0f, 1f)

private fun easeOut(k: Float): Float = 1f - (1f - k) * (1f - k) * (1f - k)

/** Ease out with a little overshoot, like a spring. */
private fun easeBack(k: Float): Float {
    val c1 = 1.70158f
    val c3 = c1 + 1f
    val x = k - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

/** The planting, drawn on the 390 by 640 board at time [t]. */
private fun DrawScope.drawPlanting(t: Float, p: GardenPalette) {
    val s = minOf(size.width / 390f, size.height / 640f)
    val ox = size.width / 2f - 195f * s
    // On the near hill, above where the card will rise.
    val soilY = size.height * 0.72f
    fun at(x: Float, y: Float) = Offset(ox + x * s, soilY + (y - 430f) * s)
    val hole = at(195f, 430f)

    // The light that answers, from 2.8 s.
    val beam = span(t, 2.8f, 1.6f)
    if (beam > 0f) {
        val a = sin(PI.toFloat() * beam).coerceAtLeast(if (t > 4.4f) 0.25f else 0f) * 0.55f
        val half = 46f * s
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, GardenColors.Gold.copy(alpha = a), Color.Transparent), startX = hole.x - half, endX = hole.x + half),
            topLeft = Offset(hole.x - half, 0f), size = Size(half * 2f, hole.y)
        )
    }

    // The mound, from 1.75 s.
    val mound = easeOut(span(t, 1.75f, 0.5f))
    if (mound > 0f) drawOval(GardenColors.Seed.copy(alpha = 0.55f), topLeft = Offset(hole.x - 34f * s * mound, hole.y - 8f * s * mound), size = Size(68f * s * mound, 16f * s * mound))

    // Underground: the seed's glow and the roots reaching down.
    val glow = span(t, 2f, 0.6f)
    if (glow > 0f) {
        val c = at(195f, 452f)
        val pulse = 0.8f + 0.2f * sin(t * 3f)
        drawCircle(Brush.radialGradient(listOf(GardenColors.Gold.copy(alpha = 0.6f * glow * pulse), Color.Transparent), center = c, radius = 26f * s), radius = 26f * s, center = c)
        val roots = listOf(floatArrayOf(-22f, 30f, -30f, 44f), floatArrayOf(4f, 34f, 2f, 52f), floatArrayOf(20f, 28f, 30f, 40f))
        roots.forEachIndexed { i, (cx, cy, ex, ey) ->
            val k = span(t, 2.1f + i * 0.35f, 0.7f)
            if (k <= 0f) return@forEachIndexed
            var prev = c
            val steps = 14
            for (j in 1..(steps * k).toInt().coerceAtLeast(1)) {
                val u = j / steps.toFloat()
                val x = (1 - u) * (1 - u) * 0f + 2 * (1 - u) * u * cx + u * u * ex
                val y = (1 - u) * (1 - u) * 0f + 2 * (1 - u) * u * cy + u * u * ey
                val pt = Offset(c.x + x * s, c.y + y * s * 0.6f)
                drawLine(GardenColors.Seed.copy(alpha = 0.8f), prev, pt, strokeWidth = (2.2f - u) * s, cap = StrokeCap.Round)
                prev = pt
            }
        }
    }

    // The stem rises from 2.7 s with a spring, and two first leaves open at 3.55 and 3.7 s.
    val stem = easeBack(span(t, 2.7f, 1.3f)).coerceAtLeast(0f)
    if (span(t, 2.7f, 1.3f) > 0f) {
        val top = Offset(hole.x, hole.y - 64f * s * stem)
        val path = Path().apply {
            moveTo(hole.x, hole.y)
            quadraticTo(hole.x + 6f * s * stem, hole.y - 30f * s * stem, top.x, top.y)
        }
        drawPath(path, GardenColors.Stem, style = Stroke(width = 4f * s, cap = StrokeCap.Round))
        for ((i, side) in listOf(-1f, 1f).withIndex()) {
            val k = easeBack(span(t, 3.55f + i * 0.15f, 0.7f))
            if (k <= 0f) continue
            withTransform({
                rotate(side * (70f - 20f * k), pivot = top)
                scale(k, k, pivot = top)
            }) {
                val leaf = Path().apply {
                    moveTo(top.x, top.y)
                    cubicTo(top.x - 11f * s, top.y - 8f * s, top.x - 9f * s, top.y - 26f * s, top.x, top.y - 30f * s)
                    cubicTo(top.x + 9f * s, top.y - 26f * s, top.x + 11f * s, top.y - 8f * s, top.x, top.y)
                    close()
                }
                drawPath(leaf, if (i == 0) GardenColors.Leaf2 else GardenColors.Leaf3)
            }
        }
    }

    // The packet: tips by 0.6 s, then lifts away and fades by 1.9 s.
    val tip = easeOut(span(t, 0f, 0.6f))
    val lift = span(t, 0.9f, 1f)
    if (lift < 1f) {
        val c = at(205f, 250f - 120f * easeOut(lift))
        withTransform({ rotate(30f * tip, pivot = c) }) {
            val a = 1f - lift
            drawRoundRect(GardenColors.Packet.copy(alpha = a), topLeft = Offset(c.x - 35f * s, c.y - 46f * s), size = Size(70f * s, 92f * s), cornerRadius = CornerRadius(8f * s))
            drawRect(GardenColors.PacketBand.copy(alpha = a), topLeft = Offset(c.x - 35f * s, c.y - 20f * s), size = Size(70f * s, 26f * s))
            drawCircle(GardenColors.Stem.copy(alpha = a), radius = 7f * s, center = Offset(c.x, c.y - 7f * s))
        }
    }

    // The seed: arcs out of the packet from 0.45 s, spinning, lands at 1.55 s and sinks in.
    val fall = span(t, 0.45f, 1.1f)
    val sink = span(t, 1.55f, 0.35f)
    if (fall > 0f && sink < 1f) {
        val from = at(228f, 214f)
        val ctrl = at(250f, 260f)
        val u = fall * fall
        val x = (1 - u) * (1 - u) * from.x + 2 * (1 - u) * u * ctrl.x + u * u * hole.x
        val y = (1 - u) * (1 - u) * from.y + 2 * (1 - u) * u * ctrl.y + u * u * hole.y + 10f * s * sink
        val c = Offset(x, y)
        rotate(540f * fall, pivot = c) {
            drawOval(GardenColors.Seed.copy(alpha = 1f - sink), topLeft = Offset(c.x - 7f * s, c.y - 5f * s), size = Size(14f * s, 10f * s))
        }
    }

    // A puff of soil at 1.5 s and a gold ring at 1.6 s.
    val puff = span(t, 1.5f, 0.6f)
    if (puff in 0.001f..0.999f) for (i in 0 until 7) {
        val a = PI.toFloat() * (0.1f + 0.8f * i / 6f)
        val r = 30f * s * easeOut(puff)
        drawCircle(GardenColors.Seed.copy(alpha = 0.7f * (1f - puff)), radius = (3.2f - i % 3) * s, center = Offset(hole.x - cos(a) * r, hole.y - sin(a) * r * 0.7f))
    }
    val ring = span(t, 1.6f, 0.8f)
    if (ring in 0.001f..0.999f) drawOval(
        GardenColors.Gold.copy(alpha = 1f - ring), topLeft = Offset(hole.x - 50f * s * ring, hole.y - 14f * s * ring),
        size = Size(100f * s * ring, 28f * s * ring), style = Stroke(2.5f * s * (1f - ring) + 0.5f)
    )
}
