package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.ZuriReadEntity
import com.craftflowtechnologies.meetingmind.core.work.AfterStep
import com.craftflowtechnologies.meetingmind.core.work.Channel
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.core.work.FollowUpLine
import com.craftflowtechnologies.meetingmind.core.work.FollowUpWriter
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/**
 * The steps the person chose to have done after each kind of meeting: minutes, a follow-up to send, a reminder. Nothing
 * runs until they choose. What it makes is new, marked New, and can be undone; nothing is sent to anyone.
 */
class AfterMeeting(private val database: MeetMindDatabase, private val applier: ChangeApplier, private val zone: ZoneId = ZoneId.systemDefault(), private val clock: () -> Long = System::currentTimeMillis) {

    suspend fun run(meetingId: String, settings: WorkSettings): Int = withContext(Dispatchers.IO) {
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return@withContext 0
        val steps = settings.afterMeeting[meeting.recordingType].orEmpty()
        val batch = "after_$meetingId"
        // Once for each meeting, however often it is read again, and not again after an Undo.
        if (steps.isEmpty() || database.zuriDao().readOf(batch) != null) return@withContext 0
        val note = meeting.noteId?.let { database.noteDao().getById(it) }
        val project = note?.notebookId?.let { database.notebookDao().getById(it) }?.takeIf { it.kind == "PROJECT" && it.deletedAt == null }
        val found = WorkRepository(database).findings(meetingId)
        if (found.isEmpty()) return@withContext 0
        val title = meeting.title.ifBlank { "Meeting" }
        val source = ChangeSource(label = title, noteId = note?.id, meetingId = meetingId)
        val day = Instant.ofEpochMilli(meeting.createdAt).atZone(zone).format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault()))
        val changes = steps.sorted().map { step ->
            when (step) {
                AfterStep.MINUTES -> Change.CreateNote("minutes", "Minutes: $title", source, title = "Minutes: $title", markdown = minutes(day, found), projectId = project?.id)
                AfterStep.FOLLOW_UP -> Change.CreateNote("follow_up", "Follow-up: $title", source, title = "Follow-up: $title", markdown = followUp(title, meeting.createdAt, found, settings), projectId = project?.id)
                AfterStep.REMINDER -> Change.CreateTask(
                    "reminder", "Check what came out of $title", source, title = "Check what came out of $title", projectId = project?.id,
                    dueAt = Instant.ofEpochMilli(clock()).atZone(zone).with(TemporalAdjusters.next(DayOfWeek.FRIDAY)).toLocalDate().atTime(16, 0).atZone(zone).toInstant().toEpochMilli()
                )
            }
        }
        val done = applier.apply(ChangeSet(batch, title, changes, clock()), unasked = true)
        if (done.applied.isNotEmpty()) database.zuriDao().upsertRead(ZuriReadEntity(batch, "done", "", clock()))
        // Made from what the meeting already gave, so reading them would only find the same things again.
        done.applied.filter { it.change is Change.CreateNote }.mapNotNull { it.madeId }.mapNotNull { database.noteDao().getById(it) }.forEach { n ->
            database.zuriDao().upsertRead(ZuriReadEntity(n.id, "made", NewWords.encode(NewWords.units(n.plainText)), n.updatedAt))
        }
        done.applied.size
    }

    private fun line(f: Finding) = FollowUpLine(f.text, f.ownerName, f.dueAt, f.dueText)
    private fun tasks(found: List<Finding>) = found.filter { it.kind == FindingKind.ACTION || it.kind == FindingKind.FOLLOW_UP }

    private fun minutes(day: String, found: List<Finding>) = buildString {
        append(day).append("\n")
        fun section(title: String, lines: List<String>) { if (lines.isNotEmpty()) { append("\n## ").append(title).append("\n"); lines.forEach { append("- ").append(it).append("\n") } } }
        section("Decided", found.filter { it.kind == FindingKind.DECISION }.map { it.text })
        section("Actions", tasks(found).map { f -> f.text + listOfNotNull(if (f.ownerIsSelf) "me" else f.ownerName, f.dueText).joinToString(", ").let { if (it.isBlank()) "" else " ($it)" } })
        section("Open questions", found.filter { it.kind == FindingKind.QUESTION }.map { it.text })
    }

    private fun followUp(title: String, at: Long, found: List<Finding>, settings: WorkSettings): String {
        val message = FollowUpWriter.compose(
            FollowUpWriter.Input(
                title, at, emptyList(), found.filter { it.kind == FindingKind.DECISION }.map(::line),
                tasks(found).filter { it.ownerIsSelf }.map(::line), tasks(found).filter { !it.ownerIsSelf }.map(::line), found.filter { it.kind == FindingKind.QUESTION }.map(::line), null, settings
            ), Channel.EMAIL, clock()
        )
        return "Not sent. Send it from the wrap-up, or copy it from here.\n\n${message.body}"
    }
}
