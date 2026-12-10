package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.database.ItemEventEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.ItemEventType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * One thing Zuri did, as the record shows it. [what] is a plain sentence, [source] the line or
 * request it came from. [undone] is true once it was put back. [changeId] ties it to the batch it
 * was part of, which is what Undo takes.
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
    val undone: Boolean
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
        val deeds = mutableListOf<ZuriDeed>()
        for (e in events) {
            if (isUndo(e)) continue
            val after = json(e.afterJson)
            val row = describe(database, e, after) ?: continue
            if (projectId != null && row.projectId != projectId) continue
            val undone = undoneAt[e.entityType to e.entityId]?.let { it >= e.at } == true
            deeds += ZuriDeed(e.id, e.at, row.what, after.optString("source").takeIf { it.isNotBlank() }, e.entityType, e.entityId, row.projectId, after.optString("changeId").takeIf { it.isNotBlank() }, undone)
        }
        deeds.sortedByDescending { it.at }.take(limit)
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
                        ItemEventType.STATUS -> "Marked $title done"
                        ItemEventType.SUPERSEDED -> "Merged the duplicate task $title into another"
                        else -> "Changed the task $title"
                    },
                    task.listId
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
                        else -> "Set a $kind to ${item.status.lowercase()}: $text"
                    },
                    item.projectId
                )
            }
            // A person Zuri added while making a task is part of that task's line.
            else -> null
        }
    }

    private fun quote(text: String): String = "\"" + text.trim().take(80) + "\""

    private fun byZuri(e: ItemEventEntity): Boolean = json(e.afterJson).optString(ChangeApplier.BY) == ChangeApplier.ZURI

    private fun isUndo(e: ItemEventEntity): Boolean = json(e.afterJson).optBoolean("undo", false)

    private fun json(raw: String?): JSONObject = runCatching { JSONObject(raw ?: "{}") }.getOrDefault(JSONObject())
}

/**
 * The batches Zuri applied in this run of the app, so the record can put one back. A batch is
 * forgotten when the app is closed: after that the record still shows it, with the row to open.
 */
object ZuriUndo {
    private const val KEEP = 60
    private val applied = ConcurrentHashMap<String, AppliedChangeSet>()
    private val order = java.util.concurrent.ConcurrentLinkedDeque<String>()

    /** Remembers [set] under each of its changes' ids. */
    fun remember(set: AppliedChangeSet) {
        if (set.applied.isEmpty()) return
        set.applied.forEach { change ->
            applied[change.change.id] = set
            order.addLast(change.change.id)
        }
        while (order.size > KEEP) order.pollFirst()?.let { applied.remove(it) }
    }

    fun canUndo(changeId: String?): Boolean = changeId != null && applied[changeId]?.isUndone == false

    /** Puts back the whole batch [changeId] was part of. Returns the number of steps undone. */
    suspend fun undo(changeId: String?): Int {
        val set = changeId?.let { applied[it] } ?: return 0
        return set.undoAll()
    }

    /** For tests. */
    fun clear() {
        applied.clear()
        order.clear()
    }
}
