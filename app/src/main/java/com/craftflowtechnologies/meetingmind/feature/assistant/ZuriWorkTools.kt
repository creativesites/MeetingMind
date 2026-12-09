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
import com.craftflowtechnologies.meetingmind.core.work.DueDates
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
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
internal class ZuriWorkTools(
    private val db: MeetMindDatabase,
    private val notes: NoteRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault()
) {
    private val applier = ChangeApplier(db, notes, clock)
    private val stats = WorkStatsRepository(db, zone, clock)

    // ------------------------------------------------------------------ reads

    /** A read this class handles, or null when the tool is not one of its reads. */
    suspend fun read(call: ToolCall, scope: AssistantScope, cloud: Boolean): ToolResult? = when (call.tool) {
        AssistantTool.READ_PROJECT -> readProject(scope.projectId, cloud)
        AssistantTool.LIST_PROJECT_ITEMS -> listProjectItems(scope.projectId, call.str("kind")?.uppercase(), cloud)
        AssistantTool.SEARCH_PROJECT -> searchProject(scope.projectId, call.str("query").orEmpty(), cloud)
        AssistantTool.LIST_TASKS -> listTasks(call, scope, cloud)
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
            ("title: ${note.title}\n" + body.ifBlank { "(empty)" }).take(6000)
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
        val facts = pool.map { t ->
            val p = t.listId?.let { projects[it] }
            TaskFacts(
                id = t.id,
                title = t.title,
                projectId = t.listId,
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

    // ------------------------------------------------------------------ writes

    /** A write this class handles, or null when the call belongs to the app's own path. */
    suspend fun write(call: ToolCall, actionId: String, scope: AssistantScope): ZuriWrite? {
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
        val due = if (dueArg == null) null else (parseDate(dueArg) ?: return fail(actionId, "due must be a date, YYYY-MM-DD"))
        val ownerName = call.str("owner")
        val ownerId = if (ownerName == null) null else {
            db.peopleDao().findByName(ownerName)?.takeIf { it.deletedAt == null }?.id
                ?: return fail(actionId, "no person called $ownerName in the people list")
        }
        val change = Change.UpdateTask(
            id = actionId,
            label = "Updated task",
            source = source(scope),
            taskId = taskId,
            dueAt = due?.let { atNine(it) },
            ownerPersonId = ownerId,
            title = call.str("title"),
            projectId = call.str("project_id")
        )
        return applyNow(actionId, change, "Updated a task", "updated task $taskId", "Updated task")
    }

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

    private fun parseDate(text: String): LocalDate? = runCatching { LocalDate.parse(text.take(10)) }.getOrNull()

    private fun atNine(date: LocalDate): Long = date.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

    private companion object {
        const val PROJECT = "PROJECT"

        fun confidentialJson(json: String): Boolean = runCatching { JSONObject(json).optBoolean("confidential") }.getOrDefault(false)
    }
}
