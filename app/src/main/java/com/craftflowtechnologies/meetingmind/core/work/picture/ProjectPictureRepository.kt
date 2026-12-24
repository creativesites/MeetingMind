package com.craftflowtechnologies.meetingmind.core.work.picture

import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.work.KnowledgeReader
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.database.NoteKnowledgeEntity
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemDirection
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.picture.KnowledgeJson.norm
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** One project as its page and its house in the town need it. */
data class ProjectState(
    val project: NotebookEntity,
    val notes: List<NoteEntity>,
    val rows: List<PictureRow>,
    val picture: ProjectPicture,
    val news: ProjectNews?,
    val locked: Boolean,
    /** Notes whose words have changed since they were last read. */
    val unread: Int
)

/** Why a project's notes were or were not read. */
enum class ReadOutcome { UP_TO_DATE, READ, PARTLY, NO_MODEL, LOCKED, FAILED }

class ProjectPictureRepository(
    private val database: MeetMindDatabase,
    private val clock: () -> Long = System::currentTimeMillis
) {
    private val reading = Mutex()

    suspend fun projects(): List<NotebookEntity> = withContext(Dispatchers.IO) {
        database.workDao().observeProjects().first().filter { it.kind == "PROJECT" }
    }

    suspend fun state(projectId: String): ProjectState? = withContext(Dispatchers.IO) {
        val project = database.notebookDao().getById(projectId)?.takeIf { it.deletedAt == null } ?: return@withContext null
        val props = props(project.propertiesJson)
        val notes = database.workDao().noteIdsInProject(projectId)
            .mapNotNull { database.noteDao().getById(it) }
            .filter { it.deletedAt == null && !it.isDraft }
            .sortedBy { it.createdAt }
        val stored = database.noteKnowledgeDao().forNotes(notes.map { it.id }).associateBy { it.noteId }
        val sources = notes.mapNotNull { n -> stored[n.id]?.let { SourceNote(n.id, title(n), n.createdAt, KnowledgeJson.decode(it.json)) } }
        val rows = rows(projectId)
        val news = ProjectNews.fromJson(props.optJSONObject(NEWS)?.toString())?.takeIf { n -> notes.any { it.id == n.noteId } }
        val picks = props.optJSONObject(PICKS)?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty()
        ProjectState(
            project, notes, rows,
            ProjectPicture.build(sources, rows, picks, news?.takeIf { !it.seen }),
            news,
            locked = props.optBoolean("confidential"),
            unread = notes.count { readable(it) && stored[it.id]?.contentHash != hash(it) }
        )
    }

    /**
     * Reads the notes that are new or changed. Nothing is sent for a locked project or a private
     * note, and with no cloud [model] nothing is read at all: there is no on-phone version.
     */
    suspend fun refresh(projectId: String, model: LanguageModel?): ReadOutcome = reading.withLock {
        withContext(Dispatchers.IO) {
            val state = state(projectId) ?: return@withContext ReadOutcome.FAILED
            if (state.locked) return@withContext ReadOutcome.LOCKED
            if (state.unread == 0) return@withContext ReadOutcome.UP_TO_DATE
            if (model == null) return@withContext ReadOutcome.NO_MODEL
            val stored = database.noteKnowledgeDao().forNotes(state.notes.map { it.id }).associateBy { it.noteId }
            var read = 0
            var missed = 0
            for (note in state.notes.filter { readable(it) && stored[it.id]?.contentHash != hash(it) }.takeLast(MAX_PER_REFRESH)) {
                val result = KnowledgeReader.read(title(note), note.plainText, model, state.picture.facts.map { it.label }.take(40))
                if (result == null) { missed++; continue }
                // A reading with a part missing is kept, and tried again next time.
                val hash = if (result.complete || note.plainText.length > KnowledgeReader.PART_CHARS * KnowledgeReader.MAX_PARTS) hash(note) else ""
                database.noteKnowledgeDao().upsert(NoteKnowledgeEntity(note.id, hash, KnowledgeJson.encode(result.knowledge), clock()))
                read++
                if (!result.complete) missed++
            }
            when {
                read == 0 -> ReadOutcome.FAILED
                missed > 0 || state.unread > read -> ReadOutcome.PARTLY
                else -> ReadOutcome.READ
            }
        }
    }

    /** Records what changed between [before] and now as the project's news, for its house and page. */
    suspend fun noteChange(before: ProjectState): ProjectNews? = withContext(Dispatchers.IO) {
        val after = state(before.project.id) ?: return@withContext null
        val news = News.between(before, after) ?: return@withContext null
        edit(before.project.id) { it.put(NEWS, JSONObject(news.toJson())) }
        news
    }

    suspend fun markSeen(projectId: String) = withContext(Dispatchers.IO) {
        edit(projectId) { props ->
            ProjectNews.fromJson(props.optJSONObject(NEWS)?.toString())?.let { props.put(NEWS, JSONObject(it.markSeen().toJson())) }
        }
    }

    /** The person says which value of a fact is right. */
    suspend fun pick(projectId: String, fact: FactGroup, value: String) = withContext(Dispatchers.IO) {
        edit(projectId) { props ->
            val picks = props.optJSONObject(PICKS) ?: JSONObject()
            picks.put(fact.key, value)
            picks.put(ProjectPicture.seenKey(fact.key), fact.values.size.toString())
            props.put(PICKS, picks)
        }
    }

    /** Takes a pick back, so the notes show as disagreeing again. */
    suspend fun unpick(projectId: String, fact: FactGroup) = withContext(Dispatchers.IO) {
        edit(projectId) { props ->
            val picks = props.optJSONObject(PICKS) ?: return@edit
            picks.remove(fact.key)
            picks.remove(ProjectPicture.seenKey(fact.key))
            props.put(PICKS, picks)
        }
    }

    /** The project's fact called [label], however it is written. */
    suspend fun fact(projectId: String, label: String): FactGroup? {
        val facts = state(projectId)?.picture?.facts ?: return null
        val wanted = ProjectPicture.factKey(label)
        return facts.firstOrNull { it.key == wanted } ?: facts.filter { wanted in it.key || it.key in wanted }.singleOrNull()
    }

    /** Chooses the value that reads like [value]. False when the notes hold no such value. */
    suspend fun pickValue(projectId: String, fact: FactGroup, value: String): Boolean {
        val wanted = norm(value)
        val match = fact.values.firstOrNull { norm(it.value) == wanted }
            ?: fact.values.filter { norm(it.value).let { v -> v in wanted || wanted in v } }.singleOrNull() ?: return false
        pick(projectId, fact, match.value)
        return true
    }

    suspend fun pickOf(projectId: String, key: String): String? = withContext(Dispatchers.IO) {
        database.notebookDao().getById(projectId)?.let { props(it.propertiesJson).optJSONObject(PICKS)?.optString(key) }?.takeIf { it.isNotBlank() }
    }

    /** Puts a choice back to what it was; null clears it. */
    suspend fun setPick(projectId: String, key: String, value: String?) = withContext(Dispatchers.IO) {
        edit(projectId) { props ->
            val picks = props.optJSONObject(PICKS) ?: JSONObject()
            picks.remove(ProjectPicture.seenKey(key))
            if (value == null) picks.remove(key) else picks.put(key, value)
            props.put(PICKS, picks)
        }
    }

    private suspend fun edit(projectId: String, change: (JSONObject) -> Unit) {
        val project = database.notebookDao().getById(projectId) ?: return
        val props = props(project.propertiesJson)
        change(props)
        database.notebookDao().upsert(project.copy(propertiesJson = props.toString()))
    }

    private suspend fun rows(projectId: String): List<PictureRow> {
        val people = database.workDao().allPeople().associate { it.id to it.name }
        val tasks = database.workDao().tasksIn(projectId)
        val taskIds = tasks.map { it.id }.toSet()
        val fromTasks = tasks.map { t ->
            PictureRow(t.id, RowKind.TASK, t.title, done = t.doneAt != null, dueAt = t.dueAt, owner = if (t.waitingOn) t.personId?.let { people[it] } ?: "someone" else null, isTask = true)
        }
        val fromItems = database.itemDao().allLive()
            // "Not decided" leaves the page; its record stays so it is not offered again.
            .filter { !(it.itemKind == ItemKind.DECISION && it.itemStatus == ItemStatus.REVERSED) }
            .filter { it.projectId == projectId && it.taskId !in taskIds.map<String, String?> { id -> id } }
            .mapNotNull { item ->
                val kind = when (item.itemKind) {
                    ItemKind.DECISION, ItemKind.APPROVAL, ItemKind.SCOPE_CHANGE -> RowKind.DECISION
                    ItemKind.COMMITMENT, ItemKind.DEADLINE -> RowKind.PROMISE
                    ItemKind.QUESTION -> RowKind.QUESTION
                    ItemKind.RISK, ItemKind.CONSTRAINT, ItemKind.DEPENDENCY, ItemKind.OBJECTION -> RowKind.RISK
                    ItemKind.REQUIREMENT, ItemKind.ASSUMPTION, ItemKind.METRIC -> return@mapNotNull null
                }
                PictureRow(item.id, kind, item.text, done = item.itemStatus.isEnd, dueAt = item.dueAt, owner = item.ownerPersonId?.let { people[it] }.takeIf { item.itemDirection != Direction.MINE },
                    toConfirm = kind == RowKind.DECISION && item.itemStatus == ItemStatus.PROPOSED)
            }
        return fromTasks + fromItems
    }

    companion object {
        const val NEWS = "townNews"
        const val PICKS = "factPicks"
        const val MAX_PER_REFRESH = 8

        private fun props(json: String?): JSONObject = runCatching { JSONObject(json.orEmpty().ifBlank { "{}" }) }.getOrDefault(JSONObject())

        fun title(note: NoteEntity): String = note.title.ifBlank { note.plainText.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(60) ?: "Untitled" }

        /** Private notes stay on the phone; a note this short says nothing a task would not. */
        fun readable(note: NoteEntity): Boolean = !note.isPrivate && note.plainText.trim().length >= 80

        fun hash(note: NoteEntity): String = "${note.plainText.length}:${note.plainText.hashCode()}"
    }
}

/** The words for what changed. Pure. */
object News {
    fun between(before: ProjectState, after: ProjectState): ProjectNews? {
        val oldNotes = before.notes.map { it.id }.toSet()
        val note = after.notes.lastOrNull { it.id !in oldNotes }
            ?: after.notes.maxByOrNull { it.updatedAt } ?: return null
        return between(before.rows, after.rows, PictureDiff.between(before.picture, after.picture), note.id, ProjectPictureRepository.title(note))
    }

    fun between(before: List<PictureRow>, after: List<PictureRow>, diff: PictureDiff, noteId: String, noteTitle: String): ProjectNews? {
        val had = before.associateBy { it.id }
        val added = after.filter { it.id !in had }
        val settled = after.filter { it.done && had[it.id]?.done == false }
        val lines = mutableListOf<String>()
        diff.disagreements.forEach { f -> lines += "Your notes now disagree on ${f.label.lowercase()}: ${f.values.joinToString(" or ") { it.value }}" }
        settled.forEach { lines += "Settled: ${it.text}" }
        diff.answers.forEach { lines += "Answered: ${it.question}" }
        added.forEach {
            val what = when (it.kind) {
                RowKind.TASK, RowKind.PROMISE -> if (it.owner == null) "New to do" else "Waiting on ${it.owner}"
                RowKind.DECISION -> if (it.toConfirm) "To confirm" else "Decided"
                RowKind.RISK -> "Watch out"
                RowKind.QUESTION -> "New question"
            }
            lines += "$what: ${it.text}"
        }
        diff.newFacts.forEach { lines += "${it.label}: ${it.current.value}" }
        if (lines.isEmpty()) return null
        return ProjectNews(noteId, noteTitle, lines.take(ProjectNews.MAX_LINES), added = added.size + diff.newFacts.size, settled = settled.size + diff.answers.size)
    }
}
