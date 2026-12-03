package com.craftflowtechnologies.meetingmind.feature.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.Companion
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlin.math.PI
import kotlin.math.sin

/**
 * Shared pieces of the launch onboarding (design canvas "MeetingMind: Launch onboarding"): the companion's hop,
 * its still pose, the path along the top, the speech bubble and the numbered dots on the last step.
 *
 * Launch-time screens keep the companion on Canvas in a still pose (its own frame clock would otherwise run for as
 * long as they show); the life comes from the cheap layer animations here, which stop when animations are off.
 */

/** The big, soft cards of the launch onboarding (tiles, the example, the Home preview). */
internal val OnboardingCard = RoundedCornerShape(22.dp)

/** Whether onboarding's own small animations run: off with reduced motion or animations removed. */
@Composable
internal fun onboardingAnimates(): Boolean = !MM.motion.reduced

/**
 * Hops [content] once each time [key] changes (not on first show): up, then a soft squash on landing. Still when
 * animations are off.
 */
@Composable
internal fun Hop(key: Any?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val animate = onboardingAnimates()
    val p = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (!shown) { shown = true; return@LaunchedEffect }
        if (!animate) return@LaunchedEffect
        p.snapTo(0f)
        p.animateTo(1f, tween(HopMs, easing = LinearEasing))
        p.snapTo(0f)
    }
    Box(
        modifier.graphicsLayer {
            val v = p.value
            val up = if (v < 0.5f) sin(v / 0.5f * PI).toFloat() else 0f
            val squash = if (v >= 0.5f) sin((v - 0.5f) / 0.5f * PI).toFloat() * 0.07f else 0f
            translationY = -up * size.height * 0.18f
            scaleX = 1f + squash
            scaleY = 1f - squash
            transformOrigin = TransformOrigin(0.5f, 1f)
        },
        contentAlignment = Alignment.Center
    ) { content() }
}

private const val HopMs = 620

/** The companion in a still Canvas pose, or the record button's mic when there's no companion. */
@Composable
internal fun CompanionMark(form: CompanionForm?, size: Dp, state: CompanionState = CompanionState.IDLE, contentDescription: String? = null) {
    if (form != null) {
        CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
            Companion(form = form, state = state, size = size, contentDescription = contentDescription)
        }
    } else {
        val c = MM.colors
        Box(
            Modifier.size(size).clip(CircleShape).background(c.accentWash).border(MMSize.hairline * 2, c.accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Mic, contentDescription = contentDescription, tint = c.accent, modifier = Modifier.size(size * 0.46f))
        }
    }
}

/**
 * The way through onboarding: a line with a dot per step, filled up to [index], and the person's companion standing
 * on the current dot. Moving on, the companion slides along and hops. Read out as [description].
 */
@Composable
internal fun PathProgress(index: Int, total: Int, form: CompanionForm?, description: String, modifier: Modifier = Modifier) {
    val c = MM.colors
    val steps = total.coerceAtLeast(1)
    val target = if (steps > 1) index.coerceIn(0, steps - 1) / (steps - 1f) else 0f
    val animate = onboardingAnimates()
    val frac by animateFloatAsState(
        target, if (animate) spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow) else tween(0), label = "path"
    )
    BoxWithConstraints(
        modifier.height(MMSize.minTouch).semantics {
            contentDescription = description
            progressBarRangeInfo = ProgressBarRangeInfo(index.toFloat(), 0f..(steps - 1).coerceAtLeast(1).toFloat(), (steps - 2).coerceAtLeast(0))
        }
    ) {
        val w = maxWidth
        val line = 3.dp
        val dot = 9.dp
        val mark = 30.dp
        val lineTop = MMSize.minTouch - 12.dp
        Box(Modifier.offset(y = lineTop).fillMaxWidth().height(line).clip(MM.radius.pill).background(c.track))
        Box(Modifier.offset(y = lineTop).fillMaxWidth(frac.coerceIn(0f, 1f)).height(line).clip(MM.radius.pill).background(c.accent))
        repeat(steps) { i ->
            val x = if (steps > 1) w * (i / (steps - 1f)) else 0.dp
            val reached = i <= index
            Box(
                Modifier.offset(x = x - dot / 2, y = lineTop + line / 2 - dot / 2).size(dot).clip(CircleShape)
                    .background(if (reached) c.accent else c.surface)
                    .border(2.dp, if (reached) c.accent else c.inkFaint, CircleShape)
            )
        }
        Hop(index, Modifier.offset(x = w * frac - mark / 2, y = lineTop - mark - 2.dp).size(mark)) {
            CompanionMark(form, mark)
        }
    }
}

/** What the companion says: a white bubble with a hairline and a soft lift. */
@Composable
internal fun SpeechBubble(text: String, modifier: Modifier = Modifier, tag: String? = null) {
    val c = MM.colors
    Text(
        text, style = MM.type.body, color = c.ink, textAlign = TextAlign.Center,
        modifier = modifier.widthIn(max = 320.dp)
            .shadow(MM.elevation.floating, MM.radius.card, ambientColor = c.ink.copy(alpha = 0.2f), spotColor = c.ink.copy(alpha = 0.2f))
            .clip(MM.radius.card).background(c.surface)
            .border(MMSize.hairline, c.line, MM.radius.card)
            .padding(horizontal = MM.space.l, vertical = MM.space.s + 2.dp)
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
    )
}

/** The soft accent light behind a companion. */
@Composable
internal fun Glow(modifier: Modifier = Modifier) {
    val c = MM.colors
    Box(modifier.background(Brush.radialGradient(listOf(c.accent.copy(alpha = 0.16f), Color.Transparent)), CircleShape))
}

/** Two accent rings that open out and fade, behind a listening companion. */
@Composable
internal fun ListeningRings(modifier: Modifier = Modifier) {
    if (!onboardingAnimates()) return
    val c = MM.colors
    val t = rememberInfiniteTransition(label = "rings")
    val a by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart), label = "a")
    Box(modifier) {
        listOf(a, (a + 0.5f) % 1f).forEach { v ->
            Box(
                Modifier.fillMaxSize().graphicsLayer { val s = 0.72f + 0.73f * v; scaleX = s; scaleY = s; alpha = 0.6f * (1f - v) }
                    .border(2.dp, c.accent, CircleShape)
            )
        }
    }
}

/**
 * A numbered dot on the Home preview. The visible dot is small; the touch target is the full 44 dp around it.
 * It breathes until opened.
 */
@Composable
internal fun Hotspot(number: Int, open: Boolean, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    val animate = onboardingAnimates() && !open
    val t = rememberInfiniteTransition(label = "hotspot")
    val ring by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart), label = "ring")
    Box(
        modifier.size(MMSize.minTouch).clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag("onboarding_ready_tip_$number"),
        contentAlignment = Alignment.Center
    ) {
        if (animate) {
            Box(
                Modifier.size(24.dp).graphicsLayer { val s = 1f + ring * 0.8f; scaleX = s; scaleY = s; alpha = 0.5f * (1f - ring) }
                    .clip(CircleShape).background(c.accent)
            )
        }
        Box(
            Modifier.size(24.dp).clip(CircleShape).background(if (open) c.ink else c.accent).border(2.dp, c.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            // The dot is a fixed size, so its number is too: large text sizes still read in the tip it opens.
            val fixed = with(LocalDensity.current) { 12.dp.toSp() }
            Text(number.toString(), style = MM.type.caption.copy(fontSize = fixed, lineHeight = fixed), color = c.onAccent)
        }
    }
}

/** A thin line of padding-free fill, used for skeleton rows on the Home preview. */
@Composable
internal fun SkeletonLine(fraction: Float, modifier: Modifier = Modifier) {
    val c = MM.colors
    Box(modifier.fillMaxWidth(fraction).height(10.dp).clip(MM.radius.pill).background(c.surfaceSunk))
}
