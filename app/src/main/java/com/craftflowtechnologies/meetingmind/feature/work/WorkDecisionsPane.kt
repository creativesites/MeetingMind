package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.database.FindingRow
import com.craftflowtechnologies.meetingmind.core.work.RiskItem
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEmpty
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveKindPill
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSourceQuote
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The four chips of Work › Decisions. Requirements and Risks are shown for every profile; empty when unused. */
internal enum class DecisionChip(val label: String) { DECISIONS("Decisions"), QUESTIONS("Open questions"), RISKS("Risks"), REQUIREMENTS("Requirements") }

/** How long the DECIDED stamp stays on a card before the decision moves to In force. */
private const val STAMP_MS = 850L

/**
 * Work › Decisions: the decisions across every project. "To confirm" holds the proposed ones, with Confirm and Not
 * decided. Confirm stamps the card DECIDED and the decision moves to "In force", a timeline, newest first, with the
 * ones it replaced kept below. Open questions can be marked Answered. Rows open the moment the decision was said (the
 * evidence's start time, W-08), not the top of the recording.
 */
@Composable
internal fun WorkDecisionsPane(
    viewModel: WorkViewModel,
    onOpenMeeting: (String, Long?) -> Unit,
    modifier: Modifier = Modifier,
    initial: DecisionChip = DecisionChip.DECISIONS
) {
    var chip by rememberSaveable { mutableStateOf(initial) }
    val decisions by viewModel.decisionLog.collectAsState()
    val questions by viewModel.openQuestions.collectAsState()
    val requirements by remember(viewModel) { viewModel.work.observeRequirements() }.collectAsState(emptyList())
    var risks by remember { mutableStateOf<List<RiskItem>>(emptyList()) }
    // "Not decided" keeps the item out of To confirm for this visit; it does not change the item.
    var notDecided by remember { mutableStateOf(emptySet<String>()) }
    // Decisions being stamped right now: still listed under To confirm until the stamp has shown.
    var stamping by remember { mutableStateOf(emptySet<String>()) }
    var expanded by rememberSaveable { mutableStateOf<String?>(null) }
    val reduced = rememberAliveReducedMotion()
    val scope = rememberCoroutineScope()

    LaunchedEffect(chip) { risks = viewModel.loadAllRisks() }

    val proposed = decisions.filter { it.detail == "PROPOSED" && it.id !in notDecided }
    val active = decisions.filter { it.detail == "ACTIVE" }
    val replaced = decisions.filter { it.detail == "SUPERSEDED" }

    // Opens the recording at the moment the item was said: the evidence's start time (W-08).
    val openMoment: (String) -> Unit = { id ->
        scope.launch {
            val evidence = viewModel.evidenceOf(id)
            if (evidence != null) onOpenMeeting(evidence.first, evidence.second)
        }
    }
    // Confirm: stamp the card, let the stamp show, then the ViewModel moves the decision to ACTIVE (In force).
    val confirm: (String) -> Unit = { id ->
        if (id !in stamping) {
            stamping = stamping + id
            scope.launch {
                if (!reduced) delay(STAMP_MS)
                viewModel.work.confirmDecision(id)
                stamping = stamping - id
            }
        }
    }

    LazyColumn(
        modifier.fillMaxSize().testTag("work_decisions_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "chips") {
            AliveChipRow {
                DecisionChip.entries.forEach { c ->
                    val count = when (c) {
                        DecisionChip.DECISIONS -> proposed.size + active.size
                        DecisionChip.QUESTIONS -> questions.size
                        DecisionChip.RISKS -> risks.size
                        DecisionChip.REQUIREMENTS -> requirements.size
                    }
                    AliveChip(
                        label = c.label,
                        onClick = { chip = c },
                        tone = if (chip == c) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL,
                        count = count.toString()
                    )
                }
            }
        }
        when (chip) {
            DecisionChip.DECISIONS -> {
                if (proposed.isEmpty() && active.isEmpty() && replaced.isEmpty()) item(key = "empty-dec") {
                    AliveEmpty(
                        title = "No decisions yet",
                        line = "Decisions from your meetings build up here, newest first, each linked to the moment it was made.",
                        state = CompanionState.IDLE
                    )
                }
                if (proposed.isNotEmpty()) item(key = "h-confirm") {
                    AliveLabel("To confirm", color = aliveInk(MM.colors.warning), trailing = proposed.size.toString(), trailingColor = aliveInk(MM.colors.warning))
                }
                itemsIndexed(proposed, key = { _, d -> "c-" + d.id }) { i, d ->
                    ToConfirmCard(
                        d = d,
                        stamped = d.id in stamping,
                        onOpen = { openMoment(d.id) },
                        onConfirm = { confirm(d.id) },
                        onNotDecided = { notDecided = notDecided + d.id },
                        modifier = Modifier.aliveRise(i)
                    )
                }
                if (active.isNotEmpty()) item(key = "h-force") {
                    AliveLabel("In force", trailing = active.size.toString())
                }
                itemsIndexed(active, key = { _, d -> "f-" + d.id }) { i, d ->
                    val replaces = replacedDecisionOf(d, decisions)
                    TimelineEntry(
                        d = d,
                        expanded = expanded == d.id,
                        last = i == active.lastIndex,
                        onToggle = { expanded = if (expanded == d.id) null else d.id },
                        onOpen = { openMoment(d.id) },
                        replaces = replaces,
                        onOpenReplaces = { replaces?.let { openMoment(it.id) } }
                    )
                }
                if (replaced.isNotEmpty()) item(key = "h-replaced") {
                    AliveLabel("Replaced", trailing = replaced.size.toString())
                }
                if (replaced.isNotEmpty()) item(key = "c-replaced") {
                    AliveCard(contentPadding = PaddingValues(14.dp)) {
                        replaced.forEachIndexed { i, d ->
                            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MM.colors.lineSoft))
                            val replacer = replacingDecisionOf(d, decisions)
                            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { openMoment(d.id) }.padding(vertical = 8.dp)) {
                                Text(d.text, style = MM.type.bodyStrong, color = MM.colors.inkMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Text(sourceLine(d), style = MM.type.secondary, color = MM.colors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (replacer != null) ReplacementLine("Replaced by ${replacer.text}", onClick = { openMoment(replacer.id) })
                            }
                        }
                    }
                }
            }
            DecisionChip.QUESTIONS -> {
                if (questions.isEmpty()) item(key = "empty-q") {
                    AliveEmpty(
                        title = "No open questions",
                        line = "Questions left unanswered in your meetings gather here until someone answers them.",
                        state = CompanionState.IDLE
                    )
                }
                itemsIndexed(questions, key = { _, q -> "q-" + q.id }) { i, q ->
                    FindingCard(
                        d = q,
                        pill = "Question",
                        pillColor = MM.colors.accent,
                        onOpen = { openMoment(q.id) },
                        action = { AliveRowAction("Answered", { viewModel.resolveQuestion(q, null) }) },
                        modifier = Modifier.aliveRise(i)
                    )
                }
            }
            DecisionChip.RISKS -> {
                if (risks.isEmpty()) item(key = "empty-r") {
                    AliveEmpty(
                        title = "No risks logged",
                        line = "Risks identified in your meetings and notes gather here by severity.",
                        state = CompanionState.IDLE
                    )
                }
                itemsIndexed(risks, key = { _, r -> "r-" + r.id }) { i, r ->
                    val high = r.severity == "HIGH"
                    AliveCard(Modifier.aliveRise(i), contentPadding = PaddingValues(14.dp)) {
                        AliveKindPill(
                            r.severity.lowercase().replaceFirstChar { it.uppercase() },
                            if (high) MM.colors.danger else MM.colors.warning
                        )
                        Text(
                            r.title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                        val meta = listOfNotNull(r.meetingTitle, r.counterparty).joinToString(" · ")
                        if (meta.isNotEmpty()) Text(meta, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            DecisionChip.REQUIREMENTS -> {
                if (requirements.isEmpty()) item(key = "empty-req") {
                    AliveEmpty(
                        title = "No requirements yet",
                        line = "Requirements a meeting names, such as a deadline a client sets or a must-have, gather here.",
                        state = CompanionState.IDLE
                    )
                }
                itemsIndexed(requirements, key = { _, q -> "x-" + q.id }) { i, q ->
                    FindingCard(d = q, pill = "Needs", pillColor = MM.colors.success, onOpen = { openMoment(q.id) }, modifier = Modifier.aliveRise(i))
                }
            }
        }
    }
}

/** The one-line source of a finding: its meeting and the day it was said. */
private fun sourceLine(d: FindingRow): String =
    listOfNotNull(d.meetingTitle.takeIf { it.isNotBlank() }, dayLabel(d.createdAt)).joinToString(" · ")

/**
 * A proposed decision: its words as the quote (the play action opens the moment), then Confirm and Not decided. The
 * DECIDED stamp shows over the card while it is being confirmed.
 */
@Composable
private fun ToConfirmCard(
    d: FindingRow,
    stamped: Boolean,
    onOpen: () -> Unit,
    onConfirm: () -> Unit,
    onNotDecided: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxWidth()) {
        AliveCard(contentPadding = PaddingValues(16.dp)) {
            AliveKindPill("To confirm", aliveInk(MM.colors.warning))
            AliveSourceQuote(from = sourceLine(d), quote = d.text, onPlay = onOpen, modifier = Modifier.padding(top = 10.dp))
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AlivePrimaryButton("Confirm", onConfirm, Modifier.weight(1f))
                AliveSecondaryButton("Not decided", onNotDecided, Modifier.weight(1f))
            }
        }
        if (stamped) DecidedStamp(Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 12.dp))
    }
}

/** The DECIDED stamp: it lands large and tilted, then settles. Under reduced motion it is already in place. */
@Composable
private fun DecidedStamp(modifier: Modifier = Modifier) {
    val reduced = rememberAliveReducedMotion()
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduced) progress.animateTo(1f, tween(500)) }
    val ink = aliveInk(MM.colors.success)
    Text(
        "DECIDED",
        color = ink,
        fontSize = 14.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier
            .graphicsLayer {
                val k = progress.value
                scaleX = 1.8f - 0.8f * k
                scaleY = 1.8f - 0.8f * k
                rotationZ = -14f + 6f * k
                alpha = (k / 0.6f).coerceIn(0f, 1f)
            }
            .background(MM.colors.surfaceRaised, RoundedCornerShape(10.dp))
            .border(3.dp, ink, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
}

/**
 * One decision in force, on a vertical timeline: a dot on a rule, its day and meeting, its words, and a control that
 * expands to its source and the play action.
 */
@Composable
private fun TimelineEntry(
    d: FindingRow,
    expanded: Boolean,
    last: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    replaces: FindingRow? = null,
    onOpenReplaces: () -> Unit = {}
) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(22.dp).fillMaxHeight()) {
            if (!last) Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(MM.colors.lineSoft)
            )
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MM.colors.accent)
            )
        }
        Column(Modifier.weight(1f).padding(start = 8.dp, bottom = 14.dp)) {
            Text(sourceLine(d), style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            AliveCard(Modifier.padding(top = 6.dp), contentPadding = PaddingValues(14.dp)) {
                Text(
                    d.text, style = MM.type.bodyStrong, color = MM.colors.ink,
                    maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis
                )
                if (replaces != null) ReplacementLine(
                    "Replaced ${replaces.text} · ${dayLabel(replaces.createdAt)}",
                    onClick = onOpenReplaces
                )
                Box(
                    Modifier
                        .heightIn(min = 44.dp)
                        .clickable(role = Role.Button, onClick = onToggle),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        if (expanded) "Hide source" else "Show source",
                        color = MM.colors.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
                if (expanded) Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(
                        "Said in ${d.meetingTitle.ifBlank { "a recording" }}, ${dayLabel(d.createdAt).lowercase()}.",
                        style = MM.type.secondary, color = MM.colors.inkSecondary
                    )
                    AliveRowAction("Play this moment", onOpen, Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

/** A replaced-by line: its words, tappable to open the other decision's moment. The tap target is 44 dp tall. */
@Composable
private fun ReplacementLine(text: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.CenterStart
    ) {
        Text(text, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** A question, risk or requirement row: its kind, its words, and where it came from. Tapping the words opens the moment. */
@Composable
private fun FindingCard(
    d: FindingRow,
    pill: String,
    pillColor: Color,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    AliveCard(modifier, contentPadding = PaddingValues(14.dp)) {
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onOpen)) {
            AliveKindPill(pill, pillColor)
            Text(
                d.text, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            Text(sourceLine(d), style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        action?.let { a -> Row(Modifier.padding(top = 4.dp)) { a() } }
    }
}
