package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.feature.personal.GardenSerif
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import kotlin.math.PI
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin

/** One seed's place in the jar: centre and diameter, as fractions of the jar's width (y too). */
data class JarSpot(val x: Float, val y: Float, val d: Float)

/**
 * Where every seed sits: packed in layers from the bottom of the glass, oldest at the bottom and
 * the newest on top, each nudged a little so the pile looks poured, not printed. The seeds shrink
 * as the jar fills, so every idea has a seed. Pure, so it is tested on the JVM.
 */
object JarLayout {
    /** The jar's height over its width. */
    const val ASPECT = 1.27f
    private const val LEFT = 0.15f
    private const val RIGHT = 0.85f
    private const val BOTTOM = 0.95f
    /** The jar's shoulder, as a fraction of its height: no seed sits above it. */
    private const val SHOULDER = 0.30f

    /** [ids] newest first, as the jar's list holds them. Returns their spots in the same order. */
    fun place(ids: List<String>): List<JarSpot> {
        if (ids.isEmpty()) return emptyList()
        val n = ids.size
        val room = (BOTTOM - SHOULDER) * ASPECT
        var d = 0.10f
        while (d > 0.03f) {
            val perRow = floor((RIGHT - LEFT) / (d * 1.12f)).toInt().coerceAtLeast(1)
            if (ceil(n / perRow.toFloat()) * d * 0.92f <= room) break
            d -= 0.005f
        }
        val step = d * 1.12f
        val perRow = floor((RIGHT - LEFT) / step).toInt().coerceAtLeast(1)
        val rowH = d * 0.92f
        val oldestFirst = ids.reversed()
        val spots = oldestFirst.mapIndexed { k, id ->
            val row = k / perRow
            val col = k % perRow
            val inRow = minOf(perRow, n - row * perRow)
            // The bottom row sits inside the glass's rounded corners; a part-filled top row is centred.
            val inset = if (row == 0) d * 0.5f else 0f
            val span = RIGHT - LEFT - inset * 2
            val used = inRow * step
            val start = LEFT + inset + (span - used).coerceAtLeast(0f) / 2f
            val stagger = if (row % 2 == 1 && inRow == perRow) step * 0.25f else 0f
            val h = hash(id)
            val jx = ((h and 0xFF) / 255f - 0.5f) * d * 0.12f
            val jy = (((h shr 8) and 0xFF) / 255f - 0.5f) * d * 0.25f
            val x = (start + step * (col + 0.5f) + stagger + jx).coerceIn(LEFT + d / 2, RIGHT - d / 2)
            val y = (BOTTOM * ASPECT - d * 0.6f - row * rowH + jy)
            JarSpot(x, y, d)
        }
        return spots.reversed()
    }

    /** Where a seed waits when it is lifted out: just above the jar's mouth. */
    val LIFTED = JarSpot(0.5f, -0.075f * ASPECT, 0.13f)

    private fun hash(s: String): Int {
        var h = 0x811C9DC5.toInt()
        s.forEach { h = (h xor it.code) * 0x01000193 }
        return h
    }
}

/**
 * The living jar: glass with a cork lid tied with twine and a paper tag, a glowing pile of seeds
 * that breathe, a warm glow from the ones watered lately, and a sprout on each seed watered this
 * week. A seed just dropped in falls through the mouth and lands with a flash; the chosen one
 * rises out of the jar. [tilt] (-1 to 1, from the phone's own tilt) rolls the pile to the low side.
 */
@Composable
internal fun LivingJar(
    ideas: List<SeedIdeaUi>,
    selectedId: String?,
    label: String,
    tilt: Float,
    animate: Boolean,
    now: Long,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val spots = remember(ideas.map { it.id }) { JarLayout.place(ideas.map { it.id }) }
    val time = if (animate) {
        val t = rememberInfiniteTransition(label = "jar")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(12_000, easing = LinearEasing)), label = "breath").value
    } else 0f
    val roll by animateFloatAsState(if (animate) tilt.coerceIn(-1f, 1f) else 0f, spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessVeryLow), label = "roll")
    val lift by animateFloatAsState(
        if (selectedId != null) 1f else 0f, if (animate) tween(700, easing = FastOutSlowInEasing) else tween(0), label = "lift"
    )
    // Seeds that arrive while the jar is open drop in from above.
    val known = remember { mutableStateMapOf<String, Boolean>().apply { ideas.forEach { put(it.id, true) } } }
    val drops = remember { mutableStateMapOf<String, Animatable<Float, *>>() }
    LaunchedEffect(ideas.map { it.id }) {
        ideas.filter { known[it.id] == null }.forEach { idea ->
            known[idea.id] = true
            if (animate) drops[idea.id] = Animatable(0f)
        }
        kotlinx.coroutines.coroutineScope {
            drops.toList().forEach { (id, a) -> launch { a.animateTo(1f, tween(1100, easing = LinearEasing)); drops.remove(id) } }
        }
    }
    val week = 7L * 24 * 60 * 60 * 1000

    BoxWithConstraints(modifier.aspectRatio(1f / JarLayout.ASPECT).semantics { contentDescription = label }.testTag("seeds_jar")) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = -roll * 3f }) {
            val w = size.width
            drawJarBack(w)
            ideas.forEachIndexed { i, idea ->
                val base = spots[i]
                val chosen = idea.id == selectedId
                val drop = drops[idea.id]?.value
                val lifted = if (chosen) lift else 0f
                // The pile rolls to the low side: the top layers move most.
                val height = 1f - (base.y / (JarLayout.ASPECT * 0.95f))
                val rollX = roll * 0.07f * (0.5f + height)
                var cx = (base.x + rollX).coerceIn(0.15f + base.d / 2, 0.85f - base.d / 2)
                var cy = base.y + abs(roll) * 0.02f * (if ((roll > 0) == (base.x > 0.5f)) 1f else -1f)
                var d = base.d
                if (lifted > 0f) {
                    cx += (JarLayout.LIFTED.x - cx) * lifted; cy += (JarLayout.LIFTED.y - cy) * lifted; d += (JarLayout.LIFTED.d - d) * lifted
                }
                if (drop != null) cy = dropY(drop, cy)
                val bob = if (animate) sin((time * 3f + i * 0.37f) * 2f * PI.toFloat()) * 0.004f else 0f
                val watered = idea.waters > 0
                val sprouting = idea.lastWaterAt?.let { now - it < week } == true
                drawSeed(
                    Offset(cx * w, (cy + bob) * w), d * w,
                    glow = (if (watered) 0.8f else 0.45f) + (if (animate) 0.15f * sin((time * 4f + i * 0.21f) * 2f * PI.toFloat()) else 0f) + lifted * 0.4f,
                    sprouting = sprouting, ring = chosen, flash = drop?.let { flash(it) } ?: 0f
                )
            }
            drawJarFront(w, time, animate)
        }
        // The paper tag on the twine.
        Text(
            stringResource(R.string.seeds_jar_tag), color = GardenColors.PacketInkSoft, fontFamily = GardenSerif, fontStyle = FontStyle.Italic, fontSize = 11.sp,
            modifier = Modifier.offset(x = maxWidth * 0.795f, y = maxWidth * 0.135f).rotate(12f)
        )
        // A 44 dp target for each seed, where it rests.
        ideas.forEachIndexed { i, idea ->
            val s = spots[i]
            val target = 44.dp
            val seedLabel = stringResource(R.string.seeds_seed_description, idea.title)
            Box(
                Modifier.offset(x = maxWidth * s.x - target / 2, y = maxWidth * s.y - target / 2).size(target).clip(CircleShape)
                    .selectable(selected = idea.id == selectedId, role = Role.Button, onClick = { onSelect(idea.id) })
                    .semantics { contentDescription = seedLabel }
                    .testTag("seeds_seed_${idea.id}")
            )
        }
    }
}

/** A dropped seed's height on its way down: it falls from above the lid, lands, and bounces once. */
private fun dropY(p: Float, rest: Float): Float {
    val top = -0.25f
    return when {
        p < 0.6f -> { val k = p / 0.6f; top + (rest - top) * k * k }
        p < 0.8f -> { val k = (p - 0.6f) / 0.2f; rest - 0.05f * sin(k * PI.toFloat()) }
        else -> rest
    }
}

/** The flash where a dropped seed lands. */
private fun flash(p: Float): Float = if (p < 0.6f) 0f else (1f - (p - 0.6f) / 0.4f).coerceIn(0f, 1f) * sin(((p - 0.6f) / 0.4f) * PI.toFloat()).coerceAtLeast(0.3f)

private fun DrawScope.jarBody(w: Float): Path = Path().apply {
    addRoundRect(
        RoundRect(
            Rect(w * 0.06f, w * 0.20f, w * 0.94f, w * JarLayout.ASPECT * 0.99f),
            topLeft = CornerRadius(w * 0.22f), topRight = CornerRadius(w * 0.22f),
            bottomRight = CornerRadius(w * 0.18f), bottomLeft = CornerRadius(w * 0.18f)
        )
    )
}

/** The glass behind the seeds: its tint, a warm glow at the bottom, and the soil the seeds rest on. */
private fun DrawScope.drawJarBack(w: Float) {
    val body = jarBody(w)
    drawPath(body, Brush.verticalGradient(listOf(GardenColors.JarGlass, GardenColors.JarGlass.copy(alpha = GardenColors.JarGlass.alpha * 0.5f), GardenColors.JarGlass)))
    val bottom = w * JarLayout.ASPECT * 0.92f
    drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.28f), Color.Transparent), Offset(w / 2, bottom), w * 0.5f), w * 0.5f, Offset(w / 2, bottom))
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Transparent, GardenColors.Seed.copy(alpha = 0.35f)), startY = bottom - w * 0.08f, endY = w * JarLayout.ASPECT * 0.99f),
        topLeft = Offset(w * 0.08f, bottom - w * 0.08f), size = Size(w * 0.84f, w * JarLayout.ASPECT * 0.99f - bottom + w * 0.08f),
        cornerRadius = CornerRadius(w * 0.16f)
    )
}

/** The glass in front of the seeds: its edge, the shine down the left, the rim, the cork lid, the twine and the tag. */
private fun DrawScope.drawJarFront(w: Float, time: Float, animate: Boolean) {
    val body = jarBody(w)
    drawPath(body, GardenColors.JarLine, style = Stroke(width = 2.dp.toPx()))
    val shine = if (animate) 0.75f + 0.25f * sin(time * 2f * PI.toFloat()) else 1f
    drawRoundRect(GardenColors.JarShine.copy(alpha = GardenColors.JarShine.alpha * shine), Offset(w * 0.14f, w * 0.34f), Size(w * 0.05f, w * 0.62f), CornerRadius(w * 0.025f))
    drawRoundRect(GardenColors.JarShine.copy(alpha = GardenColors.JarShine.alpha * 0.6f * shine), Offset(w * 0.78f, w * 0.30f), Size(w * 0.03f, w * 0.12f), CornerRadius(w * 0.015f))
    // The mouth's glass rim.
    drawRoundRect(GardenColors.JarGlass, Offset(w * 0.22f, w * 0.12f), Size(w * 0.56f, w * 0.10f), CornerRadius(w * 0.04f))
    drawRoundRect(GardenColors.JarLine, Offset(w * 0.22f, w * 0.12f), Size(w * 0.56f, w * 0.10f), CornerRadius(w * 0.04f), style = Stroke(1.5.dp.toPx()))
    // The cork, with its pores.
    drawRoundRect(Brush.verticalGradient(listOf(GardenColors.BloomCore, GardenColors.Seed), startY = 0f, endY = w * 0.13f), Offset(w * 0.25f, 0f), Size(w * 0.50f, w * 0.13f), CornerRadius(w * 0.03f))
    for (i in 0 until 14) {
        val px = w * (0.28f + ((i * 37) % 44) / 100f)
        val py = w * (0.02f + ((i * 53) % 9) / 100f)
        drawCircle(GardenColors.Seed.copy(alpha = 0.7f), radius = w * 0.006f, center = Offset(px, py))
    }
    // The twine around the neck, and its end running to the tag.
    drawRoundRect(GardenColors.PacketBand, Offset(w * 0.21f, w * 0.15f), Size(w * 0.58f, w * 0.025f), CornerRadius(w * 0.012f))
    drawLine(GardenColors.PacketBand, Offset(w * 0.76f, w * 0.17f), Offset(w * 0.80f, w * 0.22f), strokeWidth = w * 0.012f)
    rotate(12f, pivot = Offset(w * 0.86f, w * 0.24f)) {
        drawRoundRect(GardenColors.Packet, Offset(w * 0.78f, w * 0.20f), Size(w * 0.17f, w * 0.085f), CornerRadius(w * 0.01f))
        drawCircle(GardenColors.PacketBand, radius = w * 0.008f, center = Offset(w * 0.795f, w * 0.242f))
    }
}

/** One seed: its halo, the teardrop with light on its shoulder, a sprout if watered this week, a ring when chosen. */
private fun DrawScope.drawSeed(c: Offset, d: Float, glow: Float, sprouting: Boolean, ring: Boolean, flash: Float) {
    val halo = d * 1.5f
    drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = (glow * 0.55f).coerceIn(0f, 0.9f)), Color.Transparent), c, halo), halo, c)
    if (flash > 0f) {
        val r = d * (1.5f + 2.5f * (1f - flash))
        drawCircle(Brush.radialGradient(listOf(GardenColors.Ember.copy(alpha = flash), Color.Transparent), c, r), r, c)
    }
    val rx = d * 0.42f
    val ry = d * 0.52f
    drawOval(
        Brush.radialGradient(listOf(GardenColors.Ember, GardenColors.GoldDeep, GardenColors.Seed), Offset(c.x - rx * 0.3f, c.y - ry * 0.35f), d * 0.7f),
        topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2, ry * 2)
    )
    if (sprouting) {
        val leaf = Path().apply {
            moveTo(c.x, c.y - ry * 0.9f)
            quadraticBezierTo(c.x + d * 0.5f, c.y - ry * 1.9f, c.x + d * 0.15f, c.y - ry * 2.1f)
            quadraticBezierTo(c.x - d * 0.1f, c.y - ry * 1.5f, c.x, c.y - ry * 0.9f)
            close()
        }
        drawPath(leaf, GardenColors.Leaf2)
    }
    if (ring) drawCircle(GardenColors.Gold, radius = d * 0.85f, center = c, style = Stroke(width = 2.dp.toPx()))
}

/** The night behind the jar: a shaft of moonlight or sun, the palette's stars, and fireflies drifting. */
@Composable
internal fun JarSceneBackdrop(p: GardenPalette, animate: Boolean, modifier: Modifier = Modifier) {
    val time = if (animate) {
        val t = rememberInfiniteTransition(label = "scene")
        t.animateFloat(0f, 1f, infiniteRepeatable(tween(16_000, easing = LinearEasing)), label = "drift").value
    } else 0.3f
    Canvas(modifier) {
        val w = size.width; val h = size.height
        // A shaft of light from the sun or moon, falling across the jar.
        val shaft = Path().apply {
            moveTo(w * 0.62f, 0f); lineTo(w * 0.92f, 0f); lineTo(w * 0.62f, h * 0.85f); lineTo(w * 0.28f, h * 0.85f); close()
        }
        drawPath(shaft, Brush.verticalGradient(listOf(p.sunGlow.copy(alpha = 0.22f), Color.Transparent), endY = h * 0.85f))
        for (i in 0 until 26) {
            val x = ((i * 89) % 97) / 97f * w
            val y = ((i * 41) % 53) / 53f * h * 0.55f
            val tw = if (animate) 0.5f + 0.5f * sin((time * 6f + i * 0.13f) * 2f * PI.toFloat()) else 0.7f
            drawCircle(GardenColors.Star.copy(alpha = p.stars * tw), radius = (0.8f + (i % 3) * 0.5f) * density, center = Offset(x, y))
        }
        val flies = (p.fireflies * 9).toInt().coerceAtLeast(if (p.fireflies > 0f) 3 else 0)
        for (i in 0 until flies) {
            val k = (time + i / flies.toFloat()) % 1f
            val x = w * (0.08f + ((i * 0.37f) % 0.84f)) + sin(k * 2f * PI.toFloat() * 2f) * w * 0.04f
            val y = h * (0.85f - 0.6f * k)
            val a = sin(k * PI.toFloat()) * p.fireflies
            drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.6f * a), Color.Transparent), Offset(x, y), 10.dp.toPx()), 10.dp.toPx(), Offset(x, y))
            drawCircle(GardenColors.Ember.copy(alpha = a), radius = 2.dp.toPx(), center = Offset(x, y))
        }
    }
}
