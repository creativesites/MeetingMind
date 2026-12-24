package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.Channel
import com.craftflowtechnologies.meetingmind.core.work.GreetingStyle
import com.craftflowtechnologies.meetingmind.core.work.TabSlot
import com.craftflowtechnologies.meetingmind.core.work.Terms
import com.craftflowtechnologies.meetingmind.core.work.Tone
import com.craftflowtechnologies.meetingmind.core.work.WorkProfile
import com.craftflowtechnologies.meetingmind.core.work.WorkSection
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.core.work.WorkWindow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCardShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTopBar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuri
import com.craftflowtechnologies.meetingmind.feature.work.alive.weekSkyBrush
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import java.util.Calendar

/**
 * Personalisation for work (docs/PLAN_PROFESSIONAL.md §8): the kind of work, its words, what Home
 * shows, how follow-ups read, and what stays on the phone.
 */
@Composable
fun WorkSettingsScreen(viewModel: WorkViewModel, onNavigateBack: () -> Unit, onOpenPaywall: () -> Unit = {}, onOpenMemory: () -> Unit = {}) {
    val s by viewModel.settings.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    var asTown by remember { mutableStateOf(!com.craftflowtechnologies.meetingmind.feature.work.town.TownPreference.asList(context)) }
    // The short page first, where the phone can draw it; every other setting is one tap further.
    var everything by remember { mutableStateOf(false) }
    if (com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable() && !everything) {
        val projects by viewModel.projects.collectAsState()
        var dialFor by remember { mutableStateOf<String?>(null) }
        com.craftflowtechnologies.meetingmind.feature.work.room.SettingsPage(
            settings = s,
            dials = projects.map { p -> com.craftflowtechnologies.meetingmind.feature.work.room.DialLine(p.notebook.id, p.notebook.name, com.craftflowtechnologies.meetingmind.core.work.ZuriDials.of(p.notebook.propertiesJson).label) },
            asList = !asTown,
            actions = com.craftflowtechnologies.meetingmind.feature.work.room.SettingsActions(
                back = onNavigateBack,
                profile = { profile -> viewModel.updateSettings { it.copy(profile = profile) } },
                terms = { terms -> viewModel.updateSettings { it.copy(termsOverride = terms) } },
                dial = { dialFor = it },
                asList = { on ->
                    asTown = !on
                    com.craftflowtechnologies.meetingmind.feature.work.town.TownPreference.setAsList(context, on)
                },
                everything = { everything = true },
                memory = onOpenMemory,
                after = { type, steps -> viewModel.updateSettings { it.copy(afterMeeting = it.afterMeeting + (type to steps)) } },
                audioDue = { days -> com.craftflowtechnologies.meetingmind.core.work.AudioKeep.of(context).due(days).size },
                keepAudio = { days ->
                    viewModel.updateSettings { it.copy(keepAudioDays = days) }
                    com.craftflowtechnologies.meetingmind.core.work.AudioKeep.schedule(context, days)
                }
            )
        )
        projects.firstOrNull { it.notebook.id == dialFor }?.notebook?.let { p ->
            ZuriDialDialog(
                current = com.craftflowtechnologies.meetingmind.core.work.ZuriDials.of(p.propertiesJson),
                mayHandle = remember { ZuriDialGate.mayHandle(context) },
                locked = org.json.JSONObject(p.propertiesJson.ifBlank { "{}" }).optBoolean("confidential"),
                onDismiss = { dialFor = null },
                onOpenPaywall = { dialFor = null; onOpenPaywall() }
            ) { dial -> dialFor = null; viewModel.updateProject(p, dial = dial) }
        }
        return
    }
    WorkSettingsContent(
        s, { if (everything) everything = false else onNavigateBack() },
        asTown = asTown,
        setAsTown = {
            asTown = it
            com.craftflowtechnologies.meetingmind.feature.work.town.TownPreference.setAsList(context, !it)
        }
    ) { change -> viewModel.updateSettings(change) }
}

/** The settings page without its data: [s] is what it shows, [set] changes it. Stateless, so it can be shot in tests. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WorkSettingsContent(
    s: WorkSettings,
    onNavigateBack: () -> Unit,
    asTown: Boolean = true,
    setAsTown: (Boolean) -> Unit = {},
    set: (change: (WorkSettings) -> WorkSettings) -> Unit
) {
    val days = listOf(2 to "Mon", 3 to "Tue", 4 to "Wed", 5 to "Thu", 6 to "Fri", 7 to "Sat", 1 to "Sun")
    Scaffold(containerColor = MM.colors.background) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = MM.space.xxl)) {
            item {
                Box(Modifier.fillMaxWidth().statusBarsPadding()) { AliveTopBar(onBack = onNavigateBack, title = "Work settings") }
            }

            // Live preview: what Today will say and show with these settings.
            item {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(AliveCardShape).background(weekSkyBrush()).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AliveZuri(40.dp)
                        Text(previewGreeting(s), color = WorkAliveColors.OnScene, style = MM.type.body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 12.dp).weight(1f))
                    }
                    val bars = s.visibleSections.take(5).map { sectionLabel(it, s) }
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (bars.isEmpty()) {
                            Text("Home shows nothing yet", color = WorkAliveColors.OnScene, style = MM.type.caption)
                        }
                        bars.forEachIndexed { i, label ->
                            Box(
                                Modifier
                                    .fillMaxWidth(1f - i * 0.09f)
                                    .height(24.dp)
                                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp))
                                    .background(Color.White.copy(alpha = 0.3f - i * 0.04f))
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(label, color = WorkAliveColors.OnScene, style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold))
                            }
                        }
                    }
                }
            }

            item {
                AliveCard(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Open Work as your town", style = MM.type.body, color = MM.colors.ink)
                            Text("Off opens the list instead.", style = MM.type.caption, color = MM.colors.inkMuted)
                        }
                        Switch(checked = asTown, onCheckedChange = setAsTown)
                    }
                }
            }

            item { AliveLabel("What kind of work", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp)) }
            item {
                AliveChipRow {
                    WorkProfile.entries.forEach { p ->
                        AliveChip(
                            label = p.label,
                            onClick = {
                                // A new profile brings its defaults; the name and signature stay.
                                set { old -> WorkSettings.forProfile(p).copy(signOff = old.signOff, signature = old.signature, tabSlot = old.tabSlot, greeting = old.greeting,
                                    workDays = old.workDays, workStartMinute = old.workStartMinute, workEndMinute = old.workEndMinute, prepLeadMinutes = old.prepLeadMinutes,
                                    weeklyReviewDay = old.weeklyReviewDay, notifyMorning = old.notifyMorning, morningMinute = old.morningMinute, notifyPrep = old.notifyPrep,
                                    notifyStartNow = old.notifyStartNow, notifyWeekly = old.notifyWeekly, weeklyReviewMinute = old.weeklyReviewMinute,
                                    quietHoursOn = old.quietHoursOn, quietStartMinute = old.quietStartMinute, quietEndMinute = old.quietEndMinute,
                                    suggestNudges = old.suggestNudges, recogniseVoices = old.recogniseVoices, afterMeeting = old.afterMeeting, keepAudioDays = old.keepAudioDays) }
                            },
                            tone = if (s.profile == p) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL
                        )
                    }
                }
                Text(
                    s.profile.description + if (s.profile.sensitive) " · confidential by default" else "",
                    color = MM.colors.inkMuted, style = MM.type.caption,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp)
                )
            }

            item { AliveLabel("Your words", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            item {
                var org by remember(s.terms) { mutableStateOf(s.terms.organisation) }
                var project by remember(s.terms) { mutableStateOf(s.terms.project) }
                var person by remember(s.terms) { mutableStateOf(s.terms.person) }
                fun save() = set { it.copy(termsOverride = Terms(org.trim().ifEmpty { it.profile.terms.organisation }, project.trim().ifEmpty { it.profile.terms.project }, person.trim().ifEmpty { it.profile.terms.person }).takeIf { t -> t != it.profile.terms }) }
                AliveCard(Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(16.dp)) {
                    Text("What you call the people and work in your meetings. Used on Home, in the Wrap-up and in follow-ups.", style = MM.type.secondary, color = MM.colors.inkSecondary)
                    WordField("Organisations", org, listOf("Client", "Customer", "Account", "Company", "Patient", "Team")) { org = it; save() }
                    WordField("Work", project, listOf("Project", "Matter", "Case", "Deal", "Engagement", "Story")) { project = it; save() }
                    WordField("People", person, listOf("Contact", "Client", "Patient", "Candidate", "Source", "Stakeholder")) { person = it; save() }
                }
            }

            item { AliveLabel("Home", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            item {
                AliveCard(Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Sections, in order. Empty ones hide on their own.", style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(bottom = 4.dp))
                    s.sections.forEachIndexed { index, section ->
                        if (index > 0) Hairline()
                        Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                sectionLabel(section, s), style = MM.type.body,
                                color = if (section in s.hiddenSections) MM.colors.inkMuted else MM.colors.ink,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { set { it.copy(sections = it.sections.toMutableList().apply { if (index > 0) add(index - 1, removeAt(index)) }) } }, enabled = index > 0) {
                                Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = MM.colors.inkSecondary)
                            }
                            IconButton(onClick = { set { it.copy(sections = it.sections.toMutableList().apply { if (index < size - 1) add(index + 1, removeAt(index)) }) } }, enabled = index < s.sections.size - 1) {
                                Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = MM.colors.inkSecondary)
                            }
                            Switch(checked = section !in s.hiddenSections, onCheckedChange = { on ->
                                set { it.copy(hiddenSections = if (on) it.hiddenSections - section else it.hiddenSections + section) }
                            })
                        }
                    }
                    Hairline()
                    Text("Greeting", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        GreetingStyle.entries.forEach { g ->
                            AliveChip(g.label, { set { it.copy(greeting = g) } }, tone = tone(s.greeting == g))
                        }
                    }
                    Text("Bottom bar", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TabSlot.entries.forEach { t ->
                            AliveChip(t.label, { set { it.copy(tabSlot = t) } }, tone = tone(s.tabSlot == t))
                        }
                    }
                    Text("With Work in the bar, Search is still at the top of Home.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                }
            }

            item { AliveLabel("Rhythm", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            item {
                fun hours(m: Int) = "%d:%02d".format(m / 60, m % 60)
                AliveCard(Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    Text("Nudges only arrive on your working days, inside your working hours.", style = MM.type.secondary, color = MM.colors.inkSecondary)
                    Text("Working days", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        days.forEach { (n, label) ->
                            AliveChip(label, { set { it.copy(workDays = if (n in it.workDays) it.workDays - n else it.workDays + n) } }, tone = tone(n in s.workDays))
                        }
                    }
                    Text("Working hours", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(7 * 60 to 16 * 60, 8 * 60 + 30 to 17 * 60 + 30, 9 * 60 to 18 * 60, 10 * 60 to 19 * 60).forEach { (a, b) ->
                            AliveChip("${hours(a)}–${hours(b)}", { set { it.copy(workStartMinute = a, workEndMinute = b) } },
                                tone = tone(s.workStartMinute == a && s.workEndMinute == b))
                        }
                    }

                    Hairline()
                    // Reminder and review times cycle through their options; "Off" turns the nudge off.
                    val morningOptions = listOf<Int?>(8 * 60, 8 * 60 + 45, 9 * 60 + 30, null)
                    CycleRow(
                        title = "Morning line",
                        subtitle = if (s.notifyMorning) "One line at ${hours(s.morningMinute)}: today's meetings and what needs you" else "Off",
                        value = if (s.notifyMorning) hours(s.morningMinute) else "Off",
                        on = s.notifyMorning
                    ) {
                        val next = nextOption(if (s.notifyMorning) s.morningMinute else null, morningOptions)
                        set { it.copy(notifyMorning = next != null, morningMinute = next ?: it.morningMinute) }
                    }
                    Hairline()
                    val prepOptions = listOf<Int?>(10, 30, null)
                    CycleRow(
                        title = "Prepare reminder",
                        subtitle = if (s.notifyPrep) "${s.prepLeadMinutes} minutes before each recorded meeting, with people you know. Each meeting can override it." else "Off",
                        value = if (s.notifyPrep) "${s.prepLeadMinutes} min before" else "Off",
                        on = s.notifyPrep
                    ) {
                        val next = nextOption(if (s.notifyPrep) s.prepLeadMinutes else null, prepOptions)
                        set { it.copy(notifyPrep = next != null, prepLeadMinutes = next ?: it.prepLeadMinutes) }
                    }
                    Hairline()
                    val reviewOptions = listOf<Int?>(15 * 60, 16 * 60 + 30, null)
                    val reviewDay = days.firstOrNull { it.first == s.weeklyReviewDay }?.second ?: "Fri"
                    CycleRow(
                        title = "Weekly review",
                        subtitle = if (s.notifyWeekly) "On $reviewDay at ${hours(WorkWindow.clampToHours(s, s.weeklyReviewMinute))}" else "Off",
                        value = if (s.notifyWeekly) hours(WorkWindow.clampToHours(s, s.weeklyReviewMinute)) else "Off",
                        on = s.notifyWeekly
                    ) {
                        val next = nextOption(if (s.notifyWeekly) s.weeklyReviewMinute else null, reviewOptions)
                        set { it.copy(notifyWeekly = next != null, weeklyReviewMinute = next ?: it.weeklyReviewMinute) }
                    }
                    Text("Review day", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        days.forEach { (n, label) -> AliveChip(label, { set { it.copy(weeklyReviewDay = n) } }, tone = tone(s.weeklyReviewDay == n)) }
                    }

                    Hairline()
                    val quietOptions = listOf(18 * 60 to 8 * 60, 20 * 60 to 7 * 60, null)
                    val quietNow = if (s.quietHoursOn) (s.quietStartMinute to s.quietEndMinute) else null
                    CycleRow(
                        title = "Quiet hours",
                        subtitle = if (s.quietHoursOn) "No nudges or reminders from ${hours(s.quietStartMinute)} to ${hours(s.quietEndMinute)}, even across midnight" else "No nudges or reminders. Off",
                        value = if (s.quietHoursOn) "${hours(s.quietStartMinute)} to ${hours(s.quietEndMinute)}" else "Off",
                        on = s.quietHoursOn
                    ) {
                        val i = quietOptions.indexOf(quietNow)
                        val next = quietOptions[(i + 1) % quietOptions.size]
                        set { it.copy(quietHoursOn = next != null, quietStartMinute = next?.first ?: it.quietStartMinute, quietEndMinute = next?.second ?: it.quietEndMinute) }
                    }
                    Hairline()
                    SettingSwitch(
                        "“Starting now — record?”",
                        "Asks when a meeting begins. Off unless you turn it on.",
                        s.notifyStartNow
                    ) { on -> set { it.copy(notifyStartNow = on) } }
                    if (s.profile.sensitive) {
                        Text("For ${s.profile.label.lowercase()} work, notifications show counts only: no names, no titles.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                    }
                }
            }

            item { AliveLabel("Follow-ups", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            item {
                AliveCard(Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(16.dp)) {
                    SettingSwitch(
                        "Suggest nudges",
                        "When someone is late on a promise to you. Nudge stays available on the person's page either way.",
                        s.suggestNudges
                    ) { on -> set { it.copy(suggestNudges = on) } }
                    Hairline()
                    Text("Tone", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(bottom = 8.dp, top = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Tone.entries.forEach { t -> AliveChip(t.label, { set { it.copy(tone = t) } }, tone = tone(s.tone == t)) }
                    }
                    Text("Send on", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AliveChip("Adaptive", { set { it.copy(defaultChannel = null) } }, tone = tone(s.defaultChannel == null))
                        listOf(Channel.WHATSAPP, Channel.EMAIL, Channel.SMS).forEach { c ->
                            AliveChip(c.label, { set { it.copy(defaultChannel = c) } }, tone = tone(s.defaultChannel == c))
                        }
                    }
                    Text(
                        if (s.defaultChannel == null) "Offers what worked with each person before; otherwise WhatsApp or email, whichever you have for them and is usual where you are."
                        else "Always offers ${s.defaultChannel!!.label} first.",
                        style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 6.dp)
                    )
                    var signOff by remember(s.signOff) { mutableStateOf(s.signOff) }
                    var signature by remember(s.signature) { mutableStateOf(s.signature) }
                    OutlinedTextField(signOff, { signOff = it; set { o -> o.copy(signOff = it) } }, label = { Text("Sign-off") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
                    OutlinedTextField(signature, { signature = it; set { o -> o.copy(signature = it) } }, label = { Text("Email signature") },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp), minLines = 2)
                    Hairline(Modifier.padding(top = 12.dp))
                    SettingSwitch(
                        "“Notes by MeetingMind” at the end",
                        if (s.profile.sensitive) "Always off for ${s.profile.label.lowercase()} work."
                        else "Added to the end of what you share. Off for clinical and legal work.",
                        s.showFooter,
                        enabled = !s.profile.sensitive
                    ) { on -> set { it.copy(footer = on) } }
                }
            }

            item { AliveLabel("Privacy", Modifier.padding(start = 20.dp, top = 20.dp, bottom = 8.dp)) }
            item {
                AliveCard(Modifier.padding(horizontal = 16.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)) {
                    SettingSwitch(
                        "Keep work on this phone",
                        if (s.profile.sensitive) "Always on for ${s.profile.label.lowercase()} work. Transcribed and summarised on the phone, even in Internet mode."
                        else "Work recordings are transcribed and summarised on the phone, even in Internet mode.",
                        s.keepOnDevice,
                        enabled = !s.profile.sensitive
                    ) { on -> set { it.copy(onDeviceOnly = on) } }
                    Hairline()
                    SettingSwitch(
                        "Remind me to tell people I'm recording",
                        "A reminder to let people know before you record.",
                        s.consentReminder
                    ) { on -> set { it.copy(consentReminder = on) } }
                    Hairline()
                    SettingSwitch(
                        "Recognise voices I have named",
                        "Stays on this phone. Suggests a name for a voice you named before. Turning it off deletes the voice prints.",
                        s.recogniseVoices
                    ) { on -> set { it.copy(recogniseVoices = on) } }
                    Text("Nothing is sent to anyone until you press send.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
                }
            }
        }
    }
}

/** The chip tone for an option that is on or off. */
private fun tone(on: Boolean) = if (on) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL

/** The next option after [current] in [options]; an unknown current starts at the first. A null option means Off. */
private fun nextOption(current: Int?, options: List<Int?>): Int? = options[(options.indexOf(current) + 1) % options.size]

/** The label a Home section shows, in the person's words. */
private fun sectionLabel(section: WorkSection, s: WorkSettings): String = if (section == WorkSection.PEOPLE) s.terms.people else section.label

/** The greeting in the preview: the style's opening, then the person's own words. */
private fun previewGreeting(s: WorkSettings): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val part = when {
        hour < 12 -> "Morning"
        hour < 17 -> "Afternoon"
        else -> "Evening"
    }
    val words = "Your ${s.terms.projects.lowercase()} and ${s.terms.organisations.lowercase()} are set up for ${s.profile.label.lowercase()}."
    return when (s.greeting) {
        GreetingStyle.PLAYFUL -> "$part. $words"
        GreetingStyle.PLAIN -> "Good ${part.lowercase()}. $words"
        GreetingStyle.OFF -> words
    }
}

@Composable
private fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(MM.colors.lineSoft))
}

/** A setting that is on or off, with one line saying what it does. */
@Composable
private fun SettingSwitch(title: String, explanation: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MM.type.body.copy(fontWeight = FontWeight.SemiBold), color = if (enabled) MM.colors.ink else MM.colors.inkMuted)
            Text(explanation, style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 2.dp))
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

/** A rhythm row: a title and a line, with a chip that cycles through the options when tapped. */
@Composable
private fun CycleRow(title: String, subtitle: String, value: String, on: Boolean, onCycle: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MM.type.body.copy(fontWeight = FontWeight.SemiBold), color = MM.colors.ink)
            Text(subtitle, style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 2.dp))
        }
        AliveChip(value, onCycle, tone = tone(on))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordField(label: String, value: String, options: List<String>, onChange: (String) -> Unit) {
    Column(Modifier.padding(top = 12.dp)) {
        Text(label, style = MM.type.secondary, color = MM.colors.inkMuted)
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            (listOf(value) + options).distinct().forEach { o -> AliveChip(o, { onChange(o) }, tone = tone(o == value)) }
        }
        var custom by remember { mutableStateOf("") }
        OutlinedTextField(custom, { custom = it }, placeholder = { Text("Your own word") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            trailingIcon = { if (custom.isNotBlank()) TextButton(onClick = { onChange(custom.trim()); custom = "" }) { Text("Use") } })
    }
}
