package com.craftflowtechnologies.meetingmind.feature.assistant

import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantAction
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AssistantTool
import com.craftflowtechnologies.meetingmind.ai.assistant.TaskFacts
import com.craftflowtechnologies.meetingmind.ai.assistant.TaskQuery
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolCall
import com.craftflowtechnologies.meetingmind.ai.assistant.ToolResult
import com.craftflowtechnologies.meetingmind.ai.assistant.ZuriRules
import com.craftflowtechnologies.meetingmind.ai.assistant.ZuriTaskFilter
import com.craftflowtechnologies.meetingmind.core.agent.AppliedChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.scripture.BibleStore
import com.craftflowtechnologies.meetingmind.ai.assistant.AskScope
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAsk
import com.craftflowtechnologies.meetingmind.ai.assistant.SourceKind
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.work.ContextPackBuilder
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.PackScope
import com.craftflowtechnologies.meetingmind.core.work.WorkTypeNames
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.work.stats.WorkStatsRepository
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * What one Zuri write did. [result] and [action] go to the model and the chat. [undo] reverses an
 * applied write. [confirm] applies a proposal, and only runs when the person taps it.
 */
internal class ZuriWrite(
    val result: ToolResult,
    val action: AssistantAction,
    val undo: (suspend () -> Unit)? = null,
    val confirm: (suspend () -> Boolean)? = null
)

/**
 * Zuri's Work tools: project reads, the task list with filters, and writes to projects, tasks and
 * notes. Every write goes through [ChangeApplier], so it logs an `item_events` row "By Zuri" and
 * can be undone. Writes that replace, close, merge or change a status only come back as proposals.
 * A confidential project's data is never returned on a cloud turn.
 */
/** One meeting on the calendar, as `list_meetings` reports it. */
internal data class UpcomingMeeting(val title: String, val begin: Long, val end: Long, val allDay: Boolean, val people: List<String>)

internal class ZuriWorkTools(
    private val db: MeetMindDatabase,
    private val notes: NoteRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    /** Calendar events in a stretch of time, soonest first. Null when the person has not let the app read the calendar. */
    private val calendar: (suspend (from: Long, to: Long) -> List<UpcomingMeeting>?)? = null,
    /** True for a recording that must stay on this phone. Its words are kept out of cloud turns. */
    private val staysOnPhone: suspend (meetingId: String) -> Boolean = { false },
    /** Writes and saves a page about a project from a request, and returns its id and title. Null when it can't. */
    private val pageMaker: (suspend (projectId: String, request: String) -> Pair<String, String>?)? = null,
    /** Runs after Zuri writes: reminders are set again. */
    private val onApplied: suspend () -> Unit = {},
    /** The phone's calendar, to find free times and to book. */
    private val booker: com.craftflowtechnologies.meetingmind.core.calendar.MeetingBooker? = null
) {
    private val applier = ChangeApplier(db, notes, clock, onApplied = onApplied)
    private val stats = WorkStatsRepository(db, zone, clock)

    // ------------------------------------------------------------------ reads

    /** A read this class handles, or null when the tool is not one of its reads. */
    suspend fun read(call: ToolCall, scope: AssistantScope, cloud: Boolean): ToolResult? = when (call.tool) {
        // A project named in the call wins over the one in view, so these work from Work home too.
        AssistantTool.READ_PROJECT -> readProject(call.str("project") ?: scope.projectId, cloud)
        AssistantTool.FREE_TIMES -> freeTimes(call)
        AssistantTool.LIST_PROJECT_ITEMS -> listProjectItems(call.str("project") ?: scope.projectId, call.str("kind")?.uppercase(), cloud)
        AssistantTool.SEARCH_PROJECT -> searchProject(call.str("project") ?: scope.projectId, call.str("query").orEmpty(), cloud)
        AssistantTool.LIST_TASKS -> listTasks(call, scope, cloud)
        AssistantTool.LIST_PROJECTS -> listProjects(cloud)
        AssistantTool.FIND_PERSON -> findPerson(call.str("name"), cloud)
        AssistantTool.LIST_MEETINGS -> listMeetings(call.str("when")?.lowercase(), cloud)
        AssistantTool.LIST_WORK_ITEMS -> listWorkItems(call, cloud)
        AssistantTool.SEARCH_WORK -> searchWork(call.str("query").orEmpty(), call.str("project"), cloud)
        AssistantTool.GET_BRIEF -> brief(call.str("project") ?: scope.projectId.takeIf { call.str("person") == null }, call.str("person"), cloud)
        else -> null
    }

    /** Any note's blocks, for read_note with a note_id. Refused on a cloud turn when its project is confidential. */
    suspend fun readNote(noteId: String, cloud: Boolean): ToolResult {
        val note = db.noteDao().getById(noteId)?.takeIf { it.deletedAt == null }
            ?: return ToolResult("No such note", "error: no note with id $noteId", ok = false)
        if (!visible(note.notebookId, cloud)) return refused()
        if (com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(note.workflow)) return journalLocked()
        val blocks = notes.getDocument(noteId)?.blocks.orEmpty()
        val body = blocks.joinToString("\n") { b -> "${b.id} | ${b.type.name.lowercase()} | ${b.content.text.take(400)}" }
        return ToolResult(
            "Read \"${note.title.ifBlank { "Untitled" }}\"",
            ("title: ${note.title}\n" + body.ifBlank { "(empty)" }).take(6000),
            sources = listOf(source(note))
        )
    }

    /** False when a note sits in a confidential project and this is a cloud turn, or is a page in the locked journal. */
    suspend fun cloudMayReadNote(noteId: String, cloud: Boolean): Boolean {
        val note = db.noteDao().getById(noteId) ?: return true
        return visible(note.notebookId, cloud) && !com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(note.workflow)
    }

    /** True while [noteId] is a journal page and the journal is locked: Zuri neither reads nor changes it. */
    private suspend fun inLockedJournal(noteId: String): Boolean =
        com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hiddenNow() && com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.isJournal(db.noteDao().getById(noteId)?.workflow)

    private fun journalLocked() = ToolResult("Journal is locked", com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.LOCKED_LINE, ok = false)

    suspend fun readProject(projectId: String?, cloud: Boolean): ToolResult {
        val project = resolveProject(projectId) ?: return noProject()
        if (!visible(project.id, cloud)) return refused()
        val s = stats.projectStats(project.id)
        val body = buildString {
            append("name: ${project.name}\n")
            append("space: ${project.space}\n")
            if (s == null) {
                append("no tasks or items counted yet\n")
            } else {
                append("status: ${s.status.ifBlank { "active" }}\n")
                append("progress: ${s.done} of ${s.scope} tasks done (${s.percent}%)\n")
                append("open tasks: ${s.openTasks}, overdue: ${s.overdue}, settled but still open: ${s.settledButOpen}\n")
                append("decisions this week: ${s.decisionsThisWeek}\n")
                if (s.risksBySeverity.isNotEmpty()) {
                    append("risks: ${s.risksBySeverity.entries.joinToString { "${it.key.lowercase()} ${it.value}" }}\n")
                }
                append("activity in the last week: ${s.recentActivity}\n")
            }
        }
        return ToolResult("Read ${project.name}", body)
    }

    suspend fun listProjectItems(projectId: String?, kind: String?, cloud: Boolean): ToolResult {
        val project = resolveProject(projectId) ?: return noProject()
        if (!visible(project.id, cloud)) return refused()
        val items = db.itemDao().allLive()
            .filter { it.projectId == project.id && (kind == null || it.kind == kind) }
            .sortedByDescending { it.createdAt }
            .take(40)
        if (items.isEmpty()) return ToolResult("No items", "no ${kind?.lowercase() ?: "decisions, risks or questions"} in ${project.name}")
        val text = items.joinToString("\n") { "${it.id} | ${it.kind} | ${it.status} | ${it.text.take(200)} | from ${it.source}" }
        return ToolResult("Read ${items.size} items", text)
    }

    suspend fun searchProject(projectId: String?, query: String, cloud: Boolean): ToolResult {
        val project = resolveProject(projectId) ?: return noProject()
        if (!visible(project.id, cloud)) return refused()
        val fts = BibleStore.ftsQuery(query) ?: return ToolResult("Searched ${project.name}", "error: empty query", ok = false)
        val noteLines = runCatching { db.searchDao().notes(fts, 40) }.getOrDefault(emptyList())
            .filter { hit -> db.noteDao().getById(hit.id)?.notebookId == project.id }
            .take(8)
            .map { "note ${it.id} \"${it.title.ifBlank { "Untitled" }}\": ${it.snippet}" }
        val itemLines = db.itemDao().allLive()
            .filter { it.projectId == project.id && it.text.contains(query, ignoreCase = true) }
            .take(8)
            .map { "item ${it.id} ${it.kind}: ${it.text.take(200)}" }
        val all = noteLines + itemLines
        return ToolResult(
            "Searched ${project.name} · ${all.size}",
            all.joinToString("\n").ifBlank { "nothing in ${project.name} matches \"$query\"" }
        )
    }

    private suspend fun listTasks(call: ToolCall, scope: AssistantScope, cloud: Boolean): ToolResult {
        val now = clock()
        val done: Boolean? = when (call.str("status")?.lowercase()) {
            "done" -> true
            "all" -> null
            else -> false
        }
        val projectArg = call.str("project")
        val projectId = projectArg?.let { ref ->
            resolveProject(ref)?.id ?: return ToolResult("No project", "no project called $ref", ok = false)
        }
        val personArg = call.str("person")
        val personId = personArg?.let { name ->
            db.peopleDao().findByName(name)?.takeIf { it.deletedAt == null }?.id
                ?: return ToolResult("No person", "no person called $name in the people list")
        }
        val overdue = if (call.args.has("overdue") && !call.args.isNull("overdue")) call.args.optBoolean("overdue") else null

        val pool = when (done) {
            true -> db.taskDao().completedOnce(200)
            false -> db.taskDao().getOpen()
            null -> db.taskDao().getOpen() + db.taskDao().completedOnce(200)
        }.filter { it.deletedAt == null }
        val projects = db.notebookDao().getAll().filter { it.kind == PROJECT && it.deletedAt == null }.associateBy { it.id }
        val people = db.peopleDao().getAll().associateBy { it.id }
        val inProject = db.workDao().taskProjects().associate { it.taskId to it.projectId }
        val facts = pool.map { t ->
            val p = inProject[t.id]?.let { projects[it] }
            TaskFacts(
                id = t.id,
                title = t.title,
                projectId = p?.id,
                space = t.space ?: p?.space,
                personId = t.personId,
                dueAt = t.dueAt,
                doneAt = t.doneAt,
                projectConfidential = p?.let { confidentialJson(it.propertiesJson) } ?: false
            )
        }
        val picked = ZuriTaskFilter.select(
            facts,
            TaskQuery(
                projectId = projectId,
                personId = personId,
                done = done,
                overdue = overdue,
                space = scope.space,
                cloudTurn = cloud,
                startOfToday = DueDates.startOfDay(now)
            )
        )
        if (picked.isEmpty()) return ToolResult("No tasks", "no tasks match")
        val text = picked.take(40).joinToString("\n") { t ->
            val extras = listOfNotNull(
                t.dueAt?.let { "due ${Instant.ofEpochMilli(it).atZone(zone).toLocalDate()}" },
                if (t.doneAt != null) "done" else null,
                t.projectId?.let { projects[it]?.name?.let { n -> "project $n" } },
                t.personId?.let { people[it]?.name?.let { n -> "owner $n" } }
            )
            "${t.id}: ${t.title}" + if (extras.isEmpty()) "" else " (${extras.joinToString(", ")})"
        }
        return ToolResult("Read ${picked.size} tasks", text)
    }

    // ------------------------------------------------------------------ reads across Work

    private suspend fun workProjects(): List<NotebookEntity> =
        db.notebookDao().getAll().filter { it.kind == PROJECT && it.deletedAt == null && it.archivedAt == null && it.space == WORK }

    /** Every Work project, busiest first. A confidential one is named on a cloud turn, and nothing more. */
    private suspend fun listProjects(cloud: Boolean): ToolResult {
        val projects = workProjects()
        if (projects.isEmpty()) return ToolResult("No projects", "there are no Work projects yet")
        val lines = projects.map { p ->
            if (!visible(p.id, cloud)) return@map 0 to "${p.id} | ${p.name} | locked: confidential, not readable here"
            val st = stats.projectStats(p.id)
            if (st == null) return@map 0 to "${p.id} | ${p.name} | nothing counted yet"
            val next = st.nextDeadline?.let { ", next deadline ${day(it.dueAt)} (${it.title.take(60)})" }.orEmpty()
            (st.overdue * 100 + st.openTasks) to
                "${p.id} | ${p.name} | ${st.status.ifBlank { "active" }} | ${st.openTasks} open tasks, ${st.overdue} overdue, ${st.done} of ${st.scope} done$next"
        }.sortedByDescending { it.first }.map { it.second }
        return ToolResult("Read ${projects.size} project${if (projects.size == 1) "" else "s"}", lines.take(40).joinToString("\n"))
    }

    /** A person, what is open with them either way, and the last recordings they were in. */
    private suspend fun findPerson(name: String?, cloud: Boolean): ToolResult {
        val wanted = name?.trim().orEmpty()
        if (wanted.isEmpty()) return ToolResult("No person", "error: find_person needs a name", ok = false)
        val people = db.workDao().allPeople().filter { it.kind == "PERSON" }
        val matches = people.filter { it.name.equals(wanted, ignoreCase = true) }
            .ifEmpty { people.filter { p -> p.name.contains(wanted, ignoreCase = true) || aliases(p.aliasesJson).any { it.contains(wanted, ignoreCase = true) } } }
        if (matches.isEmpty()) return ToolResult("No person", "no person called $wanted in the people list")
        if (matches.size > 1) {
            return ToolResult("Found ${matches.size} people", "several people match; ask which one: " + matches.take(8).joinToString { it.name })
        }
        val person = matches.first()
        val org = person.orgId?.let { db.peopleDao().getById(it) }
        if (cloud && (person.confidential || org?.confidential == true)) {
            return ToolResult("Confidential person", "error: ${person.name} is marked confidential, so they can only be read on this phone", ok = false)
        }
        val now = clock()
        val today = DueDates.startOfDay(now)
        val projects = db.notebookDao().getAll().associateBy { it.id }
        val items = db.itemDao().allLive().filter { (it.ownerPersonId == person.id || it.counterpartyPersonId == person.id) && !it.itemStatus.isEnd && !hidden(it, cloud) }
        val tasks = db.taskDao().getOpen().filter { it.deletedAt == null && it.personId == person.id && visible(db.workDao().projectOfTask(it.id), cloud) }
        val meetings = db.workDao().noteIdsFor(person.id).mapNotNull { noteId -> db.noteDao().getMeetingsForNote(noteId).firstOrNull() }
            .filter { !(cloud && staysOnPhone(it.id)) }.sortedByDescending { it.createdAt }.take(5)
        val body = buildString {
            append("name: ${person.name}\n")
            person.relationship?.takeIf { it.isNotBlank() }?.let { append("role: $it\n") }
            org?.let { append("organisation: ${it.name}\n") }
            person.lastSeenAt?.let { append("last met: ${day(it)}\n") }
            if (tasks.isNotEmpty()) {
                append("open tasks they own:\n")
                tasks.take(15).forEach { t ->
                    val due = t.dueAt?.let { " (due ${day(it)}${if (it < today) ", overdue" else ""})" }.orEmpty()
                    append("${t.id}: ${t.title}$due\n")
                }
            }
            val promises = items.filter { it.itemKind == ItemKind.COMMITMENT }
            val theirs = promises.filter { it.direction == Direction.THEIRS.name || (it.direction == null && it.ownerPersonId == person.id) }
            val mine = promises - theirs.toSet()
            if (theirs.isNotEmpty()) {
                append("they owe the person:\n")
                theirs.take(12).forEach { append(itemLine(it, projects, today)).append('\n') }
            }
            if (mine.isNotEmpty()) {
                append("the person owes them:\n")
                mine.take(12).forEach { append(itemLine(it, projects, today)).append('\n') }
            }
            val other = items - promises.toSet()
            if (other.isNotEmpty()) {
                append("other open items with them:\n")
                other.take(12).forEach { append(itemLine(it, projects, today)).append('\n') }
            }
            if (meetings.isNotEmpty()) {
                append("recent meetings:\n")
                meetings.forEach { m -> append("${m.id}: ${m.title} (${day(m.createdAt)})\n") }
            }
            if (tasks.isEmpty() && items.isEmpty() && meetings.isEmpty()) append("nothing is open with them and no meetings are recorded\n")
        }
        return ToolResult("Looked up ${person.name}", body.take(6000))
    }

    /** The calendar today or this week, or the latest Work recordings with their summaries. */
    private suspend fun listMeetings(whenArg: String?, cloud: Boolean): ToolResult {
        val now = clock()
        if (whenArg == "recent") {
            val recent = db.workDao().allMeetings().filter { it.recordingType in WorkTypeNames && !(cloud && staysOnPhone(it.id)) }.take(12)
            if (recent.isEmpty()) return ToolResult("No recordings", "no Work meetings have been recorded yet")
            val text = recent.joinToString("\n") { m ->
                "${m.id}: ${m.title} (${day(m.createdAt)})" + (m.summaryText?.trim()?.takeIf { it.isNotEmpty() }?.let { " — ${it.take(300)}" }.orEmpty())
            }
            return ToolResult("Read ${recent.size} recorded meeting${if (recent.size == 1) "" else "s"}", text)
        }
        val week = whenArg == "week"
        val from = if (week) now else DueDates.startOfDay(now)
        val to = DueDates.startOfDay(now) + (if (week) 8 else 1) * DAY
        val events = calendar?.invoke(from, to)
            ?: return ToolResult("Calendar is off", "the app has not been allowed to read the calendar, so upcoming meetings are not known. The person can turn it on in Work settings.")
        if (events.isEmpty()) return ToolResult("No meetings", "nothing on the calendar ${if (week) "in the next seven days" else "today"}")
        val text = events.take(30).joinToString("\n") { e ->
            val at = Instant.ofEpochMilli(e.begin).atZone(zone)
            val time = if (e.allDay) "all day" else "%02d:%02d".format(at.hour, at.minute)
            val state = when {
                e.allDay -> ""
                e.end <= now -> ", over"
                e.begin <= now -> ", on now"
                else -> ""
            }
            val who = if (e.people.isEmpty()) "" else " with " + e.people.take(8).joinToString()
            "${at.toLocalDate()} ${at.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} $time$state: ${e.title.ifBlank { "Untitled" }}$who"
        }
        return ToolResult("Read ${events.size} meeting${if (events.size == 1) "" else "s"}", text)
    }

    /** Decisions, risks, questions, requirements and promises across every Work project. */
    private suspend fun listWorkItems(call: ToolCall, cloud: Boolean): ToolResult {
        val kind = call.str("kind")?.uppercase()
        val projectId = call.str("project")?.let { ref ->
            resolveProject(ref)?.id ?: return ToolResult("No project", "no project called $ref", ok = false)
        }
        if (projectId != null && !visible(projectId, cloud)) return refused()
        val personId = call.str("person")?.let { name ->
            db.peopleDao().findByName(name)?.takeIf { it.deletedAt == null }?.id
                ?: return ToolResult("No person", "no person called $name in the people list")
        }
        val openOnly = call.args.has("open") && !call.args.isNull("open") && call.args.optBoolean("open")
        val projects = db.notebookDao().getAll().associateBy { it.id }
        val today = DueDates.startOfDay(clock())
        val items = db.itemDao().allLive().filter { i ->
            (kind == null || i.kind == kind) &&
                (projectId == null || i.projectId == projectId) &&
                (personId == null || i.ownerPersonId == personId || i.counterpartyPersonId == personId) &&
                (!openOnly || !i.itemStatus.isEnd) &&
                !hidden(i, cloud)
        }.sortedWith(compareByDescending<ItemEntity> { !it.itemStatus.isEnd }.thenByDescending { it.updatedAt })
        if (items.isEmpty()) return ToolResult("No items", "nothing recorded matches")
        val text = items.take(40).map { itemLine(it, projects, today) }.joinToString("\n")
        val more = if (items.size > 40) "\n(${items.size - 40} more not shown; narrow by kind, project or person)" else ""
        return ToolResult("Read ${items.size.coerceAtMost(40)} item${if (items.size == 1) "" else "s"}", text + more)
    }

    /** Notes, recordings and items across Work that match, each led by the source to cite. */
    private suspend fun searchWork(query: String, projectRef: String?, cloud: Boolean): ToolResult {
        if (query.isBlank()) return ToolResult("Searched Work", "error: empty query", ok = false)
        val project = projectRef?.let { resolveProject(it) ?: return ToolResult("No project", "no project called $it", ok = false) }
        if (project != null && !visible(project.id, cloud)) return refused()
        val askScope = if (project != null) AskScope(ContextType.PROJECT, project.id, label = project.name) else AskScope()
        val projects = db.notebookDao().getAll().associateBy { it.id }
        val lines = mutableListOf<String>()
        val found = mutableListOf<com.craftflowtechnologies.meetingmind.ai.assistant.AskSource>()
        // Notes and recordings come from the same scoped search Ask uses.
        ScopedAsk(db, null, clock = clock).gather(query, askScope).filter { it.kind != SourceKind.ITEM }.forEach { src ->
            val note = src.noteId?.let { db.noteDao().getById(it) }
            if (note != null && (!visible(note.notebookId, cloud) || com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(note.workflow))) return@forEach
            if (cloud && src.meetingId?.let { staysOnPhone(it) } == true) return@forEach
            val where = when {
                note != null -> "note ${note.id} \"${src.title}\"" + (note.notebookId?.let { projects[it]?.name }?.let { " in $it" }.orEmpty())
                src.meetingId != null -> "recording ${src.meetingId} \"${src.title}\"" + (src.startMs?.let { " at ${clockTime(it)}" }.orEmpty())
                else -> src.title
            }
            found += src
            lines += "$where${src.date?.let { " (${day(it)})" }.orEmpty()}: ${src.text.trim().take(400)}"
        }
        val terms = com.craftflowtechnologies.meetingmind.ai.assistant.AskEverything.terms(query).ifEmpty { listOf(query) }
        val today = DueDates.startOfDay(clock())
        db.itemDao().allLive()
            .filter { i -> (project == null || i.projectId == project.id) && terms.any { i.text.contains(it, ignoreCase = true) } && !hidden(i, cloud) }
            .sortedByDescending { it.updatedAt }.take(10)
            .forEach { lines += "item " + itemLine(it, projects, today) }
        val scopeName = project?.name ?: "Work"
        return ToolResult("Searched $scopeName · ${lines.size}", lines.take(24).joinToString("\n").ifBlank { "nothing in $scopeName matches \"$query\"" }, sources = found)
    }

    /** What matters now for a project or a person: the context pack, then the project's latest notes. */
    private suspend fun brief(projectRef: String?, personName: String?, cloud: Boolean): ToolResult {
        val packs = ContextPackBuilder(db, clock = clock)
        if (personName != null) {
            val person = db.peopleDao().findByName(personName)?.takeIf { it.deletedAt == null }
                ?: return ToolResult("No person", "no person called $personName in the people list")
            if (cloud && (person.confidential || person.orgId?.let { db.peopleDao().getById(it)?.confidential } == true)) {
                return ToolResult("Confidential person", "error: ${person.name} is marked confidential, so they can only be read on this phone", ok = false)
            }
            val pack = packs.build(PackScope.Entity(ContextType.PERSON, person.id))
            val kept = pack.copy(items = pack.items.filter { !hidden(it, cloud) }, meetings = pack.meetings.filter { !(cloud && staysOnPhone(it.id)) })
            return ToolResult("Read the brief for ${person.name}", kept.render().ifBlank { "nothing is recorded with ${person.name} yet" }.take(6000))
        }
        val project = resolveProject(projectRef) ?: return ToolResult("No project", "error: get_brief needs a project or a person", ok = false)
        if (!visible(project.id, cloud)) return refused()
        val pack = packs.build(PackScope.Entity(ContextType.PROJECT, project.id))
        val kept = pack.copy(meetings = pack.meetings.filter { !(cloud && staysOnPhone(it.id)) })
        val latestNotes = db.workDao().noteIdsInProject(project.id).mapNotNull { db.noteDao().getById(it) }
            .filter { !it.isPrivate && it.deletedAt == null }.sortedByDescending { it.updatedAt }.take(8)
        val body = buildString {
            append("project: ${project.name}\n")
            stats.projectStats(project.id)?.let { st ->
                append("tasks: ${st.openTasks} open, ${st.overdue} overdue, ${st.done} of ${st.scope} done\n")
                st.nextDeadline?.let { append("next deadline: ${it.title.take(80)} on ${day(it.dueAt)}\n") }
            }
            val rendered = kept.render()
            if (rendered.isNotBlank()) append(rendered).append('\n')
            if (latestNotes.isNotEmpty()) {
                append("Latest notes:\n")
                latestNotes.forEach { n -> append("[${n.id}] \"${n.title.ifBlank { "Untitled" }}\" (${day(n.updatedAt)}): ${n.plainText.replace('\n', ' ').trim().take(220)}\n") }
            }
            if (rendered.isBlank() && latestNotes.isEmpty()) append("nothing is recorded in this project yet\n")
        }
        val read = latestNotes.map { source(it) } + kept.meetings.map { m ->
            com.craftflowtechnologies.meetingmind.ai.assistant.AskSource(0, SourceKind.RECORDING, m.title, "", m.at, meetingId = m.id)
        }
        return ToolResult("Read the brief for ${project.name}", body.take(7000), sources = read)
    }

    /** `id | KIND STATUS | text | project, owner, due`. */
    private suspend fun itemLine(i: ItemEntity, projects: Map<String, NotebookEntity>, startOfToday: Long): String {
        val extras = listOfNotNull(
            i.projectId?.let { projects[it]?.name }?.let { "project $it" },
            i.ownerPersonId?.let { db.peopleDao().getById(it)?.name }?.let { "owner $it" },
            i.dueAt?.let { "due ${day(it)}${if (!i.itemStatus.isEnd && it < startOfToday) ", overdue" else ""}" },
            i.severity?.let { "severity ${it.lowercase()}" }
        )
        return "${i.id} | ${i.kind} ${i.status} | ${i.text.take(220)}" + if (extras.isEmpty()) "" else " | ${extras.joinToString(", ")}"
    }

    /** An item a cloud turn must not see: its project is confidential, or its recording stays on this phone. */
    private suspend fun hidden(i: ItemEntity, cloud: Boolean): Boolean =
        cloud && (confidential(i.projectId) || i.meetingId?.let { staysOnPhone(it) } == true)

    private fun day(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    private fun clockTime(ms: Long): String = "%d:%02d".format(ms / 60_000, (ms / 1000) % 60)

    private fun aliases(json: String): List<String> =
        runCatching { org.json.JSONArray(json).let { a -> (0 until a.length()).map { a.optString(it) } } }.getOrDefault(emptyList())

    // ------------------------------------------------------------------ writes

    /** A write this class handles, or null when the call belongs to the app's own path. */
    suspend fun write(call: ToolCall, actionId: String, scope: AssistantScope): ZuriWrite? {
        projectInView = scope.projectId
        return when (call.tool) {
            // With a project (named or the one in view), the task and note join it through ChangeApplier.
            AssistantTool.CREATE_TASK -> {
                val projectId = call.str("project_id") ?: scope.projectId ?: return null
                createTask(actionId, call, scope, projectId)
            }
            AssistantTool.CREATE_NOTE -> {
                val projectId = call.str("project_id") ?: scope.projectId ?: return null
                createNote(actionId, call, scope, projectId)
            }
            AssistantTool.UPDATE_TASK -> updateTask(actionId, call, scope)
            AssistantTool.FILE_NOTE -> fileNote(actionId, call, scope)
            AssistantTool.APPEND_TO_NOTE -> appendToNote(actionId, call, scope)
            AssistantTool.CLOSE_TASKS -> closeTasks(actionId, call, scope)
            AssistantTool.SET_ITEM_STATUS -> setItemStatus(actionId, call, scope)
            AssistantTool.MERGE_TASKS -> mergeTasks(actionId, call, scope)
            AssistantTool.DELETE_TASKS -> deleteTasks(actionId, call, scope)
            AssistantTool.CREATE_PROJECT -> createProject(actionId, call)
            AssistantTool.ADD_ITEM -> addItem(actionId, call, scope)
            AssistantTool.UPDATE_ITEM -> updateItem(actionId, call, scope)
            AssistantTool.CHOOSE_FACT -> chooseFact(actionId, call, scope)
            AssistantTool.CHANGE_PAGE -> changePage(actionId, call, scope)
            AssistantTool.MAKE_PAGE -> makePage(actionId, call, scope)
            AssistantTool.ORGANISE_NOTE -> organiseNote(actionId, call)
            AssistantTool.BOOK_MEETING -> bookMeeting(actionId, call)
            AssistantTool.DRAFT_MESSAGE -> draftMessage(actionId, call)
            AssistantTool.REMEMBER -> remember(actionId, call, scope)
            AssistantTool.FORGET -> forget(actionId, call, scope)
            AssistantTool.TRACK -> track(actionId, call, scope)
            else -> null
        }
    }

    private suspend fun createTask(actionId: String, call: ToolCall, scope: AssistantScope, projectId: String): ZuriWrite {
        val title = call.str("title") ?: return fail(actionId, "create_task needs a title")
        val due = call.str("due")?.let { parseDate(it) }
        val change = Change.CreateTask(
            id = actionId,
            label = "Task: $title",
            source = source(scope),
            title = title,
            dueAt = due?.let { atNine(it) },
            ownerName = call.str("person"),
            projectId = projectId
        )
        val when_ = due?.let { " · due $it" }.orEmpty()
        return applyNow(actionId, change, "Created a task", "created task '$title' in the project", "Task: $title$when_")
    }

    private suspend fun createNote(actionId: String, call: ToolCall, scope: AssistantScope, projectId: String): ZuriWrite {
        val title = call.str("title") ?: "New note"
        val change = Change.CreateNote(
            id = actionId,
            label = "New note: $title",
            source = source(scope),
            title = title,
            markdown = call.str("markdown").orEmpty(),
            projectId = projectId
        )
        return applyNow(actionId, change, "Created a note", "created note '$title' in the project", "New note: $title")
    }

    private suspend fun updateTask(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val taskId = call.str("task_id") ?: return fail(actionId, "update_task needs task_id")
        val dueArg = call.str("due")
        val clearDue = dueArg.isNone()
        val dueAt = if (dueArg == null || clearDue) null else (parseMoment(dueArg) ?: return fail(actionId, "due must be a date, YYYY-MM-DD"))
        val remindArg = call.str("remind_at")
        val clearReminder = remindArg.isNone()
        val remindAt = if (remindArg == null || clearReminder) null else (parseMoment(remindArg) ?: return fail(actionId, "remind_at must be YYYY-MM-DDTHH:MM"))
        if (remindAt != null && remindAt <= clock()) return fail(actionId, "that reminder time has already passed; ask for a later one")
        val repeat = call.str("repeat")?.let { REPEATS[it.trim().lowercase()] ?: return fail(actionId, "repeat must be daily, weekdays, weekly, monthly or none") }
        val priority = call.str("priority")?.let { it.toDoubleOrNull()?.toInt()?.takeIf { p -> p in 1..4 } ?: return fail(actionId, "priority must be 1 to 4") }
        val doing = when (call.str("state")?.lowercase()) { null -> null; "doing" -> true; "to_do", "todo", "to do" -> false; else -> return fail(actionId, "state must be doing or to_do") }
        val ownerName = call.str("owner")
        val mine = ownerName?.trim()?.lowercase() in ME
        val ownerId = if (ownerName == null || mine) null else {
            db.peopleDao().findByName(ownerName)?.takeIf { it.deletedAt == null }?.id
                ?: return fail(actionId, "no person called $ownerName in the people list")
        }
        val change = Change.UpdateTask(
            id = actionId,
            label = "Updated task",
            source = source(scope),
            taskId = taskId,
            dueAt = dueAt,
            ownerPersonId = ownerId,
            title = call.str("title"),
            projectId = call.str("project_id")?.let { ref -> resolveProject(ref)?.id ?: return fail(actionId, "no project called $ref") },
            mine = mine,
            clearDue = clearDue,
            remindAt = remindAt,
            clearReminder = clearReminder,
            priority = priority,
            repeatRule = repeat,
            notes = call.str("notes"),
            doing = doing
        )
        if (change.isEmpty) return fail(actionId, "update_task needs something to change")
        val title = db.taskDao().getById(taskId)?.title?.take(60)
        return applyNow(actionId, change, "Updated a task", "updated task $taskId", title?.let { "Updated “$it”" } ?: "Updated task")
    }

    private suspend fun deleteTasks(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val ids = call.list("task_ids").distinct()
        if (ids.isEmpty()) return fail(actionId, "delete_tasks needs task_ids")
        val preview = ids.map { "• ${db.taskDao().getById(it)?.title ?: return fail(actionId, "no task with id $it")}" }.joinToString("\n")
        val change = Change.DeleteTasks(actionId, "Delete tasks", source(scope), taskIds = ids)
        return proposal(actionId, change, "Delete ${ids.size} task${if (ids.size == 1) "" else "s"}?", preview)
    }

    private suspend fun createProject(actionId: String, call: ToolCall): ZuriWrite {
        val name = call.str("name")?.trim()?.take(80) ?: return fail(actionId, "create_project needs a name")
        resolveProject(name)?.let { return fail(actionId, "there is already a project called ${it.name} (${it.id})") }
        val project = notes.createNotebook(name, com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, isProject = true, propertiesJson = JSONObject().put("status", "Active").toString())
        return ZuriWrite(
            result = ToolResult("Made the project $name", "created project '$name' with id ${project.id}"),
            action = AssistantAction(actionId, "New project: $name"),
            // To the Trash rather than gone: anything put in it since stays safe.
            undo = { notes.trashNotebook(project.id) }
        )
    }

    private suspend fun addItem(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val kind = ItemKind.entries.firstOrNull { it.name == call.str("kind")?.uppercase() } ?: return fail(actionId, "kind must be DECISION, QUESTION, RISK, REQUIREMENT or COMMITMENT")
        val text = call.str("text") ?: return fail(actionId, "add_item needs text")
        val ref = call.str("project_id") ?: scope.projectId ?: return fail(actionId, "add_item needs a project; ask which one")
        val project = resolveProject(ref) ?: return fail(actionId, "no project called $ref")
        val word = when (kind) { ItemKind.DECISION -> "decision"; ItemKind.QUESTION -> "question"; ItemKind.RISK -> "risk"; ItemKind.COMMITMENT -> "promise"; else -> kind.name.lowercase() }
        val change = Change.CreateItem(
            actionId, "New $word", source(scope), kind = kind, text = text, projectId = project.id,
            severity = severity(call), ownerName = call.str("owner"), reason = call.str("reason")
        )
        return applyNow(actionId, change, "Added a $word", "recorded the $word in ${project.name}", "New $word: ${text.take(80)}")
    }

    private suspend fun updateItem(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val itemId = call.str("item_id") ?: return fail(actionId, "update_item needs item_id")
        val item = db.itemDao().getById(itemId)?.takeIf { it.deletedAt == null } ?: return fail(actionId, "no item with id $itemId")
        val due = call.str("due")?.let { parseDate(it) ?: return fail(actionId, "due must be a date, YYYY-MM-DD") }
        val change = Change.UpdateItem(
            actionId, "Updated", source(scope), itemId = itemId, text = call.str("text"), severity = severity(call),
            ownerName = call.str("owner"), reason = call.str("reason"), dueAt = due?.let { atNine(it) }
        )
        return applyNow(actionId, change, "Updated it", "updated item $itemId", "Updated “${(call.str("text") ?: item.text).take(60)}”")
    }

    private suspend fun chooseFact(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val fact = call.str("fact") ?: return fail(actionId, "choose_fact needs a fact")
        val value = call.str("value") ?: return fail(actionId, "choose_fact needs a value")
        val project = resolveProject(call.str("project_id") ?: scope.projectId) ?: return fail(actionId, "choose_fact needs a project; ask which one")
        val change = Change.PickFact(actionId, "Settled $fact", source(scope), projectId = project.id, fact = fact, value = value)
        return applyNow(actionId, change, "Settled $fact", "$fact is now $value", "$fact: $value")
    }

    private val pictures = com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository(db, clock)

    /** How a page is arranged is the person's own view of it, so it changes as they ask, with Undo. */
    private suspend fun changePage(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val name = call.str("part") ?: return fail(actionId, "change_page needs a part")
        val project = resolveProject(call.str("project_id") ?: scope.projectId) ?: return fail(actionId, "change_page needs a project; ask which one")
        val state = pictures.page(project.id) ?: return fail(actionId, "no such project")
        val before = state.layout
        val parts = state.picture.parts
        fun plain(s: String) = s.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
        fun same(title: String) = plain(title) == plain(name) || plain(name).length > 3 && (plain(name) in plain(title) || plain(title) in plain(name))
        val action = call.str("action")?.lowercase()
        val addable = com.craftflowtechnologies.meetingmind.feature.work.room.AddableParts
        val key = before.added.firstOrNull { same(it.title) }?.let { com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.keyOf(it) }
            ?: parts.firstOrNull { same(it.title) || plain(it.key) == plain(name) }?.key
        val keys = com.craftflowtechnologies.meetingmind.feature.work.room.pageParts(state).map { it.key }
        fun move(to: com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.Move) = key?.let { before.move(keys, it, to) }
        val after = when (action) {
            "add" -> addable.firstOrNull { same(it.title) }?.let { before.add(it) } ?: key?.let { before.show(it) }
            "hide" -> key?.let { before.hide(it) }
            "remove" -> key?.let { before.remove(it) }
            "show" -> key?.let { before.show(it) }
            "pin" -> key?.let { before.pin(it, true) }
            "unpin" -> key?.let { before.pin(it, false) }
            "top" -> move(com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.Move.TOP)
            "up" -> move(com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.Move.UP)
            "down" -> move(com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.Move.DOWN)
            "bottom" -> move(com.craftflowtechnologies.meetingmind.core.work.picture.PageLayout.Move.BOTTOM)
            else -> return fail(actionId, "action must be hide, show, top, up, down, bottom, pin, unpin, add or remove")
        } ?: return fail(actionId, "the page has no part called $name; it has " + parts.filter { it.key in keys }.joinToString { it.title } + "; it can add " + addable.joinToString { it.title })
        pictures.arrange(project.id) { after }
        return ZuriWrite(
            result = ToolResult("Changed the page", "the page of ${project.name} was changed: $action $name"),
            action = AssistantAction(actionId, "${project.name} page: $action ${name.lowercase()}"),
            undo = { pictures.arrange(project.id) { before } }
        )
    }

    private suspend fun makePage(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val request = call.str("request") ?: return fail(actionId, "make_page needs a request")
        val project = resolveProject(call.str("project_id") ?: scope.projectId) ?: return fail(actionId, "make_page needs a project; ask which one")
        if (confidentialJson(project.propertiesJson)) return fail(actionId, "that project is locked")
        val (id, title) = pageMaker?.invoke(project.id, request) ?: return fail(actionId, "the page could not be made just now")
        return ZuriWrite(
            result = ToolResult("Made a page", "made the page '$title'; it is on the project under Page, Pages you made"),
            action = AssistantAction(actionId, "New page: $title"),
            undo = { db.projectPageDao().delete(id) }
        )
    }

    private suspend fun organiseNote(actionId: String, call: ToolCall): ZuriWrite {
        val noteId = call.str("note_id") ?: return fail(actionId, "organise_note needs note_id")
        val note = db.noteDao().getById(noteId)?.takeIf { it.deletedAt == null } ?: return fail(actionId, "no note with id $noteId")
        if (inLockedJournal(noteId)) return fail(actionId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.LOCKED_LINE)
        val project = note.notebookId?.let { pictures.state(it) } ?: return fail(actionId, "that note is not in a project; file it first")
        val id = project.project.id
        val heading = call.str("heading")
        val old = if (call.args.has("out_of_date") && !call.args.isNull("out_of_date")) call.args.optBoolean("out_of_date") else null
        if (heading == null && old == null) return fail(actionId, "organise_note needs a heading or out_of_date")
        heading?.let { pictures.setGroup(id, noteId, it.takeIf { h -> !h.isNone() }) }
        old?.let { pictures.setOld(id, noteId, it) }
        val what = listOfNotNull(heading?.let { if (it.isNone()) "out of its heading" else "under “$it”" }, old?.let { if (it) "may be out of date" else "still right" }).joinToString(", ")
        return ZuriWrite(
            result = ToolResult("Sorted a note", "note $noteId: $what"),
            action = AssistantAction(actionId, "“${note.title.ifBlank { "Untitled" }.take(50)}”: $what", openNoteId = noteId),
            undo = { pictures.setGroup(id, noteId, project.groups[noteId]); pictures.setOld(id, noteId, noteId in project.old) }
        )
    }

    private fun severity(call: ToolCall): String? = call.str("severity")?.uppercase()?.takeIf { it in setOf("LOW", "MEDIUM", "HIGH") }

    private suspend fun fileNote(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val noteId = call.str("note_id") ?: return fail(actionId, "file_note needs note_id")
        val projectId = call.str("project_id") ?: return fail(actionId, "file_note needs project_id")
        if (inLockedJournal(noteId)) return fail(actionId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.LOCKED_LINE)
        val change = Change.FileNote(actionId, "File note", source(scope), noteId = noteId, projectId = projectId)
        return applyNow(actionId, change, "Filed the note", "filed note $noteId in project $projectId", "Filed a note", openNoteId = noteId)
    }

    private suspend fun appendToNote(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val noteId = call.str("note_id") ?: return fail(actionId, "append_to_note needs note_id")
        val markdown = call.str("markdown") ?: return fail(actionId, "append_to_note needs markdown")
        if (inLockedJournal(noteId)) return fail(actionId, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.LOCKED_LINE)
        val change = Change.AppendToNote(actionId, "Add to note", source(scope), noteId = noteId, markdown = markdown)
        return applyNow(actionId, change, "Added to the note", "appended to note $noteId", "Added to a note", openNoteId = noteId)
    }

    private suspend fun freeTimes(call: ToolCall): ToolResult {
        val none = ToolResult("No calendar", "error: the calendar can't be read; the person can allow it on the Book a meeting page", ok = false)
        val minutes = call.str("minutes")?.toDoubleOrNull()?.toInt()?.takeIf { it in 5..480 } ?: 30
        val day = call.str("day")?.let { runCatching { java.time.LocalDate.parse(it) }.getOrNull() ?: return ToolResult("Couldn't look", "error: day must be YYYY-MM-DD", ok = false) }
        val from = maxOf(clock(), day?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: 0L)
        val until = day?.plusDays(1)?.atStartOfDay(zone)?.toInstant()?.toEpochMilli() ?: (from + 7 * 86_400_000L)
        val part = when (call.str("part")?.lowercase()) {
            "morning" -> com.craftflowtechnologies.meetingmind.core.calendar.TimePreference.MORNING
            "afternoon" -> com.craftflowtechnologies.meetingmind.core.calendar.TimePreference.AFTERNOON
            else -> com.craftflowtechnologies.meetingmind.core.calendar.TimePreference.ANY
        }
        val slots = booker?.free(from, until, minutes, part) ?: return none
        if (slots.isEmpty()) return ToolResult("No free time", "no free time of $minutes minutes then")
        val format = java.time.format.DateTimeFormatter.ofPattern("EEE yyyy-MM-dd'T'HH:mm", java.util.Locale.ENGLISH)
        return ToolResult("Looked at your calendar", "free for $minutes minutes from:\n" + slots.joinToString("\n") { "- " + java.time.Instant.ofEpochMilli(it.startMs).atZone(zone).format(format) })
    }

    /** Only a proposal: the calendar is written, and anyone invited, when the person taps Yes. */
    private suspend fun bookMeeting(actionId: String, call: ToolCall): ZuriWrite {
        val title = call.str("title") ?: return fail(actionId, "book_meeting needs a title")
        val start = call.str("start")?.takeIf { 'T' in it }?.let { parseMoment(it) } ?: return fail(actionId, "start must be YYYY-MM-DDTHH:MM; use free_times to offer some")
        if (start <= clock()) return fail(actionId, "that time has already passed")
        val calendar = booker?.takeIf { it.canBook() } ?: return fail(actionId, "the calendar can't be written to; the person can allow it on the Book a meeting page")
        val minutes = call.str("minutes")?.toDoubleOrNull()?.toInt()?.takeIf { it in 5..480 } ?: 30
        val names = call.list("people").distinct()
        val known = names.map { n -> n to db.peopleDao().findByName(n)?.takeIf { it.deletedAt == null } }
        val guests = known.map { (n, p) -> com.craftflowtechnologies.meetingmind.core.calendar.BookingAttendee(p?.name ?: n, p?.let { com.craftflowtechnologies.meetingmind.feature.calendar.SchedulerViewModel.emailOf(it) }) }
        val whenWords = java.time.Instant.ofEpochMilli(start).atZone(zone).format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM, HH:mm", java.util.Locale.getDefault()))
        val invited = guests.filter { it.email != null }
        val busy = calendar.free(start, start + minutes * 60_000L, minutes, com.craftflowtechnologies.meetingmind.core.calendar.TimePreference.ANY)
        val preview = listOfNotNull(
            "$whenWords, $minutes minutes",
            invited.takeIf { it.isNotEmpty() }?.let { "Invites go to " + it.joinToString { g -> g.name } },
            guests.filter { it.email == null }.takeIf { it.isNotEmpty() }?.let { "No email for " + it.joinToString { g -> g.name } + ", so no invite" },
            "You may already have something then".takeIf { busy != null && busy.none { it.startMs == start } },
            call.str("agenda")
        ).joinToString("\n")
        var event: Long? = null
        return ZuriWrite(
            result = ToolResult("Ready to book: $title", "waiting for the person to confirm; nothing is booked and nobody is invited yet"),
            action = AssistantAction(actionId, "Book “$title”?", preview = preview, needsConfirmation = true),
            undo = { event?.let { calendar.cancel(it) } },
            confirm = {
                event = calendar.book(com.craftflowtechnologies.meetingmind.core.calendar.BookingDraft(title, call.str("agenda").orEmpty(), start, start + minutes * 60_000L, attendees = guests))
                event != null
            }
        )
    }

    private suspend fun remember(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val text = call.str("text")?.trim()?.take(300) ?: return fail(actionId, "remember needs text")
        // Said about a locked project, or while in one, it could give away what the lock keeps.
        val here = scope.projectId?.let { resolveProject(it) }
        val project = call.str("project_id")?.let { resolveProject(it) ?: return fail(actionId, "no such project") }
        if (listOfNotNull(here, project).any { confidentialJson(it.propertiesJson) }) return fail(actionId, "that project is locked, so nothing from it is remembered")
        val had = db.zuriDao().memoryFor(project?.id).firstOrNull { it.text.equals(text, ignoreCase = true) }
        val row = had ?: com.craftflowtechnologies.meetingmind.core.database.ZuriMemoryEntity("mem_" + java.util.UUID.randomUUID(), project?.id, text, clock(), clock())
        db.zuriDao().upsertMemory(row)
        return ZuriWrite(
            result = ToolResult("Remembered", "remembered: $text"),
            action = AssistantAction(actionId, "Zuri will remember: $text"),
            undo = if (had != null) null else ({ db.zuriDao().forget(row.id) })
        )
    }

    private suspend fun forget(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val text = call.str("text")?.trim() ?: return fail(actionId, "forget needs text")
        val all = db.zuriDao().memoryFor(scope.projectId)
        val row = all.firstOrNull { it.text.equals(text, ignoreCase = true) } ?: all.filter { it.text.contains(text, ignoreCase = true) || text.contains(it.text, ignoreCase = true) }.singleOrNull()
            ?: return fail(actionId, "nothing remembered matches that. Remembered: " + all.joinToString("; ") { it.text })
        db.zuriDao().forget(row.id)
        return ZuriWrite(ToolResult("Forgot it", "forgot: ${row.text}"), AssistantAction(actionId, "Forgotten: ${row.text}"), undo = { db.zuriDao().upsertMemory(row) })
    }

    private suspend fun track(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val what = call.str("what") ?: return fail(actionId, "track needs what to look for")
        val project = resolveProject(call.str("project_id") ?: scope.projectId) ?: return fail(actionId, "track needs a project; ask which one")
        if (confidentialJson(project.propertiesJson)) return fail(actionId, "that project is locked")
        val made = pictures.startTracker(project.id, what, call.list("columns")) ?: return fail(actionId, "that project already keeps as many lists as it can")
        return ZuriWrite(
            result = ToolResult("Started a list", "the list '${made.title}' is on ${project.name}'s page and fills the next time its notes are read"),
            action = AssistantAction(actionId, "Keeping track of: ${made.what}"),
            undo = { pictures.stopTracker(project.id, made.id) }
        )
    }

    private suspend fun draftMessage(actionId: String, call: ToolCall): ZuriWrite {
        val text = call.str("text") ?: return fail(actionId, "draft_message needs text")
        val to = call.str("to")
        val person = to?.let { db.peopleDao().findByName(it)?.takeIf { p -> p.deletedAt == null } }
        return ZuriWrite(
            result = ToolResult("Wrote a message", "the message is on screen with a Send button; nothing has been sent. Do not repeat its words"),
            action = AssistantAction(actionId, if (to == null) "A message to send" else "A message for ${person?.name ?: to}", preview = text,
                draft = com.craftflowtechnologies.meetingmind.ai.assistant.MessageDraft(call.str("subject").orEmpty(), text, person?.id))
        )
    }

    private suspend fun closeTasks(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val ids = call.list("task_ids").distinct()
        if (ids.isEmpty()) return fail(actionId, "close_tasks needs task_ids")
        val preview = ids.map { "• ${db.taskDao().getById(it)?.title ?: it}" }.joinToString("\n")
        val change = Change.CloseTasks(actionId, "Close tasks", source(scope), taskIds = ids, reason = call.str("reason").orEmpty())
        return proposal(actionId, change, "Mark ${ids.size} task${if (ids.size == 1) "" else "s"} done?", preview)
    }

    private suspend fun setItemStatus(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val itemId = call.str("item_id") ?: return fail(actionId, "set_item_status needs item_id")
        val wanted = call.str("status")?.uppercase() ?: return fail(actionId, "set_item_status needs a status")
        val status = ItemStatus.entries.firstOrNull { it.name == wanted } ?: return fail(actionId, "unknown status $wanted")
        val item = db.itemDao().getById(itemId)?.takeIf { it.deletedAt == null } ?: return fail(actionId, "no item with id $itemId")
        val change = Change.SetItemStatus(actionId, "Set status", source(scope), itemId = itemId, status = status, reason = call.str("reason").orEmpty())
        return proposal(
            actionId, change,
            "Set \"${item.text.take(60)}\" to ${status.name.lowercase()}?",
            item.text.take(200)
        )
    }

    private suspend fun mergeTasks(actionId: String, call: ToolCall, scope: AssistantScope): ZuriWrite {
        val keep = call.str("keep_id") ?: return fail(actionId, "merge_tasks needs keep_id")
        val merge = call.list("merge_ids").filter { it != keep }.distinct()
        if (merge.isEmpty()) return fail(actionId, "merge_tasks needs merge_ids")
        val preview = (listOf(keep) + merge).map { "• ${db.taskDao().getById(it)?.title ?: it}" }.joinToString("\n")
        val change = Change.MergeTasks(actionId, "Merge tasks", source(scope), keepId = keep, mergeIds = merge)
        return proposal(actionId, change, "Merge ${merge.size} task${if (merge.size == 1) "" else "s"} into one?", preview)
    }

    // ------------------------------------------------------------------ helpers

    /** Applies one change at once. Nothing it wrote survives an undo. */
    private suspend fun applyNow(
        actionId: String,
        change: Change,
        chip: String,
        text: String,
        label: String,
        openNoteId: String? = null
    ): ZuriWrite {
        // Watch: the person set this project so that nothing changes until they tap.
        if (watching(change)) return proposal(actionId, change, label, text)
        val applied: AppliedChangeSet = applier.apply(ChangeSet(actionId, label, listOf(change), clock()))
        if (applied.applied.isEmpty()) return fail(actionId, applied.skipped.firstOrNull()?.reason ?: "nothing to change")
        return ZuriWrite(
            result = ToolResult(chip, text),
            action = AssistantAction(actionId, label, openNoteId = openNoteId),
            undo = { applied.undoAll() }
        )
    }

    /** A proposal: nothing is written until the person confirms. */
    private fun proposal(actionId: String, change: Change, label: String, preview: String): ZuriWrite {
        val set = ChangeSet(actionId, label, listOf(change), clock())
        var applied: AppliedChangeSet? = null
        return ZuriWrite(
            result = ToolResult("Proposed: $label", "waiting for the person to confirm; nothing has changed yet"),
            action = AssistantAction(actionId, label, preview = preview, needsConfirmation = true),
            undo = { applied?.undoAll() },
            confirm = {
                val result = applier.apply(set)
                applied = result
                result.applied.isNotEmpty()
            }
        )
    }

    private fun fail(actionId: String, why: String) = ZuriWrite(
        result = ToolResult("Couldn't do that", "error: $why", ok = false),
        action = AssistantAction(actionId, why, state = AssistantAction.State.DISCARDED)
    )

    /** The project open on screen for the write being handled. */
    private var projectInView: String? = null

    /** True when the project this change lands in is set to Watch. */
    private suspend fun watching(change: Change): Boolean {
        val projectId = when (change) {
            is Change.CreateTask -> change.projectId
            is Change.CreateNote -> change.projectId
            is Change.CreateItem -> change.projectId
            is Change.FileNote -> change.projectId
            is Change.PickFact -> change.projectId
            is Change.UpdateItem -> db.itemDao().getById(change.itemId)?.projectId
            is Change.UpdateTask -> db.workDao().projectOfTask(change.taskId)
            else -> null
        } ?: projectInView ?: return false
        val props = db.notebookDao().getById(projectId)?.propertiesJson
        return com.craftflowtechnologies.meetingmind.core.work.ZuriDials.of(props) == com.craftflowtechnologies.meetingmind.core.work.ZuriDial.WATCH
    }

    private fun source(scope: AssistantScope) = ChangeSource(label = "Asked Zuri", noteId = scope.noteId)

    private suspend fun resolveProject(ref: String?): NotebookEntity? {
        if (ref.isNullOrBlank()) return null
        return db.notebookDao().getById(ref)?.takeIf { it.kind == PROJECT && it.deletedAt == null }
            ?: db.notebookDao().getAll().firstOrNull { it.kind == PROJECT && it.deletedAt == null && it.name.equals(ref.trim(), ignoreCase = true) }
    }

    private suspend fun visible(projectId: String?, cloud: Boolean): Boolean =
        ZuriRules.cloudMayRead(confidential(projectId), cloud)

    private suspend fun confidential(projectId: String?): Boolean =
        projectId?.let { db.notebookDao().getById(it) }?.let { confidentialJson(it.propertiesJson) } ?: false

    private fun noProject() = ToolResult("No project", "error: no project in view", ok = false)

    private fun refused() = ToolResult(
        "Confidential project",
        "error: this project is confidential, so it can only be read on this phone",
        ok = false
    )

    private fun source(note: com.craftflowtechnologies.meetingmind.core.database.NoteEntity) =
        com.craftflowtechnologies.meetingmind.ai.assistant.AskSource(0, SourceKind.NOTE, note.title, note.plainText.take(200), note.updatedAt, noteId = note.id)

    private fun String?.isNone(): Boolean = this?.trim()?.lowercase() in setOf("none", "never", "clear")

    /** A day (nine in the morning) or a day and a time. */
    private fun parseMoment(text: String): Long? =
        runCatching { java.time.LocalDateTime.parse(text.trim().take(16)).atZone(zone).toInstant().toEpochMilli() }.getOrNull()
            ?: parseDate(text)?.let { atNine(it) }

    private fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text.take(10)) }.getOrNull()

    private fun atNine(date: LocalDate): Long = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

    private companion object {
        const val PROJECT = "PROJECT"
        const val WORK = "WORK"
        const val DAY = 86_400_000L
        val ME = setOf("me", "myself", "i", "mine")
        val REPEATS = mapOf(
            "daily" to "FREQ=DAILY", "weekdays" to "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR",
            "weekly" to "FREQ=WEEKLY", "monthly" to "FREQ=MONTHLY", "none" to ""
        )

        fun confidentialJson(json: String): Boolean = runCatching { JSONObject(json).optBoolean("confidential") }.getOrDefault(false)
    }
}
