package com.craftflowtechnologies.meetingmind.feature.companionplay

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.ai.companion.CompanionPlayEngine
import com.craftflowtechnologies.meetingmind.ai.faith.FaithAuthorityGuard
import com.craftflowtechnologies.meetingmind.ai.faith.Prompts
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory
import com.craftflowtechnologies.meetingmind.ai.voice.CompanionVoice
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.LocalClock
import com.craftflowtechnologies.meetingmind.core.companion.play.CompanionSpeech
import com.craftflowtechnologies.meetingmind.core.companion.play.LocalPlay
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayLine
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayMood
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNote
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNoteFacts
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNotes
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayOrigin
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayReply
import com.craftflowtechnologies.meetingmind.core.companion.play.PlaySpark
import com.craftflowtechnologies.meetingmind.core.companion.play.PlaySparks
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWhen
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWho
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.ModelTier
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.work.WorkPrivacy
import com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

/** One line on the stage: something the person said, or something the companion said back. */
data class StageTurn(
    val id: Int,
    val fromUser: Boolean,
    val text: String,
    /** The companion's reply, with its sources and where its words came from. Null for the person's lines and greetings. */
    val reply: PlayReply? = null,
    /** The option picked in this turn's quiz, once one is. */
    val picked: Int? = null
)

data class StageState(
    val turns: List<StageTurn> = emptyList(),
    /** Non-null while the companion is working on an answer. */
    val busy: PlayKind? = null,
    val voiceOn: Boolean = true,
    /** Notes the companion may read. Zero means it has nothing to draw on yet. */
    val noteCount: Int = 0,
    val mood: PlayMood = PlayMood.WARM,
    /** A moment of delight after a right answer. */
    val cheering: Boolean = false
)

/**
 * The companion's stage (design/home-first-light): the conversation, the plays, the voice. One per
 * activity, so the conversation is still there if the stage is closed and opened again.
 */
class CompanionPlayViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val prefs = application.getSharedPreferences("companion_play", Context.MODE_PRIVATE)
    private val random = Random(System.nanoTime())

    private val _state = MutableStateFlow(StageState(voiceOn = prefs.getBoolean(KEY_VOICE, true)))
    val state: StateFlow<StageState> = _state.asStateFlow()

    /** Today's line for Home's "From your notes". */
    private val _spark = MutableStateFlow<PlaySpark?>(null)
    val spark: StateFlow<PlaySpark?> = _spark.asStateFlow()

    val voice = CompanionVoice(application)

    /** The turn being spoken aloud right now, so its words can appear as they are said. */
    private val _speakingTurn = MutableStateFlow<Int?>(null)
    val speakingTurn: StateFlow<Int?> = _speakingTurn.asStateFlow()

    private var form: CompanionForm = CompanionForm.ZURI
    private var who = PlayWho("Zuri", null, today())
    private var notes: List<PlayNote> = emptyList()
    private var job: Job? = null
    private var nextId = 0
    /** The person turned voice on themselves in this sitting, so a silent phone no longer keeps it quiet. */
    private var voiceAsked = false

    /** When the person was last here before this sitting: what "What did I miss?" counts from. */
    private val since: Long = prefs.getLong(KEY_SEEN, 0L).let { last ->
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_SEEN, now).apply()
        if (last == 0L) now - 7 * PlayNotes.DAY else last
    }

    /** The spoken conversation: the assistant's Gemini Live voice, speaking as the companion. */
    val live: AssistantSession by lazy {
        AssistantSession(
            app, viewModelScope, noteId = null, bridge = null, libraryLabel = "Your library",
            voicePersona = {
                "You are speaking as ${who.companionName}, the person's companion in MeetingMind" +
                    (who.userName?.let { ", talking with $it" } ?: "") +
                    ". Be warm, curious and a little dry, like a well-read friend. Ask more than you tell. " +
                    "Speak about their notes only after reading them with a tool, and never invent a memory, a quote or a detail."
            }
        )
    }

    init {
        // Reads again whenever the journal lock locks or unlocks: reflections and gratitude are journal pages.
        viewModelScope.launch { com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hidden.distinctUntilChanged().collect { refreshNotes() } }
    }

    /** Reads the notes the companion may draw on, and picks today's line for Home. */
    fun refreshNotes() {
        viewModelScope.launch {
            notes = runCatching { load() }.getOrElse { Log.w(TAG, "notes for the companion", it); emptyList() }
            _state.update { it.copy(noteCount = notes.size) }
            val now = System.currentTimeMillis()
            _spark.value = PlaySparks.pick(notes, LocalClock(now, TimeZone.getDefault().getOffset(now).toLong()).localDay)
        }
    }

    private suspend fun load(): List<PlayNote> = withContext(Dispatchers.IO) {
        val rows = MeetMindDatabase.getInstance(app).noteDao().observeRecent(150).first()
            .filterNot { com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.hides(it.workflow) } // locked means locked everywhere
        PlayNotes.eligible(rows.map { n ->
            val kind = runCatching { RecordingType.valueOf(n.workflow).displayName }.getOrDefault("Note")
            PlayNoteFacts(n.id, n.title, n.plainText, n.workflow, kind, n.isPrivate, n.eventDate ?: n.updatedAt)
        })
    }

    /**
     * The stage has opened. Sets who is speaking, says hello if nothing has been said yet, and starts
     * [startWith] when the person came in through one of Home's chips.
     */
    fun open(form: CompanionForm, companionName: String, userName: String?, startWith: PlayKind? = null) {
        this.form = form
        who = PlayWho(companionName, userName, today())
        voice.warmUp()
        viewModelScope.launch {
            if (notes.isEmpty()) {
                notes = runCatching { load() }.getOrDefault(emptyList())
                _state.update { it.copy(noteCount = notes.size) }
            }
            if (startWith != null) play(startWith)
            else if (_state.value.turns.isEmpty()) {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                say(LocalPlay.opening(who, hour, notes.size, random), reply = null, mood = PlayMood.WARM)
            }
        }
    }

    fun play(kind: PlayKind) = run(kind, kind.said, question = "")

    fun ask(text: String) {
        val question = text.trim().ifEmpty { return }
        run(PlayKind.ASK, question, question)
    }

    private fun run(kind: PlayKind, said: String, question: String) {
        if (_state.value.busy != null) return
        stopSpeaking()
        val history = _state.value.turns.takeLast(6).map { PlayLine(it.fromUser, it.text) }
        _state.update { it.copy(turns = it.turns + StageTurn(nextId++, fromUser = true, text = said), busy = kind, cheering = false) }
        job = viewModelScope.launch {
            val reply = runCatching { engine().play(kind, notes, who, history, question, since = since) }
                .getOrElse { e ->
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    Log.w(TAG, "play failed", e)
                    val now = System.currentTimeMillis()
                    LocalPlay.reply(kind, PlayNotes.choose(kind, notes, random, now, since, question), notes, who, random, { PlayWhen.label(it, now) }, question)
                }
            _state.update { it.copy(busy = null) }
            say(reply.text, reply, reply.mood)
        }
    }

    /** The person picked a quiz option: mark it, and the companion says how it went. */
    fun answerQuiz(turnId: Int, index: Int) {
        val turn = _state.value.turns.firstOrNull { it.id == turnId } ?: return
        val quiz = turn.reply?.quiz ?: return
        if (turn.picked != null) return
        val correct = index == quiz.answer
        _state.update { s -> s.copy(turns = s.turns.map { if (it.id == turnId) it.copy(picked = index) else it }, cheering = correct) }
        // The verdict only restates the quiz's own answer and reason, so it carries the quiz's sources.
        val verdict = PlayReply(PlayKind.QUIZ, LocalPlay.quizVerdict(correct, quiz, random), turn.reply.origin, turn.reply.sources, mood = if (correct) PlayMood.PROUD else PlayMood.WARM)
        say(verdict.text, verdict, verdict.mood)
        if (correct) viewModelScope.launch { kotlinx.coroutines.delay(1_800); _state.update { it.copy(cheering = false) } }
    }

    private fun say(text: String, reply: PlayReply?, mood: PlayMood) {
        val id = nextId++
        _state.update { it.copy(turns = it.turns + StageTurn(id, fromUser = false, text = text, reply = reply), mood = mood) }
        if (speaksNow()) {
            _speakingTurn.value = id
            voice.speak(text, CompanionSpeech.style(form))
        } else _speakingTurn.value = null
    }

    /** Voice is on, and the phone isn't on silent (unless the person asked for voice just now). */
    private fun speaksNow(): Boolean = _state.value.voiceOn && (voiceAsked || !voice.phoneIsSilent())

    fun setVoice(on: Boolean) {
        prefs.edit().putBoolean(KEY_VOICE, on).apply()
        voiceAsked = on
        _state.update { it.copy(voiceOn = on) }
        if (!on) stopSpeaking()
        else _state.value.turns.lastOrNull { !it.fromUser }?.let { last ->
            // Turning voice on says the last thing again, so the switch is heard to work.
            _speakingTurn.value = last.id
            voice.speak(last.text, CompanionSpeech.style(form))
        }
    }

    fun stopSpeaking() {
        voice.stop()
        _speakingTurn.value = null
    }

    /** The stage closed: stop talking and listening. The conversation stays for next time. */
    fun close() {
        job?.cancel()
        _state.update { it.copy(busy = null, cheering = false) }
        stopSpeaking()
        runCatching { live.stopVoice() }
    }

    /** Starts the spoken conversation; the companion's own voice gives way to it. */
    fun startLive() {
        stopSpeaking()
        live.startVoice()
    }

    private suspend fun engine(): CompanionPlayEngine {
        val transport = CloudAi.transport(app)
        val profile = UserPreferencesManager(app).preferencesFlow.first().processingProfile
        val now = System.currentTimeMillis()
        return CompanionPlayEngine(
            transport = transport,
            localModel = {
                LanguageModelFactory(context = app, modelStorage = LocalModelStorage(app), geminiTransport = transport)
                    .resolveLocal(ModelCapability.SUMMARIZATION, ModelTier.RECOMMENDED)?.languageModel
            },
            preferLocal = profile == ProcessingProfile.OFFLINE,
            keepOnDevice = { chosen -> chosen.any { WorkPrivacy.mustStayOnDevice(app, noteId = it.id) } },
            faithContract = { Prompts.faithContract },
            faithClean = FaithAuthorityGuard::clean,
            whenLabel = { PlayWhen.label(it, now) },
            onLocalFinished = { LlmEngineManager.release() },
            random = random
        )
    }

    override fun onCleared() {
        voice.shutdown()
        super.onCleared()
    }

    private fun today(): String = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy"))

    private companion object {
        const val TAG = "CompanionPlay"
        const val KEY_VOICE = "voice"
        const val KEY_SEEN = "seen"
    }
}
