package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.ai.work.ZuriReader
import androidx.room.withTransaction
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.ItemEventEntity
import com.craftflowtechnologies.meetingmind.core.database.ItemEvidenceEntity
import com.craftflowtechnologies.meetingmind.core.database.ItemLinkEntity
import com.craftflowtechnologies.meetingmind.core.database.ZuriBatchEntity
import com.craftflowtechnologies.meetingmind.core.database.ZuriNewEntity
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.LinkType
import com.craftflowtechnologies.meetingmind.core.work.WorkPeople
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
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
class AppliedChange internal constructor(val change: Change, internal val steps: List<UndoStep>) {
    /** The id of the row this made, when it made one. */
    val madeId: String? get() = steps.firstOrNull { it.type == ItemEventType.CREATED && it.entityType in setOf("TASK", "ITEM", "NOTE") }?.entityId
}

/** A change that was selected but could not be applied, with the plain reason. */
data class SkippedChange(val change: Change, val reason: String)

/**
 * The result of [ChangeApplier.apply]: what was written, what was skipped, and [undoAll] to put
 * everything back. Undo works from the before-state captured at apply time.
 */
class AppliedChangeSet internal constructor(
    val changeSetId: String,
    /** What Undo takes, now or after the app was closed. Null when nothing was written. */
    val batchId: String?,
    val applied: List<AppliedChange>,
    val skipped: List<SkippedChange>,
    private val applier: ChangeApplier
) {
    var isUndone: Boolean = false
        private set

    /** Reverses every applied change, newest first, in one transaction. Returns the number of steps undone. */
    suspend fun undoAll(): Int {
        if (isUndone || batchId == null) return 0
        val count = applier.undoBatch(batchId)
        isUndone = true
        return count
    }
}

/**
 * Applies a chosen subset of a [ChangeSet] in one transaction, where possible.
 *
 * Each change checks its own preconditions first (rows still exist, project still a project). A
 * change that fails them is skipped and reported; it writes nothing. Any other error rolls the whole
 * batch back. Every write logs an `item_events` row whose afterJson carries `{"by":"ZURI"}` and the
 * source label, so the Timeline can show what the agent did. Task and note events use entityType
 * TASK and NOTE with a null itemId.
 *
 * The batch is stored with the steps that put it back ([UndoStep]), so [undoBatch] works for as long
 * as the batch is kept ([UNDO_DAYS]), whether or not the app was closed.
 */
class ChangeApplier(
    private val database: MeetMindDatabase,
    private val notes: NoteRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: (prefix: String) -> String = { prefix -> "${prefix}_${UUID.randomUUID()}" },
    /** Runs after a batch is written or put back: reminders are set again. */
    private val onApplied: suspend () -> Unit = {}
) {
    private val tasks = database.taskDao()
    private val items = database.itemDao()
    private val people = database.peopleDao()
    private val noteDao = database.noteDao()
    private val notebooks = database.notebookDao()

    private val rows = RowStore(database)
    private val zuri = database.zuriDao()

    /**
     * [unasked] is true when Zuri adds on her own: what she adds is marked New, and a decision waits
     * under "To confirm" until the person agrees. False when the person tapped or asked for it.
     */
    suspend fun apply(set: ChangeSet, selectedIds: Set<String>? = null, unasked: Boolean = false): AppliedChangeSet = withContext(Dispatchers.IO) {
        val applied = mutableListOf<AppliedChange>()
        val skipped = mutableListOf<SkippedChange>()
        val chosen = set.changes.filter { selectedIds == null || it.id in selectedIds }
        val batchId = newId("batch")
        val now = clock()
        database.withTransaction {
            for (change in chosen) {
                val steps = try {
                    applyOne(change, batchId, unasked)
                } catch (e: SkipChange) {
                    skipped += SkippedChange(change, e.reason)
                    continue
                }
                applied += AppliedChange(change, steps)
            }
            if (applied.isNotEmpty()) {
                val done = applied.map { it.change }
                zuri.upsertBatch(
                    ZuriBatchEntity(
                        id = batchId, title = set.title, state = APPLIED,
                        projectId = done.firstNotNullOfOrNull(::projectOf), noteId = done.firstNotNullOfOrNull { it.source.noteId },
                        changesJson = ChangeSetJson.toJson(set.copy(changes = done)),
                        undoJson = UndoJson.write(applied.flatMap { it.steps }),
                        createdAt = now, updatedAt = now
                    )
                )
                if (unasked) zuri.markNew(
                    applied.flatMap { a -> a.steps.filter { it.type == ItemEventType.CREATED && it.entityType in NEW_TYPES }.map { ZuriNewEntity(it.entityType, it.entityId, projectOf(a.change), now) } }
                )
                zuri.purgeBatches(now - UNDO_DAYS * 86_400_000L)
            }
        }
        if (applied.isNotEmpty()) onApplied()
        AppliedChangeSet(set.id, batchId.takeIf { applied.isNotEmpty() }, applied, skipped, this@ChangeApplier)
    }

    /** Puts a whole batch back, newest step first. Returns the number of steps undone; 0 when it was already put back or is no longer kept. */
    suspend fun undoBatch(batchId: String): Int = withContext(Dispatchers.IO) {
        val count = database.withTransaction {
            val batch = zuri.batch(batchId)?.takeIf { it.state == APPLIED } ?: return@withTransaction 0
            val steps = UndoJson.read(batch.undoJson)
            for (step in steps.asReversed()) {
                putBack(step)
                log(step.entityType, step.entityId, step.itemId, step.type, null, zuri(JSONObject().put("undo", true).put("batch", batchId)))
            }
            zuri.clearNew(steps.map { it.entityId })
            zuri.setBatchState(batchId, UNDONE, clock())
            steps.size
        }
        if (count > 0) onApplied()
        count
    }

    private suspend fun putBack(step: UndoStep) {
        val now = clock()
        when (val op = step.op) {
            is UndoOp.Row -> rows.restore(step.entityId, op, now)
            is UndoOp.Made -> rows.trash(op.table, step.entityId, now)
            UndoOp.TrashNote -> notes.moveToTrash(step.entityId)
            is UndoOp.MoveNote -> if (noteDao.getById(step.entityId)?.notebookId == op.to) notes.moveToNotebook(step.entityId, op.from)
            is UndoOp.DropBlocks -> notes.dropBlocks(step.entityId, op.blockIds)
            is UndoOp.Pick -> ProjectPictureRepository(database, clock).restoreSettled(step.entityId, op.key, op.before)
        }
    }

    // ------------------------------------------------------------------ per change

    /** Runs [write] on one row and returns the step that puts back exactly what it changed. */
    private suspend fun edited(table: String, entityType: String, id: String, itemId: String?, type: ItemEventType, write: suspend () -> Unit): UndoStep? {
        val before = rows.read(table, id) ?: skip("It is no longer in the app.")
        write()
        val after = rows.read(table, id) ?: return null
        return rows.changed(table, before, after)?.let { UndoStep(entityType, id, itemId, type, it) }
    }

    private suspend fun applyOne(change: Change, batchId: String, unasked: Boolean): List<UndoStep> {
        val now = clock()
        fun sourced(change: Change) = sourced(change, batchId)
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
                // Written from a note that was already read: what it says is in the project.
                if (change.source.noteId != null) ZuriReader.markRead(database, note.id)
                listOf(UndoStep("NOTE", note.id, null, ItemEventType.CREATED, UndoOp.TrashNote))
            }

            is Change.CreateTask -> {
                val project = change.projectId?.let { liveProject(it) }
                val owner = ownerOf(change.ownerPersonId, change.ownerName, now)
                val task = TaskEntity(
                    id = newId("task"),
                    title = change.title.trim(),
                    notes = "",
                    kind = TaskKind.TASK.name,
                    dueAt = change.dueAt,
                    remindAt = null,
                    repeat = "NONE",
                    doneAt = null,
                    personId = owner.personId,
                    noteId = change.source.noteId?.let { liveNoteOrNull(it)?.id },
                    blockId = null,
                    meetingId = change.source.meetingId?.let { database.meetingDao().getMeetingById(it)?.id },
                    startMs = change.source.startMs,
                    scripture = null,
                    createdAt = now,
                    updatedAt = now,
                    waitingOn = owner.waiting,
                    listId = project?.id,
                    space = project?.space ?: "WORK",
                )
                tasks.upsert(task)
                log("TASK", task.id, null, ItemEventType.CREATED, null, sourced(change).put("title", task.title))
                buildList {
                    add(UndoStep("TASK", task.id, null, ItemEventType.CREATED, UndoOp.Made("tasks")))
                    owner.created?.let { add(UndoStep("PERSON", it, null, ItemEventType.CREATED, UndoOp.Made("people"))) }
                    if (owner.waiting) add(promiseFor(task, change))
                }
            }

            is Change.UpdateTask -> {
                val before = liveTask(change.taskId)
                val project = change.projectId?.let { liveProject(it) }
                val ownerId = change.ownerPersonId?.let { livePerson(it).id }
                val waiting = when {
                    change.mine -> false
                    ownerId != null -> ownerId !in selfIds()
                    else -> before.waitingOn
                }
                val after = before.copy(
                    dueAt = if (change.clearDue) null else change.dueAt ?: before.dueAt,
                    // A new day keeps the time only when it was given with one.
                    hasTime = if (change.clearDue) false else change.dueAt?.let { hasTimeOfDay(it) } ?: before.hasTime,
                    personId = if (change.mine) null else ownerId ?: before.personId,
                    ownerSpeakerId = if (change.mine || ownerId != null) null else before.ownerSpeakerId,
                    waitingOn = waiting,
                    title = change.title?.trim()?.takeIf { it.isNotEmpty() } ?: before.title,
                    listId = project?.id ?: before.listId,
                    space = project?.space ?: before.space,
                    remindAt = if (change.clearReminder) null else change.remindAt ?: before.remindAt,
                    priority = change.priority?.coerceIn(1, 4) ?: before.priority,
                    repeatRule = change.repeatRule?.let { it.ifBlank { null } } ?: before.repeatRule.takeIf { change.repeatRule == null },
                    repeat = if (change.repeatRule?.isBlank() == true) "NONE" else before.repeat,
                    notes = change.notes?.trim() ?: before.notes,
                    startedAt = when (change.doing) { true -> before.startedAt ?: now; false -> null; null -> before.startedAt },
                    updatedAt = now
                )
                val fields = listOf(
                    FieldChange(ItemEventType.DUE_CHANGED, "dueAt", before.dueAt, after.dueAt),
                    FieldChange(ItemEventType.OWNER_CHANGED, "personId", before.personId.takeIf { before.waitingOn }, after.personId.takeIf { after.waitingOn }),
                    FieldChange(ItemEventType.TEXT_CHANGED, "title", before.title, after.title),
                    FieldChange(ItemEventType.PROJECT_CHANGED, "listId", before.listId, after.listId),
                    FieldChange(ItemEventType.LINKED, "remindAt", before.remindAt, after.remindAt),
                    FieldChange(ItemEventType.LINKED, "priority", before.priority, after.priority),
                    FieldChange(ItemEventType.LINKED, "repeatRule", before.repeatRule, after.repeatRule),
                    FieldChange(ItemEventType.LINKED, "notes", before.notes, after.notes),
                    FieldChange(ItemEventType.STATUS, "startedAt", before.startedAt, after.startedAt),
                ).filter { it.before != it.after }
                if (fields.isEmpty()) skip("Nothing would change.")
                val steps = mutableListOf<UndoStep>()
                edited("tasks", "TASK", before.id, null, fields.first().type) { tasks.upsert(after) }?.let { steps += it }
                for (f in fields) {
                    log("TASK", before.id, null, f.type,
                        JSONObject().put(f.key, f.before ?: JSONObject.NULL),
                        sourced(change).put(f.key, f.after ?: JSONObject.NULL))
                }
                // The promise behind the task says the same thing the task does.
                val promises = items.commitmentsForTask(before.id)
                for (promise in promises) {
                    edited("items", "ITEM", promise.id, promise.id, ItemEventType.OWNER_CHANGED) {
                        items.update(promise.copy(
                            text = after.title, dueAt = after.dueAt, projectId = after.listId ?: promise.projectId,
                            ownerPersonId = after.personId.takeIf { waiting },
                            direction = (if (waiting) Direction.THEIRS else Direction.MINE).name, updatedAt = now
                        ))
                    }?.let { steps += it }
                }
                if (waiting && promises.isEmpty()) steps += promiseFor(after, change)
                steps
            }

            is Change.CloseTasks -> {
                val open = change.taskIds.map { liveTask(it) }
                if (open.any { it.doneAt != null }) skip("A task is already done.")
                val steps = mutableListOf<UndoStep>()
                for (task in open) {
                    edited("tasks", "TASK", task.id, null, ItemEventType.STATUS) { tasks.setDone(task.id, now, now) }?.let { steps += it }
                    log("TASK", task.id, null, ItemEventType.STATUS, JSONObject().put("doneAt", JSONObject.NULL),
                        sourced(change).put("doneAt", now).put("reason", change.reason))
                    // A commitment that was waiting on this task completes with it, as ticking it would.
                    for (item in items.commitmentsForTask(task.id).filter { it.itemStatus == ItemStatus.OPEN }) {
                        edited("items", "ITEM", item.id, item.id, ItemEventType.STATUS) {
                            items.update(item.copy(status = ItemStatus.COMPLETED.name, closedAt = now, updatedAt = now))
                        }?.let { steps += it }
                        log("ITEM", item.id, item.id, ItemEventType.STATUS, JSONObject().put("status", item.status),
                            sourced(change).put("status", ItemStatus.COMPLETED.name))
                    }
                }
                steps
            }

            is Change.MergeTasks -> {
                val keep = liveTask(change.keepId)
                val merged = change.mergeIds.map { liveTask(it) }
                if (merged.any { it.id == keep.id }) skip("A task can't be merged into itself.")
                merged.flatMap { task ->
                    val steps = trashTask(task, now, ItemEventType.SUPERSEDED)
                    log("TASK", task.id, null, ItemEventType.SUPERSEDED, JSONObject().put("deletedAt", JSONObject.NULL),
                        sourced(change).put("mergedInto", keep.id))
                    steps
                }
            }

            is Change.DeleteTasks -> change.taskIds.map { liveTask(it) }.flatMap { task ->
                val steps = trashTask(task, now, ItemEventType.STATUS)
                log("TASK", task.id, null, ItemEventType.STATUS, JSONObject().put("deleted", false), sourced(change).put("deleted", true))
                steps
            }

            is Change.CreateItem -> {
                val project = liveProject(change.projectId)
                val owner = ownerOf(null, change.ownerName, now)
                val start = ItemStatus.allowedFor(change.kind).first()
                val item = ItemEntity(
                    id = newId("item"),
                    kind = change.kind.name,
                    // Nobody has agreed to a decision Zuri found by herself.
                    status = (if (unasked && change.kind == ItemKind.DECISION) ItemStatus.PROPOSED else start).name,
                    text = change.text.trim(),
                    severity = change.severity,
                    ownerPersonId = owner.personId.takeIf { owner.waiting },
                    projectId = project.id,
                    meetingId = change.source.meetingId?.let { database.meetingDao().getMeetingById(it)?.id },
                    noteId = change.source.noteId?.let { liveNoteOrNull(it)?.id },
                    reason = change.reason,
                    direction = if (change.kind == ItemKind.COMMITMENT) (if (owner.waiting) Direction.THEIRS else Direction.MINE).name else null,
                    // It is in every list from the start; the New mark says it has not been looked at.
                    reviewed = true,
                    source = ItemSource.AI,
                    createdAt = now,
                    updatedAt = now,
                )
                items.insert(item)
                evidence(item, change.source)
                log("ITEM", item.id, item.id, ItemEventType.CREATED, null, sourced(change).put("kind", item.kind).put("text", item.text))
                listOfNotNull(
                    UndoStep("ITEM", item.id, item.id, ItemEventType.CREATED, UndoOp.Made("items")),
                    owner.created?.let { UndoStep("PERSON", it, null, ItemEventType.CREATED, UndoOp.Made("people")) }
                )
            }

            is Change.UpdateItem -> {
                val item = liveItem(change.itemId)
                val owner = ownerOf(null, change.ownerName, now)
                val updated = item.copy(
                    text = change.text?.trim()?.takeIf { it.isNotEmpty() } ?: item.text,
                    severity = change.severity ?: item.severity,
                    reason = change.reason?.trim()?.takeIf { it.isNotEmpty() } ?: item.reason,
                    dueAt = change.dueAt ?: item.dueAt,
                    ownerPersonId = if (change.ownerName == null) item.ownerPersonId else owner.personId.takeIf { owner.waiting },
                    direction = if (change.ownerName != null && item.direction != null) (if (owner.waiting) Direction.THEIRS else Direction.MINE).name else item.direction,
                    updatedAt = now
                )
                if (updated.copy(updatedAt = item.updatedAt) == item) skip("Nothing would change.")
                val type = if (updated.ownerPersonId != item.ownerPersonId) ItemEventType.OWNER_CHANGED else ItemEventType.TEXT_CHANGED
                val step = edited("items", "ITEM", item.id, item.id, type) { items.update(updated) }
                log("ITEM", item.id, item.id, type, JSONObject().put("text", item.text).put("personId", item.ownerPersonId ?: JSONObject.NULL),
                    sourced(change).put("text", updated.text).put("personId", updated.ownerPersonId ?: JSONObject.NULL))
                listOfNotNull(step, owner.created?.let { UndoStep("PERSON", it, null, ItemEventType.CREATED, UndoOp.Made("people")) })
            }

            is Change.SetItemStatus -> {
                val item = liveItem(change.itemId)
                if (change.status !in ItemStatus.allowedFor(item.itemKind)) skip("Not a status for this kind of item.")
                if (item.itemStatus == change.status) skip("The item already has that status.")
                val replacement = change.supersededById?.let { liveItem(it) }
                val answered = change.status == ItemStatus.ANSWERED
                val updated = item.copy(
                    status = change.status.name, updatedAt = now, closedAt = if (change.status.isEnd) now else null,
                    answerText = if (answered) change.reason.trim().ifEmpty { null } ?: item.answerText else item.answerText,
                    answeredAt = if (answered) now else item.answeredAt
                )
                val steps = mutableListOf<UndoStep>()
                edited("items", "ITEM", item.id, item.id, ItemEventType.STATUS) { items.update(updated) }?.let { steps += it }
                log("ITEM", item.id, item.id, if (answered) ItemEventType.ANSWERED else ItemEventType.STATUS, JSONObject().put("status", item.status),
                    sourced(change).put("status", change.status.name).put("reason", change.reason))
                if (replacement != null) {
                    edited("items", "ITEM", replacement.id, replacement.id, ItemEventType.SUPERSEDED) {
                        items.update(replacement.copy(supersedesId = item.id, updatedAt = now))
                    }?.let { steps += it }
                    log("ITEM", replacement.id, replacement.id, ItemEventType.SUPERSEDED,
                        JSONObject().put("supersedesId", replacement.supersedesId ?: JSONObject.NULL),
                        sourced(change).put("supersedesId", item.id))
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
                listOf(UndoStep("NOTE", note.id, null, ItemEventType.PROJECT_CHANGED, UndoOp.MoveNote(note.notebookId, project.id)))
            }

            is Change.AppendToNote -> {
                liveNote(change.noteId)
                val added = MarkdownImport.parse(change.markdown, change.noteId)
                if (added.isEmpty()) skip("There is nothing to add.")
                val before = notes.getDocument(change.noteId)?.blocks ?: skip("The note is no longer in the app.")
                val wasRead = noteDao.getById(change.noteId)?.let { n -> zuri.readOf(n.id)?.hash == ZuriReader.hashOf(n) } == true
                notes.saveBlocks(change.noteId, before + added)
                if (wasRead && change.source.noteId != null) ZuriReader.markRead(database, change.noteId)
                log("NOTE", change.noteId, null, ItemEventType.TEXT_CHANGED,
                    JSONObject().put("blocks", before.size), sourced(change).put("added", added.size))
                listOf(UndoStep("NOTE", change.noteId, null, ItemEventType.TEXT_CHANGED, UndoOp.DropBlocks(added.map { it.id })))
            }

            is Change.PickFact -> {
                val project = liveProject(change.projectId)
                val picture = ProjectPictureRepository(database, clock)
                val fact = picture.fact(project.id, change.fact) ?: skip("The project has no fact called ${change.fact}.")
                val was = fact.current.value
                val before = picture.settledOf(project.id, fact.key)
                // A value no note gives is the person's own word on it.
                if (!picture.pickValue(project.id, fact, change.value)) picture.setFact(project.id, fact.label, change.value)
                log("FACT", project.id, null, ItemEventType.TEXT_CHANGED, JSONObject().put("value", was),
                    sourced(change).put("fact", fact.label).put("value", change.value))
                listOf(UndoStep("FACT", project.id, null, ItemEventType.TEXT_CHANGED, UndoOp.Pick(fact.key, before)))
            }
        }
    }

    /** Moves a task to the Trash, and the promise behind it with it. */
    private suspend fun trashTask(task: TaskEntity, now: Long, type: ItemEventType): List<UndoStep> = buildList {
        edited("tasks", "TASK", task.id, null, type) { tasks.setDeleted(task.id, now) }?.let { add(it) }
        for (promise in items.commitmentsForTask(task.id)) {
            edited("items", "ITEM", promise.id, promise.id, type) { items.update(promise.copy(deletedAt = now, updatedAt = now)) }?.let { add(it) }
        }
    }

    /** Something someone owes is a promise too, so it shows under Waiting on and on their page. */
    private suspend fun promiseFor(task: TaskEntity, change: Change): UndoStep {
        val now = clock()
        val item = ItemEntity(
            id = newId("item"), kind = ItemKind.COMMITMENT.name, status = ItemStatus.OPEN.name, text = task.title,
            ownerPersonId = task.personId, projectId = task.listId, meetingId = task.meetingId, noteId = task.noteId,
            dueAt = task.dueAt, taskId = task.id, direction = Direction.THEIRS.name, reviewed = true, source = ItemSource.AI,
            createdAt = now, updatedAt = now
        )
        items.insert(item)
        evidence(item, change.source)
        task.personId?.let { items.insertLink(ItemLinkEntity(item.id, LinkType.PERSON, it, "OWNER")) }
        return UndoStep("PROMISE", item.id, item.id, ItemEventType.LINKED, UndoOp.Made("items"))
    }

    private suspend fun evidence(item: ItemEntity, source: ChangeSource) {
        if (source.label.isBlank() && item.noteId == null && item.meetingId == null) return
        items.insertEvidence(ItemEvidenceEntity(newId("evi"), item.id, item.meetingId, item.noteId, startMs = source.startMs, quote = source.label))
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

    private suspend fun liveNoteOrNull(id: String) = noteDao.getById(id)?.takeIf { it.deletedAt == null }

    private suspend fun selfIds(): Set<String> = people.getAll().filter { it.isSelf }.map { it.id }.toSet()

    /** [waiting] is true when someone other than the app's user has it. [created] is a person made for it. */
    private class Owner(val personId: String?, val waiting: Boolean, val created: String? = null)

    private suspend fun ownerOf(personId: String?, name: String?, now: Long): Owner {
        if (personId != null) return livePerson(personId).id.let { Owner(it, it !in selfIds()) }
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.lowercase() in ME) return Owner(null, false)
        val everyone = people.getAll()
        everyone.firstOrNull { it.isSelf && it.name.isNotBlank() && (same(it.name, trimmed) || same(it.name.substringBefore(' '), trimmed)) }?.let { return Owner(null, false) }
        val known = WorkPeople(database).resolve(trimmed, create = false)?.id
            // "Sam" is Sam Rivera when there is only one Sam.
            ?: everyone.filter { !it.isSelf && it.kind == "PERSON" && ' ' !in trimmed && same(it.name.substringBefore(' '), trimmed) }.singleOrNull()?.id
        if (known != null) return Owner(known, known !in selfIds())
        val created = PersonEntity(id = newId("person"), name = trimmed, relationship = null, notes = "", createdAt = now, updatedAt = now, space = "WORK")
        people.upsert(created)
        return Owner(created.id, true, created.id)
    }

    private fun same(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    private fun hasTimeOfDay(at: Long): Boolean =
        java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalTime() != java.time.LocalTime.MIDNIGHT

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

    private fun sourced(change: Change, batchId: String): JSONObject = JSONObject()
        .put("changeId", change.id)
        .put("batch", batchId)
        .put("source", change.source.label)
        .apply { change.source.noteId?.let { put("noteId", it) } }

    private class FieldChange(val type: ItemEventType, val key: String, val before: Any?, val after: Any?)

    companion object {
        const val BY = "by"
        const val ZURI = "ZURI"
        const val APPLIED = "APPLIED"
        const val UNDONE = "UNDONE"
        /** How long a batch can still be put back. */
        const val UNDO_DAYS = 90L
        private const val PROJECT = "PROJECT"
        private val NEW_TYPES = setOf("TASK", "ITEM", "NOTE")
        private val ME = setOf("me", "i", "myself", "you", "us", "we")

        /** The project a change lands in, when it names one. */
        fun projectOf(change: Change): String? = when (change) {
            is Change.CreateNote -> change.projectId
            is Change.CreateTask -> change.projectId
            is Change.CreateItem -> change.projectId
            is Change.UpdateTask -> change.projectId
            is Change.FileNote -> change.projectId
            is Change.PickFact -> change.projectId
            else -> null
        }

        fun zuri(json: JSONObject): JSONObject = json.put(BY, ZURI)
    }
}

private class SkipChange(val reason: String) : RuntimeException(reason)

private fun skip(reason: String): Nothing = throw SkipChange(reason)

/** The app's own [ChangeApplier]: reminders are set again after every batch it writes or puts back. */
object WorkAppliers {
    fun of(context: android.content.Context): ChangeApplier {
        val app = context.applicationContext
        val db = MeetMindDatabase.getInstance(app)
        return ChangeApplier(db, NoteRepository(app, db), onApplied = { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.sync(app) })
    }
}
