package com.craftflowtechnologies.meetingmind.feature.work.drop

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.work.DropAllowance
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
    val freeLeft: Int? = null
)

/** Plain labels for one piece. Kept pure so the review rows are tested without the screen. */
object DropRows {
    fun kindLabel(c: Change): String = when (c) {
        is Change.CreateNote -> "NOTE"
        is Change.CreateTask -> listOfNotNull("TASK", c.ownerName?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()).joinToString(" · ")
        is Change.CreateItem -> c.kind.name.replace('_', ' ')
        else -> "CHANGE"
    }

    fun titleOf(c: Change): String = when (c) {
        is Change.CreateNote -> c.title
        is Change.CreateTask -> c.title
        is Change.CreateItem -> c.text
        else -> c.label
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
    fun oneNote(text: String, id: String): Change.CreateNote {
        val first = text.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
        val title = first.replace(Regex("^#+\\s*"), "").take(DropSplitter.TITLE_MAX).ifBlank { "Dropped text" }
        return Change.CreateNote(
            id = id, label = "Keep it as one note", source = ChangeSource(label = first.ifBlank { title }),
            title = title, markdown = text.trim(), projectId = null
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
    val zone: ZoneId = ZoneId.systemDefault()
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
                models = { workModels.forPack(sensitive = false) },
                unlimited = {
                    DropAllowance.unlimited(
                        canDeepSynthesis = FeatureGate.can(Capability.DEEP_SYNTHESIS),
                        closedTesting = TieringModeStore.current(app) == TieringMode.CLOSED_TESTING
                    )
                },
                tally = PrefsDropTallyStore(app),
            )
        }
    }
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

    private val applier = ChangeApplier(deps.database, deps.notes, deps.clock)
    private var applied: AppliedChangeSet? = null

    init {
        DropItInHandoff.takeText()?.let { text -> _state.update { it.copy(text = text) } }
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

    fun setText(text: String) = _state.update { it.copy(text = text) }

    fun split() {
        viewModelScope.launch { splitNow() }
    }

    /** Sorts the pasted text. Cloud drops are counted for Free plans; a fallback split is not. */
    suspend fun splitNow() {
        val text = _state.value.text
        if (text.isBlank()) return
        _state.update { it.copy(step = DropStep.READING, notice = null) }
        val (safe, confidential) = projectsNow()
        val now = deps.clock()
        val month = DropAllowance.monthOf(now, deps.zone)
        val unlimited = deps.unlimited()
        val stored = deps.tally.read()
        val allowed = DropAllowance.mayUseCloud(unlimited, stored, month)
        val model = if (allowed) deps.models() else null
        val result = deps.splitter.split(text, safe, confidential, model)
        if (result.usedModel && !unlimited) deps.tally.write(DropAllowance.spend(stored, month, unlimited))
        val notice = when {
            !allowed && !unlimited -> ALLOWANCE_USED
            else -> result.notice
        }
        _state.update {
            it.copy(
                step = DropStep.REVIEW,
                pieces = result.set.changes,
                selected = result.set.changes.map { c -> c.id }.toSet(),
                dropped = result.dropped,
                projects = safe,
                notice = notice,
                filed = 0,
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

    /** "Keep it as one note instead": the whole paste becomes a single note, nothing filed to a project. */
    fun keepAsOneNote() {
        val text = _state.value.text
        if (text.isBlank()) return
        val note = DropRows.oneNote(text, "chg_one_${UUID.randomUUID()}")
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
        val validated = deps.validator.validate(ChangeSet("drop_${UUID.randomUUID()}", "Dropped text", chosen, deps.clock()))
        val result = applier.apply(validated.kept)
        applied = result
        val skipped = validated.dropped.map { SkippedChange(it.change, it.reason) } + result.skipped
        _state.update { it.copy(step = DropStep.DONE, filed = result.applied.size, skipped = skipped) }
        return result.applied.size
    }

    fun undo() {
        viewModelScope.launch { undoNow() }
    }

    /** Puts back everything the last File wrote. Returns the number of steps undone. */
    suspend fun undoNow(): Int {
        val last = applied ?: return 0
        val count = last.undoAll()
        _state.update { it.copy(step = DropStep.UNDONE, undone = count) }
        return count
    }

    /** Back to the paste box, keeping the text. */
    fun backToPaste() = _state.update { it.copy(step = DropStep.IDLE, pieces = emptyList(), selected = emptySet(), dropped = emptyList(), notice = null) }

    /** Live projects, and the ids of the confidential ones (which never leave the phone). */
    private suspend fun projectsNow(): Pair<List<DropProject>, Set<String>> = withContext(Dispatchers.IO) {
        val live = deps.database.workDao().observeProjects().first().filter { it.kind == "PROJECT" && it.deletedAt == null && it.archivedAt == null }
        val confidential = live.filter { isConfidential(it.propertiesJson) }.map { it.id }.toSet()
        live.filter { it.id !in confidential }.map { DropProject(it.id, it.name) } to confidential
    }

    private fun isConfidential(propertiesJson: String?): Boolean =
        runCatching { JSONObject(propertiesJson ?: "{}").optBoolean("confidential") }.getOrDefault(false)

    companion object {
        const val ALLOWANCE_USED = "This month's ${DropAllowance.FREE_PER_MONTH} smart drops are used. This is split by headings and bullets. See plans for unlimited drops."
    }
}
