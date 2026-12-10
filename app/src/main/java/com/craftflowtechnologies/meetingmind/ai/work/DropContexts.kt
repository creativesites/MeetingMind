package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/** Builds what a paste is read against: the project in hand, and what is already in it. */
object DropContexts {
    const val MAX_NOTES = 20
    const val MAX_ITEMS = 40
    const val MAX_TASKS = 40
    const val EXCERPT = 160

    /**
     * The latest notes, the open items and the open tasks of [project]. Private notes and locked
     * journal pages are left out. The caller never passes a confidential project.
     */
    suspend fun forProject(database: MeetMindDatabase, project: DropProject, zone: ZoneId = ZoneId.systemDefault()): DropContext = withContext(Dispatchers.IO) {
        val notes = database.workDao().noteIdsInProject(project.id).mapNotNull { database.noteDao().getById(it) }
            .filter { !it.isPrivate && it.deletedAt == null }
            .sortedByDescending { it.updatedAt }.take(MAX_NOTES)
            .map { DropNote(it.id, it.title.ifBlank { "Untitled" }, it.plainText.replace('\n', ' ').trim().take(EXCERPT)) }
        val items = database.itemDao().allLive()
            .filter { it.projectId == project.id && !it.itemStatus.isEnd }
            .sortedByDescending { it.updatedAt }.take(MAX_ITEMS)
            .map { DropItem(it.id, it.kind, it.status, it.text.take(240)) }
        val people = database.workDao().allPeople().associate { it.id to it.name }
        val tasks = database.taskDao().getOpen()
            .filter { it.deletedAt == null && it.listId == project.id }.take(MAX_TASKS)
            .map { t -> DropTask(t.id, t.title.take(160), t.personId?.let { people[it] }, t.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toString() }) }
        DropContext(project.id, project.name, notes, items, tasks)
    }
}
