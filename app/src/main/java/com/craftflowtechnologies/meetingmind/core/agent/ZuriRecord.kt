package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.database.ItemEventEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemEventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * One thing Zuri did, as the record shows it. [what] is a plain sentence, [source] the line or
 * request it came from. [undone] is true once it was put back. [changeId] ties it to the batch it
 * was part of. [batchId] is what Undo takes, and [canUndo] says whether it can still be put back.
 */
data class ZuriDeed(
    val id: String,
    val at: Long,
    val what: String,
    val source: String?,
    val entityType: String,
    val entityId: String,
    val projectId: String?,
    val changeId: String?,
    val undone: Boolean,
    val batchId: String? = null,
    val canUndo: Boolean = false
)

/**
 * "What Zuri did": every write Zuri made, read back from `item_events` (the rows [ChangeApplier]
 * logs with `by: ZURI`). Nothing is stored twice; this only reads. The person's own changes are
 * never in it.
 */
object ZuriRecord {

    /** What Zuri did since [since], newest first. With [projectId], only what landed in that project. */
    suspend fun since(database: MeetMindDatabase, since: Long, projectId: String? = null, limit: Int = 80): List<ZuriDeed> = withContext(Dispatchers.IO) {
        val events = database.itemDao().eventsSince(since).filter { byZuri(it) }.sortedBy { it.at }
        // An undo is logged against the same row after the write it reverses.
        val undoneAt = events.filter { isUndo(it) }.groupBy { it.entityType to it.entityId }.mapValues { (_, list) -> list.maxOf { it.at } }
        val undoneBatches = events.filter { isUndo(it) }.mapNotNull { json(it.afterJson).optString("batch").takeIf { b -> b.isNotBlank() } }.toSet()
        val deeds = mutableListOf<ZuriDeed>()
        for (e in events) {
            if (isUndo(e)) continue
            val after = json(e.afterJson)
            val row = describe(database, e, after) ?: continue
            if (projectId != null && row.projectId != projectId) continue
            val batchId = after.optString("batch").takeIf { it.isNotBlank() }
            // A batch put back is known by its id; older rows, written before batches were kept, by the row alone.
            val undone = if (batchId != null) batchId in undoneBatches else undoneAt[e.entityType to e.entityId]?.let { it >= e.at } == true
            deeds += ZuriDeed(e.id, e.at, row.what, after.optString("source").takeIf { it.isNotBlank() }, e.entityType, e.entityId, row.projectId, after.optString("changeId").takeIf { it.isNotBlank() }, undone, batchId)
        }
        val shown = deeds.sortedByDescending { it.at }.take(limit)
        val standing = database.zuriDao().undoable(shown.mapNotNull { it.batchId }.distinct()).toSet()
        shown.map { if (!it.undone && it.batchId in standing) it.copy(canUndo = true) else it }
    }

    /** "Zuri did 4 things since you were last here", or null when she did nothing that still stands. */
    fun headline(deeds: List<ZuriDeed>): String? {
        val standing = deeds.count { !it.undone }
        return when (standing) {
            0 -> null
            1 -> "Zuri did 1 thing since you were last here"
            else -> "Zuri did $standing things since you were last here"
        }
    }

    private class Row(val what: String, val projectId: String?)

    private suspend fun describe(database: MeetMindDatabase, e: ItemEventEntity, after: JSONObject): Row? {
        val type = ItemEventType.entries.firstOrNull { it.name == e.type } ?: return null
        return when (e.entityType) {
            "TASK" -> {
                val task = database.taskDao().getById(e.entityId) ?: return null
                val title = quote(task.title)
                Row(
                    when (type) {
                        ItemEventType.CREATED -> "Added the task $title"
                        ItemEventType.DUE_CHANGED -> "Changed the date of $title"
                        ItemEventType.OWNER_CHANGED -> "Changed who owns $title"
                        ItemEventType.TEXT_CHANGED -> "Renamed a task to $title"
                        ItemEventType.PROJECT_CHANGED -> "Moved $title to another project"
                        ItemEventType.STATUS -> when {
                            after.optBoolean("deleted") -> "Deleted the task $title"
                            after.has("startedAt") -> if (after.isNull("startedAt")) "Moved $title back to To do" else "Started $title"
                            else -> "Marked $title done"
                        }
                        ItemEventType.LINKED -> when {
                            after.has("remindAt") -> if (after.isNull("remindAt")) "Took the reminder off $title" else "Set a reminder for $title"
                            after.has("priority") -> "Changed the priority of $title"
                            after.has("repeatRule") -> if (after.isNull("repeatRule")) "Stopped $title repeating" else "Made $title repeat"
                            else -> "Added notes to $title"
                        }
                        ItemEventType.SUPERSEDED -> "Merged the duplicate task $title into another"
                        else -> "Changed the task $title"
                    },
                    database.workDao().projectOfTask(task.id)
                )
            }
            "NOTE" -> {
                val note = database.noteDao().getById(e.entityId) ?: return null
                val title = quote(note.title.ifBlank { "Untitled" })
                Row(
                    when (type) {
                        ItemEventType.CREATED -> "Wrote the note $title"
                        ItemEventType.PROJECT_CHANGED -> "Filed the note $title"
                        else -> "Added to the note $title"
                    },
                    note.notebookId
                )
            }
            "ITEM" -> {
                val item = database.itemDao().getById(e.entityId) ?: return null
                val kind = item.kind.lowercase().replace('_', ' ')
                val text = quote(item.text)
                Row(
                    when (type) {
                        ItemEventType.CREATED -> "Recorded a $kind: $text"
                        ItemEventType.SUPERSEDED -> "Marked a $kind replaced: $text"
                        ItemEventType.ANSWERED -> "Marked a question answered: $text"
                        ItemEventType.TEXT_CHANGED -> "Changed a $kind: $text"
                        ItemEventType.OWNER_CHANGED -> "Changed who holds a $kind: $text"
                        else -> "Set a $kind to ${item.status.lowercase()}: $text"
                    },
                    item.projectId
                )
            }
            "FACT" -> Row("Set ${after.optString("fact").lowercase()} to ${quote(after.optString("value"))}", e.entityId)
            // A person Zuri added while making a task is part of that task's line.
            else -> null
        }
    }

    private fun quote(text: String): String = "\"" + text.trim().take(80) + "\""

    private fun byZuri(e: ItemEventEntity): Boolean = json(e.afterJson).optString(ChangeApplier.BY) == ChangeApplier.ZURI

    private fun isUndo(e: ItemEventEntity): Boolean = json(e.afterJson).optBoolean("undo", false)

    private fun json(raw: String?): JSONObject = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
}

/** Puts back what Zuri did, from the record. It works after the app was closed: the steps are stored. */
object ZuriUndo {
    /** Puts back the whole batch. Returns the number of steps undone; 0 when there is nothing to put back. */
    suspend fun undo(database: MeetMindDatabase, notes: NoteRepository, batchId: String?, onApplied: suspend () -> Unit = {}): Int =
        if (batchId == null) 0 else ChangeApplier(database, notes, onApplied = onApplied).undoBatch(batchId)
}
