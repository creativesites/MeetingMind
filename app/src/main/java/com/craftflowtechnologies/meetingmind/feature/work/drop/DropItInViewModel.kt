package com.craftflowtechnologies.meetingmind.feature.work.drop

import com.craftflowtechnologies.meetingmind.ai.work.ZuriReader
import com.craftflowtechnologies.meetingmind.core.work.ZuriDial
import com.craftflowtechnologies.meetingmind.core.work.ZuriDials
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.work.DropAllowance
import com.craftflowtechnologies.meetingmind.ai.work.DropContexts
import com.craftflowtechnologies.meetingmind.ai.work.DropProject
import com.craftflowtechnologies.meetingmind.ai.work.DropSplitter
import com.craftflowtechnologies.meetingmind.ai.work.DropTallyStore
import com.craftflowtechnologies.meetingmind.ai.work.PrefsDropTallyStore
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.core.agent.AppliedChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.agent.ChangeApplier
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSetValidator
import com.craftflowtechnologies.meetingmind.core.agent.ChangeSource
import com.craftflowtechnologies.meetingmind.core.agent.DroppedChange
import com.craftflowtechnologies.meetingmind.core.agent.SkippedChange
import com.craftflowtechnologies.meetingmind.core.agent.withSource
import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.FeatureGate
import com.craftflowtechnologies.meetingmind.core.billing.TieringMode
import com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.work.DeviceWorkModels
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.ZoneId
import java.util.UUID

/** Where the screen is in "Drop it in". */
enum class DropStep { IDLE, READING, REVIEW, DONE, UNDONE }

/** Everything the screen shows. [projects] are the choices for a piece; confidential projects are never in it. */
data class DropItInState(
    val step: DropStep = DropStep.IDLE,
    val text: String = "",
    val pieces: List<Change> = emptyList(),
    val selected: Set<String> = emptySet(),
    val dropped: List<DroppedChange> = emptyList(),
    val projects: List<DropProject> = emptyList(),
    val notice: String? = null,
    val filed: Int = 0,
    val skipped: List<SkippedChange> = emptyList(),
    val undone: Int = 0,
    /** Cloud drops left this month for a Free plan; null when unlimited. */
    val freeLeft: Int? = null,
    /** The project the paste is read against, when the screen was opened from one. Never a confidential project. */
    val inHand: DropProject? = null,
    /** The project the paste was started from, locked or not. What is kept stays here (A3). */
    val home: DropProject? = null,
    /** The note that holds the whole paste, saved before anything read it. */
    val originalId: String? = null,
    /** True when nothing read the paste, so the pieces are only its headings and lines. */
    val plainSplit: Boolean = false,
    /** Zuri's one sentence on what the paste was. */
    val summary: String? = null,
    /** The one thing Zuri could not place. */
    val question: String? = null,
    /** How many of the project's pages were brought up to date, or made, after filing. */
    val pagesUpdated: Int = 0,
    /** The dial in force for the project in hand. Propose when there is no project. */
    val dial: ZuriDial = ZuriDial.PROPOSE,
    /** How many new things Zuri filed at once under "Handle safe things", before any tap. */
    val filedAtOnce: Int = 0
)

/** Plain labels for one piece. Kept pure so the review rows are tested without the screen. */
object DropRows {
    fun kindLabel(c: Change): String = when (c) {
        is Change.CreateNote -> "NOTE"
        is Change.CreateTask -> listOfNotNull("TASK", c.ownerName?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()).joinToString(" · ")
        is Change.CreateItem -> c.kind.name.replace('_', ' ')
        is Change.AppendToNote -> "ADD TO A NOTE"
        is Change.SetItemStatus -> when (c.status.name) {
            "ANSWERED" -> "QUESTION ANSWERED"
            "SUPERSEDED" -> "DECISION REPLACED"
            "REVERSED" -> "DECISION REVERSED"
            else -> "NOW ${c.status.name}"
        }
        is Change.UpdateTask -> "TASK CHANGED"
        is Change.CloseTasks -> if (c.taskIds.size == 1) "TASK DONE" else "${c.taskIds.size} TASKS DONE"
        else -> "CHANGE"
    }

    fun titleOf(c: Change): String = when (c) {
        is Change.CreateNote -> c.title
        is Change.CreateTask -> c.title
        is Change.CreateItem -> c.text
        else -> c.label
    }

    /** True for a piece that changes something already in the project, not a new piece. */
    fun isUpdate(c: Change): Boolean = c !is Change.CreateNote && c !is Change.CreateTask && c !is Change.CreateItem

    /** What the review says under a count: "3 new, 2 updates". */
    fun countLine(pieces: List<Change>): String {
        val updates = pieces.count(::isUpdate)
        val fresh = pieces.size - updates
        return listOfNotNull(
            fresh.takeIf { it > 0 }?.let { "$it new" },
            updates.takeIf { it > 0 }?.let { "$it ${if (it == 1) "update" else "updates"} to what is there" }
        ).joinToString(", ")
    }

    fun projectOf(c: Change): String? = when (c) {
        is Change.CreateNote -> c.projectId
        is Change.CreateTask -> c.projectId
        is Change.CreateItem -> c.projectId
        else -> null
    }

    /** A new project for a piece. Items always need a project; a note or task may go to none. */
    fun withProject(c: Change, projectId: String?): Change? = when (c) {
        is Change.CreateNote -> c.copy(projectId = projectId)
        is Change.CreateTask -> c.copy(projectId = projectId)
        is Change.CreateItem -> projectId?.let { c.copy(projectId = it) }
        else -> null
    }

    /** "Keep it as one note": the whole paste as one note, titled by its first heading or line. */
    fun oneNote(text: String, id: String, projectId: String? = null): Change.CreateNote {
        val first = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val title = first.replace(Regex("^#+\\s*"), "").take(DropSplitter.TITLE_MAX).ifBlank { "Dropped text" }
        return Change.CreateNote(
            id = id, label = "Keep it as one note", source = ChangeSource(label = first.ifBlank { title }),
            title = title, markdown = text.trim(), projectId = projectId
        )
    }
}

/** The dependencies of [DropItInViewModel]; built from the app in [forApp], or fakes in tests. */
class DropItInDeps(
    val database: MeetMindDatabase,
    val notes: NoteRepository,
    val splitter: DropSplitter,
    val validator: ChangeSetValidator,
    val models: suspend () -> LanguageModel?,
    val unlimited: () -> Boolean,
    val tally: DropTallyStore,
    val clock: () -> Long = System::currentTimeMillis,
    val zone: ZoneId = ZoneId.systemDefault(),
    /** Why the cloud model is not the one reading, in words for the screen. Null when it is, or when unknown. */
    val whyNoCloud: suspend () -> String? = { null },
    /** Brings the pages of these projects up to date after a paste is filed, making a first one when it helps. Returns how many. */
    val pages: suspend (projectIds: Set<String>) -> Int = { 0 },
    /** Remembers these projects before filing; the returned step records what the filing changed. */
    val watch: suspend (projectIds: Set<String>) -> suspend () -> Unit = { {} },
    /** Whether the plan allows "Handle safe things". */
    val mayHandle: () -> Boolean = { false },
    /** Runs after a paste is filed or put back: reminders are set again. */
    val onApplied: suspend () -> Unit = {},
    /** Text typed or pasted but not handed over yet, so closing the app does not lose it. */
    val draft: DropDraftStore = DropDraftStore.None
) {
    companion object {
        fun forApp(app: Application): DropItInDeps {
            val db = MeetMindDatabase.getInstance(app)
            val prefs = UserPreferencesManager(app)
            val workModels = DeviceWorkModels(app, LocalModelStorage(app), CloudAi.transport(app)) {
                prefs.preferencesFlow.first().processingProfile
            }
            val validator = ChangeSetValidator(db)
            return DropItInDeps(
                database = db,
                notes = NoteRepository(app, db),
                splitter = DropSplitter(validator),
                validator = validator,
                // Cloud first: a paste is read by the cloud model or not at all. The phone's model is
                // not asked to read a long paste; the plain split is used and the screen says why.
                models = { workModels.route(sensitive = false).takeIf { it.cloud }?.model },
                whyNoCloud = {
                    val route = workModels.route(sensitive = false)
                    when {
                        route.cloud -> null
                        route.why == com.craftflowtechnologies.meetingmind.ai.assistant.ZuriRules.PhoneWhy.OFFLINE_CHOSEN -> DropItInViewModel.OFFLINE_CHOSEN
                        else -> DropItInViewModel.CLOUD_NOT_READY
                    }
                },
                pages = { ids -> com.craftflowtechnologies.meetingmind.feature.work.pages.PageServices.afterPaste(app, ids) },
                watch = { ids -> com.craftflowtechnologies.meetingmind.feature.work.town.TownWatch.watch(db, workModels, ids) },
                unlimited = {
                    DropAllowance.unlimited(
                        canDeepSynthesis = FeatureGate.can(Capability.DEEP_SYNTHESIS),
                        closedTesting = TieringModeStore.current(app) == TieringMode.CLOSED_TESTING
                    )
                },
                tally = PrefsDropTallyStore(app),
                mayHandle = { com.craftflowtechnologies.meetingmind.feature.work.ZuriDialGate.mayHandle(app) },
                onApplied = { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.sync(app) },
                draft = PrefsDropDraftStore(app)
            )
        }
    }
}

/** Keeps what is in the paste box while the app is closed. */
interface DropDraftStore {
    fun read(): String
    fun write(text: String)

    object None : DropDraftStore {
        override fun read() = ""
        override fun write(text: String) = Unit
    }
}

private class PrefsDropDraftStore(context: android.content.Context) : DropDraftStore {
    private val prefs = context.applicationContext.getSharedPreferences("drop_draft", android.content.Context.MODE_PRIVATE)
    override fun read(): String = prefs.getString("text", "").orEmpty()
    override fun write(text: String) { if (text.isBlank()) prefs.edit().remove("text").apply() else prefs.edit().putString("text", text).apply() }
}

/** Text handed from the share sheet ("Split it into pieces") to the Drop it in screen. */
object DropItInHandoff {
    private val pending = MutableStateFlow<String?>(null)
    private val open = MutableStateFlow(false)

    /** True when the app should open Drop it in; the navigation host clears it with [consumeOpen]. */
    val openRequest: StateFlow<Boolean> = open.asStateFlow()

    fun offer(text: String) {
        pending.value = text
        open.value = true
    }

    /** The text offered for the screen, once. */
    fun takeText(): String? {
        val text = pending.value
        pending.value = null
        return text
    }

    fun consumeOpen() {
        open.value = false
    }
}

/**
 * State and actions for "Drop it in". Split asks the model (or falls back), the person reviews,
 * File applies the selected pieces through [ChangeApplier] in one transaction, and Undo puts every
 * one back. Nothing is written before File.
 */
class DropItInViewModel(application: Application, private val deps: DropItInDeps) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(DropItInState())
    val state: StateFlow<DropItInState> = _state.asStateFlow()

    private val applier = ChangeApplier(deps.database, deps.notes, deps.clock, onApplied = deps.onApplied)
    /** Every batch this screen wrote, oldest first. Undo puts all of them back. */
    private val appliedSets = mutableListOf<AppliedChangeSet>()

    init {
        val text = DropItInHandoff.takeText() ?: deps.draft.read()
        if (text.isNotBlank()) _state.update { it.copy(text = text) }
        viewModelScope.launch {
            val (safe, _) = projectsNow()
            _state.update { it.copy(projects = safe) }
        }
    }

    class Factory(private val app: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            DropItInViewModel(app, DropItInDeps.forApp(app)) as T
    }

    private var draftJob: kotlinx.coroutines.Job? = null

    fun setText(text: String) {
        _state.update { it.copy(text = text) }
        draftJob?.cancel()
        draftJob = viewModelScope.launch { kotlinx.coroutines.delay(400); deps.draft.write(text) }
    }

    /**
     * Saves the whole paste as a note, in the project it was started from, before anything reads it.
     * Reading the same text again keeps the same note.
     */
    private suspend fun keepOriginal(text: String): String? {
        val s = _state.value
        val had = s.originalId?.let { id -> deps.database.noteDao().getById(id)?.takeIf { it.deletedAt == null } }
        if (had != null && savedText == text) return had.id
        // The paste was changed before anything was filed from it: the note follows.
        if (had != null && appliedSets.isEmpty()) deps.notes.moveToTrash(had.id)
        val one = DropRows.oneNote(text, "original")
        val note = deps.notes.createNote(
            title = one.title, notebookId = s.home?.id, useTemplate = false,
            initialBlocks = com.craftflowtechnologies.meetingmind.core.notes.MarkdownImport.parse(one.markdown, "")
        )
        savedText = text
        draftJob?.cancel()
        deps.draft.write("")
        _state.update { it.copy(originalId = note.id) }
        return note.id
    }

    private var savedText: String? = null

    /**
     * Reads the paste against one project: what is already in it is shown to Zuri, so she adds to
     * it instead of filing duplicates. A project the person locked is never read against.
     */
    fun readAgainst(projectId: String?) {
        if (projectId == null) { _state.update { it.copy(inHand = null, home = null, dial = ZuriDial.PROPOSE) }; return }
        viewModelScope.launch { readAgainstNow(projectId) }
    }

    suspend fun readAgainstNow(projectId: String) {
        val (safe, confidential) = projectsNow()
        val project = safe.firstOrNull { it.id == projectId }
        val stored = if (project == null) ZuriDials.DEFAULT else withContext(Dispatchers.IO) {
            ZuriDials.of(deps.database.workDao().observeProjects().first().firstOrNull { it.id == projectId }?.propertiesJson)
        }
        val home = withContext(Dispatchers.IO) { deps.database.notebookDao().getById(projectId) }?.takeIf { it.deletedAt == null }?.let { DropProject(it.id, it.name) }
        _state.update {
            it.copy(
                inHand = project,
                home = home,
                dial = ZuriDials.inForce(stored, mayHandle = deps.mayHandle(), locked = project == null),
                projects = safe,
                notice = if (projectId in confidential) LOCKED_PROJECT else it.notice
            )
        }
    }

    fun split() {
        viewModelScope.launch { splitNow() }
    }

    /** Sorts the pasted text. Cloud drops are counted for Free plans; a fallback split is not. */
    suspend fun splitNow() {
        val text = _state.value.text
        if (text.isBlank()) return
        _state.update { it.copy(step = DropStep.READING, notice = null) }
        val (safe, confidential) = projectsNow()
        val original = keepOriginal(text)
        // Words put into a locked project never leave the phone.
        val locked = _state.value.home?.id in confidential
        val now = deps.clock()
        val month = DropAllowance.monthOf(now, deps.zone)
        val unlimited = deps.unlimited()
        val stored = deps.tally.read()
        val allowed = DropAllowance.mayUseCloud(unlimited, stored, month)
        val model = if (allowed && !locked) deps.models() else null
        val inHand = _state.value.inHand?.takeIf { p -> safe.any { it.id == p.id } }
        val context = if (model != null && inHand != null) DropContexts.forProject(deps.database, inHand, deps.zone) else null
        val result = deps.splitter.split(text, safe, confidential, model, context, noModelNotice = if (allowed && model == null && !locked) deps.whyNoCloud() else null).let { r ->
            r.copy(set = r.set.copy(changes = r.set.changes.map { c -> traced(c, original, _state.value.home?.id.takeIf { !r.usedModel }) }))
        }
        // Zuri has read these words here: the background reader need not. When nothing read them, it will later.
        if (result.usedModel && result.unreadParts == 0 && inHand != null && original != null) ZuriReader.markRead(deps.database, original)
        if (result.usedModel && !unlimited) deps.tally.write(DropAllowance.spend(stored, month, unlimited))
        val notice = when {
            locked -> LOCKED_PROJECT
            !allowed && !unlimited -> ALLOWANCE_USED
            else -> result.notice
        }
        // Handle safe things: what only adds to the project in hand is filed now, with Undo.
        // Only Zuri's own reading counts; the plain split by headings is never filed unasked.
        val atOnce = if (result.usedModel && inHand != null) {
            ZuriDials.fileAtOnce(_state.value.dial, result.set.changes).filter { DropRows.projectOf(it) == inHand.id }
        } else emptyList()
        var filedAtOnce = 0
        var pagesAtOnce = 0
        if (atOnce.isNotEmpty()) {
            val validated = deps.validator.validate(ChangeSet("drop_${UUID.randomUUID()}", "Dropped text", atOnce, deps.clock()))
            val after = runCatching { deps.watch(setOf(inHand!!.id)) }.getOrNull()
            val done = applier.apply(validated.kept, unasked = true)
            if (done.applied.isNotEmpty()) runCatching { after?.invoke() }
            if (done.applied.isNotEmpty()) {
                appliedSets += done
                filedAtOnce = done.applied.size
                pagesAtOnce = runCatching { deps.pages(setOf(inHand!!.id)) }.getOrDefault(0)
            }
        }
        val handled = if (filedAtOnce > 0) atOnce.map { it.id }.toSet() else emptySet()
        val waiting = result.set.changes.filter { it.id !in handled }
        val nothingLeft = filedAtOnce > 0 && waiting.isEmpty() && result.question == null
        _state.update {
            it.copy(
                step = if (nothingLeft) DropStep.DONE else DropStep.REVIEW,
                pieces = waiting,
                plainSplit = !result.usedModel,
                selected = waiting.map { c -> c.id }.toSet(),
                filedAtOnce = filedAtOnce,
                pagesUpdated = pagesAtOnce,
                dropped = result.dropped,
                projects = safe,
                notice = notice,
                summary = result.summary,
                question = result.question,
                filed = if (nothingLeft) filedAtOnce else 0,
                skipped = emptyList(),
                undone = 0,
                freeLeft = if (unlimited) null else DropAllowance.remaining(deps.tally.read(), month)
            )
        }
    }

    fun toggle(changeId: String) = _state.update { s ->
        s.copy(selected = if (changeId in s.selected) s.selected - changeId else s.selected + changeId)
    }

    /** Moves one piece to another project (or none, for a note or task). Confidential projects are never offered. */
    fun setProject(changeId: String, projectId: String?) = _state.update { s ->
        s.copy(pieces = s.pieces.map { c -> if (c.id == changeId) DropRows.withProject(c, projectId) ?: c else c })
    }

    /** Ties a piece to the saved paste, and files a piece with no project of its own where the paste was started. */
    private fun traced(change: Change, originalId: String?, homeId: String?): Change {
        val c = if (homeId != null && DropRows.projectOf(change) == null) DropRows.withProject(change, homeId) ?: change else change
        return if (originalId == null) c else c.withSource(c.source.copy(noteId = originalId))
    }

    /** "Keep it as one note instead": the whole paste stays a single note, in the project it was started from. */
    fun keepAsOneNote() {
        val text = _state.value.text
        if (text.isBlank()) return
        val note = DropRows.oneNote(text, "$ONE_NOTE${UUID.randomUUID()}", _state.value.home?.id)
        _state.update {
            it.copy(step = DropStep.REVIEW, pieces = listOf(note), selected = setOf(note.id), dropped = emptyList(), notice = null)
        }
    }

    fun file() {
        viewModelScope.launch { fileNow() }
    }

    /** Applies the selected pieces. Returns how many were written. */
    suspend fun fileNow(): Int {
        val s = _state.value
        val chosen = s.pieces.filter { it.id in s.selected }
        if (chosen.isEmpty()) return 0
        keepOneNote(s, chosen)?.let { return it }
        val validated = deps.validator.validate(ChangeSet("drop_${UUID.randomUUID()}", "Dropped text", chosen, deps.clock()))
        val watched = (chosen.mapNotNull { DropRows.projectOf(it) } + listOfNotNull(s.inHand?.id)).toSet()
        val after = runCatching { deps.watch(watched) }.getOrNull()
        val result = applier.apply(validated.kept)
        if (result.applied.isNotEmpty()) runCatching { after?.invoke() }
        appliedSets += result
        val skipped = validated.dropped.map { SkippedChange(it.change, it.reason) } + result.skipped
        // The headings and lines of a paste nothing read are the paste: filed apart, the whole is not kept twice.
        if (s.plainSplit && s.originalId != null && result.applied.size == s.pieces.size) {
            deps.notes.moveToTrash(s.originalId)
            originalInTrash = s.originalId
        }
        _state.update { it.copy(step = DropStep.DONE, filed = result.applied.size + s.filedAtOnce, skipped = skipped) }
        // The project's pages are one more place the paste lands: bring them up to date now.
        val touched = (chosen.mapNotNull { DropRows.projectOf(it) } + listOfNotNull(s.inHand?.id.takeIf { chosen.any(DropRows::isUpdate) })).toSet()
        // Under Watch nothing changes without a tap, and that includes the pages.
        if (s.dial != ZuriDial.WATCH && result.applied.isNotEmpty() && touched.isNotEmpty()) {
            val pages = runCatching { deps.pages(touched) }.getOrDefault(0)
            if (pages > 0) _state.update { it.copy(pagesUpdated = maxOf(pages, it.pagesUpdated)) }
        }
        return result.applied.size
    }

    /** The one note is the paste as it was saved: it only moves to where the person wants it. Null when there is nothing saved yet. */
    private suspend fun keepOneNote(s: DropItInState, chosen: List<Change>): Int? {
        val one = chosen.singleOrNull() as? Change.CreateNote ?: return null
        val id = s.originalId?.takeIf { one.id.startsWith(ONE_NOTE) && savedText == s.text } ?: return null
        val note = deps.database.noteDao().getById(id)?.takeIf { it.deletedAt == null } ?: return null
        if (one.projectId != null && note.notebookId != one.projectId) deps.notes.moveToNotebook(id, one.projectId)
        _state.update { it.copy(step = DropStep.DONE, filed = 1 + s.filedAtOnce, skipped = emptyList()) }
        return 1
    }

    private var originalInTrash: String? = null

    fun undo() {
        viewModelScope.launch { undoNow() }
    }

    /** Puts back everything the last File wrote. Returns the number of steps undone. */
    suspend fun undoNow(): Int {
        if (appliedSets.isEmpty()) return 0
        val count = appliedSets.asReversed().sumOf { it.undoAll() }
        appliedSets.clear()
        originalInTrash?.let { deps.notes.restoreFromTrash(it) }
        originalInTrash = null
        _state.update { it.copy(step = DropStep.UNDONE, undone = count) }
        return count
    }

    /** Back to the paste box, keeping the text. */
    fun backToPaste() = _state.update { it.copy(step = DropStep.IDLE, pieces = emptyList(), selected = emptySet(), dropped = emptyList(), notice = null, filedAtOnce = 0) }

    /** Live projects, and the ids of the confidential ones (which never leave the phone). */
    private suspend fun projectsNow(): Pair<List<DropProject>, Set<String>> = withContext(Dispatchers.IO) {
        val live = deps.database.workDao().observeProjects().first().filter { it.kind == "PROJECT" && it.deletedAt == null && it.archivedAt == null }
        val confidential = live.filter { isConfidential(it.propertiesJson) }.map { it.id }.toSet()
        live.filter { it.id !in confidential }.map { DropProject(it.id, it.name) } to confidential
    }

    private fun isConfidential(propertiesJson: String?): Boolean =
        runCatching { JSONObject(propertiesJson ?: "{}").optBoolean("confidential") }.getOrDefault(false)

    companion object {
        private const val ONE_NOTE = "chg_one_"
        const val ALLOWANCE_USED = "This month's ${DropAllowance.FREE_PER_MONTH} pastes are used, so this is split by headings and bullets. See plans for unlimited pastes."
        const val OFFLINE_CHOSEN = "You are in on-device mode, so this is split by headings and bullets. Turn on Internet mode in Settings → AI Engine and Zuri will read it properly."
        const val CLOUD_NOT_READY = "Zuri could not reach the cloud, so this is split by headings and bullets. Nothing was lost. Try again when you are online."
        const val HANDLED = "This project is set to Handle safe things, so Zuri filed the new things at once. Undo puts them all back."
        const val HANDLED_REST = "The rest changes what is already there, so it waits for you."
        const val LOCKED_PROJECT = "You locked this project, so Zuri does not read this. It is kept in the project, on this phone."
    }
}
