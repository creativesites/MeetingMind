package com.craftflowtechnologies.meetingmind.feature.processing

import androidx.compose.material3.TextButton

import androidx.compose.material3.AlertDialog

import androidx.compose.material.icons.filled.KeyboardArrowDown

import android.app.Application
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.ai.pipeline.MeetingProcessingWorker
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.model.ProcessingStage
import com.craftflowtechnologies.meetingmind.core.ui.SectionCard
import com.craftflowtechnologies.meetingmind.ui.theme.SuccessGreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.PaddingValues
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.util.UUID

data class ProcessingUiState(
    val stepTitle: String = "Getting ready",
    val recordingTitle: String = "",
    val progressPercent: Int = 0,
    val currentStageIndex: Int = 0,
    /** The engine's real stage, which the type-derived rows are drawn from. */
    val stage: ProcessingStage? = null,
    val isComplete: Boolean = false,
    val isQueued: Boolean = false,
    val error: String? = null,
    /** True when processing stopped because a required local AI model isn't installed yet.
     * The recording itself is always saved regardless — this never means the audio was lost. */
    val modelRequired: Boolean = false,
    val modelRequiredMessage: String? = null
)

/**
 * Processing now runs as real background work ([MeetingProcessingWorker] via [WorkManager])
 * instead of a `viewModelScope` coroutine — it survives this screen (and this ViewModel) being
 * destroyed by navigation, app minimization, or the screen locking. This ViewModel only observes
 * [WorkInfo] and reflects real, typed state; it never advances processing itself.
 *
 * Critically, [uiState] is not the source of truth for "is this recording being processed" —
 * WorkManager's own persisted state is. [hasActiveWork] must always be checked before this screen
 * shows any "start processing" affordance: a plain in-memory/Compose flag reset by the process
 * being recreated (backgrounding, low memory, a cold reopen landing back on this route) would
 * otherwise let the user re-trigger [startPipeline] for a recording that is already running in
 * the background, enqueuing a second real job for the same meeting.
 */
class ProcessingViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MeetMindDatabase.getInstance(application)
    private val userPrefs = UserPreferencesManager(application)
    private val workManager = WorkManager.getInstance(application)
    private val meetingRepository = com.craftflowtechnologies.meetingmind.core.repository.MeetingRepository(application, database)

    /** Where the work runs, for the header. */
    val processingProfile: StateFlow<com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile> = userPrefs.preferencesFlow
        .map { it.processingProfile }
        .stateIn(viewModelScope, SharingStarted.Eagerly, com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.OFFLINE)

    private val _uiState = MutableStateFlow(ProcessingUiState())
    val uiState: StateFlow<ProcessingUiState> = _uiState.asStateFlow()

    private var workId: UUID? = null
    private var lastMeetingId: String? = null

    /** The parts of a long recording already transcribed, while the rest is still in progress. */
    fun partialTranscript(meetingId: String) = database.transcriptDao().getSegmentsForMeeting(meetingId)
        .map { list -> list.filter { it.id.startsWith("partial_") }.map { it.text } }

    /** What MeetingMind already knows about this recording — type and any speaker-count
     * preference already captured at recording/import time (or a previous attempt at this
     * screen). Used to decide whether the second-chance speaker-count prompt is needed at all. */
    suspend fun loadRecordingContext(meetingId: String): com.craftflowtechnologies.meetingmind.core.model.RecordingContext {
        val entity = database.meetingDao().getMeetingById(meetingId)
        val recordingType = entity?.recordingType?.let {
            runCatching { com.craftflowtechnologies.meetingmind.core.model.RecordingType.valueOf(it) }.getOrNull()
        } ?: com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL
        return com.craftflowtechnologies.meetingmind.core.model.RecordingContext(
            recordingType = recordingType,
            speakerCountPreference = entity?.speakerCountPreference,
            customContext = entity?.customContext
        )
    }

    /** The pre-flight for this recording, or null when it should not be shown (see [PreflightRule.shouldAsk]). */
    suspend fun preflightFor(meetingId: String, durationMs: Long): com.craftflowtechnologies.meetingmind.core.usage.PreflightFacts? {
        val app = getApplication<Application>()
        if (com.craftflowtechnologies.meetingmind.core.usage.MeetingProcessingChoices.get(app, meetingId) != null) return null
        val profile = userPrefs.preferencesFlow.first().processingProfile
        val allowed = com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy.forMeeting(app, meetingId, profile) ==
            com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET
        val cloud = allowed && com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(app).refreshConfigured()
        val facts = com.craftflowtechnologies.meetingmind.core.usage.PreflightRule.facts(
            usage = com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter.state.value,
            closedTesting = com.craftflowtechnologies.meetingmind.core.billing.ClosedTesting.allAccess,
            cloudWouldBeUsed = cloud,
            durationMs = durationMs
        )
        return facts.takeIf {
            com.craftflowtechnologies.meetingmind.core.usage.PreflightRule.shouldAsk(it, com.craftflowtechnologies.meetingmind.core.usage.AiRoutingPrefsStore.load(app))
        }
    }

    /** Saves the pre-flight's choice for this meeting, and for every long recording when "always" is ticked. */
    suspend fun saveProcessingChoice(meetingId: String, choice: com.craftflowtechnologies.meetingmind.core.usage.ProcessingChoice, remember: Boolean) {
        val app = getApplication<Application>()
        com.craftflowtechnologies.meetingmind.core.usage.MeetingProcessingChoices.set(app, meetingId, choice)
        if (remember) {
            val prefs = com.craftflowtechnologies.meetingmind.core.usage.AiRoutingPrefsStore.load(app)
            com.craftflowtechnologies.meetingmind.core.usage.AiRoutingPrefsStore.save(app, prefs.copy(longRecordingChoice = choice))
        }
    }

    /** Persists the second-chance prompt's answer so a retry (or reopening this screen) never
     * has to ask again. */
    fun persistSpeakerCountPreference(meetingId: String, speakerCount: Int?) {
        viewModelScope.launch { meetingRepository.updateSpeakerCountPreference(meetingId, speakerCount) }
    }

    /** True when a real, not-yet-finished WorkManager job already exists for [meetingId] —
     * ENQUEUED, BLOCKED (queued behind another recording), or RUNNING. Checked once (a snapshot,
     * not a subscription) so the caller can decide, before showing anything, whether to attach to
     * that job's live progress or offer to start a brand new one. */
    private suspend fun hasActiveWork(meetingId: String): Boolean {
        val infos = workManager.getWorkInfosByTagFlow(MeetingProcessingWorker.meetingWorkTag(meetingId)).first()
        return infos.any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED || it.state == WorkInfo.State.RUNNING }
    }

    /** Entry point for the screen: attaches to an already-running job for [meetingId] if one
     * exists, without enqueuing anything new; returns false (and does nothing else) when there is
     * none, letting the caller decide whether to show the speaker-count picker and eventually call
     * [startPipeline] for a genuinely fresh run. */
    suspend fun attachIfAlreadyRunning(meetingId: String, onComplete: (String) -> Unit): Boolean {
        val infos = workManager.getWorkInfosByTagFlow(MeetingProcessingWorker.meetingWorkTag(meetingId)).first()
        val active = infos.firstOrNull {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED || it.state == WorkInfo.State.RUNNING
        } ?: return false

        val meetingTitle = database.meetingDao().getMeetingById(meetingId)?.title ?: "Recording"
        _uiState.value = _uiState.value.copy(recordingTitle = meetingTitle)
        lastMeetingId = meetingId
        workId = active.id
        viewModelScope.launch { observeWork(active.id, meetingId, onComplete) }
        return true
    }

    fun startPipeline(
        meetingId: String,
        audioPath: String,
        durationMs: Long,
        expectedSpeakerCount: Int?,
        onComplete: (String) -> Unit
    ) {
        viewModelScope.launch {
            // Belt-and-suspenders: even if the caller already checked, never enqueue a second
            // real job for a meeting that already has one in flight.
            if (hasActiveWork(meetingId)) {
                attachIfAlreadyRunning(meetingId, onComplete)
                return@launch
            }

            val existing = database.meetingDao().getMeetingById(meetingId)
            val meetingTitle = existing?.title ?: "Recording"
            // Running again after a failure, a model download or for a redo: its arrival nods (signature moments §4).
            if (existing?.status in setOf(MeetingStatus.ERROR.name, MeetingStatus.MODEL_REQUIRED.name, MeetingStatus.READY.name)) {
                com.craftflowtechnologies.meetingmind.feature.moments.RetriedNotes.mark(getApplication(), meetingId)
            }
            _uiState.value = ProcessingUiState(recordingTitle = meetingTitle)
            lastMeetingId = meetingId
            val id = com.craftflowtechnologies.meetingmind.ai.pipeline.ProcessingScheduler.enqueue(
                getApplication(), meetingId, audioPath, durationMs, expectedSpeakerCount
            ) ?: run {
                _uiState.value = _uiState.value.copy(error = "This recording's audio could not be found.")
                return@launch
            }
            workId = id
            observeWork(id, meetingId, onComplete)
        }
    }

    private suspend fun observeWork(id: UUID, meetingId: String, onComplete: (String) -> Unit) {
        workManager.getWorkInfoByIdFlow(id).collect { info ->
            if (info == null) return@collect
            when (info.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> {
                    _uiState.value = _uiState.value.copy(isQueued = true, stepTitle = "Waiting for another recording to finish processing...")
                }
                WorkInfo.State.RUNNING -> {
                    val step = info.progress.getString(MeetingProcessingWorker.KEY_PROGRESS_STEP)
                    val percent = info.progress.getInt(MeetingProcessingWorker.KEY_PROGRESS_PERCENT, _uiState.value.progressPercent)
                    val stageName = info.progress.getString(MeetingProcessingWorker.KEY_PROGRESS_STAGE)
                    val stage = stageName?.let { runCatching { ProcessingStage.valueOf(it) }.getOrNull() }
                    if (step != null && stage != null) {
                        _uiState.value = ProcessingUiState(
                            stepTitle = step,
                            recordingTitle = _uiState.value.recordingTitle,
                            progressPercent = percent,
                            currentStageIndex = stageIndexFor(stage),
                            stage = stage,
                            isQueued = false
                        )
                    } else {
                        _uiState.value = _uiState.value.copy(isQueued = false)
                    }
                }
                WorkInfo.State.SUCCEEDED -> {
                    val status = info.outputData.getString(MeetingProcessingWorker.KEY_RESULT_STATUS)
                    if (status == MeetingStatus.MODEL_REQUIRED.name) {
                        _uiState.value = ProcessingUiState(
                            stepTitle = "Recording saved",
                            recordingTitle = _uiState.value.recordingTitle,
                            progressPercent = 100,
                            currentStageIndex = 1,
                            isComplete = true,
                            modelRequired = true,
                            modelRequiredMessage = "Waiting for Hearing. Add it and this recording finishes on its own."
                        )
                    } else if (status == MeetingStatus.ERROR.name) {
                        // The work finishes "successfully" even when the recording failed (so the
                        // recordings queued behind it still run); the recording's own status says
                        // it failed, and the job row says why.
                        val job = database.processingJobDao().getJobForMeeting(meetingId).first()
                        _uiState.value = _uiState.value.copy(
                            stepTitle = "Processing failed",
                            error = job?.errorMessage ?: "Processing didn't finish.",
                            isQueued = false
                        )
                    } else {
                        _uiState.value = ProcessingUiState(
                            stepTitle = "All AI tasks completed successfully!",
                            recordingTitle = _uiState.value.recordingTitle,
                            progressPercent = 100,
                            currentStageIndex = 5,
                            isComplete = true
                        )
                        onComplete(meetingId)
                    }
                }
                WorkInfo.State.FAILED -> {
                    val error = info.outputData.getString(MeetingProcessingWorker.KEY_ERROR)
                    _uiState.value = _uiState.value.copy(
                        stepTitle = "Processing failed",
                        error = error ?: "Unknown error",
                        isQueued = false
                    )
                }
                WorkInfo.State.CANCELLED -> {
                    _uiState.value = _uiState.value.copy(
                        stepTitle = "Processing cancelled",
                        error = "Processing cancelled",
                        isQueued = false
                    )
                }
            }
        }
    }

    private fun stageIndexFor(stage: ProcessingStage): Int = when (stage) {
        ProcessingStage.IDLE, ProcessingStage.PREPARING_AUDIO -> 0
        ProcessingStage.DETECTING_SPEECH -> 1
        ProcessingStage.TRANSCRIBING -> 2
        ProcessingStage.DIARIZING, ProcessingStage.CLEANING_TRANSCRIPT -> 3
        ProcessingStage.ANALYZING -> 4
        ProcessingStage.SAVING_RESULTS, ProcessingStage.COMPLETED -> 5
        ProcessingStage.FAILED, ProcessingStage.CANCELLED -> 5
    }

    /** Stops the background work — WorkManager propagates this as coroutine cancellation inside
     * the worker, which the pipeline's NonCancellable cleanup honours. */
    /** Writes the kept moments into the video's note and lets the live view go. */
    suspend fun keepVideoMoments(meetingId: String, kept: List<com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment>) {
        val app = getApplication<android.app.Application>()
        val db = com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(app)
        db.meetingDao().getMeetingById(meetingId)?.noteId?.let { noteId ->
            com.craftflowtechnologies.meetingmind.feature.youtube.keepMoments(
                com.craftflowtechnologies.meetingmind.core.repository.NoteRepository(app, db), noteId, kept
            )
        }
        com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLiveFeed.clear(meetingId)
    }

    fun cancelPipeline() {
        lastMeetingId?.let { com.craftflowtechnologies.meetingmind.ai.pipeline.ProcessingScheduler.cancel(getApplication(), it) }
        workId?.let { workManager.cancelWorkById(it) }
        _uiState.value = _uiState.value.copy(error = "Processing cancelled by user")
    }

    /** What the recording's own record says, before anything is started. */
    enum class Existing { READY, NEEDS_MODEL, FAILED, INTERRUPTED, NOT_STARTED }

    suspend fun existingOutcome(meetingId: String): Existing {
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return Existing.NOT_STARTED
        _uiState.value = _uiState.value.copy(recordingTitle = meeting.title)
        lastMeetingId = meetingId
        return when (meeting.status) {
            MeetingStatus.READY.name -> Existing.READY
            MeetingStatus.MODEL_REQUIRED.name -> Existing.NEEDS_MODEL
            MeetingStatus.PROCESSING.name -> Existing.INTERRUPTED
            MeetingStatus.ERROR.name -> {
                val job = database.processingJobDao().getJobForMeeting(meetingId).first()
                _uiState.value = _uiState.value.copy(stepTitle = "Processing stopped", error = job?.errorMessage ?: "Processing didn't finish.")
                Existing.FAILED
            }
            else -> Existing.NOT_STARTED
        }
    }

    fun showNeedsModel() {
        _uiState.value = ProcessingUiState(
            stepTitle = "Recording saved",
            recordingTitle = _uiState.value.recordingTitle,
            progressPercent = 100,
            currentStageIndex = 1,
            isComplete = true,
            modelRequired = true,
            modelRequiredMessage = "Download the offline speech recognition model to transcribe this recording on your device."
        )
    }

    /** A deliberate new attempt — only reachable from the FAILED state's Retry action, i.e. only
     * once WorkManager itself confirms nothing is still active for this meeting. */
    fun retry(audioPath: String, durationMs: Long, expectedSpeakerCount: Int?, onComplete: (String) -> Unit) {
        val meetingId = lastMeetingId ?: return
        _uiState.value = ProcessingUiState(recordingTitle = _uiState.value.recordingTitle)
        startPipeline(meetingId, audioPath, durationMs, expectedSpeakerCount, onComplete)
    }
}

/** [Checking] is a brief, real "is a job for this meeting already running?" lookup — never
 * skipped — so a screen re-entered after the app was backgrounded/recreated never shows the
 * speaker-count picker (and its "start processing" action) while a real job is already in flight
 * for the same recording. Only [Picker] can lead to a fresh [ProcessingViewModel.startPipeline] call. */
private enum class ProcessingScreenPhase { Checking, Preflight, Picker, Running }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProcessingScreen(
    viewModel: ProcessingViewModel,
    meetingId: String,
    audioPath: String,
    durationMs: Long,
    onNavigateBack: () -> Unit,
    onProcessingComplete: (meetingId: String) -> Unit,
    onNavigateToModels: () -> Unit = {},
    onSeePlans: () -> Unit = {}
) {
    // Locked means locked everywhere: a journal recording's progress asks for the journal lock.
    val lockContext = androidx.compose.ui.platform.LocalContext.current
    if (com.craftflowtechnologies.meetingmind.feature.personal.journal.journalItemLocked(meetingId, { com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalKinds.ofMeeting(lockContext, meetingId) }, onNavigateBack)) return
    val state by viewModel.uiState.collectAsState()
    var phase by remember(meetingId) { mutableStateOf(ProcessingScreenPhase.Checking) }
    var preflight by remember(meetingId) { mutableStateOf<com.craftflowtechnologies.meetingmind.core.usage.PreflightFacts?>(null) }
    val scope = rememberCoroutineScope()
    // A video gets its own watching screen, and its moments to choose from before the note opens.
    val video = remember(audioPath) { com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.parse(audioPath) }
    var deck by remember(meetingId) { mutableStateOf<List<com.craftflowtechnologies.meetingmind.core.youtube.YouTubeMoment>?>(null) }
    fun finish(id: String) {
        val found = com.craftflowtechnologies.meetingmind.core.youtube.YouTubeLiveFeed.all.value[id]?.moments.orEmpty()
        if (video != null && found.isNotEmpty()) deck = found else onProcessingComplete(id)
    }
    var selectedSpeakerCount by remember { mutableStateOf<Int?>(null) } // null = Auto/"Not sure"
    var recordingType by remember { mutableStateOf(com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL) }

    // After the pre-flight (or when it does not apply): the speaker-count question, or the run itself.
    fun continueAfterPreflight(context: com.craftflowtechnologies.meetingmind.core.model.RecordingContext) {
        if (context.speakerCountPreference != null) {
            // Already told MeetingMind this — at recording start, on import, or on a previous
            // attempt at this very screen — so it is never asked for twice.
            selectedSpeakerCount = context.speakerCountPreference
            phase = ProcessingScreenPhase.Running
            viewModel.startPipeline(meetingId, audioPath, durationMs, context.speakerCountPreference) { finishedId ->
                finish(finishedId)
            }
        } else {
            selectedSpeakerCount = context.recordingType.suggestedSpeakerCount()
            phase = ProcessingScreenPhase.Picker
        }
    }

    LaunchedEffect(meetingId) {
        // The rows below are drawn from the recording's type and speaker count on every path.
        viewModel.loadRecordingContext(meetingId).let { ctx ->
            recordingType = ctx.recordingType
            selectedSpeakerCount = ctx.speakerCountPreference
        }
        // 1. Work already queued or running (including after the app was closed): follow it.
        val alreadyRunning = viewModel.attachIfAlreadyRunning(meetingId) { finishedId ->
            finish(finishedId)
        }
        if (alreadyRunning) {
            phase = ProcessingScreenPhase.Running
            return@LaunchedEffect
        }
        // 2. Nothing running: the recording's own status says whether this already happened.
        //    A finished recording is never processed again just because this screen reopened.
        when (viewModel.existingOutcome(meetingId)) {
            ProcessingViewModel.Existing.READY -> { onProcessingComplete(meetingId); return@LaunchedEffect }
            ProcessingViewModel.Existing.NEEDS_MODEL -> { viewModel.showNeedsModel(); phase = ProcessingScreenPhase.Running; return@LaunchedEffect }
            ProcessingViewModel.Existing.FAILED -> { phase = ProcessingScreenPhase.Running; return@LaunchedEffect }
            ProcessingViewModel.Existing.INTERRUPTED -> {
                // Stopped by the system with no work left behind: carry on where it stopped.
                phase = ProcessingScreenPhase.Running
                viewModel.startPipeline(meetingId, audioPath, durationMs, null) { finishedId -> finish(finishedId) }
                return@LaunchedEffect
            }
            ProcessingViewModel.Existing.NOT_STARTED -> Unit
        }

        val context = viewModel.loadRecordingContext(meetingId)
        recordingType = context.recordingType
        // Long cloud jobs ask first where they will be made (phone, cloud, or both); see PreflightChoice.
        val facts = viewModel.preflightFor(meetingId, durationMs)
        if (facts != null) {
            preflight = facts
            phase = ProcessingScreenPhase.Preflight
            return@LaunchedEffect
        }
        continueAfterPreflight(context)
    }

    when (phase) {
        ProcessingScreenPhase.Checking -> {
            Scaffold { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            return
        }
        ProcessingScreenPhase.Preflight -> {
            val facts = preflight ?: return
            com.craftflowtechnologies.meetingmind.feature.aitime.PreflightChoice(
                durationMinutes = facts.minutes,
                minutesLeft = facts.minutesLeft,
                initial = com.craftflowtechnologies.meetingmind.core.usage.ProcessingChoice.HYBRID,
                onConfirm = { choice, remember ->
                    scope.launch {
                        viewModel.saveProcessingChoice(meetingId, choice, remember)
                        continueAfterPreflight(viewModel.loadRecordingContext(meetingId))
                    }
                },
                onSeePlans = onSeePlans,
                onBack = onNavigateBack,
                orb = {
                    com.craftflowtechnologies.meetingmind.core.ui.mm.glow.GlowOrb(
                        time = com.craftflowtechnologies.meetingmind.core.ui.mm.glow.rememberAiTime(),
                        size = 70.dp, working = false
                    )
                }
            )
            return
        }
        ProcessingScreenPhase.Picker -> {
            SpeakerCountPickerScreen(
                recordingType = recordingType,
                selected = selectedSpeakerCount,
                onSelect = { selectedSpeakerCount = it },
                onStart = {
                    viewModel.persistSpeakerCountPreference(meetingId, selectedSpeakerCount)
                    phase = ProcessingScreenPhase.Running
                    viewModel.startPipeline(meetingId, audioPath, durationMs, selectedSpeakerCount) { finishedId ->
                        finish(finishedId)
                    }
                },
                onCancel = onNavigateBack
            )
            return
        }
        ProcessingScreenPhase.Running -> Unit
    }

    if (video != null) {
        com.craftflowtechnologies.meetingmind.feature.youtube.YouTubeProcessing(
            meetingId = meetingId,
            video = video,
            title = state.recordingTitle,
            progressPercent = state.progressPercent,
            stepTitle = state.stepTitle,
            error = state.error ?: state.modelRequiredMessage.takeIf { state.modelRequired },
            needsSetup = state.modelRequired,
            moments = deck,
            onMinimise = onNavigateBack,
            onStop = { viewModel.cancelPipeline(); onNavigateBack() },
            onRetry = { viewModel.retry(audioPath, durationMs, 1) { finishedId -> finish(finishedId) } },
            onSetUp = onNavigateToModels,
            onKept = { kept ->
                scope.launch {
                    viewModel.keepVideoMoments(meetingId, kept)
                    onProcessingComplete(meetingId)
                }
            }
        )
        return
    }

    val profile by viewModel.processingProfile.collectAsState()
    val firstWords by remember(meetingId) { viewModel.partialTranscript(meetingId) }.collectAsState(initial = emptyList())
    val routes by com.craftflowtechnologies.meetingmind.ai.transcription.TranscriptionRoutes.info.collectAsState()
    ProcessingRunning(
        route = routes[meetingId],
        onSwitchRoute = { com.craftflowtechnologies.meetingmind.ai.transcription.TranscriptionRoutes.request(meetingId, it) },
        firstWords = firstWords,
        state = state,
        profile = profile,
        rows = com.craftflowtechnologies.meetingmind.core.model.Workflows.processingStageRows(recordingType, selectedSpeakerCount),
        space = com.craftflowtechnologies.meetingmind.core.model.Workflows.space(recordingType),
        audioDurationMs = durationMs,
        onMinimise = onNavigateBack,
        onStop = { viewModel.cancelPipeline(); onNavigateBack() },
        onRetry = { viewModel.retry(audioPath, durationMs, selectedSpeakerCount) { finishedId -> finish(finishedId) } },
        onViewRecording = { onProcessingComplete(meetingId) },
        onGetModel = onNavigateToModels
    )
}

/** The processing screen once work is under way: progress ring, stage timeline, and what to do next. */
@Composable
internal fun ProcessingRunning(
    state: ProcessingUiState,
    profile: com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile,
    rows: List<com.craftflowtechnologies.meetingmind.core.model.ProcessingStageRow>,
    onMinimise: () -> Unit,
    onStop: () -> Unit,
    onRetry: () -> Unit,
    onViewRecording: () -> Unit,
    onGetModel: () -> Unit,
    /** Transcript of the parts already done — readable before the whole recording is finished. */
    firstWords: List<String> = emptyList(),
    /** Which engine is transcribing right now, and whether the other can take over. */
    route: com.craftflowtechnologies.meetingmind.ai.transcription.RouteInfo? = null,
    onSwitchRoute: (com.craftflowtechnologies.meetingmind.ai.transcription.TranscriptionRoute) -> Unit = {},
    /** The recording's space, for the companion's per-space stage captions. */
    space: com.craftflowtechnologies.meetingmind.core.model.NotebookSpace? = null,
    /** The recording's length, for the time-left estimate (ProcessingEstimate). 0 when unknown. */
    audioDurationMs: Long = 0L
) {
    var confirmStop by remember { mutableStateOf(false) }
    // One primary action: when the companion's StatusLine carries the fix, the card keeps only its info and secondary.
    val companionFix = rememberProcessingCompanionShown()
    val failed = state.error != null || state.modelRequired
    // Elapsed time on this screen, so a long run visibly moves even between progress steps.
    var elapsedMs by remember { mutableStateOf(0L) }
    LaunchedEffect(failed, state.isComplete) {
        val started = System.currentTimeMillis() - elapsedMs
        while (!failed && !state.isComplete) {
            elapsedMs = System.currentTimeMillis() - started
            kotlinx.coroutines.delay(1_000)
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { innerPadding ->
        Column(
            // Scrolls: with the timeline, the first-words card and the notification question, a phone-height
            // screen can hold more than fits, and the bottom (Continue in background, Stop) must stay reachable.
            modifier = Modifier.fillMaxSize().padding(innerPadding)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header: minimise (never cancel), then what this is and who is doing the work.
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMinimise, modifier = Modifier.testTag("processing_minimise_btn")) {
                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Minimise. Processing keeps running in the background")
                }
                Column(Modifier.weight(1f).padding(start = 4.dp)) {
                    Text(
                        state.recordingTitle.ifBlank { "Your recording" },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                    Text(
                        if (profile == com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.INTERNET) "With Google's AI" else "On this phone",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            ProcessingCompanionBlock(state = state, space = space, onRetry = onRetry, onGetModel = onGetModel)
            Spacer(Modifier.height(12.dp))

            // The one number that matters, in a ring.
            ProgressRing(
                percent = if (state.isComplete) 100 else state.progressPercent,
                failed = failed,
                modifier = Modifier.size(196.dp)
            )
            Spacer(Modifier.height(22.dp))
            Text(
                text = when {
                    state.modelRequired -> "Needs the offline model"
                    state.error != null -> "Processing paused"
                    state.isComplete -> "Done"
                    state.isQueued -> "Queued behind another recording"
                    else -> friendlyStep(state.stepTitle)
                },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (!failed && !state.isComplete) {
                Text(
                    // Time left, not just time spent (ProcessingEstimate). A queue wait says nothing about this run.
                    if (state.isQueued) formatElapsed(elapsedMs) + " · you can leave this screen"
                    else rememberTimeLeftLine(audioDurationMs, profile, elapsedMs, state.progressPercent),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Spacer(Modifier.height(28.dp))

            if (!failed && !state.isComplete && route != null) {
                val other = route.canSwitchTo
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp).testTag("processing_route"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "On ${route.current.label} · ${route.percentDone}% done",
                            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold
                        )
                        route.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (other != null) androidx.compose.material3.TextButton(onClick = { onSwitchRoute(other) }, modifier = Modifier.testTag("processing_switch")) {
                        Text(
                            if (other == com.craftflowtechnologies.meetingmind.ai.transcription.TranscriptionRoute.GEMINI) "Switch to Gemini — faster" else "Continue on this phone",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            if (!failed && !state.isComplete && firstWords.isNotEmpty()) {
                androidx.compose.material3.Surface(
                    onClick = onViewRecording, shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp).testTag("processing_first_words")
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text("The first parts are ready — read while the rest is transcribed", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(firstWords.takeLast(2).joinToString(" ").takeLast(220), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }

            // The stages, as a quiet timeline rather than a boxed checklist. Hidden once it has
            // failed: the card below says what happened, and a column of unticked steps doesn't.
            if (!failed) Column(Modifier.fillMaxWidth()) {
                val current = state.stage
                rows.forEachIndexed { i, row ->
                    val lastOrdinal = row.stages.maxOf { it.ordinal }
                    val done = state.isComplete || (current != null && current !in row.stages && current.ordinal > lastOrdinal &&
                        current != ProcessingStage.FAILED && current != ProcessingStage.CANCELLED)
                    val active = !done && !failed && current != null && current in row.stages
                    TimelineRow(
                        label = row.label,
                        detail = null,
                        done = done,
                        active = active,
                        isLast = i == rows.lastIndex
                    )
                }
            }
            // One plain sentence for this stage and where it runs, for anyone wondering (ProcessingExplainer).
            if (!failed && !state.isComplete && !state.isQueued) {
                WhatsHappening(state.stage, profile, Modifier.padding(top = com.craftflowtechnologies.meetingmind.ui.theme.MM.space.m))
            }

            Spacer(Modifier.height(20.dp))

            when {
                state.modelRequired -> OutcomeCard(
                    title = "The recording is saved",
                    message = state.modelRequiredMessage ?: "Waiting for Hearing. Add it, or use Internet mode in Settings.",
                    // Always a way to run it again (Internet mode may be on, or a model may have landed).
                    // Shown even when the companion's line carries a fix: that fix is the download, never the retry.
                    primary = "Try again" to onRetry,
                    secondary = "Get Hearing" to onGetModel
                )
                state.error != null -> OutcomeCard(
                    title = "The recording is saved",
                    message = friendlyError(state.error),
                    primary = ("Try again" to onRetry).takeUnless { companionFix },
                    secondary = "View recording" to onViewRecording
                )
                !state.isComplete -> {
                    NotifyWhenReadyPrimer(Modifier.padding(bottom = 12.dp))
                    BackgroundHint()
                    Button(
                        onClick = onMinimise,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).testTag("processing_background_btn")
                    ) {
                        Text("Continue in background", style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    }
                    TextButton(
                        onClick = { confirmStop = true },
                        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp).testTag("processing_cancel_btn")
                    ) {
                        Text("Stop", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (confirmStop) {
                AlertDialog(
                    onDismissRequest = { confirmStop = false },
                    title = { Text("Stop processing?") },
                    text = { Text("The recording is kept. You can process it again later from the recording.") },
                    confirmButton = {
                        TextButton(onClick = { confirmStop = false; onStop() }) {
                            Text("Stop", color = MaterialTheme.colorScheme.error)
                        }
                    },
                    dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep going") } }
                )
            }
        }
    }
}

/** A step's own words, without trailing dots and engine jargon. */
internal fun friendlyStep(step: String): String {
    val trimmed = step.trim().trimEnd('.', '…').trim()
    return when {
        trimmed.isBlank() || trimmed.startsWith("Initializing", ignoreCase = true) -> "Getting ready"
        trimmed.contains("(VAD)") -> "Finding where people speak"
        else -> trimmed
    }
}

internal fun friendlyError(raw: String?): String {
    val msg = raw?.trim().orEmpty()
    if (msg.isEmpty()) return "Processing didn't finish. Your audio is safe — tap Try again."
    val lower = msg.lowercase()
    return when {
        "timeout" in lower || "timed out" in lower -> "Processing took longer than expected. Tap Try again to resume."
        "unable to resolve host" in lower || "connect" in lower || "network" in lower || "socket" in lower ->
            "Couldn't reach the cloud service. Check your connection or switch to Offline mode in Settings."
        "out of memory" in lower || "oom" in lower -> "The phone ran low on memory. Close other apps and tap Try again."
        else -> msg
    }
}

internal fun formatElapsed(ms: Long): String {
    val total = ms / 1000
    return if (total < 60) "${total}s" else "%d:%02d".format(total / 60, total % 60)
}

@Composable
private fun ProgressRing(percent: Int, failed: Boolean, modifier: Modifier = Modifier) {
    val animated by androidx.compose.animation.core.animateFloatAsState(percent.coerceIn(0, 100) / 100f, label = "progress")
    val track = MaterialTheme.colorScheme.surfaceVariant
    val tint = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Box(
        modifier.semantics {
            progressBarRangeInfo = ProgressBarRangeInfo(percent.coerceIn(0, 100) / 100f, 0f..1f)
            contentDescription = if (failed) "Processing paused" else "$percent percent complete"
        },
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val stroke = 10.dp.toPx()
            val inset = stroke / 2
            val arcSize = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke)
            val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = androidx.compose.ui.graphics.drawscope.Stroke(stroke))
            drawArc(tint, -90f, 360f * animated, false, topLeft, arcSize,
                style = androidx.compose.ui.graphics.drawscope.Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        }
        if (failed) {
            Text("!", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold, color = tint)
        } else {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$percent", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.SemiBold)
                Text("%", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp, start = 2.dp))
            }
        }
    }
}

@Composable
private fun TimelineRow(label: String, detail: String?, done: Boolean, active: Boolean, isLast: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val line = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Column(Modifier.width(24.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 3.dp).size(14.dp), contentAlignment = Alignment.Center) {
                when {
                    done -> Surface(shape = CircleShape, color = primary, modifier = Modifier.size(14.dp)) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(2.dp))
                    }
                    active -> CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = primary)
                    else -> Box(Modifier.size(10.dp).border(1.5.dp, line, CircleShape))
                }
            }
            if (!isLast) Box(Modifier.padding(vertical = 4.dp).width(1.5.dp).weight(1f).background(if (done) primary.copy(alpha = 0.6f) else line))
        }
        Column(Modifier.padding(start = 12.dp, bottom = if (isLast) 0.dp else 14.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (done || active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            detail?.let {
                Text(friendlyStep(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun OutcomeCard(title: String, message: String, primary: Pair<String, () -> Unit>?, secondary: Pair<String, () -> Unit>) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = secondary.second, shape = RoundedCornerShape(50), modifier = Modifier.weight(1f)) { Text(secondary.first, maxLines = 1) }
                if (primary != null) Button(onClick = primary.second, shape = RoundedCornerShape(50), modifier = Modifier.weight(1f)) { Text(primary.first, maxLines = 1) }
            }
        }
    }
}

/**
 * Lets the user optionally tell the diarization engine how many speakers to expect. "Auto" (the
 * default) lets sherpa-onnx's clustering detect the count itself; a specific count forces exactly
 * that many speakers, which sherpa-onnx's FastClusteringConfig genuinely supports. Kept to a
 * single row of choices — the underlying engine only reliably benefits from small-meeting counts,
 * so there is no reason to expose more than this.
 */
@Composable
private fun SpeakerCountPickerScreen(
    recordingType: com.craftflowtechnologies.meetingmind.core.model.RecordingType,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    // A one-person-leaning type (Idea, Voice Memo, Dictation, Journal) gets copy that matches
    // what's actually about to happen — running full multi-speaker clustering on a recording
    // that's almost certainly solo would be wasted work, not just wasted words.
    val leansSolo = recordingType.suggestedSpeakerCount() == 1
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Default.Group, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Who's speaking?",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (leansSolo) {
                    "A ${recordingType.displayName.lowercase()} like this is usually just one person — confirming skips speaker detection entirely and processes faster. Pick a different option if others spoke too."
                } else {
                    "Optional — telling the on-device speaker detector how many people spoke can improve accuracy for small meetings. Leave it on \"Not sure\" if you don't know."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState())
            ) {
                SpeakerCountChip(label = "Not sure", isSelected = selected == null) { onSelect(null) }
                SpeakerCountChip(label = "Just me", isSelected = selected == 1) { onSelect(1) }
                for (count in 2..6) {
                    SpeakerCountChip(label = "$count", isSelected = selected == count) { onSelect(count) }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Start Processing")
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun SpeakerCountChip(label: String, isSelected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * One row of the pipeline checklist inside a [SectionCard]: a leading status circle (number,
 * spinner, or checkmark) plus the stage name — matching [ListRow]'s spacing/divider rhythm even
 * though the leading slot needs a custom composable rather than a static icon.
 */
/**
 * Asks, once, to be let off battery optimisation. Samsung and others otherwise pause background
 * work after a while with the screen off, which is exactly when a long offline transcription
 * runs. Shown only while that restriction is actually in place.
 */
@Composable
private fun BackgroundHint() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val power = remember { context.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager }
    var exempt by remember { mutableStateOf(power.isIgnoringBatteryOptimizations(context.packageName)) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) exempt = power.isIgnoringBatteryOptimizations(context.packageName)
        }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    if (exempt) return
    // A quiet line, not a card: it matters, but it isn't what this screen is about.
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Your phone may pause this with the screen off.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = {
            runCatching {
                context.startActivity(
                    android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(android.net.Uri.parse("package:${context.packageName}"))
                )
            }.onFailure {
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            }
        }) { Text("Allow") }
    }
}
