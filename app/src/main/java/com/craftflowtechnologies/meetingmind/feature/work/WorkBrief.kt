package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.craftflowtechnologies.meetingmind.core.work.WeekTotals
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkHomeCopy
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkHomeStats
import com.craftflowtechnologies.meetingmind.feature.work.home.WorkStatChips
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/**
 * Work Today is one object: the brief. It is a folder about the thing that matters now, and it
 * turns over through the day.
 *
 *  - [LIVE]: a meeting is on. Record it.
 *  - [BEFORE]: a meeting is close. What to walk in with, and the full brief one tap away.
 *  - [AFTER]: a recording is waiting to be wrapped up.
 *  - [BETWEEN]: no meeting is close, so the folder is the project in hand. Hand Zuri what you have.
 *  - [CLEAR]: nothing on the calendar and no project yet.
 *  - [FIRST_DAY]: nothing at all. No made-up figures: what Work does, and honest ways in.
 */
internal enum class BriefState { FIRST_DAY, LIVE, BEFORE, AFTER, BETWEEN, CLEAR }

/** One numbered line in the folder: what kind of thing it is, the thing, and where it came from. */
internal class BriefLine(
    val key: String,
    val kind: String,
    val text: String,
    val detail: String?,
    val late: Boolean = false,
    val onOpen: () -> Unit = {}
)

/** The folder as the screen draws it. Built by [WorkBriefRules.build] from what the home already knows. */
internal class WorkBrief(
    val state: BriefState,
    /** The folder's tab: "Before · in 20 min", "Between meetings", "After". */
    val tab: String,
    val title: String,
    /** One sentence, in Zuri's voice, that names only what the data holds. */
    val sentence: String,
    val lines: List<BriefLine>,
    /** How many more lines there are than the folder shows. */
    val more: Int,
    /** Stamped only when there is something real on every line shown before a meeting. */
    val ready: Boolean,
    val primary: BriefButton,
    val secondary: BriefButton?,
    /** Minutes to the meeting, for the ring; null when there is none or it is live. */
    val minutesToGo: Int? = null
)

internal class BriefButton(val label: String, val record: Boolean = false, val onClick: () -> Unit)

/** The rules behind the brief, as plain functions so they are unit-tested on the JVM. */
internal object WorkBriefRules {
    /** A meeting this close is the thing that matters now. Further off, the project in hand is. */
    const val BEFORE_WINDOW_MIN = 180
    const val LINES_SHOWN = 3

    fun stateOf(now: WorkNow, toReviewCount: Int, firstDay: Boolean, hasProject: Boolean): BriefState {
        val next = now as? WorkNow.Next
        return when {
            next != null && next.live -> BriefState.LIVE
            next != null && (next.minutesToGo ?: 0) <= BEFORE_WINDOW_MIN -> BriefState.BEFORE
            toReviewCount > 0 -> BriefState.AFTER
            firstDay -> BriefState.FIRST_DAY
            hasProject -> BriefState.BETWEEN
            else -> BriefState.CLEAR
        }
    }

    /**
     * The lines of the folder, most pressing first: what you owe that is late, a decision that is
     * waiting, what you owe today, then what is late from someone else. Nothing is invented; with
     * nothing pressing the folder has no lines.
     */
    fun lines(owe: List<WorkHomeTask>, owed: List<WorkHomeTask>, needs: List<PulseNeed>): List<BriefLine> {
        val decisions = needs.filter { it.kind == "Decision needed" }
        return buildList {
            owe.filter { it.overdue }.forEach { add(BriefLine("o-${it.id}", "You owe", it.title, it.line, late = true, onOpen = it.onOpen)) }
            decisions.forEach { add(BriefLine("d-${it.key}", "Decide", it.title, it.line, onOpen = it.onOpen)) }
            owe.filter { !it.overdue }.forEach { add(BriefLine("o-${it.id}", "You owe", it.title, it.line, onOpen = it.onOpen)) }
            owed.filter { it.overdue }.forEach { add(BriefLine("w-${it.id}", "Chase", it.title, it.line, late = true, onOpen = it.onOpen)) }
        }
    }

    fun tab(state: BriefState, now: WorkNow): String = when (state) {
        BriefState.LIVE -> "Live now"
        BriefState.BEFORE -> "Before · " + ((now as? WorkNow.Next)?.whenLabel?.lowercase() ?: "soon")
        BriefState.AFTER -> "After"
        BriefState.BETWEEN -> "Between meetings"
        BriefState.CLEAR -> "Today"
        BriefState.FIRST_DAY -> "Start here"
    }

    /** One sentence. It counts only what is in [lines]; it never says "ready" for an empty folder. */
    fun sentence(state: BriefState, now: WorkNow, lines: Int, toReviewCount: Int, inHand: WorkHomeLink?): String {
        val next = now as? WorkNow.Next
        val bring = when (lines) {
            0 -> null
            1 -> "One thing to walk in with."
            else -> "${numberWord(lines)} things to walk in with."
        }
        return when (state) {
            BriefState.LIVE -> "${next?.title ?: "Your meeting"} has started. Record it and I will keep the promises and decisions."
            BriefState.BEFORE -> listOfNotNull(
                "${next?.title ?: "Your meeting"} is ${next?.whenLabel?.lowercase() ?: "soon"}.",
                bring ?: "Nothing is owed or waiting, so you can walk in clear."
            ).joinToString(" ")
            BriefState.AFTER ->
                if (toReviewCount == 1) "One meeting is recorded and ready to wrap up. Nothing is filed until you confirm it."
                else "${numberWord(toReviewCount)} meetings are recorded and ready to wrap up. Nothing is filed until you confirm it."
            BriefState.BETWEEN -> listOfNotNull(
                inHand?.let { "${it.name} is the project in hand." },
                next?.let { "${it.title} is ${it.whenLabel.lowercase()}." },
                when (lines) {
                    0 -> "Nothing is pressing. Hand me what you have been working on and I will file it."
                    1 -> "One thing needs you."
                    else -> "${numberWord(lines)} things need you."
                }
            ).joinToString(" ")
            BriefState.CLEAR -> (now as? WorkNow.Free)?.doneLine?.let { "$it. Nothing else is on the calendar." }
                ?: "Nothing is on the calendar today."
            BriefState.FIRST_DAY -> "Work keeps what your meetings and your notes decide: the promises, the decisions and who owes what."
        }
    }

    /** "Two", "Three" … up to twelve; figures after that. A sentence should not open with a digit. */
    fun numberWord(n: Int): String = listOf(
        "No", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve"
    ).getOrNull(n) ?: n.toString()

    fun build(model: WorkHomeModel): WorkBrief {
        val inHand = model.projects.firstOrNull()
        val state = stateOf(model.now, model.toReviewCount, model.firstDay, inHand != null)
        val next = model.now as? WorkNow.Next
        val free = model.now as? WorkNow.Free
        val all = if (state == BriefState.FIRST_DAY || state == BriefState.AFTER || state == BriefState.LIVE) emptyList()
        else lines(model.tasks, model.owed, model.needs)
        val shown = all.take(LINES_SHOWN)
        val record = BriefButton("Record", record = true) { next?.onRecord?.invoke() ?: free?.onRecord?.invoke() }
        val paste = BriefButton(inHand?.let { "Hand Zuri something" } ?: "Paste something") { model.onPaste(inHand?.id) }
        val (primary, secondary) = when (state) {
            BriefState.LIVE -> BriefButton("Record this meeting", record = true) { next?.onRecord?.invoke() } to
                BriefButton("Open the brief") { next?.onPrepare?.invoke() }
            BriefState.BEFORE -> BriefButton("Open the brief") { next?.onPrepare?.invoke() } to record
            BriefState.AFTER -> BriefButton("Wrap it up", onClick = model.onReview) to null
            BriefState.BETWEEN -> BriefButton("Open ${inHand?.name ?: "the project"}") { inHand?.onOpen?.invoke() } to paste
            BriefState.CLEAR -> record to BriefButton("Write a note") { free?.onWrite?.invoke() }
            BriefState.FIRST_DAY -> BriefButton("Record a conversation", record = true) { free?.onRecord?.invoke() } to paste
        }
        return WorkBrief(
            state = state,
            tab = tab(state, model.now),
            title = when (state) {
                BriefState.LIVE, BriefState.BEFORE -> next?.title ?: "Your meeting"
                BriefState.AFTER -> if (model.toReviewCount == 1) "One meeting to wrap up" else "${model.toReviewCount} meetings to wrap up"
                BriefState.BETWEEN -> inHand?.name ?: "Your work"
                BriefState.CLEAR -> "A clear day"
                BriefState.FIRST_DAY -> "Welcome to Work"
            },
            sentence = sentence(state, model.now, all.size, model.toReviewCount, inHand),
            lines = shown,
            more = all.size - shown.size,
            ready = state == BriefState.BEFORE && shown.isNotEmpty(),
            primary = primary,
            secondary = secondary,
            minutesToGo = if (state == BriefState.BEFORE) next?.minutesToGo else null
        )
    }
}

/** The folder: a tab, a title, one sentence, up to three numbered lines, and one button that matters. */
@Composable
internal fun WorkBriefCard(brief: WorkBrief, withLine: String?, thenLine: String?, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    val live = brief.state == BriefState.LIVE
    val accent = if (live) c.recording else c.accent
    Column(modifier.fillMaxWidth().testTag("work_brief_${brief.state.name.lowercase()}")) {
        // The folder's tab sits on the card's top edge.
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).background(c.surfaceRaised)
                    .padding(horizontal = MM.space.m, vertical = MM.space.s)
            ) { AliveEyebrow(brief.tab, color = accent) }
            Box(Modifier.weight(1f))
            if (brief.ready) ReadyStamp()
        }
        AliveCard(contentPadding = PaddingValues(18.dp), shape = RoundedCornerShape(topStart = 0.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 20.dp)) {
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                Column(Modifier.weight(1f)) {
                    Text(brief.title, style = MM.type.title, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    withLine?.let { Text(it, style = MM.type.secondary, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
                brief.minutesToGo?.takeIf { it <= 60 }?.let { BriefTimeRing(it, accent) }
            }
            if (brief.lines.isNotEmpty()) {
                Column(Modifier.padding(top = MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    brief.lines.forEachIndexed { i, line -> BriefLineRow(i + 1, line) }
                }
            }
            if (brief.more > 0) {
                Text(
                    "${brief.more} more",
                    style = MM.type.bodyStrong, color = c.accent,
                    modifier = Modifier.heightIn(min = MMSize.minTouch).clickable(role = Role.Button, onClick = onMore).padding(top = MM.space.s).testTag("work_brief_more")
                )
            }
            thenLine?.let { Text(it, style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = MM.space.s)) }
            Row(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                AlivePrimaryButton(
                    brief.primary.label, brief.primary.onClick,
                    modifier = Modifier.testTag("work_brief_primary"),
                    color = if (live) c.recording else c.accent,
                    icon = if (brief.primary.record) Icons.Rounded.FiberManualRecord else null
                )
                brief.secondary?.let {
                    AliveSecondaryButton(it.label, it.onClick, modifier = Modifier.testTag("work_brief_secondary"), icon = if (it.record) Icons.Rounded.FiberManualRecord else null)
                }
            }
        }
    }
}

@Composable
private fun BriefLineRow(number: Int, line: BriefLine) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).clickable(role = Role.Button, onClick = line.onOpen).testTag("work_brief_line"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        Box(Modifier.size(26.dp).clip(CircleShape).background(if (line.late) c.warning.copy(alpha = 0.16f) else c.accentWash), contentAlignment = Alignment.Center) {
            Text("$number", style = MM.type.caption, color = if (line.late) c.warning else c.accent)
        }
        Column(Modifier.weight(1f)) {
            AliveEyebrow(line.kind, color = if (line.late) c.warning else c.inkMuted)
            Text(line.text, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            line.detail?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MM.type.caption, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** "Ready", stamped on the folder when every line shown has something real behind it. */
@Composable
private fun ReadyStamp() {
    val c = MM.colors
    Box(
        Modifier.border(1.5.dp, c.accent, RoundedCornerShape(6.dp)).padding(horizontal = MM.space.s, vertical = 2.dp).testTag("work_brief_ready")
    ) { AliveEyebrow("Ready", color = c.accent) }
}

/**
 * The one field on Work: paste, ask or tell Zuri. Tapping it opens Zuri; the paste button takes
 * what is on the clipboard straight to "Hand it to Zuri".
 */
@Composable
internal fun ZuriField(onAsk: () -> Unit, onPaste: () -> Unit, modifier: Modifier = Modifier, hint: String = WorkBriefCopy.FIELD_HINT) {
    val c = MM.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(CircleShape).background(c.surfaceRaised).border(1.dp, c.line, CircleShape)
            .clickable(role = Role.Button, onClick = onAsk).padding(start = MM.space.m, end = MM.space.xs).testTag("work_zuri_field"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MM.space.s)
    ) {
        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.accent)
        Text(hint, style = MM.type.body, color = c.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(
            Modifier.size(MMSize.minTouch).clip(CircleShape).clickable(role = Role.Button, onClick = onPaste)
                .semantics { contentDescription = "Paste for Zuri to file" }.testTag("work_zuri_field_paste"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = c.inkSecondary) }
    }
}

/** The time to go, as a ring that fills across the hour before the meeting, with the minutes in its centre. */
@Composable
private fun BriefTimeRing(minutesToGo: Int, color: Color) {
    val c = MM.colors
    val left = minutesToGo.coerceAtLeast(0)
    val target = 1f - left.coerceAtMost(60) / 60f
    val reduced = rememberAliveReducedMotion()
    val sweep by animateFloatAsState(target, if (reduced) snap() else tween(600), label = "time ring")
    Box(Modifier.size(64.dp).testTag("work_brief_ring"), contentAlignment = Alignment.Center) {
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

/** Friday afternoon: the week in figures, and the way to its review. */
@Composable
internal fun FridayLine(week: WeekTotals?, onWeeklyReview: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_friday"), onClick = onWeeklyReview, contentPadding = PaddingValues(16.dp)) {
        AliveEyebrow("Friday afternoon", color = c.accent)
        Text(WorkBriefCopy.FRIDAY, style = MM.type.bodyStrong, color = c.ink, modifier = Modifier.padding(top = MM.space.xs))
        week?.let {
            Text(
                "${WorkHomeCopy.plural(it.meetings, "meeting")} · ${WorkHomeCopy.plural(it.promisesKept, "promise")} kept · " +
                    WorkHomeCopy.plural(it.decisions, "decision"),
                style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
            )
        }
    }
}

/**
 * Promises: the ledger of what you owe and what is owed to you, and the decisions, behind one
 * place in the bar. The streak and momentum sit here, where they mean something.
 */
@Composable
internal fun WorkPromisesPane(
    decisions: Boolean,
    onSwitch: (decisions: Boolean) -> Unit,
    stats: WorkHomeStats,
    ledger: @Composable () -> Unit,
    decisionsPane: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxSize().testTag("work_promises")) {
        if (stats.loaded) WorkStatChips(stats.streak, stats.momentum, Modifier.padding(horizontal = MM.space.l).padding(bottom = MM.space.s))
        AliveSegmented(
            labels = listOf("Promises", "Decisions"),
            selected = if (decisions) 1 else 0,
            onSelect = { onSwitch(it == 1) },
            modifier = Modifier.padding(horizontal = MM.space.l).padding(bottom = MM.space.s)
        )
        Box(Modifier.weight(1f).fillMaxWidth()) { if (decisions) decisionsPane() else ledger() }
    }
}

internal object WorkBriefCopy {
    const val FIELD_HINT = "Paste, ask or tell Zuri…"
    const val FRIDAY = "Your week is ready to review"
}
