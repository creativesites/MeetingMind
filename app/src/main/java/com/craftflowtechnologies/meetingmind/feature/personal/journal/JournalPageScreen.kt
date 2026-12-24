package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.feature.world.ui.PageWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.ParagraphWorld
import com.craftflowtechnologies.meetingmind.feature.world.ui.rememberParagraphScenes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackController
import com.craftflowtechnologies.meetingmind.core.audio.PlaybackPhase
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.io.File

/** What the audio row shows: whether this page's recording is the one playing, and where it is. */
data class PageAudioUi(val available: Boolean, val playing: Boolean, val positionMs: Long, val durationMs: Long)

/** One page of the journal, for the nav graph: the page, its recording and what Zuri found in it. */
@Composable
fun JournalPageHost(noteId: String, journal: JournalViewModel, onBack: () -> Unit, onOpenNote: (String) -> Unit, onSeal: (String) -> Unit = {}) {
    val context = LocalContext.current
    val state by journal.state.collectAsStateWithLifecycle()
    val entry = state.entries.firstOrNull { it.id == noteId }
    val db = remember { MeetMindDatabase.getInstance(context) }
    val transcript by remember(entry?.audio?.meetingId) {
        entry?.audio?.meetingId?.let { id -> db.transcriptDao().getSegmentsForMeeting(id).map { segs -> segs.sortedBy { it.startMs }.map { it.cleanedText ?: it.text } } } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val playback by PlaybackController.state.collectAsState()
    val file = entry?.audio?.path?.let(::File)?.takeIf { it.exists() }
    val mine = playback.recordingId == entry?.audio?.meetingId && entry?.audio != null
    val audio = PageAudioUi(
        available = file != null,
        playing = mine && playback.phase == PlaybackPhase.PLAYING,
        positionMs = if (mine) playback.positionMs else 0L,
        durationMs = if (mine && playback.durationMs > 0) playback.durationMs else entry?.audio?.durationMs ?: 0L
    )
    var sent by rememberSaveable(noteId) { mutableStateOf(listOf<String>()) }
    val media = rememberPageMediaActions(noteId, journal)
    if (entry == null) {
        Box(Modifier.fillMaxSize().background(JournalColors.ui(MM.colors.isDark).desk))
        return
    }
    val today = remember { java.time.LocalDate.now() }
    if (entry.isSealed(today)) {
        JournalSealedPage(entry, today, MM.colors.isDark, onBack)
        return
    }
    media.Overlays(entry, state.bloomed)
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    JournalPageScreen(
        entry = entry, transcript = transcript, audio = audio, sentTodos = sent, dark = MM.colors.isDark,
        voice = media.voiceState, onPlayVoice = media::playVoice, onOpenMedia = media::open, onAdd = media::openSheet,
        onSeal = { onSeal(entry.id) },
        waitingBloom = JournalBlooms.waiting(entry, state.bloomed, state.entries),
        onPressBloom = { journal.setBloom(entry.id, it) },
        onKeepLine = { journal.keepLine(entry.id, it) },
        onBack = onBack,
        onPlay = {
            val f = file ?: return@JournalPageScreen
            val id = entry.audio?.meetingId ?: return@JournalPageScreen
            PlaybackController.ensureConnected(context)
            if (mine && playback.phase != PlaybackPhase.COMPLETED && playback.phase != PlaybackPhase.IDLE) PlaybackController.togglePlayPause()
            else PlaybackController.play(context, id, com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalVisibility.mediaTitle(entry.title, "JOURNAL"), f)
        },
        onMood = { journal.setMood(entry.id, it) },
        onSendTodo = { t -> journal.sendToTasks(entry.id, t); sent = sent + t },
        onAnswer = { q, a -> journal.answerWonder(entry.id, q, a) },
        onEditInNotes = { onOpenNote(entry.id) }
    )
        // A spoken page has no "kept" screen, so Zuri's word about it waits here.
        val remarks = com.craftflowtechnologies.meetingmind.feature.personal.tea.PageRemarks
        remarks.latest?.takeIf { it.noteId == noteId }?.let { r ->
            com.craftflowtechnologies.meetingmind.feature.personal.tea.PageRemarkCard(
                r.said,
                onTalk = { remarks.latest = null; remarks.teaNext = true; onBack() },
                onDismiss = { remarks.latest = null },
                modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter).navigationBarsPadding().padding(12.dp)
            )
        }
    }
}

/** The page as drawn. Stateless apart from the tab and the answer being typed, so it is screenshot-tested. */
@Composable
fun JournalPageScreen(
    entry: JournalEntry,
    transcript: List<String>,
    audio: PageAudioUi,
    sentTodos: List<String>,
    dark: Boolean,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onMood: (JournalMood?) -> Unit,
    onSendTodo: (String) -> Unit,
    onAnswer: (String, String) -> Unit,
    onEditInNotes: () -> Unit,
    modifier: Modifier = Modifier,
    voice: ClipState = ClipState(),
    onPlayVoice: (PageMedia) -> Unit = {},
    onOpenMedia: (PageMedia) -> Unit = {},
    onAdd: (() -> Unit)? = null,
    onSeal: (() -> Unit)? = null,
    /** A practice that bloomed on this page's day, its flower not pressed in yet. */
    waitingBloom: JournalBloom? = null,
    onPressBloom: (String) -> Unit = {},
    /** Holds on to one line of the page, or lets it go (null). */
    onKeepLine: ((String?) -> Unit)? = null
) {
    val c = JournalColors.ui(dark)
    var exact by rememberSaveable(entry.id) { mutableStateOf(false) }
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_page")) {
        JournalTopBar(entry.date.format(DayLong), c, onBack) {
            onSeal?.let { JournalIconAction(Icons.Outlined.Mail, "Seal it for later", c, "journal_page_seal", it) }
            JournalIconAction(Icons.Outlined.EditNote, "Edit in notes", c, "journal_page_edit", onEditInNotes)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // What the page speaks of, standing up off it. The page below holds all of it, as ever.
            PageWorld(entry)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.paper).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(entry.title.ifBlank { entry.date.format(DayLong) }, color = c.paperInk, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp, modifier = Modifier.weight(1f).testTag("journal_page_title"))
                    PageStamp(entry.extras, c, Modifier.padding(start = 8.dp))
                }
                entry.prompt?.let { Text(it, color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 22.sp) }
                if (entry.fromVoice && audio.available) AudioRow(audio, c, onPlay)
                if (entry.fromVoice && transcript.isNotEmpty()) Tabs(exact, c) { exact = it }
                if (entry.writing) Text("Zuri is writing this page…", color = c.accent, fontFamily = InterFamily, fontSize = 15.sp)
                val paras = if (exact) listOf(transcript.joinToString(" ")) else entry.paragraphs
                val scenes = rememberParagraphScenes(if (exact) emptyList() else paras)
                paras.forEachIndexed { i, p ->
                    // Keepsakes are taped in after the first paragraph, as you would in a paper journal.
                    if (i == 1 && !exact) PageKeepsakes(entry, c, voice, onPlayVoice, onOpenMedia)
                    Text(
                        p, color = c.paperInk, fontFamily = if (entry.hand && !exact) CaveatFamily else FrauncesFamily,
                        fontSize = if (entry.hand && !exact) 22.sp else 17.sp, lineHeight = if (entry.hand && !exact) 26.sp else 27.sp,
                        fontStyle = if (exact) FontStyle.Italic else FontStyle.Normal
                    )
                    scenes[i]?.let { ParagraphWorld(entry, i, it) }
                }
                if (paras.size < 2 && !exact) PageKeepsakes(entry, c, voice, onPlayVoice, onOpenMedia)
                entry.bloom?.let { PressedBloom(it, Modifier.padding(top = 4.dp)) }
                waitingBloom?.let { b -> WaitingBloom(b, c) { onPressBloom(b.title) } }
                if (!exact) HeldLine(entry, c, onKeepLine)
                if (entry.byZuri && !exact) Text("Written up by Zuri from what you said.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
                onAdd?.let { add ->
                    JournalPill("Add to page", c.copy(ink = c.paperInk, line = c.paperRule), "journal_page_add", PillKind.QUIET, Icons.Outlined.AddPhotoAlternate, onClick = add)
                }
            }
            JournalLabel("How it felt", c)
            MoodChips(entry.mood, entry.suggestedMood, c, "journal_page_mood", onMood)
            entry.day?.takeUnless { it.isEmpty }?.let { d -> DayDrawnOut(d, sentTodos, c, onSendTodo) }
            entry.wonder?.takeIf { it !in entry.asked }?.let { q -> Wonder(q, entry.wonderQuote, c) { a -> onAnswer(q, a) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** The one line held from this page, or the way to choose one. */
@Composable
private fun HeldLine(entry: JournalEntry, c: JournalUi, onKeepLine: ((String?) -> Unit)?) {
    var choosing by rememberSaveable(entry.id) { mutableStateOf(false) }
    val held = entry.keptLine
    if (held != null) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).border(1.5.dp, c.paperRule, RoundedCornerShape(16.dp)).padding(12.dp).testTag("journal_page_line")) {
            Text("THE LINE YOU KEPT", color = c.paperInkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.2.sp)
            Text("“$held”", color = c.paperInk, fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = 26.sp)
            onKeepLine?.let { keep -> JournalPill("Let it go", c.copy(ink = c.paperInk, line = c.paperRule), "journal_page_line_drop", PillKind.QUIET) { keep(null) } }
        }
        return
    }
    val keep = onKeepLine ?: return
    val lines = remember(entry.paragraphs, entry.asked) { JournalQuestions.keepable(entry.paragraphs.filterNot { it in entry.asked }.joinToString("\n")) }
    if (lines.isEmpty()) return
    if (!choosing) {
        JournalPill("Keep one line", c.copy(ink = c.paperInk, line = c.paperRule), "journal_page_line_choose", PillKind.QUIET) { choosing = true }
    } else Column(Modifier.testTag("journal_page_line_options"), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Tap the one you’d want to meet again.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 13.sp)
        lines.forEachIndexed { i, line ->
            Text(
                "“$line”", color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 15.sp, lineHeight = 21.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(1.dp, c.paperRule, RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) { keep(line); choosing = false }.padding(10.dp).testTag("journal_page_line_$i")
            )
        }
    }
}

/** A practice bloomed in the garden on this page's day: its flower, waiting to be pressed in. */
@Composable
private fun WaitingBloom(b: JournalBloom, c: JournalUi, onPress: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .border(1.5.dp, c.paperRule, RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Press the flower into this page", onClick = onPress)
            .testTag("journal_press_waiting").padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        PressedBloom(b.title, small = true)
        Column(Modifier.weight(1f)) {
            Text("“${b.title}” bloomed this day", color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 16.sp)
            Text("Tap to press its flower into this page", color = if (c.isDark) c.paperInkSoft else JournalColors.Pencil, fontFamily = CaveatFamily, fontSize = 18.sp)
        }
    }
}

@Composable
private fun AudioRow(a: PageAudioUi, c: JournalUi, onPlay: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.chip).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(c.accent).clickable(role = Role.Button, onClickLabel = if (a.playing) "Pause" else "Play what you said", onClick = onPlay).testTag("journal_page_play"),
            contentAlignment = Alignment.Center
        ) { Icon(if (a.playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null, tint = c.onAccent) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LinearProgressIndicator(
                progress = { if (a.durationMs > 0) (a.positionMs.toFloat() / a.durationMs).coerceIn(0f, 1f) else 0f },
                modifier = Modifier.fillMaxWidth(), color = c.accent, trackColor = c.line
            )
            Text("${JournalViewModel.clock(a.positionMs)} / ${JournalViewModel.clock(a.durationMs)}", color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Tabs(exact: Boolean, c: JournalUi, onExact: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(c.chip).padding(4.dp).selectableGroup()) {
        listOf(false to "Your page", true to "Exactly what you said").forEach { (value, label) ->
            val on = exact == value
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(18.dp)).background(if (on) c.card else c.chip)
                    .selectable(selected = on, role = Role.Tab) { onExact(value) }.testTag(if (value) "journal_tab_exact" else "journal_tab_page"),
                contentAlignment = Alignment.Center
            ) { Text(label, color = if (on) c.ink else c.inkSoft, fontFamily = InterFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.5.sp) }
        }
    }
}

@Composable
private fun DayDrawnOut(d: JournalDay, sent: List<String>, c: JournalUi, onSendTodo: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp).testTag("journal_page_day"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        JournalLabel("The day, drawn out", c)
        if (d.grateful.isNotEmpty()) MomentLine("Grateful", d.grateful, c)
        if (d.onMind.isNotEmpty()) MomentLine("On your mind", d.onMind, c)
        if (d.people.isNotEmpty()) MomentLine("People", d.people, c)
        if (d.todos.isNotEmpty()) {
            Text("To do", color = c.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            d.todos.forEachIndexed { i, t ->
                val done = t in sent
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(t, color = c.ink, fontFamily = InterFamily, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    Row(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp))
                            .border(1.dp, if (done) c.accent else c.line, RoundedCornerShape(22.dp))
                            .clickable(enabled = !done, role = Role.Button, onClickLabel = "Send $t to Tasks") { onSendTodo(t) }
                            .testTag("journal_todo_send_$i").padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (done) Icon(Icons.Outlined.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                        Text(if (done) "In Tasks" else "Send to Tasks", color = if (done) c.accent else c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun Wonder(question: String, quote: String?, c: JournalUi, onAnswer: (String) -> Unit) {
    var open by rememberSaveable(question) { mutableStateOf(false) }
    var text by rememberSaveable(question) { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.accentSoft).padding(16.dp).testTag("journal_page_wonder"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
            JournalLabel(quote?.let { "Zuri · about “$it”" } ?: "Zuri wonders", c)
        }
        Text(question, color = c.ink, fontFamily = CaveatFamily, fontSize = 24.sp, lineHeight = 27.sp)
        if (open) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp).testTag("journal_wonder_field"),
                placeholder = { Text("Write a little more…") }, textStyle = MM.type.body.copy(color = c.ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.line)
            )
            JournalPill("Add to the page", c, "journal_wonder_save", PillKind.ACCENT, enabled = text.isNotBlank()) { onAnswer(text); open = false; text = "" }
        } else JournalPill("Answer it", c, "journal_wonder_answer", PillKind.QUIET) { open = true }
    }
}
