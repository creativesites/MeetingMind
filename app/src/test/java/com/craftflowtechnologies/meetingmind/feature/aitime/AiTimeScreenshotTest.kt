package com.craftflowtechnologies.meetingmind.feature.aitime

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.usage.AiTime
import com.craftflowtechnologies.meetingmind.core.usage.AiTimePrefs
import com.craftflowtechnologies.meetingmind.core.usage.AiUsageKind
import com.craftflowtechnologies.meetingmind.core.usage.LedgerEntry
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

/** "Your AI time" and "When the time runs out" in light and dark, with a plain circle standing in for Glow. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h2000dp-xxhdpi", sdk = [34])
class AiTimeScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val now = Instant.parse("2026-12-03T10:00:00Z").toEpochMilli()
    private val refill = Instant.parse("2027-01-01T00:00:00Z").toEpochMilli()

    @Before fun pinZone() { TimeZone.setDefault(TimeZone.getTimeZone("UTC")) }

    /** Stands in for GlowOrb: a plain circle with the orb's label. */
    private val circleOrb: @Composable (AiTime, Dp) -> Unit = { time, size ->
        Box(
            Modifier.size(size).background(MM.colors.accent, CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(time.orbLabel, style = MM.type.title, color = MM.colors.onAccent) }
    }

    private fun shoot(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { MMPreviewFrame(dark, content) }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/aitime/${name}_${if (dark) "dark" else "light"}.png")
    }

    private fun freeUsage(audio: Long, actions: Long) = UsageState(
        known = true, plan = "free",
        audioUsedSeconds = audio, audioLimitSeconds = 1800,
        actionsUsed = actions, actionsLimit = 30,
        periodEndMs = refill
    )

    private val freeEntries = listOf(
        LedgerEntry(now - 7_200_000, AiUsageKind.LISTENING, "acme", "Acme kickoff", seconds = 481),
        LedgerEntry(now - 6_000_000, AiUsageKind.LISTENING, "enzyme", "Enzyme kinetics", seconds = 240),
        LedgerEntry(now - 4_000_000, AiUsageKind.THINKING, null, "\"What did Priya promise?\"", actions = 1),
        LedgerEntry(now - 2_000_000, AiUsageKind.THINKING, "weekly", "Weekly sync follow-up", actions = 2),
        LedgerEntry(now - 1_000_000, AiUsageKind.ON_PHONE, "reflect", "Morning reflection")
    )

    private val proEntries = listOf(
        LedgerEntry(now - 7_200_000, AiUsageKind.LISTENING, "acme", "Acme kickoff", seconds = 2760),
        LedgerEntry(now - 6_000_000, AiUsageKind.LISTENING, "enzyme", "Enzyme kinetics", seconds = 4440),
        LedgerEntry(now - 2_000_000, AiUsageKind.THINKING, "weekly", "Weekly sync follow-up", actions = 2)
    )

    @Test fun sheetFreeMidUseLight() = shoot("sheet_free", false) {
        AiTimeSheetContent(
            aiTime = AiTime.from(freeUsage(audio = 720, actions = 9), closedTesting = false, nowMs = now),
            entries = freeEntries, prefs = AiTimePrefs(), nowMs = now, orb = circleOrb,
            onPrefsChange = {}, onSeePlans = {}, onManage = {}
        )
    }

    @Test fun sheetProDark() = shoot("sheet_pro", true) {
        AiTimeSheetContent(
            aiTime = AiTime.from(
                UsageState(
                    known = true, plan = "pro",
                    audioUsedSeconds = 9 * 3600, audioLimitSeconds = 30 * 3600,
                    actionsUsed = 90, actionsLimit = 400,
                    periodEndMs = refill, founderUntilMs = Instant.parse("2027-03-01T00:00:00Z").toEpochMilli()
                ),
                closedTesting = false, nowMs = now
            ),
            entries = proEntries, prefs = AiTimePrefs(), nowMs = now, orb = circleOrb,
            onPrefsChange = {}, onSeePlans = {}, onManage = {}
        )
    }

    @Test fun sheetTestingLight() = shoot("sheet_testing", false) {
        AiTimeSheetContent(
            aiTime = AiTime.from(freeUsage(audio = 720, actions = 9), closedTesting = true, nowMs = now),
            entries = freeEntries, prefs = AiTimePrefs(), nowMs = now, orb = circleOrb,
            onPrefsChange = {}, onSeePlans = {}, onManage = {}
        )
    }

    @Test fun outOfTimeLight() = shoot("out_of_time", false) {
        OutOfTimeContent(
            aiTime = AiTime.from(freeUsage(audio = 1800, actions = 30), closedTesting = false, nowMs = now),
            nowMs = now, orb = circleOrb, onSeePlans = {}, onOwnKey = {}
        )
    }

    @Test fun outOfTimeDark() = shoot("out_of_time", true) {
        OutOfTimeContent(
            aiTime = AiTime.from(freeUsage(audio = 1800, actions = 30), closedTesting = false, nowMs = now),
            nowMs = now, orb = circleOrb, onSeePlans = {}, onOwnKey = {}
        )
    }
}
