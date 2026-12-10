package com.craftflowtechnologies.meetingmind.feature.personal.sky

import android.app.Service
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import android.os.Process
import com.craftflowtechnologies.meetingmind.core.diagnostics.Breadcrumbs
import com.craftflowtechnologies.meetingmind.core.diagnostics.ExitHistory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors

/**
 * Zuri's read, run in its own process ([SkyReadService], `:zuri`).
 *
 * The read runs the on-device model, whose native code can crash in a way no catch can stop, and
 * that crash closed the whole app. Here the same [ModelSkyReader] runs in a separate process. If it
 * dies, the read says it stopped and the sky stays open. Only the theme's name and the chosen
 * reflections cross the boundary, as plain strings, and they stay on the phone.
 */
class IsolatedSkyReader(
    private val context: Context,
    private val inProcess: SkyReader = ModelSkyReader(DeviceSkyModel(context)),
    private val cloud: SkyReader = CloudSkyReader(AppCloudSkyModel(context))
) : SkyReader {

    /** The cloud when the journal's settings allow it, else the phone. Nothing native is loaded here. */
    override suspend fun route(): SkyRoute =
        cloud.route().takeIf { it == SkyRoute.CLOUD } ?: inProcess.route()

    /**
     * The cloud first, like the journal's pages. If the cloud can't answer (offline, out of
     * allowance), the phone's own model tries, in its own process.
     */
    override suspend fun read(name: String, entries: List<String>): SkyReadOutcome {
        if (cloud.route() == SkyRoute.CLOUD) {
            Breadcrumbs.log("sky", "read: in the cloud, ${entries.size} entries")
            val outcome = runCatching { cloud.read(name, entries) }.getOrElse { SkyReadOutcome.Failed(ModelSkyReader.FAILED) }
            if (outcome is SkyReadOutcome.Written) return outcome
            if (inProcess.route() == SkyRoute.NONE) return outcome as? SkyReadOutcome.Failed ?: SkyReadOutcome.Failed(ModelSkyReader.FAILED)
            Breadcrumbs.log("sky", "read: the cloud gave nothing, trying the phone's model")
        }
        return readOnDevice(name, entries)
    }

    private suspend fun readOnDevice(name: String, entries: List<String>): SkyReadOutcome {
        val app = context.applicationContext
        val outcome = CompletableDeferred<SkyReadOutcome>()
        val handler = Handler(Looper.getMainLooper()) { message ->
            when (message.what) {
                SkyReadProtocol.MSG_WRITTEN -> outcome.complete(
                    message.data.getString(SkyReadProtocol.KEY_TEXT)?.let { SkyReadOutcome.Written(it) } ?: SkyReadOutcome.Failed(ModelSkyReader.FAILED)
                )
                SkyReadProtocol.MSG_NO_MODEL -> outcome.complete(SkyReadOutcome.NoModel)
                SkyReadProtocol.MSG_FAILED -> outcome.complete(SkyReadOutcome.Failed(message.data.getString(SkyReadProtocol.KEY_TEXT) ?: ModelSkyReader.FAILED))
            }
            true
        }
        val ours = Messenger(handler)
        val connected = CompletableDeferred<Unit>()
        val connection = object : ServiceConnection {
            override fun onServiceConnected(name0: ComponentName, binder: IBinder) {
                connected.complete(Unit)
                val message = Message.obtain(null, SkyReadProtocol.MSG_READ).apply {
                    data = Bundle().apply {
                        putString(SkyReadProtocol.KEY_NAME, name)
                        putStringArrayList(SkyReadProtocol.KEY_ENTRIES, ArrayList(entries))
                        // The :zuri process never reads Settings, so it is told which model the person chose.
                        putString(SkyReadProtocol.KEY_MODEL, com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.userSelectedModelId)
                    }
                    replyTo = ours
                }
                runCatching { Messenger(binder).send(message) }.onFailure { outcome.complete(SkyReadOutcome.Failed(ModelSkyReader.FAILED)) }
            }

            // The read's process died: the on-device model crashed, or the system stopped it for memory.
            override fun onServiceDisconnected(name0: ComponentName) { stopped() }
            override fun onBindingDied(name0: ComponentName) { stopped() }

            private fun stopped() {
                if (outcome.complete(SkyReadOutcome.Failed(STOPPED))) Breadcrumbs.log("sky", "read: the :zuri process stopped before the read came back")
            }
        }

        Breadcrumbs.log("sky", "read: starting in :zuri, ${entries.size} entries, ${entries.sumOf { it.length }} chars")
        val bound = runCatching { app.bindService(Intent(app, SkyReadService::class.java), connection, Context.BIND_AUTO_CREATE) }.getOrDefault(false)
        if (!bound) return inProcessFallback(name, entries)
        try {
            if (withTimeoutOrNull(CONNECT_TIMEOUT_MS) { connected.await() } == null) {
                outcome.complete(SkyReadOutcome.Failed(ModelSkyReader.FAILED))
            }
            val result = withTimeoutOrNull(READ_TIMEOUT_MS) { outcome.await() } ?: SkyReadOutcome.Failed(ModelSkyReader.FAILED)
            if (result is SkyReadOutcome.Failed && result.line == STOPPED) {
                // Write down how the process ended (a native crash, or low memory) for Settings, Diagnostics.
                withContext(Dispatchers.IO) { runCatching { ExitHistory.record(app) } }
            }
            return result
        } finally {
            // Unbinding while the read is still running stops its process, which frees the model.
            runCatching { app.unbindService(connection) }
        }
    }

    /** No separate process could be started (it should always start): read here, as before. */
    private suspend fun inProcessFallback(name: String, entries: List<String>): SkyReadOutcome {
        Breadcrumbs.log("sky", "read: :zuri would not bind, reading in the app's process")
        return inProcess.read(name, entries)
    }

    companion object {
        const val CONNECT_TIMEOUT_MS = 20_000L
        /** Loading the model, then the read's own limit, with room to spare. */
        const val READ_TIMEOUT_MS = ModelSkyReader.DEVICE_TIMEOUT_MS + 90_000L
        const val STOPPED = "Zuri's read stopped on this phone before it finished. The on-device model may need more free memory; " +
            "close other apps and try again. Your reflections are unchanged."
    }
}

/**
 * Zuri's read in the `:zuri` process, so a crash in the on-device model ends only this process.
 * One read at a time. If the sky leaves before the read is back, this process is stopped, which
 * frees the model at once.
 */
class SkyReadService : Service() {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "sky-read").apply { isDaemon = true } }
    @Volatile private var busy = false

    private val messenger = Messenger(Handler(Looper.getMainLooper()) { message ->
        if (message.what == SkyReadProtocol.MSG_READ) {
            val reply = message.replyTo
            val name = message.data.getString(SkyReadProtocol.KEY_NAME)
            val entries = message.data.getStringArrayList(SkyReadProtocol.KEY_ENTRIES).orEmpty()
            message.data.getString(SkyReadProtocol.KEY_MODEL)?.let {
                com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.userSelectedModelId = it
            }
            if (reply != null && name != null) {
                busy = true
                worker.execute { read(reply, name, entries) }
            }
        }
        true
    })

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onUnbind(intent: Intent?): Boolean {
        if (busy) {
            Breadcrumbs.log("sky", "service: the sky left before the read was back, stopping")
            Process.killProcess(Process.myPid())
        }
        return false
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun read(reply: Messenger, name: String, entries: List<String>) {
        Breadcrumbs.log("sky", "service: reading ${entries.size} entries")
        val outcome = runCatching { runBlocking { ModelSkyReader(DeviceSkyModel(applicationContext)).read(name, entries) } }
            .getOrElse { SkyReadOutcome.Failed(ModelSkyReader.FAILED) }
        busy = false
        val (what, text) = when (outcome) {
            is SkyReadOutcome.Written -> SkyReadProtocol.MSG_WRITTEN to outcome.text
            SkyReadOutcome.NoModel -> SkyReadProtocol.MSG_NO_MODEL to null
            is SkyReadOutcome.Failed -> SkyReadProtocol.MSG_FAILED to outcome.line
        }
        Breadcrumbs.log("sky", "service: finished, ${outcome::class.simpleName}")
        val message = Message.obtain(null, what).apply { if (text != null) data = Bundle().apply { putString(SkyReadProtocol.KEY_TEXT, text) } }
        runCatching { reply.send(message) }
        stopSelf()
    }
}

/** Message codes and keys shared by [IsolatedSkyReader] and [SkyReadService]. */
internal object SkyReadProtocol {
    const val MSG_READ = 1
    const val MSG_WRITTEN = 2
    const val MSG_NO_MODEL = 3
    const val MSG_FAILED = 4

    const val KEY_NAME = "name"
    const val KEY_ENTRIES = "entries"
    const val KEY_TEXT = "text"
    const val KEY_MODEL = "model"
}
