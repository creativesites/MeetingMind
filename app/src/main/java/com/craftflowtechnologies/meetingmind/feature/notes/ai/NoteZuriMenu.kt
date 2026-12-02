package com.craftflowtechnologies.meetingmind.feature.notes.ai

import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType

/** Every AI action Zuri offers inside a note. The sheet reports the picked one; the integrator runs it. */
enum class ZuriAction {
    FOLLOW_UP, ACTIONS_TO_TASKS, OPEN_QUESTIONS, SUMMARIZE, ORGANIZE, POLISH_NOTE,
    SMALL_GROUP_GUIDE, READ_PASSAGES, PLANT_STEP, SHARE_CARD,
    PRACTISE, EXPLAIN_BACK, FILL_GAPS, CRAM_SHEET,
    KEEP_SEED, QUESTION_BACK, TIDY_WORDS,
    DEEP_SYNTHESIS, AUTOPILOT, RELATED_NOTES, READ_TO_ME
}

/** A large tile in the first-choice grid. */
data class ZuriTile(val action: ZuriAction, val label: String, val hint: String)

/** A row in the "across notes" list. [pro] shows a PRO pill. */
data class ZuriRow(val action: ZuriAction, val label: String, val hint: String, val pro: Boolean)

/**
 * What the Zuri sheet shows for one note.
 * [first] is the space's own starting set, [change] is the chip list for changing the note,
 * and [across] is for work that reaches past this note.
 */
data class ZuriMenu(
    val heading: String,
    val askHint: String,
    val first: List<ZuriTile>,
    val change: List<ZuriTile>,
    val across: List<ZuriRow>
)

object NoteZuriMenus {

    /** The menu for a note of [type] in [space]. [hasRecording] is accepted for the integrator; the menu does not change with it yet. */
    @Suppress("UNUSED_PARAMETER")
    fun forNote(type: RecordingType, space: NotebookSpace, hasRecording: Boolean): ZuriMenu {
        val first = firstFor(space)
        val firstActions = first.map { it.action }.toSet()
        val change = buildList {
            add(ZuriTile(ZuriAction.POLISH_NOTE, "Polish the whole note", "Clean headings and takeaways. Undo restores it"))
            add(ZuriTile(ZuriAction.ORGANIZE, "Organize into sections", "Sort your own sentences under headings"))
            add(ZuriTile(ZuriAction.SUMMARIZE, "Summarize", "The main points, added at the top"))
        }.filter { it.action !in firstActions } + ZuriTile(ZuriAction.READ_TO_ME, "Read it to me", "Hear the note read aloud")
        val across = listOf(
            ZuriRow(ZuriAction.DEEP_SYNTHESIS, "Deep pack across notes", "Patterns and a ready-to-send brief across related notes", pro = true),
            ZuriRow(ZuriAction.AUTOPILOT, "Autopilot", "Run recipes and create tasks on their own", pro = true),
            ZuriRow(ZuriAction.RELATED_NOTES, "Related notes", "Notes that share verses, tags or ideas", pro = false)
        )
        return ZuriMenu(
            heading = "FOR THIS " + type.displayName.uppercase(),
            askHint = askHintFor(space),
            first = first,
            change = change,
            across = across
        )
    }

    private fun askHintFor(space: NotebookSpace): String = when (space) {
        NotebookSpace.WORK -> "What did they ask for?"
        NotebookSpace.FAITH -> "Where did they talk about…?"
        NotebookSpace.LEARNING -> "Explain this like I'm new to it"
        NotebookSpace.PERSONAL -> "What have I said about…?"
    }

    private fun firstFor(space: NotebookSpace): List<ZuriTile> = when (space) {
        NotebookSpace.WORK -> listOf(
            ZuriTile(ZuriAction.FOLLOW_UP, "Draft the follow-up", "Thanks, what was agreed, who does what"),
            ZuriTile(ZuriAction.ACTIONS_TO_TASKS, "Send actions to Tasks", "The steps the note actually states"),
            ZuriTile(ZuriAction.OPEN_QUESTIONS, "What's still open", "Questions and loose ends"),
            ZuriTile(ZuriAction.SUMMARIZE, "Summarize", "The main points, added at the top")
        )
        NotebookSpace.FAITH -> listOf(
            ZuriTile(ZuriAction.SMALL_GROUP_GUIDE, "Small-group guide", "Questions, application and a prayer point"),
            ZuriTile(ZuriAction.READ_PASSAGES, "Read the passages", "The verses this note turns on"),
            ZuriTile(ZuriAction.PLANT_STEP, "Plant this week's step", "One small thing to try this week"),
            ZuriTile(ZuriAction.SHARE_CARD, "A verse card", "A card you can share")
        )
        NotebookSpace.LEARNING -> listOf(
            ZuriTile(ZuriAction.PRACTISE, "Practise this lecture", "Questions drawn from the lecture"),
            ZuriTile(ZuriAction.EXPLAIN_BACK, "Explain it back", "Say it in your own words, then check"),
            ZuriTile(ZuriAction.FILL_GAPS, "Fill a gap", "Open questions and steps that went fast"),
            ZuriTile(ZuriAction.CRAM_SHEET, "Exam cram sheet", "The key points on one page")
        )
        NotebookSpace.PERSONAL -> listOf(
            ZuriTile(ZuriAction.KEEP_SEED, "Keep a seed", "Save one idea to come back to"),
            ZuriTile(ZuriAction.QUESTION_BACK, "A question back", "One question to think on"),
            ZuriTile(ZuriAction.PLANT_STEP, "Make it a practice", "Turn this into a small habit"),
            ZuriTile(ZuriAction.TIDY_WORDS, "Just tidy my words", "Fix spelling and layout, keep your words")
        )
    }
}
