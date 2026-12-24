package com.craftflowtechnologies.meetingmind.feature.prayer

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.live.LiveAvailability
import com.craftflowtechnologies.meetingmind.ai.live.LiveEndpoints
import com.craftflowtechnologies.meetingmind.ai.live.GeminiLiveVoice
import com.craftflowtechnologies.meetingmind.ai.live.LiveVoiceEvent
import com.craftflowtechnologies.meetingmind.ai.live.LiveVoiceState
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository
import com.craftflowtechnologies.meetingmind.core.devotional.LocalDay
import com.craftflowtechnologies.meetingmind.core.model.NoteStatus
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.prayer.PrayMode
import com.craftflowtechnologies.meetingmind.core.prayer.PraySetup
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerCompanion
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** One line of the conversation: who, and what. */
data class PrayLine(val mine: Boolean, val text: String)

object PrayLines {
    /**
     * Adds a streamed transcript piece. Pieces arrive a word or so at a time, spaces included
     * (sometimes a piece is only a space); they're joined as they come and tidied, and a change of
     * speaker starts a new line.
     */
    fun append(lines: List<PrayLine>, mine: Boolean, piece: String): List<PrayLine> {
        if (piece.isEmpty()) return lines
        val last = lines.lastOrNull()
        return if (last != null && last.mine == mine) lines.dropLast(1) + last.copy(text = tidy(last.text + piece))
        else if (piece.isBlank()) lines
        else lines + PrayLine(mine, tidy(piece).trimStart())
    }

    private fun tidy(s: String) = s.replace(Regex("[ \\t]+"), " ").replace(Regex(" ([,.!?;:])"), "$1")
}

data class PrayUi(
    /** Null until checked; false when Internet mode or a key is missing. */
    val available: Boolean? = null,
    val requests: List<Pair<String, String>> = emptyList(),
    val devotional: String? = null,
    val devotionalPrayer: String? = null,
    val started: Boolean = false,
    val state: LiveVoiceState = LiveVoiceState.CONNECTING,
    val lines: List<PrayLine> = emptyList(),
    val error: String? = null,
    val savedNoteId: String? = null,
    val muted: Boolean = false,
    /** While connecting: where it's got to. */
    val stage: String = "",
    /** When the conversation began (for the timer). */
    val startedAt: Long = 0,
    /** Singing together right now (from "Sing with me" until the song's turn ends). */
    val singing: Boolean = false,
    val mode: PrayMode = PrayMode.TOGETHER,
    /** The hymn picked at the start, offered again by "Sing". */
    val song: String? = null,
    /** Whether the person's voice cuts the companion off: on with a headset, "Calm" on the loudspeaker, unless chosen. */
    val voiceInterrupt: Boolean = false,
    val headset: Boolean = false,
    /** What the person chose to begin with; the clearing shows it. */
    val setup: PraySetup? = null
)

/** "Interrupt by voice": saved once the person chooses; until then it follows the audio route. */
internal object InterruptPref {
    private const val FILE = "live_voice"
    private const val KEY = "interrupt_by_voice"
    fun load(context: android.content.Context): Boolean? = runCatching {
        val p = context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE)
        if (p.contains(KEY)) p.getBoolean(KEY, false) else null
    }.getOrNull()
    fun save(context: android.content.Context, value: Boolean) {
        runCatching { context.getSharedPreferences(FILE, android.content.Context.MODE_PRIVATE).edit().putBoolean(KEY, value).apply() }
    }
}

class PrayWithMeViewModel(app: Application) : AndroidViewModel(app) {
    private val _ui = MutableStateFlow(PrayUi())
    val ui: StateFlow<PrayUi> = _ui.asStateFlow()
    private var session: GeminiLiveVoice? = null
    private var jobs = mutableListOf<Job>()
    // Mirrored from the session so the screen can collect them before the session exists.
    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()
    private val _userLevel = MutableStateFlow(0f)
    val userLevel: StateFlow<Float> = _userLevel.asStateFlow()
    private var current: PraySetup? = null

    init {
        viewModelScope.launch {
            // Live prayer is online by nature and chosen here, so any live route will do: a paid plan's own key,
            // MeetingMind's managed service (Pro, or a free allowance the service meters), or a tester key.
            // Recordings can stay offline; this screen never sends anything until the person starts.
            val liveRoute = LiveEndpoints.availability(app)
            val db = MeetMindDatabase.getInstance(app)
            val requests = runCatching {
                db.noteDao().getUpdatedSince(0, 400).map { with(NoteCodec) { it.toDomain() } }
                    .filter { it.workflow == RecordingType.PRAYER_REQUEST && it.status == NoteStatus.OPEN && it.archivedAt == null }
                    .map { it.id to it.title.ifBlank { "A prayer request" } }
            }.getOrDefault(emptyList())
            val today = runCatching { DevotionalRepository(app).find(LocalDay.today())?.devotional }.getOrNull()
            _ui.value = _ui.value.copy(
                available = liveRoute != LiveAvailability.NONE,
                requests = requests,
                devotional = today?.let { d -> listOfNotNull(d.title, d.scripture.firstOrNull()?.display(), d.reflection.joinToString(" "), d.question).joinToString("\n") },
                devotionalPrayer = today?.prayer
            )
        }
    }

    fun start(setup: PraySetup, voice: String) {
        if (session != null) return
        viewModelScope.launch {
            if (LiveEndpoints.availability(getApplication()) == LiveAvailability.NONE) {
                _ui.value = _ui.value.copy(error = "Live prayer needs MeetingMind's AI service or your own Gemini key, and neither is set up on this build.")
                return@launch
            }
            // One id for the whole conversation: the managed service charges it once, however often it reconnects.
            val conversationId = java.util.UUID.randomUUID().toString()
            val name = UserPreferencesManager(getApplication()).preferencesFlow.first().identity.displayName?.substringBefore(' ')
            val full = setup.copy(name = name)
            current = full
            val app = getApplication<Application>()
            val live = GeminiLiveVoice(
                endpoint = { LiveEndpoints.resolve(app, GeminiLiveVoice.MODEL, conversationId) },
                setup = GeminiLiveVoice.setupMessage(PrayerCompanion.systemInstruction(full), voice),
                context = app
            )
            session = live
            live.setVoiceInterrupt(InterruptPref.load(getApplication()))
            _ui.value = _ui.value.copy(started = true, lines = emptyList(), error = null, savedNoteId = null, startedAt = System.currentTimeMillis(),
                mode = full.mode, song = full.worship, singing = full.worship != null, setup = full)
            jobs += launch { live.level.collect { _level.value = it } }
            jobs += launch { live.userLevel.collect { _userLevel.value = it } }
            jobs += launch { live.state.collect { s -> _ui.value = _ui.value.copy(state = s) } }
            jobs += launch { live.headset.collect { h -> _ui.value = _ui.value.copy(headset = h, voiceInterrupt = live.voiceInterruptEnabled()) } }
            jobs += launch { live.stage.collect { s -> _ui.value = _ui.value.copy(stage = s) } }
            jobs += launch {
                live.events.collect { e ->
                    when (e) {
                        LiveVoiceEvent.Ready -> live.say(PrayerCompanion.opening(full))
                        is LiveVoiceEvent.Heard -> append(true, e.text)
                        is LiveVoiceEvent.Said -> append(false, e.text)
                        LiveVoiceEvent.TurnDone -> if (_ui.value.singing && _ui.value.lines.lastOrNull()?.mine == false) _ui.value = _ui.value.copy(singing = false)
                        is LiveVoiceEvent.Failed -> _ui.value = _ui.value.copy(error = e.message)
                        else -> Unit
                    }
                }
            }
            live.start()
        }
    }

    /** Joins streamed transcript pieces into lines, one per speaker turn. */
    private fun append(mine: Boolean, piece: String) {
        _ui.value = _ui.value.copy(lines = PrayLines.append(_ui.value.lines, mine, piece))
    }

    /** Typed words: shown as the person's own line, and sent as their turn. */
    fun say(text: String) {
        val t = text.trim().takeIf { it.isNotEmpty() } ?: return
        _ui.value = _ui.value.copy(lines = _ui.value.lines + PrayLine(true, t))
        session?.say(t)
    }

    /** "Sing with me": a hymn now, the one chosen at the start, or following the person's own song. */
    fun sing(song: String? = _ui.value.song) {
        _ui.value = _ui.value.copy(singing = true)
        session?.say(PrayerCompanion.singNow(song))
    }

    /** The quick asks under the conversation. */
    fun ask(prompt: String) { session?.say(prompt) }

    /** The "Interrupt by voice" switch; saved so it stays as chosen. */
    fun toggleVoiceInterrupt() {
        val on = !_ui.value.voiceInterrupt
        InterruptPref.save(getApplication(), on)
        session?.setVoiceInterrupt(on)
        _ui.value = _ui.value.copy(voiceInterrupt = on)
    }

    /** Tap on the orb while the companion speaks: take the floor now. */
    fun interrupt() { session?.interrupt() }

    fun toggleMute() {
        val m = !_ui.value.muted
        session?.setMuted(m)
        _ui.value = _ui.value.copy(muted = m)
    }

    fun end() {
        session?.end()
        session = null
        jobs.forEach { it.cancel() }; jobs.clear()
        _ui.value = _ui.value.copy(state = LiveVoiceState.ENDED)
    }

    /** Keeps the prayer as a Prayer note, if the person wants to. */
    fun save() = viewModelScope.launch {
        val lines = _ui.value.lines.ifEmpty { return@launch }
        val notes = NoteRepository(getApplication(), MeetMindDatabase.getInstance(getApplication()))
        val mode = current?.mode ?: PrayMode.TOGETHER
        val workflow = if (mode == PrayMode.TALK_IT_THROUGH) RecordingType.REFLECTION else RecordingType.PRAYER
        val note = notes.createNote(workflow = workflow, title = if (mode == PrayMode.TALK_IT_THROUGH) "Talking it through" else "Prayed with a companion", useTemplate = false)
        val blocks = lines.map { l ->
            com.craftflowtechnologies.meetingmind.core.model.NoteBlock(
                NoteRepository.newId("block"), note.id, 0, com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.PARAGRAPH,
                com.craftflowtechnologies.meetingmind.core.notes.RichText.plain((if (l.mine) "Me: " else "Companion: ") + l.text)
            )
        }
        notes.saveBlocks(note.id, blocks)
        _ui.value = _ui.value.copy(savedNoteId = note.id)
        // A kept prayer gets a flower in the garden, named for what was brought.
        if (mode != PrayMode.TALK_IT_THROUGH) com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden
            .inFilesDir(getApplication<Application>().filesDir)
            .add(current?.requests?.firstOrNull() ?: "Time together", mode.label)
    }

    fun reset() {
        session?.end(); session = null
        jobs.forEach { it.cancel() }; jobs.clear()
        _ui.value = _ui.value.copy(started = false, lines = emptyList(), error = null, savedNoteId = null, muted = false)
    }

    override fun onCleared() { end(); super.onCleared() }
}
