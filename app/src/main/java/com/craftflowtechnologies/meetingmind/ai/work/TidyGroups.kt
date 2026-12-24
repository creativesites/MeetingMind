package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change

/** How the review sheet groups changes. [label] is the small caps heading the Tidy sheet shows. */
enum class TidyGroup(val label: String) {
    CLOSE("CLOSE"),
    NEW_DATE("NEW DATE"),
    MERGE("MERGE"),
    CHASE("CHASE"),
    FILE("FILE"),
    UPDATE("UPDATE"),
    NEW_TASK("NEW TASK"),
    NEW_ITEM("NEW ITEM"),
    STATUS("STATUS"),
    NOTE("NOTE");

    companion object {
        fun of(change: Change): TidyGroup = when (change) {
            is Change.CloseTasks -> CLOSE
            is Change.MergeTasks -> MERGE
            is Change.DeleteTasks -> CLOSE
            is Change.UpdateItem, is Change.PickFact -> UPDATE
            is Change.UpdateTask -> if (change.id.startsWith("tidy-date-")) NEW_DATE else UPDATE
            is Change.CreateTask -> if (change.id.startsWith("tidy-chase-")) CHASE else NEW_TASK
            is Change.FileNote -> FILE
            is Change.CreateItem -> NEW_ITEM
            is Change.SetItemStatus -> STATUS
            is Change.CreateNote, is Change.AppendToNote -> NOTE
        }

        /** Groups in the order the sheet shows them; a group with no changes is left out by [group]. */
        fun group(changes: List<Change>): List<Pair<TidyGroup, List<Change>>> {
            val byGroup = changes.groupBy { of(it) }
            return entries.mapNotNull { g -> byGroup[g]?.let { g to it } }
        }
    }
}
