package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.craftflowtechnologies.meetingmind.core.prayer.PrayStep
import com.craftflowtechnologies.meetingmind.core.prayer.PrayedPrayer
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerCare
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerGarden
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerWay
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerWays
import com.craftflowtechnologies.meetingmind.core.scripture.Passage
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Flower
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.LakeScene
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

private fun flowers(list: List<PrayedPrayer>) = list.map { Flower(it.id, it.answered) }

/**
 * Ten short ways to pray, with no companion and no internet. What a person writes here lives only
 * while they pray; the garden keeps the name of the prayer and nothing they typed.
 */
@Composable
fun PrayWaysScreen(
    garden: PrayerGarden,
    loadPassage: suspend (ScriptureReference) -> Passage?,
    onRead: (ScriptureReference) -> Unit,
    onGarden: () -> Unit,
    onBack: () -> Unit,
    startWay: String? = null,
    reminders: com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings? = null,
    onReminders: (com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings) -> Unit = {}
) {
    var wayId by rememberSaveable { mutableStateOf(startWay) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var who by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var thanks by rememberSaveable { mutableIntStateOf(0) }
    var stopped by rememberSaveable { mutableStateOf(false) }
    var planted by rememberSaveable { mutableStateOf<String?>(null) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var list by remember { mutableStateOf(garden.all()) }
    val way = wayId?.let(PrayerWays::byId)
    fun leave() { wayId = null; at = 0; who = ""; typed = ""; thanks = 0; stopped = false; finished = false; planted = null }
    BackHandler(enabled = way != null) { leave() }

    fun advance(w: PrayerWay) {
        val step = w.steps[at]
        if (step is PrayStep.Write) {
            if (PrayerCare.needsHelp(typed)) { stopped = true; typed = ""; return }
            if (step.who) who = typed.trim()
            if (w.id == "thanks" && typed.isNotBlank()) thanks++
            typed = ""
        }
        if (at < w.steps.lastIndex) at++ else {
            val title = if (who.isNotBlank()) "For $who" else w.name
            planted = garden.add(title, w.name).id
            list = garden.all()
            finished = true
        }
    }

    // The morning comes as the prayer goes on.
    val dawn = when {
        finished -> 1f
        way == null -> .12f
        else -> .12f + .75f * at / maxOf(1, way.steps.size)
    }
    val scene = remember(dawn, list, thanks) { LakeScene(dawn, flowers(list), thanks) }
    SceneAndSheet(scene, way?.name ?: "Pray a short way", { if (way == null) onBack() else leave() }, sheetKey = "${wayId}_${at}_${finished}_$stopped") {
        val c = MM.colors
        when {
            way == null -> {
                Text("No internet or companion needed. Nothing you type here is kept.", style = MM.type.secondary, color = c.inkSecondary)
                PrayerWays.all.forEach { w ->
                    Column(Modifier.fillMaxWidth().clip(MM.radius.sheet).background(c.surfaceRaised).clickable(role = Role.Button) { wayId = w.id }
                        .heightIn(min = MM.space.xxl * 1.5f).padding(MM.space.m).testTag("way_${w.id}")) {
                        Text(w.name, style = MM.type.bodyStrong, color = c.ink)
                        Text("${w.line} · ${w.time}", style = MM.type.caption, color = c.inkSecondary)
                    }
                }
                SecondaryButton("Prayers you’ve prayed", onGarden, Modifier.fillMaxWidth())
                reminders?.let { PrayerTimeChips(it, onReminders) }
            }
            stopped -> {
                Text(PrayerCare.MESSAGE, style = MM.type.body, color = c.ink)
                PrimaryButton("Close", ::leave)
            }
            finished -> {
                Text("Amen.", style = MM.type.title, color = c.ink)
                if (planted != null) {
                    Text("A flower for this is in your garden. Only its name is kept.", style = MM.type.secondary, color = c.inkSecondary)
                    SecondaryButton("Don’t keep it", { planted?.let(garden::remove); list = garden.all(); planted = null })
                }
                reminders?.let { PrayerTimeChips(it, onReminders) }
                PrimaryButton("Done", ::leave)
                SecondaryButton("Prayers you’ve prayed", onGarden)
            }
            else -> {
                if (way.steps.size > 1) Text("${at + 1} of ${way.steps.size}", style = MM.type.caption, color = c.inkMuted)
                WayStep(way.steps[at], who, typed, { typed = it.take(600) }, loadPassage, onRead, next = { advance(way) }, last = at == way.steps.lastIndex)
                if (at > 0) SecondaryButton("Back a step", { at--; typed = "" })
            }
        }
    }
}

@Composable
private fun WayStep(
    step: PrayStep, who: String, typed: String, onType: (String) -> Unit,
    loadPassage: suspend (ScriptureReference) -> Passage?, onRead: (ScriptureReference) -> Unit,
    next: () -> Unit, last: Boolean
) {
    val c = MM.colors
    val label = if (last) "Amen" else "Next"
    fun fill(t: String) = PrayerWays.fill(t, who)
    @Composable fun ask(t: String) { if (t.isNotBlank()) Text(fill(t), style = MM.type.secondary, color = c.inkSecondary) }
    when (step) {
        is PrayStep.Say -> {
            Text(fill(step.words), style = MM.type.title, color = c.ink)
            ask(step.ask)
            PrimaryButton(label, next, Modifier.fillMaxWidth().testTag("way_next"))
        }
        is PrayStep.Write -> {
            ask(step.ask)
            OutlinedTextField(typed, onType, label = { Text(step.label) }, placeholder = { Text(step.placeholder) }, modifier = Modifier.fillMaxWidth().testTag("way_write"))
            PrimaryButton(label, next, Modifier.fillMaxWidth().testTag("way_next"))
        }
        is PrayStep.Passage -> {
            val reference = remember(step.reference) { ScriptureReferenceParser.parse(step.reference) }
            var passage by remember(step.reference) { mutableStateOf<Passage?>(null) }
            LaunchedEffect(step.reference) { passage = reference?.let { loadPassage(it) } }
            passage?.let { Text(it.text, style = MM.type.body, color = c.ink) }
            Text(listOfNotNull(step.reference, passage?.attribution).joinToString(" · "), style = MM.type.caption, color = c.inkMuted)
            ask(step.ask)
            if (passage == null) reference?.let { r -> SecondaryButton("Read it in the Bible", { onRead(r) }) }
            PrimaryButton(label, next, Modifier.fillMaxWidth().testTag("way_next"))
        }
        is PrayStep.Hold -> {
            ask(step.ask)
            HoldButton(step.label, next)
        }
        is PrayStep.Breathe -> {
            val still = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion.current ?: MM.motion.reduced
            var elapsed by remember { mutableIntStateOf(0) }
            if (!still) LaunchedEffect(Unit) {
                val first = androidx.compose.runtime.withFrameMillis { it }
                while (true) androidx.compose.runtime.withFrameMillis { elapsed = (it - first).toInt() }
            }
            val line = if (still) "${step.breatheIn} ${step.breatheOut}" else if (elapsed % 10_000 < 5_000) step.breatheIn else step.breatheOut
            Text(line, style = MM.type.title, color = c.ink)
            ask(step.ask)
            PrimaryButton(label, next, Modifier.fillMaxWidth().testTag("way_next"))
        }
        is PrayStep.Quiet -> {
            ask(step.ask)
            PrimaryButton(label, next, Modifier.fillMaxWidth().testTag("way_next"))
        }
    }
}

/** Press and hold. A screen reader's double tap does it at once. */
@Composable
private fun HoldButton(label: String, onDone: () -> Unit) {
    val c = MM.colors
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val done by rememberUpdatedState(onDone)
    Box(
        Modifier.fillMaxWidth().heightIn(min = MM.space.xxl * 1.75f).clip(MM.radius.sheet).background(c.accentWash)
            .drawBehind { drawRect(c.accent.copy(alpha = .35f), size = Size(size.width * progress.value, size.height)) }
            .pointerInput(label) {
                detectTapGestures(onPress = {
                    val hold = scope.launch { progress.animateTo(1f, tween(1100, easing = LinearEasing)); done() }
                    tryAwaitRelease()
                    hold.cancel()
                    scope.launch { progress.snapTo(0f) }
                })
            }
            .semantics { role = Role.Button; onClick(label) { done(); true } }
            .testTag("way_hold"),
        contentAlignment = Alignment.Center
    ) { Text(label, style = MM.type.bodyStrong, color = c.ink) }
}

/** The prayers a person has prayed, each a flower; an answered one turns gold. No days are counted. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerGardenScreen(garden: PrayerGarden, onWays: () -> Unit, onTestimony: () -> Unit, onBack: () -> Unit, onLookBack: () -> Unit = {}) {
    var list by remember { mutableStateOf(garden.all()) }
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var how by rememberSaveable { mutableStateOf("") }
    val scene = remember(list) { LakeScene(.9f, flowers(list)) }
    fun pick(id: String?) { open = id; how = "" }
    val chosen = list.firstOrNull { it.id == open }
    SceneAndSheet(scene, "Prayers you’ve prayed", { if (open != null) pick(null) else onBack() }, sheetKey = open ?: "all", onTap = { pick(it.id) }) {
        val c = MM.colors
        fun day(at: Long) = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(at))
        if (chosen != null) {
            Text(chosen.title, style = MM.type.title, color = c.ink)
            Text("${chosen.way} · ${day(chosen.at)}", style = MM.type.caption, color = c.inkMuted)
            if (chosen.answered) {
                Text(chosen.answer.orEmpty().ifBlank { "Answered." }, style = MM.type.body, color = c.ink)
                SecondaryButton("Write it as a testimony", onTestimony)
            } else {
                OutlinedTextField(how, { how = it.take(400) }, label = { Text("Is there any news?") }, modifier = Modifier.fillMaxWidth().testTag("garden_news"))
                PrimaryButton("It was answered", { garden.answer(chosen.id, how); list = garden.all() })
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                SecondaryButton("All prayers", { pick(null) })
                SecondaryButton("Remove", { garden.remove(chosen.id); list = garden.all(); pick(null) })
            }
        } else {
            if (list.isEmpty()) Text("Nothing here yet. A flower comes up each time you pray.", style = MM.type.body, color = c.inkSecondary)
            list.forEach { p ->
                Column(Modifier.fillMaxWidth().clip(MM.radius.sheet).background(c.surfaceRaised).clickable(role = Role.Button) { pick(p.id) }
                    .padding(MM.space.m).testTag("prayed_${p.id}")) {
                    Text(p.title, style = MM.type.bodyStrong, color = c.ink)
                    Text("${p.way} · ${day(p.at)}" + if (p.answered) " · answered" else "", style = MM.type.caption, color = c.inkSecondary)
                }
            }
            PrimaryButton("Pray now", onWays, Modifier.fillMaxWidth())
            SecondaryButton("Look back", onLookBack, Modifier.fillMaxWidth())
        }
    }
}
