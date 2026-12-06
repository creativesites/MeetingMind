package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.craftflowtechnologies.meetingmind.ai.assistant.AskScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAnswer
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAskStreamEvent
import com.craftflowtechnologies.meetingmind.core.ui.work.WhereItRan
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** A suggested question. [instant] is the structured query it runs; null means a model answers it. */
internal data class SuggestedQuestion(val text: String, val instant: InstantQuery?)

/** The suggestions in the order they are shown. The first four are instant: no model, works offline. */
internal fun suggestedQuestions(): List<SuggestedQuestion> = listOf(
    SuggestedQuestion("What am I waiting for?", InstantQuery.WAITING_FOR),
    SuggestedQuestion("What have I promised?", InstantQuery.PROMISED),
    SuggestedQuestion("What did we decide this month?", InstantQuery.DECISIONS_THIS_MONTH),
    SuggestedQuestion("What changed since last week?", InstantQuery.CHANGED_THIS_WEEK),
    SuggestedQuestion("What did we decide most recently?", null),
    SuggestedQuestion("What should I raise next time?", null)
)

/** The structured query behind a question that is one of the suggestions. Anything else is null and goes to the model. */
internal fun instantQueryFor(question: String): InstantQuery? {
    val wanted = normaliseQuestion(question)
    if (wanted.isEmpty()) return null
    return suggestedQuestions().firstOrNull { normaliseQuestion(it.text) == wanted }?.instant
}

private fun normaliseQuestion(text: String): String = text.trim().trimEnd('?', '.', '!', ' ').lowercase()

/** The scope with its time range: "This month" limits it from the first of the month, otherwise it is open. */
internal fun scopeFor(base: AskScope, thisMonth: Boolean, now: Long): AskScope =
    base.copy(from = if (thisMonth) monthStart(now) else null, to = null)

/**
 * Ask as a full screen, opened scoped to the page it came from. The scope chips widen or narrow
 * it. Suggested questions run offline where they map to a structured query; anything else is
 * answered from cited sources only, and with no source there is no answer.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskScreen(
    initial: AskScope,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    confidential: Boolean = false
) {
    val pageVm: ContextPageViewModel = composeViewModel()
    val now = remember { System.currentTimeMillis() }
    var entityOn by rememberSaveable { mutableStateOf(initial.type != null) }
    var thisMonth by rememberSaveable { mutableStateOf(false) }
    val scope = scopeFor(if (entityOn && initial.type != null) initial else AskScope(label = "All of Work"), thisMonth, now)
    val label = scope.label

    var question by rememberSaveable { mutableStateOf("") }
    var asked by remember { mutableStateOf<String?>(null) }
    var instant by remember { mutableStateOf<List<InstantLine>>(emptyList()) }
    var instantRan by remember { mutableStateOf(false) }
    var answer by remember { mutableStateOf<ScopedAnswer?>(null) }
    var streaming by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var askJob by remember { mutableStateOf<Job?>(null) }
    var source by remember { mutableStateOf<SourceRef?>(null) }
    val coroutine = rememberCoroutineScope()

    fun stop() {
        askJob?.cancel()
        askJob = null
        streaming = null
        working = false
    }

    fun submit(text: String) {
        val q = text.trim()
        if (q.isEmpty() || working) return
        asked = q
        answer = null
        instant = emptyList()
        instantRan = false
        streaming = null
        val query = instantQueryFor(q)
        if (query != null) {
            working = true
            askJob = coroutine.launch {
                try {
                    instant = pageVm.instant(query, scope)
                    instantRan = true
                } finally {
                    working = false
                }
            }
            return
        }
        working = true
        askJob = coroutine.launch {
            try {
                viewModel.scopedAsk.askStream(q, scope).collect { ev ->
                    when (ev) {
                        is ScopedAskStreamEvent.Partial -> streaming = ev.text
                        is ScopedAskStreamEvent.Complete -> {
                            answer = ev.answer
                            streaming = null
                        }
                    }
                }
            } finally {
                streaming = null
                working = false
            }
        }
    }

    fun openSource(s: AskSource) {
        when {
            s.meetingId != null -> source = SourceRef(meetingId = s.meetingId, startMs = s.startMs, title = s.title, quote = s.text.takeIf { it.isNotBlank() })
            s.noteId != null -> onOpenNote(s.noteId)
        }
    }

    AskContent(
        label = label, hasEntity = initial.type != null, initialLabel = initial.label,
        entityOn = entityOn, thisMonth = thisMonth, question = question, asked = asked,
        instant = instant, instantRan = instantRan, answer = answer, streaming = streaming, working = working,
        confidential = confidential, onNavigateBack = onNavigateBack,
        onEntity = { entityOn = it }, onThisMonth = { thisMonth = !thisMonth }, onQuestion = { question = it },
        onSend = { submit(question); question = "" }, onStop = ::stop, onSuggest = { submit(it) },
        onRetry = { asked?.let { submit(it) } }, onOpenInstant = { source = it }, onOpenSource = ::openSource
    )

    source?.let { s ->
        SourceSheet(
            source = s,
            onOpenInTranscript = { meetingId, at -> source = null; onOpenMeeting(meetingId, at) },
            onDismiss = { source = null }
        )
    }
}

/**
 * The Ask page without its data: the scope chips, the question, the answer and its sources. Stateless, so
 * it can be shot in tests; [AskScreen] owns the scope, the ask job and the source sheet.
 */
@Composable
internal fun AskContent(
    label: String,
    hasEntity: Boolean,
    initialLabel: String,
    entityOn: Boolean,
    thisMonth: Boolean,
    question: String,
    asked: String?,
    instant: List<InstantLine>,
    instantRan: Boolean,
    answer: ScopedAnswer?,
    streaming: String?,
    working: Boolean,
    confidential: Boolean,
    onNavigateBack: () -> Unit,
    onEntity: (Boolean) -> Unit,
    onThisMonth: () -> Unit,
    onQuestion: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onSuggest: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenInstant: (SourceRef) -> Unit,
    onOpenSource: (AskSource) -> Unit
) {
    val chips = buildList {
        add(AliveAskScopeChip("Everything", selected = !entityOn) { onEntity(false) })
        if (hasEntity) add(AliveAskScopeChip(initialLabel, selected = entityOn) { onEntity(true) })
        add(AliveAskScopeChip("This month", selected = thisMonth) { onThisMonth() })
    }
    val isInstant = asked != null && instantQueryFor(asked) != null
    val instantSlot: (@Composable () -> Unit)? = if (isInstant) {
        @Composable {
            InstantPanel(
                ran = instantRan,
                lines = instant,
                label = label,
                onOpen = { line -> line.itemId?.let { onOpenInstant(SourceRef(itemId = it, meetingId = line.meetingId)) } }
            )
        }
    } else {
        null
    }

    AliveAskContent(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        testTag = "ask_screen",
        scopeLabel = label,
        scopeChips = chips,
        question = question,
        asked = asked,
        working = working,
        answer = answer,
        streaming = streaming,
        confidential = confidential,
        starters = suggestedQuestions().map { it.text },
        onQuestion = onQuestion,
        onSend = onSend,
        onStop = onStop,
        onSuggest = onSuggest,
        onRetry = onRetry,
        onOpenSource = onOpenSource,
        onBack = onNavigateBack,
        instantPanel = instantSlot
    )
}

/** Structured-query answer: the matching lines, each opening its source. No model is involved. */
@Composable
private fun InstantPanel(ran: Boolean, lines: List<InstantLine>, label: String, onOpen: (InstantLine) -> Unit) {
    if (!ran) {
        Text("Looking in your record…", fontSize = 13.sp, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp))
        return
    }
    if (lines.isEmpty()) {
        NoSourceCard("Nothing in ${label.lowercase()} matches that right now. When it comes up in a meeting, it will be listed here.")
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        AliveLabel("From your record", trailing = "${lines.size}")
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            lines.forEach { line ->
                AliveCard(
                    contentPadding = PaddingValues(14.dp),
                    onClick = if (line.itemId != null) ({ onOpen(line) }) else null
                ) {
                    Text(
                        line.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MM.colors.ink,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    line.detail?.let { Text(it, fontSize = 12.5.sp, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 3.dp)) }
                }
            }
        }
        Row(Modifier.padding(top = 10.dp)) { WhereItRan(onDevice = true) }
    }
}
