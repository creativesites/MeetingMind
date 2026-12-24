package com.craftflowtechnologies.meetingmind.feature.personal

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotContext
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotPreview
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotRecipe
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.personal.IdeaCollision
import com.craftflowtechnologies.meetingmind.core.personal.IdeaStage
import com.craftflowtechnologies.meetingmind.core.personal.LifeChapter
import com.craftflowtechnologies.meetingmind.core.personal.PersonalDailyPlan
import com.craftflowtechnologies.meetingmind.core.personal.PersonalGrowthIntelligence
import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import com.craftflowtechnologies.meetingmind.core.personal.PersonalRepository
import com.craftflowtechnologies.meetingmind.core.personal.PersonalRhythmScheduler
import com.craftflowtechnologies.meetingmind.core.personal.PersonalVaultIntegrations
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.tasks.Task
import com.craftflowtechnologies.meetingmind.core.tasks.TaskRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class PersonalTab(val label: String) {
    JOURNAL("Journal"),
    IDEAS("Ideas"),
    VAULT("Vault")
}

enum class JournalViewMode(val label: String) {
    STREAM("Stream"),
    VOLUMES("3D Volumes"),
    MOSAIC("Calendar")
}

data class SanctuaryUiState(
    val todayEpochDay: Long = 0L,
    val dailyPlan: PersonalDailyPlan = PersonalDailyPlan(0L),
    val journalNotes: List<Note> = emptyList(),
    val ideaNotes: List<Note> = emptyList(),
    val ideaCollision: IdeaCollision? = null,
    val growthPlaybooks: List<Note> = emptyList(),
    val lifeChapters: List<LifeChapter> = emptyList(),
    val innerCirclePeople: List<PersonEntity> = emptyList(),
    val mentionsByPersonId: Map<String, List<Pair<Note, String>>> = emptyMap(),
    val personalTasks: List<Task> = emptyList(),
    val timeCapsules: List<Note> = emptyList(),
    val obsidianVaultLabel: String? = null,
    val lastObsidianSyncMs: Long = 0L,
    val isAutopilotRunning: Boolean = false,
    val isReady: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class SanctuaryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val db = MeetMindDatabase.getInstance(application)
    private val noteRepo = NoteRepository(application, db)
    private val repo = PersonalRepository(application)
    private val taskRepo = TaskRepository(db.taskDao(), db.peopleDao())

    private val _selectedTab = MutableStateFlow(PersonalTab.JOURNAL)
    val selectedTab: StateFlow<PersonalTab> = _selectedTab.asStateFlow()

    private val _journalViewMode = MutableStateFlow(JournalViewMode.STREAM)
    val journalViewMode: StateFlow<JournalViewMode> = _journalViewMode.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _obsidianMeta = MutableStateFlow(
        if (PersonalVaultIntegrations.getPinnedObsidianUri(application) != null) {
            PersonalVaultIntegrations.getPinnedObsidianLabel(application) to PersonalVaultIntegrations.getLastSyncMs(application)
        } else {
            null to 0L
        }
    )

    private val _isAutopilotRunning = MutableStateFlow(false)

    /** Dynamic current local epoch day — refreshes cleanly across midnight via [refreshTodayIfNeeded]. */
    private val _todayDay = MutableStateFlow(repo.todayEpochDay())

    /** Pairs already linked into Story Threads or dismissed by the user so collisions never repeat. */
    private val _excludedCollisionPairs = MutableStateFlow<Set<Pair<String, String>>>(emptySet())

    init {
        viewModelScope.launch {
            runCatching { _excludedCollisionPairs.value = repo.getStoryThreadLinkedPairs() }
        }
    }

    /** Call when the screen resumes or becomes visible so midnight rollover updates today's intention. */
    fun refreshTodayIfNeeded() {
        val current = repo.todayEpochDay()
        if (_todayDay.value != current) {
            _todayDay.value = current
        }
    }

    private val planFlow = _todayDay.flatMapLatest { day -> repo.observeDailyPlan(day).map { day to it } }

    private val notesFlow = combine(
        repo.observeJournalNotes(),
        repo.observeIdeaNotes(),
        repo.observeGrowthPlaybooks(),
        repo.observeLifeChapters()
    ) { journals, ideas, playbooks, chapters -> NotesBundle(journals, ideas, playbooks, chapters) }

    private val lifeToolsFlow = combine(
        repo.observeInnerCirclePeople(),
        taskRepo.observeTasks().map { all -> all.filter { it.space == NotebookSpace.PERSONAL.name } },
        _obsidianMeta,
        _isAutopilotRunning
    ) { people, tasks, obsidian, autopilotRunning ->
        LifeToolsBundle(people, tasks, obsidian.first, obsidian.second, autopilotRunning)
    }

    val uiState: StateFlow<SanctuaryUiState> = combine(
        planFlow,
        notesFlow,
        lifeToolsFlow,
        _excludedCollisionPairs
    ) { (todayDay, plan), n, lt, excludedPairs ->
        val capsules = n.journals.filter { !it.metadata[PersonalNoteMeta.CAPSULE_UNLOCK_AT_MS].isNullOrBlank() }
        val regularJournals = n.journals.filter { it.metadata[PersonalNoteMeta.CAPSULE_UNLOCK_AT_MS].isNullOrBlank() }

        val collision = PersonalGrowthIntelligence.findBestIdeaCollision(
            ideas = n.ideas,
            excludedPairs = excludedPairs
        )

        val allPersonalNotes = regularJournals + n.ideas
        val mentionsByPerson = lt.people.associate { person ->
            person.id to repo.findMentionsForPerson(person.name, allPersonalNotes)
        }

        SanctuaryUiState(
            todayEpochDay = todayDay,
            dailyPlan = plan,
            journalNotes = regularJournals,
            ideaNotes = n.ideas,
            ideaCollision = collision,
            growthPlaybooks = n.playbooks,
            lifeChapters = n.chapters,
            innerCirclePeople = lt.people,
            mentionsByPersonId = mentionsByPerson,
            personalTasks = lt.personalTasks,
            timeCapsules = capsules,
            obsidianVaultLabel = lt.obsidianVaultLabel,
            lastObsidianSyncMs = lt.lastObsidianSyncMs,
            isAutopilotRunning = lt.isAutopilotRunning,
            isReady = true
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SanctuaryUiState(todayEpochDay = _todayDay.value))

    fun selectTab(tab: PersonalTab) { _selectedTab.value = tab }

    fun selectJournalViewMode(mode: JournalViewMode) { _journalViewMode.value = mode }
    fun dismissBanner() { _statusBanner.value = null }
    fun showInfoBanner(message: String) { _statusBanner.value = message }

    fun setTodayIntention(text: String) {
        val day = _todayDay.value
        viewModelScope.launch {
            repo.setTodayIntention(text, epochDay = day, stitchIntoJournal = true)
            _statusBanner.value = "Today's intention saved to your Journal."
        }
    }

    suspend fun getNote(noteId: String): Note? = repo.getNote(noteId)

    fun saveQuickJournalEntry(heading: String, text: String, onSaved: (String) -> Unit = {}) {
        if (text.isBlank()) return
        val day = _todayDay.value
        viewModelScope.launch {
            val (noteId, _) = repo.stitchEntryIntoDayPage(
                epochDay = day,
                sectionHeading = heading,
                bodyText = text
            )
            _statusBanner.value = "Added to Today's Journal."
            onSaved(noteId)
        }
    }

    fun captureQuickSpark(title: String, body: String, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val note = repo.captureQuickSpark(title, body)
            _statusBanner.value = "Spark saved to your Idea Studio."
            onCreated(note.id)
        }
    }

    fun advanceIdeaStage(noteId: String, stage: IdeaStage) {
        viewModelScope.launch {
            repo.advanceIdeaStage(noteId, stage)
        }
    }

    fun sealTimeCapsule(title: String, body: String, daysAhead: Int, label: String) {
        if (body.isBlank()) return
        viewModelScope.launch {
            val unlockAt = System.currentTimeMillis() + daysAhead.coerceAtLeast(1) * 86_400_000L
            val created = repo.sealTimeCapsule(title, body, unlockAt, label)
            PersonalRhythmScheduler.scheduleTimeCapsuleUnlock(app, created.id, created.title, unlockAt)
            _statusBanner.value = "Time capsule sealed until $label."
        }
    }

    fun createLifeChapter(title: String, subtitle: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val ch = repo.createLifeChapter(title, subtitle)
            _statusBanner.value = "Opened new Life Chapter: \"${ch.title}\"."
        }
    }

    fun observeNotesInChapter(chapterId: String): Flow<List<Note>> =
        repo.observeNotesInChapter(chapterId)

    fun assignNoteToChapter(noteId: String, chapterId: String?, chapterTitle: String?) {
        viewModelScope.launch {
            repo.assignNoteToChapter(noteId, chapterId)
            _statusBanner.value = if (chapterTitle != null) {
                "Added note to \"$chapterTitle\"."
            } else {
                "Removed note from chapter."
            }
        }
    }

    fun archiveLifeChapter(chapterId: String, title: String) {
        viewModelScope.launch {
            repo.archiveLifeChapter(chapterId)
            _statusBanner.value = "Archived Life Chapter \"$title\"."
        }
    }

    fun graduateIdeaToChapter(ideaNoteId: String) {
        viewModelScope.launch {
            val ch = repo.graduateIdeaToLifeChapter(ideaNoteId)
            if (ch != null) {
                _statusBanner.value = "Graduated spark into Life Chapter \"${ch.title}\"."
            }
        }
    }

    fun connectCollidedIdeas(firstId: String, secondId: String) {
        viewModelScope.launch {
            repo.connectIdeasIntoThread(firstId, secondId)
            _excludedCollisionPairs.value = _excludedCollisionPairs.value +
                PersonalGrowthIntelligence.canonicalPair(firstId, secondId)
            _statusBanner.value = "Connected both sparks into a Story Thread."
        }
    }

    fun dismissIdeaCollision(firstId: String, secondId: String) {
        _excludedCollisionPairs.value = _excludedCollisionPairs.value +
            PersonalGrowthIntelligence.canonicalPair(firstId, secondId)
    }

    // ---- Track 1: Reply to Past Memory ----

    fun replyToPastMemory(pastNoteId: String, replyText: String, onCreated: (String) -> Unit = {}) {
        if (replyText.isBlank()) return
        viewModelScope.launch {
            val created = repo.replyToPastMemory(pastNoteId, replyText)
            if (created != null) {
                _statusBanner.value = "Reply linked to your memory."
                onCreated(created.id)
            }
        }
    }

    // ---- Track 2: Inner Circle & Personal Life Lists ----

    fun addInnerCirclePerson(name: String, relationship: String, notes: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val saved = repo.addInnerCirclePerson(name, relationship, notes)
            _statusBanner.value = "Added ${saved.name} to your Inner Circle."
        }
    }

    fun addPersonalTask(title: String) {
        val clean = title.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            taskRepo.save(
                Task(
                    id = "",
                    title = clean,
                    space = NotebookSpace.PERSONAL.name
                )
            )
        }
    }

    fun togglePersonalTask(taskId: String) {
        viewModelScope.launch {
            taskRepo.toggleDone(taskId)
        }
    }

    // ---- Track 3: Obsidian Vault Sync, Day One Import & Personal Pro Autopilot ----

    fun pinObsidianFolder(treeUri: String, label: String) {
        PersonalVaultIntegrations.savePinnedObsidianVault(app, treeUri, label)
        _obsidianMeta.value = label to PersonalVaultIntegrations.getLastSyncMs(app)
        _statusBanner.value = "Pinned Obsidian vault: $label."
    }

    fun syncObsidianVault() {
        viewModelScope.launch {
            val notes = uiState.value.journalNotes + uiState.value.ideaNotes + uiState.value.growthPlaybooks
            if (notes.isEmpty()) {
                _statusBanner.value = "No Personal journals or ideas to sync yet."
                return@launch
            }
            val written = PersonalVaultIntegrations.syncNotesToPinnedObsidian(app, noteRepo, notes)
            val ts = PersonalVaultIntegrations.getLastSyncMs(app)
            _obsidianMeta.value = PersonalVaultIntegrations.getPinnedObsidianLabel(app) to ts
            _statusBanner.value = if (written > 0) {
                "Synced $written Markdown ${if (written == 1) "file" else "files"} to Obsidian."
            } else {
                "Could not write to the pinned folder — try re-selecting your Obsidian folder."
            }
        }
    }

    fun importDayOneJson(rawJson: String) {
        if (rawJson.isBlank()) return
        viewModelScope.launch {
            val count = PersonalVaultIntegrations.importDayOneEntries(noteRepo, rawJson)
            _statusBanner.value = if (count > 0) {
                "Imported $count Day One ${if (count == 1) "entry" else "entries"} into your private Journal."
            } else {
                "No valid Day One entries found in that file."
            }
        }
    }

    fun runPersonalAutopilot(recipe: AutopilotRecipe, onResultNoteCreated: (String) -> Unit = {}) {
        if (_isAutopilotRunning.value) return
        viewModelScope.launch {
            _isAutopilotRunning.value = true
            try {
                val state = uiState.value
                val corpusNotes = when (recipe) {
                    AutopilotRecipe.IDEA_TO_ACTION_BLUEPRINT -> state.ideaNotes.take(3)
                    AutopilotRecipe.EVENING_STOIC_DEBRIEF -> state.journalNotes.take(2)
                    else -> (state.journalNotes.take(10) + state.ideaNotes.take(4))
                }.filter { it.plainText.isNotBlank() }

                if (corpusNotes.isEmpty()) {
                    _statusBanner.value = "Record or write at least one journal or spark before running ${recipe.label}."
                    return@launch
                }

                val combinedText = corpusNotes.joinToString("\n\n---\n\n") { n ->
                    "# ${n.title.ifBlank { n.workflow.displayName }}\n${n.plainText}"
                }
                val primary = corpusNotes.first()
                val targetWorkflow = if (recipe == AutopilotRecipe.IDEA_TO_ACTION_BLUEPRINT) RecordingType.IDEA else RecordingType.JOURNAL
                val gathered = AutopilotContext(
                    preview = AutopilotPreview(
                        sessionTitle = when (recipe) {
                            AutopilotRecipe.WEEKLY_LIFE_LETTER -> "Personal Synthesis · Recent Entries"
                            AutopilotRecipe.THERAPY_OR_COACHING_PREP -> "Session Prep · Recent Reflections"
                            else -> primary.title.ifBlank { recipe.label }
                        },
                        workflow = targetWorkflow,
                        recommendedRecipe = recipe,
                        wordCount = combinedText.split(Regex("\\s+")).count { it.isNotBlank() },
                        existingOpenTasks = state.personalTasks.count { !it.done },
                        speakerCount = 1,
                        noteId = primary.id,
                        meetingId = null,
                        notebookId = primary.notebookId,
                        stayOnDeviceOnly = false
                    ),
                    sourceText = combinedText,
                    unlocked = AutopilotWorkspace.isUnlocked(app)
                )

                when (val res = AutopilotWorkspace.runRecipe(app, gathered, recipe)) {
                    is AiResult.Success -> {
                        val noteId = AutopilotWorkspace.saveRecapAsNote(
                            context = app,
                            result = res.value,
                            workflow = targetWorkflow,
                            notebookId = primary.notebookId
                        )
                        _statusBanner.value = "${recipe.label} saved to your Personal space."
                        onResultNoteCreated(noteId)
                    }
                    is AiResult.ModelUnavailable -> {
                        _statusBanner.value = res.message
                    }
                    is AiResult.Failed -> {
                        _statusBanner.value = res.message.ifBlank { "Couldn't finish ${recipe.label} right now." }
                    }
                    is AiResult.DeviceUnsupported -> {
                        _statusBanner.value = res.reason
                    }
                    is AiResult.InsufficientMemory -> {
                        _statusBanner.value = "Not enough free memory to run ${recipe.label} right now."
                    }
                    is AiResult.InsufficientStorage -> {
                        _statusBanner.value = "Not enough free storage to run ${recipe.label} right now."
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Gathering notes or writing the result can fail; say so instead of taking the app down.
                _statusBanner.value = "Couldn't finish ${recipe.label} right now."
            } finally {
                _isAutopilotRunning.value = false
            }
        }
    }

    private data class NotesBundle(
        val journals: List<Note>,
        val ideas: List<Note>,
        val playbooks: List<Note>,
        val chapters: List<LifeChapter>
    )

    private data class LifeToolsBundle(
        val people: List<PersonEntity>,
        val personalTasks: List<Task>,
        val obsidianVaultLabel: String?,
        val lastObsidianSyncMs: Long,
        val isAutopilotRunning: Boolean
    )
}
