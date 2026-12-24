package com.craftflowtechnologies.meetingmind.feature.personal.tea

import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily

/** What the panel can ask for. */
data class TeaActions(
    val pick: (TeaChoice) -> Unit,
    val send: (String) -> Unit,
    val shut: () -> Unit,
    /** Null when a page can't be written here. */
    val keep: (() -> Unit)?,
    val setReads: (TeaReads) -> Unit,
    val setVoice: (TeaVoice) -> Unit,
    val keepOff: (String) -> Unit,
    val allow: (String) -> Unit,
    val setRain: (Boolean) -> Unit = {}
)

/** This week's paper: offered once there are pages to print from. */
data class TeaWeek(
    val offered: Boolean = false,
    val heavy: Boolean = false,
    val state: PaperState = PaperState(),
    val print: (PaperKind) -> Unit = {},
    val keep: (() -> Unit)? = null,
    /** Written without being asked on the first visit of the week. */
    val weekly: Boolean = false,
    val setWeekly: (Boolean) -> Unit = {},
    val seen: () -> Unit = {}
)

@Composable
fun TeaPanel(view: TeaView, settings: TeaViewModel.Settings, locked: Boolean, actions: TeaActions, modifier: Modifier = Modifier, week: TeaWeek = TeaWeek(), startOnWeek: Boolean = false) {
    val colors = MM.colors
    var knows by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf(startOnWeek) }
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Column(
        modifier.fillMaxWidth().shadow(12.dp, shape).clip(shape).background(colors.surface)
            .navigationBarsPadding().imePadding().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp).testTag("tea_panel"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val away = knows || reading
            if (away) Round(Icons.AutoMirrored.Rounded.ArrowBack, "Back to tea", "tea_back") { knows = false; reading = false }
            Text(
                if (knows) "What Zuri knows" else if (reading) "Your week" else "Tea with Zuri", color = colors.ink, fontFamily = OutfitFamily,
                fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f).padding(start = if (away) 8.dp else 2.dp).semantics { heading() }
            )
            Round(Icons.Rounded.Close, "Finish tea", "tea_close", actions.shut)
        }
        if (knows) Knows(settings, locked, actions)
        else if (reading && week.offered) Week(week)
        else Talk(view, actions, onWeek = if (week.offered && !view.care && !view.heavy) ({ reading = true }) else null, onKnows = { knows = true })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Talk(view: TeaView, actions: TeaActions, onWeek: (() -> Unit)?, onKnows: () -> Unit) {
    val colors = MM.colors
    val scroll = rememberScrollState()
    LaunchedEffect(view.lines.size, scroll.maxValue) { scroll.animateScrollTo(scroll.maxValue) }
    Column(
        Modifier.fillMaxWidth().heightIn(max = 230.dp).verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        view.lines.forEach { line ->
            Box(Modifier.fillMaxWidth(), contentAlignment = if (line.mine) Alignment.CenterEnd else Alignment.CenterStart) {
                Text(
                    line.text, color = colors.ink, fontFamily = InterFamily, fontSize = 15.sp,
                    modifier = Modifier.padding(if (line.mine) androidx.compose.foundation.layout.PaddingValues(start = 40.dp) else androidx.compose.foundation.layout.PaddingValues(end = 40.dp))
                        .clip(RoundedCornerShape(16.dp)).background(if (line.mine) colors.line else colors.background).padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
        if (view.busy) Text("…", color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 18.sp, modifier = Modifier.semantics { contentDescription = "Zuri is thinking" })
    }
    view.note?.let { Text(it, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.testTag("tea_note")) }
    if (!view.care && view.choices.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        view.choices.forEachIndexed { i, choice -> Chip(choice.label, "tea_choice_$i") { actions.pick(choice) } }
    }
    Input(actions.send)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val long = view.lines.any { it.mine && it.text.split(Regex("\\s+")).size > 4 }
        val keep = actions.keep
        if (long && keep != null) Quiet("Keep what I said", "tea_keep", keep) else Box(Modifier)
        if (onWeek != null) Quiet("Your week", "tea_week", onWeek)
        Quiet("What Zuri knows", "tea_knows", onKnows)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Week(week: TeaWeek) {
    val colors = MM.colors
    @Composable fun soft(text: String) = Text(text, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
    Column(Modifier.fillMaxWidth().heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (week.heavy) soft("It’s been a heavy week, so no paper. Zuri can write you a plain letter.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!week.heavy) Chip("The Tea paper", "tea_paper") { week.print(PaperKind.PAPER) }
            Chip("A plain letter", "tea_letter") { week.print(PaperKind.LETTER) }
        }
        if (week.state.busy) soft("Zuri is writing…")
        week.state.problem?.let { soft(it) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(if (week.weekly) "Bringing it each week ✓" else "Bring it each week", "tea_weekly") { week.setWeekly(!week.weekly) }
        }
        if (week.weekly) soft("Written on your first visit of the week, using one AI action. Never while the journal is locked.")
        week.state.paper?.let { paper ->
            androidx.compose.runtime.LaunchedEffect(paper) { week.seen() }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.background).padding(14.dp).testTag("tea_printed"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (paper.kind == PaperKind.PAPER) "The Tea" else "From Zuri", color = colors.ink, fontFamily = OutfitFamily,
                    fontWeight = FontWeight.SemiBold, fontSize = 22.sp, modifier = Modifier.semantics { heading() }
                )
                if (paper.kind == PaperKind.PAPER) soft("One reader. No other copies.")
                paper.stories.forEach { story ->
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(story.headline, color = colors.ink, fontFamily = InterFamily, fontWeight = if (paper.kind == PaperKind.PAPER) FontWeight.SemiBold else FontWeight.Normal, fontSize = 15.sp)
                        if (story.quote.isNotEmpty()) soft("“${story.quote}”")
                    }
                }
            }
            week.keep?.let { Chip("Keep it in my journal", "tea_paper_keep", onClick = it) }
        }
    }
}

@Composable
private fun Input(onSend: (String) -> Unit) {
    val colors = MM.colors
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    fun send() { if (text.isNotBlank()) { onSend(text); text = "" } }
    // The phone's own speech screen: it says when it is listening, and hands back words to check.
    val speech = remember {
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
    }
    val canSpeak = remember { speech.resolveActivity(context.packageManager) != null }
    val listen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { heard ->
            text = listOf(text.trim(), heard).filter { it.isNotEmpty() }.joinToString(" ")
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (canSpeak) Round(Icons.Rounded.Mic, "Say it", "tea_mic") { runCatching { listen.launch(speech) } }
        Box(Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, colors.line, RoundedCornerShape(22.dp)).padding(horizontal = 14.dp, vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (text.isEmpty()) Text("Tell Zuri…", color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 15.sp)
            BasicTextField(
                text, { text = it.take(1_000) },
                textStyle = TextStyle(color = colors.ink, fontFamily = InterFamily, fontSize = 15.sp),
                cursorBrush = SolidColor(colors.ink), maxLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send() }),
                modifier = Modifier.fillMaxWidth().testTag("tea_input").semantics { contentDescription = "Tell Zuri" }
            )
        }
        Round(Icons.AutoMirrored.Rounded.Send, "Send", "tea_send") { send() }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Knows(settings: TeaViewModel.Settings, locked: Boolean, actions: TeaActions) {
    val colors = MM.colors
    var word by rememberSaveable { mutableStateOf("") }
    fun add() { actions.keepOff(word); word = "" }
    @Composable fun label(text: String) = Text(text, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    @Composable fun soft(text: String) = Text(text, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
    Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        label("May Zuri read your journal?")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Yes", "tea_reads_yes", on = settings.reads == TeaReads.JOURNAL) { actions.setReads(TeaReads.JOURNAL) }
            Chip("No", "tea_reads_no", on = settings.reads == TeaReads.SAID_ONLY) { actions.setReads(TeaReads.SAID_ONLY) }
        }
        soft(
            if (settings.reads == TeaReads.JOURNAL) "Pages that are not sealed or held back. Never while the journal is locked. They are sent to the cloud model to write what Zuri says."
            else "Zuri only knows what you say at tea, and your practices."
        )
        label("How Zuri talks")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TeaVoice.entries.forEach { v -> Chip(v.label, "tea_voice_${v.name.lowercase()}", on = settings.voice == v) { actions.setVoice(v) } }
        }
        label("Rain on heavy days")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip("Yes", "tea_rain_yes", on = settings.rain) { actions.setRain(true) }
            Chip("No", "tea_rain_no", on = !settings.rain) { actions.setRain(false) }
        }
        soft("After a heavy page today or yesterday, it rains in your world and Zuri holds an umbrella. Worked out on this phone.")
        label("Waiting to be said")
        if (locked) soft("The journal is locked, so this is empty.")
        else if (settings.pack.isEmpty()) soft("Nothing from your pages.")
        else settings.pack.forEach { item ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(colors.background).padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                label(item.title)
                item.lines.forEach { soft(it) }
                Chip("Off limits", "tea_off_${item.id}") { actions.keepOff(item.who ?: item.title) }
            }
        }
        label("Off limits")
        settings.off.forEach { o ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(o, color = colors.ink, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Chip("Allow again", "tea_allow_$o") { actions.allow(o) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, colors.line, RoundedCornerShape(20.dp)).padding(horizontal = 14.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (word.isEmpty()) soft("A name or a thing")
                BasicTextField(
                    word, { word = it.take(40) }, singleLine = true,
                    textStyle = TextStyle(color = colors.ink, fontFamily = InterFamily, fontSize = 14.sp), cursorBrush = SolidColor(colors.ink),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done), keyboardActions = KeyboardActions(onDone = { add() }),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Something Zuri must never bring up" }
                )
            }
            Chip("Never bring up", "tea_off_add") { add() }
        }
    }
}

@Composable
private fun Chip(label: String, tag: String, on: Boolean = false, onClick: () -> Unit) {
    val colors = MM.colors
    Box(
        Modifier.clip(CircleShape).background(if (on) colors.ink else colors.surface).border(1.dp, colors.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 14.dp).testTag(tag),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (on) colors.surface else colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
}

@Composable
private fun Quiet(label: String, tag: String, onClick: () -> Unit) {
    Text(
        label, color = MM.colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 10.dp).testTag(tag)
    )
}

@Composable
private fun Round(icon: ImageVector, label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label }.testTag(tag),
        contentAlignment = Alignment.Center
    ) { Icon(icon, contentDescription = null, tint = MM.colors.ink, modifier = Modifier.size(22.dp)) }
}
