package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.usage.AiTimeEstimates
import com.craftflowtechnologies.meetingmind.core.usage.AiTimePrefs
import com.craftflowtechnologies.meetingmind.core.usage.AiUsageKind
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.core.usage.LedgerEntry
import com.craftflowtechnologies.meetingmind.core.usage.BuyTile
import com.craftflowtechnologies.meetingmind.core.usage.monthEntries
import com.craftflowtechnologies.meetingmind.ui.theme.AiMeterColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil

/** "Your AI time": the meters, what is left gets you, where it went, make it last, and the plan. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiTimeSheet(
    aiTime: AiTime,
    entries: List<LedgerEntry>,
    prefs: AiTimePrefs,
    nowMs: Long,
    orb: @Composable (AiTime, Dp) -> Unit,
    onPrefsChange: (AiTimePrefs) -> Unit,
    onSeePlans: () -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = MM.radius.sheet,
        containerColor = MM.colors.background
    ) {
        AiTimeSheetContent(aiTime, entries, prefs, nowMs, orb, onPrefsChange, onSeePlans, onManage)
    }
}

/** The sheet's body without the modal window, so it can be drawn in tests. */
@Composable
internal fun AiTimeSheetContent(
    aiTime: AiTime,
    entries: List<LedgerEntry>,
    prefs: AiTimePrefs,
    nowMs: Long,
    orb: @Composable (AiTime, Dp) -> Unit,
    onPrefsChange: (AiTimePrefs) -> Unit,
    onSeePlans: () -> Unit,
    onManage: () -> Unit
) {
    val averageMeeting = AiTimeEstimates.averageMeetingMinutes(entries)
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = MM.space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Header(aiTime)
        Spacer(Modifier.height(MM.space.l))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { orb(aiTime, 188.dp) }
        Text(
            headline(aiTime), style = MM.type.heading, color = MM.colors.ink,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = MM.space.s, start = MM.space.l, end = MM.space.l)
        )
        Text(
            subline(aiTime), style = MM.type.secondary, color = MM.colors.inkSecondary,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = MM.space.xs, start = MM.space.l, end = MM.space.l)
        )
        aiTime.founderUntilMs?.let { until ->
            Chip(
                text = "Founder boost: 1.5× until ${refillDate(until, short = true)}",
                icon = Icons.Outlined.Star,
                background = MM.colors.goldWash,
                ink = MM.colors.goldInk,
                modifier = Modifier.padding(top = MM.space.m)
            )
        }

        Column(Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.l).fillMaxWidth()) {
            MMCard(contentPadding = MM.space.l) {
                MeterRow(
                    title = "Listening",
                    caption = "Turning recordings and videos into notes in the cloud",
                    value = listeningValue(aiTime),
                    fraction = listeningUsedFraction(aiTime),
                    fillColor = meterColor(aiTime.listeningLeftFraction(), aiTime.isPaid)
                )
                Spacer(Modifier.height(MM.space.l))
                MeterRow(
                    title = "Thinking",
                    caption = "Asks, summaries, lessons, follow-ups",
                    value = thinkingValue(aiTime),
                    fraction = thinkingUsedFraction(aiTime),
                    fillColor = meterColor(aiTime.thinkingLeftFraction(), aiTime.isPaid)
                )
            }
        }

        SectionHeader(title = "What's left gets you", modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.xl))
        if (aiTime.mood == GlowMood.TESTING || aiTime.mood == GlowMood.UNKNOWN) {
            Text(
                if (aiTime.mood == GlowMood.TESTING) "Nothing is counted while testing." else "Estimates appear once your plan is known.",
                style = MM.type.secondary, color = MM.colors.inkSecondary,
                modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.s).fillMaxWidth()
            )
        } else {
            val tiles = if (aiTime.isPaid) {
                AiTimeEstimates.proTiles(aiTime.listeningLeftSeconds / 60, aiTime.thinkingLeft, averageMeeting)
            } else {
                AiTimeEstimates.freeTiles(aiTime.listeningLeftSeconds / 60, aiTime.thinkingLeft, averageMeeting)
            }
            Row(
                Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.s),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s)
            ) {
                tiles.forEach { Tile(it, Modifier.weight(1f)) }
            }
            Text(
                "Estimates from your own recent use. Any mix works.", style = MM.type.caption, color = MM.colors.inkSecondary,
                modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.s)
            )
        }

        Row(
            Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.xl),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Where it went", style = MM.type.heading, color = MM.colors.ink,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            Text("This month", style = MM.type.secondary, color = MM.colors.inkSecondary)
        }
        val rows = spentRows(monthEntries(entries, nowMs))
        MMCard(Modifier.padding(horizontal = MM.space.l), contentPadding = 0.dp) {
            if (rows.isEmpty()) {
                Text(
                    "Nothing used yet this month.", style = MM.type.secondary, color = MM.colors.inkSecondary,
                    modifier = Modifier.padding(MM.space.l)
                )
            }
            rows.forEachIndexed { i, row ->
                SpentRowView(row, showDivider = i < rows.lastIndex)
            }
        }

        SectionHeader(title = "Make it last", modifier = Modifier.padding(start = MM.space.l, end = MM.space.l, top = MM.space.xl))
        MMCard(Modifier.padding(horizontal = MM.space.l), contentPadding = 0.dp) {
            SwitchRow(
                title = "Short recordings on this phone",
                caption = "Under ${AiTimePrefs.SHORT_RECORDING_MINUTES} minutes never touch your AI time",
                checked = prefs.shortRecordingsOnPhone,
                onChange = { onPrefsChange(prefs.copy(shortRecordingsOnPhone = it)) }
            )
            SwitchRow(
                title = "Ask before long cloud jobs",
                caption = "Over ${AiTimePrefs.LONG_JOB_MINUTES} minutes, choose cloud or this phone",
                checked = prefs.askBeforeLongCloudJobs,
                onChange = { onPrefsChange(prefs.copy(askBeforeLongCloudJobs = it)) }
            )
        }
        Text(
            "Read to Me, search and on-phone notes are always free and never count.",
            style = MM.type.caption, color = MM.colors.inkSecondary, textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.s)
        )

        PlanCard(aiTime, refillDate(aiTime.refillsAtMs, short = true), onSeePlans, onManage)
    }
}

// ───────────────────────────── Pieces ─────────────────────────────

@Composable
private fun Header(aiTime: AiTime) {
    Row(
        Modifier.fillMaxWidth().padding(start = MM.space.l, end = MM.space.l, top = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Your AI time", style = MM.type.title, color = MM.colors.ink,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        Chip(text = aiTime.planLabel, background = MM.colors.accentWash, ink = MM.colors.accent)
    }
}

@Composable
private fun Chip(text: String, background: Color, ink: Color, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    Row(
        modifier.heightIn(min = MM.space.xl).background(background, MM.radius.pill).padding(horizontal = MM.space.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.size(MMSize.iconSmall)) }
        Text(text, style = MM.type.caption, color = ink)
    }
}

@Composable
private fun MeterRow(title: String, caption: String, value: String, fraction: Float, fillColor: Color) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$title: $value" }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.weight(1f))
            Text(value, style = MM.type.secondary, color = MM.colors.inkSecondary)
        }
        Text(caption, style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.xs))
        Box(
            Modifier.fillMaxWidth().padding(top = MM.space.s).height(8.dp).background(MM.colors.track, MM.radius.pill)
        ) {
            Box(
                Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(fillColor, MM.radius.pill)
            )
        }
    }
}

@Composable
private fun Tile(tile: BuyTile, modifier: Modifier) {
    MMCard(
        modifier.semantics(mergeDescendants = true) { contentDescription = "${tile.count} ${tile.what}" },
        contentPadding = MM.space.m
    ) {
        Text("${tile.count}", style = MM.type.title, color = MM.colors.ink)
        Text(tile.what, style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.xs))
    }
}

@Composable
private fun SpentRowView(row: SpentRow, showDivider: Boolean) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).padding(horizontal = MM.space.m, vertical = MM.space.s)
            .semantics(mergeDescendants = true) { contentDescription = "${row.title}, ${row.meta}, ${row.cost}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Box(
            Modifier.size(36.dp).background(row.tint.copy(alpha = 0.13f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(row.icon, contentDescription = null, tint = row.tint, modifier = Modifier.size(MMSize.iconSmall))
        }
        Column(Modifier.weight(1f)) {
            Text(row.title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(row.meta, style = MM.type.caption, color = MM.colors.inkSecondary)
        }
        Text(
            row.cost, style = MM.type.bodyStrong,
            color = if (row.onPhone) MM.colors.success else MM.colors.ink
        )
    }
    if (showDivider) {
        Box(Modifier.fillMaxWidth().padding(start = MM.space.m + 36.dp + MM.space.m).height(MMSize.hairline).background(MM.colors.lineSoft))
    }
}

@Composable
private fun SwitchRow(title: String, caption: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
            .clickable(role = Role.Switch, onClick = { onChange(!checked) })
            .padding(horizontal = MM.space.m, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MM.type.bodyStrong, color = MM.colors.ink)
            Text(caption, style = MM.type.caption, color = MM.colors.inkSecondary)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun PlanCard(aiTime: AiTime, refillDate: String, onSeePlans: () -> Unit, onManage: () -> Unit) {
    val paid = aiTime.isPaid
    MMCard(Modifier.padding(horizontal = MM.space.l).padding(top = MM.space.xl), contentPadding = MM.space.l) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (paid) "MeetingMind ${aiTime.planLabel}" else "Need more than 30 minutes?",
                    style = MM.type.bodyStrong, color = MM.colors.ink
                )
                Text(
                    if (paid) "Allowance refills $refillDate. Managed in Google Play." else "Pro gives you 30 hours a month and every extra.",
                    style = MM.type.caption, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
                )
            }
            PlanAction(if (paid) "Manage" else "See plans", if (paid) onManage else onSeePlans)
        }
    }
}

@Composable
private fun PlanAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = MMSize.minTouch).background(MM.colors.ink, MM.radius.pill)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = MM.space.l),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MM.type.bodyStrong, color = MM.colors.onInk)
    }
}

// ───────────────────────────── Text and numbers ─────────────────────────────

/** Formats a refill or founder date in the phone's zone, e.g. "1 Jan". Unknown reads as "next month". */
internal fun refillDate(ms: Long, short: Boolean = true): String {
    if (ms <= 0L) return "next month"
    val pattern = if (short) "d MMM" else "d MMMM yyyy"
    return Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern(pattern, Locale.getDefault()))
}

/** "18 min", "1h 5m", "24h". */
internal fun minutesText(minutes: Long): String {
    val m = minutes.coerceAtLeast(0)
    return when {
        m >= 60 && m % 60 == 0L -> "${m / 60}h"
        m >= 60 -> "${m / 60}h ${m % 60}m"
        else -> "$m min"
    }
}

internal fun headline(aiTime: AiTime): String = when (aiTime.mood) {
    GlowMood.TESTING -> "No limit while testing"
    GlowMood.RESTING -> "Resting till ${refillDate(aiTime.refillsAtMs)}"
    GlowMood.UNKNOWN -> "Checking your AI time"
    else -> "${minutesText(aiTime.listeningLeftSeconds / 60)} of AI time left"
}

internal fun subline(aiTime: AiTime): String {
    val refill = refillDate(aiTime.refillsAtMs)
    return when (aiTime.mood) {
        GlowMood.TESTING -> "Closed testing: nothing is counted"
        GlowMood.UNKNOWN -> "Connect to see how much is left"
        GlowMood.RESTING -> "Refills on $refill"
        else -> if (aiTime.isPaid) {
            "of ${aiTime.listeningLimitSeconds / 3600} h this month · refills $refill"
        } else {
            "of your ${aiTime.listeningLimitSeconds / 60} free minutes · refills $refill"
        }
    }
}

private fun listeningValue(aiTime: AiTime): String =
    if (aiTime.listeningLimitSeconds <= 0) "Not set"
    else "${minutesText(aiTime.listeningUsedSeconds / 60)} of ${minutesText(aiTime.listeningLimitSeconds / 60)}"

private fun thinkingValue(aiTime: AiTime): String =
    if (aiTime.thinkingLimit <= 0) "Not set" else "${aiTime.thinkingUsed} of ${aiTime.thinkingLimit}"

private fun listeningUsedFraction(aiTime: AiTime): Float =
    if (aiTime.listeningLimitSeconds <= 0) 0f else aiTime.listeningUsedSeconds.toFloat() / aiTime.listeningLimitSeconds

private fun thinkingUsedFraction(aiTime: AiTime): Float =
    if (aiTime.thinkingLimit <= 0) 0f else aiTime.thinkingUsed.toFloat() / aiTime.thinkingLimit

private fun AiTime.listeningLeftFraction(): Float =
    if (listeningLimitSeconds <= 0) 1f else listeningLeftSeconds.toFloat() / listeningLimitSeconds

private fun AiTime.thinkingLeftFraction(): Float =
    if (thinkingLimit <= 0) 1f else thinkingLeft.toFloat() / thinkingLimit

/** The bar colour: indigo on a paid plan, otherwise by how much is left. */
internal fun meterColor(leftFraction: Float, paid: Boolean): Color = when {
    paid -> AiMeterColors.pro
    leftFraction > 0.5f -> AiMeterColors.comfortable
    leftFraction > 0.2f -> AiMeterColors.low
    else -> AiMeterColors.nearlyOut
}

// ───────────────────────────── Where it went ─────────────────────────────

/** One row of "Where it went": a note (or "Asks and writing") with its cost this month. */
internal data class SpentRow(
    val title: String,
    val meta: String,
    val cost: String,
    val onPhone: Boolean,
    val icon: ImageVector,
    val tint: Color,
    val latestMs: Long
)

/** Groups this month's rows by note, newest first. On-phone rows are Free. Pure: tested. */
internal fun spentRows(monthRows: List<LedgerEntry>): List<SpentRow> =
    monthRows.groupBy { it.noteId ?: it.title }.values.map { rows ->
        val latest = rows.maxBy { it.atMs }
        val onPhone = rows.all { it.kind == AiUsageKind.ON_PHONE }
        val seconds = rows.sumOf { it.seconds }
        val actions = rows.sumOf { it.actions }
        val cost = when {
            onPhone -> "Free"
            seconds > 0 -> minutesText(ceil(seconds / 60.0).toLong().coerceAtLeast(1))
            actions == 1L -> "1 ask"
            else -> "$actions asks"
        }
        val kind = when {
            onPhone -> "On this phone"
            rows.any { it.kind == AiUsageKind.LISTENING } -> "Cloud transcription"
            else -> "AI asks and writing"
        }
        val day = Instant.ofEpochMilli(latest.atMs).atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        SpentRow(
            title = latest.title,
            meta = "$kind · $day",
            cost = cost,
            onPhone = onPhone,
            icon = when {
                onPhone -> Icons.Outlined.PhoneAndroid
                seconds > 0 -> Icons.Outlined.Mic
                else -> Icons.Outlined.ChatBubbleOutline
            },
            tint = when {
                onPhone -> AiMeterColors.onPhone
                seconds > 0 -> AiMeterColors.comfortable
                else -> AiMeterColors.actions
            },
            latestMs = latest.atMs
        )
    }.sortedByDescending { it.latestMs }

