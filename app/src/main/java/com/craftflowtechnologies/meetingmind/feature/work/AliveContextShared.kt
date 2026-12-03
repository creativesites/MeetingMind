package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.work.WorkTask
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveAvatar
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipRow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSegmented
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.WarmSkyBackdrop
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInitials
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.feature.work.alive.warmSkyInk
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors

/*
 * Work, alive: the parts the three context pages share (a person, a project, an organisation). The page itself, its
 * state and its overlays are ContextScreen.kt; these are the pieces it is drawn with.
 */

/** A round task tick in a 44 dp touch target. Filled green when done; [color] is the ring when not. */
@Composable
internal fun AliveTick(done: Boolean, color: Color, label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (done) MM.colors.success else Color.Transparent)
                .border(2.dp, if (done) MM.colors.success else color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (done) Icon(Icons.Filled.Check, null, tint = MM.colors.onInk, modifier = Modifier.size(15.dp))
        }
    }
}

/** The due label of a task or item, and whether it is overdue (only while open). */
internal fun dueMeta(dueAt: Long?, open: Boolean): Pair<String?, Boolean> {
    val due = dueLabel(dueAt, open) ?: return null to false
    return due.first to due.second
}

/** One open task: a tick to complete it, its words, a meta line, and an optional action on the right. */
@Composable
internal fun AliveTaskRow(
    t: WorkTask,
    meta: String?,
    metaOverdue: Boolean,
    tickColor: Color,
    onToggle: () -> Unit,
    onOpen: (() -> Unit)? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        AliveTick(t.done, tickColor, (if (t.done) "Mark not done: " else "Mark done: ") + t.title, onToggle)
        Column(
            Modifier
                .weight(1f)
                .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
                .padding(horizontal = 4.dp, vertical = 6.dp)
        ) {
            Text(
                t.title,
                color = if (t.done) MM.colors.inkMuted else MM.colors.ink,
                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
                textDecoration = if (t.done) TextDecoration.LineThrough else null,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            if (!meta.isNullOrBlank()) Text(
                meta,
                color = if (metaOverdue) MM.colors.danger else MM.colors.inkMuted,
                fontSize = 12.5.sp,
                fontWeight = if (metaOverdue) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        action?.invoke()
    }
}

/** A row for an item (a decision, a question, a change): its words and a meta line; the row opens its source. */
@Composable
internal fun AliveItemRow(title: String, meta: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 8.dp)) {
        Text(title, color = MM.colors.ink, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        if (!meta.isNullOrBlank()) Text(meta, color = MM.colors.inkMuted, fontSize = 12.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A card for one list on a page: a coloured uppercase label with its count, then the rows. */
@Composable
internal fun AliveBlock(label: String, color: Color, count: Int?, content: @Composable ColumnScope.() -> Unit) {
    AliveCard(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 12.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        AliveLabel(label, color = color, trailing = count?.toString())
        Column(Modifier.fillMaxWidth().padding(top = 6.dp), content = content)
    }
}

/** An empty line: says what will appear there. */
@Composable
internal fun AliveNone(text: String) {
    Text(text, color = MM.colors.inkSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp))
}

/** The page's tabs: the first three as a segmented control; any more as a row of chips under it. */
@Composable
internal fun AliveTabBar(tabs: List<ContextTab>, selected: ContextTab, onSelect: (ContextTab) -> Unit) {
    val primary = tabs.take(3)
    val more = tabs.drop(3)
    AliveSegmented(
        labels = primary.map { it.label },
        selected = primary.indexOf(selected),
        onSelect = { i -> primary.getOrNull(i)?.let(onSelect) },
        modifier = Modifier.padding(horizontal = 16.dp)
    )
    if (more.isNotEmpty()) {
        AliveChipRow(Modifier.padding(top = 8.dp)) {
            more.forEach { t ->
                AliveChip(
                    t.label,
                    onClick = { onSelect(t) },
                    tone = if (t == selected) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL
                )
            }
        }
    }
}

/**
 * The warm sky hero, for a project and an organisation. [topBar] sits at the top; [building] (a project's floors) sits
 * at the bottom right; the identity sits on the left. [pill] is a status with its dot colour. [detail] is a line that
 * opens the details; its flag is true when something is still to be added, which makes it bold.
 */
@Composable
internal fun AliveSkyHero(
    topBar: @Composable () -> Unit,
    eyebrow: String,
    title: String,
    pill: Pair<String, Color>?,
    summary: String?,
    detail: Pair<String, Boolean>?,
    onDetail: () -> Unit,
    building: (@Composable () -> Unit)? = null,
    footer: (@Composable () -> Unit)? = null
) {
    val ink = warmSkyInk()
    Box(Modifier.fillMaxWidth().height(330.dp)) {
        WarmSkyBackdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            topBar()
            Row(Modifier.fillMaxWidth().weight(1f).padding(top = 8.dp)) {
                Column(Modifier.weight(1f).padding(start = 20.dp, end = 8.dp)) {
                    AliveEyebrow(eyebrow, color = ink)
                    AliveTitle(title, color = ink, size = 30, modifier = Modifier.padding(top = 4.dp))
                    if (pill != null) {
                        Row(
                            Modifier
                                .padding(top = 10.dp)
                                .clip(CircleShape)
                                .background(WorkAliveColors.OnScene.copy(alpha = 0.86f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(pill.second))
                            Text(pill.first, color = WorkAliveColors.ProjectSkyInk, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    if (!summary.isNullOrBlank()) Text(
                        summary, color = ink.copy(alpha = 0.9f), fontSize = 13.sp, lineHeight = 19.sp,
                        fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 10.dp)
                    )
                    if (detail != null) Text(
                        detail.first,
                        color = if (detail.second) ink else ink.copy(alpha = 0.8f),
                        fontSize = 12.5.sp, fontWeight = if (detail.second) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp).clickable(onClick = onDetail)
                    )
                    if (footer != null) Box(Modifier.padding(top = 10.dp)) { footer() }
                }
                if (building != null) Box(Modifier.align(Alignment.Bottom).padding(end = 26.dp)) { building() }
            }
        }
    }
}

/** A soft warm hero, for a person: a warm wash, the avatar and identity in the middle, round actions under them. */
@Composable
internal fun AliveSoftHero(
    topBar: @Composable () -> Unit,
    avatar: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    actions: @Composable RowScope.() -> Unit
) {
    val top = if (MM.colors.isDark) WorkAliveColors.ProjectSkyBottomNight else WorkAliveColors.ProjectSkyTop
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(top, MM.colors.background)))
            .statusBarsPadding()
            .padding(bottom = 22.dp)
    ) {
        topBar()
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            avatar()
            content()
        }
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            actions()
        }
    }
}

/** A round action under a soft hero: a tinted disc with its icon, and a label. The whole column is the target. */
@Composable
internal fun AliveRoundAction(label: String, icon: ImageVector, onClick: () -> Unit) {
    Column(
        Modifier.widthIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.size(50.dp).clip(CircleShape).background(aliveWash(MM.colors.accent)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = aliveInk(MM.colors.accent), modifier = Modifier.size(22.dp))
        }
        Text(label, color = MM.colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
    }
}

/** A person's face on a faces row: initials on a soft disc, then the first name. */
@Composable
internal fun AliveFace(name: String, onClick: () -> Unit) {
    Column(Modifier.widthIn(min = 60.dp).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        AliveAvatar(aliveInitials(name), MM.colors.accent, size = 48.dp)
        Text(
            name.trim().substringBefore(' '), color = MM.colors.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/** A row of a list card: the words and a detail line, with an optional trailing action. */
@Composable
internal fun AliveTextRow(title: String, detail: String?, onClick: (() -> Unit)?, trailing: (@Composable () -> Unit)? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MM.colors.ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!detail.isNullOrBlank()) Text(detail, color = MM.colors.inkMuted, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
        }
        trailing?.invoke()
    }
}
