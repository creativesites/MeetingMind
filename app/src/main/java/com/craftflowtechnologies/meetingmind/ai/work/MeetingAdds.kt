package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.SpeakerNames
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import com.craftflowtechnologies.meetingmind.core.work.ZuriDials
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * What a meeting brought, put in its project as soon as the meeting is ready: marked New, with Undo, and still checked
 * in the wrap-up. Something nobody was clearly named for waits there instead. Uses no AI: the findings are already made.
 */
class MeetingAdds(private val database: MeetMindDatabase, private val applier: ChangeApplier, private val clock: () -> Long = System::currentTimeMillis) {

    /** Returns how many things were added. */
    suspend fun add(meetingId: String): Int = withContext(Dispatchers.IO) {
        val meeting = database.meetingDao().getMeetingById(meetingId)?.takeIf { it.reviewedAt == null } ?: return@withContext 0
        val note = meeting.noteId?.let { database.noteDao().getById(it) } ?: return@withContext 0
        val project = note.notebookId?.let { database.notebookDao().getById(it) }?.takeIf { it.kind == "PROJECT" && it.deletedAt == null } ?: return@withContext 0
        if (KeepItMovingRules.isConfidentialProject(project.propertiesJson) || ZuriDials.of(project.propertiesJson) != ZuriDial.HANDLE) return@withContext 0
        val tasks = database.workDao().tasksEverIn(project.id)
        val items = database.itemDao().everIn(project.id)
        val changes = WorkRepository(database).findings(meetingId)
            .filter { f -> f.taskId == null && tasks.none { it.sourceItemId == f.id } && items.none { it.sourceFindingId == f.id } }
            .mapNotNull { f -> change(f, meetingId, note.id, project.id) }
            .filter { c ->
                when (c) {
                    is Change.CreateTask -> tasks.none { SameThing.same(it.title, c.title) }
                    is Change.CreateItem -> items.none { it.kind == c.kind.name && SameThing.same(it.text, c.text) }
                    else -> false
                }
            }
        if (changes.isEmpty()) return@withContext 0
        val done = applier.apply(ChangeSet("meeting_${UUID.randomUUID()}", meeting.title, changes, clock()), unasked = true)
        // Tied to what was found, so the wrap-up shows them as already there and does not add them twice.
        done.applied.forEach { a ->
            val made = a.madeId ?: return@forEach
            if (a.change is Change.CreateTask) {
                database.taskDao().getById(made)?.let { database.taskDao().upsert(it.copy(sourceItemId = a.change.id)) }
                database.itemDao().commitmentsForTask(made).firstOrNull()?.let { database.itemDao().update(it.copy(sourceFindingId = a.change.id)) }
            } else database.itemDao().getById(made)?.let { database.itemDao().update(it.copy(sourceFindingId = a.change.id)) }
        }
        done.applied.size
    }

    /** The change's id is the finding's own. Null when it has to wait for the wrap-up. */
    private fun change(f: Finding, meetingId: String, noteId: String, projectId: String): Change? {
        val source = ChangeSource(label = f.text, noteId = noteId, meetingId = meetingId, startMs = f.startMs)
        return when (f.kind) {
            FindingKind.ACTION, FindingKind.FOLLOW_UP -> {
                val name = f.ownerName?.takeIf { it.isNotBlank() && !SpeakerNames.isGenericLabel(it) }
                if (!f.ownerIsSelf && name == null) null
                else Change.CreateTask(f.id, f.text, source, title = f.text, projectId = projectId, ownerName = if (f.ownerIsSelf) null else name, dueAt = f.dueAt)
            }
            FindingKind.DECISION -> Change.CreateItem(f.id, f.text, source, kind = ItemKind.DECISION, text = f.text, projectId = projectId)
            FindingKind.QUESTION -> Change.CreateItem(f.id, f.text, source, kind = ItemKind.QUESTION, text = f.text, projectId = projectId)
        }
    }
}
