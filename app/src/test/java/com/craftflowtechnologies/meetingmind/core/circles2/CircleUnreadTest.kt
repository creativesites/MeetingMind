package com.craftflowtechnologies.meetingmind.core.circles2

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Read state and notification settings, the arithmetic only. These cover the acceptance scenarios that don't need
 * a phone: counts per circle, reading some versus all, opening one post, other devices, muting.
 */
class CircleUnreadTest {
    private fun msg(id: String, at: Long, from: String = "ann", mentions: List<String> = emptyList(), replyTo: String? = null, deleted: Boolean = false) =
        ChatMessage(id, from, from, MessageKind.Text, "hi", replyTo = replyTo, createdAt = at, deleted = deleted, mentions = mentions)
    private fun post(id: String, at: Long, from: String? = "ann") = Post(id, PostType.Note, "x", createdAt = at, authorUid = from)
    private fun me(readChatAt: Long = 0, readFeedAt: Long = 0, seen: List<String> = emptyList(), lastReadAt: Long = 0, joinedAt: Long = 0) =
        Member("me", "Me", Role.Member, joinedAt = joinedAt, lastReadAt = lastReadAt, readChatAt = readChatAt, readFeedAt = readFeedAt, feedSeen = seen)

    // ---------- chat ----------

    @Test fun `my own messages and deleted ones never count as unread`() {
        val ms = listOf(msg("1", 10), msg("2", 20, from = "me"), msg("3", 30, deleted = true), msg("4", 40))
        assertEquals(listOf("1", "4"), ReadState.unreadMessages(ms, "me", 0).map { it.id })
    }

    @Test fun `the server cursor wins over an older local floor, and the other way round`() {
        assertEquals(50L, ReadState.chatCursor(me(readChatAt = 50), localFloor = 20))
        assertEquals(70L, ReadState.chatCursor(me(readChatAt = 50), localFloor = 70))
        // An older app wrote only lastReadAt: it counts until a cursor exists.
        assertEquals(33L, ReadState.chatCursor(me(lastReadAt = 33), 0))
        // What was said before I joined isn't new to me.
        assertEquals(90L, ReadState.chatCursor(me(joinedAt = 90), 0))
    }

    @Test fun `reading older messages does not mark newer ones read, and the cursor never goes back`() {
        val ms = listOf(msg("1", 10), msg("2", 20), msg("3", 30))
        assertEquals(20L, ReadState.advanceChat(0, ms.take(2)))
        assertEquals(20L, ReadState.advanceChat(20, ms.take(1)))
        assertEquals(30L, ReadState.advanceChat(20, ms))
    }

    @Test fun `mentions and replies to me are counted apart`() {
        val ms = listOf(msg("a", 5, from = "me"), msg("1", 10, mentions = listOf("me")), msg("2", 20, replyTo = "a"), msg("3", 30))
        val unread = ReadState.unreadMessages(ms, "me", 0)
        assertEquals(2, ReadState.forMe(unread, ms, "me"))
    }

    // ---------- feed ----------

    @Test fun `opening one post marks only that post read`() {
        val ps = listOf(post("p1", 10), post("p2", 20), post("p3", 30))
        val (cursor, seen) = ReadState.advanceFeed(ps, 0, emptyList(), listOf("p3"))
        assertEquals(0L, cursor)
        assertEquals(listOf("p3"), seen)
        assertEquals(listOf("p1", "p2"), ReadState.unreadPosts(ps, "me", emptySet(), cursor, seen).map { it.id })
    }

    @Test fun `once everything up to a post is seen the cursor moves and the list empties`() {
        val ps = listOf(post("p1", 10), post("p2", 20), post("p3", 30))
        val (c1, s1) = ReadState.advanceFeed(ps, 0, emptyList(), listOf("p3"))
        val (c2, s2) = ReadState.advanceFeed(ps, c1, s1, listOf("p1", "p2"))
        assertEquals(30L, c2)
        assertTrue(s2.isEmpty())
    }

    @Test fun `my own posts never count and don't hold the cursor back`() {
        val ps = listOf(post("p1", 10, from = "me"), post("p2", 20))
        assertEquals(listOf("p2"), ReadState.unreadPosts(ps, "me", emptySet(), 0, emptyList()).map { it.id })
        val (cursor, _) = ReadState.advanceFeed(ps, 0, emptyList(), listOf("p2"), myUid = "me")
        assertEquals(20L, cursor)
        // Anonymous posts carry no author: this phone remembers which are mine.
        val anon = listOf(post("p9", 10, from = null))
        assertTrue(ReadState.unreadPosts(anon, "me", setOf("p9"), 0, emptyList()).isEmpty())
    }

    // ---------- one circle's counts ----------

    @Test fun `three circles, two with something new`() {
        val a = ReadState.count(me(readChatAt = 100), "me", emptySet(), listOf(msg("1", 110)), emptyList())
        val b = ReadState.count(me(readFeedAt = 100), "me", emptySet(), emptyList(), listOf(post("p", 120)))
        val c = ReadState.count(me(readChatAt = 200, readFeedAt = 200), "me", emptySet(), listOf(msg("1", 110)), listOf(post("p", 120)))
        assertEquals(1, a.chat); assertEquals(0, a.posts)
        assertEquals(0, b.chat); assertEquals(1, b.posts)
        assertFalse(c.any)
        assertEquals("1 message", a.label()); assertEquals("1 new post", b.label()); assertNull(c.label())
    }

    @Test fun `a full window of unread says there may be more`() {
        val ms = (1..50).map { msg("$it", it.toLong()) }
        val u = ReadState.count(me(), "me", emptySet(), ms, emptyList(), messageWindow = 50)
        assertTrue(u.chatMore)
        assertEquals("50+ messages", u.label())
    }

    @Test fun `another device reading moves the count here too`() {
        val ms = listOf(msg("1", 10), msg("2", 20))
        assertEquals(2, ReadState.count(me(readChatAt = 0), "me", emptySet(), ms, emptyList()).chat)
        // The other phone's cursor arrives through my member document.
        assertEquals(0, ReadState.count(me(readChatAt = 20), "me", emptySet(), ms, emptyList()).chat)
    }

    // ---------- settings ----------

    @Test fun `muting a circle keeps mentions when break-through is on`() {
        val p = NotifyPrefs(circles = mapOf("c1" to CircleNotify(CircleNotifyMode.Muted, NotifyPrefs.DEFAULT_CATS)))
        assertFalse(p.wouldPush("c1", NotifyCat.Messages))
        assertTrue(p.wouldPush("c1", NotifyCat.Mentions))
        assertFalse(p.copy(breakThrough = false).wouldPush("c1", NotifyCat.Mentions))
        assertTrue(p.wouldPush("c2", NotifyCat.Messages))
    }

    @Test fun `all off stops every push but changes no counts`() {
        val p = NotifyPrefs(enabled = false)
        assertTrue(NotifyCat.entries.none { p.wouldPush("c1", it) })
        assertEquals("Off for all circles", p.circleSummary("c1"))
    }

    @Test fun `mentions only, as a custom circle`() {
        val cats = NotifyCat.entries.associateWith { it == NotifyCat.Mentions }
        val p = NotifyPrefs(circles = mapOf("c1" to CircleNotify(CircleNotifyMode.Custom, cats)))
        assertTrue(p.wouldPush("c1", NotifyCat.Mentions))
        assertFalse(p.wouldPush("c1", NotifyCat.Messages))
        assertEquals("Mentions only", p.circleSummary("c1"))
    }

    @Test fun `an old mute counts until the person picks a setting`() {
        assertEquals(CircleNotifyMode.Muted, NotifyPrefs().forCircle("c1", legacyMuted = true).mode)
        val chosen = NotifyPrefs(circles = mapOf("c1" to CircleNotify(CircleNotifyMode.All, NotifyPrefs.DEFAULT_CATS)))
        assertEquals(CircleNotifyMode.All, chosen.forCircle("c1", legacyMuted = true).mode)
    }

    @Test fun `stored settings are read safely and written back as the Worker expects`() {
        val p = NotifyPrefs.fromMap(mapOf(
            "enabled" to false, "cats" to mapOf("comments" to true, "nonsense" to true), "preview" to "hidden",
            "quiet" to mapOf("on" to true, "start" to "23:30", "end" to "bad", "tz" to "Africa/Lusaka"),
            "circles" to mapOf("c1" to mapOf("mode" to "custom", "cats" to mapOf("mentions" to true)))
        ))
        assertFalse(p.enabled)
        assertTrue(p.isOn(NotifyCat.Comments))
        assertTrue(p.previewHidden)
        assertEquals(23 * 60 + 30, p.quiet.start)
        assertEquals(7 * 60, p.quiet.end)
        assertEquals(CircleNotifyMode.Custom, p.forCircle("c1").mode)
        val wire = p.globalPatch()
        assertEquals("hidden", wire.getString("preview"))
        assertEquals("23:30", wire.getJSONObject("quiet").getString("start"))
        assertTrue(wire.getJSONObject("cats").getBoolean("comments"))
        assertEquals(NotifyPrefs.DEFAULT, NotifyPrefs.fromMap(null))
    }

    @Test fun `quiet hours across midnight`() {
        val q = QuietHours(on = true, start = 22 * 60, end = 7 * 60)
        assertTrue(q.contains(23 * 60)); assertTrue(q.contains(3 * 60)); assertFalse(q.contains(12 * 60))
        assertFalse(q.copy(end = 22 * 60).contains(23 * 60))
    }

    // ---------- Android channels and tags ----------

    @Test fun `each category has its own channel, and tags match the Worker's`() {
        assertEquals("circles_chat", CirclesNotifier.channelFor(mapOf("cat" to "messages")))
        assertEquals("circles_mentions", CirclesNotifier.channelFor(mapOf("cat" to "replies")))
        assertEquals("circles_important", CirclesNotifier.channelFor(mapOf("cat" to "important")))
        assertEquals("circles_posts", CirclesNotifier.channelFor(mapOf("kind" to "post")))
        assertEquals("chat_c1", CirclesNotifier.tagFor(mapOf("kind" to "chat", "circleId" to "c1", "tag" to "chat_c1")))
        assertEquals("post_p9", CirclesNotifier.tagFor(mapOf("kind" to "comment", "circleId" to "c1", "postId" to "p9")))
        // A tag that isn't ours in shape is not trusted.
        assertEquals("chat_c1", CirclesNotifier.tagFor(mapOf("kind" to "chat", "circleId" to "c1", "tag" to "../x y")))
    }

    @Test fun `a mention push opens the chat at that message`() {
        val t = PushRouting.fromData(mapOf("kind" to "chat", "circleId" to "c1", "messageId" to "m7"))
        assertEquals(CircleTarget("c1", CircleDestination.Chat, messageId = "m7"), t)
        assertEquals(t, PushRouting.fromUri(PushRouting.uri(t!!)))
    }
}
