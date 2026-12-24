package com.craftflowtechnologies.meetingmind.ai.assistant

import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace

/**
 * The space Zuri is working in. [EVERYTHING] widens every read to all spaces. Work, Personal, Faith
 * and Learning map onto [NotebookSpace] names as stored on projects and tasks.
 */
enum class AssistantSpace(val label: String, val notebookSpace: NotebookSpace?) {
    WORK("Work", NotebookSpace.WORK),
    PERSONAL("Personal", NotebookSpace.PERSONAL),
    FAITH("Faith", NotebookSpace.FAITH),
    LEARNING("Learning", NotebookSpace.LEARNING),
    EVERYTHING("Everything", null);

    /** True when a thing stored in [space] (a [NotebookSpace] name, or null) belongs in this space. */
    fun accepts(space: String?): Boolean = notebookSpace == null || space == notebookSpace.name

    companion object {
        fun fromName(name: String?): AssistantSpace? = entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) }
    }
}

/**
 * Where a turn runs. A confidential project never goes to the cloud model. On the phone model,
 * only short questions and single changes are answered; anything bigger gets [NEEDS_INTERNET].
 */
object ZuriRules {

    /** The most sources shown under one answer. */
    const val MAX_SOURCES = 6

    /**
     * The sources to show under [answer]: the ones it names, in the order it names them. Zuri is asked to name every
     * source by its title, so one that is not named was only looked at and is left out.
     */
    fun shownSources(answer: String, looked: List<AskSource>): List<AskSource> =
        looked.distinctBy { listOf(it.noteId, it.meetingId, it.taskId, it.title.takeIf { _ -> it.noteId == null && it.meetingId == null && it.taskId == null }) }
            .filter { it.title.trim().length >= 3 }
            .map { it to answer.indexOf(it.title.trim(), ignoreCase = true) }
            .filter { it.second >= 0 }
            .sortedBy { it.second }.map { it.first }.take(MAX_SOURCES)

    const val NEEDS_INTERNET = "This needs Internet mode"
    const val CONFIDENTIAL_NO_MODEL =
        "You locked this project, so it stays on your phone, and no on-device model is installed. Unlock the project and Zuri will answer."

    /**
     * Cloud first (AGENTS.md): Zuri answers from the cloud model. When a turn runs on the phone's
     * model instead, the person is told so, and why, under the answer. Null when the cloud answered.
     */
    fun phoneNotice(why: PhoneWhy?): String? = when (why) {
        null -> null
        PhoneWhy.LOCKED -> "You locked this project, so this came from the phone's model and is basic. Unlock the project for Zuri's full answers."
        PhoneWhy.KEPT_ON_PHONE -> "This is set to stay on this phone, so this came from the phone's model and is basic."
        PhoneWhy.OFFLINE_CHOSEN -> "You are in on-device mode, so this came from the phone's model and is basic. Turn on Internet mode in Settings → AI Engine for Zuri's full answers."
        PhoneWhy.CLOUD_NOT_READY -> "Zuri could not reach the cloud, so this came from the phone's model and is basic. Ask again when you are online."
        PhoneWhy.CLOUD_FAILED -> "The cloud did not answer, so this came from the phone's model and is basic. Ask again for a full answer."
    }

    /** Why a turn ran on the phone's model. */
    enum class PhoneWhy { LOCKED, KEPT_ON_PHONE, OFFLINE_CHOSEN, CLOUD_NOT_READY, CLOUD_FAILED }

    /** The longest question the phone model takes on. */
    const val PHONE_QUESTION_MAX_CHARS = 240

    /** The phone model makes at most this many changes in one round. */
    const val PHONE_MAX_WRITES_PER_ROUND = 1

    fun phoneAcceptsQuestion(message: String): Boolean = message.trim().length <= PHONE_QUESTION_MAX_CHARS

    fun phoneAcceptsWrites(writeCount: Int): Boolean = writeCount <= PHONE_MAX_WRITES_PER_ROUND

    /** Cloud may see a project's data only when it is not confidential. */
    fun cloudMayRead(projectConfidential: Boolean, cloudTurn: Boolean): Boolean = !(cloudTurn && projectConfidential)
}

/** One task, as the filter sees it. [space] is the task's own space, or its project's when it has none. */
data class TaskFacts(
    val id: String,
    val title: String,
    val projectId: String?,
    val space: String?,
    val personId: String?,
    val dueAt: Long?,
    val doneAt: Long?,
    val projectConfidential: Boolean = false
)

/** What `list_tasks` asks for. Null fields do not filter. [done] false means open only, true done only, null both. */
data class TaskQuery(
    val projectId: String? = null,
    val personId: String? = null,
    val done: Boolean? = false,
    val overdue: Boolean? = null,
    val space: AssistantSpace = AssistantSpace.EVERYTHING,
    val cloudTurn: Boolean = false,
    /** Start of today, in millis. Tasks due before it are overdue. */
    val startOfToday: Long
)

object ZuriTaskFilter {
    fun select(tasks: List<TaskFacts>, q: TaskQuery): List<TaskFacts> = tasks.filter { t ->
        (q.projectId == null || t.projectId == q.projectId) &&
            (q.personId == null || t.personId == q.personId) &&
            (q.done == null || (t.doneAt != null) == q.done) &&
            (q.overdue == null || isOverdue(t, q.startOfToday) == q.overdue) &&
            q.space.accepts(t.space) &&
            ZuriRules.cloudMayRead(t.projectConfidential, q.cloudTurn)
    }

    fun isOverdue(t: TaskFacts, startOfToday: Long): Boolean = t.doneAt == null && t.dueAt != null && t.dueAt < startOfToday
}
