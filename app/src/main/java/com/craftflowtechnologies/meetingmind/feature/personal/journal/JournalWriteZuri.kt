package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalDesk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/* The part of today's page where Zuri sits beside the person: the switch, the question and the starters. */

/** What Zuri has said so far on this page. Kept across rotation. */
internal data class Sitting(
    val reading: Boolean = false,
    val current: WritingQuestion? = null,
    val asked: List<WritingQuestion> = emptyList(),
    val skipped: List<WritingQuestion> = emptyList(),
    val readLength: Int = 0,
    val quiet: Boolean = false,
    val care: Boolean = false
)

private val SittingSaver = listSaver<Sitting, String>(
    save = { s ->
        fun pairs(l: List<WritingQuestion>) = l.joinToString("\u0001") { it.quote + "\u0002" + it.question }
        listOf(
            s.reading.toString(), s.current?.let { pairs(listOf(it)) }.orEmpty(), pairs(s.asked), pairs(s.skipped),
            s.readLength.toString(), s.quiet.toString(), s.care.toString()
        )
    },
    restore = { l ->
        fun pairs(v: String) = v.split('\u0001').mapNotNull { p -> p.split('\u0002').takeIf { it.size == 2 }?.let { WritingQuestion(it[0], it[1]) } }
        Sitting(l[0].toBoolean(), pairs(l[1]).firstOrNull(), pairs(l[2]), pairs(l[3]), l[4].toIntOrNull() ?: 0, l[5].toBoolean(), l[6].toBoolean())
    }
)

private enum class Said { NONE, TOO_SHORT, QUIET, ON_PHONE, SKIPPED, UNAVAILABLE }

@Stable
internal class WritingQuestions(
    private val state: MutableState<Sitting>,
    private val scope: CoroutineScope,
    private val draft: () -> JournalPageDraft,
    private val zuri: () -> (suspend (WritingAsk) -> WritingOutcome)?
) {
    var busy by mutableStateOf(false)
        private set
    private var line by mutableStateOf(Said.NONE)
    private var detail by mutableStateOf("")

    val reading: Boolean get() = state.value.reading
    val current: WritingQuestion? get() = state.value.current
    val care: Boolean get() = state.value.care
    val quiet: Boolean get() = state.value.quiet

    /** Where the words in question stand on the page. */
    fun mark(d: JournalPageDraft): IntRange? {
        val quote = d.marginQuestion?.let { q -> state.value.asked.firstOrNull { it.question == q }?.quote } ?: current?.quote
        return quote?.let { JournalQuestions.range(d.text, it) }
    }

    @Composable
    fun status(): String = when {
        busy -> stringResource(R.string.journal_zuri_reading)
        line == Said.TOO_SHORT -> stringResource(R.string.journal_zuri_too_short)
        line == Said.ON_PHONE -> stringResource(R.string.journal_zuri_on_phone)
        line == Said.SKIPPED -> stringResource(R.string.journal_zuri_skipped)
        line == Said.UNAVAILABLE -> detail
        line == Said.QUIET -> if (detail.isBlank()) stringResource(R.string.journal_zuri_stayed_quiet) else stringResource(R.string.journal_zuri_stayed_quiet_why, detail)
        quiet -> stringResource(R.string.journal_zuri_quiet_page)
        reading -> stringResource(R.string.journal_zuri_on)
        else -> stringResource(R.string.journal_zuri_off)
    }

    /** True when a pause now could bring a question. */
    fun waiting(d: JournalPageDraft): Boolean =
        reading && !quiet && !busy && current == null && d.marginQuestion == null && JournalQuestions.due(d.text, state.value.readLength, state.value.asked.size)

    fun setReading(on: Boolean) {
        line = Said.NONE
        state.value = state.value.copy(reading = on, quiet = false)
        if (on && current == null && draft().marginQuestion == null && JournalQuestions.due(draft().text, state.value.readLength, state.value.asked.size)) ask(manual = false)
    }

    fun askMe() {
        if (current != null || draft().marginQuestion != null) return
        state.value = state.value.copy(quiet = false)
        ask(manual = true)
    }

    fun ask(manual: Boolean) {
        val z = zuri() ?: return
        if (busy) return
        val text = draft().text
        if (text.trim().length < 20) { line = Said.TOO_SHORT; return }
        busy = true
        line = Said.NONE
        state.value = state.value.copy(readLength = text.trimEnd().length)
        val request = WritingAsk(text, state.value.asked, state.value.skipped, manual)
        scope.launch {
            val outcome = try { z(request) } finally { busy = false }
            when (outcome) {
                is WritingOutcome.Asked -> {
                    // The page may have moved on while Zuri was reading: the words must still be there.
                    if (JournalQuestions.range(draft().text, outcome.question.quote) == null) return@launch
                    state.value = state.value.copy(current = outcome.question, asked = state.value.asked + outcome.question)
                    if (outcome.onPhone) line = Said.ON_PHONE
                }
                is WritingOutcome.Quiet -> { line = Said.QUIET; detail = outcome.why }
                WritingOutcome.Care -> state.value = state.value.copy(care = true, quiet = true, current = null)
                is WritingOutcome.Unavailable -> { line = Said.UNAVAILABLE; detail = outcome.message }
            }
        }
    }

    /** Drops a question whose words have been rewritten. */
    fun follow(text: String) {
        val q = current ?: return
        if (JournalQuestions.range(text, q.quote) == null) state.value = state.value.copy(current = null)
    }

    /** The question is being answered: it leaves the margin for the page. */
    fun take(): WritingQuestion? = current?.also { state.value = state.value.copy(current = null) }

    fun skip() {
        val q = current ?: return
        state.value = state.value.copy(current = null, skipped = state.value.skipped + q)
        line = Said.SKIPPED
    }

    fun hush() {
        state.value = state.value.copy(current = null, quiet = true, reading = false)
        line = Said.NONE
    }

    fun quoteOf(question: String): String? = state.value.asked.firstOrNull { it.question == question }?.quote
}

@Composable
internal fun rememberWritingQuestions(
    draft: JournalPageDraft,
    onDraft: (JournalPageDraft) -> Unit,
    zuri: (suspend (WritingAsk) -> WritingOutcome)?
): WritingQuestions {
    val sitting = rememberSaveable(stateSaver = SittingSaver) { mutableStateOf(Sitting()) }
    val scope = rememberCoroutineScope()
    val latestDraft by rememberUpdatedState(draft)
    val latestZuri by rememberUpdatedState(zuri)
    val questions = remember { WritingQuestions(sitting, scope, { latestDraft }, { latestZuri }) }
    LaunchedEffect(draft.text) { questions.follow(draft.text) }
    // Only once the pen has rested, and never in the middle of a sentence too soon.
    val waiting = zuri != null && questions.waiting(draft)
    LaunchedEffect(draft.text, waiting) {
        if (!waiting) return@LaunchedEffect
        delay(JournalQuestions.pauseMs(draft.text))
        questions.ask(manual = false)
    }
    return questions
}

/** Zuri reads along, or Ask me: under the page, above the tools. */
@Composable
internal fun ZuriRow(questions: WritingQuestions, desk: JournalDesk, onHow: () -> Unit) {
    val label = stringResource(R.string.journal_zuri_reads)
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(top = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                    .toggleable(value = questions.reading, role = Role.Switch) { questions.setReading(it) }
                    .heightIn(min = 44.dp).testTag("journal_zuri_switch"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Switch(
                    checked = questions.reading, onCheckedChange = null,
                    colors = SwitchDefaults.colors(checkedTrackColor = JournalColors.Indigo, uncheckedTrackColor = desk.bottom, uncheckedBorderColor = desk.inkSoft, uncheckedThumbColor = desk.inkSoft)
                )
                Text(label, color = desk.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, desk.line, RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button) { questions.askMe() }.padding(horizontal = 16.dp).testTag("journal_zuri_ask"),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.journal_zuri_ask), color = desk.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
            IconButton(onClick = onHow, modifier = Modifier.size(44.dp).testTag("journal_zuri_how")) {
                Icon(Icons.Outlined.Info, contentDescription = stringResource(R.string.journal_zuri_how), tint = desk.inkSoft, modifier = Modifier.size(20.dp))
            }
        }
        Text(
            questions.status(), color = desk.inkSoft, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 16.sp,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }.testTag("journal_zuri_status")
        )
    }
}

/** The question in the margin, the place to answer it, or the offer of help. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun QuestionCard(draft: JournalPageDraft, onDraft: (JournalPageDraft) -> Unit, questions: WritingQuestions, animate: Boolean) {
    // A new question, or an offer of help, is brought into sight: it must not wait below the fold.
    val bring = remember { BringIntoViewRequester() }
    LaunchedEffect(questions.current, questions.care) {
        if (questions.current == null && !questions.care) return@LaunchedEffect
        withFrameNanos { }
        bring.bringIntoView()
    }
    if (questions.care) {
        Column(
            Modifier.bringIntoViewRequester(bring).padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(JournalColors.Indigo.copy(alpha = 0.1f)).padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }.testTag("journal_care"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(stringResource(R.string.journal_care_title), color = JournalColors.Ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            Text(stringResource(R.string.journal_care_body), color = JournalColors.Ink, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp)
        }
        return
    }
    val answering = draft.marginQuestion
    if (answering != null) {
        Column(Modifier.padding(top = 14.dp).testTag("journal_margin_answer")) {
            QuestionHead(questions.quoteOf(answering))
            Text(answering, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 22.sp, lineHeight = 26.sp)
            InkField(
                value = draft.marginAnswer, onValue = { onDraft(draft.copy(marginAnswer = it)) }, hand = draft.hand, animate = animate,
                placeholder = stringResource(R.string.journal_margin_placeholder), tag = "journal_margin_text",
                modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp)
            )
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarginButton(stringResource(R.string.journal_margin_add), "journal_margin_save", filled = true, enabled = draft.marginAnswer.isNotBlank()) {
                    onDraft(draft.copy(answered = draft.exchanges, marginQuestion = null, marginAnswer = ""))
                }
                MarginButton(stringResource(R.string.journal_margin_cancel), "journal_margin_cancel", filled = false) {
                    onDraft(draft.copy(marginQuestion = null, marginAnswer = ""))
                }
            }
        }
        return
    }
    val question = questions.current ?: return
    @OptIn(ExperimentalLayoutApi::class)
    Column(
        Modifier.bringIntoViewRequester(bring).padding(top = 16.dp).fillMaxWidth().semantics(mergeDescendants = false) { liveRegion = LiveRegionMode.Polite }.testTag("journal_margin_note"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        QuestionHead(question.quote)
        Text(question.question, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = 27.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MarginButton(stringResource(R.string.journal_margin_answer), "journal_margin_yes", filled = true) {
                questions.take()?.let { onDraft(draft.copy(marginQuestion = it.question, marginAnswer = "")) }
            }
            MarginButton(stringResource(R.string.journal_margin_not_now), "journal_margin_no", filled = false) { questions.skip() }
            MarginButton(stringResource(R.string.journal_margin_hush), "journal_margin_hush", filled = false) { questions.hush() }
        }
    }
}

@Composable
private fun QuestionHead(quote: String?) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(26.dp, 18.dp)) {
            val p = Path().apply { moveTo(size.width, size.height * 0.8f); quadraticTo(size.width * 0.4f, size.height, size.width * 0.1f, size.height * 0.25f) }
            drawPath(p, JournalColors.Indigo, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round))
            drawLine(JournalColors.Indigo, Offset(size.width * 0.1f, size.height * 0.25f), Offset(size.width * 0.32f, size.height * 0.2f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
            drawLine(JournalColors.Indigo, Offset(size.width * 0.1f, size.height * 0.25f), Offset(size.width * 0.18f, size.height * 0.48f), strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
        }
        Text(
            if (quote == null) "Zuri" else stringResource(R.string.journal_margin_label, quote),
            color = JournalColors.Indigo.copy(alpha = 0.85f), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp
        )
    }
}

@Composable
private fun MarginButton(label: String, tag: String, filled: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        Modifier.heightIn(min = 44.dp).clip(shape)
            .then(if (filled) Modifier.background(JournalColors.Indigo.copy(alpha = if (enabled) 1f else 0.4f)) else Modifier.border(1.dp, JournalColors.Indigo.copy(alpha = 0.4f), shape))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 16.dp).testTag(tag),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (filled) JournalColors.Paper else JournalColors.Indigo, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
}

/** A blank page offers the person's own unfinished lines. */
@Composable
internal fun Starters(today: LocalDate, starters: List<WritingStarter>, onPick: (WritingStarter) -> Unit) {
    if (starters.isEmpty()) return
    Column(Modifier.padding(top = 12.dp).testTag("journal_starters"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.journal_starters_label), color = JournalColors.InkSoft, fontFamily = InterFamily, fontSize = 11.sp)
        starters.forEachIndexed { i, s ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(1.dp, JournalColors.Indigo.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { onPick(s) }.padding(12.dp).testTag("journal_starter_$i")
            ) {
                Text(stringResource(R.string.journal_starter_when, s.whenLine(today)), color = JournalColors.InkSoft, fontFamily = InterFamily, fontSize = 11.sp)
                Text("“${s.line}”", color = JournalColors.Ink, fontFamily = FrauncesFamily, fontSize = 15.sp, lineHeight = 21.sp)
                Text(s.question, color = JournalColors.Indigo, fontFamily = CaveatFamily, fontSize = 21.sp)
            }
        }
    }
}

/** The rules Zuri keeps, and the instruction it is given, in full. */
@Composable
internal fun HowZuriDecides(onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose, modifier = Modifier.testTag("journal_how_close")) { Text("Done") } },
        title = { Text(stringResource(R.string.journal_zuri_how), fontFamily = FrauncesFamily) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("journal_how"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (rule in listOf(
                    R.string.journal_rule_quote, R.string.journal_rule_unfinished, R.string.journal_rule_silence,
                    R.string.journal_rule_pause, R.string.journal_rule_skip, R.string.journal_rule_old, R.string.journal_rule_read
                )) Text(stringResource(rule), fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp)
                Text(stringResource(R.string.journal_rule_instruction), fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                SelectionContainer { Text(JournalQuestions.instruction, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 17.sp) }
            }
        }
    )
}
