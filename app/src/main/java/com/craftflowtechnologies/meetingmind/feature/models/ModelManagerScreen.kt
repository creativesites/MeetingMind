package com.craftflowtechnologies.meetingmind.feature.models

import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.flow.map

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.model.DeviceCapabilities
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.repository.ModelRepository
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkFaint
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.LineSoft
import com.craftflowtechnologies.meetingmind.ui.theme.Speaker4
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ModelManagerViewModel(application: Application) : AndroidViewModel(application) {
    private val database = MeetMindDatabase.getInstance(application)
    private val userPrefs = UserPreferencesManager(application)
    private val modelRepository = ModelRepository(database, LocalModelStorage(application), userPreferencesManager = userPrefs)
    val deviceCapabilities: DeviceCapabilities = DeviceCapabilityDetector.detect(application)

    val models: StateFlow<List<AiModelInfo>> = modelRepository.models.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )
    val userPrefsState = userPrefs.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = com.craftflowtechnologies.meetingmind.core.datastore.AppPreferencesState()
    )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    // Downloads run as WorkManager work (ModelDownloadWorker), so they continue with this screen
    // closed. Everything below is read back from WorkManager rather than held here.
    private val workManager = androidx.work.WorkManager.getInstance(application)
    private val downloadWork = workManager.getWorkInfosByTagFlow(com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.TAG_ALL)

    private fun modelIdOf(info: androidx.work.WorkInfo): String? =
        info.tags.firstOrNull { it.startsWith("model_download_id_") }?.removePrefix("model_download_id_")

    private val activeStates = setOf(androidx.work.WorkInfo.State.RUNNING, androidx.work.WorkInfo.State.ENQUEUED, androidx.work.WorkInfo.State.BLOCKED)

    /** modelId -> 0f..1f real download progress. */
    val downloadProgress: StateFlow<Map<String, Float>> = downloadWork.map { infos ->
        infos.filter { it.state in activeStates }.mapNotNull { info ->
            val id = modelIdOf(info) ?: return@mapNotNull null
            val done = info.progress.getLong(com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.KEY_DONE, 0L)
            val total = info.progress.getLong(com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.KEY_TOTAL, 0L)
            id to if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else partialFraction(id)
        }.toMap()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val downloadingModelIds: StateFlow<Set<String>> = downloadWork.map { infos ->
        infos.filter { it.state in activeStates }.mapNotNull(::modelIdOf).toSet()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // Stopped mid-download with bytes still on disk: installing again continues from them.
    private val _pausedModelIds = MutableStateFlow<Set<String>>(emptySet())
    val pausedModelIds: StateFlow<Set<String>> = _pausedModelIds.asStateFlow()

    val availableStorageMb: Long get() = DeviceCapabilityDetector.getAvailableStorageMb()

    /** This phone's memory in MB, for the speech-model resolver. */
    val ramMb: Int = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.ramMbOf(deviceCapabilities.totalRamGb)

    init {
        viewModelScope.launch { runCatching { modelRepository.ensureCatalogSeeded() } }
        // A saved speech model that isn't on the phone follows the one that is, so "Active" here
        // and the model processing uses are the same one.
        viewModelScope.launch {
            kotlinx.coroutines.flow.combine(modelRepository.models, userPrefs.preferencesFlow) { _, prefs -> prefs }.collect { prefs ->
                val installed = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.installedIds(LocalModelStorage(getApplication()))
                com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
                    .selectionToSave(installed, prefs.selectedAsrModelId, prefs.selectedLanguage, ramMb)
                    ?.let { runCatching { userPrefs.setSelectedAsrModel(it) } }
            }
        }
        // A partial download left from before (paused, or the phone restarted) shows as paused.
        viewModelScope.launch {
            downloadingModelIds.collect { active ->
                _pausedModelIds.value = com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog.entries
                    .filter { it.id !in active && hasPartialBytes(it.id) }
                    .map { it.id }.toSet()
            }
        }
    }

    private fun hasPartialBytes(modelId: String): Boolean {
        val dir = LocalModelStorage(getApplication()).getModelDirectory(modelId)
        return dir.listFiles()?.any { it.name.endsWith(".part") && it.length() > 0 } == true
    }

    private fun partialFraction(modelId: String): Float {
        val model = com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog.entries.find { it.id == modelId } ?: return 0f
        val dir = LocalModelStorage(getApplication()).getModelDirectory(modelId)
        val have = dir.listFiles()?.sumOf { it.length() } ?: 0L
        return if (model.sizeBytes > 0) (have.toFloat() / model.sizeBytes).coerceIn(0f, 1f) else 0f
    }

    /** True when the device's active network is Wi-Fi (or there's no usable connectivity info to
     * say otherwise). */
    private fun isOnWifi(): Boolean {
        val connectivityManager = getApplication<Application>()
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
            ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * Starts a download, or continues a paused one from the bytes on disk. It runs in the
     * background with its own notification; with "Wi-Fi only" on it waits for Wi-Fi rather than
     * refusing. A fresh download is refused up front when there isn't room for it.
     */
    fun installModel(modelId: String) {
        if (modelId in downloadingModelIds.value) return
        val resuming = modelId in _pausedModelIds.value
        if (!resuming) {
            val model = models.value.find { it.id == modelId }
            val requiredMb = (model?.sizeBytes ?: 0L) / (1024 * 1024)
            if (requiredMb > 0 && availableStorageMb < requiredMb) {
                _statusMessage.value = "Not enough free storage for this model — needs about " +
                    "${Formatters.formatBytes(model!!.sizeBytes)}, only ${Formatters.formatBytes(availableStorageMb * 1024 * 1024)} free."
                return
            }
        }
        val wifiOnly = userPrefsState.value.wifiOnlyDownload
        if (wifiOnly && !isOnWifi()) {
            _statusMessage.value = "Waiting for Wi-Fi — the download starts by itself when you connect."
        }
        _pausedModelIds.value = _pausedModelIds.value - modelId
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.enqueue(getApplication(), modelId, wifiOnly)
        // A speech model needs the small voice-activity helper (Silero, under 1 MB). It is no longer listed as a
        // choice of its own, so it comes along with whichever speech model is downloaded.
        val helperId = com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog.sileroVad.id
        val wantsHelper = models.value.find { it.id == modelId }?.capability?.contains(ModelCapability.TRANSCRIPTION) == true
        val helper = models.value.find { it.id == helperId }
        if (wantsHelper && helper?.isInstalled != true && helperId !in downloadingModelIds.value) {
            com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.enqueue(getApplication(), helperId, wifiOnly)
        }
    }

    /** Stops the download but keeps every byte written so far; [installModel] continues it. */
    fun pauseDownload(modelId: String) {
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.stop(getApplication(), modelId)
        _pausedModelIds.value = _pausedModelIds.value + modelId
    }

    /** Abandons a download and deletes its partial bytes. */
    fun cancelDownload(modelId: String) {
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker.stop(getApplication(), modelId)
        _pausedModelIds.value = _pausedModelIds.value - modelId
        viewModelScope.launch { modelRepository.deleteModel(modelId) }
    }

    fun deleteModel(modelId: String) {
        viewModelScope.launch {
            val result = modelRepository.deleteModel(modelId)
            if (result is com.craftflowtechnologies.meetingmind.ai.common.AiResult.Failed) {
                _statusMessage.value = result.message
            }
        }
    }

    fun consumeStatusMessage() {
        _statusMessage.value = null
    }

    fun selectActiveAsrModel(modelId: String) {
        viewModelScope.launch {
            userPrefs.setSelectedAsrModel(modelId)
        }
    }

    fun selectActiveLlmModel(modelId: String) {
        viewModelScope.launch {
            userPrefs.setSelectedLlmModel(modelId)
        }
    }
}

/**
 * AI engine screen (Phase 15 §Part 2 / design `#6c`) — restyled onto the Ink/Accent flat-row
 * token system shared with the rest of the redesign so this reads as one app with Settings/Home,
 * not a separate Material3-default screen. This is a **visual** pass only: every feature the old
 * card-based screen had (device performance profile, per-model install/pause/resume/cancel/
 * delete with real byte progress, active-model selection per capability, technical details,
 * Wi-Fi-only/insufficient-storage refusal messaging) is preserved exactly — `#6c`'s own mockup
 * frame shows only a single "Now running" summary with no way to switch between installed models,
 * which would have been a real functionality regression if implemented literally.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelManagerScreen(
    viewModel: ModelManagerViewModel,
    onNavigateBack: () -> Unit,
    onNavigateBottomNav: (com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination) -> Unit = {}
) {
    val models by viewModel.models.collectAsState()
    val prefs by viewModel.userPrefsState.collectAsState()
    val statusMessage by viewModel.statusMessage.collectAsState()
    val downloadProgress by viewModel.downloadProgress.collectAsState()
    val downloadingModelIds by viewModel.downloadingModelIds.collectAsState()
    val pausedModelIds by viewModel.pausedModelIds.collectAsState()
    val caps = viewModel.deviceCapabilities
    val snackbarHostState = remember { SnackbarHostState() }
    // Removing a model asks first and says what stays (the recordings, transcripts and notes are never touched).
    var pendingDelete by remember { mutableStateOf<AiModelInfo?>(null) }
    pendingDelete?.let { model ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(androidx.compose.ui.res.stringResource(com.craftflowtechnologies.meetingmind.R.string.models_remove_title, model.name)) },
            text = {
                Text(
                    androidx.compose.ui.res.stringResource(
                        com.craftflowtechnologies.meetingmind.R.string.models_remove_body,
                        Formatters.formatBytes(model.sizeBytes)
                    )
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = { viewModel.deleteModel(model.id); pendingDelete = null },
                    modifier = Modifier.testTag("model_delete_confirm")
                ) { Text(androidx.compose.ui.res.stringResource(com.craftflowtechnologies.meetingmind.R.string.models_remove_confirm)) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingDelete = null }) {
                    Text(androidx.compose.ui.res.stringResource(com.craftflowtechnologies.meetingmind.R.string.models_remove_keep))
                }
            }
        )
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.consumeStatusMessage()
        }
    }

    Scaffold(
        containerColor = SurfaceBase,
        snackbarHost = { SnackbarHost(snackbarHostState) { data -> Snackbar(snackbarData = data, containerColor = Ink, contentColor = OnInk) } },
        bottomBar = {
            com.craftflowtechnologies.meetingmind.core.ui.AppBottomNavigationBar(
                current = com.craftflowtechnologies.meetingmind.core.ui.BottomNavDestination.SETTINGS,
                onNavigate = onNavigateBottomNav,
                showNewAction = true
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 22.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 22.dp, end = 22.dp, top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(onClick = onNavigateBack, modifier = Modifier.testTag("models_back_btn").size(34.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = InkSecondary)
                    }
                    Spacer(Modifier.weight(1f))
                    com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
                }
                Column(modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp)) {
                    Text(text = "AI engine", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.7).sp, color = Ink)
                    Text(
                        // #6c's line, but only while it is true. With Internet mode on, the models
                        // listed below are not what runs — saying otherwise on the screen that is
                        // specifically about which engine runs would be actively misleading.
                        text = if (prefs.processingProfile.requiresNetwork) {
                            "Internet mode is on — these run only as the offline fallback"
                        } else {
                            "Everything runs on this phone"
                        },
                        fontSize = 13.sp,
                        color = InkMuted,
                        modifier = Modifier.padding(top = 5.dp)
                    )
                }
            }

            // Device performance profile — real device info the mockup doesn't show but which
            // the old screen relied on to explain why a model is or isn't offered.
            item {
                Column(modifier = Modifier.padding(top = 22.dp, start = 22.dp, end = 22.dp)) {
                    Text(text = "THIS DEVICE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, color = InkMuted)
                    Row(modifier = Modifier.padding(top = 12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        DeviceStat("RAM", "${caps.availableRamGb} GB")
                        DeviceStat("ARCH", caps.cpuArch)
                        DeviceStat("TIER", caps.devicePerformanceTier)
                        DeviceStat("FREE", Formatters.formatBytes(viewModel.availableStorageMb * 1024 * 1024))
                    }
                }
                HorizontalDivider(color = LineSoft, modifier = Modifier.padding(top = 20.dp))
            }

            CAPABILITY_GROUPS.forEach { group ->
                val groupModels = models.filter { group.capability in it.capability }
                if (groupModels.isNotEmpty()) {
                    // Only SUMMARIZATION has more than one real model to choose between (Phase 3C
                    // model tiers); every other capability still has exactly one, so its "active"
                    // selection is moot but harmless to thread through the same way.
                    val isSpeech = group.capability == ModelCapability.TRANSCRIPTION
                    val (activeModelId, onSelectActive, recommendedModelId) = when (group.capability) {
                        ModelCapability.SUMMARIZATION -> Triple(prefs.selectedLlmModelId, { id: String -> viewModel.selectActiveLlmModel(id) }, caps.recommendedLlmModelId)
                        // Speech: the suggestion follows the language the person records in, not just the phone.
                        ModelCapability.TRANSCRIPTION -> Triple(
                            prefs.selectedAsrModelId,
                            { id: String -> viewModel.selectActiveAsrModel(id) },
                            com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.recommended(viewModel.ramMb, prefs.selectedLanguage).id
                        )
                        else -> Triple(prefs.selectedAsrModelId, { id: String -> viewModel.selectActiveAsrModel(id) }, caps.recommendedAsrModelId)
                    }
                    // For speech, "Active" is exactly what processing will use (the same resolver).
                    val speechActiveId = if (isSpeech) {
                        com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.resolve(
                            groupModels.filter { it.isInstalled }.map { it.id }.toSet(),
                            prefs.selectedAsrModelId, prefs.selectedLanguage, viewModel.ramMb
                        )?.id
                    } else null
                    item(key = "group_${group.capability}") {
                        CapabilityGroupSection(
                            group = group,
                            models = groupModels.map { model ->
                                val liveProgress = downloadProgress[model.id]
                                if (liveProgress != null) {
                                    model.copy(isDownloading = model.id in downloadingModelIds, downloadProgress = liveProgress)
                                } else {
                                    model
                                }
                            },
                            pausedModelIds = pausedModelIds,
                            activeModelId = activeModelId,
                            recommendedModelId = recommendedModelId,
                            speech = if (isSpeech) SpeechGroupState(speechActiveId, prefs.selectedLanguage) else null,
                            onSelectActive = onSelectActive,
                            onInstall = { viewModel.installModel(it) },
                            onPause = { viewModel.pauseDownload(it) },
                            onCancel = { viewModel.cancelDownload(it) },
                            onDelete = { id -> pendingDelete = models.find { it.id == id } }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceStat(label: String, value: String) {
    Column {
        Text(label, fontSize = 11.sp, letterSpacing = 0.5.sp, color = InkFaint)
        Text(value, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 3.dp))
    }
}

private data class CapabilityGroupInfo(
    val capability: ModelCapability,
    val title: String,
    val plainDescription: String
)

private val CAPABILITY_GROUPS = listOf(
    CapabilityGroupInfo(
        ModelCapability.TRANSCRIPTION,
        "Speech recognition",
        "Converts your recordings into text — entirely on this device, never sent anywhere."
    ),
    CapabilityGroupInfo(
        ModelCapability.DIARIZATION,
        "Speaker detection",
        "Figures out who said what when more than one person is speaking."
    ),
    CapabilityGroupInfo(
        ModelCapability.SUMMARIZATION,
        "Meeting intelligence & Ask",
        "Extracts decisions and action items, and answers questions about your recordings — grounded only in what was actually said."
    )
)

private enum class CapabilityStatus(val label: String) {
    READY("Ready"),
    DOWNLOADING("Downloading"),
    PAUSED("Paused"),
    NEEDS_DOWNLOAD("Needs download"),
    UNAVAILABLE("Unavailable");

    val color: Color
        @androidx.compose.runtime.Composable get() = when (this) {
            READY -> Ink
            DOWNLOADING -> Accent
            NEEDS_DOWNLOAD -> Speaker4
            PAUSED, UNAVAILABLE -> InkMuted
        }
}

/** What the speech group needs beyond the generic one: the model processing will really use, and the language. */
private data class SpeechGroupState(val activeId: String?, val language: String)

/** [anyIsEnough]: the group works with one installed model (speech), rather than needing every one. */
private fun statusFor(models: List<AiModelInfo>, pausedModelIds: Set<String>, anyIsEnough: Boolean = false): CapabilityStatus = when {
    anyIsEnough && models.any { it.isInstalled } -> CapabilityStatus.READY
    models.any { it.isDownloading } -> CapabilityStatus.DOWNLOADING
    models.any { it.id in pausedModelIds } -> CapabilityStatus.PAUSED
    models.all { it.isInstalled } -> CapabilityStatus.READY
    models.any { it.isDownloadable } -> CapabilityStatus.NEEDS_DOWNLOAD
    else -> CapabilityStatus.UNAVAILABLE
}

@Composable
private fun CapabilityGroupSection(
    group: CapabilityGroupInfo,
    models: List<AiModelInfo>,
    pausedModelIds: Set<String>,
    activeModelId: String,
    recommendedModelId: String? = null,
    speech: SpeechGroupState? = null,
    onSelectActive: (String) -> Unit,
    onInstall: (String) -> Unit,
    onPause: (String) -> Unit,
    onCancel: (String) -> Unit,
    onDelete: (String) -> Unit
) {
    // Always expanded — the old screen's accordion collapse hid whether a group even had a
    // choice worth making; a capability group is small enough (1-3 models) to stay flat.
    val status = statusFor(models, pausedModelIds, anyIsEnough = speech != null)

    Column(modifier = Modifier.padding(top = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(group.title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Text(group.plainDescription, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            Text(status.label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = status.color, modifier = Modifier.padding(start = 12.dp))
        }
        HorizontalDivider(color = LineSoft, modifier = Modifier.padding(top = 14.dp, start = 22.dp, end = 22.dp))

        // "Selectable" means the user actually has more than one real model to choose between
        // for this capability — offering a choice when there's only one option would imply a
        // decision that doesn't exist.
        val isSelectable = models.size > 1
        // Mirrors LlmModelResolver: the model that will really be used is the selected one when
        // it's installed, otherwise the best one that is. Showing "Active" on a model whose files
        // the user already deleted would be a lie.
        val effectiveActiveId = if (speech != null) speech.activeId else remember(models, activeModelId) {
            models.find { it.id == activeModelId && it.isInstalled }?.id
                ?: models.filter { it.isInstalled }.maxByOrNull { it.tier.ordinal }?.id
        }
        if (isSelectable) {
            val languageName = speech?.let { com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.displayName(it.language) }
            val chosen = models.find { it.id == activeModelId && it.isInstalled }
            Text(
                text = when {
                    speech != null && effectiveActiveId == null && models.any { it.isInstalled } ->
                        "None of your speech models handles $languageName. Download the one marked Recommended to transcribe it on this phone."
                    speech != null && effectiveActiveId == null ->
                        "Download one to transcribe on this phone. The one marked Recommended suits your phone and $languageName."
                    speech != null && chosen != null && chosen.id != effectiveActiveId ->
                        "${chosen.name} doesn't handle $languageName, so ${models.find { it.id == effectiveActiveId }?.name ?: "another model"} is used for your recordings."
                    speech != null -> "Tap Use this to switch. The one marked Active transcribes your recordings."
                    effectiveActiveId == null -> "Download one of these to turn this on. You can switch at any time."
                    else -> "Pick the one that suits your phone — whichever is marked Active is the one being used."
                },
                fontSize = 12.5.sp,
                color = InkMuted,
                modifier = Modifier.padding(top = 12.dp, start = 22.dp, end = 22.dp)
            )
        }
        models.sortedBy { it.tier.ordinal }.forEach { model ->
            ModelRow(
                model = model,
                isActive = effectiveActiveId == model.id,
                isPaused = model.id in pausedModelIds,
                isSelectable = isSelectable,
                isRecommendedForDevice = recommendedModelId != null && recommendedModelId == model.id && isSelectable,
                speechGuide = if (speech != null) com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.guide(model.id) else null,
                onSelectActive = { onSelectActive(model.id) },
                onInstall = { onInstall(model.id) },
                onPause = { onPause(model.id) },
                onCancel = { onCancel(model.id) },
                onDelete = { onDelete(model.id) }
            )
        }
    }
}

@Composable
fun ModelRow(
    model: AiModelInfo,
    isActive: Boolean,
    isPaused: Boolean = false,
    isSelectable: Boolean = model.capability.contains(ModelCapability.TRANSCRIPTION),
    isRecommendedForDevice: Boolean = false,
    /** Plain guidance for a speech model; replaces the summary-model tier text, which doesn't fit speech. */
    speechGuide: com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.Guide? = null,
    onSelectActive: () -> Unit,
    onInstall: () -> Unit,
    onPause: () -> Unit = {},
    onCancel: () -> Unit = {},
    onDelete: () -> Unit
) {
    var showTechnicalDetails by remember(model.id) { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isActive) Accent.copy(alpha = 0.05f) else Color.Transparent)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (model.isInstalled && isSelectable) {
                    RadioButton(
                        selected = isActive,
                        onClick = onSelectActive,
                        colors = RadioButtonDefaults.colors(selectedColor = Accent, unselectedColor = InkFaint),
                        modifier = Modifier.testTag("model_select_${model.id}")
                    )
                }
                Text(
                    text = model.name,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Ink,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }

            if (model.isDownloading) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CircularProgressIndicator(
                        progress = { model.downloadProgress },
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = Accent
                    )
                    IconButton(onClick = onPause, modifier = Modifier.size(28.dp).testTag("model_pause_${model.id}")) {
                        Icon(Icons.Default.Pause, contentDescription = "Pause download", tint = InkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            } else if (isPaused) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Button(
                        onClick = onInstall,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink),
                        modifier = Modifier.testTag("model_resume_${model.id}")
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Resume", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onCancel, modifier = Modifier.size(28.dp).testTag("model_cancel_${model.id}")) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel and discard download", tint = InkMuted, modifier = Modifier.size(18.dp))
                    }
                }
            } else if (model.isInstalled) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // With more than one model installed, "Installed" alone left the user
                    // unable to tell which one was actually running. State the real answer.
                    when {
                        !isSelectable -> Text(text = "Installed", fontSize = 12.5.sp, color = Ink, fontWeight = FontWeight.SemiBold)
                        isActive -> Text(
                            text = "Active",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Accent,
                            modifier = Modifier.testTag("model_active_badge_${model.id}")
                        )
                        else -> Text(
                            text = "Use this",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Accent,
                            modifier = Modifier
                                .clickable(onClick = onSelectActive)
                                .testTag("model_use_${model.id}")
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp).testTag("model_delete_${model.id}")) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete model",
                            tint = InkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else if (!model.isDownloadable) {
                Text(text = "Not yet available", fontSize = 12.5.sp, color = InkMuted)
            } else {
                Button(
                    onClick = onInstall,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    modifier = Modifier.testTag("model_install_${model.id}")
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Download", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Tier chip + on-device recommendation — only shown when there's an actual choice
        // to make (isSelectable), so it never implies a comparison that doesn't exist.
        if (isSelectable && speechGuide != null) {
            // Speech models: what languages, how fast, and whether it suits this phone — in plain words.
            if (isRecommendedForDevice) {
                Text(
                    text = "Recommended for your phone",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnInk,
                    modifier = Modifier
                        .padding(top = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Accent)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                        .testTag("model_recommended_${model.id}")
                )
            }
            Text(text = speechGuide.tradeoff, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Accent, modifier = Modifier.padding(top = 6.dp))
            Text(
                text = speechGuide.languages,
                fontSize = 12.5.sp,
                color = InkSecondary,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else if (isSelectable) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                Text(text = model.tier.displayName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Accent)
                if (isRecommendedForDevice) {
                    Text(text = "· Best fit for your phone", fontSize = 11.sp, color = InkMuted)
                }
            }
            Text(
                text = model.tier.shortDescription,
                fontSize = 12.5.sp,
                color = InkSecondary,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // A speech model's long technical description lives under "Technical details" instead.
        if (speechGuide == null) {
            Text(
                text = model.description,
                fontSize = 12.5.sp,
                color = InkSecondary,
                lineHeight = 18.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        // Storage cost, visible without expanding "Technical details" — while downloading or
        // paused the progress line below already states the size, so this would be redundant.
        if (!model.isDownloading && !isPaused) {
            Text(
                text = if (model.isInstalled) "${Formatters.formatBytes(model.sizeBytes)} on this device" else "${Formatters.formatBytes(model.sizeBytes)} download",
                fontSize = 11.5.sp,
                color = InkMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (model.isDownloading || isPaused) {
            LinearProgressIndicator(
                progress = { model.downloadProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (isPaused) InkMuted else Accent,
                trackColor = LineSoft
            )
            Text(
                text = if (isPaused) {
                    "Paused at ${(model.downloadProgress * 100).toInt()}% of ${Formatters.formatBytes(model.sizeBytes)} — resumes from here, not from the start"
                } else {
                    "${(model.downloadProgress * 100).toInt()}% of ${Formatters.formatBytes(model.sizeBytes)}"
                },
                fontSize = 11.5.sp,
                color = InkMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Row(
            modifier = Modifier
                .padding(top = 8.dp)
                .clickable { showTechnicalDetails = !showTechnicalDetails },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (showTechnicalDetails) "Hide technical details" else "Technical details",
                fontSize = 12.sp,
                color = Accent,
                fontWeight = FontWeight.SemiBold
            )
        }

        if (showTechnicalDetails) {
            Column(modifier = Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${model.parameterCount} parameters · ${model.quantization} · ${Formatters.formatBytes(model.sizeBytes)} on disk",
                    fontSize = 11.sp,
                    color = InkMuted
                )
                Text(text = model.version, fontSize = 11.sp, color = InkMuted)
                if (speechGuide != null) Text(text = model.description, fontSize = 11.sp, color = InkMuted, lineHeight = 16.sp)
                Text(text = "Stored on-device only, deletable at any time", fontSize = 11.sp, color = InkMuted)
            }
        }
    }
    HorizontalDivider(color = LineSoft, modifier = Modifier.padding(start = 22.dp, end = 22.dp))
}
