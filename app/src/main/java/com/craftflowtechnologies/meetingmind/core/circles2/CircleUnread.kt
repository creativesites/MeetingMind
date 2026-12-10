package com.craftflowtechnologies.meetingmind.core.circles2

import androidx.compose.runtime.Immutable

/**
 * What is new in one circle for me. Counts come from the server's read cursors on my member document
 * (`readChatAt`, `readFeedAt`, `feedSeen`), so they agree across my devices and survive a reinstall; a local floor
 * only covers the moment between reading and the write landing. Push settings never change these counts: a muted
 * circle still shows what's new when you look.
 */
@Immutable
data class CircleUnread(
    /** Chat messages from others after my chat cursor. */
    val chat: Int = 0,
    /** True when there may be more than [chat] (only the newest messages are looked at). */
    val chatMore: Boolean = false,
    /** Of those, ones that mention me or reply to me. */
    val forMe: Int = 0,
    /** Posts from others after my feed cursor that I haven't opened. */
    val posts: Int = 0,
    val postsMore: Boolean = false,
    /** False until the counts have loaded once; nothing is shown before that. */
    val loaded: Boolean = false
) {
    val any: Boolean get() = chat > 0 || posts > 0
    val total: Int get() = chat + posts

    /** "3 messages · 1 new post", or null when nothing is new. Spoken by screen readers as is. */
    fun label(): String? {
        if (!any) return null
        val parts = buildList {
            if (chat > 0) add(count(chat, chatMore, "message"))
            if (posts > 0) add(count(posts, postsMore, "new post"))
        }
        return parts.joinToString(" · ")
    }

    companion object {
        val None = CircleUnread(loaded = true)
        private fun count(n: Int, more: Boolean, word: String) = if (more) "$n+ ${word}s" else if (n == 1) "1 $word" else "$n ${word}s"
    }
}

/** The arithmetic of read state, with no I/O, so it can be tested on its own. */
object ReadState {
    /** At most this many recent post ids are kept as "opened but newer than my feed cursor". */
    const val MAX_SEEN = 60

    /**
     * Where my chat reading stands: the newest message I have actually seen. Older app versions only wrote
     * `lastReadAt` (the time I opened the chat), so that counts when there is no cursor yet.
     */
    fun chatCursor(me: Member?, localFloor: Long): Long =
        maxOf(me?.readChatAt?.takeIf { it > 0L } ?: me?.lastReadAt ?: 0L, me?.joinedAt ?: 0L, localFloor)

    /** Where my feed reading stands. What was posted before I joined is never "new" to me. */
    fun feedCursor(me: Member?, localFloor: Long): Long = maxOf(me?.readFeedAt ?: 0L, me?.joinedAt ?: 0L, localFloor)

    /** Messages that count as unread: from someone else, not deleted, after the cursor. */
    fun unreadMessages(messages: List<ChatMessage>, myUid: String?, cursor: Long): List<ChatMessage> =
        messages.filter { it.createdAt > cursor && !it.deleted && it.authorUid != myUid && it.authorUid.isNotEmpty() }

    /** Unread messages that are for me: they mention me, or reply to a message of mine. */
    fun forMe(unread: List<ChatMessage>, all: List<ChatMessage>, myUid: String?): Int {
        if (myUid == null) return 0
        val mine = all.asSequence().filter { it.authorUid == myUid }.map { it.id }.toSet()
        return unread.count { myUid in it.mentions || (it.replyTo != null && it.replyTo in mine) }
    }

    /** Posts that count as new: someone else's, after the cursor, not opened yet. My own posts never count. */
    fun unreadPosts(posts: List<Post>, myUid: String?, myPostIds: Set<String>, cursor: Long, seen: Collection<String>): List<Post> =
        posts.filter { p ->
            p.createdAt > cursor && !p.deleted && p.id !in seen && p.id !in myPostIds && (p.authorUid == null || p.authorUid != myUid)
        }

    /**
     * Counts for one circle. [messages] and [posts] are the newest ones only ([messageWindow], [postWindow] of them):
     * when every one of them is unread there may be more, which the label shows as "50+".
     */
    fun count(
        me: Member?, myUid: String?, myPostIds: Set<String>,
        messages: List<ChatMessage>, posts: List<Post>,
        chatFloor: Long = 0L, feedFloor: Long = 0L,
        messageWindow: Int = Int.MAX_VALUE, postWindow: Int = Int.MAX_VALUE
    ): CircleUnread {
        val unreadChat = unreadMessages(messages, myUid, chatCursor(me, chatFloor))
        val unreadFeed = unreadPosts(posts, myUid, myPostIds, feedCursor(me, feedFloor), me?.feedSeen.orEmpty())
        return CircleUnread(
            chat = unreadChat.size,
            chatMore = messages.size >= messageWindow && unreadChat.size >= messages.size,
            forMe = forMe(unreadChat, messages, myUid),
            posts = unreadFeed.size,
            postsMore = posts.size >= postWindow && unreadFeed.size >= posts.size,
            loaded = true
        )
    }

    /**
     * The chat cursor after [visible] messages have been on screen: the newest of them, never going back. Reading
     * old messages (scrolled up) leaves newer ones unread; a message that arrives while I'm at the bottom is read.
     */
    fun advanceChat(cursor: Long, visible: Collection<ChatMessage>): Long =
        maxOf(cursor, visible.maxOfOrNull { it.createdAt } ?: 0L)

    /**
     * The feed cursor and opened-post list after [newlySeen] posts have been seen. The cursor moves up to the
     * newest post such that everything up to it has been seen; posts seen out of order (opened from a notification,
     * or further down) wait in the list. Opening one post never marks other posts read.
     */
    fun advanceFeed(posts: List<Post>, cursor: Long, seen: Collection<String>, newlySeen: Collection<String>, myPostIds: Set<String> = emptySet(), myUid: String? = null): Pair<Long, List<String>> {
        val all = (seen + newlySeen).toSet()
        val after = posts.filter { it.createdAt > cursor && !it.deleted }.sortedBy { it.createdAt }
        var next = cursor
        for (p in after) {
            val mine = p.id in myPostIds || (myUid != null && p.authorUid == myUid)
            if (p.id in all || mine) next = p.createdAt else break
        }
        val keep = all.filter { id -> after.any { it.id == id && it.createdAt > next } }.takeLast(MAX_SEEN)
        return next to keep
    }
}
