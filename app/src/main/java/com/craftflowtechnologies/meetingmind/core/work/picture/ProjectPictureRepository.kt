package com.craftflowtechnologies.meetingmind.core.work.picture

import org.json.JSONArray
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
    val unread: Int,
    val layout: PageLayout = PageLayout(),
    /** Notes the person marked as possibly out of date. */
    val old: Set<String> = emptySet(),
    /** The heading each note is put under, by note id. */
    val groups: Map<String, String> = emptyMap(),
    /** Web links kept on the project: name and address. */
    val links: List<Pair<String, String>> = emptyList(),
    /** Lists that fill themselves from the notes. */
    val trackers: List<Tracker> = emptyList()
) {
    /** Readings the trackers still have to do. */
    val untracked: Int get() = if (locked) 0 else trackers.sumOf { t -> notes.count { ProjectPictureRepository.readable(it) && t.read[it.id] != ProjectPictureRepository.hash(it) } }
}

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
        val old = strings(props.optJSONArray(OLD)).toSet()
        val sources = notes.mapNotNull { n -> stored[n.id]?.let { SourceNote(n.id, title(n), n.createdAt, KnowledgeJson.decode(it.json), n.id in old) } }
        val rows = rows(projectId)
        val news = ProjectNews.fromJson(props.optJSONObject(NEWS)?.toString())?.takeIf { n -> notes.any { it.id == n.noteId } }
        val picks = props.optJSONObject(PICKS)?.let { o -> o.keys().asSequence().associateWith { o.optString(it) } }.orEmpty()
        ProjectState(
            project, notes, rows,
            ProjectPicture.build(sources, rows, picks, news?.takeIf { !it.seen }, fixes(props)),
            news,
            locked = props.optBoolean("confidential"),
            unread = notes.count { readable(it) && stored[it.id]?.contentHash != hash(it) },
            layout = PageLayout.fromJson(props.optJSONObject(PageLayout.KEY)),
            old = old,
            groups = props.optJSONObject(GROUPS)?.let { o -> o.keys().asSequence().associateWith { o.optString(it) }.filterValues { it.isNotBlank() } }.orEmpty(),
            links = props.optJSONArray(LINKS)?.let { a -> (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { it.optString("name") to it.optString("url") } }.orEmpty(),
            trackers = Tracker.listFrom(props.optJSONArray(TRACKERS)).map { t -> t.keepOnly(notes.map { it.id }.toSet()) }
        )
    }

    /** [state] with the tables and code of the notes as parts too. Only the project's own page needs them. */
    suspend fun page(projectId: String): ProjectState? = withContext(Dispatchers.IO) {
        val s = state(projectId) ?: return@withContext null
        val titles = s.notes.associate { it.id to title(it) }
        val found = database.noteDao().tableAndCodeBlocks(s.notes.filter { it.workflow == null || !com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(it.workflow) }.map { it.id })
            .groupBy { it.noteId }.map { (id, blocks) -> NoteParts.of(id, titles[id].orEmpty(), blocks.sortedBy { it.position }.map { with(com.craftflowtechnologies.meetingmind.core.repository.NoteCodec) { it.toDomain() } }) }
        val tables = found.flatMap { it.first }.takeLast(NoteParts.MAX_EACH)
        val code = found.flatMap { it.second }.takeLast(NoteParts.MAX_EACH)
        val more = listOfNotNull(tables.takeIf { it.isNotEmpty() }?.let { PagePart.Tables(it) }, code.takeIf { it.isNotEmpty() }?.let { PagePart.Code(it) })
        s.copy(picture = s.picture.copy(parts = s.picture.parts + s.trackers.map { PagePart.Tracked(it) } + more))
    }

    /** Keeps how the person arranged the page. */
    suspend fun arrange(projectId: String, change: (PageLayout) -> PageLayout) = withContext(Dispatchers.IO) {
        edit(projectId) { props -> props.put(PageLayout.KEY, change(PageLayout.fromJson(props.optJSONObject(PageLayout.KEY))).toJson()) }
    }

    /** The page was on screen with [parts] on it. */
    suspend fun looked(projectId: String, parts: List<String>) = withContext(Dispatchers.IO) {
        val had = PageLayout.fromJson(props(database.notebookDao().getById(projectId)?.propertiesJson).optJSONObject(PageLayout.KEY))
        if (parts.isNotEmpty() && had.looked(parts) != had) arrange(projectId) { it.looked(parts) }
    }

    /** The person's own value for a fact, which stands until a later note says otherwise. */
    suspend fun setFact(projectId: String, label: String, value: String) = withContext(Dispatchers.IO) {
        val key = ProjectPicture.factKey(label)
        edit(projectId) { props ->
            val all = props.optJSONObject(FIXES) ?: JSONObject()
            all.put(key, JSONObject().put("label", label.trim()).put("value", value.trim()).put("at", clock()))
            props.put(FIXES, all)
            // The new word on it settles an earlier choice too.
            props.optJSONObject(PICKS)?.let { it.remove(key); it.remove(ProjectPicture.seenKey(key)) }
        }
    }

    suspend fun clearFact(projectId: String, key: String) = withContext(Dispatchers.IO) { edit(projectId) { it.optJSONObject(FIXES)?.remove(key) } }

    /** What the person settled about a fact, as it is stored: a choice, a value of their own, or neither. */
    suspend fun settledOf(projectId: String, key: String): String = withContext(Dispatchers.IO) {
        val props = props(database.notebookDao().getById(projectId)?.propertiesJson)
        JSONObject().putOpt("pick", props.optJSONObject(PICKS)?.opt(key)).putOpt("count", props.optJSONObject(PICKS)?.opt(ProjectPicture.seenKey(key)))
            .putOpt("fix", props.optJSONObject(FIXES)?.optJSONObject(key)).toString()
    }

    /** Puts back what [settledOf] gave. */
    suspend fun restoreSettled(projectId: String, key: String, was: String?) = withContext(Dispatchers.IO) {
        val o = props(was)
        edit(projectId) { props ->
            val picks = props.optJSONObject(PICKS) ?: JSONObject()
            picks.remove(key); picks.remove(ProjectPicture.seenKey(key))
            o.opt("pick")?.let { picks.put(key, it) }
            o.opt("count")?.let { picks.put(ProjectPicture.seenKey(key), it) }
            props.put(PICKS, picks)
            val fixes = props.optJSONObject(FIXES) ?: JSONObject()
            fixes.remove(key)
            o.optJSONObject("fix")?.let { fixes.put(key, it) }
            props.put(FIXES, fixes)
        }
    }

    suspend fun setOld(projectId: String, noteId: String, old: Boolean) = withContext(Dispatchers.IO) {
        edit(projectId) { props -> props.put(OLD, JSONArray(strings(props.optJSONArray(OLD)).filter { it != noteId } + listOfNotNull(noteId.takeIf { old }))) }
    }

    /** Puts a note under a heading on the project's page; a blank one takes it out. */
    suspend fun setGroup(projectId: String, noteId: String, heading: String?) = withContext(Dispatchers.IO) {
        edit(projectId) { props ->
            val all = props.optJSONObject(GROUPS) ?: JSONObject()
            if (heading.isNullOrBlank()) all.remove(noteId) else all.put(noteId, heading.trim().take(60))
            props.put(GROUPS, all)
        }
    }

    suspend fun setLinks(projectId: String, links: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        edit(projectId) { it.put(LINKS, JSONArray(links.map { (name, url) -> JSONObject().put("name", name).put("url", url) })) }
    }

    /** When it starts and ends (yyyy-MM-dd, or blank) and any details of the person's own, by name. */
    suspend fun setDetails(projectId: String, start: String, end: String, details: List<Pair<String, String>>) = withContext(Dispatchers.IO) {
        edit(projectId) { o ->
            if (start.isBlank()) o.remove("start") else o.put("start", start)
            if (end.isBlank()) o.remove("end") else o.put("end", end)
            if (details.isEmpty()) o.remove("custom") else o.put("custom", JSONObject().apply { details.forEach { (k, v) -> put(k, v) } })
        }
    }

    /** Who the project is for: an organisation in the people list, or nobody. */
    suspend fun setClient(projectId: String, orgId: String?) = withContext(Dispatchers.IO) {
        edit(projectId) { if (orgId == null) it.remove("orgId") else it.put("orgId", orgId) }
    }

    /**
     * Reads the notes that are new or changed. Nothing is sent for a locked project or a private
     * note, and with no cloud [model] nothing is read at all: there is no on-phone version.
     */
    suspend fun refresh(projectId: String, model: LanguageModel?): ReadOutcome = reading.withLock {
        withContext(Dispatchers.IO) {
            val state = state(projectId) ?: return@withContext ReadOutcome.FAILED
            if (state.locked) return@withContext ReadOutcome.LOCKED
            if (state.unread == 0 && state.untracked == 0) return@withContext ReadOutcome.UP_TO_DATE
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
            val (tracked, left) = track(state, model)
            read += tracked
            missed += left
            when {
                read == 0 -> ReadOutcome.FAILED
                missed > 0 || state.unread + state.untracked > read -> ReadOutcome.PARTLY
                else -> ReadOutcome.READ
            }
        }
    }

    /** Looks through notes for the trackers, newest first. Returns how many readings were done and how many failed. */
    private suspend fun track(state: ProjectState, model: LanguageModel): Pair<Int, Int> {
        var done = 0
        var failed = 0
        for (t in state.trackers) {
            var tracker = t
            for (note in state.notes.filter { readable(it) && t.read[it.id] != hash(it) }.sortedBy { it.createdAt }.take(MAX_PER_REFRESH)) {
                val found = TrackerReader.read(tracker, title(note), note.plainText, model)
                if (found == null) { failed++; continue }
                tracker = tracker.withNote(note.id, hash(note), found)
                done++
                // Saved note by note, onto what is stored now: the person may have changed the list meanwhile.
                editTracker(state.project.id, t.id) { it.withNote(note.id, hash(note), found) }
            }
        }
        return done to failed
    }

    /** Starts keeping track of something. Its list fills at the next reading. Null when there are too many already. */
    suspend fun startTracker(projectId: String, what: String, columns: List<String> = emptyList()): Tracker? = withContext(Dispatchers.IO) {
        val new = Tracker("t" + java.util.UUID.randomUUID().toString().take(8), what.trim().take(120), columns.map { it.trim().take(30) }.filter { it.isNotEmpty() }.take(Tracker.MAX_COLUMNS))
        var made = false
        edit(projectId) { props ->
            val all = Tracker.listFrom(props.optJSONArray(TRACKERS))
            if (all.size < Tracker.MAX_PER_PROJECT) { made = true; props.put(TRACKERS, JSONArray((all + new).map { it.toJson() })) }
        }
        new.takeIf { made }
    }

    suspend fun editTracker(projectId: String, id: String, change: (Tracker) -> Tracker) = withContext(Dispatchers.IO) {
        edit(projectId) { props -> props.put(TRACKERS, JSONArray(Tracker.listFrom(props.optJSONArray(TRACKERS)).map { (if (it.id == id) change(it) else it).toJson() })) }
    }

    suspend fun stopTracker(projectId: String, id: String) = withContext(Dispatchers.IO) {
        edit(projectId) { props -> props.put(TRACKERS, JSONArray(Tracker.listFrom(props.optJSONArray(TRACKERS)).filter { it.id != id }.map { it.toJson() })) }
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
            PictureRow(t.id, RowKind.TASK, t.title, done = t.doneAt != null, dueAt = t.dueAt, owner = if (t.waitingOn) t.personId?.let { people[it] } ?: "someone" else null, isTask = true, createdAt = t.createdAt, doneAt = t.doneAt)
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
                    ItemKind.RISK, ItemKind.CONSTRAINT, ItemKind.DEPENDENCY, ItemKind.OBJECTION, ItemKind.ASSUMPTION -> RowKind.RISK
                    ItemKind.REQUIREMENT -> RowKind.REQUIREMENT
                    ItemKind.METRIC -> return@mapNotNull null
                }
                PictureRow(item.id, kind, item.text, done = item.itemStatus.isEnd, dueAt = item.dueAt, owner = item.ownerPersonId?.let { people[it] }.takeIf { item.itemDirection != Direction.MINE },
                    toConfirm = kind == RowKind.DECISION && item.itemStatus == ItemStatus.PROPOSED,
                    createdAt = item.createdAt, doneAt = if (item.itemStatus.isEnd) item.closedAt ?: item.answeredAt ?: item.updatedAt else null)
            }
        return fromTasks + fromItems
    }

    companion object {
        const val NEWS = "townNews"
        const val PICKS = "factPicks"
        const val FIXES = "factFixes"
        const val OLD = "oldNotes"
        const val GROUPS = "noteGroups"
        const val LINKS = "links"
        const val TRACKERS = "trackers"
        const val MAX_PER_REFRESH = 8

        private fun props(json: String?): JSONObject = runCatching { JSONObject(json.orEmpty().ifBlank { "{}" }) }.getOrDefault(JSONObject())

        private fun strings(a: JSONArray?): List<String> = a?.let { (0 until it.length()).map { i -> it.optString(i) }.filter { s -> s.isNotBlank() } }.orEmpty()

        private fun fixes(props: JSONObject): Map<String, FactFix> = props.optJSONObject(FIXES)?.let { o ->
            o.keys().asSequence().toList().mapNotNull { key -> o.optJSONObject(key)?.let { key to FactFix(it.optString("label"), it.optString("value"), it.optLong("at")) } }.toMap()
        }.orEmpty()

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
                RowKind.REQUIREMENT -> "Needed"
            }
            lines += "$what: ${it.text}"
        }
        diff.newFacts.forEach { lines += "${it.label}: ${it.current.value}" }
        if (lines.isEmpty()) return null
        return ProjectNews(noteId, noteTitle, lines.take(ProjectNews.MAX_LINES), added = added.size + diff.newFacts.size, settled = settled.size + diff.answers.size)
    }
}
