package com.craftflowtechnologies.meetingmind.feature.work.pages

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.pages.Binding
import com.craftflowtechnologies.meetingmind.core.work.pages.BindingFilter
import com.craftflowtechnologies.meetingmind.core.work.pages.BoundData
import com.craftflowtechnologies.meetingmind.core.work.pages.ChartKind
import com.craftflowtechnologies.meetingmind.core.work.pages.ComponentType
import com.craftflowtechnologies.meetingmind.core.work.pages.PageComponent
import com.craftflowtechnologies.meetingmind.core.work.pages.PageGate
import com.craftflowtechnologies.meetingmind.core.work.pages.PageWindow
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
import com.craftflowtechnologies.meetingmind.core.work.stats.YOU_LABEL
import com.craftflowtechnologies.meetingmind.feature.work.WorkViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * One saved page. Numbers are live: every data part runs its binding when the page opens. Edit mode
 * (add, remove, reorder, chart type, filter) never uses AI. "Refresh the words" re-runs only the prose.
 */
@Composable
fun ProjectPageScreen(
    projectId: String,
    pageId: String,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val services = viewModel.pages
    val scope = rememberCoroutineScope()
    val fullAccess = DeepSynthesisWorkspace.hasPaidAccess(context)

    var stored by remember(pageId) { mutableStateOf<ProjectPage?>(null) }
    var loaded by remember(pageId) { mutableStateOf(false) }
    var draft by remember(pageId) { mutableStateOf<List<PageComponent>?>(null) }
    // A page that came out as the standard layout says why, once, when it opens.
    var message by remember(pageId) { mutableStateOf<String?>(PageComposeNotes.take(pageId)) }
    var busy by remember(pageId) { mutableStateOf(false) }
    var words by remember(pageId) { mutableStateOf("") }
    var revising by remember(pageId) { mutableStateOf(false) }
    // The page as it was before the last change in words, so one tap puts it back.
    var before by remember(pageId) { mutableStateOf<ProjectPage?>(null) }
    var menu by remember { mutableStateOf(false) }
    var addMenu by remember { mutableStateOf(false) }
    var confidential by remember(projectId) { mutableStateOf<Boolean?>(null) }

    androidx.compose.runtime.LaunchedEffect(pageId) {
        stored = services.repository.get(pageId)
        loaded = true
    }
    androidx.compose.runtime.LaunchedEffect(projectId) {
        confidential = withContext(Dispatchers.IO) {
            val nb = MeetMindDatabase.getInstance(context).notebookDao().getById(projectId)
            nb?.let { runCatching { org.json.JSONObject(it.propertiesJson).optBoolean("confidential", false) }.getOrDefault(false) } ?: false
        }
    }

    val page = stored
    val editing = draft != null
    val components = draft ?: page?.components.orEmpty()

    val data by produceState<Map<String, BoundData>>(emptyMap(), page?.id, page?.components) {
        value = resolveAll(services.resolver, projectId, components)
    }

    Scaffold(
        containerColor = SurfaceBase,
        bottomBar = {
            // Ask for a change in words. Hidden while the parts are edited by hand, and for a locked project.
            if (page != null && !editing && confidential == false) {
                Column(Modifier.fillMaxWidth().background(SurfaceBase).navigationBarsPadding().imePadding().padding(horizontal = MM.space.l, vertical = MM.space.s)) {
                    PageAskField(
                        text = words, onText = { words = it }, hint = PageAskCopy.CHANGE_HINT, busy = revising,
                        onSend = {
                            val request = words
                            revising = true
                            scope.launch {
                                val result = services.composer.revise(page, request)
                                revising = false
                                message = result.why
                                if (result.changed) {
                                    before = page
                                    stored = services.repository.save(result.page)
                                    words = ""
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).testTag("project_page")) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.xs, end = MM.space.xs, top = MM.space.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink) }
                Text(
                    page?.title ?: "Page",
                    style = MM.type.bodyStrong,
                    color = MM.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (page != null && !editing) {
                    IconButton(onClick = { draft = page.components }, modifier = Modifier.testTag("page_edit")) {
                        Icon(Icons.Filled.Edit, "Edit page", tint = MM.colors.inkSecondary)
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More", tint = MM.colors.inkSecondary) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text("Refresh the words") },
                            onClick = {
                                menu = false
                                if (page == null) return@DropdownMenuItem
                                if (!PageGate.mayRefreshWords(fullAccess)) { onOpenPaywall(); return@DropdownMenuItem }
                                busy = true
                                scope.launch {
                                    val after = services.composer.refreshWords(page, fullAccess)
                                    busy = false
                                    if (after == page) message = "Zuri could not reach the cloud, so the words are as they were. The numbers are already live."
                                    else {
                                        stored = services.repository.save(after)
                                        message = "Words refreshed. Numbers were not changed."
                                    }
                                }
                            }
                        )
                        DropdownMenuItem(text = { Text("Share as PDF") }, onClick = { menu = false; share(scope, context, page, data, pdf = true, confidential = confidential == true) { message = it } })
                        DropdownMenuItem(text = { Text("Share as image") }, onClick = { menu = false; share(scope, context, page, data, pdf = false, confidential = confidential == true) { message = it } })
                    }
                }
            }

            if (!loaded) {
                Text("Opening the page…", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(MM.space.l))
                return@Column
            }
            if (page == null) {
                Text("This page is gone.", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(MM.space.l))
                return@Column
            }

            message?.let {
                Text(it, style = MM.type.secondary, color = MM.colors.inkSecondary, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs))
            }
            before?.let { was ->
                TextButton(
                    onClick = { scope.launch { stored = services.repository.save(was); before = null; message = "Put back the way it was." } },
                    modifier = Modifier.padding(horizontal = MM.space.s).testTag("page_revise_undo")
                ) { Text("Undo the change", style = MM.type.bodyStrong, color = MM.colors.accent) }
            }
            if (busy) Text("Writing the words…", style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(horizontal = MM.space.l))
            if (revising) Text(PageAskCopy.WORKING, style = MM.type.secondary, color = MM.colors.inkMuted, modifier = Modifier.padding(horizontal = MM.space.l).testTag("page_revising"))

            LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 48.dp)) {
                items(components, key = { it.id }) { c ->
                    Column(Modifier.fillMaxWidth()) {
                        PagePartView(c, data[c.id])
                        if (editing) {
                            PartEditRow(
                                component = c,
                                canUp = components.indexOf(c) > 0,
                                canDown = components.indexOf(c) < components.size - 1,
                                onUp = { draft = move(draft.orEmpty(), c.id, -1) },
                                onDown = { draft = move(draft.orEmpty(), c.id, 1) },
                                onRemove = { draft = draft.orEmpty().filterNot { it.id == c.id } },
                                onChart = { draft = draft.orEmpty().map { if (it.id == c.id) it.copy(chart = nextChart(it)) else it } },
                                onWindow = { draft = draft.orEmpty().map { if (it.id == c.id) it.copy(filter = nextFilter(it.filter)) else it } },
                                onOwner = { draft = draft.orEmpty().map { if (it.id == c.id) it.copy(filter = it.filter.copy(ownerName = if (it.filter.ownerName == null) YOU_LABEL else null)) else it } }
                            )
                        }
                    }
                }
                if (editing) {
                    item(key = "edit-tools") {
                        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.m)) {
                            Box {
                                TextButton(onClick = { addMenu = true }, modifier = Modifier.testTag("page_add_part")) {
                                    Text("Add a part", style = MM.type.bodyStrong, color = MM.colors.accent)
                                }
                                DropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                                    ComponentType.entries.forEach { t ->
                                        DropdownMenuItem(
                                            text = { Text(t.label) },
                                            onClick = { addMenu = false; draft = draft.orEmpty() + defaultPart(t, draft.orEmpty()) }
                                        )
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(top = MM.space.s), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                                TextButton(onClick = { draft = null }) { Text("Discard", color = MM.colors.inkSecondary) }
                                Spacer(Modifier.weight(1f))
                                Button(
                                    onClick = {
                                        val next = page.copy(components = draft.orEmpty())
                                        scope.launch {
                                            stored = services.repository.save(next)
                                            draft = null
                                            message = "Page saved."
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk),
                                    modifier = Modifier.testTag("page_save")
                                ) { Text("Save page", style = MM.type.bodyStrong) }
                            }
                            Text(
                                "Hold nothing to move: use the arrows. None of this uses AI.",
                                style = MM.type.caption,
                                color = MM.colors.inkMuted,
                                modifier = Modifier.padding(top = MM.space.xs)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartEditRow(
    component: PageComponent,
    canUp: Boolean,
    canDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onRemove: () -> Unit,
    onChart: () -> Unit,
    onWindow: () -> Unit,
    onOwner: () -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(component.type.label, style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.weight(1f))
            IconButton(onClick = onUp, enabled = canUp) { Icon(Icons.Filled.KeyboardArrowUp, "Move up", tint = MM.colors.inkSecondary) }
            IconButton(onClick = onDown, enabled = canDown) { Icon(Icons.Filled.KeyboardArrowDown, "Move down", tint = MM.colors.inkSecondary) }
            IconButton(onClick = onRemove) { Icon(Icons.Filled.Close, "Remove part", tint = MM.colors.danger) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            if (component.type == ComponentType.CHART) {
                TextButton(onClick = onChart) { Text("Chart: ${(component.chart ?: ChartKind.BAR).label}", color = MM.colors.accent) }
            }
            if (component.binding?.let { it in windowedBindings } == true && component.type != ComponentType.CHART) {
                TextButton(onClick = onWindow) { Text("Show: ${component.filter.window.label}", color = MM.colors.accent) }
            }
            if (component.binding == Binding.OPEN_TASKS) {
                TextButton(onClick = onOwner) { Text(if (component.filter.ownerName == null) "Everyone" else "Mine only", color = MM.colors.accent) }
            }
        }
    }
}

private val windowedBindings = setOf(Binding.OPEN_TASKS, Binding.DECISIONS)

/** Resolves each distinct (binding, filter) once and maps it to the parts that show it. */
internal suspend fun resolveAll(
    resolver: com.craftflowtechnologies.meetingmind.core.work.pages.BindingResolver,
    projectId: String,
    components: List<PageComponent>
): Map<String, BoundData> {
    val cache = mutableMapOf<Pair<Binding, BindingFilter>, BoundData>()
    return components.mapNotNull { c ->
        val b = c.binding ?: return@mapNotNull null
        val key = b to c.filter
        val value = cache.getOrPut(key) { resolver.resolve(projectId, b, c.filter) }
        c.id to value
    }.toMap()
}

/** The part a person adds. Its binding is the default for its type; nothing is computed here. */
internal fun defaultPart(type: ComponentType, existing: List<PageComponent>): PageComponent {
    val id = "${type.name.lowercase()}-${System.currentTimeMillis()}-${existing.size}"
    val (binding, chart) = when (type) {
        ComponentType.STATUS_HEADER -> Binding.PROJECT_HEALTH to null
        ComponentType.METRIC_TILES -> Binding.METRICS to null
        ComponentType.CHART -> Binding.TASKS_BY_OWNER to ChartKind.BAR
        ComponentType.TASK_LIST -> Binding.OPEN_TASKS to null
        ComponentType.DECISION_LOG -> Binding.DECISIONS to null
        ComponentType.RISKS -> Binding.OPEN_RISKS to null
        ComponentType.TIMELINE -> Binding.TIMELINE to null
        ComponentType.PEOPLE -> Binding.PEOPLE_LOAD to null
        ComponentType.TABLE -> Binding.TASKS_BY_OWNER to null
        ComponentType.WHERE_IT_STANDS, ComponentType.CALLOUT, ComponentType.QUOTE -> null to null
    }
    val text = if (type.isProse) "Write your words here." else ""
    return PageComponent(id = id, type = type, title = type.label, binding = binding, chart = chart, text = text)
}

internal fun move(list: List<PageComponent>, id: String, delta: Int): List<PageComponent> {
    val from = list.indexOfFirst { it.id == id }
    val to = from + delta
    if (from < 0 || to !in list.indices) return list
    return list.toMutableList().apply { add(to, removeAt(from)) }
}

/** Bar, line, donut, with a time series skipping donut (see PageRules). */
internal fun nextChart(c: PageComponent): ChartKind {
    val timeSeries = c.binding?.isTimeSeries == true
    val order = if (timeSeries) listOf(ChartKind.BAR, ChartKind.LINE) else ChartKind.entries
    val current = c.chart ?: ChartKind.BAR
    return order[(order.indexOf(current).coerceAtLeast(0) + 1) % order.size]
}

/** All, then each window in turn, so every filter is one tap away. */
internal fun nextFilter(f: BindingFilter): BindingFilter {
    val order = PageWindow.entries
    return f.copy(window = order[(order.indexOf(f.window) + 1) % order.size])
}

private fun share(
    scope: kotlinx.coroutines.CoroutineScope,
    context: android.content.Context,
    page: ProjectPage?,
    data: Map<String, BoundData>,
    pdf: Boolean,
    confidential: Boolean,
    onMessage: (String) -> Unit
) {
    if (page == null) return
    if (!PageGate.mayShare(confidential)) {
        onMessage("This project stays on your phone, so its pages can't be shared.")
        return
    }
    scope.launch {
        val file = withContext(Dispatchers.IO) {
            if (pdf) PageExport.writePdf(context, page, data) else PageExport.writeImage(context, page, data)
        }
        val intent = PageExport.shareIntent(context, file, if (pdf) "application/pdf" else "image/png")
        context.startActivity(Intent.createChooser(intent, "Share page"))
    }
}
