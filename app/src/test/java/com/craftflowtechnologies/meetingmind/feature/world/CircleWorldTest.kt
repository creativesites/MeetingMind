package com.craftflowtechnologies.meetingmind.feature.world

import com.craftflowtechnologies.meetingmind.core.circles2.ChatMessage
import com.craftflowtechnologies.meetingmind.core.circles2.CircleEvent
import com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread
import com.craftflowtechnologies.meetingmind.core.circles2.JoinRequest
import com.craftflowtechnologies.meetingmind.core.circles2.Member
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.Role
import com.craftflowtechnologies.meetingmind.core.circles2.testCircle
import com.craftflowtechnologies.meetingmind.feature.circles2.ChatUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleHomeUiState
import com.craftflowtechnologies.meetingmind.feature.circles2.CircleTab
import com.craftflowtechnologies.meetingmind.feature.circles2.FeedPost
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleKind
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSceneData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleSpot
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.IsleItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.SeaData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.SeaScene
import com.craftflowtechnologies.meetingmind.feature.world.ui.circleReaction
import com.craftflowtechnologies.meetingmind.feature.world.ui.circleSceneData
import com.craftflowtechnologies.meetingmind.feature.world.ui.seaData
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.CircleLook
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.Happening
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.ScreenCard
import com.craftflowtechnologies.meetingmind.feature.world.scene.circles.happenings
import com.craftflowtechnologies.meetingmind.feature.world.ui.homeSlides
import com.craftflowtechnologies.meetingmind.feature.world.ui.talkLines
import com.craftflowtechnologies.meetingmind.feature.world.ui.typingLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Circles' worlds on the JVM: what the mapping holds back, and what a finger can reach. */
class CircleWorldTest {
    private val now = 1_700_000_000_000L
    private val me = Member("me", "Ann Mensah", Role.Member)
    private val members = listOf(me, Member("owner", "Olive Adeyemi", Role.Owner), Member("u3", "Ben Carter", Role.Member))

    private fun post(id: String, type: PostType, body: String = "Words", at: Long = now - 1000, anonymous: Boolean = false, deleted: Boolean = false, prayed: Boolean = false) =
        FeedPost(
            Post(id, type, body, anonymous = anonymous, deleted = deleted, authorUid = if (anonymous) null else "u3", authorName = if (anonymous) null else "Ben Carter", createdAt = at),
            mine = false, prayedByMe = prayed
        )

    private fun state(
        posts: List<FeedPost> = listOf(post("p1", PostType.Prayer, anonymous = true), post("p2", PostType.Testimony), post("gone", PostType.Note, deleted = true)),
        who: Member = me
    ) = CircleHomeUiState(
        loading = false, circle = testCircle(), me = who, members = members, posts = posts,
        events = listOf(
            CircleEvent("old", "Last week", "", "", null, now - 900_000, now - 800_000, "UTC", "scheduled", "Olive"),
            CircleEvent("off", "Called off", "", "", null, now + 1000, now + 2000, "UTC", "cancelled", "Olive"),
            CircleEvent("next", "Supper", "", "", null, now + 5000, now + 9000, "UTC", "scheduled", "Olive")
        ),
        joinRequests = listOf(JoinRequest("x", "Stranger", now)), lastVisitAt = now - 5000
    )

    private val chat = ChatUiState(
        loading = false, myUid = "me",
        messages = listOf(
            ChatMessage("m1", "u3", "Ben Carter", MessageKind.Text, "See you all on Tuesday evening at the usual place", createdAt = now - 10),
            ChatMessage("m2", "u3", "Ben Carter", MessageKind.Text, "removed", createdAt = now - 5, deleted = true)
        )
    )

    private fun data(tab: CircleTab = CircleTab.Home, s: CircleHomeUiState = state(), c: ChatUiState = chat) =
        circleSceneData(s, c, tab, now, whenLabel = { "Tomorrow" })!!

    @Test fun `the island gets shapes, never words or authors`() {
        val d = data()
        assertEquals(listOf("p1", "p2"), d.hanging.map { it.id }.sorted())
        assertFalse(d.toString().contains("Words"))
        assertFalse(d.hanging.toString().contains("Ben"))
        assertEquals("next", d.event?.id)
        assertEquals(CircleKind.FAITH, d.kind)
        assertEquals("Olive", d.faces.first().name)
    }

    @Test fun `chat words reach the sign only while Chat is open`() {
        assertNull(data(CircleTab.Home).said)
        val said = data(CircleTab.Chat).said!!
        assertEquals("Ben", said.who)
        assertTrue(said.line.startsWith("See you all") && said.line.length <= 30)
    }

    @Test fun `only an admin sees people waiting`() {
        assertEquals(0, data().waiting)
        assertEquals(1, data(s = state(who = me.copy(role = Role.Admin))).waiting)
    }

    @Test fun `a circle that has not loaded, or that I left, has no island`() {
        assertNull(circleSceneData(CircleHomeUiState(), chat, CircleTab.Home, now, whenLabel = { "" }))
        assertNull(circleSceneData(state().copy(gone = true), chat, CircleTab.Home, now, whenLabel = { "" }))
    }

    @Test fun `the island answers what just happened and nothing else`() {
        val before = data()
        assertNull(circleReaction(before, before, true))
        val prayed = data(s = state(posts = listOf(post("p1", PostType.Prayer, prayed = true), post("p2", PostType.Testimony))))
        assertEquals("pray", circleReaction(before, prayed, true))
        val sent = chat.copy(messages = chat.messages + ChatMessage("m3", "me", "Ann", MessageKind.Text, "Amen", createdAt = now))
        val again = sent.copy(messages = sent.messages + ChatMessage("m4", "me", "Ann", MessageKind.Text, "Yes", createdAt = now + 1))
        assertEquals("send", circleReaction(data(c = sent), data(c = again), true))
        val party = sent.copy(messages = sent.messages + ChatMessage("m5", "u3", "Ben", MessageKind.Celebration, "", createdAt = now + 1))
        assertEquals("celebrate", circleReaction(data(c = sent), data(c = party), true))
        // While chat is still arriving, an old celebration is not news.
        assertNull(circleReaction(data(c = sent), data(c = party), false))
    }

    private fun taps(scene: WorldScene): Set<WorldTap> {
        val world = WorldController()
        world.resize(780, 1560, 2f)
        world.cardShare = .5f
        world.show(scene, arriving = false)
        repeat(90) { world.advance(1f / 30); world.frame() }
        val found = linkedSetOf<WorldTap>()
        world.onTap = { found += it }
        var y = 0f
        while (y < 1560f) {
            var x = 0f
            while (x < 780f) { world.tap(x, y); x += 14f }
            y += 14f
        }
        return found
    }

    private fun Set<WorldTap>.ids(kind: WorldTap.Kind) = filter { it.kind == kind }.map { it.id }.toSet()

    @Test fun `posts, people, the gathering and the places can be tapped`() {
        for (kind in CircleKind.entries) {
            val d = data(CircleTab.Home).copy(kind = kind)
            val found = taps(CircleScene(d))
            assertEquals("$kind posts", setOf("p1", "p2"), found.ids(WorldTap.Kind.POST))
            assertEquals("$kind people", setOf("me", "owner", "u3"), found.ids(WorldTap.Kind.FACE))
            assertEquals("$kind event", setOf("next"), found.ids(WorldTap.Kind.EVENT))
            assertTrue("$kind places", found.ids(WorldTap.Kind.SPOT).containsAll(setOf("UPDATES", "CHAT")))
        }
    }

    @Test fun `an empty circle invents no posts, people or gathering`() {
        val found = taps(CircleScene(CircleSceneData("c", "New", CircleKind.GENERAL)))
        assertTrue(found.none { it.kind == WorldTap.Kind.POST || it.kind == WorldTap.Kind.FACE || it.kind == WorldTap.Kind.EVENT })
    }

    @Test fun `every island on the sea can be tapped`() {
        val sea = SeaData(CircleKind.entries.mapIndexed { i, k -> IsleItem("c$i", "Circle $i", k, unread = i) })
        assertEquals(setOf("c0", "c1", "c2", "c3"), taps(SeaScene(sea)).ids(WorldTap.Kind.CIRCLE))
        assertTrue(taps(SeaScene(SeaData())).isEmpty())
    }

    @Test fun `each island carries what is new in its circle`() {
        val c = testCircle()
        assertEquals(5, seaData(listOf(c), mapOf(c.id to CircleUnread(chat = 3, posts = 2, loaded = true))).circles.single().unread)
    }

    @Test fun `every place in a circle has its own view`() {
        assertEquals(CircleSpot.entries.size, CircleSpot.entries.map { CircleScene.poseOf(it) }.distinct().size)
    }

    @Test fun `what just happened is who spoke, posted or walked in, and never on first load`() {
        val before = data()
        assertTrue(happenings(before, before).isEmpty())
        assertTrue(happenings(CircleSceneData(before.id, before.name, before.kind), before).isEmpty())
        val spoke = data(c = chat.copy(messages = chat.messages + ChatMessage("m9", "owner", "Olive", MessageKind.Text, "Hi", createdAt = now)))
        assertEquals(listOf(Happening.Spoke("owner")), happenings(before, spoke))
        val posted = data(s = state(posts = state().posts + post("p9", PostType.Prayer, at = now, anonymous = true)))
        assertEquals(listOf(Happening.Posted(null)), happenings(before, posted))
        val joined = data(s = state().copy(members = members + Member("u9", "Kay", Role.Member)))
        assertEquals(listOf(Happening.Joined("u9")), happenings(before, joined))
    }

    @Test fun `the big screen never names an anonymous author`() {
        val s = state(posts = listOf(post("p1", PostType.Prayer, anonymous = true)))
        val slide = homeSlides(s, now, { "1h" }, { "Tomorrow" }).first { it.post != null }.card
        assertEquals("Someone", slide.by)
        assertNull(slide.colour)
        assertFalse(slide.toString().contains("Ben"))
    }

    @Test fun `a quiet circle's screen says hello rather than inventing anything`() {
        val slides = homeSlides(state(posts = emptyList()).copy(events = emptyList()), now, { "" }, { "" })
        assertEquals("welcome", slides.single().card.id)
        assertNull(slides.single().post)
    }

    @Test fun `the screen and the things on it can be tapped`() {
        val d = data(CircleTab.Home)
        val card = ScreenCard("p2", "Testimony", "Good news", "Ben")
        assertEquals(setOf("p2"), taps(CircleScene(d, CircleLook(screen = card, atScreen = true))).ids(WorldTap.Kind.SCREEN))
    }

    @Test fun `the big screen carries the last three messages, mine marked, and who is typing`() {
        val talk = (1..5).map { ChatMessage("m$it", if (it == 5) "me" else "owner", "Olive Adeyemi", MessageKind.Text, "Line $it", createdAt = now + it) }
        val lines = talkLines(talk, talk.lastIndex, "me")
        assertEquals(listOf("Line 3", "Line 4", "Line 5"), lines.map { it.line })
        assertEquals(listOf(false, false, true), lines.map { it.mine })
        assertTrue(talkLines(talk, -1, "me").isEmpty())
        assertEquals("Grace is typing…", typingLine(listOf("Grace Phiri")))
        assertEquals("", typingLine(emptyList()))
    }
}
