package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.ai.assistant.AskScope
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAnswer
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAskStreamEvent
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Ask about a person, organisation or project, or all of Work (docs/PLAN_PROFESSIONAL.md D5.5).
 * Opened from a context page it starts scoped, and the scope chip can be cleared to ask across
 * everything. An answer appears only with the sources it cites; without a model the sources that
 * search found are listed instead.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScopedAskSheet(
    initial: AskScope,
    viewModel: WorkViewModel,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    onDismiss: () -> Unit,
    /** Opens the full Ask screen with this scope; the sheet is then dismissed. Null hides the link. */
    onOpenFull: ((AskScope) -> Unit)? = null
) {
    var scope by remember { mutableStateOf(initial) }
    var question by remember { mutableStateOf("") }
    var asked by remember { mutableStateOf<String?>(null) }
    var answer by remember { mutableStateOf<ScopedAnswer?>(null) }
    var streamingText by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var askJob by remember { mutableStateOf<Job?>(null) }
    val coroutine = rememberCoroutineScope()

    fun stopAsk() {
        askJob?.cancel()
        askJob = null
        streamingText = null
        working = false
    }

    fun ask(text: String = question) {
        val q = text.trim()
        if (q.isEmpty() || working) return
        asked = q
        working = true
        answer = null
        streamingText = null
        askJob = coroutine.launch {
            try {
                viewModel.scopedAsk.askStream(q, scope).collect { ev ->
                    when (ev) {
                        is ScopedAskStreamEvent.Partial -> streamingText = ev.text
                        is ScopedAskStreamEvent.Complete -> {
                            answer = ev.answer
                            streamingText = null
                        }
                    }
                }
            } finally {
                streamingText = null
                working = false
            }
        }
    }

    val hasInitialScope = initial.type != null || initial.from != null
    val isScopedNow = scope.type != null || scope.from != null

    ModalBottomSheet(
        onDismissRequest = { stopAsk(); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SurfaceBase
    ) {
        ScopedAskContent(
            initial = initial, scope = scope, question = question, answer = answer, streamingText = streamingText,
            working = working, onOpenFull = onOpenFull, asked = asked,
            onScopeChip = {
                if (isScopedNow) { scope = AskScope(); answer = null }
                else if (hasInitialScope) { scope = initial; answer = null }
            },
            onLimit = { scope = initial; answer = null },
            onQuestion = { question = it },
            onAsk = { ask() },
            onSuggest = { q -> question = q; ask(q) },
            onStop = { stopAsk() },
            onDismiss = onDismiss, onOpenMeeting = onOpenMeeting, onOpenNote = onOpenNote
        )
    }
}

/**
 * The scoped Ask sheet without its data: the scope chips, the question, the answer and its sources. Stateless, so
 * it can be shot in tests; [ScopedAskSheet] owns the scope, the question and the ask job. [asked] is the question the
 * answer belongs to; when it is not given, the question field stands for it while an answer or a wait is showing.
 */
@Composable
internal fun ScopedAskContent(
    initial: AskScope,
    scope: AskScope,
    question: String,
    answer: ScopedAnswer?,
    streamingText: String?,
    working: Boolean,
    onOpenFull: ((AskScope) -> Unit)?,
    onScopeChip: () -> Unit,
    onLimit: () -> Unit,
    onQuestion: (String) -> Unit,
    onAsk: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenNote: (String) -> Unit,
    asked: String? = null,
    onSuggest: (String) -> Unit = { onQuestion(it); onAsk() }
) {
    val hasInitialScope = initial.type != null || initial.from != null
    val isScopedNow = scope.type != null || scope.from != null
    val waiting = answer != null || working || !streamingText.isNullOrBlank()
    val shownQuestion: String? = asked ?: question.trim().takeIf { waiting && it.isNotEmpty() }

    val chips = buildList {
        add(AliveAskScopeChip("Everything", selected = !isScopedNow) { if (isScopedNow) onScopeChip() })
        if (hasInitialScope) add(AliveAskScopeChip(initial.label, selected = isScopedNow) { if (!isScopedNow) onLimit() })
    }
    val fullLinkContent: @Composable () -> Unit = {
        AliveRowAction(
            "Open full screen",
            onClick = { onStop(); onDismiss(); onOpenFull?.invoke(scope) },
            modifier = Modifier.testTag("ask_open_full")
        )
    }
    val fullLink: (@Composable () -> Unit)? = if (onOpenFull == null) null else fullLinkContent

    AliveAskContent(
        modifier = Modifier.fillMaxHeight(0.92f),
        testTag = "scoped_ask",
        scopeLabel = scope.label,
        scopeChips = chips,
        question = question,
        asked = shownQuestion,
        working = working,
        answer = answer,
        streaming = streamingText,
        confidential = false,
        starters = suggestedQuestions().map { it.text },
        onQuestion = onQuestion,
        onSend = onAsk,
        onStop = onStop,
        onSuggest = onSuggest,
        onRetry = onAsk,
        onOpenSource = { s: AskSource ->
            s.meetingId?.let { m -> onDismiss(); onOpenMeeting(m, s.startMs) }
                ?: s.noteId?.let { n -> onDismiss(); onOpenNote(n) }
        },
        headerTrailing = fullLink
    )
}
