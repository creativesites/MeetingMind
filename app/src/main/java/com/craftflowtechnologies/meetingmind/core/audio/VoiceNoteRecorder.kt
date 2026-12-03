package com.craftflowtechnologies.meetingmind.core.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.util.UUID

/** A short clip the Work Inbox voice note recorder finished: the file in the inbox folder, and how long it runs. */
data class VoiceClip(val file: File, val durationMs: Long)

/**
 * A standalone MediaRecorder for one short voice note in the Work Inbox. It is not the meeting recorder: it has no
 * service, no checkpoints and no meeting folder. The clip is written as AAC in an m4a container, mono at 16 kHz,
 * straight into the inbox folder so that adding it to the inbox does not copy it again.
 */
class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var startedAtMs: Long = 0L

    val isRecording: Boolean get() = recorder != null

    /** Where a new voice note is written: the inbox folder, named like a shared file. */
    fun newClipFile(): File {
        val dir = File(context.filesDir, "inbox").apply { mkdirs() }
        return File(dir, "${UUID.randomUUID()}_voice-note.m4a")
    }

    /** Starts capturing to [target]. Returns false, with nothing left behind, when the microphone will not start. */
    fun start(target: File): Boolean {
        if (recorder != null) return false
        val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        return try {
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16_000)
                setAudioEncodingBitRate(64_000)
                setOutputFile(target.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            file = target
            startedAtMs = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            Log.w("VoiceNoteRecorder", "Could not start the voice note: ${e.message}")
            runCatching { mr.release() }
            runCatching { target.delete() }
            false
        }
    }

    /** Milliseconds captured so far in this recording; 0 when not recording. */
    fun elapsedMs(): Long = if (recorder == null) 0L else System.currentTimeMillis() - startedAtMs

    /**
     * Ends the recording and returns the clip. Null when there is nothing usable: MediaRecorder refuses a clip with no
     * audio in it, and the empty file is removed.
     */
    fun stop(): VoiceClip? {
        val mr = recorder ?: return null
        val target = file
        val duration = elapsedMs()
        var stopped = true
        try {
            mr.stop()
        } catch (e: Exception) {
            Log.w("VoiceNoteRecorder", "Stop failed (nothing captured?): ${e.message}")
            stopped = false
        } finally {
            release()
        }
        if (target == null) return null
        if (!stopped || !target.exists() || target.length() == 0L) {
            runCatching { target.delete() }
            return null
        }
        return VoiceClip(target, duration)
    }

    /** Stops and deletes the clip. */
    fun cancel() {
        val target = file
        if (recorder != null) {
            runCatching { recorder?.stop() }
            release()
        }
        target?.let { runCatching { it.delete() } }
        file = null
    }

    /** Releases the microphone without keeping anything. Safe to call at any time. */
    fun release() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        file = null
    }
}
