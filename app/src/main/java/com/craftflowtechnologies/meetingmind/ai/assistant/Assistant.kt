package com.craftflowtechnologies.meetingmind.ai.assistant

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiFunctionCall
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.cloud.AiStreamEvent
import com.craftflowtechnologies.meetingmind.ai.cloud.ThinkingLevel
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.common.describeFailure
import com.craftflowtechnologies.meetingmind.ai.common.isRetryable
import com.craftflowtechnologies.meetingmind.ai.faith.Prompts
import com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter
import com.craftflowtechnologies.meetingmind.ai.routing.ResolvedLanguageModel
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject

/**
 * The notes and Faith assistant (PLAN M2; Faith spec slice D): a chat that can read the note, its
 * recording, the Bible and the person's other notes, and change things — inserts and new items at
 * once with Undo, replacements and deletions only after the person confirms.
 */
enum class AssistantTool(val id: String, val kind: Kind, val signature: String, val doc: String) {
    READ_NOTE("read_note", Kind.READ, "{\"note_id\": string|null}", "The open note's blocks, with ids. With note_id, the text of any note the person has."),
    SEARCH_NOTES("search_notes", Kind.READ, "{\"query\": string}", "Search the person's other notes; titles and excerpts."),
    READ_TRANSCRIPT("read_transcript", Kind.READ, "{\"query\": string|null}", "Passages of the note's recording with [mm:ss]; the most relevant to query, or an overview when null."),
    GET_VERSES("get_verses", Kind.READ, "{\"reference\": string, \"translation\": string|null}", "The text of a Bible passage from the app's Bible."),
    CROSS_REFERENCES("get_cross_references", Kind.READ, "{\"reference\": string}", "Cross references for a verse (Open Bible)."),
    COMMENTARY("get_commentary", Kind.READ, "{\"reference\": string, \"source\": \"matthew-henry\"|\"jamieson-fausset-brown\"|\"adam-clarke\"|\"john-gill\"|\"tyndale\"|null}", "Public-domain commentary on a passage."),
    COMPARE_TRANSLATIONS("compare_translations", Kind.READ, "{\"reference\": string}", "The passage in the translations on this phone."),
    ORIGINAL("get_original", Kind.READ, "{\"reference\": string}", "The verse's Hebrew or Greek words, each with transliteration, lemma, grammar and dictionary meaning (from STEPBible, if the person has downloaded it)."),
    INSERT_BLOCKS("insert_blocks", Kind.WRITE, "{\"markdown\": string, \"after_block_id\": string|null}", "Add Markdown to the note (at the end, or after a block). Never verse text."),
    INSERT_SCRIPTURE("insert_scripture", Kind.WRITE, "{\"reference\": string}", "Add a Bible passage block; the app fills in the real text."),
    REPLACE_BLOCKS("replace_blocks", Kind.CONFIRM, "{\"block_ids\": [string], \"markdown\": string}", "Replace blocks with new Markdown. The person confirms first."),
    DELETE_BLOCKS("delete_blocks", Kind.CONFIRM, "{\"block_ids\": [string]}", "Remove blocks. The person confirms first."),
    LIST_TASKS("list_tasks", Kind.READ, "{\"project\": string|null, \"person\": string|null, \"status\": \"open\"|\"done\"|\"all\"|null, \"overdue\": boolean|null}", "Tasks from the person's task list, with ids, due dates and people. Filter by project, person, status or overdue."),
    LIST_UPCOMING_REMINDERS("list_upcoming_reminders", Kind.READ, "{}", "Upcoming scheduled task reminders and due items sorted chronologically."),
    CREATE_TASK("create_task", Kind.WRITE, "{\"title\": string, \"due\": \"YYYY-MM-DD\"|null, \"remind_at\": \"YYYY-MM-DDTHH:MM\"|null, \"person\": string|null, \"kind\": \"task\"|\"apply\"|\"prayer\"|\"follow_up\"|null, \"project_id\": string|null}", "Add a task (with an optional reminder). With project_id, the task joins that project."),
    COMPLETE_TASK("complete_task", Kind.WRITE, "{\"task_id\": string}", "Mark an open task (an id from list_tasks) as completed."),
    CREATE_NOTE("create_note", Kind.WRITE, "{\"title\": string, \"markdown\": string, \"project_id\": string|null}", "Create a new note. With project_id, the note is filed in that project."),
    LIST_PRAYER_REQUESTS("list_prayer_requests", Kind.READ, "{}", "The person's open prayer requests from their prayer list, with ids."),
    CREATE_PRAYER_REQUEST("create_prayer_request", Kind.WRITE, "{\"title\": string, \"markdown\": string|null}", "Add a new prayer request to the person's prayer list."),
    MARK_PRAYER_ANSWERED("mark_prayer_answered", Kind.WRITE, "{\"request_id\": string}", "Mark an open prayer request (an id from list_prayer_requests) as answered."),
    LIST_COURSES("list_courses", Kind.READ, "{}", "The student's learning courses, subject domains, lecture counts, and due reviews."),
    GET_STUDY_CONCEPTS("get_study_concepts", Kind.READ, "{\"query\": string|null}", "Key concepts, definitions, formulas, exam importance, and mastery states from the open lecture or across study sessions."),
    CREATE_FLASHCARDS("create_flashcards", Kind.WRITE, "{\"cards\": [{\"prompt\": string, \"answer\": string, \"type\": \"RECALL\"|\"WORKED_PROBLEM\"|\"TEACH_BACK\"}], \"topic\": string|null}", "Create active-recall flashcards or practice questions in the open lecture or a topic deck."),
    CREATE_COURSE("create_course", Kind.WRITE, "{\"name\": string, \"code\": string|null, \"domain\": string|null}", "Create a new learning course (and link the open lecture note if any)."),
    CREATE_EXAM_GOAL("create_exam_goal", Kind.WRITE, "{\"title\": string, \"days_from_now\": string|null, \"target_grade\": string|null}", "Create an upcoming exam goal countdown."),

    // Work: project scope. Reads are free; writes apply at once with Undo (through ChangeApplier);
    // CONFIRM tools only apply when the person taps the proposal.
    READ_PROJECT("read_project", Kind.READ, "{\"project\": string|null}", "A project (the one in view when project is null): name, status, counts, open and overdue tasks, owners and next deadline."),
    LIST_PROJECT_ITEMS("list_project_items", Kind.READ, "{\"kind\": \"DECISION\"|\"RISK\"|\"QUESTION\"|\"REQUIREMENT\"|\"COMMITMENT\"|null, \"project\": string|null}", "Decisions, risks, questions and requirements of the project, each with an id, status and source."),
    SEARCH_PROJECT("search_project", Kind.READ, "{\"query\": string, \"project\": string|null}", "Notes and items in the project that match the query, with ids and excerpts."),
    UPDATE_TASK("update_task", Kind.WRITE, "{\"task_id\": string, \"due\": \"YYYY-MM-DD\"|\"YYYY-MM-DDTHH:MM\"|\"none\"|null, \"remind_at\": \"YYYY-MM-DDTHH:MM\"|\"none\"|null, \"owner\": string|\"me\"|null, \"title\": string|null, \"notes\": string|null, \"priority\": 1|2|3|4|null, \"repeat\": \"daily\"|\"weekdays\"|\"weekly\"|\"monthly\"|\"none\"|null, \"state\": \"doing\"|\"to_do\"|null, \"project_id\": string|null}", "Change a task: its date and time, reminder, owner, title, notes, priority (1 is most urgent), repeat, whether it is being done, or its project. Only the fields given change."),
    FILE_NOTE("file_note", Kind.WRITE, "{\"note_id\": string, \"project_id\": string}", "File an existing note into a project."),
    APPEND_TO_NOTE("append_to_note", Kind.WRITE, "{\"note_id\": string, \"markdown\": string}", "Add Markdown to the end of any note."),
    CLOSE_TASKS("close_tasks", Kind.CONFIRM, "{\"task_ids\": [string], \"reason\": string}", "Mark tasks done. The person taps to apply."),
    SET_ITEM_STATUS("set_item_status", Kind.CONFIRM, "{\"item_id\": string, \"status\": \"ACTIVE\"|\"SUPERSEDED\"|\"REVERSED\"|\"ANSWERED\"|\"DROPPED\"|\"COMPLETED\"|\"CANCELLED\"|\"CLOSED\", \"reason\": string}", "Set a decision, risk, question or commitment to a new status. The person taps to apply."),
    MERGE_TASKS("merge_tasks", Kind.CONFIRM, "{\"keep_id\": string, \"merge_ids\": [string]}", "Merge duplicate tasks into one. The person taps to apply."),
    DELETE_TASKS("delete_tasks", Kind.CONFIRM, "{\"task_ids\": [string]}", "Move tasks to the Trash. The person taps to apply."),
    CREATE_PROJECT("create_project", Kind.WRITE, "{\"name\": string}", "Make a new Work project. Returns its id, to add things to."),
    ADD_ITEM("add_item", Kind.WRITE, "{\"kind\": \"DECISION\"|\"QUESTION\"|\"RISK\"|\"REQUIREMENT\"|\"COMMITMENT\", \"text\": string, \"project_id\": string|null, \"owner\": string|null, \"reason\": string|null, \"severity\": \"LOW\"|\"MEDIUM\"|\"HIGH\"|null}", "Record a decision, open question, risk, requirement or promise in a project."),
    UPDATE_ITEM("update_item", Kind.WRITE, "{\"item_id\": string, \"text\": string|null, \"owner\": string|null, \"reason\": string|null, \"severity\": \"LOW\"|\"MEDIUM\"|\"HIGH\"|null, \"due\": \"YYYY-MM-DD\"|null}", "Change the words, owner, reason, severity or date of a recorded decision, question, risk, requirement or promise."),
    CHOOSE_FACT("choose_fact", Kind.WRITE, "{\"project_id\": string|null, \"fact\": string, \"value\": string}", "Record the right value of a fact when the person says what it is: one the notes already give, or a correction in the person's own words."),
    CHANGE_PAGE("change_page", Kind.WRITE, "{\"project_id\": string|null, \"part\": string, \"action\": \"hide\"|\"show\"|\"top\"|\"up\"|\"down\"|\"bottom\"|\"pin\"|\"unpin\"|\"add\"|\"remove\"}", "Rearrange a project's page: hide, show, move or pin one of its parts (Where it stands, Key facts, How it works, Questions, Answered, Decided, Watch out, What it must do, Tables, Code, Built with, Ideas, Not said yet), or add a chart or list (Figures, Done each week, Open tasks by person, Tasks by state, Meetings each week, Table of open tasks, Dates ahead, Who has what)."),
    MAKE_PAGE("make_page", Kind.WRITE, "{\"project_id\": string|null, \"request\": string}", "Make a new page from a project for someone to read, such as an update for a client or a page for the board. The request says who it is for and what to show."),
    ORGANISE_NOTE("organise_note", Kind.WRITE, "{\"note_id\": string, \"heading\": string|\"none\"|null, \"out_of_date\": boolean|null}", "Put a project's note under a heading on its Notes page, or mark it as possibly out of date so newer notes are used instead. The note's words do not change."),

    FREE_TIMES("free_times", Kind.READ, "{\"day\": \"YYYY-MM-DD\"|null, \"minutes\": number|null, \"part\": \"morning\"|\"afternoon\"|null}", "Times the person is free, on one day or in the next seven days. Other people's calendars can't be seen."),
    BOOK_MEETING("book_meeting", Kind.CONFIRM, "{\"title\": string, \"start\": \"YYYY-MM-DDTHH:MM\", \"minutes\": number|null, \"people\": [string], \"agenda\": string|null}", "Put a meeting in the person's calendar and invite the people with an email address. The person taps to book it."),
    REMEMBER("remember", Kind.WRITE, "{\"text\": string, \"project_id\": string|null}", "Keep something the person told you, for every later conversation: a name they use, a preference, a rule. Only when they ask you to remember or tell you how they want things."),
    FORGET("forget", Kind.WRITE, "{\"text\": string}", "Forget something you were told to remember."),
    TRACK("track", Kind.WRITE, "{\"what\": string, \"columns\": [string], \"project_id\": string|null}", "Keep a list on a project's page that fills itself from its notes, like every supplier quote."),
    DRAFT_MESSAGE("draft_message", Kind.WRITE, "{\"to\": string|null, \"subject\": string|null, \"text\": string}", "Write a message for the person to send: a nudge, a follow-up, an update. It is shown with a Send button; you never send it."),

    // Work, from anywhere in Work: no project has to be open. Every line these return starts with
    // the id to cite or act on.
    LIST_PROJECTS("list_projects", Kind.READ, "{}", "Every Work project with its id, status, open and overdue task counts, and next deadline."),
    FIND_PERSON("find_person", Kind.READ, "{\"name\": string}", "A person in the people list: who they are, the tasks they own, what they owe the person and what the person owes them, and recent meetings with them."),
    LIST_MEETINGS("list_meetings", Kind.READ, "{\"when\": \"today\"|\"week\"|\"recent\"|null}", "Meetings on the calendar today or in the next seven days with who is in them, or (recent) recorded meetings with their summaries."),
    LIST_WORK_ITEMS("list_work_items", Kind.READ, "{\"kind\": \"DECISION\"|\"RISK\"|\"QUESTION\"|\"REQUIREMENT\"|\"COMMITMENT\"|null, \"project\": string|null, \"person\": string|null, \"open\": boolean|null}", "Decisions, risks, questions, requirements and promises across all Work projects, each with an id, status, project and due date."),
    SEARCH_WORK("search_work", Kind.READ, "{\"query\": string, \"project\": string|null}", "Search Work notes, recordings and items. Each result names its source, to cite."),
    GET_BRIEF("get_brief", Kind.READ, "{\"project\": string|null, \"person\": string|null}", "What matters now for a project or a person: open items with the words they came from, recent meetings and recent changes. Read this before preparing someone for a meeting.");

    enum class Kind { READ, WRITE, CONFIRM }

    companion object {
        private const val PROJECT_ARG = "Optional project id or name; omit for the project in view."

        /** Reads that work across all of Work, with no project open. */
        val WORK_WIDE: Set<AssistantTool> get() = setOf(LIST_PROJECTS, FIND_PERSON, LIST_MEETINGS, LIST_WORK_ITEMS, SEARCH_WORK, GET_BRIEF)

        fun byId(id: String) = entries.firstOrNull { it.id == id.trim().lowercase() }

        fun describe(tools: Collection<AssistantTool>) = tools.joinToString("\n") { "- ${it.id} ${it.signature}: ${it.doc}" }

        /** Official Gemini `tools: [{ functionDeclarations: [...] }]` JSON payload for native tool calling. */
        fun nativeDeclarationsJson(tools: Collection<AssistantTool>): String {
            val decls = JSONArray()
            tools.forEach { t -> decls.put(declarationFor(t)) }
            return JSONArray().put(JSONObject().put("functionDeclarations", decls)).toString()
        }

        private fun declarationFor(tool: AssistantTool): JSONObject {
            val props = JSONObject()
            val required = JSONArray()
            fun str(name: String, desc: String, req: Boolean = false) {
                props.put(name, JSONObject().put("type", "string").put("description", desc))
                if (req) required.put(name)
            }
            fun strArr(name: String, desc: String, req: Boolean = false) {
                props.put(name, JSONObject().put("type", "array").put("items", JSONObject().put("type", "string")).put("description", desc))
                if (req) required.put(name)
            }
            fun bool(name: String, desc: String) {
                props.put(name, JSONObject().put("type", "boolean").put("description", desc))
            }
            when (tool) {
                LIST_PRAYER_REQUESTS, LIST_COURSES, LIST_UPCOMING_REMINDERS -> Unit
                READ_NOTE -> str("note_id", "Optional id of any note to read; omit for the open note.")
                LIST_TASKS -> {
                    str("project", "Optional project id or name.")
                    str("person", "Optional person name.")
                    str("status", "Optional: open (default), done, or all.")
                    bool("overdue", "Optional: true for tasks past their due date only.")
                }
                READ_PROJECT -> str("project", PROJECT_ARG)
                LIST_PROJECT_ITEMS -> {
                    str("kind", "Optional kind: DECISION, RISK, QUESTION, REQUIREMENT or COMMITMENT.")
                    str("project", PROJECT_ARG)
                }
                SEARCH_PROJECT -> {
                    str("query", "Keywords to search in the project.", req = true)
                    str("project", PROJECT_ARG)
                }
                LIST_PROJECTS -> Unit
                FIND_PERSON -> str("name", "The person's name, or part of it.", req = true)
                LIST_MEETINGS -> str("when", "Optional: today (default), week, or recent for recorded meetings.")
                LIST_WORK_ITEMS -> {
                    str("kind", "Optional kind: DECISION, RISK, QUESTION, REQUIREMENT or COMMITMENT.")
                    str("project", "Optional project id or name.")
                    str("person", "Optional person name: items they own or are owed.")
                    bool("open", "Optional: true for items still open only.")
                }
                SEARCH_WORK -> {
                    str("query", "Keywords to search for.", req = true)
                    str("project", "Optional project id or name to search inside.")
                }
                GET_BRIEF -> {
                    str("project", "Project id or name. Give this or person.")
                    str("person", "Person name. Give this or project.")
                }
                UPDATE_TASK -> {
                    str("task_id", "Id returned by list_tasks.", req = true)
                    str("due", "New due date YYYY-MM-DD, with a time as YYYY-MM-DDTHH:MM, or none to take the date off.")
                    str("remind_at", "When to remind, YYYY-MM-DDTHH:MM, or none to take the reminder off.")
                    str("owner", "New owner's name, or me when it is the person's own.")
                    str("title", "New task title.")
                    str("notes", "Details to keep on the task.")
                    str("priority", "1 (most urgent) to 4 (none).")
                    str("repeat", "daily, weekdays, weekly, monthly, or none.")
                    str("state", "doing, or to_do.")
                    str("project_id", "Project to move the task into.")
                }
                FILE_NOTE -> {
                    str("note_id", "Id of the note to file.", req = true)
                    str("project_id", "Id of the project to file it in.", req = true)
                }
                APPEND_TO_NOTE -> {
                    str("note_id", "Id of the note to add to.", req = true)
                    str("markdown", "Markdown to append.", req = true)
                }
                CLOSE_TASKS -> {
                    strArr("task_ids", "Ids of the tasks to mark done.", req = true)
                    str("reason", "Why they are done, in a few words.", req = true)
                }
                SET_ITEM_STATUS -> {
                    str("item_id", "Id from list_project_items.", req = true)
                    str("status", "The new status.", req = true)
                    str("reason", "Why, in a few words.", req = true)
                }
                MERGE_TASKS -> {
                    str("keep_id", "Id of the task to keep.", req = true)
                    strArr("merge_ids", "Ids of the duplicate tasks to merge into it.", req = true)
                }
                DELETE_TASKS -> strArr("task_ids", "Ids of the tasks to move to the Trash.", req = true)
                CREATE_PROJECT -> str("name", "The project's name, in the person's words.", req = true)
                ADD_ITEM -> {
                    str("kind", "DECISION, QUESTION, RISK, REQUIREMENT or COMMITMENT.", req = true)
                    str("text", "What was decided, asked, feared, needed or promised, in one sentence.", req = true)
                    str("project_id", "Project id or name; omit for the project in view.")
                    str("owner", "Who holds it, when that is known.")
                    str("reason", "Why, when the person said why.")
                    str("severity", "For a risk: LOW, MEDIUM or HIGH.")
                }
                UPDATE_ITEM -> {
                    str("item_id", "Id from list_project_items or list_work_items.", req = true)
                    str("text", "The new words.")
                    str("owner", "The new owner's name, or me.")
                    str("reason", "Why it was decided.")
                    str("severity", "LOW, MEDIUM or HIGH.")
                    str("due", "New date YYYY-MM-DD.")
                }
                CHOOSE_FACT -> {
                    str("project_id", "Project id or name; omit for the project in view.")
                    str("fact", "The fact's name as the project shows it, such as Launch date.", req = true)
                    str("value", "The value that is right.", req = true)
                }
                CHANGE_PAGE -> {
                    str("project_id", "Project id or name; omit for the project in view.")
                    str("part", "The part's name as the page shows it.", req = true)
                    str("action", "hide, show, top, up, down, bottom, pin, unpin, add or remove.", req = true)
                }
                MAKE_PAGE -> {
                    str("project_id", "Project id or name; omit for the project in view.")
                    str("request", "Who the page is for and what it should show, in the person's words.", req = true)
                }
                FREE_TIMES -> {
                    str("day", "One day, YYYY-MM-DD; omit for the next seven days.")
                    str("minutes", "How long, in minutes. 30 when not said.")
                    str("part", "morning or afternoon, or omit.")
                }
                BOOK_MEETING -> {
                    str("title", "The meeting's title.", req = true)
                    str("start", "When it starts, YYYY-MM-DDTHH:MM.", req = true)
                    str("minutes", "How long, in minutes. 30 when not said.")
                    strArr("people", "Names from the people list.", req = false)
                    str("agenda", "What to cover, one thing on each line.")
                }
                REMEMBER -> {
                    str("text", "What to remember, in one plain sentence.", req = true)
                    str("project_id", "Only when it holds for one project.")
                }
                FORGET -> str("text", "What to forget, as it was remembered.", req = true)
                TRACK -> {
                    str("what", "What to look for, in the person's words.", req = true)
                    strArr("columns", "Two to four short column names, only when they said what to note.")
                    str("project_id", PROJECT_ARG)
                }
                DRAFT_MESSAGE -> {
                    str("to", "Who it is for, by name.")
                    str("subject", "A subject, for an email.")
                    str("text", "The message, ready to send, in the person's voice.", req = true)
                }
                ORGANISE_NOTE -> {
                    str("note_id", "The note's id.", req = true)
                    str("heading", "The heading to put it under, or none to take it out.")
                    bool("out_of_date", "true when the note may be out of date, false when it is right again.")
                }
                SEARCH_NOTES -> str("query", "Keywords to search in the user's other notes.", req = true)
                READ_TRANSCRIPT -> str("query", "Topic or question to focus on, or omit for an overview.")
                GET_STUDY_CONCEPTS -> str("query", "Optional topic, concept name, or course filter.")
                GET_VERSES -> {
                    str("reference", "Scripture reference such as John 15:1-8.", req = true)
                    str("translation", "Optional Bible translation abbreviation.")
                }
                CROSS_REFERENCES, COMPARE_TRANSLATIONS, ORIGINAL, INSERT_SCRIPTURE ->
                    str("reference", "Scripture reference such as Romans 8:28.", req = true)
                COMMENTARY -> {
                    str("reference", "Scripture reference.", req = true)
                    str("source", "Optional commentary id: matthew-henry, jamieson-fausset-brown, adam-clarke, john-gill, or tyndale.")
                }
                INSERT_BLOCKS -> {
                    str("markdown", "Clean Markdown blocks to insert (never full quoted Bible verse text).", req = true)
                    str("after_block_id", "Optional target block id to insert after; omit to append.")
                }
                REPLACE_BLOCKS -> {
                    strArr("block_ids", "Existing block ids to replace.", req = true)
                    str("markdown", "Replacement Markdown content.", req = true)
                }
                DELETE_BLOCKS -> strArr("block_ids", "Existing block ids to remove.", req = true)
                CREATE_TASK -> {
                    str("title", "Short actionable task title.", req = true)
                    str("due", "Optional due date YYYY-MM-DD.")
                    str("remind_at", "Optional reminder ISO timestamp YYYY-MM-DDTHH:MM.")
                    str("person", "Optional owner or person involved.")
                    str("kind", "Optional task kind: task, apply, prayer, or follow_up.")
                    str("project_id", "Optional project id to add the task to.")
                }
                COMPLETE_TASK -> str("task_id", "Id returned by list_tasks.", req = true)
                CREATE_NOTE -> {
                    str("title", "Title for the new note.", req = true)
                    str("markdown", "Body content in clean Markdown.", req = true)
                    str("project_id", "Optional project id to file the note in.")
                }
                CREATE_PRAYER_REQUEST -> {
                    str("title", "Short prayer request title.", req = true)
                    str("markdown", "Optional details in Markdown.")
                }
                MARK_PRAYER_ANSWERED -> str("request_id", "Id returned by list_prayer_requests.", req = true)
                CREATE_FLASHCARDS -> {
                    val cardProps = JSONObject()
                        .put("prompt", JSONObject().put("type", "string").put("description", "Question or active-recall prompt."))
                        .put("answer", JSONObject().put("type", "string").put("description", "Model answer or worked explanation."))
                        .put("type", JSONObject().put("type", "string").put("description", "RECALL, WORKED_PROBLEM, or TEACH_BACK."))
                    props.put(
                        "cards",
                        JSONObject()
                            .put("type", "array")
                            .put("description", "Flashcards or practice questions to add.")
                            .put("items", JSONObject().put("type", "object").put("properties", cardProps))
                    )
                    str("topic", "Optional topic title if no lecture note is open.")
                }
                CREATE_COURSE -> {
                    str("name", "Course name, e.g. Linear Algebra.", req = true)
                    str("code", "Optional course code, e.g. MATH 204.")
                    str("domain", "Optional subject domain: MATH_QUANT, CS_PROGRAMMING, SCIENCE_LAB, MEDICINE_HEALTH, LAW_CASE, BUSINESS_FINANCE, HUMANITIES_ESSAY, LANGUAGE_FLUENCY, EXAM_CERT, or GENERAL_ACADEMIC.")
                }
                CREATE_EXAM_GOAL -> {
                    str("title", "Exam title, e.g. Midterm Exam.", req = true)
                    str("days_from_now", "Optional days until the exam, e.g. 14.")
                    str("target_grade", "Optional target grade, e.g. A.")
                }
            }
            val schema = JSONObject().put("type", "object").put("properties", props)
            if (required.length() > 0) schema.put("required", required)
            return JSONObject()
                .put("name", tool.id)
                .put("description", tool.doc)
                .put("parameters", schema)
        }
    }
}

data class ToolCall(val tool: AssistantTool, val args: JSONObject) {
    fun str(key: String): String? = args.optString(key).takeIf { args.has(key) && !args.isNull(key) && it.isNotBlank() }
    fun list(key: String): List<String> = args.optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) }.filter { it.isNotBlank() } }.orEmpty()
}

data class ModelTurn(val say: String, val calls: List<ToolCall>, val unknownTools: List<String> = emptyList())

object AssistantProtocol {
    /** Lenient: fenced or bare JSON, or plain prose (treated as a reply with no calls). */
    fun parse(raw: String): ModelTurn {
        val text = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val start = text.indexOf('{')
        val end = text.lastIndexOf('}')
        val json = if (start >= 0 && end > start) runCatching { JSONObject(text.substring(start, end + 1)) }.getOrNull() else null
        if (json == null || (!json.has("say") && !json.has("calls"))) return ModelTurn(raw.trim(), emptyList())
        val calls = mutableListOf<ToolCall>()
        val unknown = mutableListOf<String>()
        val arr = json.optJSONArray("calls") ?: JSONArray()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            val name = c.optString("tool")
            val tool = AssistantTool.byId(name)
            if (tool == null) unknown += name else calls += ToolCall(tool, c.optJSONObject("args") ?: JSONObject())
        }
        return ModelTurn(json.optString("say").trim(), calls, unknown)
    }
}

/** What the assistant is working on: shown in its header and given to the model. */
data class AssistantScope(
    val title: String,
    val faith: Boolean,
    /** "Sermon", "Meeting", "Your library"… */
    val kindLabel: String,
    val noteId: String? = null,
    val meetingId: String? = null,
    val sermon: Boolean = false,
    val today: String = "",
    val learning: Boolean = false,
    val subjectDomain: String? = null,
    /** The project Zuri works in, when opened from a project page. Enables the project tools. */
    val projectId: String? = null,
    /** A confidential project: its turns never reach the cloud model. */
    val projectConfidential: Boolean = false,
    /** The space chip: which part of Work, Personal, Faith or Learning Zuri reads and changes. */
    val space: AssistantSpace = AssistantSpace.EVERYTHING,
    /** What is on screen where Zuri was opened, so "this" means the right note, task or person. */
    val focus: String? = null
) {
    /** Zuri is working in Work: a project is open, or the space chip says Work. Never true in Faith. */
    val work: Boolean get() = !faith && (projectId != null || space == AssistantSpace.WORK)
}

/** A message Zuri wrote for the person to send themselves. */
data class MessageDraft(val subject: String, val body: String, val personId: String? = null)

/** A change the assistant made or proposes, shown as a card under its reply. */
data class AssistantAction(
    val id: String,
    val label: String,
    /** What will change, for confirmation cards. */
    val preview: String? = null,
    val needsConfirmation: Boolean = false,
    val state: State = if (needsConfirmation) State.PENDING else State.APPLIED,
    /** Where it leads: a note or task id to open. */
    val openNoteId: String? = null,
    val openTaskId: String? = null,
    /** A message to send. Shown whole, with Send and Copy; nothing has been sent. */
    val draft: MessageDraft? = null
) {
    enum class State { PENDING, APPLIED, UNDONE, DISCARDED }
}

/** The app side: runs read tools and applies write tools against the real note, Bible and tasks. */
interface AssistantHost {
    val scope: AssistantScope
    /** A short outline of the note for the prompt: ids, types and first words. */
    suspend fun outline(): String
    suspend fun read(call: ToolCall): ToolResult
    suspend fun write(call: ToolCall): Pair<ToolResult, AssistantAction>
    /** Called once per turn, before any tool runs: [cloud] is true when this turn goes to the cloud model. */
    suspend fun beginTurn(cloud: Boolean) {}
    /** What the person told Zuri to remember and holds here. Nothing kept for a locked project when [cloud]. */
    suspend fun remembered(cloud: Boolean): List<String> = emptyList()
}

/** [chip] is what the person sees ("Read John 15:1–8"); [text] is what the model gets back. */
data class ToolResult(
    val chip: String,
    val text: String,
    val ok: Boolean = true,
    /** The notes, recordings and tasks [text] was read from, so the answer can link to them. */
    val sources: List<AskSource> = emptyList()
)

/** Live execution telemetry for a single tool invocation shown as a status pill. */
data class AssistantToolStep(
    val id: String,
    val label: String,
    val state: State = State.RUNNING
) {
    enum class State { RUNNING, DONE, FAILED }
}

data class AssistantMessage(
    val fromUser: Boolean,
    val text: String,
    val activity: List<String> = emptyList(),
    val actions: List<AssistantAction> = emptyList(),
    val error: Boolean = false,
    /** Only meaningful when [error]: whether asking again could plausibly help. False means the
     * person needs to change something (a key, a quota, a setting) before trying again. */
    val retryable: Boolean = true,
    /** Which service answered ("Gemini" or "DeepSeek"), for subtle provenance. */
    val provider: String? = null,
    /** Collapsible reasoning trace when the model emits thinking deltas. */
    val thinking: String? = null,
    /** Live tool execution telemetry pills (with running/done/failed indicators). */
    val toolSteps: List<AssistantToolStep> = emptyList(),
    /** True while SSE response tokens are still arriving. */
    val streaming: Boolean = false,
    /** Set when the phone's model answered instead of the cloud one: what happened and what to do about it. */
    val notice: String? = null,
    /** Where the answer came from. Those it names come first; see [ZuriRules.shownSources]. */
    val sources: List<AskSource> = emptyList()
)

/** Live UI snapshot emitted by [AssistantEngine.replyStream]. */
data class AssistantTurnState(
    val message: AssistantMessage,
    val statusLabel: String = "Thinking",
    val done: Boolean = false
)

class AssistantEngine(
    private val transport: GeminiTransport,
    private val host: AssistantHost,
    private val maxRounds: Int = 5,
    private val model: String = DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL,
    private val localModelProvider: (suspend () -> ResolvedLanguageModel?)? = null,
    private val forceLocal: Boolean = false,
    /** Why [forceLocal] is set, when it is: the person chose on-device mode, or this note stays on the phone. */
    private val forcedWhy: ZuriRules.PhoneWhy = ZuriRules.PhoneWhy.OFFLINE_CHOSEN
) {
    fun scopedTools(): List<AssistantTool> = toolsFor(host.scope)

    companion object {
        /**
         * The tools Zuri is offered in [scope]. In Work she gets the Work-wide reads and no Bible
         * tools. The project reads take a project by name, so they are offered anywhere in Work.
         */
        fun toolsFor(scope: AssistantScope): List<AssistantTool> = AssistantTool.entries.filter { t ->
            when (t) {
                AssistantTool.READ_NOTE -> scope.noteId != null || scope.work
                AssistantTool.INSERT_BLOCKS, AssistantTool.REPLACE_BLOCKS, AssistantTool.DELETE_BLOCKS -> scope.noteId != null
                AssistantTool.INSERT_SCRIPTURE -> scope.noteId != null && !scope.learning && !scope.work
                AssistantTool.READ_TRANSCRIPT -> scope.meetingId != null
                AssistantTool.LIST_PRAYER_REQUESTS, AssistantTool.CREATE_PRAYER_REQUEST, AssistantTool.MARK_PRAYER_ANSWERED -> scope.faith
                AssistantTool.GET_VERSES, AssistantTool.CROSS_REFERENCES, AssistantTool.COMMENTARY, AssistantTool.COMPARE_TRANSLATIONS, AssistantTool.ORIGINAL ->
                    (!scope.learning || scope.faith) && !scope.work
                AssistantTool.LIST_COURSES, AssistantTool.GET_STUDY_CONCEPTS, AssistantTool.CREATE_FLASHCARDS, AssistantTool.CREATE_COURSE, AssistantTool.CREATE_EXAM_GOAL -> scope.learning
                AssistantTool.READ_PROJECT, AssistantTool.LIST_PROJECT_ITEMS, AssistantTool.SEARCH_PROJECT -> scope.work
                // In Work a task is closed with close_tasks, which the person taps to apply.
                AssistantTool.COMPLETE_TASK -> !scope.work
                AssistantTool.LIST_PROJECTS, AssistantTool.FIND_PERSON, AssistantTool.LIST_MEETINGS, AssistantTool.LIST_WORK_ITEMS,
                AssistantTool.SEARCH_WORK, AssistantTool.GET_BRIEF,
                AssistantTool.DELETE_TASKS, AssistantTool.CREATE_PROJECT, AssistantTool.ADD_ITEM, AssistantTool.UPDATE_ITEM, AssistantTool.CHOOSE_FACT,
                AssistantTool.CHANGE_PAGE, AssistantTool.MAKE_PAGE, AssistantTool.ORGANISE_NOTE,
                AssistantTool.FREE_TIMES, AssistantTool.BOOK_MEETING, AssistantTool.DRAFT_MESSAGE,
                AssistantTool.REMEMBER, AssistantTool.FORGET, AssistantTool.TRACK -> scope.work
                else -> true
            }
        }

        /** The contract Zuri answers under: Faith's, Work's, or the everyday notes one. */
        fun contractId(scope: AssistantScope): String = when {
            scope.faith -> "faith_assistant"
            scope.work -> "work_assistant"
            else -> "notes_assistant"
        }
    }

    fun systemPrompt(): String = buildSystemPrompt(nativeTools = false)

    private fun buildSystemPrompt(nativeTools: Boolean): String {
        val scope = host.scope
        val parts = mutableListOf<String>()
        if (scope.faith) parts += Prompts.faithContract
        parts += Prompts.get(contractId(scope)).system()
        if (scope.sermon) parts += Prompts.get("sermon_study").system()
        if (scope.learning) {
            val domainHint = scope.subjectDomain?.let { "Subject domain: $it. " }.orEmpty()
            parts += "Learning Tutor Mode:\n" +
                "${domainHint}You are an expert Socratic academic tutor and study partner grounded in the student's recorded lectures, courses, study concepts, and formulas.\n" +
                "- Always ground your answers in the student's actual lecture notes (`read_note`), recorded lecture transcript (`read_transcript`), courses (`list_courses`), and extracted concepts (`get_study_concepts`).\n" +
                "- When unpacking a concept or formula, explain: (1) core intuition in plain language, (2) step-by-step derivation or mechanism, (3) exam traps or edge cases, and (4) a quick active-recall check question.\n" +
                "- When asked to quiz the student or generate flashcards, use `create_flashcards` to save real flashcards into their Practice Arena, and ask one Socratic question at a time in chat.\n" +
                "- When asked to organize a recorded lesson into a course, use `create_course`."
        }
        val tools = scopedTools()
        parts += if (nativeTools) {
            "Execution rules:\n" +
                "- Chain independent read calls together in one turn to answer quickly.\n" +
                "- When a note outline isn't enough to answer accurately, read the note or transcript first.\n" +
                "- Never mention internal block ids or raw JSON in your answer; format replies in clean Markdown.\n" +
                "- ${com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.MATH_AND_CHEMISTRY_RULE}\n" +
                "- Cite timestamps like [mm:ss] when referencing recordings."
        } else {
            "Tools:\n" + AssistantTool.describe(tools) +
                "\n\nExecution rules:\n" +
                "- Chain independent read calls together in one turn to answer quickly.\n" +
                "- When a note outline isn't enough to answer accurately, read the note or transcript first.\n" +
                "- Never mention internal block ids or raw JSON in \"say\"; format \"say\" in clean Markdown.\n" +
                "- In Markdown you write: ${com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.MATH_AND_CHEMISTRY_RULE}\n\n" +
                "Reply with one JSON object only: {\"say\": string, \"calls\": [{\"tool\": string, \"args\": object}]}. " +
                "Use \"calls\": [] when you are done. Results of read tools come back to you; write tools are applied by the app."
        }
        return parts.joinToString("\n\n")
    }

    /**
     * Streams one assistant turn: live thinking trace, token deltas, concurrent read-tool telemetry,
     * write action cards, and automatic fallback for legacy JSON-envelope responders.
     */
    fun replyStream(history: List<AssistantMessage>, message: String): Flow<AssistantTurnState> = flow {
        val scope = host.scope
        val tools = scopedTools()
        val toolsJson = AssistantTool.nativeDeclarationsJson(tools)
        val system = buildSystemPrompt(nativeTools = true)
        val outline = if (scope.noteId != null) host.outline() else ""

        val rememberedLines = host.remembered(cloud = true).takeIf { it.isNotEmpty() }?.joinToString("\n", "The person told you to remember:\n", "\n") { "- $it" }.orEmpty()
        val legacyContext = buildString {
            append("Today: ${scope.today}\n")
            append("Scope: ${scope.kindLabel} — \"${scope.title}\"\n")
            scope.focus?.let { append("On screen: $it\n") }
            append(rememberedLines)
            if (scope.noteId != null) append("Note outline:\n$outline\n")
            if (history.isNotEmpty()) {
                append("\nConversation so far:\n")
                history.takeLast(12).forEach { m -> append(if (m.fromUser) "Person: " else "You: ").append(m.text.take(1500)).append('\n') }
            }
            append("\nPerson: $message\n")
        }

        val contents = JSONArray()
        history.takeLast(12).forEach { m ->
            contents.put(
                JSONObject()
                    .put("role", if (m.fromUser) "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", m.text.take(1500))))
            )
        }
        val initialUserText = buildString {
            append("Today: ${scope.today}\n")
            append("Scope: ${scope.kindLabel} — \"${scope.title}\"\n")
            scope.focus?.let { append("On screen: $it\n") }
            append(rememberedLines)
            if (scope.noteId != null) append("Note outline:\n$outline\n\n")
            append(message)
        }
        contents.put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", initialUserText))))

        val activity = mutableListOf<String>()
        val actions = mutableListOf<AssistantAction>()
        val toolSteps = mutableListOf<AssistantToolStep>()
        val thinkingAccum = StringBuilder()
        val results = StringBuilder()
        val sources = mutableListOf<AskSource>()
        var finalSay = ""
        var currentStatus = "Thinking"
        var phoneWhy: ZuriRules.PhoneWhy? = null

        fun snapshot(
            text: String = finalSay,
            streaming: Boolean = true,
            done: Boolean = false,
            error: Boolean = false,
            retryable: Boolean = true,
            providerOverride: String? = null
        ): AssistantTurnState {
            val shownText = if (done && !error) {
                val guarded = if (scope.faith) FaithGuard.clean(text) else text
                guarded.ifBlank { if (actions.isNotEmpty()) "Done." else "I'm not sure how to help with that — could you say a bit more?" }
            } else text
            return AssistantTurnState(
                message = AssistantMessage(
                    fromUser = false,
                    text = shownText,
                    activity = activity.toList(),
                    actions = actions.toList(),
                    error = error,
                    retryable = retryable,
                    provider = providerOverride ?: com.craftflowtechnologies.meetingmind.ai.cloud.DeepSeek.lastProvider,
                    thinking = thinkingAccum.toString().takeIf { it.isNotBlank() },
                    toolSteps = toolSteps.toList(),
                    streaming = streaming,
                    notice = if (error) null else ZuriRules.phoneNotice(phoneWhy),
                    sources = if (done && !error) ZuriRules.shownSources(shownText, sources) else emptyList()
                ),
                statusLabel = currentStatus,
                done = done
            )
        }

        emit(snapshot(text = "", streaming = true))

        // A confidential project never goes to the cloud model, whatever the profile says.
        val canUseCloud = !forceLocal && !scope.projectConfidential && transport.refreshConfigured()
        host.beginTurn(canUseCloud)
        if (!canUseCloud) {
            val local = localModelProvider?.invoke()
            if (local == null) {
                emit(
                    snapshot(
                        text = if (scope.projectConfidential) {
                            ZuriRules.CONFIDENTIAL_NO_MODEL
                        } else if (forceLocal && forcedWhy == ZuriRules.PhoneWhy.OFFLINE_CHOSEN) {
                            "You are in on-device mode and no on-device model is installed. Turn on Internet mode in Settings → AI Engine and Zuri will answer."
                        } else if (forceLocal) {
                            "This note stays on your device, and no on-device language model is installed yet. Download one in Settings → AI Engine."
                        } else {
                            "Zuri could not reach the cloud. Check your connection and ask again."
                        },
                        streaming = false,
                        done = true,
                        error = true,
                        retryable = false
                    )
                )
                return@flow
            }
            phoneWhy = when {
                scope.projectConfidential -> ZuriRules.PhoneWhy.LOCKED
                forceLocal -> forcedWhy
                else -> ZuriRules.PhoneWhy.CLOUD_NOT_READY
            }
            runLocalRounds(
                local = local,
                tools = tools,
                scope = scope,
                outline = outline,
                history = history,
                message = message,
                activity = activity,
                actions = actions,
                toolSteps = toolSteps,
                results = results,
                sources = sources,
                onStatus = { currentStatus = it },
                onSay = { finalSay = it },
                emitSnapshot = { text, streaming, done, err ->
                    emit(snapshot(text = text, streaming = streaming, done = done, error = err, providerOverride = "On-device (${local.modelId})"))
                }
            )
            return@flow
        }

        for (round in 1..maxRounds) {
            val isLastRound = round == maxRounds
            val closingNote = if (isLastRound && results.isNotEmpty()) {
                "\nTool results so far:\n$results\nThis is your final turn — answer the person directly now using what you gathered, with \"calls\": []."
            } else if (results.isNotEmpty()) {
                "\nTool results so far:\n$results\nContinue."
            } else ""
            val req = GeminiRequest(
                modelId = model,
                systemInstruction = system,
                prompt = legacyContext + closingNote,
                jsonOutput = false,
                timeoutMs = 60_000L,
                temperature = 0.3f,
                thinkingLevel = ThinkingLevel.LOW,
                includeThoughts = true,
                contentsJson = contents.toString(),
                toolsJson = if (isLastRound) null else toolsJson,
                toolMode = if (isLastRound) "NONE" else "AUTO"
            )

            var streamFailure: AiResult<Nothing>? = null
            var rawRoundText = ""
            var nativeCalls = emptyList<GeminiFunctionCall>()
            val roundVisibleText = StringBuilder()
            var suppressedEnvelope = false

            transport.stream(req).collect { ev ->
                when (ev) {
                    is AiStreamEvent.ThinkingDelta -> {
                        thinkingAccum.append(ev.text)
                        emit(snapshot(text = if (roundVisibleText.isNotEmpty()) roundVisibleText.toString() else finalSay))
                    }
                    is AiStreamEvent.TextDelta -> {
                        rawRoundText += ev.text
                        if (!suppressedEnvelope) {
                            if (roundVisibleText.isEmpty() && ev.text.trimStart().startsWith("{")) {
                                suppressedEnvelope = true
                            } else {
                                roundVisibleText.append(ev.text)
                                emit(snapshot(text = roundVisibleText.toString()))
                            }
                        }
                    }
                    is AiStreamEvent.FunctionCalls -> {
                        nativeCalls = nativeCalls + ev.calls
                    }
                    is AiStreamEvent.Completed -> {
                        if (rawRoundText.isEmpty()) rawRoundText = ev.text
                        if (ev.functionCalls.isNotEmpty()) nativeCalls = ev.functionCalls
                    }
                    is AiStreamEvent.Failed -> streamFailure = ev.error
                }
            }

            if (streamFailure != null) {
                val err = streamFailure!!
                val local = if (round == 1 && finalSay.isBlank() && actions.isEmpty()) localModelProvider?.invoke() else null
                if (local != null) {
                    phoneWhy = ZuriRules.PhoneWhy.CLOUD_FAILED
                    runLocalRounds(
                        local = local,
                        tools = tools,
                        scope = scope,
                        outline = outline,
                        history = history,
                        message = message,
                        activity = activity,
                        actions = actions,
                        toolSteps = toolSteps,
                        results = results,
                sources = sources,
                        onStatus = { currentStatus = it },
                        onSay = { finalSay = it },
                        emitSnapshot = { text, streaming, done, errFlag ->
                            emit(snapshot(text = text, streaming = streaming, done = done, error = errFlag, providerOverride = "On-device (${local.modelId})"))
                        }
                    )
                    return@flow
                }
                emit(
                    snapshot(
                        text = err.describeFailure() ?: "The assistant couldn't answer just now.",
                        streaming = false,
                        done = true,
                        error = true,
                        retryable = err.isRetryable()
                    )
                )
                return@flow
            }

            // Interpret either native functionCalls OR legacy {"say":...,"calls":[...]} envelope
            val parsedCalls: List<Pair<ToolCall, String?>>
            val unknownNames = mutableListOf<String>()
            if (nativeCalls.isNotEmpty()) {
                if (roundVisibleText.isNotBlank()) finalSay = roundVisibleText.toString().trim()
                val mapped = mutableListOf<Pair<ToolCall, String?>>()
                for (nc in nativeCalls.take(6)) {
                    // A tool that is not on offer in this scope is not run, whatever the model asks for.
                    val t = AssistantTool.byId(nc.name)?.takeIf { it in tools }
                    if (t == null) unknownNames += nc.name
                    else mapped += ToolCall(t, runCatching { JSONObject(nc.argsJson) }.getOrDefault(JSONObject())) to nc.id
                }
                parsedCalls = mapped
            } else if (suppressedEnvelope || rawRoundText.trimStart().startsWith("{")) {
                val legacy = AssistantProtocol.parse(rawRoundText)
                if (legacy.say.isNotBlank()) finalSay = legacy.say
                unknownNames += legacy.unknownTools
                unknownNames += legacy.calls.filter { it.tool !in tools }.map { it.tool.id }
                parsedCalls = legacy.calls.filter { it.tool in tools }.take(6).map { it to null }
            } else {
                if (rawRoundText.isNotBlank()) finalSay = rawRoundText.trim()
                parsedCalls = emptyList()
            }

            unknownNames.forEach { results.append("[error] '$it' is not a tool you have here\n") }
            if (parsedCalls.isEmpty()) {
                // Asked only for tools it does not have here: tell it so and let it answer another way.
                if (unknownNames.isNotEmpty() && !isLastRound) continue
                break
            }

            // Record model turn in structured conversation history
            val modelParts = JSONArray()
            if (finalSay.isNotBlank()) modelParts.put(JSONObject().put("text", finalSay))
            parsedCalls.forEach { (c, callId) ->
                val fc = JSONObject().put("name", c.tool.id).put("args", c.args)
                callId?.let { fc.put("id", it) }
                modelParts.put(JSONObject().put("functionCall", fc))
            }
            contents.put(JSONObject().put("role", "model").put("parts", modelParts))

            // Add running chips before execution
            val pendingStepIds = parsedCalls.mapIndexed { idx, (c, _) ->
                val stepId = "step_${round}_$idx"
                toolSteps += AssistantToolStep(stepId, labelForRunningTool(c), AssistantToolStep.State.RUNNING)
                stepId
            }
            currentStatus = toolSteps.lastOrNull()?.label ?: "Running tools"
            emit(snapshot(text = finalSay))

            // Execute read tools concurrently, then write/confirm tools sequentially
            val readIndices = parsedCalls.indices.filter { parsedCalls[it].first.tool.kind == AssistantTool.Kind.READ }
            val readOutcomes: Map<Int, ToolResult> = if (readIndices.isEmpty()) emptyMap() else coroutineScope {
                readIndices.map { i ->
                    async {
                        val call = parsedCalls[i].first
                        i to runCatching { host.read(call) }.getOrElse { ToolResult("Couldn't ${call.tool.id}", "error: ${it.message}", ok = false) }
                    }
                }.awaitAll().toMap()
            }

            val functionResponseParts = JSONArray()
            var needsAnotherRound = false
            for (i in parsedCalls.indices) {
                val (call, callId) = parsedCalls[i]
                val stepId = pendingStepIds[i]
                val (resTool, action) = if (call.tool.kind == AssistantTool.Kind.READ) {
                    needsAnotherRound = true
                    readOutcomes.getValue(i) to null
                } else {
                    val pair = runCatching { host.write(call) }.getOrElse {
                        ToolResult("Couldn't ${call.tool.id}", "error: ${it.message}", ok = false) to
                            AssistantAction("err", "Couldn't ${call.tool.id.replace('_', ' ')}", state = AssistantAction.State.DISCARDED)
                    }
                    if (!pair.first.ok) needsAnotherRound = true
                    pair
                }

                if (action != null && resTool.ok) actions += action
                sources += resTool.sources
                activity += resTool.chip
                currentStatus = resTool.chip
                val sIdx = toolSteps.indexOfFirst { it.id == stepId }
                if (sIdx >= 0) {
                    toolSteps[sIdx] = AssistantToolStep(
                        id = stepId,
                        label = resTool.chip,
                        state = if (resTool.ok) AssistantToolStep.State.DONE else AssistantToolStep.State.FAILED
                    )
                }

                results.append("[${call.tool.id} ${call.args}]\n${resTool.text.take(6000)}\n\n")
                val respObj = JSONObject().put("name", call.tool.id).put("response", JSONObject().put("ok", resTool.ok).put("result", resTool.text.take(6000)))
                callId?.let { respObj.put("id", it) }
                functionResponseParts.put(JSONObject().put("functionResponse", respObj))
            }
            contents.put(JSONObject().put("role", "user").put("parts", functionResponseParts))
            emit(snapshot(text = finalSay))

            if (!needsAnotherRound && finalSay.isNotBlank()) break
        }

        emit(snapshot(text = finalSay, streaming = false, done = true))
    }

    private suspend fun runLocalRounds(
        local: ResolvedLanguageModel,
        tools: List<AssistantTool>,
        scope: AssistantScope,
        outline: String,
        history: List<AssistantMessage>,
        message: String,
        activity: MutableList<String>,
        actions: MutableList<AssistantAction>,
        toolSteps: MutableList<AssistantToolStep>,
        results: StringBuilder,
        sources: MutableList<AskSource>,
        onStatus: (String) -> Unit,
        onSay: (String) -> Unit,
        emitSnapshot: suspend (text: String, streaming: Boolean, done: Boolean, error: Boolean) -> Unit
    ) {
        val localMaxRounds = maxRounds.coerceAtMost(3)
        val systemPrompt = buildString {
            if (scope.faith) appendLine(Prompts.faithContract.trim())
            appendLine(Prompts.get(contractId(scope)).system())
            if (scope.learning) appendLine("Tutor mode: ground answers in lecture notes/concepts and explain clearly.")
            appendLine("Available tools (JSON):")
            tools.forEach { t -> appendLine("- ${t.id} ${t.signature}: ${t.doc}") }
            appendLine("Reply ONLY with JSON: {\"say\": string, \"calls\": [{\"tool\": string, \"args\": object}]}")
            append("When no tool is needed, reply with \"calls\": [] and your answer in \"say\".")
        }
        val compactHistory = history.takeLast(4).joinToString("\n") { m ->
            (if (m.fromUser) "User: " else "Assistant: ") + m.text.take(350)
        }
        val compactOutline = outline.lines().take(30).joinToString("\n").take(2400)
        var latestSay = ""

        try {
            // The phone model takes short questions and single changes only.
            if (!ZuriRules.phoneAcceptsQuestion(message)) {
                emitSnapshot(ZuriRules.NEEDS_INTERNET, false, true, false)
                return
            }
            for (round in 1..localMaxRounds) {
                val isLast = round == localMaxRounds
                val prompt = buildString {
                    appendLine(systemPrompt)
                    appendLine("\nToday: ${scope.today}")
                    appendLine("Scope: ${scope.kindLabel} — \"${scope.title}\"")
                    scope.focus?.let { appendLine("On screen: $it") }
                    if (scope.noteId != null && compactOutline.isNotBlank()) {
                        appendLine("Note outline:\n$compactOutline")
                    }
                    if (compactHistory.isNotBlank()) appendLine("\nRecent conversation:\n$compactHistory")
                    appendLine("\nUser: $message")
                    if (results.isNotEmpty()) {
                        appendLine("\nTool results so far:\n${results.toString().take(3200)}")
                        if (isLast) appendLine("Final turn: answer the user directly in \"say\" with \"calls\": [].")
                    }
                }
                val gen = local.languageModel.generate(prompt, maxOutputTokens = 640)
                if (gen !is AiResult.Success) {
                    val errText = gen.describeFailure() ?: "On-device model couldn't answer just now."
                    emitSnapshot(errText, false, true, true)
                    return
                }
                val turn = AssistantProtocol.parse(gen.value)
                if (turn.say.isNotBlank()) {
                    latestSay = turn.say
                    onSay(latestSay)
                }
                if (turn.calls.isEmpty() || isLast) break
                if (!ZuriRules.phoneAcceptsWrites(turn.calls.count { it.tool.kind != AssistantTool.Kind.READ })) {
                    // Several changes at once need the cloud model. Nothing is applied from this round.
                    latestSay = ZuriRules.NEEDS_INTERNET
                    onSay(latestSay)
                    break
                }

                val calls = turn.calls.filter { it.tool in tools }.take(4)
                if (calls.isEmpty()) break
                val stepIds = calls.mapIndexed { idx, c ->
                    val stepId = "local_${round}_$idx"
                    toolSteps += AssistantToolStep(stepId, labelForRunningTool(c), AssistantToolStep.State.RUNNING)
                    stepId
                }
                onStatus(toolSteps.lastOrNull()?.label ?: "Running tools")
                emitSnapshot(latestSay, true, false, false)

                val readIndices = calls.indices.filter { calls[it].tool.kind == AssistantTool.Kind.READ }
                val readOutcomes: Map<Int, ToolResult> = if (readIndices.isEmpty()) emptyMap() else coroutineScope {
                    readIndices.map { i ->
                        async {
                            val call = calls[i]
                            i to runCatching { host.read(call) }.getOrElse { ToolResult("Couldn't ${call.tool.id}", "error: ${it.message}", ok = false) }
                        }
                    }.awaitAll().toMap()
                }
                var needsAnother = false
                for (i in calls.indices) {
                    val call = calls[i]
                    val stepId = stepIds[i]
                    val (resTool, action) = if (call.tool.kind == AssistantTool.Kind.READ) {
                        needsAnother = true
                        readOutcomes.getValue(i) to null
                    } else {
                        val pair = runCatching { host.write(call) }.getOrElse {
                            ToolResult("Couldn't ${call.tool.id}", "error: ${it.message}", ok = false) to
                                AssistantAction("err", "Couldn't ${call.tool.id.replace('_', ' ')}", state = AssistantAction.State.DISCARDED)
                        }
                        if (!pair.first.ok) needsAnother = true
                        pair
                    }
                    if (action != null && resTool.ok) actions += action
                    sources += resTool.sources
                    activity += resTool.chip
                    onStatus(resTool.chip)
                    val sIdx = toolSteps.indexOfFirst { it.id == stepId }
                    if (sIdx >= 0) {
                        toolSteps[sIdx] = AssistantToolStep(stepId, resTool.chip, if (resTool.ok) AssistantToolStep.State.DONE else AssistantToolStep.State.FAILED)
                    }
                    results.append("[${call.tool.id}]\n${resTool.text.take(2000)}\n\n")
                }
                emitSnapshot(latestSay, true, false, false)
                if (!needsAnother && latestSay.isNotBlank()) break
            }
            emitSnapshot(latestSay, false, true, false)
        } finally {
            runCatching { com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager.release() }
        }
    }

    private fun labelForRunningTool(call: ToolCall): String = when (call.tool) {
        AssistantTool.READ_NOTE -> "Reading note…"
        AssistantTool.SEARCH_NOTES -> "Searching notes…"
        AssistantTool.READ_TRANSCRIPT -> "Reading transcript…"
        AssistantTool.GET_VERSES -> "Reading ${call.str("reference") ?: "passage"}…"
        AssistantTool.CROSS_REFERENCES -> "Checking cross references…"
        AssistantTool.COMMENTARY -> "Checking commentary…"
        AssistantTool.COMPARE_TRANSLATIONS -> "Comparing translations…"
        AssistantTool.ORIGINAL -> "Reading original language…"
        AssistantTool.LIST_PRAYER_REQUESTS -> "Checking prayer list…"
        AssistantTool.INSERT_BLOCKS -> "Updating note…"
        AssistantTool.INSERT_SCRIPTURE -> "Adding scripture…"
        AssistantTool.REPLACE_BLOCKS -> "Preparing edit…"
        AssistantTool.DELETE_BLOCKS -> "Preparing removal…"
        AssistantTool.LIST_TASKS -> "Checking tasks…"
        AssistantTool.LIST_UPCOMING_REMINDERS -> "Checking reminders…"
        AssistantTool.CREATE_TASK -> "Adding task…"
        AssistantTool.COMPLETE_TASK -> "Completing task…"
        AssistantTool.CREATE_NOTE -> "Creating note…"
        AssistantTool.CREATE_PRAYER_REQUEST -> "Adding prayer…"
        AssistantTool.MARK_PRAYER_ANSWERED -> "Updating prayer…"
        AssistantTool.LIST_COURSES -> "Checking courses…"
        AssistantTool.GET_STUDY_CONCEPTS -> "Reading study concepts…"
        AssistantTool.CREATE_FLASHCARDS -> "Creating flashcards…"
        AssistantTool.CREATE_COURSE -> "Creating course…"
        AssistantTool.CREATE_EXAM_GOAL -> "Setting exam goal…"
        AssistantTool.READ_PROJECT -> "Reading project…"
        AssistantTool.LIST_PROJECT_ITEMS -> "Checking decisions and risks…"
        AssistantTool.SEARCH_PROJECT -> "Searching project…"
        AssistantTool.UPDATE_TASK -> "Updating task…"
        AssistantTool.FILE_NOTE -> "Filing note…"
        AssistantTool.APPEND_TO_NOTE -> "Adding to note…"
        AssistantTool.CLOSE_TASKS -> "Preparing task closes…"
        AssistantTool.SET_ITEM_STATUS -> "Preparing status change…"
        AssistantTool.MERGE_TASKS -> "Preparing merge…"
        AssistantTool.DELETE_TASKS -> "Preparing to delete…"
        AssistantTool.CREATE_PROJECT -> "Making the project…"
        AssistantTool.ADD_ITEM -> "Adding to the project…"
        AssistantTool.UPDATE_ITEM -> "Updating…"
        AssistantTool.CHOOSE_FACT -> "Settling which is right…"
        AssistantTool.CHANGE_PAGE -> "Changing the page…"
        AssistantTool.MAKE_PAGE -> "Making a page…"
        AssistantTool.ORGANISE_NOTE -> "Sorting the note…"
        AssistantTool.FREE_TIMES -> "Looking at your calendar…"
        AssistantTool.BOOK_MEETING -> "Getting the meeting ready…"
        AssistantTool.REMEMBER -> "Remembering that…"
        AssistantTool.FORGET -> "Forgetting that…"
        AssistantTool.TRACK -> "Setting up the list…"
        AssistantTool.DRAFT_MESSAGE -> "Writing the message…"
        AssistantTool.LIST_PROJECTS -> "Looking across projects…"
        AssistantTool.FIND_PERSON -> "Looking up ${call.str("name") ?: "a person"}…"
        AssistantTool.LIST_MEETINGS -> "Checking meetings…"
        AssistantTool.LIST_WORK_ITEMS -> "Checking decisions and promises…"
        AssistantTool.SEARCH_WORK -> "Searching your work…"
        AssistantTool.GET_BRIEF -> "Reading the brief…"
    }

    /**
     * One reply to [message]: collects [replyStream] for synchronous callers & tests.
     * [onProgress] gets each tool/status label as it happens.
     */
    suspend fun reply(history: List<AssistantMessage>, message: String, onProgress: (String) -> Unit = {}): AssistantMessage {
        var latest = AssistantMessage(fromUser = false, text = "")
        var lastStatus = ""
        replyStream(history, message).collect { snap ->
            latest = snap.message
            if (snap.statusLabel != lastStatus) {
                lastStatus = snap.statusLabel
                onProgress(snap.statusLabel)
            }
        }
        return latest
    }
}

/** Removes sentences in the assistant's own voice that claim to speak for God. The actual check
 * lives in [com.craftflowtechnologies.meetingmind.ai.faith.FaithAuthorityGuard], shared with
 * [com.craftflowtechnologies.meetingmind.ai.faith.AskSermon]'s sermon-recording grounding, so the
 * two never drift apart on which phrasing counts as a violation. */
object FaithGuard {
    fun violations(text: String): List<String> = com.craftflowtechnologies.meetingmind.ai.faith.FaithAuthorityGuard.violations(text)
    fun clean(text: String): String = com.craftflowtechnologies.meetingmind.ai.faith.FaithAuthorityGuard.clean(text)
}
