package com.craftflowtechnologies.meetingmind.core.ui.mm.glow

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.usage.ActiveAiJob
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** The Glow button in the home header: a 36 dp orb in a 48 dp touch target. Tapping it opens the peek card. */
@Composable
fun GlowButton(time: AiTime, working: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(MMSize.minTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = time.spoken }
            .testTag("home_glow_button")
    ) {
        GlowOrb(time = time, size = 36.dp, working = working, showLabel = false)
    }
}

/**
 * Glow as a chip for a header with room: the orb and what is left, in one wide, easy target (48 dp tall, the whole
 * chip takes the tap). On a paid plan it turns gold and says PRO, so the plan shows at a glance.
 */
@Composable
fun GlowChip(time: AiTime, working: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val pro = time.isPaid && time.mood != GlowMood.TESTING
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = MMSize.minTouch)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = if (pro) "${time.planLabel}. ${time.spoken}" else time.spoken }
            .testTag("home_glow_button")
            .padding(horizontal = 2.dp)
    ) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(if (pro) androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors.Sun, com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors.Beacon)) else androidx.compose.ui.graphics.SolidColor(MM.colors.surface.copy(alpha = 0.72f)))
                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            GlowOrb(time = time, size = 28.dp, working = working, showLabel = false)
            if (pro) {
                Text("PRO", style = MM.type.caption, color = com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors.TowerBase, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.testTag("home_glow_pro"))
                if (time.known) Text("${time.listeningLeftSeconds / 3600}h", style = MM.type.caption, color = com.craftflowtechnologies.meetingmind.ui.theme.PaywallColors.TowerBase)
            } else {
                Text(glowChipLabel(time), style = MM.type.caption, color = MM.colors.ink, maxLines = 1)
            }
        }
    }
}

/** The chip's words on a free plan: "18 min", "Resting", "AI". */
internal fun glowChipLabel(t: AiTime): String = when (t.mood) {
    GlowMood.UNKNOWN -> "AI"
    GlowMood.TESTING -> "AI"
    GlowMood.RESTING -> "Resting"
    else -> "${t.minutesLeft} min"
}

/**
 * The peek card under the Glow button: the orb, what is left and when it refills, one line of what it buys,
 * and a way into "Your AI time". The header anchors it; this is only the card.
 */
@Composable
fun GlowPeekCard(time: AiTime, working: Boolean, onSeeWhereItWent: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.width(300.dp).testTag("glow_peek"),
        shape = MM.radius.card,
        color = MM.colors.surfaceRaised,
        border = BorderStroke(MMSize.hairline, MM.colors.line),
        shadowElevation = 8.dp
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                GlowOrb(time = time, size = 56.dp, working = working, showLabel = true)
                Column(Modifier.weight(1f)) {
                    Text(glowHeadline(time), style = MM.type.heading, color = MM.colors.ink)
                    Text(glowSubline(time), style = MM.type.caption, color = MM.colors.inkSecondary)
                }
            }
            Text(glowBuys(time), style = MM.type.body, color = MM.colors.ink)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "On-phone AI never counts",
                    style = MM.type.caption,
                    color = MM.colors.inkMuted,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onSeeWhereItWent, modifier = Modifier.heightIn(min = MMSize.minTouch)) {
                    Text("See where it went", style = MM.type.bodyStrong, color = MM.colors.accent)
                }
            }
        }
    }
}

/** The strip under the Today hero while cloud AI works: the orb rippling, what it is doing, and about how much time. */
@Composable
fun AiWorkingStrip(
    job: ActiveAiJob,
    time: AiTime,
    modifier: Modifier = Modifier,
    animate: Boolean = !rememberGlowReducedMotion()
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("ai_working_strip"),
        shape = MM.radius.card,
        color = MM.colors.surface,
        border = BorderStroke(MMSize.hairline, MM.colors.line)
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlowOrb(time = time, size = 40.dp, working = true, animate = animate, showLabel = false)
            Column(Modifier.weight(1f)) {
                Text(job.title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    job.estimatedMinutes?.let { "Using about $it min of AI time" } ?: "Using cloud AI time",
                    style = MM.type.secondary,
                    color = MM.colors.inkSecondary
                )
            }
        }
    }
}

/** The peek's headline: "18 min left", "24h left", "Resting till 1 Jan". */
internal fun glowHeadline(t: AiTime): String = when (t.mood) {
    GlowMood.RESTING -> glowRefillDate(t.refillsAtMs)?.let { "Resting till $it" } ?: "Resting until it refills"
    GlowMood.PRO -> "${t.listeningLeftSeconds / 3600}h left"
    GlowMood.TESTING -> "No limit while testing"
    GlowMood.UNKNOWN -> "AI time not known yet"
    else -> "${t.minutesLeft} min left"
}

/** The peek's sub-line: the allowance and when it refills. */
internal fun glowSubline(t: AiTime): String = when {
    t.mood == GlowMood.TESTING -> "Closed testing: everything unlocked"
    t.mood == GlowMood.UNKNOWN -> "Shown once the service answers"
    t.isPaid -> "of ${t.listeningLimitSeconds / 3600}h this month · ${t.planLabel}"
    else -> "of ${t.listeningLimitSeconds / 60} min free" +
        (glowRefillDate(t.refillsAtMs)?.let { " · refills $it" } ?: "")
}

/** One line of what the time buys. */
internal fun glowBuys(t: AiTime): String = when (t.mood) {
    GlowMood.RESTING -> "Cloud AI is resting until ${glowRefillDate(t.refillsAtMs) ?: "it refills"}. Everything still works on your phone."
    GlowMood.TESTING -> "Everything is unlocked while you test. Nothing drains."
    GlowMood.UNKNOWN -> "Your cloud allowance shows here once the service answers. Everything still works on your phone."
    GlowMood.PRO -> {
        val lectures = t.listeningLeftSeconds / 3000
        "Enough for about $lectures ${if (lectures == 1L) "lecture" else "lectures"} or ${t.listeningLeftSeconds / 2700} long meetings this month."
    }
    else -> if (t.minutesLeft >= 50) {
        val lectures = t.minutesLeft / 50
        "Enough for about $lectures ${if (lectures == 1L) "lecture" else "lectures"}."
    } else {
        "Enough for one ${if (t.minutesLeft >= 20) "meeting of about ${t.minutesLeft} minutes" else "short recording"}."
    }
}
