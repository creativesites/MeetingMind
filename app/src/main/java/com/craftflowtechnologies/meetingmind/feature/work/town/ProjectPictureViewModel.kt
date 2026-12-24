package com.craftflowtechnologies.meetingmind.feature.work.town

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.work.DeviceWorkModels
import com.craftflowtechnologies.meetingmind.core.work.WorkRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.FactGroup
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectNews
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.ReadOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PictureUiState(
    val loading: Boolean = true,
    val project: ProjectState? = null,
    /** The news as it was when the page was opened; it stays on screen for this visit. */
    val news: ProjectNews? = null,
    val reading: Boolean = false,
    /** Why the page may be behind the notes, in words for the screen. */
    val notice: String? = null
)

class ProjectPictureViewModel(
    application: Application,
    private val projectId: String,
    private val repository: ProjectPictureRepository,
    private val model: suspend () -> LanguageModel?,
    private val toggle: suspend (PictureRow) -> Unit,
    private val changes: Flow<String>? = null
) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(PictureUiState())
    val state: StateFlow<PictureUiState> = _state.asStateFlow()

    init {
        // A task ticked or filed anywhere else changes this page while it is open (D5).
        changes?.let { flow -> viewModelScope.launch { runCatching { flow.distinctUntilChanged().drop(1).collectLatest { kotlinx.coroutines.delay(80); repository.page(projectId)?.let { p -> _state.update { it.copy(project = p) } } } } } }
    }

    fun refresh() = viewModelScope.launch {
        show()
        val before = _state.value.project ?: return@launch
        if (_state.value.reading) return@launch
        if (before.locked) { _state.update { it.copy(notice = LOCKED) }; return@launch }
        if (before.unread == 0 && before.untracked == 0) { _state.update { it.copy(notice = null) }; return@launch }
        _state.update { it.copy(reading = true, notice = null) }
        val outcome = runCatching { repository.refresh(projectId, model()) }.getOrDefault(ReadOutcome.FAILED)
        // A first reading is not news: there was nothing on the page to compare with.
        if (!before.picture.facts.isEmpty() && (outcome == ReadOutcome.READ || outcome == ReadOutcome.PARTLY)) repository.noteChange(before)
        _state.update { it.copy(reading = false, notice = notice(outcome)) }
        show()
    }

    private suspend fun show() {
        val project = repository.page(projectId)
        _state.update { it.copy(loading = false, project = project, news = project?.news?.takeIf { n -> !n.seen } ?: it.news) }
        // Seen once it has been on screen; the lines stay until the person leaves.
        repository.markSeen(projectId)
    }

    fun tick(row: PictureRow) = viewModelScope.launch {
        toggle(row)
        show()
    }

    fun pick(fact: FactGroup, value: String) = viewModelScope.launch {
        repository.pick(projectId, fact, value)
        show()
    }

    fun unpick(fact: FactGroup) = viewModelScope.launch {
        repository.unpick(projectId, fact)
        show()
    }

    /** Reads what is in the database again, after something changed it from this page. */
    fun reload() = viewModelScope.launch { show() }

    companion object {
        const val LOCKED = "You locked this project, so its notes are not sent to the cloud to be read. The page shows its tasks and decisions."
        const val NO_MODEL = "Your newest notes are not on this page yet: reading them needs the cloud model. Turn on Internet mode, or try again when you are online. Your notes are safe and whole."

        fun notice(outcome: ReadOutcome): String? = when (outcome) {
            ReadOutcome.UP_TO_DATE, ReadOutcome.READ -> null
            ReadOutcome.PARTLY -> "Some notes are still to be read. Open the page again to finish."
            ReadOutcome.NO_MODEL -> NO_MODEL
            ReadOutcome.LOCKED -> LOCKED
            ReadOutcome.FAILED -> "Zuri could not read your newest notes just now. They are safe; try again in a moment."
        }

        fun factory(app: Application, projectId: String): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val database = MeetMindDatabase.getInstance(app)
                val prefs = UserPreferencesManager(app)
                val models = DeviceWorkModels(app, LocalModelStorage(app), CloudAi.transport(app)) { prefs.preferencesFlow.first().processingProfile }
                val work = WorkRepository(database)
                return ProjectPictureViewModel(
                    app, projectId, ProjectPictureRepository(database),
                    // Cloud first: the notes are read by the cloud model or not at all.
                    model = { models.route(sensitive = false).takeIf { it.cloud }?.model },
                    toggle = { row -> work.toggle(row.id) },
                    changes = database.workDao().observeWorkVersion()
                ) as T
            }
        }
    }
}
