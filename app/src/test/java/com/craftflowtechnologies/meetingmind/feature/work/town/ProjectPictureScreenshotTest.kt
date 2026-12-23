package com.craftflowtechnologies.meetingmind.feature.work.town

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.work.picture.Cited
import com.craftflowtechnologies.meetingmind.core.work.picture.Fact
import com.craftflowtechnologies.meetingmind.core.work.picture.NoteKnowledge
import com.craftflowtechnologies.meetingmind.core.work.picture.PictureRow
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectNews
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPicture
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import com.craftflowtechnologies.meetingmind.core.work.picture.SourceNote
import com.craftflowtechnologies.meetingmind.core.work.picture.StepList
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMPreviewFrame
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A project's page, built from two notes that disagree, in light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h1500dp-xhdpi")
class ProjectPictureScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun state(): PictureUiState {
        val news = ProjectNews("b", "Call with the client", listOf("Your notes now disagree on launch date: 14 October or 21 October", "New to do: Send the revised quote"), 2, 0)
        val notes = listOf(
            SourceNote("a", "Planning chat", 1, NoteKnowledge(
                summary = Cited("The booking flow is designed; payments are next.", "q"),
                facts = listOf(Fact("Launch date", "14 October", "q"), Fact("Budget", "K12,000", "q")),
                steps = listOf(StepList("Booking", listOf("Customer picks a time", "Pays the deposit", "Gets a message"), "q"))
            )),
            SourceNote("b", "Call with the client", 2, NoteKnowledge(facts = listOf(Fact("Launch date", "21 October", "q"))))
        )
        val rows = listOf(
            PictureRow("t1", RowKind.TASK, "Send the revised quote", done = false),
            PictureRow("t2", RowKind.TASK, "Share the logo files", done = false, owner = "Ann"),
            PictureRow("q1", RowKind.QUESTION, "Who pays for hosting?", done = false),
            PictureRow("d1", RowKind.DECISION, "Deposits are paid up front", done = false)
        )
        val project = NotebookEntity("p", "Atlas booking app", "WORK", null, null, 1, 1, null, 0, kind = "PROJECT")
        return PictureUiState(
            loading = false,
            project = ProjectState(project, emptyList(), rows, ProjectPicture.build(notes, rows, news = news), news, locked = false, unread = 0),
            news = news
        )
    }

    private fun shoot(name: String, dark: Boolean, state: PictureUiState) {
        rule.setContent { MMPreviewFrame(dark) { ProjectPictureContent(state, PictureActions()) } }
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/work/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun page_light() = shoot("project_picture", false, state())
    @Test fun page_dark() = shoot("project_picture", true, state())
    @Test fun lockedAndEmpty_light() = shoot(
        "project_picture_locked", false,
        PictureUiState(loading = false, notice = ProjectPictureViewModel.LOCKED)
    )
}
