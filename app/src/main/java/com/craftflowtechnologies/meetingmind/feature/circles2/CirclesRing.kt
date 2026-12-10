package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * My circles as a living ring: each circle's face on a slow-turning ellipse, nearer ones larger and in front, the
 * ones with something new ringed in the accent. Drag to turn it; tap a face to step in. With reduced motion the
 * ring stands still (and a drag still turns it). Screen readers get one button per circle, front to back.
 */
@Composable
fun CirclesRing(
    circles: List<Circle>,
    unread: Map<String, CircleUnread>,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Bump to give the ring one quick turn (pull to refresh). */
    spinKey: Int = 0
) {
    if (circles.isEmpty()) return
    val shown = circles.take(10)
    val animate = rememberSystemAnimationScale() > 0f
    val drift = if (animate) {
        val t = rememberInfiniteTransition(label = "ring")
        t.animateFloat(0f, 360f, infiniteRepeatable(tween(60_000, easing = LinearEasing), RepeatMode.Restart), label = "drift").value
    } else 0f
    var dragged by remember { mutableFloatStateOf(0f) }
    val spin = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(spinKey) {
        if (spinKey > 0 && animate) { spin.snapTo(0f); spin.animateTo(360f, tween(900)) }
    }
    BoxWithConstraints(
        modifier.fillMaxWidth().height(168.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { _, dx -> dragged += dx * 0.35f }
            },
        contentAlignment = Alignment.Center
    ) {
        val rx = (maxWidth.value / 2f - 44f).coerceAtLeast(60f)
        val ry = 26f
        val base = drift + dragged + spin.value
        // Front (largest) last, so it draws on top and is read first.
        val placed = shown.mapIndexed { i, c ->
            val a = ((base + i * 360f / shown.size) % 360f) * (PI / 180.0)
            val depth = ((sin(a) + 1.0) / 2.0).toFloat() // 0 at the back, 1 at the front
            Triple(c, Pair(cos(a).toFloat() * rx, sin(a).toFloat() * ry), depth)
        }.sortedBy { it.third }
        placed.forEach { (c, xy, depth) ->
            val u = unread[c.id]
            val size = 40f + 24f * depth
            val hasNews = u?.any == true
            Box(
                Modifier
                    .offset { IntOffset((xy.first.dp.toPx()).roundToInt(), (xy.second.dp.toPx() - 8.dp.toPx()).roundToInt()) }
                    .zIndex(depth)
                    .size(size.dp)
                    .graphicsLayer { alpha = 0.55f + 0.45f * depth }
                    .clip(CircleShape)
                    .border(if (hasNews) 2.5.dp else 1.dp, if (hasNews) MM.colors.accent else MM.colors.line, CircleShape)
                    .clickable(onClickLabel = "Open ${c.name}") { onOpen(c.id) }
                    .semantics { contentDescription = c.name + (u?.label()?.let { ", $it" } ?: "") },
                contentAlignment = Alignment.Center
            ) {
                CircleCoverImage(c.coverPath, c.template, c.space, c.id, Modifier.size(size.dp), contentDescription = null, thumb = true)
            }
        }
        // The front circle's name under the ring, so the ring is never a guessing game.
        placed.lastOrNull()?.first?.let { front ->
            Text(
                front.name, style = MM.type.caption, fontWeight = FontWeight.SemiBold, color = MM.colors.inkSecondary,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
