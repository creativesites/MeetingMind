package com.craftflowtechnologies.meetingmind.core.agent

import android.content.ContentValues
import android.database.Cursor
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemEventType
import org.json.JSONArray
import org.json.JSONObject

/**
 * One reversible write, as data: it can be stored, so Undo still works after the app was closed.
 * [entityType], [entityId], [itemId] and [type] say how putting it back is logged.
 */
internal data class UndoStep(
    val entityType: String,
    val entityId: String,
    val itemId: String?,
    val type: ItemEventType,
    val op: UndoOp
)

internal sealed interface UndoOp {
    /**
     * A changed row: each column that changed, with its value before and after. Only a column that
     * still holds the "after" value is put back, so a later edit by the person is never lost.
     */
    data class Row(val table: String, val before: JSONObject, val after: JSONObject) : UndoOp

    /** A row that was made: it goes to the Trash. */
    data class Made(val table: String) : UndoOp

    data object TrashNote : UndoOp
    data class MoveNote(val from: String?, val to: String?) : UndoOp

    /** The blocks that were added to a note. */
    data class DropBlocks(val blockIds: List<String>) : UndoOp

    /** A fact's chosen value; [before] is null when none was chosen. */
    /** What the person had settled about a fact, as ProjectPictureRepository.settledOf stores it. */
    data class Pick(val key: String, val before: String?) : UndoOp
}

internal object UndoJson {
    fun write(steps: List<UndoStep>): String = JSONArray().also { arr ->
        steps.forEach { s ->
            val o = JSONObject().put("t", s.entityType).put("id", s.entityId).putOpt("item", s.itemId).put("type", s.type.name)
            when (val op = s.op) {
                is UndoOp.Row -> o.put("op", "row").put("table", op.table).put("before", op.before).put("after", op.after)
                is UndoOp.Made -> o.put("op", "made").put("table", op.table)
                UndoOp.TrashNote -> o.put("op", "trash")
                is UndoOp.MoveNote -> o.put("op", "move").putOpt("from", op.from).putOpt("to", op.to)
                is UndoOp.DropBlocks -> o.put("op", "blocks").put("blocks", JSONArray(op.blockIds))
                is UndoOp.Pick -> o.put("op", "pick").put("key", op.key).putOpt("before", op.before)
            }
            arr.put(o)
        }
    }.toString()

    fun read(raw: String): List<UndoStep> {
        val arr = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.mapNotNull { o ->
            val op = when (o.optString("op")) {
                "row" -> UndoOp.Row(o.getString("table"), o.getJSONObject("before"), o.getJSONObject("after"))
                "made" -> UndoOp.Made(o.getString("table"))
                "trash" -> UndoOp.TrashNote
                "move" -> UndoOp.MoveNote(o.text("from"), o.text("to"))
                "blocks" -> UndoOp.DropBlocks(o.getJSONArray("blocks").let { b -> (0 until b.length()).map { b.getString(it) } })
                "pick" -> UndoOp.Pick(o.getString("key"), o.text("before"))
                else -> return@mapNotNull null
            }
            val type = ItemEventType.entries.firstOrNull { it.name == o.optString("type") } ?: return@mapNotNull null
            UndoStep(o.getString("t"), o.getString("id"), o.text("item"), type, op)
        }
    }

    private fun JSONObject.text(key: String): String? = if (has(key) && !isNull(key)) getString(key) else null
}

/** Reads and writes whole rows by column name. Call only on the thread that holds the transaction. */
internal class RowStore(private val database: MeetMindDatabase) {
    fun read(table: String, id: String): JSONObject? {
        require(table in TABLES)
        return database.openHelper.writableDatabase.query("SELECT * FROM `$table` WHERE id = ?", arrayOf(id)).use { c ->
            if (!c.moveToFirst()) null else JSONObject().also { o ->
                for (i in 0 until c.columnCount) o.put(
                    c.getColumnName(i),
                    when (c.getType(i)) {
                        Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
                        Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                        Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                        else -> c.getString(i)
                    }
                )
            }
        }
    }

    /** What differs between two reads of the same row, leaving out [updatedAt]. Null when nothing does. */
    fun changed(table: String, before: JSONObject, after: JSONObject): UndoOp.Row? {
        val was = JSONObject()
        val now = JSONObject()
        before.keys().forEach { k ->
            if (k != UPDATED && !same(before.get(k), after.opt(k))) { was.put(k, before.get(k)); now.put(k, after.opt(k) ?: JSONObject.NULL) }
        }
        return if (was.length() == 0) null else UndoOp.Row(table, was, now)
    }

    fun restore(id: String, op: UndoOp.Row, now: Long) {
        val current = read(op.table, id) ?: return
        val values = ContentValues()
        op.before.keys().forEach { k -> if (same(current.opt(k), op.after.opt(k))) values.putAny(k, op.before.get(k)) }
        if (values.size() > 0) update(op.table, id, values, now)
    }

    fun trash(table: String, id: String, now: Long) {
        read(table, id) ?: return
        update(table, id, ContentValues().apply { put("deletedAt", now) }, now)
    }

    private fun update(table: String, id: String, values: ContentValues, now: Long) {
        require(table in TABLES)
        values.put(UPDATED, now)
        database.openHelper.writableDatabase.update(table, android.database.sqlite.SQLiteDatabase.CONFLICT_ABORT, values, "id = ?", arrayOf(id))
    }

    private fun ContentValues.putAny(key: String, v: Any?) {
        when (v) {
            null, JSONObject.NULL -> putNull(key)
            is Double -> put(key, v)
            is Float -> put(key, v.toDouble())
            is Number -> put(key, v.toLong())
            is Boolean -> put(key, if (v) 1L else 0L)
            else -> put(key, v.toString())
        }
    }

    private fun same(a: Any?, b: Any?): Boolean = when {
        a == null || a === JSONObject.NULL -> b == null || b === JSONObject.NULL
        a is Number && b is Number -> if (a is Double || b is Double) a.toDouble() == b.toDouble() else a.toLong() == b.toLong()
        else -> a.toString() == b?.toString()
    }

    companion object {
        const val UPDATED = "updatedAt"
        val TABLES = setOf("tasks", "items", "people")
    }
}

/** Puts note text back without touching anything the person wrote since. */
internal suspend fun NoteRepository.dropBlocks(noteId: String, ids: List<String>) {
    val now = getDocument(noteId)?.blocks ?: return
    val gone = ids.toSet()
    saveBlocks(noteId, now.filterNot { it.id in gone })
}
