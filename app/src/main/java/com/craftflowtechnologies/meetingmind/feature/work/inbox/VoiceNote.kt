package com.craftflowtechnologies.meetingmind.feature.work.inbox

/** Rules for the inline voice note in the Work Inbox. No Android types, so they are unit tested. */
object VoiceNoteRules {
    /** A voice note stops on its own at ten minutes. */
    const val MAX_MS = 10L * 60_000L

    /** "0:SS" under a minute, then "M:SS". Whole seconds, rounded down. */
    fun formatTimer(ms: Long): String {
        val total = ms.coerceAtLeast(0L) / 1000L
        return "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
    }

    fun isAtLimit(ms: Long): Boolean = ms >= MAX_MS
}

/**
 * Where a voice note is. Idle → Recording → Saved (the clip is kept and added to the inbox) or Cancelled (the
 * clip is discarded). Saved and Cancelled return to Idle when the next note starts or the screen resets.
 */
sealed interface VoiceNoteState {
    data object Idle : VoiceNoteState
    data class Recording(val elapsedMs: Long = 0L) : VoiceNoteState
    data class Saved(val path: String, val durationMs: Long) : VoiceNoteState
    data object Cancelled : VoiceNoteState
}

/** The transitions of [VoiceNoteState]. Each one returns the new state; a step that does not apply returns the state as it was. */
object VoiceNoteMachine {
    /** Starts a note from Idle, Saved or Cancelled. A note already recording stays as it is. */
    fun start(state: VoiceNoteState): VoiceNoteState = if (state is VoiceNoteState.Recording) state else VoiceNoteState.Recording(0L)

    /** Moves the timer on while recording, never past the limit. */
    fun tick(state: VoiceNoteState, elapsedMs: Long): VoiceNoteState =
        if (state is VoiceNoteState.Recording) VoiceNoteState.Recording(elapsedMs.coerceIn(0L, VoiceNoteRules.MAX_MS)) else state

    /** Ends a recording. With a clip path it is Saved; without one (nothing usable was captured) it is Cancelled. */
    fun stop(state: VoiceNoteState, path: String?, durationMs: Long): VoiceNoteState = when {
        state !is VoiceNoteState.Recording -> state
        path != null -> VoiceNoteState.Saved(path, durationMs)
        else -> VoiceNoteState.Cancelled
    }

    /** Discards a recording in progress. */
    fun cancel(state: VoiceNoteState): VoiceNoteState = if (state is VoiceNoteState.Recording) VoiceNoteState.Cancelled else state

    /** Back to Idle once a note is saved or cancelled. */
    fun reset(state: VoiceNoteState): VoiceNoteState =
        if (state is VoiceNoteState.Saved || state is VoiceNoteState.Cancelled) VoiceNoteState.Idle else state
}
