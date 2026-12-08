package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.work.TidyGroup
import com.craftflowtechnologies.meetingmind.ai.work.TidyPlan
import com.craftflowtechnologies.meetingmind.core.agent.AppliedChangeSet
import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * The Tidy review sheet (design/work-agents/Tidy.dc.html). Gathers the plan, groups the changes with
 * their sources, and applies only the ticked ones on a tap. Free users see the count and two examples,
 * with the upgrade prompt in place of the list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TidySheet(
    projectId: String,
    projectName: String,
    fullAccess: Boolean,
    viewModel: WorkViewModel,
    onOpenPaywall: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var plan by remember { mutableStateOf<TidyPlan?>(null) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var applied by remember { mutableStateOf<AppliedChangeSet?>(null) }
    var undone by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(projectId, fullAccess) {
        val p = viewModel.tidier.plan(projectId, fullAccess)
        plan = p
        selected = p?.set?.changes?.map { it.id }?.toSet() ?: emptySet()
        loaded = true
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MM.colors.surfaceRaised, shape = MM.radius.sheet) {
        Column(
            Modifier.navigationBarsPadding().padding(horizontal = MM.space.l).padding(bottom = MM.space.l).testTag("tidy_sheet"),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            val p = plan
            val done = applied
            when {
                done != null -> DoneBlock(done, undone, onUndo = {
                    scope.launch { done.undoAll(); undone = true }
                }, onClose = onDismiss)
                !loaded -> Text("Reading $projectName…", style = MM.type.body, color = MM.colors.inkSecondary)
                p == null -> Text("This project is no longer in the app.", style = MM.type.body, color = MM.colors.inkSecondary)
                !fullAccess -> FreeBlock(projectName, p, onOpenPaywall)
                p.count == 0 -> Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    Text("$projectName is tidy", style = MM.type.heading, color = MM.colors.ink)
                    Text("Nothing needs changing right now.", style = MM.type.body, color = MM.colors.inkSecondary)
                    TextButton(onClick = onDismiss) { Text("Done") }
                }
                else -> ReviewBlock(
                    projectName = projectName,
                    plan = p,
                    selected = selected,
                    busy = busy,
                    onToggle = { id -> selected = if (id in selected) selected - id else selected + id },
                    onApply = {
                        busy = true
                        scope.launch {
                            applied = viewModel.changeApplier.apply(p.set, selected)
                            busy = false
                        }
                    },
                    onNotNow = onDismiss
                )
            }
        }
    }
}

@Composable
private fun ReviewBlock(
    projectName: String,
    plan: TidyPlan,
    selected: Set<String>,
    busy: Boolean,
    onToggle: (String) -> Unit,
    onApply: () -> Unit,
    onNotNow: () -> Unit
) {
    val n = plan.set.changes.count { it.id in selected }
    Text("${plan.count} ${if (plan.count == 1) "thing" else "things"} to tidy", style = MM.type.heading, color = MM.colors.ink)
    Text(
        "Each one shows where it came from. Untick anything you disagree with.",
        style = MM.type.secondary, color = MM.colors.inkSecondary
    )
    if (plan.confidential) {
        Text(
            "$projectName stays on your phone, so only the checks that run here were used.",
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
    }
    Column(Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
        TidyGroup.group(plan.set.changes).forEach { (group, changes) ->
            Text(group.label, style = MM.type.overline, color = MM.colors.inkMuted, modifier = Modifier.padding(top = MM.space.s))
            changes.forEach { c ->
                ChangeRow(c, checked = c.id in selected) { onToggle(c.id) }
            }
        }
    }
    Row(Modifier.fillMaxWidth().padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Button(
            onClick = onApply,
            enabled = n > 0 && !busy,
            modifier = Modifier.weight(1f).testTag("tidy_apply"),
            colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk)
        ) {
            Text(if (n == 0) "Nothing to apply" else "Apply $n ${if (n == 1) "change" else "changes"}")
        }
        TextButton(onClick = onNotNow) { Text("Not now") }
    }
}

@Composable
private fun ChangeRow(change: Change, checked: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Checkbox(checked = checked, onCheckedChange = { onToggle() })
        Column(Modifier.weight(1f).padding(top = MM.space.s)) {
            Text(change.label, style = MM.type.bodyStrong, color = MM.colors.ink)
            Text(change.source.label, style = MM.type.secondary, color = MM.colors.accent)
        }
    }
}

@Composable
private fun DoneBlock(applied: AppliedChangeSet, undone: Boolean, onUndo: () -> Unit, onClose: () -> Unit) {
    if (undone) {
        Text("Put back. Nothing changed.", style = MM.type.heading, color = MM.colors.ink)
    } else {
        val count = applied.applied.size
        Text("$count ${if (count == 1) "change" else "changes"} applied.", style = MM.type.heading, color = MM.colors.ink)
        Text(
            "Everything is on the timeline as “By Zuri”." +
                (if (applied.skipped.isEmpty()) "" else " ${applied.skipped.size} could not be applied because they had changed."),
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
    }
    Row(Modifier.fillMaxWidth().padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        if (!undone) TextButton(onClick = onUndo, modifier = Modifier.testTag("tidy_undo")) { Text("Undo all") }
        Spacer(Modifier.width(MM.space.xs))
        TextButton(onClick = onClose) { Text("Done") }
    }
}

/** Free: the count, two examples that cannot be applied, and the paywall entry. */
@Composable
private fun FreeBlock(projectName: String, plan: TidyPlan, onOpenPaywall: () -> Unit) {
    val free = plan.freeView()
    if (free.count == 0) {
        Text("$projectName is tidy", style = MM.type.heading, color = MM.colors.ink)
        Text("Nothing needs changing right now.", style = MM.type.body, color = MM.colors.inkSecondary)
    } else {
        Text("${free.count} ${if (free.count == 1) "thing" else "things"} to tidy", style = MM.type.heading, color = MM.colors.ink)
        Text(
            "Here are two of them. Tidy applies them all with one tap, with the source for each.",
            style = MM.type.secondary, color = MM.colors.inkSecondary
        )
        free.examples.forEach { c ->
            Column(Modifier.fillMaxWidth().padding(top = MM.space.xs)) {
                Text(c.label, style = MM.type.bodyStrong, color = MM.colors.ink)
                Text(c.source.label, style = MM.type.secondary, color = MM.colors.accent)
            }
        }
        Button(
            onClick = onOpenPaywall,
            modifier = Modifier.fillMaxWidth().padding(top = MM.space.s).testTag("tidy_paywall"),
            colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk)
        ) { Text("See plans") }
    }
}
