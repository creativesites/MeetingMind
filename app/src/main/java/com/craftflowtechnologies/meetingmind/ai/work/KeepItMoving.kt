package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.withId
import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetJson
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.work.DeviceWorkModels
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** One line of a recording, with the moment it starts (the source a change cites). */
data class TranscriptLine(val startMs: Long, val speaker: String?, val text: String)

/** An open task of the project, as the model may refer to it. */
data class KimTask(val id: String, val title: String, val dueAt: Long?, val owner: String?)

/** An open decision, question or commitment of the project. */
data class KimItem(val id: String, val kind: ItemKind, val status: String, val text: String)

data class KimPerson(val id: String, val name: String)

/** Everything the model is shown. Ids are the only handles it may use in a change. */
data class KeepItMovingInput(
    val meetingTitle: String,
    val projectName: String,
    val lines: List<TranscriptLine>,
    val tasks: List<KimTask>,
    val items: List<KimItem>,
    val people: List<KimPerson>
)

/** The rows a reply may refer to. Anything else in a reply is dropped. */
data class KeepItMovingScope(val taskIds: Set<String>, val itemIds: Set<String>)

object KeepItMovingRules {
    const val MAX_CHANGES = 12
    const val EXCERPT_CHARS = 9_000
    const val MAX_TASKS = 60
    const val MAX_ITEMS = 60
    const val MAX_TOKENS = 1_400

    /** Keep it moving only updates rows that already exist. It never creates notes, tasks or items. */
    val KINDS: Set<String> = setOf("UPDATE_TASK", "CLOSE_TASKS", "SET_ITEM_STATUS")

    /**
     * A confidential project, or a recording that must stay on the phone, is read by the phone's model
     * only. When there is no phone model the feature skips the meeting: the cloud is never asked.
     */
    fun mustUsePhoneModel(confidentialProject: Boolean, stayOnDevice: Boolean): Boolean = confidentialProject || stayOnDevice

    fun isConfidentialProject(propertiesJson: String?): Boolean =
        propertiesJson?.let { runCatching { JSONObject(it).optBoolean("confidential") }.getOrDefault(false) } == true

    /** The most parts of one meeting that are read. At nine thousand characters each this is well over three hours of talk. */
    const val MAX_PARTS = 24

    /** The whole recording, cut between lines into parts that each fit one [excerpt]. */
    fun parts(lines: List<TranscriptLine>, budget: Int = EXCERPT_CHARS): List<List<TranscriptLine>> {
        val out = mutableListOf<MutableList<TranscriptLine>>()
        var size = 0
        for (line in lines) {
            val length = excerpt(listOf(line), Int.MAX_VALUE).length + 1
            if (out.isEmpty() || size + length > budget) { out += mutableListOf<TranscriptLine>(); size = 0 }
            out.last() += line
            size += length
        }
        return out
    }

    /** Lines as "[startMs] Speaker: text", kept in order until the character budget is spent. */
    fun excerpt(lines: List<TranscriptLine>, budget: Int = EXCERPT_CHARS): String {
        val out = StringBuilder()
        for (line in lines) {
            val speaker = line.speaker?.takeIf { it.isNotBlank() }?.let { "$it: " }.orEmpty()
            val row = "[${line.startMs}] $speaker${line.text.trim()}\n"
            if (out.length + row.length > budget) break
            out.append(row)
        }
        return out.toString().trim()
    }
}

/** Builds the prompt. The reply must be JSON in the ChangeSetJson shape, citing a transcript startMs for each change. */
object KeepItMovingPrompt {
    fun build(input: KeepItMovingInput): String = buildString {
        appendLine("You are Zuri. A meeting just ended in the project \"${input.projectName}\". Its title is \"${input.meetingTitle}\".")
        appendLine("Propose UPDATES to the existing open tasks and items below, only where the transcript says so. Do not create anything new.")
        appendLine()
        appendLine("Kinds you may use:")
        appendLine("- UPDATE_TASK: a task whose due date, owner or title the meeting changed. Fields: taskId, dueAt (\"yyyy-MM-dd\" or null), ownerPersonId (an id from People, or null), title (or null).")
        appendLine("- CLOSE_TASKS: tasks the meeting said are done. Fields: taskIds (a list), reason.")
        appendLine("- SET_ITEM_STATUS: an item the meeting settled. Fields: itemId, status (COMPLETED, CANCELLED, ANSWERED, DROPPED, SUPERSEDED, REVERSED, CLOSED, ACTIVE or OPEN), reason, supersededById (the id of the newer item that replaces it, or null).")
        appendLine("Every change has: kind, label (one plain sentence the person can read), and source: {\"label\": a short name for the moment, \"startMs\": the [ms] number of the transcript line it rests on}.")
        appendLine("Rules: only use ids listed below. Cite the line that says it. A question that was answered is ANSWERED. A decision replaced by a newer one is SUPERSEDED with supersededById. If nothing changes, return an empty list. At most ${KeepItMovingRules.MAX_CHANGES} changes. Never invent a date, name or status.")
        appendLine()
        appendLine("Open tasks (id | title | due | owner):")
        if (input.tasks.isEmpty()) appendLine("(none)")
        input.tasks.forEach { t ->
            appendLine("${t.id} | ${t.title} | ${t.dueAt?.let { java.time.Instant.ofEpochMilli(it).toString().take(10) } ?: "none"} | ${t.owner ?: "none"}")
        }
        appendLine("Open items (id | kind | status | text):")
        if (input.items.isEmpty()) appendLine("(none)")
        input.items.forEach { i -> appendLine("${i.id} | ${i.kind.name} | ${i.status} | ${i.text}") }
        appendLine("People (id | name):")
        if (input.people.isEmpty()) appendLine("(none)")
        input.people.forEach { p -> appendLine("${p.id} | ${p.name}") }
        appendLine()
        appendLine("Transcript (startMs in brackets):")
        appendLine(KeepItMovingRules.excerpt(input.lines))
        appendLine()
        append("Answer with JSON only: {\"title\": \"...\", \"changes\": [{\"kind\": \"...\", \"label\": \"...\", \"source\": {\"label\": \"...\", \"startMs\": 0}, ...}]}")
    }
}

/**
 * Reads the model's reply. Each change is admitted only if its kind is one of [KeepItMovingRules.KINDS],
 * it has a label and a source with a startMs, and every id it names is in [scope]. The meeting id is
 * always stamped by us, never taken from the reply. What survives goes through [ChangeSetJson.parse].
 */
object KeepItMovingParser {
    fun parse(raw: String, meetingId: String, scope: KeepItMovingScope, createdAt: Long, newId: () -> String = { "chg_${UUID.randomUUID()}" }): ChangeSet {
        val root = objectIn(raw) ?: return ChangeSetJson.parse("", createdAt, newId)
        val reply = root.optJSONArray("changes") ?: JSONArray()
        val kept = JSONArray()
        for (i in 0 until reply.length()) {
            if (kept.length() >= KeepItMovingRules.MAX_CHANGES) break
            val change = reply.optJSONObject(i) ?: continue
            if (admit(change, meetingId, scope)) kept.put(change)
        }
        val wrapper = JSONObject().put("title", root.text("title").orEmpty()).put("changes", kept)
        return ChangeSetJson.parse(wrapper.toString(), createdAt, newId)
    }

    private fun admit(change: JSONObject, meetingId: String, scope: KeepItMovingScope): Boolean {
        val kind = (change.text("kind") ?: change.text("type"))?.uppercase()?.replace('-', '_')?.replace(' ', '_') ?: return false
        if (kind !in KeepItMovingRules.KINDS) return false
        val label = change.text("label") ?: return false
        val source = change.optJSONObject("source") ?: JSONObject().also { change.put("source", it) }
        if (!source.has("startMs") || source.isNull("startMs")) return false
        val startMs = source.optLong("startMs", -1L)
        if (startMs < 0L) return false
        source.put("startMs", startMs).put("meetingId", meetingId)
        if (source.text("label") == null) source.put("label", label)
        return when (kind) {
            "UPDATE_TASK" -> change.text("taskId")?.let { it in scope.taskIds } == true
            "CLOSE_TASKS" -> strings(change.optJSONArray("taskIds")).let { ids -> ids.isNotEmpty() && ids.all { it in scope.taskIds } }
            "SET_ITEM_STATUS" -> change.text("itemId")?.let { it in scope.itemIds } == true &&
                (change.text("supersededById")?.let { it in scope.itemIds } ?: true)
            else -> false
        }
    }

    private fun objectIn(raw: String): JSONObject? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return runCatching { JSONObject(raw.substring(start, end + 1)) }.getOrNull()
    }

    private fun strings(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return List(arr.length()) { i -> arr.optString(i, "").trim() }.filter { it.isNotEmpty() && it != "null" }
    }

    private fun JSONObject.text(key: String): String? = optString(key, "").trim().takeIf { it.isNotEmpty() && it != "null" }
}

/**
 * The pipeline after one meeting: gathers the project's open rows, asks the model (the phone's model
 * for confidential or on-device material), parses, and validates. Returns a change set or null. It
 * never writes to the work itself; the caller stores the proposal.
 */
class KeepItMovingRunner(
    private val database: MeetMindDatabase,
    private val models: WorkModels,
    private val mustStayOnDevice: suspend (meetingId: String, noteId: String?) -> Boolean,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { "chg_${UUID.randomUUID()}" }
) {
    suspend fun propose(meetingId: String, unlocked: Boolean): ChangeSet? = withContext(Dispatchers.IO) {
        if (!unlocked) return@withContext null
        val db = database
        val meeting = db.meetingDao().getMeetingById(meetingId) ?: return@withContext null
        val note = meeting.noteId?.let { db.noteDao().getById(it) } ?: return@withContext null
        val projectId = note.notebookId ?: return@withContext null
        val project = db.notebookDao().getById(projectId)?.takeIf { it.kind == PROJECT && it.deletedAt == null }
            ?: return@withContext null

        val sensitive = KeepItMovingRules.mustUsePhoneModel(
            KeepItMovingRules.isConfidentialProject(project.propertiesJson),
            mustStayOnDevice(meetingId, note.id)
        )
        val lines = db.transcriptDao().getSegmentsForMeetingDirect(meetingId).map { seg ->
            TranscriptLine(seg.startMs, seg.speakerName?.takeIf { it.isNotBlank() } ?: seg.speakerId, seg.cleanedText ?: seg.text)
        }
        if (lines.isEmpty()) return@withContext null

        val tasks = db.workDao().tasksIn(projectId).filter { it.doneAt == null }
            .take(KeepItMovingRules.MAX_TASKS)
        val items = db.itemDao().allLive().filter { it.projectId == projectId && !it.itemStatus.isEnd }.take(KeepItMovingRules.MAX_ITEMS)
        val people = db.peopleDao().getAll().filter { !it.isSelf && it.deletedAt == null }

        val model = models.forPack(sensitive) ?: return@withContext null
        val input = KeepItMovingInput(
            meetingTitle = meeting.title,
            projectName = project.name,
            lines = lines,
            tasks = tasks.map { KimTask(it.id, it.title, it.dueAt, it.personId) },
            items = items.map { KimItem(it.id, it.itemKind, it.status, it.text) },
            people = people.map { KimPerson(it.id, it.name) }
        )
        val scope = KeepItMovingScope(taskIds = tasks.map { it.id }.toSet(), itemIds = items.map { it.id }.toSet())
        // Every part of the meeting is read. What was said later about the same thing is what counts.
        val found = LinkedHashMap<String, com.craftflowtechnologies.meetingmind.core.agent.Change>()
        var title = ""
        var answered = false
        for (part in KeepItMovingRules.parts(lines).take(KeepItMovingRules.MAX_PARTS)) {
            val raw = (model.generate(KeepItMovingPrompt.build(input.copy(lines = part)), maxOutputTokens = KeepItMovingRules.MAX_TOKENS) as? AiResult.Success)?.value ?: continue
            answered = true
            val parsed = KeepItMovingParser.parse(raw, meetingId, scope, clock(), newId)
            if (title.isBlank()) title = parsed.title
            parsed.changes.forEach { c -> val about = com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks.target(c); found.remove(about); found[about] = c }
        }
        if (!answered) return@withContext null
        val ids = mutableSetOf<String>()
        val changes = found.values.map { c -> if (ids.add(c.id)) c else c.withId(newId()) }
        ChangeSetValidator(db).validate(ChangeSet(newId(), title, changes, clock())).kept.takeIf { it.changes.isNotEmpty() }
    }

    private companion object {
        const val PROJECT = "PROJECT"
    }
}

/** The app's entry points: run after a meeting, and read back what was proposed for the wrap-up. */
object KeepItMoving {
    fun key(meetingId: String) = "meeting:$meetingId"

    /** Runs after a meeting. Stores the proposal for the wrap-up; never applies anything. */
    suspend fun proposeForMeeting(context: Context, meetingId: String): ChangeSet? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val db = MeetMindDatabase.getInstance(app)
        val prefs = UserPreferencesManager(app)
        val models = DeviceWorkModels(app, LocalModelStorage(app), CloudAi.transport(app)) {
            prefs.preferencesFlow.first().processingProfile
        }
        val set = KeepItMovingRunner(db, models, { id, noteId -> WorkPrivacy.mustStayOnDevice(app, meetingId = id, noteId = noteId) })
            .propose(meetingId, unlocked = AutopilotWorkspace.isUnlocked(app))
        val store = ChangeSetStore(app)
        if (set == null) store.remove(key(meetingId)) else store.put(key(meetingId), set)
        set
    }
}
