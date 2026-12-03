@file:OptIn(ExperimentalLayoutApi::class)

package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.work.ChangeProposal
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.SignalView
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveKindPill
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSourceQuote
import com.craftflowtechnologies.meetingmind.feature.work.alive.rememberAliveReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlinx.coroutines.launch

/*
 * The Wrap-up as a card deck (design/work-alive/WrapUp.dc.html). One finding at a time, the next two peeking behind.
 * Keep is a drag right or the check; Drop is a drag left or the cross; Fix opens the edit. Nothing is saved until Done.
 */

/** The kinds of card in the deck. Each has one colour, see [wrapKindColor]. */
internal enum class WrapKind { DECISION, YOU_OWE, THEY_OWE, CHANGE, QUESTION, UNCLEAR, MORE }

/**
 * One thing to check. [finding], [change] or [signal] says what it is, so the screen can keep, drop or fix it
 * through the ViewModel. [quote] is only there when the recording has the words (changes and signals).
 */
internal data class WrapCard(
    val id: String,
    val kind: WrapKind,
    val kindLabel: String,
    val title: String,
    val facts: List<Pair<String, String>> = emptyList(),
    val quote: String? = null,
    val who: String? = null,
    val startMs: Long? = null,
    val finding: Finding? = null,
    val change: ChangeProposal? = null,
    val signal: SignalView? = null
) {
    /**
     * A dropped card can come back: a finding (the ViewModel's undo restores the row), a change or a signal (the saved
     * dismissed set gives the id back). Every card the deck shows is one of these.
     */
    val undoableDrop: Boolean get() = finding != null || change != null || signal != null
}

/** The last choice in the deck, so Undo can take it back. [index] is where the card sat in the deck. */
internal data class WrapChoice(val card: WrapCard, val keep: Boolean, val index: Int)

private fun playable(ms: Long?): Long? = ms?.takeIf { it > 0L }

/** The deck's cards, in the order the Wrap-up lists them. Changes and signals already kept are left out. */
internal fun wrapCardsOf(page: WrapUpPage): List<WrapCard> {
    fun owner(f: Finding) = if (f.isMine) "You" else f.ownerName ?: "Unassigned"
    fun plain(f: Finding, kind: WrapKind) = WrapCard(
        id = f.id, kind = kind, kindLabel = kind.label(), title = f.text, startMs = playable(f.startMs), finding = f
    )
    fun task(f: Finding, kind: WrapKind) = WrapCard(
        id = f.id, kind = kind, kindLabel = kind.label(), title = f.text,
        facts = listOf(
            "Who" to owner(f),
            "When" to (dueLabel(f.dueAt, true)?.first ?: f.dueText?.takeIf { it.isNotBlank() } ?: "No date")
        ),
        who = owner(f), startMs = playable(f.startMs), finding = f
    )
    return buildList {
        page.decisions.forEach { add(plain(it, WrapKind.DECISION)) }
        page.myTasks.forEach { add(task(it, WrapKind.YOU_OWE)) }
        page.theirTasks.forEach { add(task(it, WrapKind.THEY_OWE)) }
        page.changes.filter { it.id !in page.confirmedChanges }.forEach { p ->
            add(
                WrapCard(
                    id = p.id, kind = WrapKind.CHANGE, kindLabel = WrapKind.CHANGE.label(), title = p.newText,
                    facts = listOf("Was" to p.target.text), quote = p.quote.takeIf { it.isNotBlank() },
                    startMs = playable(p.startMs), change = p
                )
            )
        }
        page.questions.forEach { add(plain(it, WrapKind.QUESTION)) }
        page.unclear.forEach { s ->
            add(
                WrapCard(
                    id = s.id, kind = WrapKind.UNCLEAR, kindLabel = WrapKind.UNCLEAR.label(), title = s.text,
                    quote = s.quote.takeIf { it.isNotBlank() }, startMs = playable(s.startMs), signal = s
                )
            )
        }
        page.more.filter { it.id !in page.added }.forEach { s ->
            add(
                WrapCard(
                    id = s.id, kind = WrapKind.MORE,
                    kindLabel = s.kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() },
                    title = s.text, quote = s.quote.takeIf { it.isNotBlank() }, startMs = playable(s.startMs), signal = s
                )
            )
        }
    }
}

private fun WrapKind.label(): String = when (this) {
    WrapKind.DECISION -> "Decision"
    WrapKind.YOU_OWE -> "You owe"
    WrapKind.THEY_OWE -> "They owe"
    WrapKind.CHANGE -> "Change"
    WrapKind.QUESTION -> "Question"
    WrapKind.UNCLEAR -> "Unclear promise"
    WrapKind.MORE -> "Found"
}

/** The one colour of each kind, the same as on every Work page. */
@Composable
internal fun wrapKindColor(kind: WrapKind): Color {
    val c = MM.colors
    return when (kind) {
        WrapKind.DECISION -> WorkAliveColors.KindDecision
        WrapKind.YOU_OWE -> c.accent
        WrapKind.THEY_OWE -> WorkAliveColors.KindTheyOwe
        WrapKind.CHANGE -> WorkAliveColors.KindChange
        WrapKind.QUESTION -> WorkAliveColors.KindQuestion
        WrapKind.UNCLEAR -> c.warning
        WrapKind.MORE -> WorkAliveColors.KindRisk
    }
}

/** Distance, in dp, a drag must pass to be a keep or a drop. Past it, the card flies off. */
private val DecideDistance = 90.dp
private val FlyDistance = 480.dp
private const val FlyMs = 260

/**
 * The deck and its round buttons. [queue] is the cards still to check, the top one first. [firstPosition] and
 * [total] give the "3 of 7" on the top card. Keep and drop fly the card off; with reduced motion it just goes.
 */
@Composable
internal fun AliveWrapDeckArea(
    queue: List<WrapCard>,
    firstPosition: Int,
    total: Int,
    onKeep: (WrapCard) -> Unit,
    onDrop: (WrapCard) -> Unit,
    onFix: (WrapCard) -> Unit,
    onPlay: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val reduced = rememberAliveReducedMotion()
    val density = LocalDensity.current
    val decidePx = with(density) { DecideDistance.toPx() }
    val flyPx = with(density) { FlyDistance.toPx() }
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var flying by remember { mutableStateOf(false) }
    val top = queue.firstOrNull()
    // Read at the moment of a gesture, so the drag handlers never hold an old card or callback.
    val topNow by rememberUpdatedState(top)
    val keepNow by rememberUpdatedState(onKeep)
    val dropNow by rememberUpdatedState(onDrop)
    val reducedNow by rememberUpdatedState(reduced)

    // A new top card starts at rest.
    LaunchedEffect(top?.id) {
        offsetX.snapTo(0f)
        flying = false
    }

    fun fly(keep: Boolean) {
        val card = topNow ?: return
        if (flying) return
        flying = true
        scope.launch {
            if (!reducedNow) offsetX.animateTo(if (keep) flyPx else -flyPx, tween(FlyMs))
            if (keep) keepNow(card) else dropNow(card)
        }
    }

    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().weight(1f).wrapContentHeight(Alignment.CenterVertically).heightIn(max = 480.dp).fillMaxHeight().padding(horizontal = 16.dp)) {
            val visible = queue.take(3)
            // Deepest first, so the top card is drawn last, over the others.
            visible.indices.reversed().forEach { depth ->
                val card = visible[depth]
                key(card.id) {
                    val drag = if (depth == 0) {
                        Modifier.pointerInput(card.id) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val x = offsetX.value
                                    when {
                                        x > decidePx -> fly(true)
                                        x < -decidePx -> fly(false)
                                        else -> scope.launch { offsetX.animateTo(0f, spring()) }
                                    }
                                },
                                onDragCancel = { scope.launch { offsetX.animateTo(0f, spring()) } },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    if (!flying) scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                                }
                            )
                        }
                    } else Modifier
                    WrapDeckCard(
                        card = card,
                        depth = depth,
                        position = firstPosition + depth,
                        total = total,
                        dragX = if (depth == 0) offsetX.value else 0f,
                        decidePx = decidePx,
                        dragModifier = drag,
                        onPlay = onPlay
                    )
                }
            }
        }
        if (top != null) {
            val fixable = top.finding != null || top.kind == WrapKind.UNCLEAR
            Row(
                Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                WrapRoundButton("Drop this one", Icons.Rounded.Close, c.danger, 64.dp, 26.dp, filled = false, enabled = !flying) { fly(false) }
                WrapRoundButton("Fix this one", Icons.Rounded.Edit, c.ink, 52.dp, 20.dp, filled = false, enabled = fixable && !flying) { onFix(top) }
                WrapRoundButton("Keep this one", Icons.Rounded.Check, WorkAliveColors.OnScene, 64.dp, 28.dp, filled = true, enabled = !flying) { fly(true) }
            }
        }
    }
}

/** One card of the deck: kind pill, the words, who and when, the moment it was said. Drag it for keep or drop. */
@Composable
private fun WrapDeckCard(
    card: WrapCard,
    depth: Int,
    position: Int,
    total: Int,
    dragX: Float,
    decidePx: Float,
    dragModifier: Modifier,
    onPlay: (Long?) -> Unit
) {
    val c = MM.colors
    val accent = wrapKindColor(card.kind)
    val shape = RoundedCornerShape(28.dp)
    val keepStrength = (dragX / decidePx).coerceIn(0f, 1f)
    val dropStrength = (-dragX / decidePx).coerceIn(0f, 1f)
    val whoWhen = listOfNotNull(card.who, card.startMs?.let { formatTime(it) }).joinToString(" · ")
    val playMs = card.startMs
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = dragX
                translationY = depth * 12.dp.toPx()
                val s = 1f - depth * 0.045f
                scaleX = s
                scaleY = s
                rotationZ = dragX / 22f
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .shadow(if (c.isDark) 0.dp else 12.dp, shape, ambientColor = c.ink.copy(alpha = 0.08f), spotColor = c.ink.copy(alpha = if (depth == 0) 0.16f else 0.08f))
            .clip(shape)
            .background(c.surfaceRaised)
            .border(1.dp, c.lineSoft, shape)
            .then(dragModifier)
            .semantics { contentDescription = "${card.kindLabel}: ${card.title}" }
    ) {
        Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(4.dp).background(accent))
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AliveKindPill(card.kindLabel, accent)
                Spacer(Modifier.weight(1f))
                Text("$position of $total", color = c.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            Text(
                card.title, color = c.ink,
                style = MM.type.title.copy(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.padding(top = 16.dp)
            )
            if (card.kind == WrapKind.UNCLEAR) {
                Text("Who owes this, and when? It wasn't clear.", color = c.warning, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            }
            if (card.facts.isNotEmpty()) {
                FlowRow(
                    Modifier.padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    card.facts.forEach { (label, value) -> WrapFact(label, value) }
                }
            }
            Spacer(Modifier.weight(1f))
            val quote = card.quote
            if (quote != null) {
                val play: (() -> Unit)? = playMs?.let { ms -> { onPlay(ms) } }
                AliveSourceQuote(from = whoWhen, quote = quote, onPlay = play)
            } else {
                if (whoWhen.isNotEmpty()) {
                    Text(whoWhen, color = c.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
                }
                if (playMs != null) WrapPlayRow(playMs) { onPlay(playMs) }
            }
        }
        if (depth == 0) {
            WrapStamp("KEEP", c.success, keepStrength, -12f, Modifier.align(Alignment.TopStart).padding(start = 20.dp, top = 22.dp))
            WrapStamp("DROP", c.danger, dropStrength, 12f, Modifier.align(Alignment.TopEnd).padding(end = 20.dp, top = 22.dp))
        }
    }
}

/** A KEEP or DROP stamp that fades in with the drag and tilts the way the card leans. Never read aloud. */
@Composable
private fun WrapStamp(word: String, color: Color, strength: Float, angle: Float, modifier: Modifier) {
    if (strength <= 0f) return
    Text(
        word,
        modifier = modifier
            .graphicsLayer {
                alpha = strength
                rotationZ = angle
            }
            .border(3.dp, color, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clearAndSetSemantics {},
        color = color,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold
    )
}

@Composable
private fun WrapFact(label: String, value: String) {
    val c = MM.colors
    Row(
        Modifier.height(32.dp).clip(CircleShape).background(c.surfaceSunk).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = c.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(6.dp))
        Text(value, color = c.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** For a finding, which has no words of its own to quote: a play row for the moment it was said. */
@Composable
private fun WrapPlayRow(ms: Long, onClick: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceSunk)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, null, tint = c.onAccent, modifier = Modifier.size(18.dp))
        }
        Text("Play from ${formatTime(ms)}", color = c.ink, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
    }
}

/** A round button under the deck: 44 dp at least, with a name for the screen reader. */
@Composable
private fun WrapRoundButton(
    description: String,
    icon: ImageVector,
    tint: Color,
    size: Dp,
    iconSize: Dp,
    filled: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val c = MM.colors
    Box(
        Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                when {
                    filled && enabled -> c.success
                    filled -> c.surfaceSunk
                    else -> c.surfaceRaised
                }
            )
            .border(1.dp, if (filled) Color.Transparent else c.line, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, null, tint = if (enabled) tint else c.inkMuted, modifier = Modifier.size(iconSize))
    }
}

/**
 * The progress bar: one segment per card, coloured by kind; kept segments are full, dropped ones are grey, the one
 * being checked is lighter. [line] says where the person is; the counts and Undo sit under it.
 */
@Composable
internal fun AliveWrapProgress(
    segments: List<Color>,
    line: String,
    kept: Int,
    dropped: Int,
    undoEnabled: Boolean,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        if (segments.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                segments.forEach { color ->
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(line, color = c.inkMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("Kept $kept · Dropped $dropped", color = c.inkMuted, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            Box(
                Modifier
                    .heightIn(min = 44.dp)
                    .clickable(enabled = undoEnabled, role = Role.Button, onClick = onUndo)
                    .padding(start = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Undo", color = if (undoEnabled) c.accent else c.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
