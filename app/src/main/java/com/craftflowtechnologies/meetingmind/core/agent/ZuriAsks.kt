package com.craftflowtechnologies.meetingmind.core.agent

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.ZuriBatchEntity
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.core.work.picture.KnowledgeJson.norm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

/**
 * One thing Zuri asks before touching what is there. [title] is the question, [detail] the old and new or the reason,
 * [line] the words it came from. [changeId] is null for a question of Zuri's own, which only the person can answer.
 */
data class ZuriAsk(
    val batchId: String,
    val changeId: String?,
    val projectId: String?,
    val noteId: String?,
    val title: String,
    val detail: String?,
    val line: String?,
    val yes: String,
    val no: String,
    val at: Long
) {
    val key: String get() = "$batchId:${changeId ?: "q"}"
}

/** The questions that wait for the person: kept, answered with a yes (applied, with Undo) or a no (never asked again). */
class ZuriAsks(
    private val database: MeetMindDatabase,
    private val applier: ChangeApplier,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: ZoneId = ZoneId.systemDefault()
) {
    private val dao = database.zuriDao()

    /**
     * Keeps what one reading of a note asks. Earlier questions from the same note stay only while the line they rest on
     * is still in it, and a new question about the same thing takes the place of the old one.
     */
    suspend fun keep(noteId: String?, projectId: String, title: String, noteText: String, asks: List<Change>, question: String?) = withContext(Dispatchers.IO) {
        val now = clock()
        val before = noteId?.let { dao.fromNote(it) }.orEmpty().filter { it.state == ASKING }
        val words = norm(noteText)
        val fresh = asks.map(::target).toSet()
        val still = before.flatMap { read(it).changes }.filter { norm(it.source.label) in words && target(it) !in fresh }
        before.forEach { dao.setBatchState(it.id, STALE, now) }
        val all = (still + asks).map { it.withId("chg_${UUID.randomUUID()}") }
        if (all.isNotEmpty()) dao.upsertBatch(batch(projectId, noteId, title, all, now))
        if (!question.isNullOrBlank()) dao.upsertBatch(batch(projectId, noteId, question.trim(), emptyList(), now))
    }

    private fun batch(projectId: String, noteId: String?, title: String, changes: List<Change>, now: Long): ZuriBatchEntity {
        val id = "ask_${UUID.randomUUID()}"
        return ZuriBatchEntity(id, title, ASKING, projectId, noteId, ChangeSetJson.toJson(ChangeSet(id, title, changes, now)), createdAt = now, updatedAt = now)
    }

    fun observe(): Flow<List<ZuriAsk>> = dao.observeAsking().map { list -> list.flatMap { asksOf(it) } }

    suspend fun waiting(projectId: String? = null): List<ZuriAsk> = withContext(Dispatchers.IO) {
        dao.asking().filter { projectId == null || it.projectId == projectId }.flatMap { asksOf(it) }
    }

    private suspend fun asksOf(batch: ZuriBatchEntity): List<ZuriAsk> {
        // A project in the Trash or put away asks nothing.
        val project = batch.projectId?.let { database.notebookDao().getById(it) }
        if (batch.projectId != null && (project == null || project.deletedAt != null || project.archivedAt != null)) return emptyList()
        val changes = read(batch).changes
        if (changes.isEmpty()) return listOf(ZuriAsk(batch.id, null, batch.projectId, batch.noteId, batch.title, null, null, "Answer", "Never mind", batch.createdAt))
        return changes.mapNotNull { words(it, batch) }
    }

    private suspend fun words(c: Change, b: ZuriBatchEntity): ZuriAsk? {
        fun ask(title: String, detail: String? = null, yes: String = "Yes", no: String = "No") =
            ZuriAsk(b.id, c.id, b.projectId, b.noteId, title, detail?.takeIf { it.isNotBlank() }, c.source.label.takeIf { it.isNotBlank() }, yes, no, b.createdAt)
        return when (c) {
            is Change.CloseTasks -> database.taskDao().getById(c.taskIds.first())?.takeIf { it.deletedAt == null && it.doneAt == null }?.let { ask("Is “${it.title}” done?", yes = "Yes, it's done", no = "Not yet") }
            is Change.UpdateTask -> {
                val task = database.taskDao().getById(c.taskId)?.takeIf { it.deletedAt == null && it.doneAt == null } ?: return null
                val owner = c.ownerPersonId?.let { database.peopleDao().getById(it)?.name }
                when {
                    c.dueAt != null -> ask("Move “${task.title}” to ${day(c.dueAt)}?", task.dueAt?.let { "It is ${day(it)} now." } ?: "It has no date now.", "Move it", "Keep it")
                    owner != null -> ask("Is “${task.title}” now $owner's?", yes = "Yes", no = "No")
                    c.title != null -> ask("Rename “${task.title}”?", "To “${c.title}”", "Rename", "Keep it")
                    else -> null
                }
            }
            is Change.SetItemStatus -> {
                val item = database.itemDao().getById(c.itemId)?.takeIf { it.deletedAt == null && it.itemStatus != c.status } ?: return null
                val by = c.supersededById?.let { database.itemDao().getById(it)?.takeIf { i -> i.deletedAt == null }?.text }
                when (c.status) {
                    ItemStatus.ANSWERED -> ask("Does this answer “${item.text}”?", c.reason, "Yes, answered", "Not yet")
                    ItemStatus.SUPERSEDED -> ask("Has this decision changed?", "Was: ${item.text}" + (by ?: c.reason.takeIf { it.isNotBlank() })?.let { "\nNow: $it" }.orEmpty(), "Yes, replace it", "Keep both")
                    ItemStatus.REVERSED -> ask("Is this no longer decided?", item.text, "Yes, drop it", "It stands")
                    ItemStatus.CLOSED -> ask("Is this no longer a risk?", item.text, "Yes, it's gone", "Still a risk")
                    ItemStatus.COMPLETED -> ask("Is this done?", item.text, "Yes, it's done", "Not yet")
                    else -> ask("Mark this ${c.status.name.lowercase()}?", item.text)
                }
            }
            is Change.UpdateItem -> {
                val item = database.itemDao().getById(c.itemId)?.takeIf { it.deletedAt == null } ?: return null
                ask("Change this?", "Was: ${item.text}" + c.text?.let { "\nNow: $it" }.orEmpty(), "Change it", "Keep it")
            }
            is Change.CreateTask -> ask("Add the task “${c.title}”?", listOfNotNull(c.ownerName, c.dueAt?.let(::day)).joinToString(" · "), "Add it", "No")
            is Change.CreateItem -> ask(
                when (c.kind) { ItemKind.DECISION -> "Was this decided?"; ItemKind.QUESTION -> "Is this an open question?"; ItemKind.RISK -> "Is this a risk?"; else -> "Keep this?" },
                c.text, "Yes, add it", "No"
            )
            is Change.CreateNote -> ask("Add the note “${c.title}”?", yes = "Add it")
            else -> ask(c.label)
        }
    }

    /** The person said yes. Applied as theirs, so nothing is marked New; the returned set can be undone. Null when it no longer applies. */
    suspend fun yes(ask: ZuriAsk): AppliedChangeSet? = withContext(Dispatchers.IO) {
        val batch = dao.batch(ask.batchId)?.takeIf { it.state == ASKING } ?: return@withContext null
        val change = read(batch).changes.firstOrNull { it.id == ask.changeId }
        settle(batch, ask.changeId)
        if (change == null) return@withContext null
        val newer = (change as? Change.SetItemStatus)?.supersededById?.let { database.itemDao().getById(it) }?.takeIf { it.itemStatus == ItemStatus.PROPOSED }
        // Agreeing that it changed is agreeing to what it changed to.
        val confirm = newer?.let { Change.SetItemStatus("${change.id}_new", "Confirm the new decision", change.source, it.id, ItemStatus.ACTIVE, "Confirmed") }
        applier.apply(ChangeSet("yes_${UUID.randomUUID()}", ask.title, listOfNotNull(change, confirm), clock())).takeIf { it.applied.isNotEmpty() }
    }

    /** The person said no. The question is not asked again from the same words. */
    suspend fun no(ask: ZuriAsk) = withContext(Dispatchers.IO) { dao.batch(ask.batchId)?.takeIf { it.state == ASKING }?.let { settle(it, ask.changeId) }; Unit }

    private suspend fun settle(batch: ZuriBatchEntity, changeId: String?) {
        val set = read(batch)
        val rest = if (changeId == null) emptyList() else set.changes.filter { it.id != changeId }
        if (rest.isEmpty()) dao.setBatchState(batch.id, SETTLED, clock())
        else dao.upsertBatch(batch.copy(changesJson = ChangeSetJson.toJson(set.copy(changes = rest)), updatedAt = clock()))
    }

    private fun read(batch: ZuriBatchEntity): ChangeSet = ChangeSetJson.parse(batch.changesJson, batch.createdAt)

    private fun day(at: Long) = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(at).atZone(zone))

    companion object {
        const val ASKING = "ASKING"
        const val SETTLED = "SETTLED"
        const val STALE = "STALE"

        /** What a change is about, so two questions about one thing are one question. */
        fun target(c: Change): String = when (c) {
            is Change.UpdateTask -> "update:${c.taskId}"
            is Change.CloseTasks -> "close:${c.taskIds.sorted().joinToString()}"
            is Change.SetItemStatus -> "status:${c.itemId}"
            is Change.UpdateItem -> "item:${c.itemId}"
            is Change.CreateTask -> "task:${norm(c.title)}"
            is Change.CreateItem -> "new:${c.kind}:${norm(c.text)}"
            else -> c.id
        }
    }
}
