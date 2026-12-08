package com.craftflowtechnologies.meetingmind.core.work.pages

/*
 * Project pages (S8, docs/planning/WORK_AGENT_PLAN_2026-12-08.md §5). The model chooses components
 * and writes prose; every figure is a [Binding], a named query the app runs on its own data. So a
 * page is always current, and a chart can never show a number the model made up.
 */

/** Who a page is for. Chooses the components and the tone; the person picks it, nothing else. */
enum class PageAudience(val label: String, val promptWords: String) {
    ME("Me", "the person who runs the project, wanting what they owe, what is late and what is next"),
    TEAM("The team", "the team working on the project, wanting the shared board: progress, load and decisions"),
    CLIENT("The client", "an outside client, wanting a calm update on progress and what is needed from them; no internal detail"),
    BOARD("The board", "a board or sponsor, wanting status at a glance: health, progress, risks and any ask")
}

/** The parts a page can be built from (plan §5, component library v1). */
enum class ComponentType(val label: String) {
    STATUS_HEADER("Status header"),
    METRIC_TILES("Metric tiles"),
    WHERE_IT_STANDS("Where it stands"),
    CHART("Chart"),
    TASK_LIST("Task list"),
    DECISION_LOG("Decision log"),
    RISKS("Risks and questions"),
    TIMELINE("Timeline"),
    PEOPLE("People"),
    QUOTE("Quote"),
    CALLOUT("Callout"),
    TABLE("Table");

    /** Prose parts: their words come from the model or the person, so they must carry citations. */
    val isProse: Boolean get() = this == WHERE_IT_STANDS || this == CALLOUT || this == QUOTE
}

enum class ChartKind(val label: String) { BAR("Bar"), LINE("Line"), DONUT("Donut") }

/**
 * A named query the app runs (see [BindingResolver]). The enum name is what is stored and what the
 * model may write. [isSeries] bindings give a chart; the rest give rows or tiles.
 */
enum class Binding(val label: String, val isSeries: Boolean = false) {
    PROJECT_HEALTH("Project health"),
    METRICS("Metrics"),
    TASKS_BY_OWNER("Open tasks by owner", isSeries = true),
    TASKS_BY_STATUS("Tasks by status", isSeries = true),
    TASKS_DONE_PER_WEEK("Tasks done per week", isSeries = true),
    MEETINGS_PER_WEEK("Meetings per week", isSeries = true),
    OPEN_TASKS("Open tasks"),
    DECISIONS("Decisions"),
    OPEN_RISKS("Open risks and questions"),
    TIMELINE("Milestones"),
    PEOPLE_LOAD("People and load");

    /** Time-based series. A donut would hide the order, so these are bar or line only. */
    val isTimeSeries: Boolean get() = this == TASKS_DONE_PER_WEEK || this == MEETINGS_PER_WEEK

    /** Which component types may show this binding. A table shows any binding. */
    fun allowedFor(type: ComponentType): Boolean = when (type) {
        ComponentType.STATUS_HEADER -> this == PROJECT_HEALTH
        ComponentType.METRIC_TILES -> this == METRICS
        ComponentType.CHART -> isSeries
        ComponentType.TASK_LIST -> this == OPEN_TASKS
        ComponentType.DECISION_LOG -> this == DECISIONS
        ComponentType.RISKS -> this == OPEN_RISKS
        ComponentType.TIMELINE -> this == TIMELINE
        ComponentType.PEOPLE -> this == PEOPLE_LOAD
        ComponentType.TABLE -> true
        ComponentType.WHERE_IT_STANDS, ComponentType.QUOTE, ComponentType.CALLOUT -> false
    }
}

/** How far back or which slice a binding looks. [ALL] is the default and means no narrowing. */
enum class PageWindow(val label: String) {
    ALL("All"),
    OVERDUE("Overdue"),
    DUE_THIS_WEEK("Due this week"),
    LAST_4_WEEKS("Last 4 weeks")
}

/** A binding's filter. [ownerName] is the label the owner shows as ("You" for the app's own user). */
data class BindingFilter(val window: PageWindow = PageWindow.ALL, val ownerName: String? = null)

/**
 * One part of a page. [binding] is set for data parts; [text] and [citations] for prose parts.
 * [citations] are evidence ids in the form `kind:id` (see [EvidenceItem]).
 */
data class PageComponent(
    val id: String,
    val type: ComponentType,
    val title: String = "",
    val binding: Binding? = null,
    val filter: BindingFilter = BindingFilter(),
    val chart: ChartKind? = null,
    val text: String = "",
    val citations: List<String> = emptyList()
)

/** A saved page. [components] is the whole spec; the numbers are not in it. */
data class ProjectPage(
    val id: String,
    val projectId: String,
    val title: String,
    val purpose: PageAudience,
    val components: List<PageComponent>
)

/** Something a prose part may cite: a project, task, item or person, with a short label for the prompt. */
data class EvidenceItem(val citation: String, val label: String)
