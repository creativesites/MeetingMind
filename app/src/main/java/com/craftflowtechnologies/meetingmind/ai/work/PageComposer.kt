package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.WorkModels
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingFilter
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.EvidenceItem
import com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.PageRules
import com.craftflowtechnologies.meetingmind.core.work.pages.PageSpecParser
import com.craftflowtechnologies.meetingmind.core.work.pages.PageWindow
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
import com.craftflowtechnologies.meetingmind.core.work.stats.YOU_LABEL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A composed page and how it was made. [dropped] counts the model's parts the rules removed. */
data class ComposedPage(
    val page: ProjectPage,
    val usedCloud: Boolean,
    val dropped: Int,
    /** When Zuri did not compose this page: the plain reason, for the screen. Never left unsaid. */
    val why: String? = null
)

/**
 * Makes a project page for an audience. The model only chooses parts, orders them and writes the
 * prose (cited). The figures are bindings the app runs. Without a model, or for a confidential
 * project, the deterministic layout for the audience is used and nothing leaves the phone.
 *
 * Nothing is saved here; the caller stores the page.
 */
class PageComposer(
    private val database: MeetMindDatabase,
    private val models: WorkModels?,
    private val resolver: BindingResolver,
    private val clock: () -> Long = System::currentTimeMillis,
    private val onModelFinished: suspend () -> Unit = {},
    private val newId: () -> String = { UUID.randomUUID().toString() }
) {
    /** Composes a page. Null when the project is gone. [fullAccess] is DEEP_SYNTHESIS (or closed testing). */
    suspend fun compose(projectId: String, audience: PageAudience, fullAccess: Boolean): ComposedPage? {
        val project = projectInfo(projectId) ?: return null
        val evidence = resolver.evidence(projectId, clock())
        val known = evidence.map { it.citation }.toSet()
        val fallback = fallbackComponents(projectId, audience)
        fun standard(why: String, dropped: Int = 0) =
            ComposedPage(page(projectId, project.name, audience, fallback), usedCloud = false, dropped = dropped, why = "$STANDARD_LAYOUT $why")
        if (project.confidential) return standard("You locked this project, so Zuri did not read it to write the page.")
        if (!fullAccess) return standard("Your plan's composed page for this project is used.")
        // Cloud first: the cloud model composes the page, or the standard layout is used and says why.
        val route = models?.route(sensitive = false)
        if (route == null || !route.cloud || route.model == null) {
            return standard(
                if (route?.why == com.craftflowtechnologies.meetingmind.ai.assistant.ZuriRules.PhoneWhy.OFFLINE_CHOSEN) {
                    "You are in on-device mode. Turn on Internet mode in Settings → AI Engine and make the page again."
                } else {
                    "Zuri could not reach the cloud. Make the page again when you are online."
                }
            )
        }
        val model: LanguageModel = route.model
        val raw = try {
            (model.generate(PageComposerPrompt.compose(project.name, audience, evidence), maxOutputTokens = 2000) as? AiResult.Success)?.value
        } finally {
            runCatching { onModelFinished() }
        } ?: return standard("Zuri did not answer. Make the page again in a moment.")
        val root = jsonObjectIn(raw) ?: return standard("Zuri's reply could not be read. Make the page again in a moment.")
        val parsed = PageSpecParser.parse(root, newId)
        val kept = PageRules.check(parsed.components, known)
        if (kept.isEmpty()) return standard("None of the parts Zuri chose passed the checks.", dropped = parsed.dropped)
        val title = parsed.title?.takeIf { it.isNotBlank() } ?: defaultTitle(project.name, audience)
        return ComposedPage(
            page = ProjectPage(newId(), projectId, title, audience, kept),
            usedCloud = true,
            dropped = parsed.dropped + (parsed.components.size - kept.size)
        )
    }

    /**
     * Re-runs the prose only: the words of each prose part are written again from the current evidence.
     * Numbers never change. Returns [page] unchanged when no model may be used (Free, confidential, no model).
     */
    suspend fun refreshWords(page: ProjectPage, fullAccess: Boolean): ProjectPage {
        val project = projectInfo(page.projectId) ?: return page
        if (!TidyPolicy.cloudAllowed(fullAccess, project.confidential)) return page
        if (page.components.none { it.type.isProse }) return page
        val model = models?.route(sensitive = false)?.takeIf { it.cloud }?.model ?: return page
        val evidence = resolver.evidence(page.projectId, clock())
        val known = evidence.map { it.citation }.toSet()
        val raw = try {
            (model.generate(PageComposerPrompt.refresh(project.name, page, evidence), maxOutputTokens = 900) as? AiResult.Success)?.value
        } finally {
            runCatching { onModelFinished() }
        } ?: return page
        val texts = jsonObjectIn(raw)?.optJSONArray("texts") ?: return page
        val byId = proseUpdates(texts)
        val updated = page.components.map { c ->
            val update = byId[c.id] ?: return@map c
            val checked = PageRules.check(listOf(c.copy(text = update.first, citations = update.second)), known)
            checked.firstOrNull() ?: c
        }
        return page.copy(components = updated)
    }

    /** The deterministic layout for an audience. Prose is the app's own health reason, cited to the project. */
    suspend fun fallbackComponents(projectId: String, audience: PageAudience): List<PageComponent> {
        val health = resolver.resolve(projectId, Binding.PROJECT_HEALTH) as? BoundData.Health
        val reason = health?.reason.orEmpty()
        val cite = listOf("project:$projectId")
        fun header() = PageComponent(id = "header", type = ComponentType.STATUS_HEADER, title = "Status", binding = Binding.PROJECT_HEALTH)
        fun done(title: String, chart: ChartKind) = PageComponent(
            id = "chart-" + title.lowercase().replace(" ", "-"), type = ComponentType.CHART, title = title,
            binding = Binding.TASKS_DONE_PER_WEEK, chart = chart
        )
        return when (audience) {
            PageAudience.ME -> listOf(
                header(),
                PageComponent(id = "mine", type = ComponentType.TASK_LIST, title = "My open tasks", binding = Binding.OPEN_TASKS, filter = BindingFilter(ownerName = YOU_LABEL)),
                PageComponent(id = "late", type = ComponentType.TASK_LIST, title = "Overdue", binding = Binding.OPEN_TASKS, filter = BindingFilter(window = PageWindow.OVERDUE)),
                PageComponent(id = "standing", type = ComponentType.WHERE_IT_STANDS, title = "Where it stands", text = reason, citations = cite),
                done("My week", ChartKind.LINE),
                PageComponent(id = "people", type = ComponentType.PEOPLE, title = "Who is carrying what", binding = Binding.PEOPLE_LOAD)
            )
            PageAudience.TEAM -> listOf(
                header(),
                PageComponent(id = "tiles", type = ComponentType.METRIC_TILES, title = "At a glance", binding = Binding.METRICS),
                done("Done per week", ChartKind.BAR),
                PageComponent(id = "people", type = ComponentType.PEOPLE, title = "Who is carrying what", binding = Binding.PEOPLE_LOAD),
                PageComponent(id = "decisions", type = ComponentType.DECISION_LOG, title = "Decisions", binding = Binding.DECISIONS)
            )
            PageAudience.CLIENT -> listOf(
                header(),
                PageComponent(id = "standing", type = ComponentType.WHERE_IT_STANDS, title = "Where it stands", text = reason, citations = cite),
                done("Progress", ChartKind.LINE),
                PageComponent(id = "milestones", type = ComponentType.TIMELINE, title = "Milestones", binding = Binding.TIMELINE)
            )
            PageAudience.BOARD -> listOf(
                header(),
                PageComponent(id = "tiles", type = ComponentType.METRIC_TILES, title = "At a glance", binding = Binding.METRICS),
                done("Done against scope", ChartKind.LINE),
                PageComponent(id = "risks", type = ComponentType.RISKS, title = "Risks and questions", binding = Binding.OPEN_RISKS)
            )
        }
    }

    private fun page(projectId: String, name: String, audience: PageAudience, components: List<PageComponent>): ProjectPage =
        ProjectPage(newId(), projectId, defaultTitle(name, audience), audience, components)

    private suspend fun projectInfo(projectId: String): ProjectInfo? = withContext(Dispatchers.IO) {
        val nb = database.notebookDao().getById(projectId)?.takeIf { it.kind == "PROJECT" && it.deletedAt == null && it.archivedAt == null }
            ?: return@withContext null
        val confidential = runCatching { JSONObject(nb.propertiesJson).optBoolean("confidential", false) }.getOrDefault(false)
        ProjectInfo(nb.name, confidential)
    }

    private data class ProjectInfo(val name: String, val confidential: Boolean)

    private fun proseUpdates(texts: JSONArray): Map<String, Pair<String, List<String>>> {
        val out = mutableMapOf<String, Pair<String, List<String>>>()
        for (i in 0 until texts.length()) {
            val o = texts.optJSONObject(i) ?: continue
            val id = o.optString("id").trim()
            val text = o.optString("text").trim()
            if (id.isEmpty() || text.isEmpty()) continue
            val cites = o.optJSONArray("citations")?.let { arr -> List(arr.length()) { arr.optString(it).trim() }.filter { it.isNotEmpty() } }.orEmpty()
            out[id] = text to cites
        }
        return out
    }

    companion object {
        const val STANDARD_LAYOUT = "Standard layout."

        fun defaultTitle(projectName: String, audience: PageAudience): String = "$projectName · " + when (audience) {
            PageAudience.ME -> "my view"
            PageAudience.TEAM -> "team board"
            PageAudience.CLIENT -> "update"
            PageAudience.BOARD -> "board status"
        }

        /** The first JSON object in a reply, tolerating code fences and chatter around it. */
        internal fun jsonObjectIn(raw: String): JSONObject? {
            val start = raw.indexOf('{')
            val end = raw.lastIndexOf('}')
            if (start < 0 || end <= start) return null
            return runCatching { JSONObject(raw.substring(start, end + 1)) }.getOrNull()
        }
    }
}

/**
 * The prompts. They list the parts and the bindings by name, and the project's evidence by its
 * citation id and a short label. No figures are given to the model, so it has none to repeat.
 */
internal object PageComposerPrompt {

    fun compose(projectName: String, audience: PageAudience, evidence: List<EvidenceItem>): String = buildString {
        appendLine("You compose a project page for a notes app. The page is for ${audience.promptWords}.")
        appendLine("Project: $projectName.")
        appendLine("Reply with JSON only: {\"title\": \"...\", \"components\": [ ... ]}. Use 4 to 8 components, in reading order.")
        appendLine("Component types: ${ComponentType.entries.joinToString(", ") { it.name }}.")
        appendLine("Data components name a binding: ${Binding.entries.joinToString(", ") { it.name }}.")
        appendLine("STATUS_HEADER takes PROJECT_HEALTH. METRIC_TILES takes METRICS. CHART takes a series binding (${Binding.entries.filter { it.isSeries }.joinToString(", ") { it.name }}) and a chart of BAR, LINE or DONUT (not DONUT for TASKS_DONE_PER_WEEK or MEETINGS_PER_WEEK).")
        appendLine("TASK_LIST takes OPEN_TASKS. DECISION_LOG takes DECISIONS. RISKS takes OPEN_RISKS. TIMELINE takes TIMELINE. PEOPLE takes PEOPLE_LOAD. TABLE takes any binding.")
        appendLine("Filters: {\"window\": one of ${PageWindow.entries.joinToString(", ") { it.name }}, \"ownerName\": optional}.")
        appendLine("Prose parts (WHERE_IT_STANDS, CALLOUT, QUOTE) have \"text\" and \"citations\": a list of ids copied exactly from the evidence list below. A prose part with no citation is dropped.")
        appendLine("Never write a number, a percentage or a date in prose. Every figure comes from a data part.")
        appendLine("Each part has \"title\" (a short plain heading).")
        appendLine("Write the prose for this reader: say what matters to them first, in plain words, from the evidence only. Two to four sentences a part. Name the decision, risk or note you mean instead of writing in general terms. If the evidence is thin, say less; never pad.")
        appendLine("Choose parts that have something to show for this project. Do not add a part whose data would be empty.")
        appendLine()
        appendLine("Evidence (id | label):")
        appendLine(evidence.joinToString("\n") { "- ${it.citation} | ${it.label}" }.ifBlank { "- none" })
    }

    fun refresh(projectName: String, page: ProjectPage, evidence: List<EvidenceItem>): String = buildString {
        appendLine("You rewrite the words of a project page for a notes app. Project: $projectName. The page is for ${page.purpose.promptWords}.")
        appendLine("Reply with JSON only: {\"texts\": [{\"id\": \"...\", \"text\": \"...\", \"citations\": [\"...\"]}]} for these parts:")
        page.components.filter { it.type.isProse }.forEach { appendLine("- id=${it.id} | ${it.title} | was: ${it.text}") }
        appendLine("Citations must be copied exactly from the evidence list. Never write a number, a percentage or a date.")
        appendLine()
        appendLine("Evidence (id | label):")
        appendLine(evidence.joinToString("\n") { "- ${it.citation} | ${it.label}" }.ifBlank { "- none" })
    }
}
