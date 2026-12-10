package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.work.AgendaKind
import com.craftflowtechnologies.meetingmind.core.work.AgendaLine
import com.craftflowtechnologies.meetingmind.core.work.Channel
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.ItemRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.LastMeeting
import com.craftflowtechnologies.meetingmind.core.work.OutgoingMessage
import com.craftflowtechnologies.meetingmind.core.work.Pulse
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import com.craftflowtechnologies.meetingmind.core.work.PrepProse
import com.craftflowtechnologies.meetingmind.core.work.PulseEvent
import com.craftflowtechnologies.meetingmind.core.work.Send
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSnackbarHost
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSourceQuote
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTileShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuriLine
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/*
 * Prepare, one design (design/work-alive/Prepare.dc.html). The full screen and the sheet both render
 * [AlivePrepareContent]; they differ only in the close control and the top-right link. Every figure comes from the
 * [PrepPack] the entry point loads. Nothing is sent, filed or marked without one tap from the person.
 */

/** The notes filed for a target: a person's or project's notes, or the event's project notes. */
internal fun alivePrepareMaterialFlow(viewModel: WorkViewModel, target: PrepTarget, projectId: String?): Flow<List<Note>> = when (target) {
    is PrepTarget.Entity -> when (target.type) {
        ContextType.PERSON -> viewModel.notesWith(target.id)
        ContextType.PROJECT -> viewModel.notesIn(target.id)
        ContextType.ORG -> flowOf(emptyList<Note>())
    }
    is PrepTarget.Event -> projectId?.let { viewModel.notesIn(it) } ?: flowOf(emptyList<Note>())
}

/**
 * Sets an item's status from the person's tap ("Mark done", and "Undo" putting it back). Writes through the same
 * repository the Work ViewModel uses, on the app's scope so it finishes even if the sheet closes.
 */
@Composable
internal fun rememberAlivePrepareStatusSetter(): (ItemEntity, ItemStatus) -> Unit {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember(context, scope) {
        { item: ItemEntity, status: ItemStatus ->
            scope.launch { ItemRepository(MeetMindDatabase.getInstance(context)).setStatus(item.id, status) }
            Unit
        }
    }
}

/** Opens the share sheet with the agenda as plain text. Called only from the "Send agenda" tap. */
internal fun aliveSendAgenda(context: Context, headline: String, lines: List<AgendaLine>) {
    if (lines.isEmpty()) return
    val body = buildString {
        append("Agenda for ").append(headline).append("\n\n")
        lines.forEachIndexed { i, line -> append(i + 1).append(". ").append(line.text).append('\n') }
    }.trimEnd()
    Send.send(context, Channel.SHARE, OutgoingMessage("Agenda: $headline", body), emptyList())
}

/**
 * Prepare: the sky with the meeting, the companion's one line, last time with its quote, what is owed both ways, the
 * suggested agenda, the material and the record button. [isSheet] picks the close control and the sheet's
 * "Open full screen" link. Stateful only for what the person changes here: done items, raised items and the agenda
 * toggles, each with an Undo toast.
 */
@Composable
internal fun AlivePrepareContent(
    target: PrepTarget?,
    headline: String,
    pack: PrepPack?,
    material: List<Note>,
    prose: PrepProse?,
    isSheet: Boolean,
    onBack: () -> Unit,
    onOpenFull: (() -> Unit)?,
    onOpenLast: (LastMeeting) -> Unit,
    onOpenItem: (itemId: String?, meetingId: String?) -> Unit,
    onOpenNote: ((String) -> Unit)?,
    onSetStatus: (ItemEntity, ItemStatus) -> Unit,
    onRecord: (() -> Unit)?,
    modifier: Modifier = Modifier,
    /** The person's own agenda, with Grill me and Prepare me. Null leaves it out (tests, previews). */
    ownAgenda: (@Composable () -> Unit)? = null
) {
    val c = MM.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val now = remember { System.currentTimeMillis() }
    val event: PulseEvent? = (target as? PrepTarget.Event)?.event
    val person = (target as? PrepTarget.Entity)?.type == ContextType.PERSON

    var done by remember(pack) { mutableStateOf(emptySet<String>()) }
    var raised by remember(pack) { mutableStateOf(emptyList<ItemEntity>()) }
    var chosen by remember(pack) { mutableStateOf(pack?.agenda?.map { it.itemId }?.toSet().orEmpty()) }

    val agenda: List<AgendaLine> = remember(pack, raised, done) {
        val base = pack?.agenda.orEmpty().filter { it.itemId !in done }
        val added = raised.filter { r -> r.id !in done && base.none { it.itemId == r.id } }
            .map { AgendaLine(AgendaKind.FOLLOW_UP, it.text, it.id) }
        base + added
    }
    val picked = agenda.filter { it.itemId in chosen }
    val youOwe = pack?.youOwe.orEmpty().filter { it.id !in done }
    val theyOwe = pack?.theyOwe.orEmpty().filter { it.id !in done }
    val theyLabel = if (person) "${headline.substringBefore(' ')} owes" else "They owe"

    fun markDone(item: ItemEntity) {
        done = done + item.id
        onSetStatus(item, ItemStatus.COMPLETED)
        scope.launch {
            if (snackbar.showSnackbar("Marked done", actionLabel = "Undo") == SnackbarResult.ActionPerformed) {
                done = done - item.id
                onSetStatus(item, item.itemStatus)
            }
        }
    }

    fun raise(item: ItemEntity) {
        val alreadyOnAgenda = agenda.any { it.itemId == item.id }
        chosen = chosen + item.id
        if (alreadyOnAgenda) return
        raised = raised + item
        scope.launch {
            if (snackbar.showSnackbar("Added to the agenda", actionLabel = "Undo") == SnackbarResult.ActionPerformed) {
                raised = raised - item
                chosen = chosen - item.id
            }
        }
    }

    val subtitle: String? = when (target) {
        is PrepTarget.Event -> "${clockOf(target.event.begin)}–${clockOf(target.event.end)} · ${dayLabel(target.event.begin)}"
        is PrepTarget.Entity -> pack?.lastMeeting?.let { "Last met ${dayLabel(it.at)}" } ?: "Nothing on record yet"
        null -> null
    }
    val countdown: String? = event?.let { e ->
        val mins = ((e.begin - now) / 60_000L).toInt()
        when {
            mins > 0 -> "In $mins min"
            now < e.end -> "Now"
            else -> null
        }
    }
    val guests: List<String> = when {
        event != null -> event.people.ifEmpty { event.emails.map { it.substringBefore('@') } }
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        person -> listOf(headline)
        else -> emptyList()
    }
    val recordLabel = if (event != null && event.begin > now) "Record when it starts" else "Record"

    Box(modifier.fillMaxSize().background(c.background)) {
        LazyColumn(
            Modifier.fillMaxSize().testTag(if (isSheet) "prepare_sheet" else "prepare_screen"),
            contentPadding = PaddingValues(bottom = if (onRecord != null) 120.dp else 24.dp)
        ) {
            item(key = "prep-hero") {
                AlivePrepareHero(headline, subtitle, countdown, guests, isSheet, onBack, onOpenFull)
            }
            if (ownAgenda != null) item(key = "prep-own") {
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) { ownAgenda() }
            }

            if (pack != null) {
                val companion = if (pack.isEmpty) {
                    "This is a first meeting with nothing on record yet. Record it, and next time this page shows what was said, what is owed and what to decide."
                } else {
                    "${youOwe.size} you owe, ${theyOwe.size} owed to you, ${pack.questions.size} still open. The agenda is built from those."
                }
                item(key = "prep-zuri") {
                    AliveZuriLine(companion, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }

                if (pack.isEmpty) {
                    // A first meeting: who is coming from the invite, and a plain structure to cover.
                    if (event != null) {
                        item(key = "prep-who") {
                            AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                AliveLabel("Who's coming", trailing = "from the invite")
                                if (guests.isEmpty()) {
                                    Text("No guests on the invite.", color = c.inkSecondary, fontSize = 14.sp, modifier = Modifier.padding(top = 8.dp))
                                } else {
                                    guests.forEach { Text(it, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp)) }
                                }
                            }
                        }
                    }
                    item(key = "prep-structure") {
                        AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            AliveLabel("Suggested structure", trailing = "not from your record")
                            Text(
                                "Background · goals · current process · who decides · timeline · next step.",
                                color = c.inkSecondary, fontSize = 14.sp, lineHeight = 21.sp, modifier = Modifier.padding(top = 8.dp)
                            )
                        }
                    }
                } else {
                    pack.lastMeeting?.let { last ->
                        item(key = "prep-last") {
                            AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentPadding = PaddingValues(16.dp)) {
                                AliveLabel("Last time", trailing = dayLabel(last.at))
                                Text(
                                    last.title.ifBlank { "Meeting" },
                                    color = c.ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 8.dp).clickable { onOpenLast(last) }
                                )
                                prose?.lastTime?.let { line ->
                                    Text(
                                        line.text, color = c.inkSecondary, fontSize = 14.sp, lineHeight = 20.sp,
                                        modifier = Modifier.padding(top = 6.dp).clickable { onOpenItem(line.cites.firstOrNull(), null) }
                                    )
                                }
                                last.quote?.let { quote ->
                                    AliveSourceQuote(
                                        from = last.startMs?.let { formatTime(it) }.orEmpty(),
                                        quote = quote,
                                        onPlay = { onOpenLast(last) },
                                        modifier = Modifier.padding(top = 10.dp)
                                    )
                                }
                            }
                        }
                    }

                    item(key = "prep-owed") {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            AlivePrepareOweCard(
                                title = "You owe", items = youOwe, actionLabel = "Mark done", filled = true,
                                empty = "Nothing you owe.", modifier = Modifier.weight(1f),
                                onOpen = { onOpenItem(it.id, it.meetingId) }, onAction = { markDone(it) }
                            )
                            AlivePrepareOweCard(
                                title = theyLabel, items = theyOwe, actionLabel = "Raise it", filled = false,
                                empty = "Nothing owed to you.", modifier = Modifier.weight(1f),
                                onOpen = { onOpenItem(it.id, it.meetingId) }, onAction = { raise(it) }
                            )
                        }
                    }

                    if (agenda.isNotEmpty()) {
                        item(key = "prep-agenda") {
                            AlivePrepareAgenda(
                                lines = agenda,
                                chosen = chosen,
                                modifier = Modifier,
                                onToggle = { id -> chosen = if (id in chosen) chosen - id else chosen + id },
                                onOpen = { onOpenItem(it, null) },
                                onSend = { aliveSendAgenda(context, headline, picked) }
                            )
                        }
                    }
                }

                item(key = "prep-material") {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AliveLabel(if (pack.isEmpty) "What you have" else "Material", trailing = material.size.takeIf { it > 0 }?.toString())
                        if (material.isEmpty()) {
                            Text(
                                if (pack.isEmpty) "Nothing filed yet. Files and notes you add here show up in this list." else "Nothing filed yet.",
                                color = c.inkMuted, fontSize = 13.sp, lineHeight = 19.sp
                            )
                        }
                        material.forEach { n ->
                            AliveCard(
                                onClick = onOpenNote?.let { open -> { open(n.id) } },
                                contentPadding = PaddingValues(14.dp),
                                shape = AliveTileShape
                            ) {
                                Text(n.title.ifBlank { n.workflow.displayName }, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    n.workflow.displayName + " · " + dayLabel(n.eventDate ?: n.createdAt),
                                    color = c.inkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // The per-event reminder, for a meeting that has not begun yet (a calendar event only).
            if (event != null && event.begin > now) {
                item(key = "prep-remind") {
                    PrepReminderRow(event, now, Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
        }

        AliveSnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).padding(bottom = if (onRecord != null) 96.dp else 0.dp)
        )

        if (onRecord != null) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, c.background, c.background)))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onRecord,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).testTag("prepare_record"),
                    shape = RoundedCornerShape(29.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = c.recording, contentColor = c.onAccent)
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(c.onAccent))
                    Spacer(Modifier.width(10.dp))
                    Text(recordLabel, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** One side of the owed pair: its items, each with its one action (Mark done or Raise it). */
@Composable
private fun AlivePrepareOweCard(
    title: String,
    items: List<ItemEntity>,
    actionLabel: String,
    filled: Boolean,
    empty: String,
    modifier: Modifier,
    onOpen: (ItemEntity) -> Unit,
    onAction: (ItemEntity) -> Unit
) {
    val c = MM.colors
    AliveCard(modifier, contentPadding = PaddingValues(14.dp)) {
        AliveLabel(title, trailing = items.size.takeIf { it > 0 }?.toString())
        if (items.isEmpty()) Text(empty, color = c.inkSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
        items.take(3).forEach { item ->
            Column(Modifier.padding(top = 10.dp)) {
                Text(
                    item.text, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.clickable { onOpen(item) }
                )
                Text(
                    listOfNotNull(item.dueAt?.let { "due ${Pulse.shortDate(it)}" }, dayLabel(item.createdAt)).joinToString(" · "),
                    color = c.inkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp)
                )
                AliveRowAction(actionLabel, { onAction(item) }, Modifier.padding(top = 2.dp), filled = filled)
            }
        }
    }
}

/**
 * The suggested agenda: numbered lines that toggle on and off with their number, a tap on the text opens its source,
 * and "Send agenda" hands the chosen lines to the share sheet. Only the send tap leaves the app.
 */
@Composable
private fun AlivePrepareAgenda(
    lines: List<AgendaLine>,
    chosen: Set<String>,
    modifier: Modifier,
    onToggle: (String) -> Unit,
    onOpen: (String) -> Unit,
    onSend: () -> Unit
) {
    val c = MM.colors
    var k = 0
    val numbers = lines.map { if (it.itemId in chosen) { k += 1; k.toString() } else "+" }
    val count = lines.count { it.itemId in chosen }
    AliveCard(modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentPadding = PaddingValues(16.dp)) {
        AliveLabel("Suggested agenda", trailing = "from what's still open")
        lines.forEachIndexed { i, line ->
            val on = line.itemId in chosen
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).alpha(if (on) 1f else 0.55f),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(line.itemId) }),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (on) c.accent else Color.Transparent)
                            .border(2.dp, if (on) c.accent else c.line, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(numbers[i], color = if (on) c.onAccent else c.inkMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Column(Modifier.weight(1f).padding(start = 8.dp).clickable { onOpen(line.itemId) }) {
                    Text(line.text, color = c.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(line.kind.label, color = c.inkMuted, fontSize = 12.sp)
                }
            }
        }
        AlivePrimaryButton(
            text = "Send agenda · $count ${if (count == 1) "item" else "items"}",
            onClick = onSend,
            modifier = Modifier.padding(top = 10.dp),
            color = c.surfaceSunk,
            contentColor = c.ink,
            enabled = count > 0
        )
    }
}

private fun clockOf(ms: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ms))
