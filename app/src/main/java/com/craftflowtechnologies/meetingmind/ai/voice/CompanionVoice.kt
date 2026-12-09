package com.craftflowtechnologies.meetingmind.ai.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.craftflowtechnologies.meetingmind.core.companion.play.CompanionSpeech
import com.craftflowtechnologies.meetingmind.core.companion.play.CompanionVoiceStyle
import com.craftflowtechnologies.meetingmind.core.companion.play.SpokenPart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * The companion speaking aloud, live, on the phone's own text-to-speech: offline, free and private.
 * (Read to Me renders whole readings to a file; this is for a sentence or two said now.)
 *
 * It speaks one sentence at a time with a breath between ([CompanionSpeech.pace]), reports how far
 * into the text it has got ([spokenChars]) so the words can appear as they are said, and a [level]
 * that jumps on each word so the companion's face can move with its voice.
 *
 * Nothing is spoken until the engine is ready; if the phone has no voice, [available] stays false
 * and [speak] reports it, so the stage can say so instead of pretending.
 */
class CompanionVoice(context: Context) {
    private val app = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /** Characters of the current text already spoken; the whole length once it has finished. */
    private val _spokenChars = MutableStateFlow(0)
    val spokenChars: StateFlow<Int> = _spokenChars.asStateFlow()

    /** Null until the engine has answered; then whether this phone can speak. */
    private val _available = MutableStateFlow<Boolean?>(null)
    val available: StateFlow<Boolean?> = _available.asStateFlow()

    @Volatile private var lastWordAt = 0L
    @Volatile private var parts: List<SpokenPart> = emptyList()
    @Volatile private var total = 0
    @Volatile private var session = 0

    /** 0..1, read in draw code: a pulse on each spoken word that decays in about a third of a second. */
    fun level(): Float {
        if (!_speaking.value) return 0f
        val since = System.currentTimeMillis() - lastWordAt
        return (1f - since / 320f).coerceIn(0.12f, 1f)
    }

    /** True when the phone's ringer is on silent or vibrate: the companion then stays quiet unless asked. */
    fun phoneIsSilent(): Boolean {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        return audio.ringerMode != AudioManager.RINGER_MODE_NORMAL
    }

    /** Says [text]. Anything already being said stops first. */
    fun speak(text: String, style: CompanionVoiceStyle) {
        val spoken = CompanionSpeech.pace(text)
        if (spoken.isEmpty()) return
        val run = {
            val engine = tts
            if (engine != null && ready) {
                val mine = ++session
                parts = spoken
                total = text.length
                _spokenChars.value = 0
                engine.stop()
                engine.setPitch(style.pitch)
                engine.setSpeechRate(style.rate)
                _speaking.value = true
                spoken.forEachIndexed { i, part ->
                    val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1f) }
                    engine.speak(CompanionSpeech.forVoice(part.text), if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, params, "$mine:$i")
                    if (part.pauseAfterMs > 0) engine.playSilentUtterance(part.pauseAfterMs, TextToSpeech.QUEUE_ADD, "$mine:$i:pause")
                }
            }
        }
        if (ready) run() else { pending = run; ensureEngine() }
    }

    fun stop() {
        session++
        pending = null
        runCatching { tts?.stop() }
        _speaking.value = false
        _spokenChars.value = total
    }

    /** Starts the engine ahead of the first sentence, so the first reply isn't late. */
    fun warmUp() = ensureEngine()

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }

    private fun ensureEngine() {
        if (tts != null) return
        tts = TextToSpeech(app) { status ->
            val engine = tts
            if (status != TextToSpeech.SUCCESS || engine == null) {
                Log.w(TAG, "text-to-speech unavailable: $status")
                _available.value = false
                pending = null
                return@TextToSpeech
            }
            val locale = Locale.getDefault()
            val language = runCatching { engine.setLanguage(locale) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
            if (language == TextToSpeech.LANG_MISSING_DATA || language == TextToSpeech.LANG_NOT_SUPPORTED) {
                runCatching { engine.setLanguage(Locale.US) }
            }
            runCatching {
                engine.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
            }
            engine.setOnUtteranceProgressListener(Listener())
            ready = true
            _available.value = true
            pending?.invoke()
            pending = null
        }
    }

    private inner class Listener : UtteranceProgressListener() {
        private fun partOf(id: String?): Pair<Int, Int>? {
            val bits = id?.split(':') ?: return null
            if (bits.size != 2) return null // a pause
            val s = bits[0].toIntOrNull() ?: return null
            val i = bits[1].toIntOrNull() ?: return null
            return if (s == session) s to i else null
        }

        override fun onStart(utteranceId: String?) {
            val (_, i) = partOf(utteranceId) ?: return
            lastWordAt = System.currentTimeMillis()
            parts.getOrNull(i)?.let { _spokenChars.value = it.start }
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            val (_, i) = partOf(utteranceId) ?: return
            lastWordAt = System.currentTimeMillis()
            // The engine was given the part without quotation marks, so its offsets run a little short:
            // close enough for words that appear as they are spoken.
            parts.getOrNull(i)?.let { _spokenChars.value = (it.start + end).coerceAtMost(it.start + it.text.length) }
        }

        override fun onDone(utteranceId: String?) {
            val (_, i) = partOf(utteranceId) ?: return
            parts.getOrNull(i)?.let { _spokenChars.value = it.start + it.text.length }
            if (i >= parts.lastIndex) { _spokenChars.value = total; _speaking.value = false }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) { finish(utteranceId) }
        override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
        override fun onStop(utteranceId: String?, interrupted: Boolean) { finish(utteranceId) }

        private fun finish(utteranceId: String?) {
            partOf(utteranceId) ?: return
            _spokenChars.value = total
            _speaking.value = false
        }
    }

    private companion object { const val TAG = "CompanionVoice" }
}
