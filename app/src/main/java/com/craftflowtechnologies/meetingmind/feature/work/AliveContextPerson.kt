package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.database.ItemEntity
import com.craftflowtechnologies.meetingmind.core.ui.mm.citedAnnotatedString
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.ContextType
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.work.Pulse
import com.craftflowtechnologies.meetingmind.core.work.WorkPerson
import com.craftflowtechnologies.meetingmind.core.work.itemKind
import com.craftflowtechnologies.meetingmind.core.work.itemStatus
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveAvatar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveQuoteLine
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveZuriLine
import com.craftflowtechnologies.meetingmind.feature.work.alive.BalanceBeam
import com.craftflowtechnologies.meetingmind.feature.work.alive.MiniTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInitials
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import java.util.Locale

/*
 * Work, alive: a person's page and an organisation's. The soft hero with the ring that splits what is owed, the "Between
 * you" balance, Conversations, Projects and How Zuri knows; and for an organisation, its People and its History. The
 * page's state and overlays are ContextScreen.kt.
 */

/** The avatar in a ring split by what is owed: the accent for what you owe, the warm orange for what they owe. */
@Composable
private fun AliveRingAvatar(initials: String, youOwe: Int, theyOwe: Int) {
    val youColor = MM.colors.accent
    val theyColor = WorkAliveColors.KindTheyOwe
    val track = MM.colors.line
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(112.dp)) {
            val stroke = 6.dp.toPx()
            val inset = stroke / 2f
            val arc = Size(size.width - stroke, size.height - stroke)
            val origin = Offset(inset, inset)
            drawArc(track, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = origin, size = arc, style = Stroke(width = stroke))
            val total = (youOwe + theyOwe).coerceAtLeast(1)
            val youSweep = 360f * youOwe / total
            val theySweep = 360f * theyOwe / total
            if (youOwe > 0) drawArc(youColor, startAngle = -90f, sweepAngle = youSweep, useCenter = false, topLeft = origin, size = arc, style = Stroke(width = stroke, cap = StrokeCap.Round))
            if (theyOwe > 0) drawArc(theyColor, startAngle = -90f + youSweep, sweepAngle = theySweep, useCenter = false, topLeft = origin, size = arc, style = Stroke(width = stroke, cap = StrokeCap.Round))
        }
        AliveAvatar(initials, WorkAliveColors.KindTheyOwe, size = 88.dp)
    }
}

/** The person's hero: the ring and avatar, the name, the role and organisation, the meetings together, the reach, and the actions. */
@Composable
internal fun AlivePersonHero(
    topBar: @Composable () -> Unit,
    name: String,
    roleLine: String?,
    orgName: String?,
    onOrg: () -> Unit,
    meetingsLine: String,
    reach: String,
    reachNeedsSetting: Boolean,
    onReach: () -> Unit,
    youOwe: Int,
    theyOwe: Int,
    actions: @Composable RowScope.() -> Unit
) {
    AliveSoftHero(
        topBar = topBar,
        avatar = { AliveRingAvatar(aliveInitials(name.ifBlank { "?" }), youOwe, theyOwe) },
        content = {
            AliveTitle(name.ifBlank { "This person" }, size = 26, modifier = Modifier.padding(top = 12.dp))
            roleLine?.let { Text(it, color = MM.colors.inkMuted, fontSize = 13.5.sp, modifier = Modifier.padding(top = 4.dp)) }
            orgName?.let {
                Text(it, color = MM.colors.accent, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp).clickable(onClick = onOrg))
            }
            Text(meetingsLine, color = MM.colors.inkMuted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 6.dp))
            Text(
                reach,
                color = if (reachNeedsSetting) MM.colors.accent else MM.colors.inkMuted,
                fontSize = 12.5.sp, fontWeight = if (reachNeedsSetting) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 4.dp).clickable(onClick = onReach)
            )
        },
        actions = actions
    )
}

/** "Between you": the balance beam, then every open item both ways. Tick completes; Nudge is for theirs. */
@Composable
internal fun AlivePersonBetween(page: PageData, actions: PageActions) {
    val first = page.name.trim().substringBefore(' ').ifBlank { "They" }
    val open = page.tasks.filter { !it.done }
    val theirs = open.filter { it.waitingOn }
    val mine = open.filter { !it.waitingOn }
    val diff = theirs.size - mine.size
    val balance = when {
        diff > 0 -> "$first owes you more"
        diff < 0 -> "You owe $first more"
        else -> "Even"
    }
    AliveCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp), contentPadding = PaddingValues(16.dp)) {
        AliveLabel("Between you", trailing = balance)
        BalanceBeam(
            left = mine.size,
            right = theirs.size,
            leftColor = MM.colors.accent,
            rightColor = WorkAliveColors.KindTheyOwe,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            leftLabel = "You owe ${mine.size}",
            rightLabel = "$first owes ${theirs.size}"
        )
        if (open.isEmpty()) AliveNone("Nothing open either way.")
        Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            theirs.forEach { t ->
                val (due, overdue) = dueMeta(t.dueAt, !t.done)
                AliveTaskRow(
                    t,
                    meta = due,
                    metaOverdue = overdue,
                    tickColor = WorkAliveColors.KindTheyOwe,
                    onToggle = { actions.onToggle(t) },
                    onOpen = t.meetingId?.let { m -> { actions.onOpenMeeting(m, t.startMs) } },
                    action = { AliveRowAction("Nudge", onClick = { actions.onNudge(t) }) }
                )
            }
            mine.forEach { t ->
                val (due, overdue) = dueMeta(t.dueAt, !t.done)
                AliveTaskRow(
                    t,
                    meta = due,
                    metaOverdue = overdue,
                    tickColor = MM.colors.accent,
                    onToggle = { actions.onToggle(t) },
                    onOpen = t.meetingId?.let { m -> { actions.onOpenMeeting(m, t.startMs) } }
                )
            }
        }
    }
}

/** Conversations: each recording or note with this person, with its project's dot, its day, its title and a line from it. */
internal fun LazyListScope.alivePersonConversations(page: PageData, actions: PageActions) {
    val first = page.name.trim().substringBefore(' ').ifBlank { "them" }
    item(key = "pc-head") {
        AliveLabel("Conversations", modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), trailing = if (page.notes.isEmpty()) null else page.notes.size.toString())
    }
    if (page.notes.isEmpty()) item(key = "pc-empty") { AliveNone("Recordings and notes with $first will appear here.") }
    items(page.notes, key = { "pc-" + it.id }) { n -> AliveConversationCard(n) { actions.onOpenNote(n.id) } }
}

@Composable
private fun AliveConversationCard(note: Note, onClick: () -> Unit) {
    val dot = projectColor(note.notebookId ?: note.id)
    val quote = note.plainText.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() }?.take(200)
    AliveCard(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AliveDot(dot, size = 8.dp)
            Text(
                note.workflow.displayName + " · " + dayLabel(note.eventDate ?: note.createdAt),
                color = MM.colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 8.dp)
            )
        }
        Text(
            note.title.ifBlank { note.workflow.displayName },
            color = MM.colors.ink, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 6.dp)
        )
        if (quote != null) AliveQuoteLine(quote, dot, Modifier.padding(top = 8.dp))
    }
}

/** Projects: the projects this person's items are filed under (or an organisation's), each with a tower and its item count. */
internal fun LazyListScope.aliveProjectRows(page: PageData, actions: PageActions) {
    item(key = "pj-head") {
        AliveLabel("Projects", modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), trailing = if (page.projects.isEmpty()) null else page.projects.size.toString())
    }
    if (page.projects.isEmpty()) item(key = "pj-empty") { AliveNone("Nothing filed under a project yet.") }
    items(page.projects, key = { "pj-" + it.first }) { (pid, pname) ->
        val count = page.items.count { it.projectId == pid }
        AliveCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
            onClick = { actions.onOpenContext(ContextType.PROJECT, pid) },
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniTower(projectColor(pid), width = 34.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(pname, color = MM.colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (count == 0) "No items yet" else if (count == 1) "1 item" else "$count items",
                        color = MM.colors.inkMuted, fontSize = 12.5.sp, modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * How Zuri knows: what was decided or stated about this person, each with where it came from. Forget takes a fact off
 * the page (with Undo, on the page).
 */
internal fun LazyListScope.alivePersonKnows(page: PageData, actions: PageActions) {
    val first = page.name.trim().substringBefore(' ').ifBlank { "this person" }
    val facts: List<ItemEntity> = page.items
        .filter { it.itemKind != ItemKind.COMMITMENT && it.itemKind != ItemKind.QUESTION && !it.itemStatus.isEnd }
        .sortedByDescending { it.createdAt }
        .take(12)
    item(key = "hk-zuri") {
        AliveZuriLine(
            "I only know what was said in your recordings and notes. You can correct or remove any of it.",
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp)
        )
    }
    if (facts.isEmpty()) item(key = "hk-empty") { AliveNone("Nothing remembered about $first yet.") }
    items(facts, key = { "hk-" + it.id }) { f ->
        val meeting = page.meetings.firstOrNull { it.id == f.meetingId }
        val source = meeting?.let { "From " + it.title + " · " + Pulse.shortDate(it.at) } ?: "From your notes, " + dayLabel(f.createdAt).lowercase()
        AliveCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
            contentPadding = PaddingValues(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(f.text, color = MM.colors.ink, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text(source, color = MM.colors.inkMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { actions.onForgetFact(f) }
                        .semantics { contentDescription = "Forget: " + f.text },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Close, null, tint = MM.colors.inkMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

/** An organisation's people, each opening their own page. */
internal fun LazyListScope.aliveOrgPeople(page: PageData, actions: PageActions) {
    item(key = "op-head") {
        AliveLabel("People", modifier = Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), trailing = if (page.people.isEmpty()) null else page.people.size.toString())
    }
    if (page.people.isEmpty()) item(key = "op-empty") { AliveNone("No people are linked to this organisation yet.") }
    items(page.people, key = { "op-" + it.id }) { m: WorkPerson ->
        AliveCard(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
            onClick = { actions.onOpenContext(ContextType.PERSON, m.id) },
            contentPadding = PaddingValues(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AliveAvatar(aliveInitials(m.name), MM.colors.accent, size = 44.dp)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(m.name, color = MM.colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val line = listOfNotNull(m.role, m.lastSeenAt?.let { "last " + dayLabel(it).lowercase() }).joinToString(" · ")
                    if (line.isNotEmpty()) Text(line, color = MM.colors.inkMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

/**
 * An organisation's history: the counts, the monthly story (cited, a line opens the first item it cites), what matters
 * most, what is still open, and the recent changes.
 */
internal fun LazyListScope.aliveOrgHistory(page: PageData, actions: PageActions) {
    val history = page.story
    if (history != null) {
        val c = history.counts
        item(key = "oh-counts") {
            AliveCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp), contentPadding = PaddingValues(16.dp)) {
                AliveLabel("At a glance")
                Text(
                    listOf("${c.meetings} meetings", "${c.decisions} decisions", "${c.commitments} promises", "${c.questions} questions", "${c.risks} risks")
                        .joinToString("  ·  "),
                    color = MM.colors.inkSecondary, fontSize = 13.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
    val told = history?.months?.filter { !it.text.isNullOrBlank() }.orEmpty()
    if (told.isNotEmpty()) {
        item(key = "oh-story") {
            AliveLabel("The story", modifier = Modifier.padding(horizontal = 16.dp).padding(top = 14.dp))
        }
        items(told, key = { "st-" + it.month }) { m ->
            AliveCard(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 10.dp),
                onClick = { m.cites.firstOrNull()?.let { id -> actions.onOpenSource(SourceRef(itemId = id)) } },
                contentPadding = PaddingValues(16.dp)
            ) {
                Text(monthLabel(m.month), color = MM.colors.inkMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    citedAnnotatedString(m.text.orEmpty(), MM.colors.accent),
                    color = MM.colors.ink, fontSize = 14.5.sp, lineHeight = 22.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
    val important = history?.mostImportant.orEmpty()
    if (important.isNotEmpty()) item(key = "oh-important") {
        AliveBlock("Most important", WorkAliveColors.KindDecision, important.size) {
            important.forEach { i ->
                AliveItemRow(i.text, dayLabel(i.createdAt)) { actions.onOpenSource(SourceRef(itemId = i.id, meetingId = i.meetingId)) }
            }
        }
    }
    val open = history?.stillOpen.orEmpty().filter { i -> important.none { it.id == i.id } }
    if (open.isNotEmpty()) item(key = "oh-open") {
        AliveBlock("Still open", MM.colors.ink, open.size) {
            open.take(10).forEach { i ->
                AliveItemRow(i.text, dayLabel(i.createdAt)) { actions.onOpenSource(SourceRef(itemId = i.id, meetingId = i.meetingId)) }
            }
        }
    }
    val changes = page.state.timeline
    if (changes.isNotEmpty()) item(key = "oh-changes") {
        AliveBlock("Recent changes", WorkAliveColors.KindChange, changes.size) {
            changes.take(12).forEach { e ->
                AliveItemRow(e.text, Pulse.shortDate(e.at)) {
                    val itemId = e.itemId
                    if (itemId != null) actions.onOpenSource(SourceRef(itemId = itemId, meetingId = e.meetingId))
                    else e.meetingId?.let { actions.onOpenMeeting(it, null) }
                }
            }
        }
    }
}

private fun monthLabel(month: String): String = runCatching {
    java.time.YearMonth.parse(month).format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
}.getOrDefault(month)
