package com.craftflowtechnologies.meetingmind.feature.work.room

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.BriefAudience
import com.craftflowtechnologies.meetingmind.core.work.BriefLength
import com.craftflowtechnologies.meetingmind.core.work.BriefOptions
import com.craftflowtechnologies.meetingmind.core.work.BriefSection
import com.craftflowtechnologies.meetingmind.core.work.BriefTone
import com.craftflowtechnologies.meetingmind.core.work.TimelineEntry
import com.craftflowtechnologies.meetingmind.core.work.WorkHit
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.LibraryWorld
import com.craftflowtechnologies.meetingmind.feature.world.scene.work.PeopleWorld

// ------------------------------------------------------------------ search

@Composable
internal fun SearchPage(query: String, onQuery: (String) -> Unit, hits: List<WorkHit>?, open: (WorkHit) -> Unit, everywhere: () -> Unit, ask: (String) -> Unit, back: () -> Unit, nav: RoomNav) {
    val scene = remember { LibraryWorld(emptyList()) }
    RoomPage("Search", "room_search", scene, null, nav, back, windowShare = .22f) {
        Lead("Search", "Find anything in your work.")
        RoomField(query, onQuery, "A word, a name, a project", Modifier.testTag("room_search_field"))
        when {
            query.isBlank() -> Quiet("Projects, people, tasks, decisions and the words of every note.")
            hits == null -> Quiet("Looking…")
            hits.isEmpty() -> Quiet("Nothing in your work matches “${query.trim()}”.")
            else -> hits.groupBy { it.kind }.forEach { (kind, rows) ->
                Section(kind.label) {
                    RowList(rows) { h -> LineRow(h.title, listOfNotNull(h.sub.ifBlank { null }, h.quote?.take(110)).joinToString(" · "), Modifier.testTag("room_hit"), onClick = { open(h) }) }
                }
            }
        }
        Cta(Modifier.padding(top = 16.dp)) {
            if (query.isNotBlank()) RoomButton("Ask Zuri this", { ask(query.trim()) }, kind = Button.QUIET)
            RoomButton("Search the whole app", everywhere, kind = Button.TEXT)
        }
    }
}

// ------------------------------------------------------------------ why it was decided

/** What is known about how a decision came about. Nothing here is guessed: what is missing is said to be missing. */
data class Why(
    val id: String,
    val text: String,
    val reason: String? = null,
    val quote: String? = null,
    /** Where and when: "Kick-off · 14 May". */
    val source: String = "",
    val people: List<String> = emptyList(),
    /** What it replaced, newest first. */
    val before: List<String> = emptyList()
)

@Composable
internal fun WhySheet(why: Why, setReason: (String) -> Unit, open: () -> Unit, replace: (() -> Unit)?, onDismiss: () -> Unit) {
    var writing by remember(why.id) { mutableStateOf(false) }
    var text by remember(why.id) { mutableStateOf(why.reason.orEmpty()) }
    RoomTheme {
        RoomSheet("Why it was decided", onDismiss) {
            Text(why.text, style = outfit(18), color = room.ink)
            Section("The reason") {
                if (writing) {
                    RoomField(text, { text = it }, "Why was this decided?", Modifier.testTag("room_why_field"), maxLines = 4)
                    Cta(Modifier.padding(top = 8.dp)) { RoomButton("Save", { setReason(text.trim()); writing = false }, enabled = text.isNotBlank()) }
                } else {
                    if (why.reason.isNullOrBlank()) Quiet("No reason was written down.") else Text(why.reason, style = inter(15), color = room.ink)
                    RoomLink(if (why.reason.isNullOrBlank()) "Add the reason" else "Change it", { writing = true })
                }
            }
            if (why.quote != null) Section("What was said") { Quote(why.quote, why.source, open) }
            else if (why.source.isNotBlank()) Section("Where") { LineRow(why.source, onClick = open) }
            if (why.people.isNotEmpty()) Section("Who was there") { Text(why.people.joinToString(", "), style = inter(15), color = room.ink) }
            if (why.before.isNotEmpty()) Section("What it replaced") { why.before.forEach { LineRow(it, done = true) } }
            if (replace != null) Cta(Modifier.padding(top = 12.dp)) { RoomButton("Replace this decision", replace, kind = Button.QUIET) }
        }
    }
}

// ------------------------------------------------------------------ how a brief is written

@Composable
internal fun BriefOptionsSheet(options: BriefOptions, set: (BriefOptions) -> Unit, onDismiss: () -> Unit) {
    RoomTheme {
        RoomSheet("How it is written", onDismiss) {
            Section("For") { Chips(BriefAudience.entries.map { it to it.label }, options.audience, { set(options.copy(audience = it)) }) }
            Section("Tone") { Chips(BriefTone.entries.map { it to it.label }, options.tone, { set(options.copy(tone = it)) }, tag = "room_tone") }
            Section("Length") { Chips(BriefLength.entries.map { it to it.label }, options.length, { set(options.copy(length = it)) }) }
            Section("Language") { Chips(BriefOptions.LANGUAGES.map { it to it }, options.language, { set(options.copy(language = it)) }, tag = "room_language") }
            Section("What to include") {
                BriefSection.entries.forEach { s ->
                    val on = s in options.sections
                    LineRow(s.label, trailing = { RoomSwitch(on, { set(options.copy(sections = if (on) options.sections - s else options.sections + s)) }, s.label) })
                }
                LineRow("Say where it came from", "A line at the end", trailing = { RoomSwitch(options.footer, { set(options.copy(footer = it)) }, "Footer") })
            }
            Quiet("The facts never change, and locked material is never included.")
            Cta(Modifier.padding(top = 8.dp)) { RoomButton("Done", onDismiss) }
        }
    }
}

// ------------------------------------------------------------------ a person's details, an organisation

/** What was only on the old person page. */
data class PersonMore(
    val organisation: WorkPerson? = null,
    val projects: List<Pair<String, String>> = emptyList(),
    /** What was said about them: item id, the words, and where. */
    val known: List<Triple<String, String, String>> = emptyList(),
    val story: List<TimelineEntry> = emptyList(),
    /** Someone who looks like the same person. */
    val twin: WorkPerson? = null
)

class PersonMoreActions(
    val edit: () -> Unit = {},
    val openPerson: (String) -> Unit = {},
    val openProject: (String) -> Unit = {},
    val forget: (String) -> Unit = {},
    val same: () -> Unit = {},
    val different: () -> Unit = {},
    val entry: (TimelineEntry) -> Unit = {},
    val brief: () -> Unit = {}
)

@Composable
internal fun PersonDetails(p: WorkPerson, more: PersonMore, now: Long, actions: PersonMoreActions) {
    more.twin?.let { t ->
        RoomCard(Modifier.padding(top = 14.dp).testTag("room_twin"), tone = CardTone.ALERT) {
            Text("Is ${t.name} the same person as ${p.name}?", style = inter(15), color = room.ink)
            Cta(Modifier.padding(top = 8.dp)) {
                RoomButton("Same person", actions.same, Modifier.testTag("room_same"))
                RoomButton("Different", actions.different, kind = Button.QUIET)
            }
        }
    }
    Section("Details", action = "Change", onAction = actions.edit) {
        val rows = listOfNotNull(
            p.role?.ifBlank { null }?.let { "What they do" to it }, p.emails.firstOrNull()?.let { "Email" to it },
            p.phones.firstOrNull()?.let { "Phone" to it }, p.notes.ifBlank { null }?.let { "Your note" to it }
        )
        more.organisation?.let { o -> LineRow(o.name, "Organisation", onClick = { actions.openPerson(o.id) }) }
        rows.forEach { (label, value) -> LineRow(value, label) }
        if (rows.isEmpty() && more.organisation == null) Quiet("No role, email or phone yet. Adding one lets you message them from here.")
    }
    if (more.projects.isNotEmpty()) Section("Projects together") { RowList(more.projects) { (id, name) -> LineRow(name, onClick = { actions.openProject(id) }) } }
    if (more.known.isNotEmpty()) Section("What was said") {
        RowList(more.known) { (id, text, source) -> LineRow(text, source, trailing = { RoomLink("Forget", { actions.forget(id) }) }) }
    }
    StorySection(more.story, now, actions.entry)
    Cta(Modifier.padding(top = 14.dp)) { RoomButton("Make a brief", actions.brief, kind = Button.QUIET) }
}

/** What happened, month by month, newest first. */
@Composable
internal fun StorySection(story: List<TimelineEntry>, now: Long, open: (TimelineEntry) -> Unit) {
    if (story.isEmpty()) return
    var all by remember { mutableStateOf(false) }
    val shown = if (all) story else story.take(6)
    Section("The story so far") {
        shown.groupBy { RoomRules.format("MMMM yyyy", it.at) }.forEach { (month, entries) ->
            Text(month, style = inter(13), color = room.soft, modifier = Modifier.padding(top = 8.dp))
            entries.forEach { e -> LineRow(e.text, RoomRules.format("d MMM", e.at), Modifier.testTag("room_story"), onClick = if (e.itemId == null && e.meetingId == null) null else ({ open(e) })) }
        }
        if (story.size > shown.size) RoomLink("Show all ${story.size}", { all = true })
    }
}

/** Name, what they do, where they work and how to reach them. */
@Composable
internal fun PersonSheet(p: WorkPerson, organisation: String?, save: (WorkPerson, organisation: String?) -> Unit, remove: () -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(p.name) }
    var role by remember { mutableStateOf(p.role.orEmpty()) }
    var org by remember { mutableStateOf(organisation.orEmpty()) }
    var email by remember { mutableStateOf(p.emails.firstOrNull().orEmpty()) }
    var phone by remember { mutableStateOf(p.phones.firstOrNull().orEmpty()) }
    var notes by remember { mutableStateOf(p.notes) }
    var sure by remember { mutableStateOf(false) }
    RoomTheme {
        RoomSheet("About ${p.firstName}", onDismiss) {
            RoomField(name, { name = it }, "Name")
            RoomField(role, { role = it }, "What they do", Modifier.padding(top = 8.dp))
            RoomField(org, { org = it }, "Where they work", Modifier.padding(top = 8.dp))
            RoomField(email, { email = it }, "Email", Modifier.padding(top = 8.dp).testTag("room_person_email"))
            RoomField(phone, { phone = it }, "Phone, with the country code", Modifier.padding(top = 8.dp))
            RoomField(notes, { notes = it }, "A note about them", Modifier.padding(top = 8.dp), maxLines = 4)
            Quiet("Used to address your messages. Kept on this phone.")
            Cta(Modifier.padding(top = 8.dp)) {
                RoomButton("Save", {
                    save(p.copy(
                        name = name.trim(), role = role.trim().ifBlank { null }, notes = notes.trim(),
                        // Other addresses and numbers they have stay behind the first.
                        emails = (listOf(email.trim()) + p.emails.drop(1)).filter { it.isNotBlank() }.distinct(),
                        phones = (listOf(phone.trim()) + p.phones.drop(1)).filter { it.isNotBlank() }.distinct()
                    ), org.trim().ifBlank { null })
                }, Modifier.testTag("room_person_save"), enabled = name.isNotBlank())
                RoomButton(if (sure) "Yes, remove ${p.firstName}" else "Remove", { if (sure) remove() else sure = true }, kind = Button.TEXT)
            }
            if (sure) Quiet("Their name comes off the people list. Your notes, tasks and recordings stay.")
        }
    }
}

data class OrganisationState(
    val now: Long = 0,
    val organisation: WorkPerson? = null,
    val about: String = "",
    val links: List<String> = emptyList(),
    val people: List<WorkPerson> = emptyList(),
    val projects: List<Pair<String, String>> = emptyList(),
    /** Still open between you: item id, the words, and a line under them. */
    val open: List<Triple<String, String, String>> = emptyList(),
    val story: List<TimelineEntry> = emptyList()
)

class OrganisationActions(
    val back: () -> Unit = {},
    val openPerson: (String) -> Unit = {},
    val openProject: (String) -> Unit = {},
    val openItem: (String) -> Unit = {},
    val entry: (TimelineEntry) -> Unit = {},
    val brief: () -> Unit = {},
    val ask: () -> Unit = {},
    val save: (name: String, about: String, links: List<String>) -> Unit = { _, _, _ -> },
    val remove: () -> Unit = {}
)

@Composable
internal fun OrganisationPage(s: OrganisationState, actions: OrganisationActions, nav: RoomNav) {
    val o = s.organisation
    var editing by remember { mutableStateOf(false) }
    val scene = remember(s.people) { PeopleWorld(s.people.take(4).map { personSpot(it.id, it.name) }) }
    RoomPage(o?.name ?: "Organisation", "room_organisation", scene, null, nav, actions.back, windowShare = .28f, askLabel = "Ask about ${o?.name ?: "them"}") {
        if (o == null) { Quiet("Opening…"); return@RoomPage }
        Lead(o.name, if (s.open.isEmpty()) "Nothing is open with them." else "${RoomRules.count(s.open.size, "thing")} open with them.", s.about.ifBlank { null })
        Cta {
            RoomButton("Make a brief", actions.brief)
            RoomButton("Ask", actions.ask, kind = Button.QUIET)
        }
        if (s.open.isNotEmpty()) Section("Still open") { RowList(s.open) { (id, text, sub) -> LineRow(text, sub.ifBlank { null }, onClick = { actions.openItem(id) }) } }
        Section("People") {
            if (s.people.isEmpty()) Quiet("Nobody is linked to them yet. Open a person and say where they work.")
            else RowList(s.people) { p -> LineRow(p.name, p.role, onClick = { actions.openPerson(p.id) }) }
        }
        if (s.projects.isNotEmpty()) Section("Projects") { RowList(s.projects) { (id, name) -> LineRow(name, onClick = { actions.openProject(id) }) } }
        Section("Details", action = "Change", onAction = { editing = true }) {
            if (s.about.isBlank() && s.links.isEmpty()) Quiet("Nothing written about them yet.")
            if (s.about.isNotBlank()) Text(s.about, style = inter(15), color = room.ink)
            s.links.forEach { LineRow(it) }
        }
        StorySection(s.story, s.now, actions.entry)
    }
    if (editing && o != null) {
        var name by remember { mutableStateOf(o.name) }
        var about by remember { mutableStateOf(s.about) }
        var links by remember { mutableStateOf(s.links.joinToString("\n")) }
        var sure by remember { mutableStateOf(false) }
        RoomTheme {
            RoomSheet("About ${o.name}", { editing = false }) {
                RoomField(name, { name = it }, "Name")
                RoomField(about, { about = it }, "Who they are", Modifier.padding(top = 8.dp), maxLines = 4)
                RoomField(links, { links = it }, "Website, one on each line", Modifier.padding(top = 8.dp), maxLines = 4)
                Cta(Modifier.padding(top = 10.dp)) {
                    RoomButton("Save", { editing = false; actions.save(name.trim(), about.trim(), links.lines().map { it.trim() }.filter { it.isNotEmpty() }) }, enabled = name.isNotBlank())
                    RoomButton(if (sure) "Yes, remove them" else "Remove", { if (sure) { editing = false; actions.remove() } else sure = true }, kind = Button.TEXT)
                }
            }
        }
    }
}
