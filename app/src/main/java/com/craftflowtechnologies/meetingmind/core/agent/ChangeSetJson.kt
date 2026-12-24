package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/**
 * Reads the model's change-set reply and writes change sets for storage. Lenient in the way
 * StudyStudio's parser is: an unknown kind, a missing required field or an unreadable value drops
 * that whole change (never half of it), and the rest of the reply is kept.
 *
 * Kinds are the enum-style names: CREATE_NOTE, CREATE_TASK, UPDATE_TASK, CLOSE_TASKS, MERGE_TASKS,
 * CREATE_ITEM, UPDATE_ITEM, DELETE_TASKS, PICK_FACT, SET_ITEM_STATUS, FILE_NOTE, APPEND_TO_NOTE. The key may be "kind" or "type".
 * Dates are epoch milliseconds or "yyyy-MM-dd" (start of that day, local time).
 */
object ChangeSetJson {

    /**
     * Parses a reply. Tolerates prose or code fences around the object. Returns a set with no
     * changes when nothing usable is found. [createdAt] and [newId] are used where the reply has none.
     */
    fun parse(raw: String, createdAt: Long, newId: () -> String = ::newChangeId): ChangeSet = parsePart(raw, createdAt, "", newId)

    /** [parse] for one part of a long paste: [idPrefix] keeps the parts' change ids apart. */
    fun parsePart(raw: String, createdAt: Long, idPrefix: String, newId: () -> String = ::newChangeId): ChangeSet {
        val root = objectIn(raw) ?: return ChangeSet(newId(), "", emptyList(), createdAt)
        val changes = root.optJSONArray("changes")
        // A long paste is read in parts, and each reply numbers its changes from the start.
        val replies = objects(changes).onEach { o -> if (idPrefix.isNotEmpty()) o.text("id")?.let { o.put("id", idPrefix + it) } }
        val parsed = replies.mapNotNull { parseChange(it, newId) }
        return ChangeSet(
            id = root.text("id") ?: newId(),
            title = root.text("title") ?: "",
            changes = parsed,
            createdAt = root.optLong("createdAt", createdAt)
        )
    }

    /** Stored form. [parse] reads it back to an equal set. */
    fun toJson(set: ChangeSet): String = JSONObject()
        .put("id", set.id)
        .put("title", set.title)
        .put("createdAt", set.createdAt)
        .put("changes", JSONArray().also { arr -> set.changes.forEach { arr.put(changeToJson(it)) } })
        .toString()

    /** Reads one change, or null when it is unknown or incomplete. */
    fun parseChange(o: JSONObject, newId: () -> String = ::newChangeId): Change? {
        val kind = (o.text("kind") ?: o.text("type"))?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return null
        val label = o.text("label") ?: return null
        val source = parseSource(o.optJSONObject("source"), label)
        val id = o.text("id") ?: newId()
        if ((kind == "CREATE_TASK" || kind == "UPDATE_TASK" || kind == "UPDATE_ITEM") && !dueReadable(o)) return null
        return try {
            when (kind) {
                "CREATE_NOTE" -> Change.CreateNote(
                    id, label, source,
                    title = o.text("title") ?: return null,
                    markdown = o.optString("markdown", "").trim(),
                    projectId = o.text("projectId")
                )
                "CREATE_TASK" -> Change.CreateTask(
                    id, label, source,
                    title = o.text("title") ?: return null,
                    dueAt = dueAt(o),
                    ownerPersonId = o.text("ownerPersonId"),
                    ownerName = o.text("ownerName"),
                    projectId = o.text("projectId")
                )
                "UPDATE_TASK" -> Change.UpdateTask(
                    id, label, source,
                    taskId = o.text("taskId") ?: return null,
                    dueAt = dueAt(o),
                    ownerPersonId = o.text("ownerPersonId"),
                    title = o.text("title"),
                    projectId = o.text("projectId"),
                    mine = o.optBoolean("mine", false),
                    clearDue = o.optBoolean("clearDue", false),
                    remindAt = o.optLong("remindAt", 0L).takeIf { it > 0 },
                    clearReminder = o.optBoolean("clearReminder", false),
                    priority = o.optInt("priority", 0).takeIf { it in 1..4 },
                    repeatRule = if (o.has("repeatRule") && !o.isNull("repeatRule")) o.optString("repeatRule") else null,
                    notes = o.text("notes"),
                    doing = if (o.has("doing") && !o.isNull("doing")) o.optBoolean("doing") else null
                )
                "CLOSE_TASKS" -> Change.CloseTasks(
                    id, label, source,
                    taskIds = strings(o.optJSONArray("taskIds")).ifEmpty { return null },
                    reason = o.optString("reason", "").trim()
                )
                "MERGE_TASKS" -> Change.MergeTasks(
                    id, label, source,
                    keepId = o.text("keepId") ?: return null,
                    mergeIds = strings(o.optJSONArray("mergeIds")).ifEmpty { return null }
                )
                "CREATE_ITEM" -> Change.CreateItem(
                    id, label, source,
                    kind = enumNamed<ItemKind>(o.text("itemKind") ?: return null) ?: return null,
                    text = o.text("text") ?: return null,
                    projectId = o.text("projectId") ?: return null,
                    severity = o.text("severity"),
                    ownerName = o.text("ownerName"),
                    reason = o.text("reason")
                )
                "UPDATE_ITEM" -> Change.UpdateItem(
                    id, label, source,
                    itemId = o.text("itemId") ?: return null,
                    text = o.text("text"),
                    severity = o.text("severity"),
                    ownerName = o.text("ownerName"),
                    reason = o.text("reason"),
                    dueAt = dueAt(o)
                )
                "DELETE_TASKS" -> Change.DeleteTasks(
                    id, label, source,
                    taskIds = strings(o.optJSONArray("taskIds")).ifEmpty { return null }
                )
                "PICK_FACT" -> Change.PickFact(
                    id, label, source,
                    projectId = o.text("projectId") ?: return null,
                    fact = o.text("fact") ?: return null,
                    value = o.text("value") ?: return null
                )
                "SET_ITEM_STATUS" -> Change.SetItemStatus(
                    id, label, source,
                    itemId = o.text("itemId") ?: return null,
                    status = enumNamed<ItemStatus>(o.text("status") ?: return null) ?: return null,
                    reason = o.optString("reason", "").trim(),
                    supersededById = o.text("supersededById")
                )
                "FILE_NOTE" -> Change.FileNote(
                    id, label, source,
                    noteId = o.text("noteId") ?: return null,
                    projectId = o.text("projectId") ?: return null
                )
                "APPEND_TO_NOTE" -> Change.AppendToNote(
                    id, label, source,
                    noteId = o.text("noteId") ?: return null,
                    markdown = o.text("markdown") ?: return null
                )
                else -> null
            }
        } catch (e: RuntimeException) {
            null
        }
    }

    fun changeToJson(c: Change): JSONObject {
        val o = JSONObject().put("id", c.id).put("label", c.label).put("source", sourceToJson(c.source))
        when (c) {
            is Change.CreateNote -> o.put("kind", "CREATE_NOTE").put("title", c.title).put("markdown", c.markdown).putOpt("projectId", c.projectId)
            is Change.CreateTask -> o.put("kind", "CREATE_TASK").put("title", c.title).putDue(c.dueAt)
                .putOpt("ownerPersonId", c.ownerPersonId).putOpt("ownerName", c.ownerName).putOpt("projectId", c.projectId)
            is Change.UpdateTask -> o.put("kind", "UPDATE_TASK").put("taskId", c.taskId).putDue(c.dueAt)
                .putOpt("ownerPersonId", c.ownerPersonId).putOpt("title", c.title).putOpt("projectId", c.projectId)
                .also { j ->
                    if (c.mine) j.put("mine", true)
                    if (c.clearDue) j.put("clearDue", true)
                    if (c.clearReminder) j.put("clearReminder", true)
                }
                .putOpt("remindAt", c.remindAt).putOpt("priority", c.priority).putOpt("repeatRule", c.repeatRule)
                .putOpt("notes", c.notes).putOpt("doing", c.doing)
            is Change.CloseTasks -> o.put("kind", "CLOSE_TASKS").put("taskIds", JSONArray(c.taskIds)).put("reason", c.reason)
            is Change.MergeTasks -> o.put("kind", "MERGE_TASKS").put("keepId", c.keepId).put("mergeIds", JSONArray(c.mergeIds))
            is Change.CreateItem -> o.put("kind", "CREATE_ITEM").put("itemKind", c.kind.name).put("text", c.text)
                .put("projectId", c.projectId).putOpt("severity", c.severity).putOpt("ownerName", c.ownerName).putOpt("reason", c.reason)
            is Change.UpdateItem -> o.put("kind", "UPDATE_ITEM").put("itemId", c.itemId).putOpt("text", c.text).putOpt("severity", c.severity)
                .putOpt("ownerName", c.ownerName).putOpt("reason", c.reason).putDue(c.dueAt)
            is Change.DeleteTasks -> o.put("kind", "DELETE_TASKS").put("taskIds", JSONArray(c.taskIds))
            is Change.PickFact -> o.put("kind", "PICK_FACT").put("projectId", c.projectId).put("fact", c.fact).put("value", c.value)
            is Change.SetItemStatus -> o.put("kind", "SET_ITEM_STATUS").put("itemId", c.itemId).put("status", c.status.name)
                .put("reason", c.reason).putOpt("supersededById", c.supersededById)
            is Change.FileNote -> o.put("kind", "FILE_NOTE").put("noteId", c.noteId).put("projectId", c.projectId)
            is Change.AppendToNote -> o.put("kind", "APPEND_TO_NOTE").put("noteId", c.noteId).put("markdown", c.markdown)
        }
        return o
    }

    private fun JSONObject.putDue(dueAt: Long?): JSONObject = if (dueAt == null) this else put("dueAt", dueAt)

    private fun sourceToJson(s: ChangeSource): JSONObject = JSONObject().put("label", s.label)
        .putOpt("noteId", s.noteId).putOpt("meetingId", s.meetingId).putOpt("startMs", s.startMs).putOpt("itemId", s.itemId)

    private fun parseSource(o: JSONObject?, fallbackLabel: String): ChangeSource {
        if (o == null) return ChangeSource(label = fallbackLabel)
        return ChangeSource(
            label = o.text("label") ?: fallbackLabel,
            noteId = o.text("noteId"),
            meetingId = o.text("meetingId"),
            startMs = if (o.has("startMs") && !o.isNull("startMs")) o.optLong("startMs") else null,
            itemId = o.text("itemId")
        )
    }

    /** Absent or null is "no date" (null here). A present value that is unreadable drops the change; see [dueReadable]. */
    private fun dueAt(o: JSONObject): Long? {
        if (!o.has("dueAt") || o.isNull("dueAt")) return null
        return when (val raw = o.opt("dueAt")) {
            is Number -> raw.toLong()
            is String -> try {
                LocalDate.parse(raw.trim()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            } catch (e: RuntimeException) {
                null
            }
            else -> null
        }
    }

    /** False only when a date is present but cannot be read; an absent date is fine. */
    private fun dueReadable(o: JSONObject): Boolean = !o.has("dueAt") || o.isNull("dueAt") || dueAt(o) != null

    private inline fun <reified E : Enum<E>> enumNamed(raw: String): E? =
        enumValues<E>().firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }

    private fun objectIn(raw: String): JSONObject? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return try { JSONObject(raw.substring(start, end + 1)) } catch (e: RuntimeException) { null }
    }

    private fun objects(arr: JSONArray?): List<JSONObject> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optJSONObject(i) }.filterNotNull()
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i, "").trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun JSONObject.text(key: String): String? = optString(key, "").trim().takeIf { it.isNotEmpty() && it != "null" }

    private fun newChangeId(): String = "chg_${UUID.randomUUID()}"
}
