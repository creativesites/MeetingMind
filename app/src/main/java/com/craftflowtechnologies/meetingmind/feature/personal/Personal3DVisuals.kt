package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.CompanionTilt
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.CompanionTiltEffect
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.feature.today.home.rememberHomeReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlin.math.sin

private const val TWO_PI = 6.2831855f

/**
 * 3D Perspective Bound Journal Volume cover that tilts subtly with the device gyroscope.
 */
@Composable
fun JournalVolume3DCard(
    title: String,
    subtitle: String,
    entryCount: Int,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = rememberHomeReducedMotion()
    val density = LocalDensity.current.density
    val c = MM.colors
    val rotY = if (reduced) 0f else CompanionTilt.x * 8f
    val rotX = if (reduced) 0f else -CompanionTilt.y * 6f

    Surface(
        onClick = onClick,
        shape = MM.radius.card,
        color = c.surfaceRaised,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = modifier
            .width(156.dp)
            .height(196.dp)
            .graphicsLayer {
                rotationY = rotY
                rotationX = rotX
                cameraDistance = 12f * density
            }
    ) {
        Box(Modifier.fillMaxSize()) {
            // Book spine band
            Box(
                Modifier
                    .width(12.dp)
                    .height(196.dp)
                    .background(accent.copy(alpha = 0.28f))
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(start = MM.space.l, end = MM.space.m, top = MM.space.m, bottom = MM.space.m)
            ) {
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$entryCount", style = MM.type.caption, color = accent)
                }
                Spacer(Modifier.weight(1f))
                Text(title, style = MM.type.heading, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(MM.space.xs))
                Text(subtitle, style = MM.type.caption, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * 3D Perspective Time Capsule card with gyroscope tilt and locked/unlocked seal presentation.
 */
@Composable
fun TimeCapsule3DCard(
    title: String,
    sealLabel: String,
    isUnlocked: Boolean,
    preview: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduced = rememberHomeReducedMotion()
    val density = LocalDensity.current.density
    val c = MM.colors
    val tint = if (isUnlocked) c.gold else c.accent
    val rotY = if (reduced) 0f else CompanionTilt.x * 6f

    Surface(
        onClick = onClick,
        shape = MM.radius.card,
        color = c.surfaceRaised,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                rotationY = rotY
                cameraDistance = 14f * density
            }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(MM.space.l),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (isUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                    contentDescription = if (isUnlocked) "Unlocked time capsule" else "Sealed time capsule",
                    tint = tint
                )
            }
            Spacer(Modifier.width(MM.space.m))
            Column(Modifier.weight(1f)) {
                Text(
                    if (isUnlocked) "READY TO UNSEAL" else "SEALED UNTIL ${sealLabel.uppercase()}",
                    style = MM.type.overline,
                    color = tint
                )
                Spacer(Modifier.height(MM.space.xs))
                Text(title, style = MM.type.heading, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (isUnlocked) preview.ifBlank { "Tap to unseal your past words" } else "Kept safe in your vault until $sealLabel",
                    style = MM.type.secondary,
                    color = c.inkSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Interactive 3D "Letting Go" / Vent & Release Embers experience.
 *
 * When a user wants to vent a heavy thought and release it without keeping it in their journal,
 * tapping Release lifts the thought into warm glowing embers/lanterns that drift upward and shift
 * with the phone's gyroscope tilt, while the companion holds a calm Cozy/Nostalgic presence.
 */
@Composable
fun LettingGoEmbersStage(
    isReleasing: Boolean,
    modifier: Modifier = Modifier
) {
    val reduced = rememberHomeReducedMotion()
    CompanionTiltEffect(active = !reduced && isReleasing)
    val c = MM.colors
    val infinite = rememberInfiniteTransition(label = "letting_go_embers")
    val rise by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4_200, easing = LinearEasing), RepeatMode.Restart),
        label = "ember_rise"
    )
    val phase = if (reduced) 0.4f else rise

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(MM.radius.card)
            .background(c.surfaceSunk),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tx = if (reduced) 0f else CompanionTilt.x
            drawRect(Brush.verticalGradient(listOf(c.surfaceSunk, c.goldWash)))
            if (isReleasing) {
                for (i in 0..13) {
                    val p = (phase + i * 0.083f) % 1f
                    val x = w * (0.12f + ((i * 37) % 76) / 100f) + sin(p * TWO_PI + i) * 14f + tx * 18f
                    val y = h * (1.05f - p * 1.15f)
                    val alpha = (1f - p).coerceIn(0f, 1f) * 0.78f
                    val radius = (3f + (i % 3) * 1.6f).dp.toPx() * (0.6f + 0.4f * (1f - p))
                    val emberColor = if (i % 2 == 0) c.gold else c.accent
                    drawCircle(emberColor.copy(alpha = alpha * 0.35f), radius = radius * 2.2f, center = Offset(x, y))
                    drawCircle(emberColor.copy(alpha = alpha), radius = radius, center = Offset(x, y))
                }
            }
        }
        ZuriSlot(
            page = CompanionPage.HOME,
            state = if (isReleasing) CompanionState.NOSTALGIC else CompanionState.COZY,
            size = 76.dp
        )
    }
}
