package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.DecisionStatus
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.ReactionKind
import com.craftflowtechnologies.meetingmind.core.circles2.WorkStatus
import com.craftflowtechnologies.meetingmind.core.circles2.shareSpace
import com.craftflowtechnologies.meetingmind.ui.theme.IslandPaint
import com.craftflowtechnologies.meetingmind.ui.theme.LocalIslandColors
import com.craftflowtechnologies.meetingmind.ui.theme.LocalMMColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.materialSchemeFor

/** The paper a kind of post is written on inside a circle (design/circles-world-v4). */
internal data class PostLook(val ground: Color, val ink: Color, val edge: Color, val tape: Boolean = false)

/** A study or free-form post that ends in a question mark is someone asking. */
internal fun isQuestion(post: Post): Boolean =
    (post.type == PostType.Study || post.type == PostType.Note) && post.body.trim().endsWith("?")

/** An action with nobody's name on it. */
internal fun isUnowned(post: Post): Boolean =
    post.type == PostType.Task && post.meta?.assigneeUid.isNullOrBlank() && post.meta?.assigneeName.isNullOrBlank()

/** Null keeps the island's plain card. */
internal fun postLook(post: Post): PostLook? = when {
    isQuestion(post) -> PostLook(IslandPaint.Teal, IslandPaint.White, IslandPaint.TealEdge)
    else -> when (post.type) {
        PostType.Prayer -> PostLook(IslandPaint.Plum, IslandPaint.White, IslandPaint.PlumEdge)
        PostType.Testimony, PostType.Achievement -> PostLook(IslandPaint.Sun, IslandPaint.SunInk, IslandPaint.SunEdge)
        PostType.Encouragement -> PostLook(IslandPaint.Rose, IslandPaint.RoseInk, IslandPaint.RoseEdge)
        PostType.Announcement -> PostLook(IslandPaint.Brick, IslandPaint.White, IslandPaint.BrickEdge)
        PostType.Devotional, PostType.Reading, PostType.Study -> PostLook(IslandPaint.Cream, IslandPaint.CreamInk, IslandPaint.CreamEdge)
        PostType.Blocker -> PostLook(IslandPaint.Chalk, IslandPaint.ChalkInk, IslandPaint.ChalkEdge, tape = true)
        PostType.Decision -> PostLook(IslandPaint.Indigo, IslandPaint.White, IslandPaint.IndigoEdge)
        else -> null
    }
}

/** [content] wears the post's own colours when it sits inside a circle; elsewhere nothing changes. */
@Composable
internal fun PostLookTheme(look: PostLook?, content: @Composable () -> Unit) {
    if (look == null || LocalIslandColors.current == null) return content()
    val darkGround = look.ground.luminance() < .4f
    val ink = look.ink
    val gold = if (darkGround) IslandPaint.GoldOnDark else IslandPaint.GoldOnLight
    val palette = MM.colors.copy(
        isDark = darkGround,
        background = look.ground, surface = look.ground, surfaceRaised = look.ground, canvas = look.ground,
        surfaceSunk = ink.copy(alpha = .10f), track = ink.copy(alpha = .12f),
        ink = ink, inkSecondary = ink.copy(alpha = .88f), inkMuted = ink.copy(alpha = .78f), inkFaint = ink.copy(alpha = .45f), onInk = look.ground,
        line = ink.copy(alpha = .18f), lineSoft = ink.copy(alpha = .13f), lineFaint = ink.copy(alpha = .09f),
        accent = if (darkGround) IslandPaint.GoldOnDark else ink, accentWash = ink.copy(alpha = .14f), onAccent = look.ground,
        gold = gold, goldInk = gold, goldWash = gold.copy(alpha = .18f),
        success = if (darkGround) IslandPaint.DoneOnDark else IslandPaint.DoneOnLight,
        danger = if (darkGround) IslandPaint.DangerOnDark else IslandPaint.DangerOnLight
    )
    CompositionLocalProvider(LocalMMColors provides palette) {
        MaterialTheme(colorScheme = materialSchemeFor(palette), typography = MaterialTheme.typography, content = content)
    }
}

/** The solid lower lip that makes a card sit on the page like a block on the island, with blocker tape on top. */
internal fun Modifier.postLip(look: PostLook, corner: androidx.compose.ui.unit.Dp) = drawBehind {
    val r = CornerRadius(corner.toPx())
    drawRoundRect(look.edge, topLeft = Offset(0f, 5.dp.toPx()), size = size, cornerRadius = r)
}

/** Diagonal red and gold tape; green once the blocker is cleared. */
@Composable
internal fun BlockerTape(cleared: Boolean) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 12.dp).drawBehind {
            if (cleared) drawRect(IslandPaint.TapeCleared) else {
                drawRect(IslandPaint.TapeRed)
                val step = 20.dp.toPx()
                var x = -size.height
                while (x < size.width) {
                    drawLine(IslandPaint.Sun, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = step * .4f)
                    x += step
                }
            }
        }
    )
}

/** The one thing to do about a post, as a wide button. */
internal data class MainAction(val label: String, val done: Boolean = false, val run: () -> Unit)

internal fun mainAction(item: FeedPost, circle: Circle, canModerate: Boolean, myUid: String?, actions: FeedActions): MainAction? {
    val post = item.post
    fun react(kind: ReactionKind, ask: String, said: String): MainAction? =
        if (kind !in circle.settings.reactions) null
        else MainAction(if (item.myReaction == kind) said else ask, item.myReaction == kind) { actions.onReact(post, kind) }
    val faith = circle.shareSpace == "faith"
    return when {
        post.type == PostType.Prayer && !post.answered ->
            MainAction(if (item.prayedByMe) "Your candle is lit" else "Light a candle", item.prayedByMe) { actions.onPray(post) }
        post.type == PostType.Prayer ->
            if (item.mine) MainAction("Tell the story") { actions.onTestimony(post) }
            else react(ReactionKind.Amen, "Say amen", "Amen, said")
        isQuestion(post) -> MainAction(if (post.counts.comments > 0) "Add an answer" else "Answer this") { actions.onOpenThread(post) }
        post.type == PostType.Decision && post.meta?.decisionStatus == DecisionStatus.Replaced -> null
        post.type == PostType.Decision || post.type == PostType.Brief -> react(ReactionKind.Ack, "Mark as seen", "Seen")
        post.type == PostType.Blocker && !post.isResolved ->
            if (item.mine || canModerate) MainAction("It’s cleared") { actions.onSetWorkStatus(post, WorkStatus.Done); actions.onMarkAnswered(post) }
            else MainAction("I can help") { actions.onOpenThread(post) }
        post.type == PostType.Task && !post.isResolved ->
            // An action nobody owns is there to be taken, even by the person who posted it.
            if (!isUnowned(post) && (item.mine || canModerate || (myUid != null && post.meta?.assigneeUid == myUid)))
                MainAction("Mark done") { actions.onSetWorkStatus(post, WorkStatus.Done); actions.onMarkAnswered(post) }
            else if (isUnowned(post)) MainAction("I’ll take it") { actions.onClaimTask(post) }
            else MainAction("I can help") { actions.onOpenThread(post) }
        post.type == PostType.Devotional || post.type == PostType.Reading || post.type == PostType.Study ->
            if (faith) react(ReactionKind.Amen, "Say amen", "Amen, said") else react(ReactionKind.Heart, "Say thanks", "Thanked")
        post.type == PostType.Testimony || post.type == PostType.Achievement || post.type == PostType.Encouragement ->
            react(ReactionKind.Celebrate, "Celebrate", "Celebrating")
        else -> null
    }
}

@Composable
internal fun MainKey(action: MainAction, modifier: Modifier = Modifier) {
    val island = LocalIslandColors.current ?: return
    // Gold on the deep papers; white on the gold and pink ones, where gold would vanish.
    val bright = MM.colors.surface.let { it.red > .9f && it.green > .7f }
    val face = if (action.done) MM.colors.ink.copy(alpha = .14f) else if (bright) IslandPaint.White else island.key
    val onFace = if (action.done) MM.colors.ink else island.onKey
    Box(
        modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MM.radius.pill).background(face)
            .clickable(role = Role.Button, onClick = action.run).testTag("post_main").padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(action.label, style = MM.type.bodyStrong, color = onFace, textAlign = TextAlign.Center)
    }
}

internal fun PostType.tileIcon(): ImageVector = when (this) {
    PostType.Prayer -> Icons.Rounded.LocalFireDepartment
    PostType.Testimony -> Icons.Rounded.WbSunny
    PostType.Achievement -> Icons.Rounded.EmojiEvents
    PostType.Devotional -> Icons.AutoMirrored.Rounded.MenuBook
    PostType.Study -> Icons.AutoMirrored.Rounded.HelpOutline
    PostType.Encouragement -> Icons.Rounded.Favorite
    PostType.Reading -> Icons.AutoMirrored.Rounded.MenuBook
    PostType.Announcement -> Icons.Rounded.Campaign
    PostType.Task -> Icons.Rounded.CheckCircle
    PostType.Decision -> Icons.Rounded.Gavel
    PostType.Brief -> Icons.Rounded.Summarize
    PostType.Standup -> Icons.Rounded.Assignment
    PostType.Blocker -> Icons.Rounded.Flag
    PostType.Note, PostType.Shared -> Icons.Rounded.Edit
}

private fun PostType.tileName(): String = when (this) {
    PostType.Prayer -> "Prayer"
    PostType.Achievement -> "Win"
    PostType.Study -> "Study"
    PostType.Reading -> "Reading"
    PostType.Task -> "Action"
    PostType.Brief -> "Brief"
    PostType.Standup -> "Status"
    PostType.Note -> "Anything"
    else -> label
}

/** The top of Updates inside a circle: one question, and the kinds of post to answer it with. */
@Composable
internal fun AskCard(circle: Circle, state: CircleHomeUiState, actions: FeedActions) {
    val me = state.me ?: return
    val question = when (circle.shareSpace) {
        "faith" -> "What’s on your heart?"
        "learning" -> "What are you stuck on, or proud of?"
        "work" -> "What does the team need to know?"
        else -> "What’s the news?"
    }
    val types = circle.settings.allowedTypes.filter { it.pickable && (!it.adminOnly || state.isAdmin) && it != PostType.Note }
    Column(Modifier.fillMaxWidth().clip(MM.radius.card).background(MM.colors.surface).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(MM.radius.pill)
                .clickable(onClickLabel = "Write a post") { actions.onStartPost(PostType.Note) }.testTag("ask_write"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MemberAvatar(circle.id, me.uid, me.displayName, me.avatarVersion, size = 44.dp)
            Text(question, style = MM.type.heading, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            types.forEach { type -> TypeTile(type.tileName(), type.tileIcon(), "ask_${type.wire}") { actions.onStartPost(type) } }
            TypeTile("Photo", Icons.Rounded.Image, "ask_photo") { actions.onStartPost(PostType.Note) }
        }
    }
}

@Composable
private fun TypeTile(name: String, icon: ImageVector, tag: String, onClick: () -> Unit) {
    Column(
        Modifier.width(72.dp).clip(MM.radius.small).clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.size(46.dp).clip(MM.radius.small).background(MM.colors.surfaceSunk), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = MM.colors.accent, modifier = Modifier.size(24.dp))
        }
        Text(name, style = MM.type.caption.copy(fontWeight = FontWeight.SemiBold), color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Faces of the people with something I haven't seen. Tapping one jumps to their post. */
@Composable
internal fun NewFromRow(circle: Circle, posts: List<Post>, state: CircleHomeUiState, onSee: (Post) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("new_from"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("New from", style = MM.type.caption.copy(fontWeight = FontWeight.Bold), color = MM.colors.ink)
        posts.distinctBy { it.authorUid ?: it.authorName ?: "someone" }.take(8).forEach { p ->
            val name = if (p.anonymous) "Someone" else p.authorName?.substringBefore(' ') ?: "Member"
            val version = state.members.firstOrNull { it.uid == p.authorUid }?.avatarVersion
            Column(
                Modifier.clip(MM.radius.small).clickable(onClickLabel = "See what $name shared") { onSee(p) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                MemberAvatar(circle.id, p.authorUid.takeIf { !p.anonymous }, name, version.takeIf { !p.anonymous }, size = 54.dp)
                Text(name, style = MM.type.caption, color = MM.colors.ink, maxLines = 1)
            }
        }
    }
}
