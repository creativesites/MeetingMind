package com.craftflowtechnologies.meetingmind.feature.world.ui

import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread
import com.craftflowtechnologies.meetingmind.core.circles2.ChainState
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleTab
import com.craftflowtechnologies.meetingmind.feature.circles2.FeedPost
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.ChatSign
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleKind
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSceneData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSpot
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.EventSign
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.FaceItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.HangItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.HangKind
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.IsleItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.Said
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.SeaData

/*
 * Circles' view-model state → the plain data its worlds draw. Pure, so what the world shows (and
 * what it keeps back) is unit tested. A post becomes a shape and a colour: never words, never an
 * author, so an anonymous request stays anonymous.
 */

fun circleKind(c: Circle): CircleKind = when {
    c.isWork -> CircleKind.WORK
    c.isLearning -> CircleKind.LEARNING
    c.isGeneral -> CircleKind.GENERAL
    else -> CircleKind.FAITH
}

fun CircleTab.spot(): CircleSpot = when (this) {
    CircleTab.Home -> CircleSpot.HOME
    CircleTab.Updates -> CircleSpot.UPDATES
    CircleTab.Chat -> CircleSpot.CHAT
    CircleTab.People -> CircleSpot.PEOPLE
}

fun CircleSpot.tab(): CircleTab = when (this) {
    CircleSpot.HOME -> CircleTab.Home
    CircleSpot.UPDATES -> CircleTab.Updates
    CircleSpot.CHAT -> CircleTab.Chat
    CircleSpot.PEOPLE -> CircleTab.People
}

private val DRESS = intArrayOf(0x6a58a8, 0x2f8f6b, 0xe0655f, 0xc9922e, 0x4f6fc0, 0x7c3a55, 0x3f8fa8, 0xa06a3f)

internal fun dress(uid: String) = DRESS[(uid.hashCode() and 0x7fffffff) % DRESS.size]

private fun hangKind(fp: FeedPost): HangKind = when (fp.post.type) {
    PostType.Prayer -> HangKind.PRAYER
    PostType.Testimony, PostType.Achievement -> HangKind.PRAISE
    PostType.Task -> HangKind.TASK
    PostType.Blocker -> HangKind.BLOCKER
    PostType.Decision -> HangKind.DECISION
    else -> if (fp.post.body.trimEnd().endsWith("?")) HangKind.QUESTION else HangKind.NOTE
}

/** A chat message as one short line for the sign. */
internal fun signLine(m: ChatMessage): String {
    val text = when (m.kind) {
        MessageKind.Image -> "Shared a photo"
        MessageKind.Video -> "Shared a video"
        MessageKind.Voice -> "Sent a voice note"
        MessageKind.File -> "Shared a file"
        MessageKind.Poll -> "Started a poll"
        MessageKind.Chain -> "Started a prayer chain"
        else -> m.text.replace('\n', ' ').trim().ifEmpty { "Shared something" }
    }
    return if (text.length > 30) text.take(29).trimEnd() + "…" else text
}

/** Null until the circle has loaded, or once I'm no longer in it. */
fun circleSceneData(
    state: CircleHomeUiState,
    chat: ChatUiState,
    tab: CircleTab,
    now: Long,
    chain: ChainState? = null,
    whenLabel: (Long) -> String
): CircleSceneData? {
    val circle = state.circle ?: return null
    if (state.gone) return null
    val live = state.posts.filter { !it.post.deleted }.sortedByDescending { it.post.createdAt }
    val tasks = live.filter { it.post.type == PostType.Task }
    val said = chat.messages.filter { !it.deleted }
    val next = state.events.filter { !it.cancelled && it.endsAt >= now }.minByOrNull { it.startsAt }
    return CircleSceneData(
        id = circle.id,
        name = circle.name,
        kind = circleKind(circle),
        spot = tab.spot(),
        faces = state.members
            .sortedWith(compareBy({ !it.role.canModerate }, { it.displayName.lowercase() }))
            .map { FaceItem(it.uid, it.displayName.trim().substringBefore(' '), dress(it.uid), it.role.canModerate) },
        hanging = live.map {
            HangItem(
                it.post.id, hangKind(it),
                lit = it.prayedByMe,
                done = it.post.isResolved,
                fresh = !it.mine && state.lastVisitAt > 0 && it.post.createdAt > state.lastVisitAt
            )
        },
        event = next?.let { EventSign(it.id, it.title, whenLabel(it.startsAt)) },
        // Words are only put on the sign while the person is looking at Chat.
        said = if (tab == CircleTab.Chat) said.lastOrNull()?.let { ChatSign(it.authorName.substringBefore(' '), signLine(it)) } else null,
        typing = tab == CircleTab.Chat && chat.typing.isNotEmpty(),
        waiting = if (state.isAdmin) state.joinRequests.size else 0,
        chainHours = chain?.takeIf { !it.ended && it.chain.hours > 0 }?.let { it.claimed * 24 / it.chain.hours },
        done = tasks.count { it.post.isResolved },
        total = tasks.size,
        unread = state.unreadFeedCount,
        prayed = live.count { it.prayedByMe },
        reacted = live.count { it.myReaction != null },
        celebration = said.lastOrNull { it.kind == MessageKind.Celebration }?.id,
        sent = chat.myUid?.let { me -> said.lastOrNull { it.authorUid == me }?.id },
        me = state.me?.uid,
        lastSaid = said.lastOrNull()?.let { Said(it.id, it.authorUid) },
        lastPost = live.firstOrNull()?.let { Said(it.post.id, it.post.authorUid.takeUnless { _ -> it.post.anonymous }) }
    )
}

/**
 * How the island answers a change: what I did (or a celebration that arrived) since the last look.
 * Only for the same circle, and not for the first load, so opening a circle sets nothing off.
 */
fun circleReaction(before: CircleSceneData, after: CircleSceneData, chatLoaded: Boolean): String? {
    if (before.id != after.id) return null
    return when {
        chatLoaded && after.celebration != null && before.celebration != after.celebration -> "celebrate"
        after.prayed > before.prayed -> "pray"
        after.done > before.done -> "done"
        after.waiting < before.waiting && after.faces.size > before.faces.size -> "welcome"
        after.reacted > before.reacted -> "react"
        chatLoaded && before.sent != null && after.sent != null && before.sent != after.sent -> "send"
        else -> null
    }
}

fun seaData(circles: List<Circle>, unread: Map<String, CircleUnread>): SeaData =
    SeaData(circles.map { IsleItem(it.id, it.name, circleKind(it), unread[it.id]?.total ?: 0) })
