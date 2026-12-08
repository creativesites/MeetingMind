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

    /** Null fields are left as they are. */
    data class UpdateTask(
        override val id: String,
        override val label: String,
        override val source: ChangeSource,
        val taskId: String,
        val dueAt: Long? = null,
        val ownerPersonId: String? = null,
        val title: String? = null,
        val projectId: String? = null
    ) : Change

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
        val severity: String? = null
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

/** A batch of proposed changes, shown together and applied or undone together. */
data class ChangeSet(
    val id: String,
    val title: String,
    val changes: List<Change>,
    val createdAt: Long
)
