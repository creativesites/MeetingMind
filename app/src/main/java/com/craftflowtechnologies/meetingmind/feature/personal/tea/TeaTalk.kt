package com.craftflowtechnologies.meetingmind.feature.personal.tea

/*
 * One tea, from "Before I say anything" to the empty pot. It knows nothing of Android: what Zuri
 * knows comes from [TeaPantry], live words from [TeaKettle].
 */

/** What Zuri has to hand, read fresh each time so a lock or a new "off limits" counts at once. */
interface TeaPantry {
    var reads: TeaReads
    val voice: TeaVoice
    val off: List<String>
    /** True while the journal is locked: then nothing is read and nothing but the chat is sent. */
    val locked: Boolean
    fun pages(): List<TeaPage>
    fun garden(): List<String>
    fun pack(): List<TeaItem>
    fun told(id: String): Boolean
    fun tell(id: String)
    /** The last page was heavy and recent: not a day for jokes. */
    fun heavyLately(): Boolean
}

/** Live words. */
fun interface TeaKettle {
    /**
     * Streams a reply, calling [onText] with everything so far. Returns null when done, or what to
     * tell the person when it can't.
     */
    suspend fun pour(system: String, prompt: String, teaId: String, onText: (String) -> Unit): String?
}

data class TeaLine(val text: String, val mine: Boolean = false)

sealed interface TeaChoice {
    val label: String
    data class Consent(override val label: String, val reads: TeaReads) : TeaChoice
    data class Answer(override val label: String, val reply: TeaReply?) : TeaChoice
    data class Live(override val label: String) : TeaChoice
    data class More(override val label: String = "Tell me more tea") : TeaChoice
    data class Sit(override val label: String = "Just sit") : TeaChoice
    data class Pour(override val label: String = "Pour another pot") : TeaChoice
    data class Close(override val label: String = "Thanks for sitting") : TeaChoice
}

data class TeaView(
    val lines: List<TeaLine> = emptyList(),
    val choices: List<TeaChoice> = emptyList(),
    val busy: Boolean = false,
    /** Possible danger: no chips, no jokes, a way to real people. */
    val care: Boolean = false,
    val heavy: Boolean = false,
    /** Why Zuri is only repeating the person's words back, when so. */
    val note: String? = null,
    val feel: TeaFeel = TeaFeel.WONDER,
    /** Counts every change of face, so the same feeling twice still shows. */
    val beat: Int = 0,
    val closed: Boolean = false
)

class TeaTalk(
    private val pantry: TeaPantry,
    private val kettle: TeaKettle?,
    private val newPotId: () -> String = { java.util.UUID.randomUUID().toString() },
    private val show: (TeaView) -> Unit
) {
    var view = TeaView()
        private set
    private var potId = newPotId()
    private var poured = 0
    private var turn = 0
    private var item: TeaItem? = null

    private fun change(to: TeaView.() -> TeaView) {
        view = view.to()
        show(view)
    }

    private fun feel(f: TeaFeel) = change { copy(feel = f, beat = beat + 1) }

    private fun corpus(extra: List<String> = emptyList()): String {
        val open = if (pantry.locked) emptyList() else pantry.pages()
        val garden = if (pantry.locked) emptyList() else pantry.garden()
        return Tea.corpus(open, garden, view.lines.filter { it.mine }.map { it.text } + extra)
    }

    /** Only lines that pass the quote check are ever said. */
    private fun say(lines: List<String>) {
        val corpus = corpus()
        val kept = lines.filter { Tea.honest(it, corpus) && !Tea.offLimits(it, pantry.off) }
        if (kept.isNotEmpty()) change { copy(lines = this.lines + kept.map { TeaLine(it) }) }
    }

    fun open() {
        change { TeaView(beat = beat) }
        if (pantry.reads == TeaReads.UNASKED) {
            feel(TeaFeel.HUSH)
            say(listOf("Before I say anything.", "Can I read your journal? I’m extremely good with secrets.", "Yes means open pages go to the cloud so I can talk about them. Never sealed ones."))
            change { copy(choices = listOf(TeaChoice.Consent("Read it. Tell me everything", TeaReads.JOURNAL), TeaChoice.Consent("Not my journal", TeaReads.SAID_ONLY))) }
        } else serve()
    }

    private fun fresh(): List<TeaItem> = if (pantry.locked) emptyList() else {
        val corpus = corpus()
        // A written line is only as good as the pages it quotes, so it is checked again each time.
        pantry.pack().filter { i ->
            !pantry.told(i.id) && !Tea.offLimits((i.lines + i.title + i.who.orEmpty()).joinToString(" "), pantry.off) && i.lines.all { Tea.honest(it, corpus) }
        }
    }

    private fun serve() {
        if (pantry.locked) {
            feel(TeaFeel.HUSH)
            say(listOf("Gate’s locked, so I know nothing.", "You can still tell me things."))
            change { copy(choices = emptyList()) }
            return
        }
        if (view.heavy || pantry.heavyLately()) {
            feel(TeaFeel.SOFT)
            change { copy(heavy = true) }
            say(listOf("No tea today. Just us.", "Want to say it, or just sit?"))
            change { copy(choices = listOf(TeaChoice.Sit())) }
            return
        }
        val next = fresh().firstOrNull()
        item = next
        if (next == null) {
            feel(TeaFeel.WONDER)
            say(listOf("You go first today.", "What happened? Start in the middle."))
            change { copy(choices = listOf(TeaChoice.Live("Nothing much"), TeaChoice.Live("Okay, so…"))) }
            return
        }
        pantry.tell(next.id)
        feel(next.feel)
        say(next.lines)
        change { copy(choices = next.replies.map { TeaChoice.Answer(it.label, it) } + TeaChoice.More("Something else")) }
    }

    suspend fun pick(choice: TeaChoice) {
        when (choice) {
            is TeaChoice.Consent -> {
                pantry.reads = choice.reads
                change { copy(lines = lines + TeaLine(choice.label, mine = true), choices = emptyList()) }
                feel(if (choice.reads == TeaReads.JOURNAL) TeaFeel.GIGGLE else TeaFeel.PROUD)
                say(listOf(if (choice.reads == TeaReads.JOURNAL) "Yes! Okay. Putting the kettle on." else "Deal. I only know what you tell me and what grows out here."))
                serve()
            }
            is TeaChoice.Answer -> {
                change { copy(lines = lines + TeaLine(choice.label, mine = true), choices = emptyList()) }
                val reply = choice.reply ?: return
                feel(reply.feel)
                say(reply.lines)
                change { copy(choices = listOf(TeaChoice.More())) }
            }
            is TeaChoice.Live -> send(choice.label)
            is TeaChoice.More -> {
                val more = fresh()
                if (more.isEmpty()) {
                    feel(TeaFeel.HUSH)
                    say(listOf("That’s the whole pot for today.", "Your turn. What don’t I know yet?"))
                    change { copy(choices = emptyList()) }
                } else serve()
            }
            is TeaChoice.Sit -> {
                change { copy(lines = lines + TeaLine(choice.label, mine = true), choices = emptyList()) }
                feel(TeaFeel.SOFT)
                say(listOf("Okay."))
                change { copy(choices = listOf(TeaChoice.Close())) }
            }
            is TeaChoice.Pour -> {
                potId = newPotId()
                poured = 0
                change { copy(choices = emptyList()) }
                say(listOf("Fresh pot. Go."))
            }
            is TeaChoice.Close -> change { copy(closed = true) }
        }
    }

    /** What was typed or said. A look and a small noise come at once; the words follow. */
    suspend fun send(said: String) {
        val text = said.trim()
        if (text.isEmpty() || view.busy) return
        change { copy(lines = lines + TeaLine(text, mine = true), choices = emptyList(), note = null) }
        val first = Tea.feelFor(text)
        if (first == TeaFeel.SOFT) change { copy(heavy = true) }
        feel(first)
        if (Tea.danger(text)) {
            change { copy(care = true) }
            say(listOf("I’m really glad you told me.", "Please reach someone you trust, or your local emergency number, right now. I’ll stay here."))
            return
        }
        if (poured >= Tea.REPLIES_PER_POT) {
            say(listOf("That pot’s empty."))
            change { copy(choices = listOf(TeaChoice.Pour(), TeaChoice.Close())) }
            return
        }
        say(listOf(Tea.noise(first, turn++)))
        val live = kettle
        if (live == null) {
            echo(text, "Zuri can’t reach the cloud here, so it is only listening.")
            return
        }
        change { copy(busy = true) }
        val locked = pantry.locked
        val pages = if (locked || pantry.reads != TeaReads.JOURNAL) emptyList() else pantry.pages()
        val notes = Tea.notes(pages, if (locked) emptyList() else pantry.garden(), pantry.off, locked)
        val chat = view.lines.map { it.mine to it.text }
        var said0 = 0
        var faced = false
        var last = ""
        fun take(sofar: String, end: Boolean) {
            val reply = Tea.read(sofar, end)
            val face = reply.feel
            if (!faced && face != null) {
                faced = true
                if (!view.heavy || face == TeaFeel.SOFT) feel(face)
            }
            if (reply.sentences.size > said0) {
                say(reply.sentences.drop(said0))
                said0 = reply.sentences.size
            }
            if (end && reply.chips.isNotEmpty() && !view.heavy) change { copy(choices = reply.chips.map { TeaChoice.Live(it) }) }
        }
        val problem = live.pour(Tea.system(pantry.voice, view.heavy), Tea.prompt(notes, chat), potId) { sofar -> last = sofar; take(sofar, false) }
        change { copy(busy = false) }
        if (problem == null) {
            poured++
            take(last, true)
        } else if (said0 == 0) echo(text, problem) else change { copy(note = problem) }
    }

    /** Without the cloud: turn their own words back to them, and say so on screen. */
    private fun echo(text: String, why: String) {
        val words = text.split(Regex("(?<=[.!?])\\s+")).last().split(Regex("\\s+")).takeLast(6).joinToString(" ").trimEnd('.', '!', '?', ',')
        change { copy(note = why) }
        say(listOf(if (view.heavy) "I’m here. Say the rest when you want to." else "“$words”. Go on, I need the whole scene."))
    }

    /** Only their side of it becomes a page. Zuri's jokes are not their diary. */
    fun mine(): String = view.lines.filter { it.mine && it.text.split(Regex("\\s+")).size > 4 }.joinToString("\n\n") { it.text }
}
