package com.craftflowtechnologies.meetingmind.feature.work.room

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.agent.WorkAppliers
import com.craftflowtechnologies.meetingmind.core.agent.ZuriAsks
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.MeetingRow
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import kotlinx.coroutines.flow.first

/** What needs the person today, read once. The morning notification and the Today page give the same number because both use it. */
object TodayNeeds {
    suspend fun load(context: Context, now: Long = System.currentTimeMillis()): List<Need> {
        val database = MeetMindDatabase.getInstance(context)
        val work = WorkRepository(database)
        val pictures = ProjectPictureRepository(database)
        val tasks = work.observeTasks().first()
        val states = pictures.projects().mapNotNull { pictures.state(it.id) }
        return RoomRules.needs(
            states.map { s -> RoomRules.lineOf(s, now) to clashes(s) },
            mine(tasks, work.observeCommitments(Direction.MINE).first()), work.observeCommitments(Direction.THEIRS).first(),
            work.observeToReview().first().map(::wrapUp), now, ZuriAsks(database, WorkAppliers.of(context)).waiting(),
            failed(work.observeFailed().first()), questions(database.itemDao().observeQuestions(50).first())
        )
    }

    /** What you owe: your tasks, and any promise you made that has no task of its own. */
    fun mine(tasks: List<WorkTask>, promises: List<WorkTask>): List<WorkTask> {
        val ids = tasks.map { it.id }.toSet()
        return tasks.filter { !it.waitingOn } + promises.filter { it.id !in ids }
    }

    fun wrapUp(m: MeetingRow) = RoomWrapUp(m.meetingId, m.title.ifBlank { "a recording" }, m.at)

    fun failed(rows: List<MeetingRow>): List<RoomWrapUp> =
        rows.filter { Workflows.space(it.type) == NotebookSpace.WORK || it.type.name == "GENERAL" || it.type.name == "CUSTOM" }.map(::wrapUp)

    fun questions(items: List<ItemEntity>): List<Pair<String, String>> = items.filter { it.status == "OPEN" && it.ownerPersonId == null }.map { it.id to it.text }

    fun clashes(s: com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState): List<String> =
        s.picture.facts.filter { it.disagrees }.map { f -> "${f.label}: " + f.values.joinToString(" or ") { it.value } }
}
