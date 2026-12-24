package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.Member
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.shareSpace
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.ui.theme.IslandPaint
import com.craftflowtechnologies.meetingmind.ui.theme.LocalIslandColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** What Home needs of the chat: the last few messages, and the way in. An [onOpen] idea only fills the box. */
class HomeTalk(
    val messages: List<ChatMessage>,
    val myUid: String?,
    val unread: Int,
    val onOpen: (idea: String?) -> Unit
)

/** "3 new things", with the faces behind them and one gold button. */
@Composable
internal fun NewThingsTile(circle: Circle, count: Int, faces: List<Member>, myUid: String?, onCatchUp: () -> Unit) {
    val island = LocalIslandColors.current ?: return
    Row(
        Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.surface).clickable(onClick = onCatchUp).padding(14.dp).testTag("new_tile"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy((-14).dp)) {
            faces.filter { it.uid != myUid }.take(3).forEach { m -> MemberAvatar(circle.id, m.uid, m.displayName, m.avatarVersion, size = 40.dp) }
        }
        Column(Modifier.weight(1f)) {
            Text(if (count == 1) "1 new thing" else "$count new things", style = MM.type.heading, color = MM.colors.ink)
            Text("One at a time.", style = MM.type.caption, color = MM.colors.inkSecondary)
        }
        Box(Modifier.clip(MM.radius.pill).background(island.key).padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text("Catch up", style = MM.type.bodyStrong, color = island.onKey)
        }
    }
}

private fun said(m: ChatMessage): String = when (m.kind) {
    MessageKind.Image -> m.text.ifBlank { "Sent a photo" }
    MessageKind.Video -> m.text.ifBlank { "Sent a video" }
    MessageKind.Voice -> "Sent a voice message"
    MessageKind.Poll -> "Poll: ${m.text}"
    MessageKind.Chain -> "Prayer chain: ${m.text}"
    else -> m.text
}

/** The end of the conversation, right on Home. */
@Composable
internal fun TalkTile(circle: Circle, members: List<Member>, talk: HomeTalk) {
    val island = LocalIslandColors.current ?: return
    val last = remember(talk.messages) { talk.messages.filter { !it.deleted }.takeLast(3) }
    val ideas = remember(talk.messages) { replyIdeas(talk.messages, talk.myUid, circle.shareSpace) }
    Column(
        Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.surface).padding(14.dp).testTag("talk_tile"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("In the chat", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.weight(1f))
            if (talk.unread > 0) Text("${talk.unread} new", style = MM.type.caption.copy(fontWeight = FontWeight.Bold), color = MM.colors.accent)
        }
        if (last.isEmpty()) Text("Nobody has said anything yet.", style = MM.type.secondary, color = MM.colors.inkSecondary)
        last.forEach { m ->
            val mine = m.authorUid == talk.myUid
            Row(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, if (mine) Alignment.End else Alignment.Start),
                verticalAlignment = Alignment.Bottom
            ) {
                if (!mine) MemberAvatar(circle.id, m.authorUid, m.authorName, members.firstOrNull { it.uid == m.authorUid }?.avatarVersion, size = 30.dp)
                Column(
                    Modifier.weight(1f, fill = false).clip(MM.radius.card).background(if (mine) island.mine else MM.colors.surfaceSunk)
                        .clickable(onClickLabel = "Open the chat") { talk.onOpen(null) }.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    if (!mine) Text(m.authorName.substringBefore(' '), style = MM.type.caption.copy(fontWeight = FontWeight.Bold), color = MM.colors.accent)
                    Text(said(m), style = MM.type.secondary, color = if (mine) island.onMine else MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ideas.forEach { idea -> VerbChip(idea, selected = false, onClick = { talk.onOpen(idea) }) }
        }
        Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(MM.radius.pill).background(MM.colors.surfaceSunk)
                .clickable(role = Role.Button, onClickLabel = "Open the chat") { talk.onOpen(null) }.padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) { Text("Say something…", style = MM.type.body, color = MM.colors.inkMuted) }
    }
}

/** Requests as candles on a shelf: tap one to light it, tap a lit one to read it. */
@Composable
internal fun CandleShelf(prayers: List<FeedPost>, canAsk: Boolean, actions: FeedActions, onAll: () -> Unit, onAsk: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.surface).padding(14.dp).testTag("candle_shelf"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionHeader("Hold in prayer", actionLabel = if (prayers.isNotEmpty()) "All requests" else null, onAction = onAll)
        if (prayers.isEmpty()) {
            Text("No open prayer requests right now.", style = MM.type.secondary, color = MM.colors.inkSecondary)
            if (canAsk) TextAction("Ask for prayer", onAsk)
            return@Column
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            prayers.take(3).forEach { fp ->
                val p = fp.post
                val who = if (p.anonymous) "Someone" else p.authorName?.substringBefore(' ') ?: "Member"
                Column(
                    Modifier.weight(1f).clip(MM.radius.small)
                        .clickable(role = Role.Button) { if (fp.prayedByMe) actions.onOpenThread(p) else actions.onPray(p) }
                        .semantics(mergeDescendants = true) { contentDescription = "${if (fp.prayedByMe) "Praying for" else "Light a candle for"} $who: ${p.body}" }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Candle(fp.prayedByMe)
                    Text(who, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1)
                    Text(p.body, style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(MM.radius.small).background(IslandPaint.Shelf))
        Text("Tap a candle to light it.", style = MM.type.caption, color = MM.colors.inkMuted)
    }
}

/** A tall wax candle; the flame sways when lit, and holds still with reduced motion. */
@Composable
private fun Candle(lit: Boolean) {
    val still = LocalCompanionReducedMotion.current == true || MM.motion.reduced
    val sway by if (lit && !still) rememberInfiniteTransition(label = "candle").animateFloat(
        -1f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "sway"
    ) else remember { mutableStateOf(0f) }
    Canvas(Modifier.size(width = 34.dp, height = 70.dp)) {
        val w = 14.dp.toPx()
        val top = 30.dp.toPx()
        drawRoundRect(IslandPaint.Wax, Offset((size.width - w) / 2, top), Size(w, size.height - top), CornerRadius(4.dp.toPx()))
        drawLine(IslandPaint.Wick, Offset(size.width / 2, top), Offset(size.width / 2, top - 4.dp.toPx()), strokeWidth = 2.dp.toPx())
        if (lit) {
            val c = Offset(size.width / 2 + sway * 1.5.dp.toPx(), 17.dp.toPx())
            drawCircle(IslandPaint.Halo, 16.dp.toPx(), c)
            drawOval(IslandPaint.Flame, Offset(c.x - 6.dp.toPx(), c.y - 11.dp.toPx()), Size(12.dp.toPx(), 20.dp.toPx()))
            drawOval(IslandPaint.FlameCore, Offset(c.x - 3.dp.toPx(), c.y - 3.dp.toPx()), Size(6.dp.toPx(), 10.dp.toPx()))
        }
    }
}
