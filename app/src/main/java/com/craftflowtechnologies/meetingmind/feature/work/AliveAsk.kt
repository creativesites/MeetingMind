package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ai.assistant.AskSource
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedAnswer
import com.craftflowtechnologies.meetingmind.ai.assistant.ScopedReason
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.ui.mm.AiCopyButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.AiRecoveryBanner
import com.craftflowtechnologies.meetingmind.core.ui.work.WhereItRan
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSourceQuote
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuri
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay

/*
 * Ask, one design for both places it opens: the full screen (AskScreen) and the sheet on a Work page (ScopedAskSheet).
 * The scope chips, a first-run state, the thread (the question, a thinking line, the answer card with its numbered
 * citations, its sources), starter questions and the input bar. An answer is shown only with the sources it cites.
 */

/** A scope chip above the thread: "Everything", a project or person, "This month". */
internal data class AliveAskScopeChip(val label: String, val selected: Boolean, val onClick: () -> Unit)

/**
 * The Ask page without its data source: each screen supplies its own answer state. [instantPanel] replaces the model
 * answer when the question is answered from the structured record (AskScreen only). [onVoice] shows a voice button only
 * where voice input exists; no caller sets it yet.
 */
@Composable
internal fun AliveAskContent(
    modifier: Modifier,
    testTag: String,
    scopeLabel: String,
    scopeChips: List<AliveAskScopeChip>,
    question: String,
    asked: String?,
    working: Boolean,
    answer: ScopedAnswer?,
    streaming: String?,
    confidential: Boolean,
    starters: List<String>,
    onQuestion: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onSuggest: (String) -> Unit,
    onRetry: () -> Unit,
    onOpenSource: (AskSource) -> Unit,
    onBack: (() -> Unit)? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    instantPanel: (@Composable () -> Unit)? = null,
    onVoice: (() -> Unit)? = null
) {
    Column(modifier.fillMaxWidth().testTag(testTag)) {
        AskHeader(onBack = onBack, trailing = headerTrailing)

        AliveChipRow(Modifier.padding(top = 8.dp), sidePadding = 20.dp) {
            scopeChips.forEach { c ->
                AliveChip(c.label, onClick = c.onClick, tone = if (c.selected) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL)
            }
        }

        if (confidential) {
            Text(
                "Confidential. Answers for this page are written on this phone only.",
                fontSize = 12.sp,
                color = MM.colors.inkMuted,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp)
        ) {
            val q = asked
            if (q == null) {
                AskFirstRun()
                AskStarters(starters, onSuggest)
            } else {
                QuestionBubble(q)
                val panel = instantPanel
                if (panel != null) {
                    panel()
                } else {
                    AskAnswer(
                        answer = answer,
                        streaming = streaming,
                        working = working,
                        scopeLabel = scopeLabel,
                        confidential = confidential,
                        onRetry = onRetry,
                        onOpenSource = onOpenSource
                    )
                }
                if (!working) AskStarters(starters.filterNot { it == q }, onSuggest, heading = "Ask next")
            }
            Spacer(Modifier.height(8.dp))
        }

        AskInputBar(
            text = question,
            placeholder = "Ask about ${scopeLabel.lowercase()}",
            working = working,
            onChange = onQuestion,
            onSend = onSend,
            onStop = onStop,
            onVoice = onVoice
        )
    }
}

@Composable
private fun AskHeader(onBack: (() -> Unit)?, trailing: (@Composable () -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 20.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MM.colors.ink)
            }
        }
        Column(Modifier.weight(1f).padding(start = if (onBack != null) 0.dp else 16.dp)) {
            Text("Ask", style = MM.type.title.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold), color = MM.colors.ink)
            Text("Only from your recordings and notes", fontSize = 13.sp, color = MM.colors.inkMuted)
        }
        trailing?.invoke()
    }
}

@Composable
private fun AskFirstRun() {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AliveZuri(84.dp, state = CompanionState.IDLE)
        Text(
            "Ask about your work",
            style = MM.type.title.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
            color = MM.colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp)
        )
        Text(
            "Every answer shows where it came from. If nothing was said about it, I'll tell you so.",
            fontSize = 14.sp,
            lineHeight = 21.sp,
            color = MM.colors.inkSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

/** Starter questions as tappable rows. Each row is at least 48 dp tall. */
@Composable
private fun AskStarters(starters: List<String>, onSuggest: (String) -> Unit, heading: String = "Try asking") {
    if (starters.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = 16.dp).testTag("ask_suggestions")) {
        AliveLabel(heading)
        Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            starters.forEach { text ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MM.colors.surfaceRaised)
                        .clickable(role = Role.Button) { onSuggest(text) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text,
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = MM.colors.ink,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestionBubble(q: String) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.End) {
        Text(
            q,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Medium,
            color = MM.colors.onAccent,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp))
                .background(MM.colors.accent)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun AskThinking(scopeLabel: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AliveZuri(32.dp, state = CompanionState.THINKING)
        Text("Reading ${scopeLabel.lowercase()}…", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MM.colors.inkMuted)
    }
}

/**
 * The model answer: the thinking line while it loads, the streamed text while it arrives, then the answer card
 * (citations inline), its sources and the reason when there is no answer. An answer with no cited source is never
 * shown: "No source, no answer" is said instead.
 */
@Composable
private fun AskAnswer(
    answer: ScopedAnswer?,
    streaming: String?,
    working: Boolean,
    scopeLabel: String,
    confidential: Boolean,
    onRetry: () -> Unit,
    onOpenSource: (AskSource) -> Unit
) {
    var flash by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(flash) {
        if (flash != null) {
            delay(1300L)
            flash = null
        }
    }

    val a = answer
    val partial = streaming
    if (a == null) {
        when {
            !partial.isNullOrBlank() -> Column(Modifier.padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
                Text("Answering…", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, color = MM.colors.accent)
                Text(partial, fontSize = 15.sp, lineHeight = 22.sp, color = MM.colors.ink, modifier = Modifier.padding(top = 4.dp))
            }
            working -> AskThinking(scopeLabel)
        }
        return
    }

    val body = a.text
    val grounded = body != null && a.cited.isNotEmpty()
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).semantics { liveRegion = LiveRegionMode.Polite }) {
        if (body != null && grounded) {
            AliveCard(contentPadding = PaddingValues(16.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "ANSWER", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp,
                        color = MM.colors.accent, modifier = Modifier.weight(1f)
                    )
                    AiCopyButton(text = body)
                    // Play's AI-content policy: an answer can be reported. Confidential work stays on the phone.
                    com.craftflowtechnologies.meetingmind.core.aireport.ReportAiAction(source = {
                        com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
                            com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.WORK_ASK, body,
                            mustStayOnDevice = confidential,
                            moreNoteIds = a.sources.mapNotNull { it.noteId },
                            moreMeetingIds = a.sources.mapNotNull { it.meetingId }
                        )
                    })
                }
                CitedText(
                    body = body,
                    cited = a.cited.map { it.key }.toSet(),
                    onCite = { n -> flash = n },
                    modifier = Modifier.padding(top = 6.dp).testTag("ask_answer")
                )
                Row(Modifier.padding(top = 8.dp)) { WhereItRan(onDevice = confidential) }
            }
        } else if (a.reason != ScopedReason.FAILED) {
            NoSourceCard(
                when (a.reason) {
                    ScopedReason.NOTHING_FOUND -> "Nothing in ${scopeLabel.lowercase()} mentions that yet. If it came up in a meeting, record or file that meeting here, then ask again."
                    ScopedReason.UNCITED -> "I couldn't find a sentence in your record that answers this, so I won't guess. The closest sources are listed below."
                    ScopedReason.NO_MODEL -> "No written answer without an AI model set up in Settings. Here is what your record holds on it."
                    ScopedReason.FAILED, null -> "Nothing in your record backs an answer to this, so I won't guess."
                }
            )
        }
        if (a.reason == ScopedReason.FAILED) {
            AiRecoveryBanner(message = "Ask didn't work this time. These are the sources it found:", onRetry = onRetry)
        }

        val shown = when {
            a.cited.isNotEmpty() -> a.cited
            a.reason == ScopedReason.NOTHING_FOUND -> emptyList()
            else -> a.sources
        }
        if (shown.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            AliveLabel(if (a.cited.isNotEmpty()) "Sources" else "Found", trailing = "${shown.size}")
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shown.forEach { s ->
                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CiteBadge(s.key)
                        AliveSourceQuote(
                            from = sourceFrom(s),
                            quote = s.text,
                            onPlay = if (s.meetingId != null || s.noteId != null) ({ onOpenSource(s) }) else null,
                            highlighted = flash == s.key,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

/** The body with each cited [n] marker replaced by a tappable numbered chip. Tapping one highlights its source. */
@Composable
private fun CitedText(body: String, cited: Set<Int>, onCite: (Int) -> Unit, modifier: Modifier = Modifier) {
    val builder = AnnotatedString.Builder()
    val inlineContent = mutableMapOf<String, InlineTextContent>()
    val chip = MM.colors.accent
    var i = 0
    Regex("\\[(\\d{1,2})]").findAll(body).forEach { m ->
        builder.append(body.substring(i, m.range.first))
        val n = m.groupValues[1].toInt()
        if (n in cited) {
            val id = "cite-$n"
            builder.appendInlineContent(id, "[$n]")
            if (!inlineContent.containsKey(id)) {
                inlineContent[id] = InlineTextContent(
                    Placeholder(width = 22.sp, height = 20.sp, placeholderVerticalAlign = PlaceholderVerticalAlign.Center)
                ) {
                    CiteChipInline(n, chip) { onCite(n) }
                }
            }
        } else {
            builder.append(m.value)
        }
        i = m.range.last + 1
    }
    builder.append(body.substring(i))
    Text(
        text = builder.toAnnotatedString(),
        inlineContent = inlineContent,
        fontSize = 14.5.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Medium,
        color = MM.colors.ink,
        modifier = modifier
    )
}

/** The numbered chip inside the text: 20 dp, accent wash, the number in accent ink. */
@Composable
private fun CiteChipInline(n: Int, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(
        Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(aliveWash(accent))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Source $n" },
        contentAlignment = Alignment.Center
    ) {
        Text("$n", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = aliveInk(accent))
    }
}

/** The same number as a source's badge, beside its quote. */
@Composable
private fun CiteBadge(n: Int) {
    val accent = MM.colors.accent
    Box(
        Modifier.padding(top = 10.dp).size(22.dp).clip(CircleShape).background(aliveWash(accent)),
        contentAlignment = Alignment.Center
    ) {
        Text("$n", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = aliveInk(accent))
    }
}

/** "No source, no answer": said plainly, with what the person can do next. */
@Composable
internal fun NoSourceCard(message: String) {
    AliveCard(
        color = MM.colors.surfaceSunk,
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(16.dp),
        modifier = Modifier.padding(top = 0.dp)
    ) {
        Text("No source, no answer", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = MM.colors.ink)
        Text(message, fontSize = 13.5.sp, lineHeight = 20.sp, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = 4.dp))
    }
}

/** "From" line of a source: "Acme kickoff · 3 Nov · 1:35". */
internal fun sourceFrom(s: AskSource): String = listOfNotNull(
    s.title.takeIf { it.isNotBlank() },
    s.date?.let { dayLabel(it) },
    s.startMs?.let { formatTime(it) }
).joinToString(" · ")

@Composable
private fun AskInputBar(
    text: String,
    placeholder: String,
    working: Boolean,
    onChange: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onVoice: (() -> Unit)?
) {
    Row(
        Modifier
            .navigationBarsPadding()
            .imePadding()
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            placeholder = { Text(placeholder) },
            singleLine = true,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("ask_field"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (!working && text.isNotBlank()) onSend() })
        )
        if (onVoice != null && !working) {
            IconButton(onClick = onVoice, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Rounded.Mic, contentDescription = "Ask by voice", tint = MM.colors.ink)
            }
        }
        if (working) {
            IconButton(onClick = onStop, modifier = Modifier.size(52.dp)) {
                Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = MM.colors.accent)
            }
        } else {
            val canAsk = text.isNotBlank()
            IconButton(onClick = onSend, enabled = canAsk, modifier = Modifier.size(52.dp)) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Ask",
                    tint = if (canAsk) MM.colors.accent else MM.colors.inkMuted
                )
            }
        }
    }
}
