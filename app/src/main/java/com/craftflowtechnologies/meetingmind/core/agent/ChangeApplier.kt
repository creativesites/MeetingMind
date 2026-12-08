package com.craftflowtechnologies.meetingmind.core.agent

import androidx.room.withTransaction
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.ItemEventEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.tasks.TaskKind
import com.craftflowtechnologies.meetingmind.core.work.ItemEventType
import com.craftflowtechnologies.meetingmind.core.work.ItemSource
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/** A change that was applied, with the steps that undo it. */
class AppliedChange internal constructor(val change: Change, internal val steps: List<UndoStep>)

/** A change that was selected but could not be applied, with the plain reason. */
data class SkippedChange(val change: Change, val reason: String)

/**
 * The result of [ChangeApplier.apply]: what was written, what was skipped, and [undoAll] to put
 * everything back. Undo works from the before-state captured at apply time.
 */
class AppliedChangeSet internal constructor(
    val changeSetId: String,
    val applied: List<AppliedChange>,
    val skipped: List<SkippedChange>,
    private val applier: ChangeApplier
) {
    var isUndone: Boolean = false
        private set

    /** Reverses every applied change, newest first, in one transaction. Returns the number of steps undone. */
    suspend fun undoAll(): Int {
        if (isUndone) return 0
        val count = applier.undo(applied)
        isUndone = true
        return count
    }
}

/** One reversible write: how to put back what it changed, and how to log that it was put back. */
internal class UndoStep(
    val entityType: String,
    val entityId: String,
    val itemId: String?,
    val type: ItemEventType,
    val restore: suspend () -> Unit
)

/**
 * Applies a chosen subset of a [ChangeSet] in one transaction, where possible.
 *
 * Each change checks its own preconditions first (rows still exist, project still a project). A
 * change that fails them is skipped and reported; it writes nothing. Any other error rolls the whole
 * batch back. Every write logs an `item_events` row whose afterJson carries `{"by":"ZURI"}` and the
 * source label, so the Timeline can show what the agent did. The schema is unchanged: task and note
 * events use entityType TASK and NOTE with a null itemId.
 */
class ChangeApplier(
    private val database: MeetMindDatabase,
    private val notes: NoteRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: (prefix: String) -> String = { prefix -> "${prefix}_${UUID.randomUUID()}" }
) {
    private val tasks = database.taskDao()
    private val items = database.itemDao()
    private val people = database.peopleDao()
    private val noteDao = database.noteDao()
    private val notebooks = database.notebookDao()

    suspend fun apply(set: ChangeSet, selectedIds: Set<String>? = null): AppliedChangeSet = withContext(Dispatchers.IO) {
        val applied = mutableListOf<AppliedChange>()
        val skipped = mutableListOf<SkippedChange>()
        val chosen = set.changes.filter { selectedIds == null || it.id in selectedIds }
        database.withTransaction {
            for (change in chosen) {
                val steps = try {
                    applyOne(change)
                } catch (e: SkipChange) {
                    skipped += SkippedChange(change, e.reason)
                    continue
                }
                applied += AppliedChange(change, steps)
            }
        }
        AppliedChangeSet(set.id, applied, skipped, this@ChangeApplier)
    }

    internal suspend fun undo(applied: List<AppliedChange>): Int = withContext(Dispatchers.IO) {
        database.withTransaction {
            var count = 0
            for (entry in applied.asReversed()) {
                for (step in entry.steps.asReversed()) {
                    step.restore()
                    log(step.entityType, step.entityId, step.itemId, step.type, null, zuri(JSONObject().put("undo", true)))
                    count++
                }
            }
            count
        }
    }

    // ------------------------------------------------------------------ per change

    private suspend fun applyOne(change: Change): List<UndoStep> {
        val now = clock()
        return when (change) {
            is Change.CreateNote -> {
                val project = change.projectId?.let { liveProject(it) }
                val note = notes.createNote(
                    workflow = RecordingType.GENERAL,
                    title = change.title.trim(),
                    notebookId = project?.id,
                    useTemplate = false,
                    initialBlocks = MarkdownImport.parse(change.markdown, ""),
                )
                log("NOTE", note.id, null, ItemEventType.CREATED, null, sourced(change).put("title", note.title))
                listOf(UndoStep("NOTE", note.id, null, ItemEventType.CREATED) { notes.moveToTrash(note.id) })
            }

            is Change.CreateTask -> {
                val project = change.projectId?.let { liveProject(it) }
                val (ownerId, createdPerson) = when {
                    change.ownerPersonId != null -> livePerson(change.ownerPersonId).id to null
                    !change.ownerName.isNullOrBlank() -> findOrCreatePerson(change.ownerName, now)
                    else -> null to null
                }
                val task = TaskEntity(
                    id = newId("task"),
                    title = change.title.trim(),
                    notes = "",
                    kind = TaskKind.TASK.name,
                    dueAt = change.dueAt,
                    remindAt = null,
                    repeat = "NONE",
                    doneAt = null,
                    personId = ownerId,
                    noteId = null,
                    blockId = null,
                    meetingId = null,
                    startMs = null,
                    scripture = null,
                    createdAt = now,
                    updatedAt = now,
                    listId = project?.id,
                    space = project?.space,
                )
                tasks.upsert(task)
                log("TASK", task.id, null, ItemEventType.CREATED, null, sourced(change).put("title", task.title))
                buildList {
                    add(UndoStep("TASK", task.id, null, ItemEventType.CREATED) { tasks.setDeleted(task.id, clock()) })
                    createdPerson?.let { personId ->
                        add(UndoStep("PERSON", personId, null, ItemEventType.CREATED) { people.setDeleted(personId, clock()) })
                    }
                }
            }

            is Change.UpdateTask -> {
                val before = liveTask(change.taskId)
                val project = change.projectId?.let { liveProject(it) }
                val ownerId = change.ownerPersonId?.let { livePerson(it).id }
                val after = before.copy(
                    dueAt = change.dueAt ?: before.dueAt,
                    personId = ownerId ?: before.personId,
                    title = change.title?.trim()?.takeIf { it.isNotEmpty() } ?: before.title,
                    listId = project?.id ?: before.listId,
                    space = project?.space ?: before.space,
                    updatedAt = now
                )
                val fields = listOf(
                    FieldChange(ItemEventType.DUE_CHANGED, "dueAt", before.dueAt, after.dueAt),
                    FieldChange(ItemEventType.OWNER_CHANGED, "personId", before.personId, after.personId),
                    FieldChange(ItemEventType.TEXT_CHANGED, "title", before.title, after.title),
                    FieldChange(ItemEventType.PROJECT_CHANGED, "listId", before.listId, after.listId),
                ).filter { it.before != it.after }
                if (fields.isEmpty()) skip("Nothing would change.")
                tasks.upsert(after)
                for (f in fields) {
                    log("TASK", before.id, null, f.type,
                        JSONObject().put(f.key, f.before ?: JSONObject.NULL),
                        sourced(change).put(f.key, f.after ?: JSONObject.NULL))
                }
                listOf(UndoStep("TASK", before.id, null, fields.first().type) { tasks.upsert(before) })
            }

            is Change.CloseTasks -> {
                val open = change.taskIds.map { liveTask(it) }
                if (open.any { it.doneAt != null }) skip("A task is already done.")
                val steps = mutableListOf<UndoStep>()
                for (task in open) {
                    tasks.setDone(task.id, now, now)
                    log("TASK", task.id, null, ItemEventType.STATUS, JSONObject().put("doneAt", JSONObject.NULL),
                        sourced(change).put("doneAt", now).put("reason", change.reason))
                    steps += UndoStep("TASK", task.id, null, ItemEventType.STATUS) { tasks.upsert(task) }
                    // A commitment that was waiting on this task completes with it, as ticking it would.
                    for (item in items.commitmentsForTask(task.id).filter { it.itemStatus == ItemStatus.OPEN }) {
                        items.update(item.copy(status = ItemStatus.COMPLETED.name, closedAt = now, updatedAt = now))
                        log("ITEM", item.id, item.id, ItemEventType.STATUS, JSONObject().put("status", item.status),
                            sourced(change).put("status", ItemStatus.COMPLETED.name))
                        steps += UndoStep("ITEM", item.id, item.id, ItemEventType.STATUS) { items.update(item) }
                    }
                }
                steps
            }

            is Change.MergeTasks -> {
                val keep = liveTask(change.keepId)
                val merged = change.mergeIds.map { liveTask(it) }
                if (merged.any { it.id == keep.id }) skip("A task can't be merged into itself.")
                merged.map { task ->
                    tasks.setDeleted(task.id, now)
                    log("TASK", task.id, null, ItemEventType.SUPERSEDED, JSONObject().put("deletedAt", JSONObject.NULL),
                        sourced(change).put("mergedInto", keep.id))
                    UndoStep("TASK", task.id, null, ItemEventType.SUPERSEDED) { tasks.upsert(task) }
                }
            }

            is Change.CreateItem -> {
                val project = liveProject(change.projectId)
                val item = ItemEntity(
                    id = newId("item"),
                    kind = change.kind.name,
                    status = ItemStatus.allowedFor(change.kind).first().name,
                    text = change.text.trim(),
                    severity = change.severity,
                    projectId = project.id,
                    source = ItemSource.AI,
                    createdAt = now,
                    updatedAt = now,
                )
                items.insert(item)
                log("ITEM", item.id, item.id, ItemEventType.CREATED, null, sourced(change).put("kind", item.kind).put("text", item.text))
                listOf(UndoStep("ITEM", item.id, item.id, ItemEventType.CREATED) {
                    items.getById(item.id)?.let { items.update(it.copy(deletedAt = now, updatedAt = now)) }
                })
            }

            is Change.SetItemStatus -> {
                val item = liveItem(change.itemId)
                if (change.status !in ItemStatus.allowedFor(item.itemKind)) skip("Not a status for this kind of item.")
                if (item.itemStatus == change.status) skip("The item already has that status.")
                val replacement = change.supersededById?.let { liveItem(it) }
                val updated = item.copy(status = change.status.name, updatedAt = now, closedAt = if (change.status.isEnd) now else null)
                items.update(updated)
                log("ITEM", item.id, item.id, ItemEventType.STATUS, JSONObject().put("status", item.status),
                    sourced(change).put("status", change.status.name).put("reason", change.reason))
                val steps = mutableListOf(UndoStep("ITEM", item.id, item.id, ItemEventType.STATUS) { items.update(item) })
                if (replacement != null) {
                    items.update(replacement.copy(supersedesId = item.id, updatedAt = now))
                    log("ITEM", replacement.id, replacement.id, ItemEventType.SUPERSEDED,
                        JSONObject().put("supersedesId", replacement.supersedesId ?: JSONObject.NULL),
                        sourced(change).put("supersedesId", item.id))
                    steps += UndoStep("ITEM", replacement.id, replacement.id, ItemEventType.SUPERSEDED) { items.update(replacement) }
                }
                steps
            }

            is Change.FileNote -> {
                val note = liveNote(change.noteId)
                val project = liveProject(change.projectId)
                if (note.notebookId == project.id) skip("The note is already in this project.")
                notes.moveToNotebook(note.id, project.id)
                log("NOTE", note.id, null, ItemEventType.PROJECT_CHANGED,
                    JSONObject().put("notebookId", note.notebookId ?: JSONObject.NULL),
                    sourced(change).put("notebookId", project.id))
                listOf(UndoStep("NOTE", note.id, null, ItemEventType.PROJECT_CHANGED) { notes.moveToNotebook(note.id, note.notebookId) })
            }

            is Change.AppendToNote -> {
                liveNote(change.noteId)
                val added = MarkdownImport.parse(change.markdown, change.noteId)
                if (added.isEmpty()) skip("There is nothing to add.")
                val before = notes.getDocument(change.noteId)?.blocks ?: skip("The note is no longer in the app.")
                notes.saveBlocks(change.noteId, before + added)
                log("NOTE", change.noteId, null, ItemEventType.TEXT_CHANGED,
                    JSONObject().put("blocks", before.size), sourced(change).put("added", added.size))
                listOf(UndoStep("NOTE", change.noteId, null, ItemEventType.TEXT_CHANGED) { notes.saveBlocks(change.noteId, before) })
            }
        }
    }

    // ------------------------------------------------------------------ helpers

    private suspend fun liveProject(id: String): NotebookEntity =
        notebooks.getById(id)?.takeIf { it.kind == PROJECT && it.deletedAt == null } ?: skip("The project is no longer in the app.")

    private suspend fun liveTask(id: String): TaskEntity =
        tasks.getById(id)?.takeIf { it.deletedAt == null } ?: skip("The task is no longer in the app.")

    private suspend fun liveItem(id: String): ItemEntity =
        items.getById(id)?.takeIf { it.deletedAt == null } ?: skip("The item is no longer in the app.")

    private suspend fun liveNote(id: String) =
        noteDao.getById(id)?.takeIf { it.deletedAt == null } ?: skip("The note is no longer in the app.")

    private suspend fun livePerson(id: String): PersonEntity =
        people.getById(id)?.takeIf { it.deletedAt == null } ?: skip("The person is no longer in the app.")

    /** The person with this name, or a new one. Returns the id. */
    private suspend fun findOrCreatePerson(name: String, now: Long): Pair<String, String?> {
        val trimmed = name.trim()
        people.findByName(trimmed)?.takeIf { it.deletedAt == null }?.let { return it.id to null }
        val created = PersonEntity(id = newId("person"), name = trimmed, relationship = null, notes = "", createdAt = now, updatedAt = now)
        people.upsert(created)
        return created.id to created.id
    }

    private suspend fun log(entityType: String, entityId: String, itemId: String?, type: ItemEventType, before: JSONObject?, after: JSONObject) {
        items.insertEvent(
            ItemEventEntity(
                id = newId("ev"),
                itemId = itemId,
                entityType = entityType,
                entityId = entityId,
                type = type.name,
                beforeJson = before?.toString(),
                afterJson = zuri(after).toString(),
                at = clock()
            )
        )
    }

    private fun sourced(change: Change): JSONObject = JSONObject()
        .put("changeId", change.id)
        .put("source", change.source.label)
        .apply { change.source.noteId?.let { put("noteId", it) } }

    private class FieldChange(val type: ItemEventType, val key: String, val before: Any?, val after: Any?)

    companion object {
        const val BY = "by"
        const val ZURI = "ZURI"
        private const val PROJECT = "PROJECT"

        fun zuri(json: JSONObject): JSONObject = json.put(BY, ZURI)
    }
}

private class SkipChange(val reason: String) : RuntimeException(reason)

private fun skip(reason: String): Nothing = throw SkipChange(reason)
