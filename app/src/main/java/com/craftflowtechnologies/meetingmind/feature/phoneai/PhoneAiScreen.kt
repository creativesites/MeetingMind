package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.padding
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.displayName
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.rememberCompanionSettings
import com.craftflowtechnologies.meetingmind.feature.models.ModelManagerViewModel
import com.craftflowtechnologies.meetingmind.feature.setup.SetupViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase

/**
 * "Your phone's AI": the one page for the three offline jobs. Reached from Routes.PHONE_AI (with an
 * optional [initialJob] to scroll to) and from Routes.SETUP. Wires the two ViewModels to [PhoneAiContent].
 */
@Composable
fun PhoneAiScreen(onBack: () -> Unit, onOpenInternetMode: () -> Unit, initialJob: SetupPart?) {
    val setupVm: SetupViewModel = viewModel()
    val modelVm: ModelManagerViewModel = viewModel()
    val state by setupVm.state.collectAsState()
    val wifiOnly by setupVm.wifiOnly.collectAsState()
    val downloadingIds by modelVm.downloadingModelIds.collectAsState()
    val downloadProgress by modelVm.downloadProgress.collectAsState()
    val status by modelVm.statusMessage.collectAsState()
    val settings by rememberCompanionSettings()
    val context = LocalContext.current
    val storage = remember(context) { LocalModelStorage(context) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(status) {
        status?.let {
            snackbar.showSnackbar(it)
            modelVm.consumeStatusMessage()
        }
    }

    // Read from disk each time the setup state changes, so a finished download or a removal shows at once.
    val installedIds = remember(state, downloadingIds) {
        ModelCatalog.entries.filter { storage.isInstalled(it.id) }.map { it.id }.toSet()
    }
    val caps = modelVm.deviceCapabilities
    val deviceLines = listOf(
        String.format(java.util.Locale.US, "Memory: %.1f GB", caps.totalRamGb),
        "Chip: ${caps.cpuArch}" + if (caps.isArm64) " (64-bit)" else "",
        "Performance tier: ${caps.devicePerformanceTier}"
    )

    Scaffold(
        containerColor = SurfaceBase,
        snackbarHost = { SnackbarHost(snackbar) }
    ) { inner ->
        val s = state ?: return@Scaffold
        PhoneAiContent(
            companionName = settings.displayName(settings.form ?: CompanionForm.ZURI),
            state = s,
            installedIds = installedIds,
            downloadingIds = downloadingIds,
            downloadProgress = downloadProgress,
            wifiOnly = wifiOnly,
            freeStorage = Formatters.formatBytes(modelVm.availableStorageMb * 1024 * 1024),
            ramMb = modelVm.ramMb,
            deviceLines = deviceLines,
            initialJob = initialJob,
            onBack = onBack,
            onOpenInternetMode = onOpenInternetMode,
            onGetPart = { setupVm.setUp(listOf(it)) },
            onGetMissing = { setupVm.setUp() },
            onWifiOnly = { setupVm.setWifiOnly(it) },
            onGetModel = modelVm::installModel,
            onPauseModel = modelVm::pauseDownload,
            onCancelModel = modelVm::cancelDownload,
            onUseModel = { part, id ->
                when (part) {
                    SetupPart.HEAR -> modelVm.selectActiveAsrModel(id)
                    SetupPart.THINK -> modelVm.selectActiveLlmModel(id)
                    SetupPart.SPEAKERS -> Unit
                }
            },
            onRemoveModel = modelVm::deleteModel,
            modifier = Modifier.padding(inner)
        )
    }
}
