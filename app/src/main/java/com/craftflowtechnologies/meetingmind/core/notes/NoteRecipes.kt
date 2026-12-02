package com.craftflowtechnologies.meetingmind.core.notes

import com.craftflowtechnologies.meetingmind.core.model.RecordingType

/** One `##` section of a note: its heading and a one-line guidance for the model. */
data class RecipeSection(val key: String, val title: String, val guidance: String)

/**
 * The shape of a note. Every [RecordingType] belongs to exactly one recipe, so every type writes
 * its own note without a separate code path per type.
 *
 * The optional titles let the deterministic note builder use the same words as the AI prompt.
 * Null means the recipe has no such section; the builder then falls back to a neutral word.
 */
data class NoteRecipe(
    val id: String,
    val name: String,
    val types: Set<RecordingType>,
    val sections: List<RecipeSection>,
    val gistTitle: String,
    val todoTitle: String?,
    val decidedTitle: String?,
    val openTitle: String?,
    val topicsTitle: String
)

object NoteRecipes {
    private val MEETING_RECIPE = NoteRecipe(
        id = "meeting",
        name = "Meeting",
        types = setOf(RecordingType.MEETING, RecordingType.CONVERSATION),
        sections = listOf(
            RecipeSection("gist", "The gist", "One paragraph: what this was about and where it landed."),
            RecipeSection("decided", "Decided", "Each decision on its own line."),
            RecipeSection("todo", "To do", "`- [ ] task (owner, when)`, only for tasks that were said."),
            RecipeSection("discussed", "What was discussed", "A `###` heading per topic, with bullets underneath."),
            RecipeSection("open", "Still open", "Questions raised and not settled.")
        ),
        gistTitle = "The gist",
        todoTitle = "To do",
        decidedTitle = "Decided",
        openTitle = "Still open",
        topicsTitle = "What was discussed"
    )

    private val CLIENT_CALL_RECIPE = NoteRecipe(
        id = "client_call",
        name = "Client call",
        types = setOf(RecordingType.CLIENT_CALL),
        sections = listOf(
            RecipeSection("gist", "The gist", "One paragraph: why they called and where it landed."),
            RecipeSection("needs", "What they need", "What the client asked for or is worried about, in their terms."),
            RecipeSection("agreed", "What was agreed", "Decisions both sides accepted."),
            RecipeSection("actions", "Who does what, by when", "`- [ ] person: task (by when)` for each commitment."),
            RecipeSection("questions", "Questions still open", "Anything not answered on the call."),
            RecipeSection("next", "Before the next call", "What to prepare or check before the next conversation.")
        ),
        gistTitle = "The gist",
        todoTitle = "Who does what, by when",
        decidedTitle = "What was agreed",
        openTitle = "Questions still open",
        topicsTitle = "What they need"
    )

    private val ONE_ON_ONE_STANDUP_RECIPE = NoteRecipe(
        id = "one_on_one_standup",
        name = "1:1 or standup",
        types = setOf(RecordingType.ONE_ON_ONE, RecordingType.STANDUP),
        sections = listOf(
            RecipeSection("gist", "The gist", "One paragraph: how things are going and what mattered most."),
            RecipeSection("person", "Person by person", "A `###` heading per person: done, next, blocked."),
            RecipeSection("feedback", "Feedback", "Only in a 1:1, and only feedback that was given."),
            RecipeSection("agreed", "Agreed actions", "`- [ ] person: action` for each thing agreed."),
            RecipeSection("blockers", "Blockers to chase", "What is blocking someone, and who will chase it.")
        ),
        gistTitle = "The gist",
        todoTitle = "Agreed actions",
        decidedTitle = null,
        openTitle = "Blockers to chase",
        topicsTitle = "Person by person"
    )

    private val INTERVIEW_RECIPE = NoteRecipe(
        id = "interview",
        name = "Interview",
        types = setOf(RecordingType.INTERVIEW),
        sections = listOf(
            RecipeSection("gist", "The gist", "One paragraph: who was interviewed and the overall picture."),
            RecipeSection("qa", "Questions and answers", "A `###` heading per question, then the answer in short bullets."),
            RecipeSection("quotes", "Worth quoting", "Lines said word for word, each as a `> ` quote."),
            RecipeSection("followups", "Follow-ups mentioned", "Anything either side said they would send or check.")
        ),
        gistTitle = "The gist",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "Questions and answers"
    )

    private val CONSULTATION_RECIPE = NoteRecipe(
        id = "consultation",
        name = "Consultation",
        types = setOf(RecordingType.CONSULTATION),
        sections = listOf(
            RecipeSection(
                "reason", "Reason for the visit",
                "One or two sentences: why the visit happened. Record only what was said; never add a diagnosis, medicine, dose or advice."
            ),
            RecipeSection(
                "discussed", "What was discussed",
                "The points raised, as said. Record only what was said; never add a diagnosis, medicine, dose or advice."
            ),
            RecipeSection(
                "plan", "The plan, as stated",
                "The plan exactly as it was stated. Record only what was said; never add a diagnosis, medicine, dose or advice."
            ),
            RecipeSection("next", "Next steps and dates", "`- [ ]` for each step and date that was given.")
        ),
        gistTitle = "Reason for the visit",
        todoTitle = "Next steps and dates",
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "What was discussed"
    )

    private val WRITTEN_WORK_RECIPE = NoteRecipe(
        id = "written_work",
        name = "Written work",
        types = setOf(RecordingType.PROJECT_BRIEF, RecordingType.DECISION_RECORD, RecordingType.WEEKLY_REVIEW),
        sections = listOf(
            RecipeSection("gist", "The gist", "One paragraph: what this document is for and its main point."),
            RecipeSection("written", "What was written", "Follow the person's own headings and order. Keep their wording where you can.")
        ),
        gistTitle = "The gist",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "What was written"
    )

    private val LECTURE_RECIPE = NoteRecipe(
        id = "lecture",
        name = "Lecture",
        types = setOf(RecordingType.LECTURE, RecordingType.RESEARCH),
        sections = listOf(
            RecipeSection("parts", "The lecture in parts", "The lecture in order, one `###` per part."),
            RecipeSection("big_ideas", "The big ideas", "The main ideas, in a few bullets."),
            RecipeSection("formulas", "Formulas, as written", "Each formula exactly as it was written or said."),
            RecipeSection("definitions", "Definitions", "`**Term**: meaning`, one per line."),
            RecipeSection("exam", "Exam hints", "Only when the lecturer said something about exams, quoted with `> `."),
            RecipeSection("worked", "Worked examples", "Each example with its steps, as given."),
            RecipeSection("check", "Check yourself", "2–3 questions the reader can answer from these notes.")
        ),
        gistTitle = "The lecture in parts",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "The big ideas"
    )

    private val SERMON_RECIPE = NoteRecipe(
        id = "sermon",
        name = "Sermon or Bible study",
        types = setOf(RecordingType.SERMON, RecordingType.BIBLE_STUDY),
        sections = listOf(
            RecipeSection("message", "The message in one line", "One sentence: the main point of the message."),
            RecipeSection("passages", "Passages", "Scripture read or referred to, with references."),
            RecipeSection("points", "The points, in order", "The points in the order given, as `1. ` items with sub-bullets."),
            RecipeSection("said_well", "Said well", "Memorable lines, word for word, each as a `> ` quote."),
            RecipeSection("live", "Live it this week", "Only what the speaker asked people to do."),
            RecipeSection("group", "For your small group", "Questions to discuss, drawn from the message.")
        ),
        gistTitle = "The message in one line",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "The points, in order"
    )

    private val FAITH_REFLECTION_RECIPE = NoteRecipe(
        id = "faith_reflection",
        name = "Faith and reflection",
        types = setOf(
            RecordingType.DEVOTIONAL, RecordingType.PRAYER, RecordingType.PRAYER_REQUEST,
            RecordingType.TESTIMONY, RecordingType.GRATITUDE, RecordingType.REFLECTION
        ),
        sections = listOf(
            RecipeSection("words", "Your words, tidied", "Your own words, cleaned up. Keep your meaning and voice; add nothing."),
            RecipeSection("scripture", "Scripture you mentioned", "Verses you named or read, with references. Never interpret Scripture."),
            RecipeSection("grateful", "Grateful for", "Only in a gratitude note: what you named, as a short list.")
        ),
        gistTitle = "Your words, tidied",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "Scripture you mentioned"
    )

    private val JOURNAL_MEMO_RECIPE = NoteRecipe(
        id = "journal_memo",
        name = "Journal, memo or dictation",
        types = setOf(RecordingType.JOURNAL, RecordingType.VOICE_MEMO, RecordingType.DICTATION),
        sections = listOf(
            RecipeSection("words", "Your words, tidied", "Your own words, cleaned up without changing what you meant."),
            RecipeSection("reminders", "Reminders you gave yourself", "Only in a memo: things you asked yourself to remember or do."),
            RecipeSection("come_back", "Something to come back to", "One thing worth returning to, in your words.")
        ),
        gistTitle = "Your words, tidied",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "Reminders you gave yourself"
    )

    private val IDEAS_RECIPE = NoteRecipe(
        id = "ideas",
        name = "Ideas",
        types = setOf(RecordingType.IDEA, RecordingType.BRAINSTORM),
        sections = listOf(
            RecipeSection("idea", "The idea in one line", "One sentence: the core idea."),
            RecipeSection("every", "Every idea", "Each idea on its own bullet, half-formed ones too, grouped under short bold labels."),
            RecipeSection("questions", "Questions it raises", "Open questions the idea or brainstorm leaves."),
            RecipeSection("next", "The next tiny step", "One small, concrete action to take next.")
        ),
        gistTitle = "The idea in one line",
        todoTitle = null,
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "Every idea"
    )

    private val TALKS_GENERAL_RECIPE = NoteRecipe(
        id = "talks_general",
        name = "Talk, how-to or general",
        types = setOf(RecordingType.MOTIVATION, RecordingType.LIFE_SKILLS, RecordingType.GENERAL, RecordingType.CUSTOM),
        sections = listOf(
            RecipeSection("big_idea", "The big idea", "One paragraph: the main idea of the talk or lesson."),
            RecipeSection("remember", "Worth remembering", "Memorable lines, word for word, each as a `> ` quote."),
            RecipeSection("steps", "Steps", "How-to only: the steps in order, as `1. ` items."),
            RecipeSection("mistakes", "Mistakes to avoid", "How-to only: the pitfalls that were mentioned."),
            RecipeSection("try", "Try this week", "`- [ ]` for each thing the speaker suggested trying.")
        ),
        gistTitle = "The big idea",
        todoTitle = "Try this week",
        decidedTitle = null,
        openTitle = null,
        topicsTitle = "Worth remembering"
    )

    /** All twelve recipes, in the order they are described in the product plan. */
    val all: List<NoteRecipe> = listOf(
        MEETING_RECIPE,
        CLIENT_CALL_RECIPE,
        ONE_ON_ONE_STANDUP_RECIPE,
        INTERVIEW_RECIPE,
        CONSULTATION_RECIPE,
        WRITTEN_WORK_RECIPE,
        LECTURE_RECIPE,
        SERMON_RECIPE,
        FAITH_REFLECTION_RECIPE,
        JOURNAL_MEMO_RECIPE,
        IDEAS_RECIPE,
        TALKS_GENERAL_RECIPE
    )

    private val byType: Map<RecordingType, NoteRecipe> =
        all.flatMap { recipe -> recipe.types.map { it to recipe } }.toMap()

    /** The recipe for [t]. Every type maps to exactly one recipe, so this never throws. */
    fun forType(t: RecordingType): NoteRecipe = byType[t] ?: TALKS_GENERAL_RECIPE
}
