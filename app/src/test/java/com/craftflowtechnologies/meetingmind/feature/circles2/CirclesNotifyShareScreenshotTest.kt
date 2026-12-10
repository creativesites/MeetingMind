package com.craftflowtechnologies.meetingmind.feature.circles2

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import com.craftflowtechnologies.meetingmind.core.circles2.CircleNotify
import com.craftflowtechnologies.meetingmind.core.circles2.CircleNotifyMode
import com.craftflowtechnologies.meetingmind.core.circles2.CircleUnread
import com.craftflowtechnologies.meetingmind.core.circles2.CirclesNotifier
import com.craftflowtechnologies.meetingmind.core.circles2.MediaAttachment
import com.craftflowtechnologies.meetingmind.core.circles2.NotifyPrefs
import com.craftflowtechnologies.meetingmind.core.circles2.Post
import com.craftflowtechnologies.meetingmind.core.circles2.PostMeta
import com.craftflowtechnologies.meetingmind.core.circles2.PostType
import com.craftflowtechnologies.meetingmind.core.circles2.QuietHours
import com.craftflowtechnologies.meetingmind.core.circles2.ShareInfo
import com.craftflowtechnologies.meetingmind.core.circles2.ShareKind
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screens of the notification and sharing work, light and dark, to build/outputs/roborazzi: all Circles notification
 * settings (with one blocked Android channel and one muted circle), the ring of circles, and shared-post cards.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h1100dp-xxhdpi", sdk = [34])
class CirclesNotifyShareScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val faith = PremiumSamples.faithCircle()
    private val work = PremiumSamples.workCircle()

    @Test fun notificationSettings() {
        val prefs = NotifyPrefs(
            quiet = QuietHours(on = true, start = 22 * 60, end = 7 * 60, tz = "Africa/Lusaka"),
            circles = mapOf(work.id to CircleNotify(CircleNotifyMode.Muted, NotifyPrefs.DEFAULT.cats))
        )
        val phone = PhoneNotifyStatus(
            permission = true, appEnabled = true,
            channels = listOf(
                CirclesNotifier.ChannelInfo(CirclesNotifier.CHANNEL_CHAT_ID, "Circle messages", blocked = false),
                CirclesNotifier.ChannelInfo("circles_posts", "Circle posts", blocked = true)
            )
        )
        compose.circlesPremiumShot("notify_settings") {
            // As in the app's dialog, which puts it on the page background.
            Box(Modifier.background(MM.colors.background)) {
                CirclesNotificationSettingsContent(NotifySettingsUi(loading = false, prefs = prefs), listOf(faith, work), vm = null, onBack = {}, phone = phone)
            }
        }
    }

    @Test fun ringOfCircles() {
        val circles = listOf(
            faith, work,
            faith.copy(id = "s1", name = "Organic Chemistry", template = "study_group", space = "learning"),
            faith.copy(id = "g1", name = "The Banda family", template = "friends_group", space = "general")
        )
        compose.circlesPremiumShot("ring") {
            Box(Modifier.background(MM.colors.background).padding(16.dp())) {
                CirclesRing(circles, mapOf(faith.id to CircleUnread(chat = 3, loaded = true)), onOpen = {})
            }
        }
    }

    @Test fun sharedCards() {
        fun shared(id: String, kind: ShareKind, title: String, summary: String, minutes: Int? = null, count: Int? = null, voice: Boolean = false) = Post(
            id = id, type = PostType.Shared, body = "", authorUid = "u3", authorName = "Ben Carter", createdAt = PremiumSamples.NOW,
            attachments = listOf(MediaAttachment("circles/x/media/$id", "application/json", 2_000L, name = title)),
            meta = PostMeta(share = ShareInfo(kind, title, summary, minutes = minutes, count = count, voice = voice))
        )
        compose.circlesPremiumShot("shared_cards") {
            Column(Modifier.background(MM.colors.background).padding(16.dp())) {
                SharedPostCard(faith.id, faith.name, shared("p1", ShareKind.Devotional, "Peace that guards", "Philippians 4:6–7 · Peace is a guard, not a feeling.", minutes = 4, voice = true), "Ben", mine = false)
                Box(Modifier.padding(top = 12.dp())) {
                    SharedPostCard(work.id, work.name, shared("p2", ShareKind.Meeting, "Launch review", "We ship Friday if QA signs off by Thursday noon.", minutes = 42, count = 5), "Ben", mine = false, Modifier.fillMaxWidth())
                }
            }
        }
    }

    private fun Int.dp() = androidx.compose.ui.unit.Dp(this.toFloat())
}
