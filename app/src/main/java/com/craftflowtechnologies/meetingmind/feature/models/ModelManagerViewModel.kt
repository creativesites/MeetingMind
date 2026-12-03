package com.craftflowtechnologies.meetingmind.feature.models

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.DeviceCapabilities
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.repository.ModelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Model downloads, installs and the active speech/language model. Shown on "Your phone's AI". */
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
