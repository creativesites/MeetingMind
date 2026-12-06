package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.KanbanBoardData
import com.craftflowtechnologies.meetingmind.core.work.KanbanCard
import com.craftflowtechnologies.meetingmind.core.work.KanbanColumnType
import com.craftflowtechnologies.meetingmind.core.work.Pulse
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** Three columns (To do, In progress, Done) side by side; the row scrolls sideways on a narrow screen. */
@Composable
fun KanbanBoard(
    boardData: KanbanBoardData,
    onMoveCard: (KanbanCard, KanbanColumnType) -> Unit,
    onCardClick: (KanbanCard) -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.s),
        horizontalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        item {
            KanbanColumn(KanbanColumnType.TO_DO, boardData.toDo, onMoveCard, onCardClick)
        }
        item {
            KanbanColumn(KanbanColumnType.IN_PROGRESS, boardData.inProgress, onMoveCard, onCardClick)
        }
        item {
            KanbanColumn(KanbanColumnType.DONE, boardData.done, onMoveCard, onCardClick)
        }
    }
}

@Composable
private fun KanbanColumn(
    type: KanbanColumnType,
    cards: List<KanbanCard>,
    onMoveCard: (KanbanCard, KanbanColumnType) -> Unit,
    onCardClick: (KanbanCard) -> Unit
) {
    val colors = MM.colors
    Column(
        modifier = Modifier
            .width(KanbanColumnWidth)
            .background(colors.surfaceSunk, MM.radius.card)
            .border(MMSize.hairline, colors.lineSoft, MM.radius.card)
            .padding(MM.space.m)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = MM.space.s),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = type.label, style = MM.type.bodyStrong, color = colors.ink)
            Box(
                modifier = Modifier
                    .background(colors.track, MM.radius.pill)
                    .padding(horizontal = MM.space.s, vertical = MM.space.xs / 2)
            ) {
                Text(text = "${cards.size}", style = MM.type.caption, color = colors.inkSecondary)
            }
        }

        if (cards.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().height(KanbanEmptyHeight),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No items", style = MM.type.caption, color = colors.inkMuted)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                cards.forEach { card ->
                    KanbanCardItem(
                        card = card,
                        currentColumn = type,
                        onMoveCard = onMoveCard,
                        onClick = { onCardClick(card) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KanbanCardItem(
    card: KanbanCard,
    currentColumn: KanbanColumnType,
    onMoveCard: (KanbanCard, KanbanColumnType) -> Unit,
    onClick: () -> Unit
) {
    val colors = MM.colors
    var menuOpen by remember { mutableStateOf(false) }
    val overdue = card.isOverdue(System.currentTimeMillis())

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface, MM.radius.small)
            .border(MMSize.hairline, colors.line, MM.radius.small)
            .clickable(onClick = onClick)
            .padding(start = MM.space.m, top = MM.space.s, bottom = MM.space.s, end = MM.space.xs)
            .testTag("kanban_card_${card.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = card.title,
                    style = MM.type.bodyStrong,
                    color = colors.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(top = MM.space.xs)
                )
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(MMSize.minTouch)) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Move ${card.title}",
                            tint = colors.inkMuted,
                            modifier = Modifier.size(MMSize.iconSmall)
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = colors.surfaceRaised,
                        shape = MM.radius.card
                    ) {
                        KanbanColumnType.entries.filter { it != currentColumn }.forEach { targetCol ->
                            DropdownMenuItem(
                                text = { Text("Move to ${targetCol.label}", style = MM.type.body, color = colors.ink) },
                                onClick = {
                                    menuOpen = false
                                    onMoveCard(card, targetCol)
                                },
                                modifier = Modifier.height(MMSize.minTouch)
                            )
                        }
                    }
                }
            }

            // Counterparty, due date and severity share one meta line; it wraps only when it must.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MM.space.s),
                verticalAlignment = Alignment.CenterVertically
            ) {
                card.counterpartyName?.let { name ->
                    Text(text = name, style = MM.type.caption, color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                card.dueAt?.let { due ->
                    Text(
                        text = Pulse.shortDate(due),
                        style = MM.type.caption,
                        color = if (overdue) colors.danger else colors.inkMuted,
                        maxLines = 1
                    )
                }
                card.severity?.let { sev ->
                    Text(
                        text = sev,
                        style = MM.type.caption.copy(fontWeight = FontWeight.Bold),
                        color = if (sev == "HIGH") colors.danger else colors.accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

private val KanbanColumnWidth = 280.dp
private val KanbanEmptyHeight = 90.dp
