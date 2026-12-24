package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.runtime.LaunchedEffect
import com.craftflowtechnologies.meetingmind.feature.personal.tea.PageRemarks
import com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaReads
import com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaStore
import com.craftflowtechnologies.meetingmind.feature.personal.tea.ZuriSays
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.feature.personal.garden.rememberGardenTime
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Where the journal is: the book opening, today's page, or the book closing on a kept page. */
enum class JournalStage { OPENING, WRITING, KEPT }

/** Keeps a half-written page across rotation and process death. */
private val DraftSaver = Saver<JournalPageDraft, List<String?>>(
    save = { listOf(it.text, it.mood?.name, if (it.hand) "1" else null, it.prompt, it.bloom, it.marginQuestion, it.marginAnswer) + it.answered.flatMap { a -> listOf(a.question, a.answer) } },
    restore = { l ->
        JournalPageDraft(
            text = l[0].orEmpty(), mood = l[1]?.let { m -> JournalMood.entries.firstOrNull { it.name == m } }, hand = l[2] == "1",
            prompt = l[3], bloom = l[4], marginQuestion = l[5], marginAnswer = l[6].orEmpty(),
            answered = l.drop(7).chunked(2).map { (q, a) -> JournalQa(q.orEmpty(), a.orEmpty()) }
        )
    }
)

/**
 * Personal's journal, for the nav graph. Opens the book, writes today's page and keeps it as a
 * private journal note on Done. Leaving with words on the page keeps them too; nothing is lost.
 */
@Composable
fun JournalHost(
    prompt: String?,
    onClose: () -> Unit,
    onTalk: (String?) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenPages: () -> Unit,
    /** Straight to the blank page. */
    startWriting: Boolean = false,
    vm: JournalViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val animate = rememberSystemAnimationScale() > 0f
    val time = rememberGardenTime(animate)
    val today = remember { LocalDate.now() }
    var stage by rememberSaveable { mutableStateOf(if (prompt != null || startWriting) JournalStage.WRITING else JournalStage.OPENING) }
    var draft by rememberSaveable(stateSaver = DraftSaver) { mutableStateOf(JournalPageDraft(prompt = prompt)) }
    var keptId by rememberSaveable { mutableStateOf<String?>(null) }
    var keptPage by rememberSaveable { mutableStateOf(0) }
    var keepable by rememberSaveable { mutableStateOf(listOf<String>()) }
    var held by rememberSaveable { mutableStateOf<String?>(null) }
    val helpers by vm.helpers.collectAsStateWithLifecycle()
    val starters = remember(state.entries, today) { JournalQuestions.starters(state.entries, today) }
    val zuri: (suspend (WritingAsk) -> WritingOutcome)? = if (helpers?.margin == false) null else { request -> vm.question(request, today) }
    val scope = rememberCoroutineScope()
    val page = if (stage == JournalStage.KEPT) keptPage else state.nextPage

    val context = androidx.compose.ui.platform.LocalContext.current
    // Openers for tea are written as soon as a page is kept, not on the next visit to the garden.
    val tea: com.craftflowtechnologies.meetingmind.feature.personal.tea.TeaViewModel = viewModel()
    val journalLocked by JournalLock.hidesJournal.collectAsStateWithLifecycle()
    LaunchedEffect(keptId, state.entries, journalLocked) {
        val id = keptId ?: return@LaunchedEffect
        if (state.entries.any { it.id == id }) tea.stock(
            com.craftflowtechnologies.meetingmind.feature.personal.tea.teaMaterial(state.entries, journalLocked, tea.reads, emptyList())
        )
    }
    fun keepThen(after: (String?) -> Unit) {
        val d = draft
        val n = state.nextPage
        scope.launch {
            val id = vm.keep(d, n, today)
            keptPage = n
            if (id != null) noteRemark(context, id, (listOf(d.text) + d.exchanges.map { it.answer }).joinToString("\n"), null, state.entries)
            keepable = JournalQuestions.keepable((listOf(d.text) + d.exchanges.map { it.answer }).joinToString("\n"))
            held = null
            draft = JournalPageDraft(prompt = prompt)
            after(id)
        }
    }
    val leave: () -> Unit = { if (stage == JournalStage.WRITING && !draft.isEmpty) keepThen { onClose() } else onClose() }
    BackHandler { leave() }

    AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(tween(if (animate) 450 else 0)) togetherWith fadeOut(tween(if (animate) 300 else 0)) },
        label = "journal_stage"
    ) { s ->
        when (s) {
            JournalStage.OPENING -> JournalOpeningScreen(
                date = today, page = page, animate = animate, time = time,
                onBegin = { stage = JournalStage.WRITING }, onTalk = { onTalk(prompt) }, onClose = leave, onPages = onOpenPages
            )
            JournalStage.WRITING -> JournalWriteScreen(
                date = today, page = page, draft = draft, onDraft = { draft = it }, blooms = state.blooms, animate = animate, time = time,
                onTalk = { onTalk(draft.prompt) },
                onDone = {
                    if (draft.isEmpty) onClose()
                    else keepThen { id -> keptId = id; stage = JournalStage.KEPT }
                },
                onClose = leave, onPages = onOpenPages, zuri = zuri, starters = starters
            )
            JournalStage.KEPT -> JournalKeptScreen(
                date = today, page = keptPage, animate = animate, time = time, onGarden = onClose,
                onRead = keptId?.let { id -> { onOpenNote(id) } },
                lines = if (keptId == null) emptyList() else keepable, held = held,
                remark = PageRemarks.latest?.takeIf { it.noteId == keptId }?.said,
                onTalkItOver = { PageRemarks.teaNext = true; onClose() },
                onHold = { line -> keptId?.let { vm.keepLine(it, line); held = line } }
            )
        }
    }
}

/** The pages browser, for the nav graph. */
@Composable
fun JournalPagesHost(onClose: () -> Unit, onOpenNote: (String) -> Unit, onWrite: () -> Unit, vm: JournalViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val animate = rememberSystemAnimationScale() > 0f
    val time = rememberGardenTime(animate)
    JournalPagesScreen(
        pages = state.pages, today = remember { LocalDate.now() }, animate = animate, time = time,
        onOpen = onOpenNote, onWrite = onWrite, onClose = onClose
    )
}

/** Zuri's remark about a page just kept, from what the person has agreed Zuri may read. */
internal fun noteRemark(context: android.content.Context, noteId: String, text: String, mood: JournalMood?, entries: List<JournalEntry>) {
    val tea = TeaStore(context)
    val mayRead = tea.reads == TeaReads.JOURNAL && !JournalLock.hidesJournal.value
    PageRemarks.latest = PageRemarks.Remark(
        noteId, ZuriSays.remark(text, mood?.name?.lowercase(), mayRead, tea.off, ReadingDocs.namesIn(text, entries))
    )
}
