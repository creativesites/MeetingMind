package com.craftflowtechnologies.meetingmind.feature.personal.tea

import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalAsk
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiHttpTransport
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.ThinkingLevel
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHelpersStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** What the garden can tell tea about: the pages (already filtered) and the things growing there. */
data class TeaMaterial(
    val pages: List<TeaPage> = emptyList(),
    val garden: List<String> = emptyList(),
    val locked: Boolean = false,
    val heavyLately: Boolean = false,
    /** The open pages of the last seven days, for the weekly paper. */
    val week: List<TeaPage> = emptyList()
)

/** This week's paper or letter: being written, ready, or why not. */
data class PaperState(val busy: Boolean = false, val paper: Paper? = null, val problem: String? = null)

/** Short live replies: the quickest cloud model, streamed. */
private const val TEA_MODEL = "gemini-3.5-flash-lite"
private const val REPLY_TOKENS = 300
private const val PACK_TOKENS = 1_600

class TeaViewModel(app: Application) : AndroidViewModel(app), TeaPantry {
    private val store = TeaStore(app)
    // Gemini only, never the second provider: journal words go to one place, and a tea stays one action.
    private val transport by lazy { GeminiHttpTransport(GeminiCredentialStore(app.applicationContext)) }
    private var material = TeaMaterial()

    private val _view = MutableStateFlow<TeaView?>(null)
    /** Null while there is no tea. */
    val view: StateFlow<TeaView?> = _view.asStateFlow()
    private var talk: TeaTalk? = null
    private var work: Job? = null
    private var writing: Job? = null

    private val _settings = MutableStateFlow(current())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    data class Settings(
        val reads: TeaReads, val voice: TeaVoice, val off: List<String>, val pack: List<TeaItem>,
        val rain: Boolean = true, val weekly: Boolean = false, val paperWaiting: Boolean = false
    )

    private val _paper = MutableStateFlow(PaperState())
    val paper: StateFlow<PaperState> = _paper.asStateFlow()

    /** Pages the paper may use: none before a yes or while locked, none that touch something off limits. */
    private fun week(): List<TeaPage> =
        if (material.locked || store.reads != TeaReads.JOURNAL) emptyList()
        else material.week.filterNot { Tea.offLimits(it.title + " " + it.text, store.off) }

    val canPrint: Boolean get() = week().size >= TeaPapers.MIN_PAGES
    val heavyWeek: Boolean get() = TeaPapers.heavyWeek(week())

    /** Writes this week's paper or letter, when asked. One AI action; a heavy week is always a letter. */
    fun print(wanted: PaperKind) {
        val week = week()
        if (week.size < TeaPapers.MIN_PAGES || _paper.value.busy) return
        val heavy = TeaPapers.heavyWeek(week)
        val kind = if (heavy) PaperKind.LETTER else wanted
        if (_paper.value.paper?.kind == kind) return
        _paper.value = PaperState(busy = true)
        viewModelScope.launch {
            if (!cloudAllowed()) {
                _paper.value = PaperState(problem = "This needs Internet mode, and Journal helpers allowed to use the cloud.")
                return@launch
            }
            val request = GeminiRequest(
                modelId = DefaultAiModelRouter.GEMINI_FAST_MODEL, systemInstruction = "You write JSON only.",
                prompt = TeaPapers.prompt(week, kind, store.voice, store.off, heavy), temperature = .9f,
                maxOutputTokens = PACK_TOKENS, jsonOutput = true, thinkingLevel = ThinkingLevel.LOW
            )
            var reply = ""
            var problem: String? = null
            transport.stream(request).collect {
                if (it is AiStreamEvent.Completed) reply = it.text
                if (it is AiStreamEvent.Failed) problem = it.error.describeFailure()
            }
            // The journal may have been locked or a yes taken back while it was being written.
            val printed = if (week().isEmpty()) null else TeaPapers.parse(reply, kind, week, store.off)
            if (printed != null) {
                store.paperWeek = thisWeek()
                store.paperKind = printed.kind.name
                store.paper = TeaPapers.toJson(printed)
                store.paperRead = false
                refresh()
            }
            _paper.value = if (printed != null) PaperState(paper = printed) else PaperState(problem = problem ?: "It didn’t come out right. Try again.")
        }
    }

    private fun current() = Settings(
        store.reads, store.voice, store.off, store.pack, store.rain, store.weekly,
        store.paper.isNotEmpty() && store.paperWeek == thisWeek() && !store.paperRead && !material.locked
    )

    private fun thisWeek() = JournalAsk.weekKey(LocalDate.now())

    /** This week's paper as printed earlier, checked against the pages as they are now. */
    private fun restored(): Paper? {
        if (store.paperWeek != thisWeek() || store.paper.isEmpty()) return null
        val kind = PaperKind.entries.firstOrNull { it.name == store.paperKind } ?: return null
        val week = week()
        if (week.isEmpty() || (kind == PaperKind.PAPER && TeaPapers.heavyWeek(week))) return null
        return TeaPapers.parse(store.paper, kind, week, store.off)
    }

    private fun refresh() {
        _settings.value = current()
    }

    /* ---------- the pantry ---------- */

    override var reads: TeaReads
        get() = store.reads
        set(value) { store.reads = value; refresh() }
    override val voice: TeaVoice get() = store.voice
    override val off: List<String> get() = store.off
    override val locked: Boolean get() = material.locked
    override fun pages(): List<TeaPage> =
        if (material.locked || store.reads != TeaReads.JOURNAL) emptyList()
        else material.pages.filterNot { Tea.offLimits(it.title + " " + it.text, store.off) }
    override fun garden(): List<String> = if (material.locked) emptyList() else material.garden
    override fun pack(): List<TeaItem> = store.pack
    override fun told(id: String) = store.told(id, LocalDate.now().toString())
    override fun tell(id: String) { store.tell(id, LocalDate.now().toString()) }
    override fun heavyLately() = !material.locked && store.reads == TeaReads.JOURNAL && material.heavyLately

    /* ---------- the tea ---------- */

    fun stock(to: TeaMaterial) {
        // Nothing printed from pages stays up once they may not be read.
        val changed = to.locked || to.week != material.week
        material = to
        if (changed && !_paper.value.busy) _paper.value = PaperState(paper = restored())
        refresh()
        writeAhead()
        // Once a week, if asked for. Only while the person is here and the journal is open to Zuri:
        // nothing reads it in the background.
        val today = LocalDate.now().toString()
        if (store.weekly && canPrint && store.paperWeek != thisWeek() && store.paperTried != today && !_paper.value.busy) {
            store.paperTried = today
            print(PaperKind.PAPER)
        }
    }

    fun open() {
        work?.cancel()
        work = viewModelScope.launch {
            val kettle = if (cloudAllowed()) kettle() else null
            talk = TeaTalk(this@TeaViewModel, kettle, show = { _view.value = it }).also { it.open() }
        }
    }

    fun shut() {
        work?.cancel()
        talk = null
        _view.value = null
    }

    fun pick(choice: TeaChoice) {
        val talk = talk ?: return
        work = viewModelScope.launch {
            talk.pick(choice)
            if (choice is TeaChoice.Consent) writeAhead()
        }
    }

    fun send(text: String) {
        val talk = talk ?: return
        if (talk.view.busy) return
        work = viewModelScope.launch { talk.send(text) }
    }

    fun mine(): String = talk?.mine().orEmpty()

    fun chooseReads(value: TeaReads) {
        reads = value
        if (value != TeaReads.JOURNAL) { store.pack = emptyList(); store.forgetPaper(); _paper.value = PaperState() }
        refresh()
        writeAhead()
    }

    fun setVoice(value: TeaVoice) { store.voice = value; refresh() }
    fun keepOff(word: String) {
        val w = word.trim().take(40)
        if (w.isNotEmpty()) store.off = (store.off + w).distinct()
        refresh()
    }
    fun setRain(on: Boolean) { store.rain = on; refresh() }
    fun setWeekly(on: Boolean) { store.weekly = on; refresh(); if (on) stock(material) }
    fun paperSeen() { if (!store.paperRead && _paper.value.paper != null) { store.paperRead = true; refresh() } }
    fun allow(word: String) { store.off = store.off - word; refresh() }

    /* ---------- the cloud ---------- */

    private suspend fun cloudAllowed(): Boolean {
        val app = getApplication<Application>()
        if (JournalHelpersStore.read(app).phoneOnly) return false
        val profile = UserPreferencesManager(app).preferencesFlow.first().processingProfile
        return profile == ProcessingProfile.INTERNET && transport.refreshConfigured()
    }

    private fun kettle() = TeaKettle { system, prompt, teaId, onText ->
        val request = GeminiRequest(
            modelId = TEA_MODEL, systemInstruction = system, prompt = prompt, temperature = .9f,
            maxOutputTokens = REPLY_TOKENS, thinkingLevel = ThinkingLevel.MINIMAL, teaId = teaId, timeoutMs = 30_000L
        )
        var problem: String? = "Zuri lost the thread. Say it again?"
        val heard = StringBuilder()
        transport.stream(request).collect { event ->
            when (event) {
                is AiStreamEvent.TextDelta -> { heard.append(event.text); onText(heard.toString()) }
                is AiStreamEvent.Completed -> { problem = null; onText(event.text.ifEmpty { heard.toString() }) }
                is AiStreamEvent.Failed -> problem = event.error.describeFailure() ?: problem
                else -> Unit
            }
        }
        problem
    }

    /**
     * Writes the lines for later, after a yes: at most once a day, and only when there is a page they
     * were not written from. One AI action.
     */
    private fun writeAhead() {
        if (writing?.isActive == true) return
        val today = LocalDate.now().toString()
        val pages = pages()
        val newest = pages.firstOrNull()?.let { it.date + it.title + it.text.length } ?: return
        if (store.packDay == today || store.packPage == newest) return
        writing = viewModelScope.launch {
            if (!cloudAllowed()) return@launch
            store.packDay = today
            val request = GeminiRequest(
                modelId = DefaultAiModelRouter.GEMINI_FAST_MODEL, systemInstruction = "You write JSON only.",
                prompt = Tea.packPrompt(pages, store.voice, store.off), temperature = .9f,
                maxOutputTokens = PACK_TOKENS, jsonOutput = true, thinkingLevel = ThinkingLevel.LOW
            )
            var reply = ""
            transport.stream(request).collect { if (it is AiStreamEvent.Completed) reply = it.text }
            val items = Tea.parsePack(reply, Tea.corpus(pages, emptyList(), emptyList()), store.off)
            if (items.isNotEmpty() && store.reads == TeaReads.JOURNAL) {
                store.pack = items
                store.packPage = newest
                refresh()
            }
        }
    }
}
