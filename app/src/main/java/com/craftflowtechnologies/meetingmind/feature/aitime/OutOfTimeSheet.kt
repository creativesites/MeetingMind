package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlin.math.ceil

/** "When the time runs out": what still works, when cloud AI refills, and the ways back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutOfTimeSheet(
    aiTime: AiTime,
    nowMs: Long,
    orb: @Composable (AiTime, Dp) -> Unit,
    onSeePlans: () -> Unit,
    onOwnKey: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MM.radius.sheet,
        containerColor = MM.colors.background
    ) {
        OutOfTimeContent(aiTime, nowMs, orb, onSeePlans, onOwnKey)
    }
}

/** The sheet's body without the modal window, so it can be drawn in tests. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OutOfTimeContent(
    aiTime: AiTime,
    nowMs: Long,
    orb: @Composable (AiTime, Dp) -> Unit,
    onSeePlans: () -> Unit,
    onOwnKey: () -> Unit
) {
    val nights = nightsUntilRefill(aiTime.refillsAtMs, nowMs)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = MM.space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(MM.space.l))
        orb(aiTime.copy(mood = GlowMood.RESTING, fractionLeft = 0f), 150.dp)
        Text(
            outOfTimeHeadline(aiTime), style = MM.type.heading, color = MM.colors.ink, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = MM.space.m, start = MM.space.l, end = MM.space.l).semantics { heading() }
        )
        Text(
            "Cloud AI rests until Glow refills. Everything you made stays, and your phone keeps working.",
            style = MM.type.secondary, color = MM.colors.inkSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = MM.space.s, start = MM.space.l, end = MM.space.l)
        )

        if (aiTime.refillsAtMs > 0L) {
            MMCard(Modifier.padding(horizontal = MM.space.l).padding(top = MM.space.l), contentPadding = MM.space.l) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (nights == 1L) "Refills in 1 night" else "Refills in $nights nights",
                        style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.weight(1f)
                    )
                    Text(refillDate(aiTime.refillsAtMs), style = MM.type.secondary, color = MM.colors.inkSecondary)
                }
                FlowRow(
                    Modifier.fillMaxWidth().padding(top = MM.space.s)
                        .semantics { contentDescription = "$nights ${if (nights == 1L) "night" else "nights"} until the refill" },
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(nights.toInt()) { i ->
                        Box(
                            Modifier.size(9.dp).background(
                                if (i == 0) MM.colors.accent else MM.colors.inkFaint, CircleShape
                            )
                        )
                    }
                }
            }
        }

        SectionTitle("Still free, right now", Modifier.padding(top = MM.space.xl))
        MMCard(Modifier.padding(horizontal = MM.space.l), contentPadding = 0.dp) {
            StillFreeItems.forEachIndexed { i, item ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
                        .padding(horizontal = MM.space.l, vertical = MM.space.m)
                        .semantics(mergeDescendants = true) { contentDescription = "${item.first}. ${item.second}" },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MM.space.m)
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = MM.colors.success, modifier = Modifier.size(MMSize.icon))
                    Column(Modifier.weight(1f)) {
                        Text(item.first, style = MM.type.bodyStrong, color = MM.colors.ink)
                        Text(item.second, style = MM.type.caption, color = MM.colors.inkSecondary)
                    }
                }
                if (i < StillFreeItems.lastIndex) {
                    Box(Modifier.fillMaxWidth().padding(start = MM.space.l + MMSize.icon + MM.space.m).height(MMSize.hairline).background(MM.colors.lineSoft))
                }
            }
        }

        SectionTitle("Want cloud AI back today?", Modifier.padding(top = MM.space.xl))
        Column(Modifier.padding(horizontal = MM.space.l), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            // Pro: a dark card with a small orb, as in the approved mockup.
            Row(
                Modifier.fillMaxWidth().background(MM.colors.ink, MM.radius.card).padding(MM.space.l),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.m)
            ) {
                orb(proPreview(aiTime), 52.dp)
                Column(Modifier.weight(1f)) {
                    Text("Pro", style = MM.type.bodyStrong, color = MM.colors.onInk)
                    Text(
                        "30 hours a month and every extra", style = MM.type.caption, color = MM.colors.onInk.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = MM.space.xs)
                    )
                }
                ActionPill("See Pro", inverted = true, onClick = onSeePlans)
            }
            MMCard(contentPadding = MM.space.l) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                    Column(Modifier.weight(1f)) {
                        Text("Use your own Gemini key", style = MM.type.bodyStrong, color = MM.colors.ink)
                        Text(
                            "Your key, your Google bill", style = MM.type.caption, color = MM.colors.inkSecondary,
                            modifier = Modifier.padding(top = MM.space.xs)
                        )
                    }
                    ActionPill("Set up", inverted = false, onClick = onOwnKey)
                }
            }
        }
        Text(
            "We tell you once, here. No pop-ups while you're working.",
            style = MM.type.caption, color = MM.colors.inkSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.l)
        )
    }
}

// ───────────────────────────── Pieces and copy ─────────────────────────────

/** What still works with no cloud AI. Copy from the approved mockup. */
internal val StillFreeItems: List<Pair<String, String>> = listOf(
    "Recording and notes on this phone" to "Private, offline, as many as you like",
    "Read to Me" to "Any note, read aloud",
    "Search and your saved lessons" to "Everything you already made",
    "Practice and Explain it aloud" to "From lessons you already have",
    "Journal, garden and tasks" to "Never counted, ever"
)

internal fun outOfTimeHeadline(aiTime: AiTime): String {
    val minutes = aiTime.listeningLimitSeconds / 60
    return when {
        !aiTime.isPaid && minutes > 0 -> "Your $minutes free minutes are used"
        aiTime.isPaid && aiTime.listeningLimitSeconds > 0 -> "Your ${aiTime.listeningLimitSeconds / 3600} hours are used"
        else -> "Your AI time is used up"
    }
}

/** Whole nights from [nowMs] to the refill; zero when it is already due or unknown. */
internal fun nightsUntilRefill(refillsAtMs: Long, nowMs: Long): Long {
    if (refillsAtMs <= 0L || refillsAtMs <= nowMs) return 0L
    return ceil((refillsAtMs - nowMs) / 86_400_000.0).toLong()
}

/** The small orb on the Pro card: indigo and full, whatever the person's current numbers. */
internal fun proPreview(aiTime: AiTime): AiTime = aiTime.copy(
    mood = GlowMood.PRO, fractionLeft = 1f,
    listeningUsedSeconds = 0, listeningLimitSeconds = PRO_LISTENING_SECONDS,
    thinkingUsed = 0, thinkingLimit = PRO_ACTIONS,
    isPaid = true, planLabel = "Pro"
)

/** Pro's allowance, from server/gemini-proxy/logic.js: 30 hours and 400 actions a month. */
private const val PRO_LISTENING_SECONDS = 30L * 3600
private const val PRO_ACTIONS = 400L

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text, style = MM.type.heading, color = MM.colors.ink,
        modifier = modifier.fillMaxWidth().padding(horizontal = MM.space.l).semantics { heading() }
    )
}

@Composable
private fun ActionPill(text: String, inverted: Boolean, onClick: () -> Unit) {
    val bg = if (inverted) MM.colors.onInk else MM.colors.ink
    val ink = if (inverted) MM.colors.ink else MM.colors.onInk
    Box(
        Modifier.heightIn(min = MMSize.minTouch).background(bg, MM.radius.pill)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = MM.space.l),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MM.type.bodyStrong, color = ink)
    }
}
