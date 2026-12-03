package com.craftflowtechnologies.meetingmind.core.ui.mm.glow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.identity.AppIdentity
import com.craftflowtechnologies.meetingmind.core.identity.AppLook
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppLook
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionForceCanvas
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.LocalCompanionReducedMotion
import com.craftflowtechnologies.meetingmind.core.usage.ActiveAiJob
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.GlowMood
import com.craftflowtechnologies.meetingmind.feature.today.HeroTile
import com.craftflowtechnologies.meetingmind.feature.today.HeroTiles
import com.craftflowtechnologies.meetingmind.feature.today.HomeHeroHeader
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar

/** Glow in its states, the header with Glow, the peek card and the working strip, light and dark. Animation is off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class GlowOrbScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val refill = 1_767_225_600_000L // 1 Jan 2026

    private fun time(mood: GlowMood, frac: Float, leftMin: Long = 0, paid: Boolean = false, refills: Long = refill, known: Boolean = true) = AiTime(
        mood = mood, fractionLeft = frac,
        listeningUsedSeconds = if (paid) 36_000 else (30 - leftMin) * 60, listeningLimitSeconds = if (paid) 108_000 else 1800,
        thinkingUsed = 0, thinkingLimit = 30, planLabel = if (paid) "Pro" else "Free", isPaid = paid,
        refillsAtMs = refills, founderUntilMs = null, known = known
    )

    private val plenty = time(GlowMood.PLENTY, 0.6f, leftMin = 18)
    private val low = time(GlowMood.LOW, 0.4f, leftMin = 12)
    private val nearly = time(GlowMood.NEARLY_OUT, 0.1f, leftMin = 3)
    private val resting = time(GlowMood.RESTING, 0f, leftMin = 0)
    private val pro = time(GlowMood.PRO, 0.67f, paid = true)
    private val testing = AiTime(GlowMood.TESTING, 1f, 0, 0, 0, 0, "Free", false, 0L, null, true)
    private val unknown = time(GlowMood.UNKNOWN, 0f, known = false, refills = 0L)

    private fun states(): List<Triple<String, AiTime, Boolean>> = listOf(
        Triple("Plenty", plenty, false),
        Triple("Getting low", low, false),
        Triple("Nearly out", nearly, false),
        Triple("Resting", resting, false),
        Triple("Working", time(GlowMood.PLENTY, 0.47f, leftMin = 14), true),
        Triple("Pro", pro, false),
        Triple("Testing", testing, false),
        Triple("Unknown", unknown, false)
    )

    @Composable
    private fun Frame(dark: Boolean, content: @Composable () -> Unit) = MMPreviewFrame(dark) {
        CompositionLocalProvider(LocalCompanionForceCanvas provides true, LocalCompanionReducedMotion provides true) {
            Box(Modifier.background(MM.colors.background).padding(16.dp)) { content() }
        }
    }

    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        compose.setContent { Frame(dark, content) }
        compose.onRoot().captureRoboImage(filePath = "src/test/screenshots/glow/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun `glow states light`() = shoot("glow_states", false) { StateGrid() }
    @Test fun `glow states dark`() = shoot("glow_states", true) { StateGrid() }

    @Test fun `header with glow light`() = shoot("glow_header", false) { Header() }
    @Test fun `header with glow dark`() = shoot("glow_header", true) { Header() }

    @Test fun `peek card light`() = shoot("glow_peek", false) { GlowPeekCard(plenty, working = false, onSeeWhereItWent = {}) }
    @Test fun `peek card dark`() = shoot("glow_peek", true) { GlowPeekCard(resting, working = false, onSeeWhereItWent = {}) }

    @Test fun `working strip light`() = shoot("glow_working", false) {
        AiWorkingStrip(ActiveAiJob("Writing notes for Acme kickoff", estimatedMinutes = 4), time(GlowMood.PLENTY, 0.47f, leftMin = 14), animate = false)
    }
    @Test fun `working strip dark`() = shoot("glow_working", true) {
        AiWorkingStrip(ActiveAiJob("Writing notes for Acme kickoff", estimatedMinutes = 4), time(GlowMood.PLENTY, 0.47f, leftMin = 14), animate = false)
    }

    @Composable
    private fun StateGrid() {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            states().chunked(4).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { (name, t, working) ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlowOrb(time = t, size = 96.dp, working = working, animate = false)
                            Text(name, style = MM.type.caption, color = MM.colors.ink)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf(plenty, low, nearly, pro).forEach { GlowOrb(time = it, size = 36.dp, working = false, animate = false, showLabel = true) }
            }
        }
    }

    @Composable
    private fun Header() {
        val identity = AppIdentity(spaces = setOf(NotebookSpace.FAITH, NotebookSpace.WORK), displayName = "Ana")
        CompositionLocalProvider(LocalAppLook provides AppLook.of(identity.look)) {
            HomeHeroHeader(
                identity = identity, greeting = "Good afternoon, Ana", contextLine = "2 events today",
                streakLabel = "12 days", weekLabel = "9 this week", inboxCount = 2, showSwitch = true, switchLabel = "Faith",
                tile = HeroTile("Up next · In 25 min", "Design review", "Last time: Q3 planning", HeroTiles.eventIcon(), MM.colors.accent) {},
                listState = rememberLazyListState(), onAvatar = {}, onSearch = {}, onInbox = {}, onSwitch = {},
                at = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 20) },
                aiTime = plenty
            )
        }
    }
}
