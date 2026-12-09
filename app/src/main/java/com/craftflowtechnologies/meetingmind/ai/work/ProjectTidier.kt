package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetJson
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.agent.DroppedChange
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The Free cut of a plan: how many things there are, and two of them to read. Nothing here can be applied. */
data class FreeTidyView(val count: Int, val examples: List<Change>)

/**
 * The result of [ProjectTidier.plan]. [set] holds only changes that passed [ChangeSetValidator]; [dropped]
 * are the ones the rules removed. [usedCloud] is true when the cloud model contributed changes.
 */
data class TidyPlan(
    val projectId: String,
    val set: ChangeSet,
    val dropped: List<DroppedChange>,
    val confidential: Boolean,
    val usedCloud: Boolean
) {
    val count: Int get() = set.changes.size

    fun freeView(): FreeTidyView = FreeTidyView(count, set.changes.take(FREE_EXAMPLES))

    companion object {
        const val FREE_EXAMPLES = 2
    }
}

/** Who may get the cloud model. Confidential projects never do, whatever the plan. */
object TidyPolicy {
    fun cloudAllowed(fullAccess: Boolean, confidential: Boolean): Boolean = fullAccess && !confidential
}

/**
 * Tidy for one project. The deterministic finders always run (they are free and work on a confidential
 * project). With [plan]'s `fullAccess` and a project that is not confidential, the cloud model may add
 * extra suggestions; those are validated the same way before anything is shown.
 *
 * Nothing is written here. Applying a plan is [com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier]'s job.
 */
class ProjectTidier(
    private val database: MeetMindDatabase,
    private val models: WorkModels?,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val clock: () -> Long = System::currentTimeMillis,
    private val onModelFinished: suspend () -> Unit = {}
) {
    private val validator = ChangeSetValidator(database)

    /** Builds the plan. [fullAccess] is `Capability.DEEP_SYNTHESIS` (or closed testing); Free passes false. */
    suspend fun plan(projectId: String, fullAccess: Boolean): TidyPlan? {
        val now = clock()
        val input = gather(projectId, now) ?: return null
        val deterministic = TidyFinders.all(input)
        val cloud = if (TidyPolicy.cloudAllowed(fullAccess, input.project.confidential)) cloudChanges(input) else emptyList()
        val cloudIds = cloud.map { it.id }.toSet()
        val candidate = ChangeSet(
            id = "tidy-$projectId-$now",
            title = "Tidy ${input.project.name}",
            changes = deterministic + cloud.filter { c -> deterministic.none { it.id == c.id } },
            createdAt = now
        )
        // Cloud suggestions are checked here too, so the ones the rules remove are reported in [TidyPlan.dropped].
        val validated = validator.validate(candidate)
        return TidyPlan(
            projectId = projectId,
            set = validated.kept,
            dropped = validated.dropped,
            confidential = input.project.confidential,
            usedCloud = validated.kept.changes.any { it.id in cloudIds }
        )
    }

    /** The plain inputs for the finders, read from Room. Null when the project is gone. */
    suspend fun gather(projectId: String, now: Long = clock()): TidyInput? = withContext(Dispatchers.IO) {
        val nb = database.notebookDao().getById(projectId)?.takeIf { it.kind == PROJECT && it.deletedAt == null && it.archivedAt == null }
            ?: return@withContext null
        val props = runCatching { JSONObject(nb.propertiesJson) }.getOrNull()
        val people = database.peopleDao().getAll().associateBy { it.id }
        val tasks = database.taskDao().exportAll()
            .filter { it.deletedAt == null && it.listId == projectId }
            .map { t ->
                TidyTask(
                    id = t.id,
                    title = t.title,
                    ownerName = t.personId?.let { people[it] }?.takeUnless { it.isSelf }?.name,
                    dueAt = t.dueAt,
                    doneAt = t.doneAt,
                    createdAt = t.createdAt,
                    projectId = t.listId
                )
            }
        val meetingTitles = mutableMapOf<String, String?>()
        val items = database.itemDao().allLive()
            .filter { it.projectId == projectId }
            .map { i ->
                val meetingTitle = i.meetingId?.let { id ->
                    meetingTitles.getOrPut(id) { database.meetingDao().getMeetingById(id)?.title }
                }
                TidyItem(
                    id = i.id,
                    kind = i.itemKind,
                    status = i.itemStatus,
                    text = i.text,
                    projectId = i.projectId,
                    meetingId = i.meetingId,
                    meetingTitle = meetingTitle,
                    taskId = i.taskId,
                    createdAt = i.createdAt
                )
            }
        // Unfiled notes only: no notebook, or the default "My Notes" every new note lands in. A note the person
        // put in another project or notebook stays where it is. Private notes never.
        val unfiled = database.noteDao().getAll()
            .filter {
                it.deletedAt == null && !it.isPrivate &&
                    (it.notebookId == null || it.notebookId == MeetMindDatabase.DEFAULT_NOTEBOOK_ID)
            }
            .map { TidyNote(it.id, it.title, it.plainText) }
        TidyInput(
            now = now,
            zone = zone,
            project = TidyProject(
                id = nb.id,
                name = nb.name,
                confidential = props?.optBoolean("confidential", false) == true
            ),
            tasks = tasks,
            items = items,
            unfiledNotes = unfiled
        )
    }

    /** Extra suggestions from the cloud model. It sees task and item text only, never note bodies. */
    private suspend fun cloudChanges(input: TidyInput): List<Change> {
        val model: LanguageModel = models?.forPack(sensitive = false) ?: return emptyList()
        val deterministic = TidyFinders.all(input)
        val raw = try {
            (model.generate(TidyPrompt.build(input, deterministic), maxOutputTokens = 1200) as? AiResult.Success)?.value
        } finally {
            runCatching { onModelFinished() }
        } ?: return emptyList()
        return ChangeSetJson.parse(raw, input.now).changes
    }

    companion object {
        const val PROJECT = "PROJECT"
    }
}

/** The cloud prompt. Asks for JSON in the ChangeSetJson shape, using only ids it is given. */
internal object TidyPrompt {
    private const val MAX_LINES = 150

    fun build(input: TidyInput, deterministic: List<Change>): String {
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val tasks = input.tasks.filter { it.doneAt == null }.take(MAX_LINES).joinToString("\n") { t ->
            val due = t.dueAt?.let { java.time.Instant.ofEpochMilli(it).atZone(input.zone).toLocalDate().format(fmt) } ?: "no date"
            "- id=${t.id} | ${t.title} | owner=${t.ownerName ?: "you"} | due=$due"
        }
        val items = input.items.filter { !it.status.isEnd }.take(MAX_LINES).joinToString("\n") { i ->
            "- id=${i.id} | ${i.kind.name} | ${i.status.name} | ${i.text} | said in=${i.meetingTitle ?: "none"}"
        }
        val already = deterministic.joinToString("\n") { "- ${it.label}" }.ifBlank { "- none" }
        return buildString {
            appendLine("You tidy one project in a notes app. Propose only changes the evidence supports.")
            appendLine("Reply with JSON only: {\"changes\":[...]}. Each change has \"kind\", \"label\" (a short plain sentence) and \"source\": {\"label\": \"where the evidence is\"}.")
            appendLine("Kinds: CLOSE_TASKS (taskIds, reason), MERGE_TASKS (keepId, mergeIds), SET_ITEM_STATUS (itemId, status, reason), UPDATE_TASK (taskId, dueAt as yyyy-MM-dd).")
            appendLine("Use only the ids listed below. Never invent an id or a fact. If nothing needs changing, reply {\"changes\":[]}.")
            appendLine("Already proposed, do not repeat:")
            appendLine(already)
            appendLine()
            appendLine("Open tasks:")
            appendLine(tasks.ifBlank { "- none" })
            appendLine()
            appendLine("Items:")
            append(items.ifBlank { "- none" })
        }
    }
}
