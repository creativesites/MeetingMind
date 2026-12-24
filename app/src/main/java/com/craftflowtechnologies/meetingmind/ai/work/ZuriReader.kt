package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.ai.cloud.AiPurpose
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks
import com.craftflowtechnologies.meetingmind.core.agent.withSource
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.database.ZuriReadEntity
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import com.craftflowtechnologies.meetingmind.core.work.ZuriDials
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.util.UUID

/** What reading one note came to. */
enum class NoteReading {
    /** Read; anything new is in the project or waiting for a yes. */
    READ,
    /** Its words have not changed, or there is nothing in it to read. */
    NOTHING_NEW,
    /** Locked, private, or no longer in a project: never read. */
    NOT_READ,
    /** The cloud model can't be used right now; it is tried again later. */
    WAITING,
    FAILED
}

/**
 * Zuri reading a note by herself, next to what its project already holds (docs/planning/WORK_MASTER_PLAN, 2.2 and 2.3).
 *
 * What is new is added and marked New, with Undo; a new decision waits under "To confirm". What would change, close or
 * replace something the person has is never done: it is kept as a question ([ZuriAsks]). A locked project and a private
 * note are never sent. The note itself is never changed.
 */
class ZuriReader(
    private val database: MeetMindDatabase,
    private val notes: NoteRepository,
    private val models: WorkModels,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val onApplied: suspend () -> Unit = {}
) {
    private val validator = ChangeSetValidator(database)
    private val splitter = DropSplitter(validator, clock, zone)
    private val applier = ChangeApplier(database, notes, clock, onApplied = onApplied)
    private val pictures = ProjectPictureRepository(database, clock)

    /** Reads every note that is waiting and has been left alone for [quietMs]. Returns how many are still waiting. */
    suspend fun readWaiting(quietMs: Long = QUIET_MS, max: Int = MAX_PER_RUN): Int = withContext(Dispatchers.IO) {
        var left = 0
        for ((i, id) in database.zuriDao().unread().withIndex()) {
            val note = database.noteDao().getById(id) ?: continue
            if (i >= max || clock() - note.updatedAt < quietMs) { left++; continue }
            when (read(id)) {
                // Nothing else will be read either: stop asking.
                NoteReading.WAITING -> return@withContext database.zuriDao().unread().size
                NoteReading.FAILED -> left++
                else -> Unit
            }
        }
        left
    }

    /** The notes a project had before Zuri read on her own, when the person asks for them. */
    suspend fun readOlder(projectId: String): Int = withContext(Dispatchers.IO) {
        val ids = database.zuriDao().older(projectId)
        ids.takeWhile { read(it) != NoteReading.WAITING }.size
    }

    suspend fun read(noteId: String): NoteReading = lock.withLock {
        withContext(Dispatchers.IO + AiPurpose.NoteRead) { readNow(noteId) }
    }

    private suspend fun readNow(noteId: String): NoteReading {
        val note = database.noteDao().getById(noteId)?.takeIf { it.deletedAt == null && !it.isDraft && !it.isPrivate } ?: return NoteReading.NOT_READ
        val project = note.notebookId?.let { database.notebookDao().getById(it) }?.takeIf { it.kind == "PROJECT" && it.deletedAt == null } ?: return NoteReading.NOT_READ
        // The moment a project is unlocked its notes are read; until then nothing is recorded about them.
        if (KeepItMovingRules.isConfidentialProject(project.propertiesJson)) return NoteReading.NOT_READ
        val dao = database.zuriDao()
        val text = textOf(note)
        val had = dao.readOf(noteId)
        val hash = hashOf(note)
        val fresh = NewWords.fresh(text, had?.units.orEmpty())
        if (had?.hash == hash || text.trim().length < MIN_CHARS || (had?.hash != null && fresh.isEmpty())) {
            // Pinned, moved or reworded back to what was read: there is nothing to look at.
            dao.upsertRead(ZuriReadEntity(noteId, hash, NewWords.encode(NewWords.units(text)), note.updatedAt))
            return NoteReading.NOTHING_NEW
        }
        val model = models.route(sensitive = false).takeIf { it.cloud }?.model ?: return NoteReading.WAITING
        val before = pictures.state(project.id)
        val here = DropProject(project.id, project.name)
        val context = DropContexts.forProject(database, here, zone).let { c -> c.copy(notes = c.notes.filter { it.id != noteId }) }
        val result = splitter.split(text, listOf(here), emptySet(), model, context, ofNote = true, maxParts = MAX_PARTS)
        if (!result.usedModel || result.unreadParts > 0) {
            val tries = (had?.tries ?: 0) + 1
            // The words are marked as unread, so the next try looks at all of them again.
            val stop = tries >= ZuriReadEntity.MAX_TRIES
            dao.upsertRead(ZuriReadEntity(noteId, had?.hash, had?.units.orEmpty(), if (stop) note.updatedAt else note.updatedAt - 1, if (stop) ZuriReadEntity.FAILED else ZuriReadEntity.READ, tries))
            if (!result.usedModel) return NoteReading.FAILED
        }

        val pieces = result.set.changes.filter { NewWords.isNew(it, fresh) }.map { c -> inProject(c.withSource(c.source.copy(noteId = noteId)), project.id) }
        val sorted = sort(pieces, project.id, noteId)
        val dial = ZuriDials.of(project.propertiesJson)
        val adds = if (dial == ZuriDial.HANDLE) sorted.adds else emptyList()
        val title = ProjectPictureRepository.title(note)
        val made = if (adds.isEmpty()) null else applier.apply(ChangeSet("read_${UUID.randomUUID()}", title, adds, clock()), unasked = true)
        // A decision that replaces another is asked about together with the one it would replace.
        val newDecisions = made?.applied.orEmpty().filter { (it.change as? Change.CreateItem)?.kind == com.craftflowtechnologies.meetingmind.core.work.ItemKind.DECISION }
        val asks = (if (dial == ZuriDial.HANDLE) emptyList() else sorted.adds) + sorted.asks.map { ask ->
            if (ask is Change.SetItemStatus && ask.status == ItemStatus.SUPERSEDED && ask.supersededById == null) {
                val by = newDecisions.firstOrNull { it.change.source.label == ask.source.label } ?: newDecisions.singleOrNull()
                by?.let { ask.copy(supersededById = it.madeId) } ?: ask
            } else ask
        }
        ZuriAsks(database, applier, clock).keep(noteId, project.id, title, text, asks, result.question)

        if (result.unreadParts == 0) dao.upsertRead(ZuriReadEntity(noteId, hash, NewWords.encode(NewWords.units(text)), note.updatedAt))
        runCatching {
            pictures.refresh(project.id, model)
            before?.let { b -> pictures.noteChange(if (had?.hash == null) b.copy(notes = b.notes.filter { it.id != noteId }) else b) }
        }
        return NoteReading.READ
    }

    private class Sorted(val adds: List<Change>, val asks: List<Change>)

    /** Drops what the project already has or once had, and parts what only adds from what would change something. */
    private suspend fun sort(pieces: List<Change>, projectId: String, noteId: String): Sorted {
        val tasks = database.workDao().tasksEverIn(projectId)
        val items = database.itemDao().everIn(projectId)
        val adds = mutableListOf<Change>()
        val asks = mutableListOf<Change>()
        for (c in pieces) when (c) {
            is Change.CreateTask -> {
                val twin = tasks.filter { SameThing.same(it.title, c.title) }.maxByOrNull { if (it.deletedAt == null && it.doneAt == null) Long.MAX_VALUE else it.updatedAt }
                when {
                    adds.any { it is Change.CreateTask && SameThing.same(it.title, c.title) } -> Unit
                    twin == null -> adds += c
                    // It is there: only a new date is worth asking about.
                    twin.deletedAt == null && twin.doneAt == null ->
                        if (c.dueAt != null && twin.dueAt != null && dayOf(c.dueAt) != dayOf(twin.dueAt)) asks += Change.UpdateTask(c.id, c.label, c.source, twin.id, dueAt = c.dueAt)
                    // It was deleted, or finished a moment ago: it stays that way unless the person says so in another note.
                    twin.noteId == noteId || clock() - twin.updatedAt < SETTLED_MS -> Unit
                    twin.deletedAt != null -> asks += c
                    else -> adds += c
                }
            }
            is Change.CreateItem -> {
                val twin = items.filter { it.kind == c.kind.name && SameThing.same(it.text, c.text) }
                if (twin.isEmpty() && adds.none { it is Change.CreateItem && it.kind == c.kind && SameThing.same(it.text, c.text) }) adds += c
            }
            is Change.UpdateTask -> {
                val task = tasks.firstOrNull { it.id == c.taskId } ?: continue
                val moves = c.dueAt != null && (task.dueAt == null || dayOf(task.dueAt) != dayOf(c.dueAt))
                val renames = c.title != null && !SameThing.same(c.title, task.title)
                if (moves || renames || c.ownerPersonId != null && c.ownerPersonId != task.personId) asks += if (renames) c else c.copy(title = null)
            }
            is Change.CloseTasks -> c.taskIds.filter { id -> tasks.any { it.id == id && it.doneAt == null && it.deletedAt == null } }.forEachIndexed { i, id ->
                // One question for each, so one can be yes and another no.
                asks += c.copy(id = if (i == 0) c.id else "${c.id}_$i", taskIds = listOf(id))
            }
            is Change.SetItemStatus -> if (items.any { it.id == c.itemId && it.deletedAt == null && it.itemStatus != c.status && c.status in ItemStatus.allowedFor(it.itemKind) }) asks += c
            is Change.UpdateItem -> asks += c
            else -> Unit
        }
        return Sorted(adds, asks.distinctBy { ZuriAsks.target(it) })
    }

    private fun inProject(c: Change, projectId: String): Change = when (c) {
        is Change.CreateTask -> c.copy(projectId = projectId)
        is Change.CreateItem -> c.copy(projectId = projectId)
        else -> c
    }

    private fun dayOf(at: Long) = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

    companion object {
        /** A note is read a little after the person stops writing in it. */
        const val QUIET_MS = 60_000L
        const val MAX_PER_RUN = 25
        const val MIN_CHARS = 12
        const val MAX_PARTS = 40
        const val SETTLED_MS = 7 * 86_400_000L
        private val lock = Mutex()

        /** The title belongs to the note: "Call Ann" is often only there. */
        fun textOf(note: NoteEntity): String {
            val title = note.title.trim()
            return if (title.isEmpty() || note.plainText.trimStart().startsWith(title)) note.plainText else "$title\n${note.plainText}"
        }

        fun hashOf(note: NoteEntity): String = textOf(note).let { "${it.length}:${it.hashCode()}" }

        /** Marks a note as read, words and all: used for what was already sorted another way, such as a paste. */
        suspend fun markRead(database: MeetMindDatabase, noteId: String) {
            val note = database.noteDao().getById(noteId) ?: return
            database.zuriDao().upsertRead(ZuriReadEntity(noteId, hashOf(note), NewWords.encode(NewWords.units(textOf(note))), note.updatedAt))
        }
    }
}
