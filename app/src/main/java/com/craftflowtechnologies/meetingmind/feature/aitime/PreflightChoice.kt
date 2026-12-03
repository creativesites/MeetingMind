package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.usage.ProcessingChoice
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/*
 * "How should we make your notes?" (design/ai-meter/Preflight.dc.html, approved 2026-12-02).
 * Shown before a long cloud job. Stateless [PreflightChoiceContent] for tests and previews; [PreflightChoice]
 * holds the selection and hands the decision back. The orb is a slot: the home's Glow orb is wired by the caller.
 */

/** Hosts the pre-flight. [durationMinutes] is the recording; [minutesLeft] is null when the service has not said. */
@Composable
fun PreflightChoice(
    durationMinutes: Long,
    minutesLeft: Long?,
    initial: ProcessingChoice,
    onConfirm: (ProcessingChoice, rememberForLongRecordings: Boolean) -> Unit,
    onSeePlans: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    orb: @Composable () -> Unit = { PlaceholderOrb(minutesLeft) }
) {
    var selected by remember(initial) { mutableStateOf(initial) }
    var remember by remember { mutableStateOf(false) }
    PreflightChoiceContent(
        durationMinutes = durationMinutes,
        minutesLeft = minutesLeft,
        selected = selected,
        onSelect = { selected = it },
        remember = remember,
        onRememberChange = { remember = it },
        onPrimary = { if (short(durationMinutes, minutesLeft) && selected == ProcessingChoice.CLOUD) onSeePlans() else onConfirm(selected, remember) },
        onBack = onBack,
        modifier = modifier,
        orb = orb
    )
}

/** Stateless layout. [onPrimary] is "Make my notes", or "See plans" when the cloud choice is short. */
@Composable
fun PreflightChoiceContent(
    durationMinutes: Long,
    minutesLeft: Long?,
    selected: ProcessingChoice,
    onSelect: (ProcessingChoice) -> Unit,
    remember: Boolean,
    onRememberChange: (Boolean) -> Unit,
    onPrimary: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    orb: @Composable () -> Unit = { PlaceholderOrb(minutesLeft) }
) {
    val c = MM.colors
    val sp = MM.space
    val isShort = short(durationMinutes, minutesLeft)
    val cloudPlans = selected == ProcessingChoice.CLOUD && isShort
    val more = if (minutesLeft == null) 0L else (durationMinutes - minutesLeft).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(c.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = sp.l, vertical = sp.s)
            .verticalScroll(rememberScrollState())
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(MMSize.minTouch)) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = c.ink,
                    modifier = Modifier.size(MMSize.icon)
                )
            }
            Text(
                "Recording saved · $durationMinutes min",
                style = MM.type.caption,
                color = c.inkSecondary
            )
        }
        Text(
            "How should we make your notes?",
            style = MM.type.title,
            color = c.ink,
            modifier = Modifier.padding(start = sp.s, top = sp.s)
        )

        // The orb card: the Glow orb in the caller's slot, what the job needs against what is left.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = sp.l)
                .clip(MM.radius.card)
                .background(c.surface)
                .border(MMSize.hairline, c.line, MM.radius.card)
                .padding(sp.l),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(sp.l)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(96.dp)) {
                Canvas(Modifier.fillMaxSize()) {
                    // The dotted ring: what a full cloud job would take.
                    drawCircle(
                        color = c.line,
                        radius = size.minDimension / 2 - 1.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
                    )
                }
                Box(Modifier.size(70.dp), contentAlignment = Alignment.Center) { orb() }
            }
            Column(Modifier.weight(1f)) {
                Text("This needs $durationMinutes min", style = MM.type.bodyStrong, color = c.ink)
                Text(
                    if (minutesLeft == null) "A full cloud job uses about $durationMinutes min of AI time."
                    else "You have $minutesLeft min of AI time. The dotted ring is what a full cloud job would take.",
                    style = MM.type.secondary,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(top = sp.xs)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(top = sp.l),
            verticalArrangement = Arrangement.spacedBy(sp.s)
        ) {
            val phoneMinutes = (durationMinutes / 4).coerceAtLeast(1)
            OptionCard(
                choice = ProcessingChoice.HYBRID,
                selected = selected == ProcessingChoice.HYBRID,
                onSelect = onSelect,
                title = ProcessingChoice.HYBRID.label,
                badge = "Best now",
                line = "Your phone turns speech into text for free. The cloud only writes the notes, so it barely touches your time.",
                cost = "Uses 2 asks · minutes untouched",
                costIsGood = true
            )
            OptionCard(
                choice = ProcessingChoice.PHONE,
                selected = selected == ProcessingChoice.PHONE,
                onSelect = onSelect,
                title = ProcessingChoice.PHONE.label,
                line = "Private and free. Takes about $phoneMinutes minutes and notes are a little simpler.",
                cost = "Free",
                costIsGood = true
            )
            OptionCard(
                choice = ProcessingChoice.CLOUD,
                selected = selected == ProcessingChoice.CLOUD,
                onSelect = onSelect,
                title = ProcessingChoice.CLOUD.label,
                line = if (minutesLeft == null) "Best speaker names and quotes."
                    else "Best speaker names and quotes. Needs $durationMinutes min; you have $minutesLeft.",
                cost = if (isShort) "Needs $more more min · See plans" else "Uses about $durationMinutes min",
                costIsGood = !isShort
            )
        }

        Spacer(Modifier.weight(1f).heightIn(min = sp.xl))
        PrimaryButton(
            text = if (cloudPlans) "See plans" else "Make my notes",
            onClick = onPrimary,
            modifier = Modifier.fillMaxWidth().padding(top = sp.l)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = MMSize.minTouch)
                .toggleable(value = remember, role = Role.Checkbox, onValueChange = onRememberChange)
                .padding(top = sp.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Checkbox(checked = remember, onCheckedChange = null)
            Spacer(Modifier.width(sp.s))
            Text("Always choose this for long recordings", style = MM.type.secondary, color = c.inkSecondary)
        }
    }
}

@Composable
private fun OptionCard(
    choice: ProcessingChoice,
    selected: Boolean,
    onSelect: (ProcessingChoice) -> Unit,
    title: String,
    line: String,
    cost: String,
    costIsGood: Boolean,
    badge: String? = null
) {
    val c = MM.colors
    val sp = MM.space
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.card)
            .background(c.surface)
            .border(if (selected) 2.dp else MMSize.hairline, if (selected) c.accent else c.line, MM.radius.card)
            .selectable(selected = selected, onClick = { onSelect(choice) }, role = Role.RadioButton)
            .padding(horizontal = sp.l, vertical = sp.m),
        verticalAlignment = Alignment.Top
    ) {
        // The radio dot.
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(22.dp)
                .border(2.dp, if (selected) c.accent else c.inkFaint, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) Box(Modifier.size(10.dp).clip(CircleShape).background(c.accent))
        }
        Spacer(Modifier.width(sp.m))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(sp.xs)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MM.type.bodyStrong, color = c.ink)
                if (badge != null) {
                    Spacer(Modifier.width(sp.s))
                    Text(
                        badge,
                        style = MM.type.caption,
                        color = c.accent,
                        modifier = Modifier.clip(MM.radius.small).background(c.accentWash).padding(horizontal = sp.s, vertical = 2.dp)
                    )
                }
            }
            Text(line, style = MM.type.secondary, color = c.inkSecondary)
            Text(cost, style = MM.type.secondary, color = if (costIsGood) c.success else c.warning)
        }
    }
}

/** The stand-in orb until the caller wires the real Glow orb: a plain disc with the minutes left. */
@Composable
private fun PlaceholderOrb(minutesLeft: Long?) {
    val c = MM.colors
    Box(
        modifier = Modifier.fillMaxSize().clip(CircleShape).background(c.accentWash),
        contentAlignment = Alignment.Center
    ) {
        Text(
            minutesLeft?.toString() ?: "",
            style = MM.type.bodyStrong,
            color = c.accent,
            textAlign = TextAlign.Center
        )
    }
}

private fun short(durationMinutes: Long, minutesLeft: Long?): Boolean =
    minutesLeft != null && durationMinutes > minutesLeft
