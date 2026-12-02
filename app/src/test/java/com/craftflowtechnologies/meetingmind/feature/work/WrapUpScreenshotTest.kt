package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.craftflowtechnologies.meetingmind.core.work.Finding
import com.craftflowtechnologies.meetingmind.core.work.FindingKind
import com.craftflowtechnologies.meetingmind.ui.theme.LocalMMTextScale
import com.craftflowtechnologies.meetingmind.ui.theme.MMTextScale
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Wrap-up with the founder's sample: four decisions, tasks, a question, two unnamed speakers and no
 * project. Light and dark, at the default font and at 1.3x, and the finished state.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h1400dp-xxhdpi", sdk = [34])
class WrapUpScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shoot(name: String, dark: Boolean, scale: Float = 1f, page: WrapUpPage = samplePage()) {
        rule.setContent {
            MMPreviewFrame(dark) { Scaled(scale) { WrapUpContent(page, noActions(), remember { SnackbarHostState() }) } }
        }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/wrapup/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun wrapup_light() = shoot("wrapup", dark = false)
    @Test fun wrapup_dark() = shoot("wrapup", dark = true)
    @Test fun wrapup_large_light() = shoot("wrapup_x13", dark = false, scale = 1.3f)
    @Test fun wrapup_large_dark() = shoot("wrapup_x13", dark = true, scale = 1.3f)
    @Test fun finished_light() = shoot("wrapup_finished", dark = false, page = samplePage(finished = true))
    @Test fun finished_dark() = shoot("wrapup_finished", dark = true, page = samplePage(finished = true))
}

/** Sets the font scale the way the system does, so text and touch sizes follow it. */
@Composable
private fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * scale),
        LocalMMTextScale provides if (scale > 1f) MMTextScale.XLarge else MMTextScale.Default
    ) { content() }
}

private fun noActions() = WrapUpActions(
    onBack = {}, onPlay = {}, onOpenPerson = {}, onChooseProject = {}, onNameSpeakers = {}, onHintDismiss = {},
    onEdit = {}, onDismissFinding = {}, onConfirmChange = {}, onUndoChange = {}, onRejectChange = {},
    onSettleMine = {}, onSettleTheirs = { _, _ -> }, onDismissSignal = {}, onAddSignal = {}, onShowAll = {},
    onAddTyped = { _, _ -> }, onShare = {}, onFollowUp = {}, onDone = {}, onReviewFollowUp = {}, onClose = {}
)

private const val DAY = 86_400_000L

private fun finding(id: String, kind: FindingKind, text: String, startMs: Long?, mine: Boolean = true, owner: String? = null, due: String? = null, dueAt: Long? = null) =
    Finding(
        id = id, meetingId = "m1", kind = kind, text = text,
        ownerName = owner, ownerIsSelf = mine && owner == null, dueText = due, dueAt = dueAt,
        confidence = 0.9f, startMs = startMs
    )

private fun samplePage(finished: Boolean = false): WrapUpPage {
    val decisions = listOf(
        // No real start time: the chip must not show 0:00.
        finding("d1", FindingKind.DECISION, "Focus only on building features necessary for Legacy Line and prioritize video content over other content types.", startMs = 0L),
        finding("d2", FindingKind.DECISION, "Send requests back to the planning step if script approval gates require updates.", startMs = 98_000L),
        finding("d3", FindingKind.DECISION, "Ship the Legacy Line beta to the three pilot churches before the end of the month, with the video library first, and review the onboarding flow with the pilot leads after the first two weeks.", startMs = null),
        finding("d4", FindingKind.DECISION, "Keep the sermon archive on the phone until the cloud copy is checked.", startMs = 412_000L),
    )
    val mine = listOf(
        finding("t1", FindingKind.ACTION, "Draft the video script outline for the pilot", startMs = 600_000L, due = "Friday"),
        finding("t2", FindingKind.ACTION, "Book the room for the review", startMs = null, dueAt = System.currentTimeMillis() + DAY),
    )
    val theirs = listOf(
        finding("t3", FindingKind.FOLLOW_UP, "Send the pricing sheet", startMs = 1_020_000L, mine = false, owner = "Ana Mendes", due = "next week"),
    )
    val questions = listOf(
        finding("q1", FindingKind.QUESTION, "Who approves the final cut?", startMs = 300_000L),
    )
    return WrapUpPage(
        title = "Building the Application for Legacy Line",
        eyebrow = "Wrap-up · 20 Nov · 17 min",
        projectLabel = "Project",
        projectName = null,
        people = emptyList(),
        keyMoments = emptyList(),
        speakerCount = 2,
        unnamedCount = 2,
        liveEmpty = false,
        hintVisible = true,
        decisions = if (finished) emptyList() else decisions,
        myTasks = if (finished) emptyList() else mine,
        theirTasks = if (finished) emptyList() else theirs,
        questions = if (finished) emptyList() else questions,
        changes = emptyList(),
        confirmedChanges = emptySet(),
        unclear = emptyList(),
        more = emptyList(),
        added = emptySet(),
        hidden = 0,
        keepCount = 8,
        finished = if (finished) WrapUpSummary(
            project = null, decisions = 4, myTasks = 2, theirTasks = 1, questions = 1, changesConfirmed = 0, changesSuggested = 0
        ) else null
    )
}
