package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus

/** A change the rules removed, with the plain reason the review sheet can show. */
data class DroppedChange(val change: Change, val reason: String)

/** [kept] is what the person may see and apply; [dropped] is what never reaches them. */
data class ValidatedChangeSet(val kept: ChangeSet, val dropped: List<DroppedChange>)

/**
 * The rules a proposed change set must pass before the person sees it (like StudyStudioRules).
 *
 * A change is dropped whole, never trimmed, when any id in it doesn't name a live row, when its
 * project doesn't exist (or isn't a project), when it would close a task that is already done, when
 * it repeats an earlier change (same id, or the same action), or when it would change nothing.
 */
class ChangeSetValidator(private val database: MeetMindDatabase) {

    suspend fun validate(set: ChangeSet): ValidatedChangeSet {
        val kept = mutableListOf<Change>()
        val dropped = mutableListOf<DroppedChange>()
        val seenIds = mutableSetOf<String>()
        val seenActions = mutableSetOf<String>()
        for (change in set.changes) {
            val reason = when {
                change.label.isBlank() -> "It has no label, so the person could not see what it does."
                !seenIds.add(change.id) -> "Repeats an earlier change."
                !seenActions.add(actionKey(change)) -> "Repeats an earlier change."
                else -> rejectionFor(change)
            }
            if (reason == null) kept += change else dropped += DroppedChange(change, reason)
        }
        return ValidatedChangeSet(set.copy(changes = kept), dropped)
    }

    private suspend fun rejectionFor(change: Change): String? = when (change) {
        is Change.CreateNote -> when {
            change.title.isBlank() && change.markdown.isBlank() -> "The note would be empty."
            else -> projectProblem(change.projectId)
        }
        is Change.CreateTask -> when {
            change.title.isBlank() -> "The task has no title."
            change.ownerPersonId != null && !personLive(change.ownerPersonId) -> missing("person", change.ownerPersonId)
            else -> projectProblem(change.projectId)
        }
        is Change.UpdateTask -> when {
            !taskLive(change.taskId) -> missing("task", change.taskId)
            change.isEmpty -> "Nothing would change."
            change.title != null && change.title.isBlank() -> "The new title is empty."
            change.ownerPersonId != null && !personLive(change.ownerPersonId) -> missing("person", change.ownerPersonId)
            else -> projectProblem(change.projectId)
        }
        is Change.CloseTasks -> {
            val rows = change.taskIds.associateWith { database.taskDao().getById(it)?.takeIf { t -> t.deletedAt == null } }
            val gone = rows.filterValues { it == null }.keys
            val done = rows.filterValues { it != null && it.doneAt != null }.keys
            when {
                change.taskIds.isEmpty() -> "No tasks to close."
                gone.isNotEmpty() -> missing("task", gone.joinToString())
                done.isNotEmpty() -> "Already done: ${done.joinToString()}."
                else -> null
            }
        }
        is Change.MergeTasks -> when {
            change.mergeIds.isEmpty() -> "No tasks to merge."
            change.keepId in change.mergeIds -> "A task can't be merged into itself."
            !taskLive(change.keepId) -> missing("task", change.keepId)
            else -> change.mergeIds.filterNot { taskLive(it) }.takeIf { it.isNotEmpty() }?.let { missing("task", it.joinToString()) }
        }
        is Change.CreateItem -> when {
            change.text.isBlank() -> "The item has no text."
            projectOf(change.projectId) == null -> missing("project", change.projectId)
            else -> null
        }
        is Change.UpdateItem -> when {
            database.itemDao().getById(change.itemId)?.takeIf { it.deletedAt == null } == null -> missing("item", change.itemId)
            change.text == null && change.severity == null && change.ownerName == null && change.reason == null && change.dueAt == null -> "Nothing would change."
            else -> null
        }
        is Change.DeleteTasks -> change.taskIds.filterNot { taskLive(it) }.takeIf { it.isNotEmpty() }?.let { missing("task", it.joinToString()) }
            ?: if (change.taskIds.isEmpty()) "No tasks to delete." else null
        is Change.PickFact -> when {
            change.fact.isBlank() || change.value.isBlank() -> "No value was chosen."
            projectOf(change.projectId) == null -> missing("project", change.projectId)
            else -> null
        }
        is Change.SetItemStatus -> {
            val item = database.itemDao().getById(change.itemId)?.takeIf { it.deletedAt == null }
            val replacement = change.supersededById?.let { id -> database.itemDao().getById(id)?.takeIf { it.deletedAt == null } }
            when {
                item == null -> missing("item", change.itemId)
                change.supersededById != null && replacement == null -> missing("item", change.supersededById)
                change.status !in ItemStatus.allowedFor(item.itemKind) -> "${change.status.name} is not a status for this kind of item."
                item.itemStatus == change.status -> "The item already has that status."
                else -> null
            }
        }
        is Change.FileNote -> {
            val note = database.noteDao().getById(change.noteId)?.takeIf { it.deletedAt == null }
            when {
                note == null -> missing("note", change.noteId)
                note.notebookId == change.projectId -> "The note is already in this project."
                else -> projectProblem(change.projectId)
            }
        }
        is Change.AppendToNote -> {
            val note = database.noteDao().getById(change.noteId)?.takeIf { it.deletedAt == null }
            when {
                note == null -> missing("note", change.noteId)
                change.markdown.isBlank() -> "There is nothing to add."
                else -> null
            }
        }
    }

    /** Null when [projectId] is null (no project) or names a live project; otherwise why not. */
    private suspend fun projectProblem(projectId: String?): String? =
        if (projectId == null || projectOf(projectId) != null) null else missing("project", projectId)

    private suspend fun projectOf(projectId: String): NotebookEntity? =
        database.notebookDao().getById(projectId)?.takeIf { it.kind == PROJECT && it.deletedAt == null }

    private suspend fun taskLive(id: String): Boolean = database.taskDao().getById(id)?.let { it.deletedAt == null } ?: false

    private suspend fun personLive(id: String): Boolean = database.peopleDao().getById(id)?.let { it.deletedAt == null } ?: false

    private fun missing(what: String, ids: String) = "The $what is not in the app: $ids."

    /** The same action on the same rows, ignoring id, label and source. */
    private fun actionKey(change: Change): String = when (change) {
        is Change.CloseTasks -> "close:${change.taskIds.sorted()}"
        is Change.MergeTasks -> "merge:${change.keepId}:${change.mergeIds.sorted()}"
        is Change.UpdateTask -> "update:${change.copy(id = "", label = "", source = ChangeSource(""))}"
        is Change.UpdateItem -> "edititem:${change.copy(id = "", label = "", source = ChangeSource(""))}"
        is Change.DeleteTasks -> "delete:${change.taskIds.sorted()}"
        is Change.PickFact -> "pick:${change.projectId}:${change.fact}:${change.value}"
        is Change.SetItemStatus -> "item:${change.itemId}:${change.status}"
        is Change.FileNote -> "file:${change.noteId}:${change.projectId}"
        is Change.AppendToNote -> "append:${change.noteId}:${change.markdown}"
        is Change.CreateNote -> "note:${change.title}:${change.markdown}:${change.projectId}"
        is Change.CreateTask -> "task:${change.title}:${change.dueAt}:${change.ownerPersonId}:${change.ownerName}:${change.projectId}"
        is Change.CreateItem -> "newitem:${change.kind}:${change.text}:${change.projectId}"
    }

    private companion object {
        const val PROJECT = "PROJECT"
    }
}
