package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.WeekTotals
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkHomeCopy
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The moment card at the top of Today. Which card shows is decided by [WorkHomeRules.momentOf] from real state: a
 * meeting live now (red, Record this meeting); the next one (Up next, a time ring, Prepare and Record); meetings with
 * recordings to check (Review opens the Wrap-up); Friday afternoon (the week's figures, Weekly review); the start
 * (Record or write); or a free day with what the day held.
 */
@Composable
internal fun AliveTodayMoment(
    moment: HomeMoment,
    now: WorkNow,
    toReviewCount: Int,
    onReview: () -> Unit,
    /** The work week in figures, for the Friday card; null until they are read. */
    week: WeekTotals? = null,
    onWeeklyReview: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (moment) {
        HomeMoment.LIVE, HomeMoment.UP_NEXT -> (now as? WorkNow.Next)?.let { UpNextMoment(it, live = moment == HomeMoment.LIVE, modifier = modifier) }
        HomeMoment.REVIEW -> ReviewMoment(toReviewCount, onReview, modifier)
        HomeMoment.FRIDAY -> FridayMoment(week, onWeeklyReview, modifier)
        HomeMoment.START -> (now as? WorkNow.Free)?.let { StartMoment(it.onRecord, it.onWrite, modifier) }
        HomeMoment.FREE -> (now as? WorkNow.Free)?.let { FreeMoment(it.doneLine, it.onRecord, it.onWrite, modifier) }
    }
}

@Composable
private fun UpNextMoment(n: WorkNow.Next, live: Boolean, modifier: Modifier) {
    val c = MM.colors
    val accent = if (live) c.recording else c.accent
    AliveCard(modifier.testTag(if (live) "work_home_live" else "work_home_next"), contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Column(Modifier.weight(1f)) {
                AliveEyebrow(if (live) "Live now" else "Up next · ${n.whenLabel}", color = accent)
                Text(
                    n.title, style = MM.type.title, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = MM.space.xs)
                )
                n.withLine?.let {
                    Text(it, style = MM.type.secondary, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            n.minutesToGo?.let { TimeRing(it, accent) }
        }
        n.thenLine?.let {
            Text(it, style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.s))
        }
        Row(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            if (live) {
                AlivePrimaryButton("Record this meeting", n.onRecord, color = c.recording, icon = Icons.Rounded.FiberManualRecord)
            } else {
                AlivePrimaryButton("Record", n.onRecord, icon = Icons.Rounded.FiberManualRecord)
                AliveSecondaryButton("Prepare", n.onPrepare)
            }
        }
    }
}

/** The time to go, as a ring that fills across the hour before the meeting, with the minutes in its centre. */
@Composable
private fun TimeRing(minutesToGo: Int, color: Color) {
    val c = MM.colors
    val left = minutesToGo.coerceAtLeast(0)
    val target = 1f - left.coerceAtMost(60) / 60f
    val reduced = rememberAliveReducedMotion()
    val sweep by animateFloatAsState(target, if (reduced) snap() else tween(600), label = "time ring")
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val box = Size(size.width - stroke, size.height - stroke)
            drawArc(c.lineSoft, 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = box, style = Stroke(width = stroke))
            drawArc(
                color, -90f, 360f * sweep, useCenter = false, topLeft = Offset(inset, inset), size = box,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$left", style = MM.type.bodyStrong, color = c.ink)
            Text("min", style = MM.type.caption, color = c.inkMuted)
        }
    }
}

@Composable
private fun ReviewMoment(count: Int, onReview: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_review"), contentPadding = PaddingValues(18.dp)) {
        AliveEyebrow("To check", color = c.accent)
        Text(
            if (count == 1) "One meeting is ready to check" else "$count meetings are ready to check",
            style = MM.type.title, color = c.ink, modifier = Modifier.padding(top = MM.space.xs)
        )
        Text(
            "Check its tasks and decisions. Nothing is filed until you confirm it.",
            style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
        )
        Row(Modifier.padding(top = MM.space.m)) { AlivePrimaryButton("Review", onReview) }
    }
}

@Composable
private fun FridayMoment(week: WeekTotals?, onWeeklyReview: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_friday"), contentPadding = PaddingValues(18.dp)) {
        AliveEyebrow("Friday afternoon", color = c.accent)
        Text(
            "Your week is ready to review", style = MM.type.title, color = c.ink,
            modifier = Modifier.padding(top = MM.space.xs)
        )
        week?.let {
            Text(
                "${WorkHomeCopy.plural(it.meetings, "meeting")} · ${WorkHomeCopy.plural(it.promisesKept, "promise")} kept · " +
                    WorkHomeCopy.plural(it.decisions, "decision"),
                style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
            )
        }
        Row(Modifier.padding(top = MM.space.m)) { AlivePrimaryButton("Weekly review", onWeeklyReview) }
    }
}

@Composable
private fun StartMoment(onRecord: () -> Unit, onWrite: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_start"), contentPadding = PaddingValues(18.dp)) {
        AliveEyebrow("Start here", color = c.accent)
        Text(
            "Record your first conversation", style = MM.type.title, color = c.ink,
            modifier = Modifier.padding(top = MM.space.xs)
        )
        Text(
            "Work finds the decisions, the promises and who owes what. Or write a note to begin.",
            style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
        )
        Row(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            AlivePrimaryButton("Record", onRecord, icon = Icons.Rounded.FiberManualRecord)
            AliveSecondaryButton("Write a note", onWrite)
        }
    }
}

@Composable
private fun FreeMoment(doneLine: String?, onRecord: () -> Unit, onWrite: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_free"), contentPadding = PaddingValues(18.dp)) {
        AliveEyebrow("Today", color = c.accent)
        Text(
            "Nothing else on your calendar", style = MM.type.title, color = c.ink,
            modifier = Modifier.padding(top = MM.space.xs)
        )
        Text(
            doneLine?.let { "$it. Record a meeting or write a note, and it lands here." }
                ?: "Record a meeting or write a note, and it lands here with its tasks and decisions.",
            style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
        )
        Row(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            AlivePrimaryButton("Record", onRecord, icon = Icons.Rounded.FiberManualRecord)
            AliveSecondaryButton("Write a note", onWrite)
        }
    }
}
