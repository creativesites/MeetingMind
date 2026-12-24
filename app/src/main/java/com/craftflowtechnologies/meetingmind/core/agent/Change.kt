package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus

/**
 * Where a change came from, so a review sheet can show it and the person can hear the moment.
 * Every field but [label] is optional: a change made from typed chat has only a label.
 */
data class ChangeSource(
    val label: String,
    val noteId: String? = null,
    val meetingId: String? = null,
    val startMs: Long? = null,
    val itemId: String? = null
)

/**
 * One proposed or applied edit to the person's work. Every change has an [id] (unique inside its
 * [ChangeSet]), a plain-English [label] for the review sheet, and the [source] it came from.
 *
 * Ids in a change always refer to existing rows at the time the change is proposed; they are
 * re-checked when the change is applied (see [ChangeApplier]).
 */
sealed interface Change {
    val id: String
    val label: String
    val source: ChangeSource

    data class CreateNote(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val title: String,
        val markdown: String,
        val projectId: String? = null
    ) : Change

    /** [ownerPersonId] wins over [ownerName]; a name with no matching person creates one. */
    data class CreateTask(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val title: String,
        val dueAt: Long? = null,
        val ownerPersonId: String? = null,
        val ownerName: String? = null,
        val projectId: String? = null
    ) : Change

    /**
     * Null fields are left as they are. [mine] gives the task to the app's own user, [clearDue] and
     * [clearReminder] take a date away, and [doing] says whether it has been started.
     */
    data class UpdateTask(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val taskId: String,
        val dueAt: Long? = null,
        val ownerPersonId: String? = null,
        val title: String? = null,
        val projectId: String? = null,
        val mine: Boolean = false,
        val clearDue: Boolean = false,
        val remindAt: Long? = null,
        val clearReminder: Boolean = false,
        /** 1 (urgent) to 4 (none). */
        val priority: Int? = null,
        /** An RRULE, or an empty string for "does not repeat". */
        val repeatRule: String? = null,
        val notes: String? = null,
        val doing: Boolean? = null
    ) : Change {
        /** True when no field asks for anything. */
        val isEmpty: Boolean get() = dueAt == null && ownerPersonId == null && title == null && projectId == null && !mine &&
            !clearDue && remindAt == null && !clearReminder && priority == null && repeatRule == null && notes == null && doing == null
    }

    data class CloseTasks(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val taskIds: List<String>,
        val reason: String
    ) : Change

    /** The [mergeIds] are removed (soft-deleted); [keepId] stays as it is. */
    data class MergeTasks(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val keepId: String,
        val mergeIds: List<String>
    ) : Change

    data class CreateItem(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val kind: ItemKind,
        val text: String,
        val projectId: String,
        val severity: String? = null,
        /** Who holds it: who should answer a question, who watches a risk. */
        val ownerName: String? = null,
        /** Why, in the person's words: the reason behind a decision. */
        val reason: String? = null
    ) : Change

    /** New words, a new owner or a new reason for something already recorded. Null fields are left as they are. */
    data class UpdateItem(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val itemId: String,
        val text: String? = null,
        val severity: String? = null,
        val ownerName: String? = null,
        val reason: String? = null,
        val dueAt: Long? = null
    ) : Change

    /** Moved to the Trash, where the person can still get them back. */
    data class DeleteTasks(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val taskIds: List<String>
    ) : Change

    /** The value of one fact the person says is right, as the project's page shows it. */
    data class PickFact(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val projectId: String,
        val fact: String,
        val value: String
    ) : Change

    /** When [supersededById] is set, that item is also linked back as the one that replaced this. */
    data class SetItemStatus(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val itemId: String,
        val status: ItemStatus,
        val reason: String,
        val supersededById: String? = null
    ) : Change

    data class FileNote(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val noteId: String,
        val projectId: String
    ) : Change

    data class AppendToNote(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val noteId: String,
        val markdown: String
    ) : Change
}

/** The same change, with another [source]. */
fun Change.withSource(source: ChangeSource): Change = when (this) {
    is Change.CreateNote -> copy(source = source)
    is Change.CreateTask -> copy(source = source)
    is Change.UpdateTask -> copy(source = source)
    is Change.CloseTasks -> copy(source = source)
    is Change.MergeTasks -> copy(source = source)
    is Change.CreateItem -> copy(source = source)
    is Change.UpdateItem -> copy(source = source)
    is Change.DeleteTasks -> copy(source = source)
    is Change.PickFact -> copy(source = source)
    is Change.SetItemStatus -> copy(source = source)
    is Change.FileNote -> copy(source = source)
    is Change.AppendToNote -> copy(source = source)
}

/** A batch of proposed changes, shown together and applied or undone together. */
data class ChangeSet(
    val id: String,
    val title: String,
    val changes: List<Change>,
    val createdAt: Long
)

/** The same change under another id. A model numbers its changes from the start in every reply. */
fun Change.withId(id: String): Change = when (this) {
    is Change.CreateNote -> copy(id = id)
    is Change.CreateTask -> copy(id = id)
    is Change.UpdateTask -> copy(id = id)
    is Change.CloseTasks -> copy(id = id)
    is Change.MergeTasks -> copy(id = id)
    is Change.DeleteTasks -> copy(id = id)
    is Change.CreateItem -> copy(id = id)
    is Change.UpdateItem -> copy(id = id)
    is Change.SetItemStatus -> copy(id = id)
    is Change.FileNote -> copy(id = id)
    is Change.AppendToNote -> copy(id = id)
    is Change.PickFact -> copy(id = id)
}
