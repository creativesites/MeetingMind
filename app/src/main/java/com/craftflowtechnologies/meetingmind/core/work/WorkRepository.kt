package com.craftflowtechnologies.meetingmind.core.work

import androidx.room.withTransaction
import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import com.craftflowtechnologies.meetingmind.core.database.FindingRow
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.database.ItemLinkEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.database.ProjectItemCounts
import com.craftflowtechnologies.meetingmind.core.database.TaskEntity
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.notes.Cursor
import com.craftflowtechnologies.meetingmind.core.scripture.BibleStore
import com.craftflowtechnologies.meetingmind.core.tasks.TaskKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/** A recording waiting for its Wrap-up, or for its follow-up to be sent. */
data class MeetingRow(val meetingId: String, val noteId: String?, val title: String, val at: Long, val durationMs: Long, val type: RecordingType)

/** A queued recording is only "stuck" (and shown under Needs you) after it has waited this long. */
const val QUEUED_STALE_MS = 30 * 60_000L

/**
 * Whether a recording needs the person under Needs you: its processing failed (ERROR), a local model must be
 * installed (MODEL_REQUIRED), or it has been QUEUED since before [now] minus [QUEUED_STALE_MS]. Mirrors the
 * predicate in [WorkDao.observeFailed]; the audio is kept in every case.
 */
fun needsRecovery(status: String, updatedAt: Long, now: Long): Boolean = when (status) {
    "ERROR", "MODEL_REQUIRED" -> true
    "QUEUED" -> updatedAt < now - QUEUED_STALE_MS
    else -> false
}

/** Work notes list order (WORK_UX §2.2). */
enum class WorkNoteSort { RECENT, MEETING_DATE, TITLE }

/** "Meetings" = notes made from a work recording type; "My notes" = everything else in the Work scope. */
enum class WorkNoteKind { ANY, MEETINGS, MY_NOTES }

/** Optional filters for [WorkRepository.workNotesPage]; defaults mean "no filter". [createdSince] is e.g. start of this week. */
data class WorkNoteFilters(
    val kind: WorkNoteKind = WorkNoteKind.ANY,
    val hasOpenTasks: Boolean = false,
    val hasRecording: Boolean = false,
    val notebookId: String? = null,
    val createdSince: Long? = null
)

/** A work task, with its owner's name as it is now. */
data class WorkTask(
    val id: String,
    val title: String,
    val dueAt: Long?,
    val doneAt: Long?,
    val waitingOn: Boolean,
    val ownerName: String?,
    val personId: String?,
    val meetingId: String?,
    val noteId: String?,
    val startMs: Long?,
    val kind: TaskKind,
    /** When it was started, for the board's Doing column. */
    val startedAt: Long? = null
) {
    val done get() = doneAt != null
    val doing get() = !done && startedAt != null
    fun isOverdue(now: Long) = !done && dueAt != null && dueAt < DueDates.startOfDay(now)
}

/**
 * The Work space's reads and writes (docs/PLAN_PROFESSIONAL.md §5). Findings come from a
 * recording's action items, follow-ups, decisions and questions; confirming them in the Wrap-up
 * turns actions into the app's own tasks, owned by you or by someone you're waiting on.
 */
/** Home and the Work space never show more than a few open tasks; this bounds what they observe. */
const val OPEN_TASK_LIMIT = 200

/** Beside a note in the Work list: [transcript] is "READY", "PROCESSING" or "ERROR" (null with no recording). */
data class NoteIndicators(val hasRecording: Boolean, val transcript: String?, val openTasks: Int)

const val SEARCH_MAX_RESULTS = 200
private const val HIGH_ID = "\uFFFF"

class WorkRepository(internal val database: MeetMindDatabase) {
    private val work = database.workDao()

    fun isWork(type: String?): Boolean = type?.let { t -> runCatching { Workflows.space(RecordingType.valueOf(t)) == NotebookSpace.WORK }.getOrDefault(false) } ?: false

    // ---------------------------------------------------------------- recordings

    private fun MeetingEntity.row() = MeetingRow(id, noteId, title, createdAt, durationMs, runCatching { RecordingType.valueOf(recordingType) }.getOrDefault(RecordingType.GENERAL))

    /** Work recordings with findings nobody has reviewed yet (Home and Work → To review). */
    fun observeToReview(): Flow<List<MeetingRow>> = work.observeUnreviewed().map { list ->
        withContext(Dispatchers.IO) {
            list.filter { isWork(it.recordingType) || it.recordingType == "GENERAL" || it.recordingType == "CUSTOM" }.filter { hasFindings(it.id) }.map { it.row() }
        }
    }

    /**
     * Recordings that need the person (see [WorkDao.observeFailed] and [needsRecovery]). Shown under Needs you:
     * Try again or Open. A queued recording counts once it has waited [QUEUED_STALE_MS].
     */
    fun observeFailed(): Flow<List<MeetingRow>> = work.observeFailed(System.currentTimeMillis() - QUEUED_STALE_MS).map { list ->
        withContext(Dispatchers.IO) { list.map { it.row() } }
    }

    fun observeRecentWork(limit: Int = 12): Flow<List<MeetingRow>> = work.observeByTypes(WorkTypeNames, limit).map { l -> l.map { it.row() } }

    private suspend fun hasFindings(meetingId: String): Boolean =
        database.actionItemDao().getActionItemsForMeetingDirect(meetingId).isNotEmpty() ||
            database.decisionDao().getDecisionsForMeetingDirect(meetingId).isNotEmpty() ||
            database.questionDao().getQuestionsForMeetingDirect(meetingId).isNotEmpty() ||
            work.followUpsFor(meetingId).isNotEmpty()

    /** Whether a finished recording opens its Wrap-up: work, with findings, not reviewed (§4.3). */
    suspend fun wantsWrapUp(meetingId: String): Boolean = withContext(Dispatchers.IO) {
        val m = database.meetingDao().getMeetingById(meetingId) ?: return@withContext false
        (isWork(m.recordingType) || m.recordingType == "GENERAL" || m.recordingType == "CUSTOM") && m.reviewedAt == null && hasFindings(meetingId)
    }

    // ---------------------------------------------------------------- findings

    /** Everything a recording found, with owners read through their speakers (names are dynamic). */
    suspend fun findings(meetingId: String): List<Finding> = withContext(Dispatchers.IO) {
        val speakers = database.speakerDao().getSpeakersForMeetingDirect(meetingId).associateBy { it.id }
        val selfId = work.self()?.id
        val starts = database.transcriptDao().getSegmentsForMeetingDirect(meetingId).associate { it.id to it.startMs }
        val tasks = work.tasksForMeeting(meetingId).associateBy { it.sourceItemId }
        val createdAt = database.meetingDao().getMeetingById(meetingId)?.createdAt ?: System.currentTimeMillis()
        fun start(ids: List<String>) = ids.firstNotNullOfOrNull { starts[it] }
        fun ownerName(sid: String?, stored: String?) = sid?.let { speakers[it] }?.let { it.customName.ifBlank { it.originalLabel } } ?: stored
        fun isSelf(sid: String?) = selfId != null && sid != null && speakers[sid]?.personId == selfId
        val out = mutableListOf<Finding>()
        database.actionItemDao().getActionItemsForMeetingDirect(meetingId).forEach { a ->
            val ids = idList(a.sourceSegmentIdsJson)
            out += Finding(a.id, meetingId, FindingKind.ACTION, a.task, a.assigneeSpeakerId, ownerName(a.assigneeSpeakerId, a.assigneeName),
                isSelf(a.assigneeSpeakerId), a.deadline, DueDates.parse(a.deadline, createdAt), a.confidence, ids, start(ids), taskId = tasks[a.id]?.id)
        }
        work.followUpsFor(meetingId).forEach { f ->
            val ids = idList(f.sourceSegmentIdsJson)
            out += Finding(f.id, meetingId, FindingKind.FOLLOW_UP, f.description, f.ownerSpeakerId, ownerName(f.ownerSpeakerId, null),
                isSelf(f.ownerSpeakerId), f.deadline, DueDates.parse(f.deadline, createdAt), null, ids, start(ids), taskId = tasks[f.id]?.id)
        }
        database.decisionDao().getDecisionsForMeetingDirect(meetingId).filter { it.type == "DECISION" || it.type == "SUGGESTION" }.forEach { d ->
            val ids = idList(d.sourceSegmentIdsJson)
            out += Finding(d.id, meetingId, FindingKind.DECISION, d.text, confidence = d.confidence, sourceSegmentIds = ids, startMs = start(ids))
        }
        database.questionDao().getQuestionsForMeetingDirect(meetingId).filter { !it.resolved }.forEach { q ->
            val ids = idList(q.sourceSegmentIdsJson)
            out += Finding(q.id, meetingId, FindingKind.QUESTION, q.text, q.askedBySpeakerId, ownerName(q.askedBySpeakerId, null),
                sourceSegmentIds = ids, startMs = start(ids), answer = q.answer)
        }
        out
    }

    suspend fun setText(f: Finding, text: String) = withContext(Dispatchers.IO) {
        val t = text.trim().ifEmpty { return@withContext }
        when (f.kind) {
            FindingKind.ACTION -> database.actionItemDao().getActionItemsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }?.let { database.actionItemDao().updateActionItem(it.copy(task = t)) }
            FindingKind.FOLLOW_UP -> work.followUpsFor(f.meetingId).firstOrNull { it.id == f.id }?.let { work.updateFollowUp(it.copy(description = t)) }
            FindingKind.DECISION -> database.decisionDao().getDecisionsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }?.let { work.updateDecision(it.copy(text = t)) }
            FindingKind.QUESTION -> database.questionDao().getQuestionsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }?.let { database.questionDao().updateQuestion(it.copy(text = t)) }
        }
    }

    /** The owner is a speaker in the recording, or a typed name; null clears it. */
    suspend fun setOwner(f: Finding, speakerId: String?, name: String?) = withContext(Dispatchers.IO) {
        when (f.kind) {
            FindingKind.ACTION -> database.actionItemDao().getActionItemsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }
                ?.let { database.actionItemDao().updateActionItem(it.copy(assigneeSpeakerId = speakerId, assigneeName = name)) }
            FindingKind.FOLLOW_UP -> work.followUpsFor(f.meetingId).firstOrNull { it.id == f.id }?.let { work.updateFollowUp(it.copy(ownerSpeakerId = speakerId)) }
            else -> Unit
        }
    }

    suspend fun setDue(f: Finding, dueText: String?) = withContext(Dispatchers.IO) {
        when (f.kind) {
            FindingKind.ACTION -> database.actionItemDao().getActionItemsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }
                ?.let { database.actionItemDao().updateActionItem(it.copy(deadline = dueText)) }
            FindingKind.FOLLOW_UP -> work.followUpsFor(f.meetingId).firstOrNull { it.id == f.id }?.let { work.updateFollowUp(it.copy(deadline = dueText)) }
            else -> Unit
        }
    }

    /** Changes what a finding is: an action that was really a decision, and so on. */
    suspend fun setKind(f: Finding, kind: FindingKind) = withContext(Dispatchers.IO) {
        if (kind == f.kind) return@withContext
        database.withTransaction {
            dismiss(f)
            val id = f.id
            when (kind) {
                FindingKind.ACTION -> database.actionItemDao().insertActionItem(ActionItemEntity(id, f.meetingId, f.text, f.ownerSpeakerId, f.ownerName, f.dueText, f.confidence, false, jsonList(f.sourceSegmentIds)))
                FindingKind.FOLLOW_UP -> database.followUpDao().insertFollowUps(listOf(com.craftflowtechnologies.meetingmind.core.database.FollowUpEntity(id, f.meetingId, f.text, f.ownerSpeakerId, f.dueText, jsonList(f.sourceSegmentIds))))
                FindingKind.DECISION -> database.decisionDao().insertDecisions(listOf(com.craftflowtechnologies.meetingmind.core.database.DecisionEntity(id, f.meetingId, f.text, "DECISION", f.confidence, jsonList(f.sourceSegmentIds))))
                FindingKind.QUESTION -> database.questionDao().insertQuestions(listOf(com.craftflowtechnologies.meetingmind.core.database.QuestionEntity(id, f.meetingId, f.text, f.ownerSpeakerId, false, null, jsonList(f.sourceSegmentIds))))
            }
        }
    }

    suspend fun setAnswer(f: Finding, answer: String) = withContext(Dispatchers.IO) {
        database.questionDao().getQuestionsForMeetingDirect(f.meetingId).firstOrNull { it.id == f.id }
            ?.let { database.questionDao().updateQuestion(it.copy(answer = answer.trim(), resolved = answer.isNotBlank())) }
    }

    /** Swipe away: a wrong finding is removed. */
    suspend fun dismiss(f: Finding) = withContext(Dispatchers.IO) {
        when (f.kind) {
            FindingKind.ACTION -> database.actionItemDao().deleteActionItemById(f.id)
            FindingKind.FOLLOW_UP -> work.deleteFollowUp(f.id)
            FindingKind.DECISION -> work.deleteDecision(f.id)
            FindingKind.QUESTION -> work.deleteQuestion(f.id)
        }
    }

    /**
     * Puts a dismissed finding back exactly as it was (the Undo after a drop): the same id, owner, due text, confidence
     * and evidence, written back with the same row shapes [setKind] uses.
     */
    suspend fun restoreFinding(f: Finding) = withContext(Dispatchers.IO) {
        when (f.kind) {
            FindingKind.ACTION -> database.actionItemDao().insertActionItem(ActionItemEntity(f.id, f.meetingId, f.text, f.ownerSpeakerId, f.ownerName, f.dueText, f.confidence, false, jsonList(f.sourceSegmentIds)))
            FindingKind.FOLLOW_UP -> database.followUpDao().insertFollowUps(listOf(com.craftflowtechnologies.meetingmind.core.database.FollowUpEntity(f.id, f.meetingId, f.text, f.ownerSpeakerId, f.dueText, jsonList(f.sourceSegmentIds))))
            FindingKind.DECISION -> database.decisionDao().insertDecisions(listOf(com.craftflowtechnologies.meetingmind.core.database.DecisionEntity(f.id, f.meetingId, f.text, "DECISION", f.confidence, jsonList(f.sourceSegmentIds))))
            FindingKind.QUESTION -> database.questionDao().insertQuestions(listOf(com.craftflowtechnologies.meetingmind.core.database.QuestionEntity(f.id, f.meetingId, f.text, f.ownerSpeakerId, false, null, jsonList(f.sourceSegmentIds))))
        }
    }

    suspend fun addFinding(meetingId: String, text: String, kind: FindingKind) = withContext(Dispatchers.IO) {
        val t = text.trim().ifEmpty { return@withContext }
        val id = "found_${UUID.randomUUID()}"
        when (kind) {
            FindingKind.ACTION -> database.actionItemDao().insertActionItem(ActionItemEntity(id, meetingId, t, null, null, null, 1f, false, "[]"))
            FindingKind.FOLLOW_UP -> database.followUpDao().insertFollowUps(listOf(com.craftflowtechnologies.meetingmind.core.database.FollowUpEntity(id, meetingId, t, null, null, "[]")))
            FindingKind.DECISION -> database.decisionDao().insertDecisions(listOf(com.craftflowtechnologies.meetingmind.core.database.DecisionEntity(id, meetingId, t, "DECISION", 1f, "[]")))
            FindingKind.QUESTION -> database.questionDao().insertQuestions(listOf(com.craftflowtechnologies.meetingmind.core.database.QuestionEntity(id, meetingId, t, null, false, null, "[]")))
        }
    }

    /**
     * Done in the Wrap-up (§4.3): every action and follow-up becomes a task — yours, or one you're
     * waiting on from the person who owns it — filed with the recording's note, and the recording
     * stops asking to be reviewed. Decisions and questions stay with the recording, in the logs.
     */
    suspend fun confirm(meetingId: String, choices: WrapUpChoices = WrapUpChoices()) = withContext(Dispatchers.IO) {
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return@withContext
        val people = WorkPeople(database)
        val speakers = database.speakerDao().getSpeakersForMeetingDirect(meetingId).associateBy { it.id }
        val now = System.currentTimeMillis()
        val first = meeting.reviewedAt == null
        // What Zuri added when the meeting ended follows the wrap-up the first time it is confirmed: renamed, moved or taken out there.
        if (first) {
            val now0 = findings(meetingId).associateBy { it.id }
            work.tasksForMeeting(meetingId).filter { it.sourceItemId != null && it.deletedAt == null }.forEach { t ->
                val f = now0[t.sourceItemId]
                when {
                    f == null -> database.taskDao().upsert(t.copy(deletedAt = now, updatedAt = now))
                    f.text != t.title || f.dueAt != t.dueAt -> database.taskDao().upsert(t.copy(title = f.text, dueAt = f.dueAt ?: t.dueAt, updatedAt = now))
                }
            }
        }
        findings(meetingId).filter { (it.kind == FindingKind.ACTION || it.kind == FindingKind.FOLLOW_UP) && it.taskId == null }.forEach { f ->
            val ownerPerson = ownerPersonOf(f, speakers, people)
            database.taskDao().upsert(
                TaskEntity(
                    id = "task_${UUID.randomUUID()}", title = f.text, notes = "", kind = if (f.kind == FindingKind.FOLLOW_UP) TaskKind.FOLLOW_UP.name else TaskKind.TASK.name,
                    dueAt = f.dueAt, remindAt = null, repeat = "NONE", doneAt = null, personId = ownerPerson, noteId = meeting.noteId, blockId = null,
                    meetingId = meetingId, startMs = f.startMs, scripture = null, createdAt = now, updatedAt = now,
                    waitingOn = !f.isMine, ownerSpeakerId = if (!f.isMine) f.ownerSpeakerId else null, sourceItemId = f.id, space = "WORK"
                )
            )
        }
        work.setReviewed(meetingId, now)
        promoteToItems(meetingId, reviewed = true, first = first)
        applyChoices(meetingId, choices)
    }

    /**
     * The person's decisions about what the signals found (D6): confirmed changes supersede what they
     * replace, chosen extras become items, and promises nobody could place are kept as unclear.
     */
    private suspend fun applyChoices(meetingId: String, choices: WrapUpChoices) {
        val detector = ChangeDetector(database)
        val proposals = detector.detect(meetingId, choices.dismissed, useModel = false)
        proposals.filter { it.id in choices.changes }.forEach { detector.apply(it) }
        val extras = WrapUpSignals.extras(database, meetingId, findings(meetingId), proposals, choices.dismissed)
        SignalPromotion(database).promote(meetingId, choices, extras)
    }

    /** Who a finding belongs to: null for the app's own user (or nobody named), else a person. */
    private suspend fun ownerPersonOf(f: Finding, speakers: Map<String, com.craftflowtechnologies.meetingmind.core.database.SpeakerEntity>, people: WorkPeople): String? {
        val speaker = f.ownerSpeakerId?.let { speakers[it] }
        return when {
            f.isMine -> null
            speaker?.personId != null -> speaker.personId
            f.ownerName != null && !SpeakerNames.isGenericLabel(f.ownerName) -> people.resolve(f.ownerName)?.id
            else -> null
        }
    }

    /**
     * Promotes a recording's findings to items (D4.1). Called by [confirm], and once for older
     * recordings by [WorkStartup]. Safe to repeat: each finding becomes one item.
     */
    suspend fun promoteToItems(meetingId: String, reviewed: Boolean, first: Boolean = false, clock: () -> Long = System::currentTimeMillis) = withContext(Dispatchers.IO) {
        val people = WorkPeople(database)
        val speakers = database.speakerDao().getSpeakersForMeetingDirect(meetingId).associateBy { it.id }
        ItemPromotion(database, ItemRepository(database, clock)).promote(meetingId, findings(meetingId), reviewed, first) { ownerPersonOf(it, speakers, people) }
    }

    // ---------------------------------------------------------------- tasks

    /** Work tasks with owners' current names: a person's, or the speaker's until they're named. */
    fun observeTasks(): Flow<List<WorkTask>> = combine(
        work.observeWorkTasks(WorkTypeNames),
        database.peopleDao().observeWithCounts()
    ) { tasks, people ->
        val names = people.associate { it.id to it.name }
        withContext(Dispatchers.IO) { tasks.map { it.toWork(names) } }
    }

    /** Open work tasks only, soonest due first and capped at [limit]: for Home and the Work space, which show a handful. */
    fun observeOpenTasks(limit: Int = OPEN_TASK_LIMIT): Flow<List<WorkTask>> = combine(
        work.observeOpenWorkTasks(WorkTypeNames, limit),
        database.peopleDao().observeWithCounts()
    ) { tasks, people ->
        val names = people.associate { it.id to it.name }
        withContext(Dispatchers.IO) { tasks.map { it.toWork(names) } }
    }

    /** How many open tasks are yours (not waiting on someone), uncapped. */
    fun observeOpenMyTaskCount(): Flow<Int> = work.observeOpenMyWorkTaskCount(WorkTypeNames)

    fun observeTasksWith(personId: String): Flow<List<WorkTask>> = combine(work.observeTasksWith(personId), database.peopleDao().observeWithCounts()) { t, p ->
        val names = p.associate { it.id to it.name }; withContext(Dispatchers.IO) { t.map { it.toWork(names) } }
    }

    fun observeTasksIn(notebookId: String): Flow<List<WorkTask>> = combine(work.observeTasksIn(notebookId), database.peopleDao().observeWithCounts()) { t, p ->
        val names = p.associate { it.id to it.name }; withContext(Dispatchers.IO) { t.map { it.toWork(names) } }
    }

    private suspend fun TaskEntity.toWork(names: Map<String, String>) = WorkTask(
        id, title, dueAt, doneAt, waitingOn,
        ownerName = personId?.let { names[it] } ?: ownerSpeakerId?.let { work.speaker(it) }?.let { it.customName.ifBlank { it.originalLabel } },
        personId = personId, meetingId = meetingId, noteId = noteId, startMs = startMs, kind = enumOr(kind, TaskKind.TASK), startedAt = startedAt
    )

    /** [forPersonId] is who the person owes it to; [waitingOnPersonId] is who owes it to them. Returns the task's id. */
    suspend fun addTask(title: String, waitingOnPersonId: String? = null, noteId: String? = null, dueText: String? = null, listId: String? = null, forPersonId: String? = null): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val task = TaskEntity(
            "task_${UUID.randomUUID()}", title.trim(), "", TaskKind.TASK.name, DueDates.parse(dueText ?: title, now), null, "NONE", null,
            waitingOnPersonId ?: forPersonId, noteId, null, null, null, null, now, now, waitingOn = waitingOnPersonId != null, space = "WORK"
        )
        // [listId] is how a task sits in a project that has no note to hang it on.
        database.taskDao().upsert(if (listId == null) task else task.copy(listId = listId))
        // Something someone owes you is a commitment, so it shows under They owe and in the change log.
        if (waitingOnPersonId != null) {
            val notebook = listId ?: noteId?.let { database.noteDao().getById(it) }?.notebookId
            ItemRepository(database).create(
                ItemEntity("", ItemKind.COMMITMENT.name, ItemStatus.OPEN.name, task.title, ownerPersonId = waitingOnPersonId, projectId = notebook, noteId = noteId,
                    dueAt = task.dueAt, taskId = task.id, direction = Direction.THEIRS.name, reviewed = true, source = ItemSource.USER, createdAt = now, updatedAt = now),
                links = listOf(ItemLinkEntity("", LinkType.PERSON, waitingOnPersonId, "OWNER"))
            )
        } else if (forPersonId != null) {
            ItemRepository(database).create(
                ItemEntity("", ItemKind.COMMITMENT.name, ItemStatus.OPEN.name, task.title, counterpartyPersonId = forPersonId, projectId = listId ?: noteId?.let { database.noteDao().getById(it) }?.notebookId,
                    noteId = noteId, dueAt = task.dueAt, taskId = task.id, direction = Direction.MINE.name, reviewed = true, source = ItemSource.USER, createdAt = now, updatedAt = now),
                links = listOf(ItemLinkEntity("", LinkType.PERSON, forPersonId, "COUNTERPARTY"))
            )
        }
        task.id
    }

    suspend fun toggle(taskId: String) = withContext(Dispatchers.IO) {
        // A commitment with no task of its own is ticked as the item.
        if (taskId.startsWith("item_")) return@withContext toggleCommitment(taskId)
        // The Tasks app's own tick: a repeating task moves to its next date instead of ending.
        com.craftflowtechnologies.meetingmind.core.tasks.TaskRepository(
            database.taskDao(), database.peopleDao(),
            onTaskDone = { id, done -> ItemRepository(database).onTaskDone(id, done) }
        ).toggleDone(taskId)
    }

    /** Moves a task between To do and Doing. A promise with no task of its own has no such state. */
    suspend fun setDoing(taskId: String, doing: Boolean) = withContext(Dispatchers.IO) {
        if (!taskId.startsWith("item_")) System.currentTimeMillis().let { database.taskDao().setStarted(taskId, it.takeIf { _ -> doing }, it) }
    }

    /**
     * A task typed in one line: "Send the draft to Ana Friday 3pm #Atlas !1 @email every week". What isn't a date, a
     * project, a priority, a label or a repeat stays in the title. [projectId] is where it goes when the line names none.
     */
    suspend fun quickAdd(line: String, projectId: String? = null, now: Long = System.currentTimeMillis()): String? = withContext(Dispatchers.IO) {
        val lists = work.observeProjects().first().map { com.craftflowtechnologies.meetingmind.core.tasks.QuickAddList(it.id, it.name) }
        val read = com.craftflowtechnologies.meetingmind.core.tasks.QuickAddParser.parse(line, now, lists)
        val title = read.title.trim().ifEmpty { return@withContext null }
        val id = "task_${UUID.randomUUID()}"
        database.taskDao().upsert(
            TaskEntity(
                id, title, "", TaskKind.TASK.name, read.dueAt, null, com.craftflowtechnologies.meetingmind.core.tasks.QuickAddParser.legacyRepeat(read.repeatRule).name, null,
                null, null, null, null, null, null, now, now, listId = read.listId ?: projectId, space = "WORK",
                hasTime = read.hasTime, priority = read.priority, repeatRule = read.repeatRule
            )
        )
        if (read.labels.isNotEmpty()) com.craftflowtechnologies.meetingmind.core.tasks.TaskRepository(database.taskDao(), database.peopleDao()).setLabels(id, read.labels)
        id
    }

    suspend fun snooze(taskId: String, days: Int) = withContext(Dispatchers.IO) {
        if (taskId.startsWith("item_")) {
            val due = DueDates.startOfDay(System.currentTimeMillis()) + days * 86_400_000L
            return@withContext ItemRepository(database).setDue(taskId, due, null)
        }
        val t = database.taskDao().getById(taskId) ?: return@withContext
        database.taskDao().upsert(t.copy(dueAt = DueDates.startOfDay(System.currentTimeMillis()) + days * 86_400_000L, updatedAt = System.currentTimeMillis()))
    }

    // ---------------------------------------------------------------- logs

    /** Decisions in force, from items (D4.3): superseded and reversed ones drop out of the working list. */
    fun observeDecisions(limit: Int = 200): Flow<List<FindingRow>> =
        database.itemDao().observeDecisions(limit).map { l -> l.filter { it.status == ItemStatus.ACTIVE.name || it.status == ItemStatus.PROPOSED.name }.map { it.toRow() } }

    /** The whole decision log, newest first, including what was replaced. */
    fun observeDecisionLog(limit: Int = 500): Flow<List<FindingRow>> = database.itemDao().observeDecisions(limit).map { l -> l.map { it.toRow() } }

    /** Requirements, newest first (Decisions › Requirements). Empty for profiles that do not use the kind. */
    fun observeRequirements(limit: Int = 200): Flow<List<FindingRow>> = work.observeItemsOfKind("REQUIREMENT", limit).map { l -> l.map { it.toRow() } }

    /** Per-project counts that decide each project's status line. Start of today is read when the flow is made. */
    fun observeProjectItemCounts(): Flow<List<ProjectItemCounts>> =
        work.observeProjectItemCounts(DueDates.startOfDay(System.currentTimeMillis()))

    /** The person says it was never decided. It leaves the lists and Zuri does not offer it again. */
    suspend fun notDecided(itemId: String) {
        ItemRepository(database).setStatus(itemId, ItemStatus.REVERSED)
    }

    /** Something the person wrote down for a project themselves. */
    suspend fun addItem(projectId: String, kind: ItemKind, text: String): String? {
        val words = text.trim().ifEmpty { return null }
        return ItemRepository(database).create(
            ItemEntity(id = "", kind = kind.name, status = ItemStatus.allowedFor(kind).first().name, text = words, projectId = projectId, reviewed = true, source = ItemSource.USER, createdAt = 0, updatedAt = 0)
        ).id
    }

    /** A risk that has passed or a requirement that is met. Kept, with its history. */
    suspend fun closeItem(id: String) { ItemRepository(database).setStatus(id, ItemStatus.CLOSED) }
    suspend fun setItemText(id: String, text: String) = ItemRepository(database).setText(id, text)

    /** A decision the person has agreed to: PROPOSED becomes ACTIVE (In force). */
    suspend fun confirmDecision(itemId: String) {
        ItemRepository(database).setStatus(itemId, ItemStatus.ACTIVE)
    }

    fun observeOpenQuestions(limit: Int = 200): Flow<List<FindingRow>> = database.itemDao().observeOpenQuestions(limit).map { l -> l.map { it.toRow() } }

    private suspend fun ItemEntity.toRow(): FindingRow = withContext(Dispatchers.IO) {
        val meeting = meetingId?.let { database.meetingDao().getMeetingById(it) }
        FindingRow(id, meetingId.orEmpty(), text, status, answerText, status == ItemStatus.ANSWERED.name,
            database.itemDao().evidenceFor(id).firstOrNull()?.segmentIdsJson ?: "[]", meeting?.title.orEmpty(), createdAt, noteId, meeting?.recordingType.orEmpty(),
            supersedesId = supersedesId)
    }

    /**
     * Commitments as the Work lists show them (D4.2): what you owe, or what you're owed. A row
     * carries its task's id when it has one, so editing and nudging work as they did.
     */
    fun observeCommitments(direction: Direction): Flow<List<WorkTask>> = combine(
        database.itemDao().observeCommitments(direction.name), database.peopleDao().observeWithCounts()
    ) { list, people ->
        val names = people.associate { it.id to it.name }
        withContext(Dispatchers.IO) {
            list.filter { it.status != ItemStatus.CANCELLED.name }.map { i ->
                WorkTask(
                    id = i.taskId ?: i.id, title = i.text, dueAt = i.dueAt, doneAt = if (i.status == ItemStatus.COMPLETED.name) (i.closedAt ?: i.updatedAt) else null,
                    waitingOn = direction == Direction.THEIRS,
                    ownerName = i.ownerPersonId?.let { names[it] } ?: i.ownerSpeakerId?.let { work.speaker(it) }?.let { it.customName.ifBlank { it.originalLabel } },
                    personId = i.ownerPersonId, meetingId = i.meetingId, noteId = i.noteId,
                    startMs = database.itemDao().evidenceFor(i.id).firstOrNull()?.startMs, kind = TaskKind.TASK
                )
            }
        }
    }

    private suspend fun toggleCommitment(itemId: String) {
        val items = ItemRepository(database)
        val item = items.get(itemId) ?: return
        items.setStatus(itemId, if (item.status == ItemStatus.COMPLETED.name) ItemStatus.OPEN else ItemStatus.COMPLETED)
    }
    fun observeWorkNotes(limit: Int = 30): Flow<List<NoteEntity>> = work.observeWorkNotes(WorkTypeNames, limit)

    // ---------------------------------------------------------------- keyset pages (W-1)

    /** The cursor a [workNotesPage] row yields for [sort]; pair with [com.craftflowtechnologies.meetingmind.core.notes.KeysetPager]. */
    fun workNoteCursor(note: NoteEntity, sort: WorkNoteSort): Cursor = when (sort) {
        WorkNoteSort.RECENT -> Cursor(note.updatedAt, note.id)
        WorkNoteSort.MEETING_DATE -> Cursor(note.eventDate ?: 0L, note.id)
        WorkNoteSort.TITLE -> Cursor(note.title, note.id)
    }

    /** One bounded page of Work notes after [after] (null = first page), in [sort] order, with [filters]. */
    suspend fun workNotesPage(after: Cursor?, limit: Int, sort: WorkNoteSort = WorkNoteSort.RECENT, filters: WorkNoteFilters = WorkNoteFilters()): List<NoteEntity> =
        withContext(Dispatchers.IO) {
            val mode = when (filters.kind) { WorkNoteKind.ANY -> 0; WorkNoteKind.MEETINGS -> 1; WorkNoteKind.MY_NOTES -> 2 }
            val tasks = if (filters.hasOpenTasks) 1 else 0
            val rec = if (filters.hasRecording) 1 else 0
            val since = filters.createdSince ?: 0L
            when (sort) {
                WorkNoteSort.RECENT -> work.workNotesByUpdated(WorkTypeNames, mode, WorkTypeNames, filters.notebookId, since, tasks, rec, after?.longKey ?: Long.MAX_VALUE, after?.id ?: HIGH_ID, limit)
                WorkNoteSort.MEETING_DATE -> work.workNotesByEventDate(WorkTypeNames, mode, WorkTypeNames, filters.notebookId, since, tasks, rec, after?.longKey ?: Long.MAX_VALUE, after?.id ?: HIGH_ID, limit)
                WorkNoteSort.TITLE -> work.workNotesByTitle(WorkTypeNames, mode, WorkTypeNames, filters.notebookId, since, tasks, rec, if (after == null) 0 else 1, after?.textKey ?: "", after?.id ?: "", limit)
            }
        }

    fun workTaskCursor(task: TaskEntity): Cursor = Cursor(task.dueAt ?: Long.MAX_VALUE, task.id)

    /** One page of open Work tasks, soonest due first, undated last. [waitingOn] false = mine, true = waiting on someone. */
    suspend fun workTasksPage(after: Cursor?, limit: Int, waitingOn: Boolean = false): List<TaskEntity> = withContext(Dispatchers.IO) {
        work.openWorkTasksPage(WorkTypeNames, if (waitingOn) 1 else 0, after?.longKey ?: Long.MIN_VALUE, after?.id ?: "", limit)
    }

    /**
     * Ranked full-text search over Work notes. Pages by [offset] (not a keyset): FTS rank has no stable sortable key,
     * and search is a short, query-bound list. [offset] + [limit] is capped at [SEARCH_MAX_RESULTS]. Blank or
     * symbol-only queries return nothing.
     */
    suspend fun searchWorkNotes(query: String, limit: Int = 30, offset: Int = 0): List<NoteEntity> = withContext(Dispatchers.IO) {
        val match = BibleStore.ftsQuery(query) ?: return@withContext emptyList()
        val capped = minOf(limit, SEARCH_MAX_RESULTS - offset)
        if (capped <= 0) emptyList() else work.searchWorkNotes(WorkTypeNames, match, capped, offset)
    }

    suspend fun resolveQuestion(id: String, meetingId: String, answer: String?) = withContext(Dispatchers.IO) {
        // From the Work lists the id is the item's; the recording's own question is kept in step.
        database.itemDao().getById(id)?.let { item ->
            ItemRepository(database).answer(id, answer)
            item.sourceFindingId?.let { qid -> database.questionDao().getQuestionsForMeetingDirect(item.meetingId ?: meetingId).firstOrNull { it.id == qid } }
                ?.let { database.questionDao().updateQuestion(it.copy(resolved = true, answer = answer?.trim()?.ifEmpty { null } ?: it.answer)) }
            return@withContext
        }
        database.questionDao().getQuestionsForMeetingDirect(meetingId).firstOrNull { it.id == id }
            ?.let { database.questionDao().updateQuestion(it.copy(resolved = true, answer = answer?.trim()?.ifEmpty { null } ?: it.answer)) }
    }

    /** The question is [name]'s to answer. Someone new is added to the people list. */
    suspend fun giveQuestion(id: String, name: String) = withContext(Dispatchers.IO) {
        val clean = name.trim().ifEmpty { return@withContext }
        val person = database.peopleDao().findByName(clean)?.takeIf { it.deletedAt == null }?.id ?: WorkPeople(database).createPerson(clean, null, null, null, null).id
        ItemRepository(database).setOwner(id, person)
        Unit
    }

    /** It no longer needs an answer. The question is kept, with its history. */
    suspend fun dropQuestion(id: String) = withContext(Dispatchers.IO) {
        ItemRepository(database).setStatus(id, ItemStatus.DROPPED)
        Unit
    }

    // ---------------------------------------------------------------- follow-ups

    /**
     * Recent reviewed work recordings with something agreed but no follow-up sent yet
     * (Home and Work → Follow-ups to send).
     */
    fun observeFollowUps(days: Int = 14): Flow<List<MeetingRow>> = work.observeByTypes(WorkTypeNames, 60).map { list ->
        withContext(Dispatchers.IO) {
            val since = System.currentTimeMillis() - days * 86_400_000L
            list.filter { it.createdAt >= since && it.status == "READY" && it.reviewedAt != null && it.noteId != null }
                .filter { m ->
                    val meta = database.noteDao().getById(m.noteId!!)?.metadataJson ?: return@filter false
                    followUpSentAt(meta) == null && JSONObject(meta).optString(FOLLOW_UP_SKIPPED) != "1" &&
                        (work.tasksForMeeting(m.id).isNotEmpty() || database.decisionDao().getDecisionsForMeetingDirect(m.id).isNotEmpty())
                }.map { it.row() }
        }
    }

    /** Records that the follow-up went, and closes any follow-up task the person owned. */
    suspend fun markFollowUpSent(meetingId: String, channel: Channel) = withContext(Dispatchers.IO) {
        val m = database.meetingDao().getMeetingById(meetingId) ?: return@withContext
        m.noteId?.let { setNoteMeta(it, mapOf(FOLLOW_UP_SENT to System.currentTimeMillis().toString(), FOLLOW_UP_CHANNEL to channel.name)) }
        work.tasksForMeeting(meetingId).filter { it.kind == TaskKind.FOLLOW_UP.name && !it.waitingOn && it.doneAt == null }
            .forEach {
                database.taskDao().setDone(it.id, System.currentTimeMillis(), System.currentTimeMillis())
                ItemRepository(database).onTaskDone(it.id, done = true)
            }
    }

    suspend fun skipFollowUp(meetingId: String) = withContext(Dispatchers.IO) {
        database.meetingDao().getMeetingById(meetingId)?.noteId?.let { setNoteMeta(it, mapOf(FOLLOW_UP_SKIPPED to "1")) }
    }

    private suspend fun setNoteMeta(noteId: String, values: Map<String, String>) {
        val note = database.noteDao().getById(noteId) ?: return
        val meta = runCatching { JSONObject(note.metadataJson) }.getOrDefault(JSONObject())
        values.forEach { (k, v) -> meta.put(k, v) }
        database.noteDao().upsert(note.copy(metadataJson = meta.toString()))
    }

    // ---------------------------------------------------------------- projects

    /** Files a note, and its tasks, under a project. */
    suspend fun setProject(noteId: String, notebookId: String?) = withContext(Dispatchers.IO) {
        val note = database.noteDao().getById(noteId) ?: return@withContext
        database.noteDao().upsert(note.copy(notebookId = notebookId, updatedAt = System.currentTimeMillis()))
    }

    companion object {
        const val FOLLOW_UP_SENT = "followUpSentAt"
        const val FOLLOW_UP_CHANNEL = "followUpChannel"
        const val FOLLOW_UP_SKIPPED = "followUpSkipped"

        fun followUpSentAt(metadataJson: String): Long? =
            runCatching { JSONObject(metadataJson).optString(FOLLOW_UP_SENT).toLongOrNull() }.getOrNull()

        /** "Not processed": the audio is kept but no notes have been made (saved, recovered, queued, or waiting on a model). */
        const val TRANSCRIPT_NOT_PROCESSED = "NOT_PROCESSED"

        /**
         * The transcript marker for a note's recordings. Only a READY meeting reads as ready: a recording that was
         * saved or recovered (SAVED), queued for later (QUEUED) or is waiting on a model (MODEL_REQUIRED) has no notes yet.
         */
        fun transcriptIndicator(statuses: List<String>): String? = when {
            statuses.isEmpty() -> null
            statuses.any { it == "ERROR" } -> "ERROR"
            statuses.any { it == "PROCESSING" || it == "RECORDING" } -> "PROCESSING"
            statuses.any { it == "READY" } -> "READY"
            else -> TRANSCRIPT_NOT_PROCESSED
        }
    }

    /** What a page of notes shows beside each title: a recording, its transcript state, open tasks. One bounded query set per page. */
    suspend fun noteIndicators(ids: List<String>): Map<String, NoteIndicators> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyMap()
        val statuses = work.meetingStatusesForNotes(ids).groupBy({ it.noteId }, { it.status })
        val tasks = HashMap<String, Int>()
        (work.openTaskCountsForNotes(ids) + work.openMeetingTaskCountsForNotes(ids)).forEach { tasks[it.noteId] = (tasks[it.noteId] ?: 0) + it.count }
        ids.associateWith { id ->
            val st = statuses[id].orEmpty()
            NoteIndicators(hasRecording = st.isNotEmpty(), transcript = transcriptIndicator(st), openTasks = tasks[id] ?: 0)
        }
    }

    /**
     * The recording length, key-moment positions and decision and promise counts for a page of notes. Two batched
     * queries for the whole page, never one per card.
     */
    suspend fun noteLengths(ids: List<String>): Map<String, NoteLength> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext emptyMap()
        val recordings = work.recordingRowsForNotes(ids).groupBy { it.noteId }
        val counts = work.itemCountsForNotes(ids).groupBy({ it.noteId }, { it.kind to it.count })
        ids.associateWith { id ->
            val parts = recordings[id].orEmpty().groupBy { it.meetingId }.values.map { rows ->
                NoteRecordingPart(rows.first().durationMs, rows.mapNotNull { it.markerMs })
            }
            val byKind = counts[id].orEmpty().toMap()
            NoteLength(
                durationMs = NoteLengths.totalDurationMs(parts),
                keyMoments = NoteLengths.keyMomentFractions(parts),
                decisions = byKind["DECISION"] ?: 0,
                promises = byKind["COMMITMENT"] ?: 0
            )
        }
    }

    /** A page of [workTasksPage] as [WorkTask]s, with their owners' names. */
    suspend fun toWorkTasks(list: List<TaskEntity>): List<WorkTask> = withContext(Dispatchers.IO) {
        if (list.isEmpty()) return@withContext emptyList()
        val names = work.peopleNames().associate { it.id to it.name }
        list.map { it.toWork(names) }
    }
}
