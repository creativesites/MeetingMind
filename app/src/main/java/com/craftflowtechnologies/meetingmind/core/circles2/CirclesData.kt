package com.craftflowtechnologies.meetingmind.core.circles2

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** What the composer on the Chat tab sends. Time and author come from the server rules, not from here. */
sealed interface MessageDraft {
    data class Text(val text: String, val mentions: List<String> = emptyList()) : MessageDraft
    data class Reply(val text: String, val replyTo: String, val mentions: List<String> = emptyList()) : MessageDraft
    /** A message copied from another one. [forwardedFrom] is the original message id. */
    data class Forward(val text: String, val forwardedFrom: String, val mentions: List<String> = emptyList()) : MessageDraft
    data class Card(val card: CardPayload) : MessageDraft
}

/**
 * Live reads and the client-side writes the rules allow (comments, chat, votes, slot claims).
 * Everything else goes through [CirclesApi]. Implemented over Firestore (offline cache comes from the
 * SDK) and faked in tests.
 */
interface CirclesData {
    fun observeCircle(circleId: String): Flow<DataState<Circle?>>
    fun observeMembers(circleId: String): Flow<DataState<List<Member>>>
    fun observePosts(circleId: String): Flow<DataState<List<Post>>>
    fun observePending(circleId: String): Flow<DataState<List<PendingPost>>>
    fun observeUpdates(circleId: String, postId: String): Flow<DataState<List<PostUpdate>>>
    fun observeComments(circleId: String, postId: String): Flow<DataState<List<Comment>>>
    fun observeMessages(circleId: String, limit: Int = 100): Flow<DataState<List<ChatMessage>>>
    fun observeMessageReactions(circleId: String, messageId: String, myUid: String): Flow<List<MessageReaction>>
    fun observePoll(circleId: String, pollId: String, myUid: String): Flow<DataState<PollState>>
    fun observeChain(circleId: String, chainId: String, myUid: String): Flow<DataState<ChainState>>
    /** Upcoming and past events, soonest first. Cancelled ones stay in the list so people see them. */
    fun observeEvents(circleId: String): Flow<DataState<List<CircleEvent>>>
    fun observeRsvps(circleId: String, eventId: String): Flow<DataState<List<Rsvp>>>
    /** Who is typing now (their typing documents expire on their own). */
    fun observeTyping(circleId: String): Flow<DataState<List<TypingUser>>>
    /** Waiting requests, oldest first. Admins only: the rules refuse everyone else. */
    fun observeJoinRequests(circleId: String): Flow<DataState<List<JoinRequest>>>

    /** My own "I prayed" marker (the only one rules let me read). False when unknown. */
    suspend fun hasPrayed(circleId: String, postId: String): Boolean

    suspend fun addComment(circleId: String, postId: String, uid: String, name: String, body: String, parentId: String?): CirclesResult<Unit>
    suspend fun deleteComment(circleId: String, postId: String, commentId: String): CirclesResult<Unit>
    suspend fun sendMessage(circleId: String, uid: String, name: String, draft: MessageDraft): CirclesResult<Unit>
    suspend fun editMessage(circleId: String, messageId: String, text: String): CirclesResult<Unit>
    suspend fun deleteMessage(circleId: String, messageId: String): CirclesResult<Unit>
    /** [emoji] null removes my reaction. */
    suspend fun setMessageReaction(circleId: String, messageId: String, uid: String, emoji: String?): CirclesResult<Unit>
    /** Empty [choices] removes my vote. */
    suspend fun vote(circleId: String, pollId: String, uid: String, choices: List<String>): CirclesResult<Unit>
    suspend fun claimSlot(circleId: String, chainId: String, uid: String, name: String, hour: Int): CirclesResult<Unit>
    suspend fun releaseSlot(circleId: String, chainId: String, hour: Int): CirclesResult<Unit>
    suspend fun setTyping(circleId: String, uid: String, name: String, typing: Boolean): CirclesResult<Unit>
    /** Records when I last read this chat. Read receipts come from it. */
    suspend fun markRead(circleId: String, uid: String): CirclesResult<Unit>

    // ---------- notifications and unread ----------
    /** My Circles notification settings, live (users/{uid}.notify). Defaults until the person changes something. */
    fun observeNotifyPrefs(uid: String): Flow<DataState<NotifyPrefs>> = flowOf(DataState.Ready(NotifyPrefs.DEFAULT))
    /** My own member document in a circle: my read cursors. Null value once I'm no longer a member. */
    fun observeMe(circleId: String, uid: String): Flow<DataState<Member?>> =
        observeMembers(circleId).map { st -> when (st) { is DataState.Ready -> DataState.Ready(st.value.firstOrNull { it.uid == uid }, st.fromCache); is DataState.Failed -> st; else -> DataState.Loading } }
    /** The newest [limit] posts, newest first; for unread counts on the Circles list. */
    fun observeRecentPosts(circleId: String, limit: Int): Flow<DataState<List<Post>>> =
        observePosts(circleId).map { st -> if (st is DataState.Ready) DataState.Ready(st.value.take(limit), st.fromCache) else st }
    /**
     * Moves my chat cursor to [chatAt] (and, with [receipt], my read receipt to now) and/or my feed cursor to
     * [feedAt] with [feedSeen]. Cursors only move forward; the rules refuse anything else.
     */
    suspend fun setReadCursors(circleId: String, uid: String, chatAt: Long? = null, receipt: Boolean = false, feedAt: Long? = null, feedSeen: List<String>? = null): CirclesResult<Unit> =
        if (receipt) markRead(circleId, uid) else CirclesResult.Ok(Unit)
    /** Like [sendMessage], and returns the new message's id when the store can tell it (for mention pushes). */
    suspend fun sendMessageWithId(circleId: String, uid: String, name: String, draft: MessageDraft): CirclesResult<String?> =
        sendMessage(circleId, uid, name, draft).map { null }
}
