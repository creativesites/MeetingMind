package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import com.craftflowtechnologies.meetingmind.core.circles2.Circle
import com.craftflowtechnologies.meetingmind.core.circles2.MessageKind
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostCounts
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.ReactionKind
import com.craftflowtechnologies.meetingmind.core.circles2.shareSpace
import com.craftflowtechnologies.meetingmind.feature.circles2.PremiumSamples.MINUTE
import com.craftflowtechnologies.meetingmind.feature.circles2.PremiumSamples.NOW
import com.craftflowtechnologies.meetingmind.ui.theme.IslandTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The circle's pages in their island colours (design/circles-world-v4). All people and words are made up. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi", sdk = [34])
class IslandShotsTest {
    @get:Rule val compose = createComposeRule()

    private val members = PremiumSamples.members.map { if (it.uid == "u3" || it.uid == "owner" || it.uid == "u5") it.copy(readChatAt = NOW) else if (it.uid == "me") it.copy(readFeedAt = NOW - 700 * MINUTE) else it }

    private fun post(id: String, type: PostType, body: String, author: String?, uid: String?, ago: Long, prayed: Int = 0, reactions: Map<ReactionKind, Int> = emptyMap(), anonymous: Boolean = false) =
        Post(id, type, body, null, anonymous, false, authorUid = uid, authorName = author, counts = PostCounts(prayed, 2, 0, reactions), createdAt = NOW - ago * MINUTE, status = "open")

    private val posts = listOf(
        FeedPost(post("1", PostType.Prayer, "Please pray for my mum's surgery on Thursday.", null, null, 30, prayed = 4, anonymous = true), mine = false, prayedByMe = true),
        FeedPost(post("2", PostType.Testimony, "I got the job after eight months of searching.", "Ben Carter", "u3", 600, reactions = mapOf(ReactionKind.Celebrate to 5)), mine = false, prayedByMe = false),
        FeedPost(post("3", PostType.Encouragement, "You are doing better than you think. Keep going.", "Grace Phiri", "u5", 1500), mine = false, prayedByMe = false)
    )

    private val chat = listOf(
        PremiumSamples.message("m1", "owner", "Olive Adeyemi", "Good evening everyone. Are we still on for Tuesday?", 180),
        PremiumSamples.message("m2", "u3", "Ben Carter", "I'll bring the bread.", 160),
        PremiumSamples.message("m3", "u5", "Grace Phiri", "I can give two people a lift from town.", 20),
        PremiumSamples.message("m4", "me", "Ann Mensah", "See you all at seven.", 19)
    )

    private fun page(circle: Circle, tab: CircleTab, messages: Int = chat.size): @Composable () -> Unit = {
        IslandTheme(circle.shareSpace) {
            CircleHomeContent(
                CircleHomeUiState(loading = false, circle = circle, me = members.first { it.uid == "me" }, members = members, posts = posts),
                ChatUiState(loading = false, myUid = "me", myName = "Ann Mensah", messages = chat.take(messages), members = members, circleId = circle.id),
                "", tab, {}, NOW, FeedActions.None, ChatActions.None, MemberActions.None, SnackbarHostState(), {}, {}, {}, {}, {}, onCompose = {}
            )
        }
    }

    @Test fun chatFaith() = compose.circlesPremiumShot("island_chat_faith", page(PremiumSamples.faithCircle(), CircleTab.Chat))
    @Test fun chatIdeas() = compose.circlesPremiumShot("island_chat_ideas", page(PremiumSamples.workCircle(), CircleTab.Chat, messages = 3))
    @Test fun updatesFaith() = compose.circlesPremiumShot("island_updates_faith", page(PremiumSamples.faithCircle(), CircleTab.Updates))
    @Test fun homeFaith() = compose.circlesPremiumShot("island_home_faith", page(PremiumSamples.faithCircle(), CircleTab.Home))
    @Test fun homeWork() = compose.circlesPremiumShot("island_home_work", page(PremiumSamples.workCircle(), CircleTab.Home))
}
