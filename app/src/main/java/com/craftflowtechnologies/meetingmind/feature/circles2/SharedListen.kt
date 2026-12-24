package com.craftflowtechnologies.meetingmind.feature.circles2

import android.content.Context
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackController
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackPhase
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesResult
import com.craftflowtechnologies.meetingmind.core.circles2.MediaAttachment
import com.craftflowtechnologies.meetingmind.core.circles2.SharedReader
import com.craftflowtechnologies.meetingmind.core.circles2.SharedThing
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

/**
 * "Listen" on something shared. Making the voice takes a while, so it runs here rather than on the card: scrolling
 * the card away or closing the page doesn't stop it, and every card for the same file shows the same progress.
 */
object SharedListen {
    data class State(val preparing: Map<String, Float> = emptyMap(), val failed: Map<String, String> = emptyMap())

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state

    fun playbackId(path: String) = "shared:$path"

    /**
     * Plays [file]'s thing: the sharer's [recording] when they sent one, otherwise read by this phone. Tapping again
     * while it plays pauses it.
     */
    fun toggle(
        context: Context, circleId: String, file: MediaAttachment, recording: MediaAttachment?, title: String, from: String,
        open: suspend () -> CirclesResult<SharedThing>
    ) {
        val app = context.applicationContext
        val id = playbackId(file.path)
        val playing = PlaybackController.state.value
        if (playing.recordingId == id && playing.phase == PlaybackPhase.PLAYING) { PlaybackController.pause(); return }
        if (file.path in _state.value.preparing) return
        _state.update { State(it.preparing + (file.path to 0f), it.failed - file.path) }
        scope.launch {
            val audio: File?
            var problem = "Couldn't make the audio. Check your connection and try again."
            audio = try {
                if (recording != null) recordingFile(app, circleId, recording)
                else when (val opened = open()) {
                    is CirclesResult.Err -> { problem = opened.failure.message; null }
                    is CirclesResult.Ok -> SharedReader(app).audio(opened.value, file.path, from) { p ->
                        _state.update { s -> if (file.path in s.preparing) s.copy(preparing = s.preparing + (file.path to p)) else s }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            _state.update { State(it.preparing - file.path, if (audio == null) it.failed + (file.path to problem) else it.failed - file.path) }
            if (audio != null) PlaybackController.play(app, id, title, audio)
        }
    }

    private suspend fun recordingFile(context: Context, circleId: String, recording: MediaAttachment): File? {
        val bytes = CircleMediaCache.fetch(context, circleId, recording.path) ?: return null
        val ext = when (recording.mime) { "audio/ogg" -> "ogg"; "audio/aac" -> "aac"; else -> "m4a" }
        val out = File(context.cacheDir, "shared_audio/rec_${recording.path.hashCode().toUInt()}.$ext")
        out.parentFile?.mkdirs()
        if (out.length() != bytes.size.toLong()) out.writeBytes(bytes)
        return out
    }
}
