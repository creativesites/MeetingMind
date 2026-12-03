package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.work.AttentionTone
import com.craftflowtechnologies.meetingmind.core.ui.work.TaskCheck
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveAvatar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCardShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.MiniTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInitials
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** The starter questions on the Ask card. Each opens the Ask sheet. */
private val AskStarters = listOf("What am I waiting for?", "What did we decide?", "What have I promised?")

/**
 * Promises: a segmented control between what you owe and what is owed to you. Each row has its tick; a late promise
 * someone owes you has Nudge. Owed to you ends with the waiting line, which opens Waiting on.
 */
@Composable
internal fun PromisesCard(
    side: PromiseSide,
    onSide: (PromiseSide) -> Unit,
    owe: List<WorkHomeTask>,
    oweTotal: Int,
    onAllTasks: () -> Unit,
    owed: List<WorkHomeTask>,
    owedTotal: Int,
    waitingLine: String?,
    onWaiting: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val oweSide = side == PromiseSide.YOU_OWE
    Column(modifier.fillMaxWidth().testTag("work_home_tasks")) {
        AliveLabel("Promises")
        Spacer(Modifier.height(MM.space.s))
        AliveSegmented(
            labels = listOf("You owe" + count(oweTotal), "Owed to you" + count(owedTotal)),
            selected = if (oweSide) 0 else 1,
            onSelect = { onSide(if (it == 0) PromiseSide.YOU_OWE else PromiseSide.OWED_TO_YOU) }
        )
        Spacer(Modifier.height(MM.space.s))
        AliveCard(contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)) {
            val rows = if (oweSide) owe else owed
            if (rows.isEmpty()) {
                Text(
                    if (oweSide) "Nothing due today. What you agree to in a meeting lands here with its date."
                    else "Nothing is owed to you right now.",
                    style = MM.type.secondary, color = c.inkSecondary,
                    modifier = Modifier.padding(horizontal = MM.space.s, vertical = MM.space.s)
                )
            }
            rows.forEach { t -> PromiseRow(t) }
            if (oweSide) {
                AliveRowAction("All tasks", onAllTasks, Modifier.padding(horizontal = MM.space.s))
            } else {
                waitingLine?.let {
                    Text(
                        it, style = MM.type.secondary, color = c.inkSecondary,
                        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onWaiting)
                            .padding(horizontal = MM.space.s, vertical = MM.space.m).testTag("work_home_waiting")
                    )
                }
            }
        }
    }
}

private fun count(n: Int): String = if (n > 0) " · $n" else ""

@Composable
private fun PromiseRow(t: WorkHomeTask) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().testTag("work_home_task_${t.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The tick sits on the row's first line, with its own 48 dp target.
        TaskCheck(checked = false, priority = if (t.overdue) 1 else 3, onToggle = { t.onToggle() })
        Column(
            Modifier.weight(1f).clickable(role = Role.Button, onClick = t.onOpen)
                .padding(start = MM.space.xs, top = MM.space.s, bottom = MM.space.s, end = MM.space.xs)
        ) {
            Text(t.title, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                t.line, style = MM.type.caption, color = if (t.overdue) c.danger else c.inkSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = MM.space.xs)
            )
        }
        if (t.overdue) t.onNudge?.let { AliveRowAction("Nudge", it, Modifier.padding(end = MM.space.xs)) }
    }
}

/**
 * Needs you: the ranked needs as cards. A card swipes away for this session only; its verb button still does the
 * real action.
 */
@Composable
internal fun NeedsSection(needs: List<PulseNeed>, total: Int, onDismiss: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("work_home_needs")) {
        AliveLabel("Needs you", trailing = total.takeIf { it > 0 }?.toString())
        Spacer(Modifier.height(MM.space.s))
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            needs.forEach { n -> key(n.key) { SwipeNeedCard(n, onDismiss = { onDismiss(n.key) }) } }
        }
    }
}

@Composable
private fun SwipeNeedCard(n: PulseNeed, onDismiss: () -> Unit) {
    val c = MM.colors
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val tone = when (n.tone) {
        AttentionTone.DANGER -> c.danger
        AttentionTone.WARNING -> c.warning
        else -> c.accent
    }
    AliveCard(
        Modifier.offset { IntOffset(offsetX.value.roundToInt(), 0) }
            .testTag("work_need_${n.key}")
            .pointerInput(n.key) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val far = abs(offsetX.value) > size.width * 0.3f
                        scope.launch {
                            if (far) {
                                offsetX.animateTo(if (offsetX.value < 0f) -size.width.toFloat() else size.width.toFloat(), tween(180))
                                onDismiss()
                            } else {
                                offsetX.animateTo(0f, spring())
                            }
                        }
                    },
                    onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                    onHorizontalDrag = { change, drag ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + drag) }
                    }
                )
            },
        onClick = n.onOpen,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Column(Modifier.weight(1f)) {
                AliveEyebrow(n.kind, color = tone)
                Text(
                    n.title, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = MM.space.xs)
                )
                Text(
                    n.line, style = MM.type.caption, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = MM.space.xs)
                )
            }
            AliveRowAction(n.verb, n.onVerb, filled = true)
        }
    }
}

/** The Inbox tray: what waits to be filed. It opens the Inbox. */
@Composable
internal fun InboxTray(count: Int, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_inbox"), onClick = onOpen, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(c.accentWash), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Inbox, null, tint = c.accent)
            }
            Column(Modifier.weight(1f)) {
                Text("Inbox", style = MM.type.bodyStrong, color = c.ink)
                Text(
                    if (count == 1) "1 item waiting to be filed" else "$count items waiting to be filed or transcribed",
                    style = MM.type.caption, color = c.inkSecondary
                )
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.inkFaint)
        }
    }
}

/** Projects as a carousel of cards, each with its tower in the project's colour. */
@Composable
internal fun ProjectsStrip(title: String, projects: List<WorkHomeLink>, onAll: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("work_home_projects"), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        SectionRow(title, onAll)
        LazyRow(contentPadding = PaddingValues(horizontal = MM.space.l), horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            items(projects, key = { it.id }) { p -> ProjectTowerCard(p) }
        }
    }
}

@Composable
private fun ProjectTowerCard(p: WorkHomeLink) {
    val c = MM.colors
    val tint = com.craftflowtechnologies.meetingmind.core.ui.work.projectColor(p.id)
    Column(
        Modifier.width(184.dp).testTag("work_home_project_${p.id}")
            .clip(AliveCardShape)
            .background(c.surfaceRaised)
            .border(BorderStroke(1.dp, c.lineSoft), AliveCardShape)
            .clickable(role = Role.Button, onClick = p.onOpen)
            .padding(14.dp)
    ) {
        MiniTower(color = tint, width = 36.dp)
        Text(
            p.name, style = MM.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = MM.space.s)
        )
        p.line?.let {
            Text(
                it, style = MM.type.caption, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = MM.space.xs)
            )
        }
    }
}

/** People as avatars in a row. Owes-you and you-owe show as a badge under the name. */
@Composable
internal fun PeopleStrip(title: String, people: List<WorkHomeLink>, onAll: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().testTag("work_home_people"), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        SectionRow(title, onAll)
        LazyRow(contentPadding = PaddingValues(horizontal = MM.space.l), horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
            items(people, key = { it.id }) { p -> PersonChip(p) }
        }
    }
}

@Composable
private fun PersonChip(p: WorkHomeLink) {
    val c = MM.colors
    Column(
        Modifier.width(76.dp).testTag("work_home_person_${p.id}")
            .clip(MM.radius.card)
            .clickable(role = Role.Button, onClick = p.onOpen)
            .padding(vertical = MM.space.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        AliveAvatar(
            initials = aliveInitials(p.name),
            color = com.craftflowtechnologies.meetingmind.core.ui.work.projectColor(p.id),
            size = 52.dp
        )
        Text(p.name, style = MM.type.caption, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        p.line?.let {
            Text(
                it, style = MM.type.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                color = if (it == "owes you") c.warning else c.accent
            )
        }
    }
}

/** The Ask card: one field and three starter questions. Each opens the Ask sheet. */
@Composable
internal fun AskCard(onAsk: () -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    AliveCard(modifier.testTag("work_home_ask"), onClick = onAsk, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            Icon(Icons.Rounded.Search, null, tint = c.inkMuted)
            Text("Ask about your work", style = MM.type.bodyStrong, color = c.ink)
        }
        Text(
            "Answers come from your meetings, with the moment each thing was said.",
            style = MM.type.caption, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
        )
        Column(Modifier.padding(top = MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            AskStarters.forEach { q -> AliveChip(label = q, onClick = onAsk) }
        }
    }
}

/** A section label with an All link on the right. */
@Composable
private fun SectionRow(title: String, onAll: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = MM.space.l),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AliveLabel(title, Modifier.weight(1f))
        AliveRowAction("All", onAll)
    }
}
