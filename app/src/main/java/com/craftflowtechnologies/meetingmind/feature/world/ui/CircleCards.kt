package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.core.circles2.ChainState
import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.CircleEvent
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.PollState
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.FeedPost
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.ScreenCard
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.TalkLine

/*
 * What the big screen and the board say. Pure, so what they show (and keep back) is unit tested.
 * Anything anonymous is "Someone", with no face.
 */

/** One thing on Home's big screen, and what its button acts on. */
data class Slide(val card: ScreenCard, val post: Post? = null, val event: CircleEvent? = null)

private fun authorOf(p: Post) = if (p.anonymous) "Someone" else p.authorName?.substringBefore(' ') ?: "Someone"
private fun faceOf(p: Post) = p.authorUid?.takeUnless { p.anonymous }?.let(::dress)

private fun kickerOf(p: Post, pinned: Boolean) = when {
    pinned -> "Pinned"
    p.type == PostType.Prayer -> if (p.answered) "Prayer answered" else "Prayer request"
    else -> p.type.label
}

private fun bodyOf(p: Post) = p.body.trim().ifEmpty { if (p.attachments.isNotEmpty()) "Shared a photo" else "Shared something" }

/** A post as the board above the tree shows it. */
fun postCard(fp: FeedPost, index: Int, count: Int, ago: String, pinned: Boolean = false) = ScreenCard(
    id = fp.post.id, kicker = kickerOf(fp.post, pinned), body = bodyOf(fp.post), by = authorOf(fp.post), colour = faceOf(fp.post),
    meta = ago, index = index, count = count
)

/** The posts the board steps through, newest first. */
fun boardPosts(state: CircleHomeUiState): List<FeedPost> = state.posts.filter { !it.post.deleted }.sortedByDescending { it.post.createdAt }

/**
 * Home's slides: the pinned post, the newest thing since the last visit, the next gathering, a prayer
 * still open, the latest good news. A quiet circle gets one hello.
 */
fun homeSlides(state: CircleHomeUiState, now: Long, ago: (Long) -> String, whenLabel: (Long) -> String): List<Slide> {
    val live = boardPosts(state)
    val pinned = live.firstOrNull { it.post.id == (state.pinnedPostId ?: state.circle?.pinnedPostId) }
    val fresh = live.firstOrNull { !it.mine && state.lastVisitAt > 0 && it.post.createdAt > state.lastVisitAt }
    val prayer = live.firstOrNull { it.post.type == PostType.Prayer && !it.post.isResolved }
    val good = live.firstOrNull { it.post.type == PostType.Testimony || it.post.type == PostType.Achievement }
    val newest = live.firstOrNull()
    val event = state.events.filter { !it.cancelled && it.endsAt >= now }.minByOrNull { it.startsAt }
    val posts = listOfNotNull(pinned, fresh ?: newest, prayer, good).distinctBy { it.post.id }
    val slides = posts.map { Slide(postCard(it, 0, 1, ago(it.post.createdAt), pinned = it === pinned), post = it.post) }.toMutableList()
    if (event != null) slides.add(
        minOf(slides.size, 2),
        Slide(ScreenCard(event.id, "Next gathering", event.title, meta = listOf(whenLabel(event.startsAt), event.location).filter { it.isNotBlank() }.joinToString(" · ")), event = event)
    )
    if (slides.isEmpty()) slides.add(Slide(ScreenCard("welcome", "Welcome", "Nothing posted yet. Say hello and start things off.")))
    return slides.mapIndexed { i, s -> s.copy(card = s.card.copy(index = i, count = slides.size)) }
}

/** A chat message in a line of plain words, whatever its kind. */
fun saidLine(m: ChatMessage): String = when (m.kind) {
    MessageKind.Image -> m.text.ifBlank { "📷 Sent a photo" }
    MessageKind.Video -> m.text.ifBlank { "🎬 Sent a video" }
    MessageKind.Voice -> "🎤 A voice note"
    MessageKind.File -> m.attachment?.name ?: "📄 A file"
    MessageKind.Poll -> m.text.ifBlank { "A poll" }
    MessageKind.Chain -> m.text.ifBlank { "A prayer chain" }
    MessageKind.Celebration -> m.text.ifBlank { "🎉 Celebrating" }
    else -> m.text.ifBlank { "Shared something" }
}

/** The message at [at] and the two before it, as bubbles for the big screen. */
fun talkLines(talk: List<ChatMessage>, at: Int, myUid: String?): List<TalkLine> =
    if (at !in talk.indices) emptyList() else talk.subList(maxOf(0, at - 2), at + 1).map {
        TalkLine(it.authorName.substringBefore(' '), saidLine(it), dress(it.authorUid), it.authorUid == myUid)
    }

/** "Grace is typing…", or how many are. */
fun typingLine(names: List<String>): String = when (names.size) {
    0 -> ""
    1 -> "${names[0].substringBefore(' ')} is typing…"
    else -> "${names.size} people are typing…"
}

/** A message as the big screen shows it, with the poll's bars or the chain's hours when it is one of those. */
fun messageCard(m: ChatMessage, index: Int, count: Int, mine: Boolean, ago: String, poll: PollState? = null, chain: ChainState? = null): ScreenCard {
    val p = poll?.takeIf { it.poll.id == m.pollId }
    val c = chain?.takeIf { it.chain.id == m.chainId }
    return ScreenCard(
        id = m.id, kicker = if (m.replyTo != null) "A reply" else "Chat",
        body = p?.poll?.question ?: c?.chain?.title ?: saidLine(m),
        by = if (mine) "You" else m.authorName.substringBefore(' '), colour = dress(m.authorUid), meta = ago,
        index = index, count = count,
        poll = p?.poll?.options.orEmpty().map { it.text to (p?.count(it.id) ?: 0) },
        hours = c?.let { s -> List(s.chain.hours.coerceAtMost(48)) { s.slotFor(it) != null } }.orEmpty(),
        mine = mine
    )
}
