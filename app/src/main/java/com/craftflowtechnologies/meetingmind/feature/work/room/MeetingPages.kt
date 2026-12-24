package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.core.work.PrepPack
import com.craftflowtechnologies.meetingmind.feature.work.WorkRecent
import com.craftflowtechnologies.meetingmind.feature.work.WrapCard
import com.craftflowtechnologies.meetingmind.feature.work.WrapKind
import com.craftflowtechnologies.meetingmind.feature.work.WrapUpActions
import com.craftflowtechnologies.meetingmind.feature.work.WrapUpPage
import com.craftflowtechnologies.meetingmind.feature.work.wrapCardsOf
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.MeetingSpot
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.MeetingsWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PrepareWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.WrapUpWorld

// ------------------------------------------------------------------ meetings

data class MeetingsState(
    val now: Long = 0,
    val upcoming: List<RoomMeeting> = emptyList(),
    val recent: List<WorkRecent.Row> = emptyList(),
    val calendar: Boolean = true
)

class MeetingsActions(
    val back: () -> Unit = {},
    val prepare: (RoomMeeting) -> Unit = {},
    val book: () -> Unit = {},
    val record: () -> Unit = {},
    val open: (WorkRecent.Row) -> Unit = {},
    val allowCalendar: () -> Unit = {}
)

@Composable
internal fun MeetingsPage(state: MeetingsState, actions: MeetingsActions, nav: RoomNav) {
    val next = state.upcoming.firstOrNull()
    val scene = remember(state.upcoming) {
        MeetingsWorld(state.upcoming.take(3).mapIndexed { i, m -> MeetingSpot(m.key, RoomRules.timeWords(m.begin, state.now), i == 0) })
    }
    RoomPage(
        "Meetings", "room_meetings", scene, RoomTab.TODAY, nav, actions.back,
        onSceneTap = { id -> state.upcoming.firstOrNull { "meeting:${it.key}" == id }?.let(actions.prepare) }
    ) {
        Lead(
            "Meetings",
            next?.let { "${it.title}, ${RoomRules.nextWords(it, state.now).removePrefix("Next · ")}." } ?: "Nothing on the calendar this week.",
            next?.people?.take(4)?.joinToString(", ")?.ifBlank { null }
        )
        Cta {
            if (next != null) RoomButton("Prepare", { actions.prepare(next) }, Modifier.testTag("room_prepare_next"))
            RoomButton("Record", actions.record, kind = if (next == null) Button.PRIMARY else Button.QUIET, icon = Icons.Outlined.Mic)
            RoomButton("Book a meeting", actions.book, kind = Button.QUIET)
        }
        if (!state.calendar) RoomCard(Modifier.padding(top = 14.dp).testTag("room_calendar")) {
            Text("Your calendar is not connected, so coming meetings do not show here. It is read on this phone only.", style = inter(14), color = room.ink)
            RoomLink("Allow the calendar", actions.allowCalendar)
        }
        if (state.upcoming.size > 1) Section("Coming up") {
            RowList(state.upcoming.drop(1)) { m ->
                LineRow(m.title, listOf(RoomRules.timeWords(m.begin, state.now), m.people.take(3).joinToString(", ")).filter { it.isNotBlank() }.joinToString(" · "), onClick = { actions.prepare(m) })
            }
        }
        Section("Just happened") {
            if (state.recent.isEmpty()) Quiet("Recordings from the last two weeks show here.")
            else RowList(state.recent) { r ->
                LineRow(
                    r.title, r.line, onClick = { actions.open(r) }, modifier = Modifier.testTag("room_recent"),
                    trailing = when (r.kind) {
                        WorkRecent.Kind.TO_REVIEW -> ({ Pill("To sort", Tone.WARN) })
                        WorkRecent.Kind.NEEDS_YOU -> ({ Pill("Needs you", Tone.BAD) })
                        else -> null
                    }
                )
            }
        }
    }
}

// ------------------------------------------------------------------ prepare

data class PrepareState(
    val now: Long = 0,
    val title: String = "",
    val whenWords: String? = null,
    val people: List<Pair<String, String>> = emptyList(),
    val pack: PrepPack? = null,
    /** The person's own lines, kept as they typed them. */
    val own: List<String> = emptyList(),
    /** Suggested or own lines switched off for this meeting. */
    val off: Set<String> = emptySet()
)

class PrepareActions(
    val back: () -> Unit = {},
    val record: () -> Unit = {},
    val grill: () -> Unit = {},
    val prepareMe: () -> Unit = {},
    val addLine: (String) -> Unit = {},
    val removeLine: (String) -> Unit = {},
    val toggle: (String) -> Unit = {},
    val source: (itemId: String) -> Unit = {},
    val lastTime: () -> Unit = {},
    val done: (itemId: String) -> Unit = {}
)

@Composable
internal fun PreparePage(state: PrepareState, actions: PrepareActions, nav: RoomNav) {
    val pack = state.pack
    val lines = (pack?.agenda?.size ?: 0) + state.own.size
    val scene = remember(state.title, lines, state.people) { PrepareWorld(lines, state.people.take(3).map { personSpot(it.first, it.second) }, state.title) }
    var adding by rememberSaveable { mutableStateOf("") }
    RoomPage("Prepare", "room_prepare", scene, RoomTab.TODAY, nav, actions.back) {
        val open = pack?.stillOpen ?: 0
        Lead(
            listOfNotNull(state.whenWords, state.people.take(3).joinToString(", ") { it.second }.ifBlank { null }).joinToString(" · ").ifBlank { "Prepare" },
            when {
                pack == null -> "Getting ready for ${state.title}…"
                open > 0 -> "${RoomRules.count(open, "thing")} to settle in ${state.title}."
                else -> "Nothing is left open for ${state.title}."
            }
        )
        Cta {
            RoomButton("Record", actions.record, Modifier.testTag("room_record"), icon = Icons.Outlined.Mic)
            RoomButton("Grill me", actions.grill, Modifier.testTag("room_grill"), kind = Button.QUIET)
            RoomButton("Prepare me", actions.prepareMe, kind = Button.TEXT)
        }
        Section("Your agenda") {
            RoomCard(padding = 12.dp) {
                pack?.agenda?.forEach { line ->
                    LineRow(
                        line.text, line.kind.label, done = false,
                        onClick = { actions.source(line.itemId) },
                        trailing = { RoomSwitch(line.itemId !in state.off, { actions.toggle(line.itemId) }, "Include ${line.text}") }
                    )
                }
                state.own.forEach { line ->
                    LineRow(
                        line, "Yours", onClick = null,
                        trailing = { RoomLink("Remove", { actions.removeLine(line) }) }
                    )
                }
                if (lines == 0) Quiet("Nothing suggested yet. Add what you want to cover.")
                RoomField(adding, { adding = it }, "Add something to cover", Modifier.testTag("room_agenda_field"))
                RoomLink("Add", { if (adding.isNotBlank()) { actions.addLine(adding.trim()); adding = "" } }, Modifier.testTag("room_agenda_add"))
            }
        }
        pack?.lastMeeting?.let { last ->
            Section("Last time") {
                RoomCard {
                    val source = "${last.title} · ${RoomRules.timeWords(last.at, state.now)}"
                    if (last.quote != null) Quote(last.quote, source, actions.lastTime) else LineRow(source, onClick = actions.lastTime)
                }
            }
        }
        val owed = pack?.let { it.youOwe.map { i -> i to "You owe" } + it.theyOwe.map { i -> i to "Owed to you" } }.orEmpty()
        if (owed.isNotEmpty()) Section("Between you") {
            RowList(owed) { (item, side) ->
                LineRow(
                    item.text, listOfNotNull(side, item.dueAt?.let { RoomRules.dueWords(it, state.now) }).joinToString(" · "),
                    late = item.dueAt != null && RoomRules.days(state.now, item.dueAt) < 0,
                    onTick = { actions.done(item.id) }, onClick = { actions.source(item.id) }
                )
            }
        }
        val questions = pack?.questions.orEmpty()
        if (questions.isNotEmpty()) Section("Still open") { RowList(questions) { q -> LineRow(q.text, onClick = { actions.source(q.id) }) } }
    }
}

// ------------------------------------------------------------------ wrap-up, one card at a time

/**
 * The same wrap-up as before (same cards, same saving), one question at a time: is this right?
 * Keep, change or drop. Nothing is filed until the person finishes.
 */
@Composable
internal fun RoomWrapUp(
    page: WrapUpPage,
    actions: WrapUpActions,
    snackbar: SnackbarHostState,
    nav: RoomNav? = null,
    status: @Composable () -> Unit = {}
) {
    val cards = wrapCardsOf(page)
    val queue = cards.filter { it.id !in page.decided }
    val card = queue.firstOrNull()
    val kept = page.decided.values.count { it }
    val dropped = page.decided.values.count { !it }
    val total = (page.decided.keys + queue.map { it.id }).size
    var last by remember { mutableStateOf<Pair<WrapCard, Boolean>?>(null) }
    var adding by rememberSaveable { mutableStateOf("") }
    val hand = card?.takeIf { it.kind != WrapKind.UNCLEAR || it.signal == null }?.id
    val scene = remember(kept, dropped, queue.size, hand) {
        WrapUpWorld(page.decisions.size, page.myTasks.size, page.theirTasks.size, queue.size, page.title, hand.takeIf { page.finished == null })
    }
    fun decide(c: WrapCard, keep: Boolean) {
        last = c to keep
        if (keep) actions.onKeepCard(c) else actions.onDropCard(c)
    }
    Box {
        RoomPage(
            page.title, "room_wrapup", scene, null, nav, actions.onBack, windowShare = .34f,
            onSceneTap = { id -> card?.takeIf { id.endsWith(":${it.id}") }?.let { decide(it, id.startsWith("drop:keep:")) } }
        ) {
            status()
            if (page.finished != null) {
                Lead("${page.title} · sorted", "$kept kept, $dropped dropped.", page.projectName?.let { "$it is up to date." }, Tone.OK)
                Cta {
                    RoomButton("Send the follow-up", actions.onReviewFollowUp, Modifier.testTag("room_followup"))
                    RoomButton("Share to a circle", actions.onShare, kind = Button.QUIET)
                    RoomButton("Done", actions.onClose, Modifier.testTag("room_wrapup_close"), kind = Button.TEXT)
                }
            } else {
                Lead(
                    "${page.title}" + if (card != null) " · ${total - queue.size + 1} of $total" else "",
                    when {
                        card != null -> "Is this right?"
                        page.liveEmpty -> "Nothing was picked out of this one."
                        else -> "All checked."
                    },
                    page.eyebrow
                )
                page.usually?.let { (id, name) ->
                    RoomCard(Modifier.padding(bottom = 14.dp).testTag("room_usually")) {
                        Text("The last ones went in $name. This one too?", style = inter(15), color = room.ink)
                        Cta(Modifier.padding(top = 6.dp)) {
                            RoomButton("Put it in $name", { actions.onFile(id) }, Modifier.testTag("room_file_usual"))
                            RoomButton("Somewhere else", actions.onChooseProject, kind = Button.QUIET)
                        }
                    }
                }
                if (total > 0) Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    repeat(total.coerceAtMost(30)) { i ->
                        Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp)).background(if (i < total - queue.size) room.ok else room.line))
                    }
                }
                if (card != null) {
                    RoomCard(Modifier.testTag("room_wrap_card"), tone = CardTone.HERO, padding = 18.dp) {
                        Text(card.kindLabel.uppercase(), style = inter(12), color = room.accent)
                        Text(card.title, style = outfit(20), color = room.ink, modifier = Modifier.padding(vertical = 8.dp))
                        card.facts.forEach { (k, v) -> Text("$k: $v", style = inter(14), color = room.soft) }
                        if (card.quote != null) Quote(card.quote, "Said in the recording", card.startMs?.let { at -> { actions.onPlay(at) } }, Modifier.padding(top = 10.dp))
                        else card.startMs?.let { at -> RoomLink("Play the moment", { actions.onPlay(at) }) }
                    }
                    Cta(Modifier.padding(top = 12.dp)) {
                        val unclear = card.kind == WrapKind.UNCLEAR
                        val signal = card.signal
                        if (unclear && signal != null) {
                            RoomButton("Mine", { actions.onSettleMine(signal) })
                            RoomButton("Theirs", { actions.onSettleTheirs(signal, null) }, kind = Button.QUIET)
                        } else {
                            RoomButton("Keep", { decide(card, true) }, Modifier.testTag("room_keep"), icon = Icons.Outlined.Check)
                            card.finding?.let { f -> RoomButton("Change it", { actions.onEdit(f) }, kind = Button.QUIET) }
                        }
                        RoomButton("Drop", { decide(card, false) }, Modifier.testTag("room_drop"), kind = Button.QUIET)
                    }
                }
                Cta(Modifier.padding(top = 4.dp)) {
                    last?.takeIf { it.first.id in page.decided }?.let { (c, keep) ->
                        RoomButton("Undo the last one", { if (keep) actions.onUndoKeep(c) else actions.onUndoDrop(c); last = null }, Modifier.testTag("room_wrap_undo"), kind = Button.TEXT)
                    }
                    if (queue.size > 1) RoomButton("Keep the rest", { queue.filter { it.kind != WrapKind.UNCLEAR }.forEach { actions.onKeepCard(it) } }, kind = Button.TEXT)
                }
                if (card == null) Cta(Modifier.padding(top = 4.dp)) { RoomButton("Finish", actions.onDone, Modifier.testTag("room_wrap_finish")) }
                if (page.updates > 0) RoomCard(Modifier.padding(top = 12.dp), tone = CardTone.ALERT) {
                    Text("Zuri has ${RoomRules.count(page.updates, "update")} to work you already have.", style = inter(14), color = room.ink)
                    RoomLink("Review them", actions.onReviewUpdates)
                }
                if (page.hidden > 0) RoomLink("Show ${page.hidden} less certain", actions.onShowAll)
                Section("Add one yourself") {
                    RoomField(adding, { adding = it }, "Something that was agreed")
                    RoomLink("Add", {
                        val text = adding.trim()
                        if (text.isNotEmpty()) { actions.onAddTyped(text, if (text.endsWith("?")) FindingKind.QUESTION else FindingKind.ACTION); adding = "" }
                    })
                }
            }
            val keptCards = cards.filter { page.decided[it.id] == true }
            if (keptCards.isNotEmpty()) Section("Kept") { RowList(keptCards) { c -> LineRow(c.title, c.kindLabel) } }
            Section("About this meeting") {
                RoomCard(padding = 6.dp) {
                    LineRow(page.projectName ?: "No ${page.projectLabel.lowercase()} yet", page.projectLabel, Modifier.padding(horizontal = 8.dp), onClick = actions.onChooseProject, trailing = { RoomLink("Change", actions.onChooseProject) })
                    page.people.forEach { p -> LineRow(p.name, "Was there", Modifier.padding(horizontal = 8.dp), onClick = { actions.onOpenPerson(p.id) }) }
                    if (page.speakerCount > 0) LineRow(
                        if (page.unnamedCount > 0) "${RoomRules.count(page.unnamedCount, "voice")} without a name" else "Everyone is named",
                        "Speakers", Modifier.padding(horizontal = 8.dp), onClick = actions.onNameSpeakers, trailing = { RoomLink("Name", actions.onNameSpeakers) }
                    )
                }
            }
            Cta(Modifier.padding(top = 14.dp)) {
                if (page.finished == null) RoomButton("Write the follow-up", actions.onFollowUp, kind = Button.TEXT)
            }
        }
        SnackbarHost(snackbar, Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 180.dp))
    }
}
