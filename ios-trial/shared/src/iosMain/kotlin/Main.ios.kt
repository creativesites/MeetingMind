package trial.app

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.HttpTimeout
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import platform.Foundation.NSTemporaryDirectory
import platform.UIKit.UIApplication
import platform.UIKit.UIViewController

/** What Swift starts: the app's screens around the recorder written in Swift. */
class TrialHost(recorder: Recorder) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val folder = appFolder()
    private val trial = Trial(
        database = openDatabase(File(File(folder), "meetmind.db").path),
        recorder = recorder,
        transport = ProxyTransport(
            client = HttpClient(Darwin) { install(HttpTimeout) },
            installId = Settings.installId(),
            planId = { Settings.planId },
            workFolder = NSTemporaryDirectory().trimEnd('/')
        ),
        folder = folder,
        scope = scope,
        keepAwake = { UIApplication.sharedApplication.idleTimerDisabled = it }
    )
    private val recovered = scope.launch { trial.recover() }

    /**
     * [sample] adds and opens a made-up transcript; [recordSeconds] above 0 records that long by
     * itself. Both are for the automatic check on GitHub and come from the debug build only.
     */
    fun screen(sample: Boolean, recordSeconds: Int): UIViewController {
        if (recordSeconds > 0) scope.launch {
            recovered.join()
            trial.startRecording()
            delay(recordSeconds * 1000L)
            trial.stopRecording()
        }
        return ComposeUIViewController {
            var open by remember { mutableStateOf<String?>(null) }
            LaunchedEffect(sample) { if (sample) { recovered.join(); open = trial.addSample() } }
            TrialApp(trial, openFirst = open)
        }
    }
}
