package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Ask your journal: Zuri's Sunday letter, questions to start with, and answers that cite the pages. */
@Composable
fun JournalAskScreen(
    ask: JournalAskState,
    letterOn: Boolean,
    askOn: Boolean,
    dark: Boolean,
    onBack: () -> Unit,
    onAsk: (String) -> Unit,
    onOpen: (String) -> Unit,
    onHelpers: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = JournalColors.ui(dark)
    var typed by rememberSaveable { mutableStateOf("") }
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().imePadding().testTag("journal_ask")) {
        JournalTopBar("Ask your journal", c, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (letterOn) Letter(ask, c)
            if (!askOn) {
                Text("Asking is turned off in Journal helpers.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp)
                JournalPill("Journal helpers", c, "journal_ask_helpers", onClick = onHelpers)
            } else {
                Text("Zuri answers only from your pages, and says which days it read.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JournalAsk.SUGGESTIONS.forEachIndexed { i, q ->
                        Text(
                            q, color = c.ink, fontFamily = InterFamily, fontSize = 14.sp,
                            modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.card).border(1.dp, c.line, RoundedCornerShape(22.dp))
                                .clickable(enabled = !ask.asking, role = Role.Button) { typed = ""; onAsk(q) }.testTag("journal_ask_suggestion_$i")
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
                if (ask.question.isNotEmpty()) Answer(ask, c, onOpen)
            }
            Spacer(Modifier.height(12.dp))
        }
        if (askOn) Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it }, modifier = Modifier.weight(1f).testTag("journal_ask_field"),
                placeholder = { Text("Ask about your days…") }, singleLine = true, shape = RoundedCornerShape(28.dp),
                textStyle = MM.type.body.copy(color = c.ink),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { if (typed.isNotBlank()) { onAsk(typed); typed = "" } }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, unfocusedBorderColor = c.line, focusedContainerColor = c.card, unfocusedContainerColor = c.card)
            )
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(if (typed.isNotBlank() && !ask.asking) c.accent else c.chip)
                    .clickable(enabled = typed.isNotBlank() && !ask.asking, role = Role.Button, onClickLabel = "Ask") { onAsk(typed); typed = "" }
                    .testTag("journal_ask_send"),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "Ask", tint = if (typed.isNotBlank()) c.onAccent else c.inkSoft) }
        }
    }
}

@Composable
private fun Letter(ask: JournalAskState, c: JournalUi) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.paper).padding(18.dp).testTag("journal_letter"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        JournalLabel("A letter from Zuri, this week", c)
        when {
            ask.letterLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), color = c.accent, strokeWidth = 2.dp)
                Text("Zuri is reading your week…", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 14.sp)
            }
            ask.letter != null -> Text(ask.letter, color = c.paperInk, fontFamily = CaveatFamily, fontSize = 23.sp, lineHeight = 27.sp)
            else -> Text("When this week has two or more pages, Zuri writes you a few lines about them.", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun Answer(ask: JournalAskState, c: JournalUi, onOpen: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp).semantics { liveRegion = LiveRegionMode.Polite }.testTag("journal_answer"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(ask.question, color = c.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp)
        when {
            ask.asking -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), color = c.accent, strokeWidth = 2.dp)
                Text("Zuri is reading your pages…", color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp)
            }
            ask.error != null -> Text(ask.error, color = c.danger, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp)
            ask.answer != null -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                    Text(ask.answer.text, color = c.ink, fontFamily = InterFamily, fontSize = 15.5.sp, lineHeight = 23.sp)
                }
                if (ask.answer.pages.isNotEmpty()) {
                    JournalLabel("From these pages", c)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ask.answer.pages.forEach { p ->
                            Text(
                                p.date.format(DayShort), color = c.accent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                                modifier = Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.accentSoft)
                                    .clickable(role = Role.Button, onClickLabel = "Open the page") { onOpen(p.id) }.testTag("journal_answer_page_${p.id}")
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Journal helpers: each AI helper on its own switch, where Zuri thinks, and privacy. */
@Composable
fun JournalHelpersScreen(
    h: JournalHelpers, dark: Boolean, onBack: () -> Unit, onChange: (JournalHelpers) -> Unit, modifier: Modifier = Modifier,
    lockOn: Boolean? = null, onLock: (Boolean) -> Unit = {}
) {
    val c = JournalColors.ui(dark)
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("journal_helpers")) {
        JournalTopBar("Journal helpers", c, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Zuri helps only in the ways you choose. Turn any of them off and your journal is still a journal.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 21.sp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(16.dp).selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Where Zuri thinks", color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Where(!h.phoneOnly, "Like your notes", "The same way your notes are written: over the internet when your notes use it, otherwise on this phone. Best tidying.", c, "journal_where_notes") { onChange(h.copy(phoneOnly = false)) }
                Where(h.phoneOnly, "On this phone only", "Nothing leaves the phone. Slower, simpler pages, and it needs the on-device model from Setup.", c, "journal_where_phone") { onChange(h.copy(phoneOnly = true)) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(horizontal = 16.dp)) {
                Switch("Tidy my words", "Takes out the ums and repeats, adds paragraphs. Never changes what you meant.", h.tidy, c, "journal_helper_tidy") { onChange(h.copy(tidy = it)) }
                Switch("Give each page a title", "From your own words.", h.title, c, "journal_helper_title") { onChange(h.copy(title = it)) }
                Switch("Notice the mood", "Zuri suggests one; you circle the real one.", h.mood, c, "journal_helper_mood") { onChange(h.copy(mood = it)) }
                Switch("Draw out the day", "Grateful, on your mind, people, and to-dos you can send to Tasks.", h.day, c, "journal_helper_day") { onChange(h.copy(day = it)) }
                Switch("Questions about your own words", "Ask me while you write, and one after a spoken page. A question must quote you, or you never see it.", h.margin, c, "journal_helper_margin") { onChange(h.copy(margin = it)) }
                Switch("A letter each week", "What your week's pages share, in a few lines.", h.letter, c, "journal_helper_letter") { onChange(h.copy(letter = it)) }
                Switch("Ask your journal", "Answers only from your pages, with the dates.", h.ask, c, "journal_helper_ask", last = true) { onChange(h.copy(ask = it)) }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(horizontal = 16.dp)) {
                Switch("Keep the recording", "Play back what you said. Off: the audio is deleted once the page is written.", h.keepAudio, c, "journal_helper_audio", last = true) { onChange(h.copy(keepAudio = it)) }
            }
            lockOn?.let { on ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card).padding(horizontal = 16.dp)) {
                    Switch(
                        "Lock my journal", "Ask for your fingerprint, face or phone PIN before it opens. One unlock lasts while you use the app.",
                        on, c, "journal_helper_lock", last = true, onChange = onLock
                    )
                }
            }
            JournalPill("Turn every AI helper off", c, "journal_helpers_all_off", PillKind.QUIET) {
                onChange(h.copy(tidy = false, title = false, mood = false, day = false, margin = false, letter = false, ask = false))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Where(on: Boolean, title: String, body: String, c: JournalUi, tag: String, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).border(if (on) 1.5.dp else 1.dp, if (on) c.accent else c.line, RoundedCornerShape(14.dp))
            .selectable(selected = on, role = Role.RadioButton, onClick = onPick).testTag(tag).padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.padding(top = 2.dp).size(20.dp).clip(CircleShape).border(2.dp, if (on) c.accent else c.inkSoft, CircleShape), contentAlignment = Alignment.Center) {
            if (on) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accent))
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            Text(body, color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun Switch(title: String, body: String, on: Boolean, c: JournalUi, tag: String, last: Boolean = false, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Switch, onClickLabel = title) { onChange(!on) }.testTag(tag).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
            Text(body, color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp, lineHeight = 17.sp)
        }
        androidx.compose.material3.Switch(
            checked = on, onCheckedChange = null,
            colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = c.accent, checkedThumbColor = c.onAccent)
        )
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(c.line))
}
