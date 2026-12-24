package com.craftflowtechnologies.meetingmind.feature.circles2

import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostMeta
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.ReactionKind
import com.craftflowtechnologies.meetingmind.core.circles2.testCircle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One main thing to do about each kind of post, and the chat helpers beside it. */
class PostLooksTest {
    private fun item(type: PostType, body: String = "Words", mine: Boolean = false, prayed: Boolean = false, answered: Boolean = false) =
        FeedPost(Post("p", type, body, answered = answered), mine = mine, prayedByMe = prayed)

    private val circle = testCircle().let { it.copy(settings = it.settings.copy(reactions = ReactionKind.entries.toList())) }

    private fun label(i: FeedPost, moderator: Boolean = false) = mainAction(i, circle, moderator, "me", FeedActions.None)?.label

    @Test fun `each kind of post has its one button`() {
        assertEquals("Light a candle", label(item(PostType.Prayer)))
        assertEquals("Your candle is lit", label(item(PostType.Prayer, prayed = true)))
        assertEquals("Tell the story", label(item(PostType.Prayer, mine = true, answered = true)))
        assertEquals("Answer this", label(item(PostType.Study, "How do you keep a quiet time?")))
        assertEquals("Celebrate", label(item(PostType.Testimony)))
        assertEquals("I can help", label(item(PostType.Blocker)))
        assertEquals("It’s cleared", label(item(PostType.Blocker), moderator = true))
        assertEquals("I’ll take it", label(item(PostType.Task)))
        assertEquals("I’ll take it", label(item(PostType.Task, mine = true)))
        val owned = item(PostType.Task, mine = true).let { it.copy(post = it.post.copy(meta = PostMeta(assigneeName = "Ben"))) }
        assertEquals("Mark done", label(owned))
        assertNull(label(item(PostType.Note, "Supper is at seven.")))
    }

    @Test fun `no button for a reaction the circle doesn't use`() {
        val bare = circle.copy(settings = circle.settings.copy(reactions = emptyList()))
        assertNull(mainAction(item(PostType.Testimony), bare, false, "me", FeedActions.None))
    }

    @Test fun `replies are offered to others' words only`() {
        fun msg(uid: String, text: String) = ChatMessage("m", uid, "Ben", MessageKind.Text, text, createdAt = 1L)
        assertTrue(replyIdeas(listOf(msg("u3", "Can anyone bring bread?")), "me", "faith").isNotEmpty())
        assertTrue(replyIdeas(listOf(msg("me", "See you at seven.")), "me", "faith").isEmpty())
        assertEquals(listOf("Hello everyone!"), replyIdeas(emptyList(), "me", "work"))
    }
}
