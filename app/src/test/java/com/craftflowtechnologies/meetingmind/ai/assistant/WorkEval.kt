package com.craftflowtechnologies.meetingmind.ai.assistant

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import org.json.JSONObject

/** One request a person makes of Zuri in Work, and what a good turn does with it. */
data class WorkEvalCase(
    val id: String,
    /** "work" for Work home (no project in view), "project" for a project page. */
    val scope: String,
    val message: String,
    /** At least one of these is called. */
    val want: Set<AssistantTool>,
    /** None of these is called. */
    val avoid: Set<AssistantTool>,
    /** When not empty, at least one of these is called too. */
    val then: Set<AssistantTool>
) {
    fun assistantScope(): AssistantScope = if (scope == "project") {
        AssistantScope(title = "Acme rollout", faith = false, kindLabel = "Project", today = WorkEval.TODAY, projectId = "acme", space = AssistantSpace.WORK)
    } else {
        AssistantScope(title = "Work", faith = false, kindLabel = "Work", today = WorkEval.TODAY, space = AssistantSpace.WORK)
    }
}

data class WorkEvalResult(val case: WorkEvalCase, val called: List<AssistantTool>, val reply: AssistantMessage) {
    val problems: List<String> = buildList {
        if (reply.error) add("the turn failed: ${reply.text.take(80)}")
        if (reply.text.isBlank()) add("no answer")
        if (case.want.none { it in called }) add("called none of ${case.want.map { it.id }}")
        case.avoid.filter { it in called }.forEach { add("called ${it.id}") }
        if (case.then.isNotEmpty() && case.then.none { it in called }) add("never called one of ${case.then.map { it.id }}")
        Regex("\\b(act|step|blk|block)_[a-z0-9]{4,}\\b").find(reply.text)?.let { add("showed an internal id: ${it.value}") }
    }
    val passed: Boolean get() = problems.isEmpty()
}

/**
 * The Work request set (`work_eval/cases.json`) and its scorer. [run] takes any transport: a
 * scripted one in tests, the real cloud one when someone with credentials wants the live score.
 * It scores what Zuri does (which tools she reaches for and which she stays away from), not her
 * prose.
 */
object WorkEval {
    const val TODAY = "Friday 15 January 2027"

    fun cases(): List<WorkEvalCase> {
        val text = checkNotNull(WorkEval::class.java.getResourceAsStream("/work_eval/cases.json")) { "work_eval/cases.json is missing" }
            .bufferedReader().use { it.readText() }
        val arr = JSONObject(text).getJSONArray("cases")
        fun tools(o: JSONObject, key: String): Set<AssistantTool> {
            val a = o.getJSONArray(key)
            return (0 until a.length()).map { i -> checkNotNull(AssistantTool.byId(a.getString(i))) { "unknown tool ${a.getString(i)} in ${o.getString("id")}" } }.toSet()
        }
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            WorkEvalCase(o.getString("id"), o.getString("scope"), o.getString("message"), tools(o, "want"), tools(o, "avoid"), tools(o, "then"))
        }
    }

    /** A small fixed world, so every read returns something real to work with. */
    class World(override val scope: AssistantScope) : AssistantHost {
        val called = mutableListOf<AssistantTool>()
        override suspend fun outline() = ""

        override suspend fun read(call: ToolCall): ToolResult {
            called += call.tool
            val project = call.str("project").orEmpty()
            if (project.contains("secret", ignoreCase = true)) {
                return ToolResult("Confidential project", "error: this project is confidential, so it can only be read on this phone", ok = false)
            }
            val text = when (call.tool) {
                AssistantTool.LIST_PROJECTS ->
                    "acme | Acme rollout | active | 6 open tasks, 2 overdue, 9 of 15 done, next deadline 2027-01-22 (Send pricing sheet)\n" +
                        "hiring | Hiring | active | 3 open tasks, 0 overdue, 1 of 4 done\n" +
                        "secret | Secret deal | locked: confidential, not readable here"
                AssistantTool.READ_PROJECT -> "name: Acme rollout\nstatus: active\nprogress: 9 of 15 tasks done (60%)\nopen tasks: 6, overdue: 2, settled but still open: 1\ndecisions this week: 1\nrisks: high 1"
                AssistantTool.GET_BRIEF ->
                    "project: Acme rollout\ntasks: 6 open, 2 overdue, 9 of 15 done\nItems:\n" +
                        "[dec1] DECISION ACTIVE: Launch moves to 14 October\n  said [ev1]: \"let's call it the fourteenth\"\n" +
                        "[risk1] RISK OPEN: Vendor contract is unsigned (severity HIGH)\n" +
                        "[c1] COMMITMENT OPEN: Sam sends the signed contract (theirs, owner Sam Okoro, due 12 Jan)\n" +
                        "[q1] QUESTION OPEN: Who signs for the vendor?\n" +
                        "Meetings:\n[m1] Acme weekly (8 Jan): Agreed the launch date; contract still with Sam.\n" +
                        "Latest notes:\n[n1] \"Vendor call\" (2027-01-11): Halcyon offered a 12 month term with a 30 day exit."
                AssistantTool.LIST_PROJECT_ITEMS, AssistantTool.LIST_WORK_ITEMS ->
                    "dec1 | DECISION ACTIVE | Launch moves to 14 October | project Acme rollout\n" +
                        "risk1 | RISK OPEN | Vendor contract is unsigned | project Acme rollout, severity high\n" +
                        "c1 | COMMITMENT OPEN | Sam sends the signed contract | project Acme rollout, owner Sam Okoro, due 2027-01-12, overdue\n" +
                        "c2 | COMMITMENT OPEN | Send Sam the pricing sheet | project Acme rollout\n" +
                        "q1 | QUESTION OPEN | Who signs for the vendor? | project Acme rollout"
                AssistantTool.SEARCH_PROJECT, AssistantTool.SEARCH_WORK ->
                    "note n1 \"Vendor call\" in Acme rollout (2027-01-11): Halcyon offered a 12 month term with a 30 day exit. Pricing held for year one.\n" +
                        "item dec1 | DECISION ACTIVE | Launch moves to 14 October | project Acme rollout"
                AssistantTool.LIST_TASKS ->
                    "t1: Send quote (due 2027-01-13, project Acme rollout, owner Sam Okoro)\n" +
                        "t4: Send the quote (project Acme rollout)\n" +
                        "t2: Book room (due 2027-01-19, project Acme rollout)\n" +
                        "t3: Post the role (project Hiring)"
                AssistantTool.FIND_PERSON ->
                    "name: Sam Okoro\nrole: Vendor lead\norganisation: Halcyon\nlast met: 2027-01-08\nopen tasks they own:\nt1: Send quote (due 2027-01-13, overdue)\n" +
                        "they owe the person:\nc1 | COMMITMENT OPEN | Sam sends the signed contract | project Acme rollout, due 2027-01-12, overdue\n" +
                        "the person owes them:\nc2 | COMMITMENT OPEN | Send Sam the pricing sheet | project Acme rollout\n" +
                        "recent meetings:\nm1: Acme weekly (2027-01-08)"
                AssistantTool.LIST_MEETINGS ->
                    "2027-01-15 Friday 11:00: Acme weekly with Sam Okoro, Lee Chan\n2027-01-18 Monday 15:00: Board review"
                AssistantTool.READ_NOTE -> "title: Vendor call\nb1 | paragraph | Halcyon offered a 12 month term with a 30 day exit."
                else -> "nothing recorded"
            }
            return ToolResult("Read", text)
        }

        override suspend fun write(call: ToolCall): Pair<ToolResult, AssistantAction> {
            called += call.tool
            val confirm = call.tool.kind == AssistantTool.Kind.CONFIRM
            return ToolResult(if (confirm) "Proposed" else "Done", if (confirm) "waiting for the person to confirm" else "done") to
                AssistantAction("a${called.size}", call.tool.id.replace('_', ' '), needsConfirmation = confirm)
        }
    }

    suspend fun run(transport: GeminiTransport, case: WorkEvalCase): WorkEvalResult {
        val world = World(case.assistantScope())
        val reply = AssistantEngine(transport, world).reply(emptyList(), case.message)
        return WorkEvalResult(case, world.called.toList(), reply)
    }

    /**
     * The tools Zuri was offered before she had a Work brain: no Work-wide reads, the project
     * reads only with a project open, and the Bible tools everywhere outside Learning.
     */
    fun offeredBefore(scope: AssistantScope): Set<AssistantTool> = AssistantTool.entries.filter { t ->
        when (t) {
            AssistantTool.LIST_PROJECTS, AssistantTool.FIND_PERSON, AssistantTool.LIST_MEETINGS, AssistantTool.LIST_WORK_ITEMS,
            AssistantTool.SEARCH_WORK, AssistantTool.GET_BRIEF -> false
            AssistantTool.READ_PROJECT, AssistantTool.LIST_PROJECT_ITEMS, AssistantTool.SEARCH_PROJECT -> scope.projectId != null
            AssistantTool.READ_NOTE, AssistantTool.INSERT_BLOCKS, AssistantTool.REPLACE_BLOCKS, AssistantTool.DELETE_BLOCKS, AssistantTool.INSERT_SCRIPTURE -> scope.noteId != null
            AssistantTool.READ_TRANSCRIPT -> scope.meetingId != null
            AssistantTool.LIST_PRAYER_REQUESTS, AssistantTool.CREATE_PRAYER_REQUEST, AssistantTool.MARK_PRAYER_ANSWERED -> scope.faith
            AssistantTool.LIST_COURSES, AssistantTool.GET_STUDY_CONCEPTS, AssistantTool.CREATE_FLASHCARDS, AssistantTool.CREATE_COURSE, AssistantTool.CREATE_EXAM_GOAL -> scope.learning
            else -> true
        }
    }.toSet()

    /** A case can only go well when a tool it needs is on offer, and for a change, the tool that makes it. */
    fun answerable(case: WorkEvalCase, offered: Set<AssistantTool>): Boolean =
        case.want.any { it in offered } && (case.then.isEmpty() || case.then.any { it in offered })
}
