package com.craftflowtechnologies.meetingmind.feature.work.room

import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.work.Brief
import com.craftflowtechnologies.meetingmind.core.work.BriefAudience
import com.craftflowtechnologies.meetingmind.core.work.BriefLine
import com.craftflowtechnologies.meetingmind.core.work.PlanChoice
import com.craftflowtechnologies.meetingmind.core.work.Terms
import com.craftflowtechnologies.meetingmind.core.work.WeeklyReviewData
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.feature.calendar.SchedulerState
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.BriefWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ScheduleWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.SettingsWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.ShareWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.WeekWorld

// ------------------------------------------------------------------ a brief

class BriefRoomActions(
    val back: () -> Unit = {},
    val audience: (BriefAudience) -> Unit = {},
    val open: (itemId: String) -> Unit = {},
    val share: () -> Unit = {},
    val pdf: () -> Unit = {},
    val copy: () -> Unit = {},
    val more: () -> Unit = {},
    val word: () -> Unit = {},
    val markdown: () -> Unit = {},
    val again: () -> Unit = {},
    val options: (com.craftflowtechnologies.meetingmind.core.work.BriefOptions) -> Unit = {}
)

@Composable
internal fun BriefPage(
    brief: Brief?, audience: BriefAudience, writing: Boolean, actions: BriefRoomActions,
    options: com.craftflowtechnologies.meetingmind.core.work.BriefOptions = com.craftflowtechnologies.meetingmind.core.work.BriefOptions(audience = audience)
) {
    var shaping by remember { mutableStateOf(false) }
    if (shaping) BriefOptionsSheet(options, actions.options) { shaping = false }
    val scene = remember(brief?.title) { BriefWorld(brief?.title.orEmpty()) }
    RoomPage(brief?.title ?: "Brief", "room_brief", scene, onBack = actions.back, windowShare = .28f) {
        Lead(
            listOfNotNull(brief?.title, brief?.target?.kind?.label).joinToString(" · ").ifBlank { "Brief" },
            when {
                brief == null -> "Putting it together…"
                brief.executive.isNotEmpty() -> brief.executive.first().text
                brief.risks.isNotEmpty() -> "${RoomRules.count(brief.risks.size, "risk")} to watch."
                else -> "Where things stand."
            },
            brief?.let { b -> b.progress?.let { "${it.first} of ${it.second} promises done" } }
        )
        Chips(
            listOf(BriefAudience.CLIENT_SPONSOR to "For a client", BriefAudience.INTERNAL_TEAM to "For your team", BriefAudience.EXECUTIVE to "Executive", BriefAudience.JUST_ME to "For you"),
            audience, actions.audience, tag = "room_audience"
        )
        if (writing) Quiet("Zuri is writing it from your record…")
        if (brief != null) {
            if (brief.confidential) Quiet("Confidential: built from material that stays on this phone.")
            if (brief.executive.size > 1) RoomCard(Modifier.padding(top = 10.dp)) {
                brief.executive.drop(1).forEach { Text(it.text, style = inter(15), color = room.ink, modifier = Modifier.padding(vertical = 3.dp)) }
            }
            @Composable
            fun part(title: String, lines: List<BriefLine>) {
                if (lines.isEmpty()) return
                Section(title) { RowList(lines) { l -> LineRow(l.text, l.detail, onClick = l.itemId?.let { id -> { actions.open(id) } }) } }
            }
            part("Decisions needed", brief.decisionsRequired)
            part("Changed", brief.changes)
            part("Decided", brief.decisions)
            part("You owe", brief.youOwe)
            part("Owed to you", brief.theyOwe)
            part("Open questions", brief.questions)
            part("Risks", brief.risks)
            part("Next seven days", brief.next7)
            if (brief.recommended.isNotEmpty()) Section("Suggested next") { RowList(brief.recommended) { LineRow(it.text) } }
        }
        Cta(Modifier.padding(top = 18.dp)) {
            RoomButton("Share", actions.share, Modifier.testTag("room_brief_share"), enabled = brief != null)
            RoomButton("PDF", actions.pdf, kind = Button.QUIET, enabled = brief != null)
            RoomButton("Copy", actions.copy, kind = Button.TEXT, enabled = brief != null)
            RoomButton("Word", actions.word, Modifier.testTag("room_brief_word"), kind = Button.TEXT, enabled = brief != null)
            RoomButton("Markdown", actions.markdown, kind = Button.TEXT, enabled = brief != null)
        }
        Cta {
            RoomButton("Tone, length and language", { shaping = true }, Modifier.testTag("room_brief_shape"), kind = Button.QUIET)
            RoomButton("Write it again", actions.again, kind = Button.TEXT, enabled = !writing)
            RoomButton("Where each line came from", actions.more, kind = Button.TEXT)
        }
    }
}

// ------------------------------------------------------------------ the week

class WeekActions(
    val back: () -> Unit = {},
    val summary: () -> Unit = {},
    val friday: () -> Unit = {},
    /** Zuri looks through one project for what is finished, doubled or out of date, and asks. */
    val tidy: (String) -> Unit = {},
    val choose: (String, PlanChoice) -> Unit = { _, _ -> },
    val save: () -> Unit = {},
    val project: (String) -> Unit = {},
    val prepare: (Boolean) -> Unit = {},
    val pro: (() -> Unit)? = null
)

@Composable
internal fun WeekPage(
    review: WeeklyReviewData?,
    choices: Map<String, PlanChoice>,
    saved: String?,
    prepareOn: Boolean,
    prepareWhen: String,
    now: Long,
    actions: WeekActions,
    nav: RoomNav? = null
) {
    val perDay = review?.totals?.meetingsPerDay.orEmpty()
    val scene = remember(perDay) { WeekWorld(perDay.take(5).ifEmpty { listOf(0, 0, 0, 0, 0) }) }
    RoomPage("This week", "room_week", scene, null, nav, actions.back, windowShare = .3f) {
        if (review == null) {
            Quiet("Reading your week…")
            return@RoomPage
        }
        val carries = review.planItems
        Lead(
            "${RoomRules.format("d MMM", review.from)} to ${RoomRules.format("d MMM", review.to)}",
            "${RoomRules.count(review.finished.size, "thing")} finished. ${carries.size} ${if (carries.size == 1) "carries" else "carry"} over.",
            review.week.work?.let { "${RoomRules.count(it.meetings, "meeting")}, ${RoomRules.count(it.decisions, "decision")}" }
        )
        Cta {
            RoomButton("Send the team a summary", actions.summary, Modifier.testTag("room_week_summary"))
            RoomButton("Your week in numbers", actions.friday, kind = Button.QUIET)
        }
        if (saved != null) RoomCard(Modifier.padding(top = 12.dp)) { Text(saved, style = inter(14), color = room.ok) }
        if (carries.isNotEmpty()) Section("Carries over") {
            carries.forEach { item ->
                RoomCard(Modifier.padding(bottom = 8.dp).testTag("room_carry"), padding = 14.dp) {
                    Text(item.text, style = inter(15), color = room.ink)
                    Text(
                        listOfNotNull(item.dueAt?.let { RoomRules.dueWords(it, now) }, if (item in review.waitingOnThem) "owed to you" else null).joinToString(" · ").ifBlank { "Open" },
                        style = inter(13), color = room.soft
                    )
                    Chips(listOf(PlanChoice.CARRY to "Carry", PlanChoice.RESCHEDULE to "Next week", PlanChoice.DROP to "Drop"), choices[item.id], { actions.choose(item.id, it) }, tag = "room_choice")
                }
            }
            if (choices.isNotEmpty()) Cta { RoomButton("Save the plan", actions.save, Modifier.testTag("room_week_save")) }
        }
        if (review.projects.isNotEmpty()) Section("Projects this week") {
            RowList(review.projects) { p ->
                LineRow(
                    p.name,
                    listOfNotNull(
                        p.overdue.takeIf { it > 0 }?.let { "$it late" },
                        p.proposedDecisions.takeIf { it > 0 }?.let { "$it to confirm" },
                        p.openRisks.takeIf { it > 0 }?.let { RoomRules.count(it, "risk") }
                    ).joinToString(" · ").ifBlank { "Moving" },
                    late = p.overdue > 0, onClick = { actions.project(p.projectId) }
                )
            }
        }
        if (review.projects.isNotEmpty()) Section("Tidy up before next week") {
            Quiet("Zuri looks for what is finished, doubled or out of date, and asks before changing anything.")
            RowList(review.projects) { p -> LineRow(p.name, trailing = { RoomLink("Tidy", { actions.tidy(p.projectId) }) }) }
        }
        Section("Prepare my week’s end") {
            RoomCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(prepareWhen, style = inter(14), color = room.ink)
                        Text("It changes nothing by itself.", style = inter(13), color = room.soft)
                    }
                    RoomSwitch(prepareOn, actions.prepare, "Weekly review reminder")
                }
            }
        }
        actions.pro?.let { RoomLink("The weekly review can also be written for you with Pro", it) }
    }
}

// ------------------------------------------------------------------ book a meeting

class ScheduleActions(
    val back: () -> Unit = {},
    val request: (String) -> Unit = {},
    val person: (String) -> Unit = {},
    val project: (String?) -> Unit = {},
    val duration: (Int) -> Unit = {},
    val day: (java.time.LocalDate) -> Unit = {},
    val pick: (Long) -> Unit = {},
    val book: () -> Unit = {},
    val undo: () -> Unit = {},
    val allow: () -> Unit = {},
    val record: (Boolean) -> Unit = {},
    val brief: (Boolean) -> Unit = {},
    val agenda: (Boolean) -> Unit = {}
)

@Composable
internal fun SchedulePage(s: SchedulerState, actions: ScheduleActions) {
    val scene = remember(s.slots.size, s.pickedStart) { ScheduleWorld(s.slots.size, s.slots.indexOfFirst { it.startMs == s.pickedStart }) }
    val names = s.people.filter { it.id in s.selectedPeople }.joinToString(", ") { it.name }
    RoomPage("Book a meeting", "room_schedule", scene, onBack = actions.back, windowShare = .28f) {
        val booked = s.booked
        Lead(
            if (names.isBlank()) "Book a meeting" else "With $names",
            when {
                booked != null -> "Booked: ${RoomRules.format("EEE d MMM, HH:mm", booked.startMs)}."
                s.pickedStart != null -> "${RoomRules.format("EEE HH:mm", s.pickedStart)}, ${s.durationMin} minutes."
                else -> "Pick a time."
            },
            if (booked != null) "It is in your calendar." else "These are your free times. Other people’s calendars are not visible from this phone."
        )
        if (booked != null) {
            if (booked.withoutEmail.isNotEmpty()) Quiet("No email for ${booked.withoutEmail.joinToString(", ")}, so no invite went to them.")
            Cta { RoomButton("Done", actions.back); RoomButton("Undo", actions.undo, kind = Button.QUIET) }
        } else {
            if (!s.canReadCalendar) RoomCard(Modifier.padding(bottom = 10.dp), tone = CardTone.ALERT) {
                Text("Your events are hidden, so these times may clash.", style = inter(14), color = room.ink)
                RoomLink("Allow calendar reading", actions.allow)
            }
            RoomField(s.request, actions.request, "Say it: “30 minutes with Sam on Tuesday”", Modifier.testTag("room_schedule_request"), maxLines = 2)
            Chips(listOf(15, 30, 45, 60).map { it to if (it == 60) "1 hour" else "$it min" }, s.durationMin, actions.duration)
            Chips(s.week.map { it.date to "${it.date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault())} ${it.date.dayOfMonth}" }, s.selectedDay, actions.day, tag = "room_days")
            Section("Times that work") {
                if (s.slots.isEmpty()) Quiet("No free time found. Try another day or a shorter meeting.")
                else RowList(s.slots.take(5)) { slot ->
                    val on = slot.startMs == s.pickedStart
                    LineRow(
                        "${RoomRules.format("EEE d MMM, HH:mm", slot.startMs)}", slot.reason,
                        onClick = { actions.pick(slot.startMs) }, modifier = Modifier.testTag("room_slot"),
                        trailing = { if (on) Pill("Picked", Tone.OK) }
                    )
                }
            }
            if (s.people.isNotEmpty()) Section("Who") {
                Chips(s.people.map { it.id to (if (it.id in s.selectedPeople) "✓ ${it.name}" else it.name) }, null, actions.person, tag = "room_who")
            }
        }
        Section("Agenda from") {
            Chips(listOf<Pair<String, String>>("" to "No project") + s.projects.map { it.id to it.name }, s.projectId.orEmpty(), { actions.project(it.ifBlank { null }) }, tag = "room_agenda_from")
            RoomCard(Modifier.padding(top = 8.dp)) {
                if (s.agenda.isEmpty) Quiet(if (s.projectId == null) "Pick a project and what is open in it becomes the agenda." else "Nothing is open in it.")
                else Text(s.agenda.numbered(), style = inter(14), color = room.ink)
                SwitchLine("Send the agenda with the invite", s.sendAgenda, actions.agenda)
                SwitchLine("Offer to record when it starts", s.recordWhenStarts, actions.record)
                SwitchLine("Brief me before, so I walk in ready", s.briefBefore, actions.brief)
            }
        }
        s.message?.let { Quiet(it) }
        if (booked == null) Cta(Modifier.padding(top = 16.dp)) {
            RoomButton("Add to calendar and invite", actions.book, Modifier.testTag("room_book"), enabled = s.pickedStart != null)
        }
    }
}

@Composable
private fun SwitchLine(text: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = inter(14), color = room.ink, modifier = Modifier.weight(1f))
        RoomSwitch(on, set, text)
    }
}

// ------------------------------------------------------------------ share

/** One part of what will be shared, and its lines. */
data class SharePart(val title: String, val lines: List<String>)

class ShareActions(
    val back: () -> Unit = {},
    val text: () -> Unit = {},
    val pdf: () -> Unit = {},
    val image: () -> Unit = {},
    val circle: () -> Unit = {},
    val shape: () -> Unit = {}
)

@Composable
internal fun SharePage(project: String, colour: Int, parts: List<SharePart>, off: Set<String>, toggle: (String) -> Unit, actions: ShareActions) {
    val scene = remember(project, colour) { ShareWorld(project, colour) }
    val any = parts.any { it.title !in off }
    RoomPage("Share", "room_share", scene, onBack = actions.back, windowShare = .28f) {
        Lead("What they will see", "$project: where we are.", "Made from your notes. Nothing is sent until you choose where.")
        if (parts.isEmpty()) Quiet("There is nothing on the page to share yet.")
        parts.forEach { part ->
            RoomCard(Modifier.padding(bottom = 8.dp).testTag("room_share_part"), padding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(part.title, style = outfit(16), color = if (part.title in off) room.soft else room.ink, modifier = Modifier.weight(1f))
                    RoomSwitch(part.title !in off, { toggle(part.title) }, "Include ${part.title}")
                }
                if (part.title !in off) part.lines.forEach { Text("• $it", style = inter(14), color = room.ink, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }
        Cta(Modifier.padding(top = 12.dp)) {
            RoomButton("PDF", actions.pdf, Modifier.testTag("room_share_pdf"), enabled = any)
            RoomButton("Image", actions.image, kind = Button.QUIET, enabled = any)
            RoomButton("Text", actions.text, kind = Button.QUIET, enabled = any)
            RoomButton("To a Circle", actions.circle, kind = Button.QUIET, enabled = any)
            RoomButton("Shape it with Zuri: shorter, for a client…", actions.shape, kind = Button.TEXT)
        }
    }
}

// ------------------------------------------------------------------ settings

/** The kinds of recording that belong to Work. */
private val MeetingKinds = com.craftflowtechnologies.meetingmind.core.model.RecordingType.entries.filter { com.craftflowtechnologies.meetingmind.core.model.Workflows.space(it) == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK }

class SettingsActions(
    val back: () -> Unit = {},
    val profile: (com.craftflowtechnologies.meetingmind.core.work.WorkProfile) -> Unit = {},
    val terms: (Terms?) -> Unit = {},
    val dial: (String) -> Unit = {},
    val asList: (Boolean) -> Unit = {},
    val everything: () -> Unit = {},
    val memory: () -> Unit = {},
    /** The steps to do after a kind of meeting. */
    val after: (String, Set<com.craftflowtechnologies.meetingmind.core.work.AfterStep>) -> Unit = { _, _ -> },
    /** How many recordings would lose their sound now, for a number of days. */
    val audioDue: suspend (Int) -> Int = { 0 },
    val keepAudio: (Int) -> Unit = {}
)

private fun audioWords(days: Int) = if (days == 0) "For good" else "$days days"

/** A project's name and how much Zuri does in it. */
data class DialLine(val projectId: String, val name: String, val dial: String)

@Composable
internal fun SettingsPage(settings: WorkSettings, dials: List<DialLine>, asList: Boolean, actions: SettingsActions, nav: RoomNav? = null) {
    val scene = remember { SettingsWorld() }
    var choosing by remember { mutableStateOf(false) }
    var afterFor by remember { mutableStateOf<com.craftflowtechnologies.meetingmind.core.model.RecordingType?>(null) }
    var audio by remember { mutableStateOf(false) }
    var organisation by rememberSaveable(settings.terms.organisation) { mutableStateOf(settings.terms.organisation) }
    var projectWord by rememberSaveable(settings.terms.project) { mutableStateOf(settings.terms.project) }
    var person by rememberSaveable(settings.terms.person) { mutableStateOf(settings.terms.person) }
    RoomPage("Work settings", "room_settings_page", scene, null, nav, actions.back, windowShare = .28f) {
        Lead("Settings", "Set up for ${settings.profile.label.lowercase()}.", settings.profile.description)
        Section("Your words") {
            RoomCard {
                LineRow("Kind of work", settings.profile.label, onClick = { choosing = true }, trailing = { RoomLink("Change", { choosing = true }, Modifier.testTag("room_profile")) })
                Text("What you call them", style = inter(13), color = room.soft)
                RoomField(organisation, { organisation = it }, "Client", Modifier.padding(top = 6.dp))
                RoomField(projectWord, { projectWord = it }, "Project", Modifier.padding(top = 6.dp))
                RoomField(person, { person = it }, "Contact", Modifier.padding(top = 6.dp))
                val changed = Terms(organisation.trim(), projectWord.trim(), person.trim())
                if (changed != settings.terms && organisation.isNotBlank() && projectWord.isNotBlank() && person.isNotBlank()) {
                    Cta(Modifier.padding(top = 8.dp)) {
                        RoomButton("Save these words", { actions.terms(changed) })
                        RoomButton("Use the usual ones", { actions.terms(null) }, kind = Button.TEXT)
                    }
                }
            }
        }
        Section("How much Zuri does") {
            Quiet("Set for each project. Whatever you choose, edits to what exists still wait for your tap.")
            if (dials.isEmpty()) Quiet("Make a project and it appears here.")
            else RowList(dials) { d -> LineRow(d.name, d.dial, onClick = { actions.dial(d.projectId) }, trailing = { RoomLink("Change", { actions.dial(d.projectId) }) }) }
        }
        Section("Zuri") {
            RowList(listOf(Unit)) { LineRow("What Zuri remembers", "Read it, correct it, forget it", Modifier.testTag("room_open_memory"), onClick = actions.memory) }
        }
        Section("After a meeting") {
            Quiet("Have these done by themselves. Each is marked New and can be undone, and nothing is sent.")
            RowList(MeetingKinds) { type ->
                val steps = settings.afterMeeting[type.name].orEmpty()
                LineRow(type.displayName, if (steps.isEmpty()) "Nothing" else steps.sorted().joinToString(", ") { it.label }, Modifier.testTag("room_after_${type.name}"), onClick = { afterFor = type })
            }
        }
        Section("The sound of your meetings") {
            RowList(listOf(Unit)) { LineRow("Keep the sound", audioWords(settings.keepAudioDays), Modifier.testTag("room_keep_audio"), onClick = { audio = true }) }
            Quiet("Transcripts, notes and everything made from them always stay.")
        }
        Section("The town") {
            RoomCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Open Work as a list", style = inter(15), color = room.ink)
                        Text("For quiet days or slow phones. The town is one tap away.", style = inter(13), color = room.soft)
                    }
                    RoomSwitch(asList, actions.asList, "Open Work as a list")
                }
            }
        }
        Section("Everything else") {
            RowList(listOf("Meetings, quiet hours and nudges" to "When they arrive", "Voices, privacy and outputs" to "Sign-off, channel, on this phone only")) { (t, sub) ->
                LineRow(t, sub, onClick = actions.everything, modifier = Modifier.testTag("room_more_settings"))
            }
        }
    }
    afterFor?.let { type ->
        val steps = settings.afterMeeting[type.name].orEmpty()
        RoomSheet("After: ${type.displayName}", { afterFor = null }) {
            RowList(com.craftflowtechnologies.meetingmind.core.work.AfterStep.entries) { s ->
                LineRow(s.label, s.what, trailing = { RoomSwitch(s in steps, { on -> actions.after(type.name, if (on) steps + s else steps - s) }, s.label) })
            }
        }
    }
    if (audio) RoomSheet("Keep the sound for…", { audio = false }) {
        var asked by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val sure = asked
        if (sure == null) RowList(com.craftflowtechnologies.meetingmind.core.work.AudioKeep.CHOICES) { days ->
            LineRow(audioWords(days), null, Modifier.testTag("room_audio_$days"), onClick = {
                // Longer or for good removes nothing. Anything else says what will go before it is agreed.
                if (days == 0) { audio = false; actions.keepAudio(0) } else scope.launch { asked = days to actions.audioDue(days) }
            }, trailing = { if (days == settings.keepAudioDays) Pill("Now", Tone.OK) })
        } else {
            Text(
                "The sound of a Work meeting is removed ${sure.first} days after it, and can't be brought back." +
                    if (sure.second > 0) " ${RoomRules.count(sure.second, "recording")} you have now will lose ${if (sure.second == 1) "its" else "their"} sound in the next day." else "",
                style = inter(15), color = room.ink, modifier = Modifier.testTag("room_audio_warning")
            )
            Cta(Modifier.padding(top = 10.dp)) {
                RoomButton("Remove after ${sure.first} days", { audio = false; actions.keepAudio(sure.first) }, Modifier.testTag("room_audio_yes"))
                RoomButton("Keep it as it is", { audio = false }, kind = Button.QUIET)
            }
        }
    }
    if (choosing) RoomSheet("What kind of work?", { choosing = false }) {
        Column(Modifier.fillMaxWidth()) {
            com.craftflowtechnologies.meetingmind.core.work.WorkProfile.entries.forEach { p ->
                LineRow(p.label, p.description, onClick = { choosing = false; actions.profile(p) }, trailing = { if (p == settings.profile) Pill("Now", Tone.OK) })
            }
        }
    }
}
