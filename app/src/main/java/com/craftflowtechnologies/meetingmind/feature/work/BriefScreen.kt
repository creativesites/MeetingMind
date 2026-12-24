package com.craftflowtechnologies.meetingmind.feature.work

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.export.ExportFormat
import com.craftflowtechnologies.meetingmind.core.ui.work.CiteChip
import com.craftflowtechnologies.meetingmind.core.ui.work.WhereItRan
import com.craftflowtechnologies.meetingmind.core.work.Brief
import com.craftflowtechnologies.meetingmind.core.work.BriefAudience
import com.craftflowtechnologies.meetingmind.core.work.BriefCopy
import com.craftflowtechnologies.meetingmind.core.work.BriefEvidence
import com.craftflowtechnologies.meetingmind.core.work.BriefExport
import com.craftflowtechnologies.meetingmind.core.work.BriefKind
import com.craftflowtechnologies.meetingmind.core.work.BriefLength
import com.craftflowtechnologies.meetingmind.core.work.BriefLine
import com.craftflowtechnologies.meetingmind.core.work.BriefOptions
import com.craftflowtechnologies.meetingmind.core.work.BriefSection
import com.craftflowtechnologies.meetingmind.core.work.BriefSentence
import com.craftflowtechnologies.meetingmind.core.work.BriefStatus
import com.craftflowtechnologies.meetingmind.core.work.BriefTarget
import com.craftflowtechnologies.meetingmind.core.work.BriefTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChip
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveChipTone
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSourceQuote
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTileShape
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveInk
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The Intelligence Brief (docs/PLAN_PROFESSIONAL.md D5.3; spec §R5). The sections come from the
 * database and show at once; the model's two paragraphs fill in when they arrive, if there is a
 * model. Every citation opens the quote it stands on and plays it. There is no send action: a
 * brief is copied, exported or shared, and leaves only when the person does that.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun BriefScreen(
    target: BriefTarget,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    /** Lets the kind chips switch to another brief. Null: only the brief's own kind shows. */
    onOpenTarget: ((BriefTarget) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var options by remember(target) { mutableStateOf(BriefOptions.DEFAULT) }
    var brief by remember(target) { mutableStateOf<Brief?>(null) }
    var writing by remember(target) { mutableStateOf(true) }
    var refresh by remember(target) { mutableStateOf(0) }
    var open by remember(target) { mutableStateOf(setOf<String>()) }
    var exportMenu by remember { mutableStateOf(false) }
    var shaping by remember { mutableStateOf(false) }

    LaunchedEffect(target, options, refresh) {
        writing = true
        // Structure first, from the database; then the prose, which needs a model and may take a while.
        brief = viewModel.briefs.build(target, options, ask = false)
        brief = viewModel.briefs.build(target, options, refresh = refresh > 0)
        writing = false
    }

    fun save(format: ExportFormat, uri: android.net.Uri?) {
        val b = brief ?: return
        if (uri == null) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri)?.use { BriefExport.write(b, format, it) } }.isSuccess }
            Toast.makeText(context, if (ok) "Saved ${format.displayName}" else "Couldn't save it", Toast.LENGTH_SHORT).show()
        }
    }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.PDF.mimeType)) { save(ExportFormat.PDF, it) }
    val docx = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.DOCX.mimeType)) { save(ExportFormat.DOCX, it) }
    val markdown = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.MARKDOWN.mimeType)) { save(ExportFormat.MARKDOWN, it) }
    fun fileName(b: Brief, f: ExportFormat) = "${b.title.ifBlank { "Brief" }} - ${b.target.kind.label}.${f.extension}".replace('/', '-')
    fun toggle(key: String) { open = if (key in open) open - key else open + key }

    // On a page of its own where the phone can draw it; "more" opens the full brief with tone, language and files.
    var classic by remember(target) { mutableStateOf(false) }
    if (com.craftflowtechnologies.meetingmind.feature.world.ui.worldAvailable() && !classic) {
        com.craftflowtechnologies.meetingmind.feature.work.room.BriefPage(
            brief = brief, audience = options.audience, writing = writing, options = options,
            actions = com.craftflowtechnologies.meetingmind.feature.work.room.BriefRoomActions(
                back = onNavigateBack,
                audience = { options = options.copy(audience = it) },
                open = { itemId -> scope.launch { viewModel.evidenceOf(itemId)?.let { (m, at) -> onOpenMeeting(m, at) } } },
                share = {
                    brief?.let { b ->
                        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, b.title)
                            putExtra(Intent.EXTRA_TEXT, BriefCopy.plain(b, options))
                        }, "Share brief"))
                    }
                },
                pdf = { brief?.let { pdf.launch(fileName(it, ExportFormat.PDF)) } },
                copy = { brief?.let { copy(context, it, options) } },
                more = { classic = true },
                word = { brief?.let { docx.launch(fileName(it, ExportFormat.DOCX)) } },
                markdown = { brief?.let { markdown.launch(fileName(it, ExportFormat.MARKDOWN)) } },
                again = { refresh++ },
                options = { options = it }
            )
        )
        return
    }
    BriefContent(
        target = target, options = options, brief = brief, writing = writing, open = open,
        exportMenu = exportMenu, onExportMenu = { exportMenu = it }, onToggle = ::toggle,
        onCopy = { brief?.let { copy(context, it, options) } },
        onShare = {
            brief?.let { b ->
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, b.title)
                    putExtra(Intent.EXTRA_TEXT, BriefCopy.plain(b, options))
                }, "Share brief"))
            }
        },
        onExport = { f -> brief?.let { b -> when (f) { ExportFormat.PDF -> pdf.launch(fileName(b, f)); ExportFormat.DOCX -> docx.launch(fileName(b, f)); ExportFormat.MARKDOWN -> markdown.launch(fileName(b, f)); else -> Unit } } },
        onShape = { shaping = true }, onRefresh = { refresh++ },
        onNavigateBack = onNavigateBack, onOpenMeeting = onOpenMeeting, onOpenTarget = onOpenTarget,
        aiReport = { b ->
            com.craftflowtechnologies.meetingmind.core.aireport.ReportAiAction(source = {
                com.craftflowtechnologies.meetingmind.core.aireport.AiReportSource(
                    com.craftflowtechnologies.meetingmind.core.aireport.AiFeature.WORK_BRIEF,
                    BriefCopy.plain(b, options),
                    mustStayOnDevice = b.confidential,
                    moreMeetingIds = b.evidence.mapNotNull { it.meetingId }.distinct()
                )
            })
        }
    )

    if (shaping) {
        ShapeSheet(
            options = options,
            onChange = { options = it },
            onDismiss = { shaping = false }
        )
    }
}

/**
 * The brief page without its data: the top bar (back, Shape, share), the header with its status, the promises bar,
 * the sections as cards whose rows open their evidence, and the footer. Stateless, so it can be shot in tests;
 * [BriefScreen] owns the state, the exports and the AI report.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BriefContent(
    target: BriefTarget,
    options: BriefOptions,
    brief: Brief?,
    writing: Boolean,
    open: Set<String>,
    exportMenu: Boolean,
    onExportMenu: (Boolean) -> Unit,
    onToggle: (String) -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onShape: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenMeeting: (String, Long?) -> Unit,
    onOpenTarget: ((BriefTarget) -> Unit)?,
    aiReport: @Composable (Brief) -> Unit
) {
    val c = MM.colors
    Scaffold(containerColor = c.background) { padding ->
        val b = brief
        LazyColumn(Modifier.fillMaxSize().padding(padding).testTag("brief_screen"), contentPadding = PaddingValues(bottom = 40.dp)) {
            item { BriefTopBar(onNavigateBack = onNavigateBack, onShape = onShape, onShare = onShare) }
            if (b == null) {
                item { Text("Reading your record…", fontSize = 14.sp, color = c.inkMuted, modifier = Modifier.padding(20.dp)) }
            } else {
                item { BriefHeader(b, options, target, onOpenTarget) }
                b.progress?.let { progress -> item { PromisesCard(progress) } }

                // The real sections of the brief, in the order the brief reads.
                if (b.hasProse) {
                    proseCard("Executive picture", b, b.executive, open, onToggle, onOpenMeeting)
                } else if (writing && BriefSection.EXECUTIVE in options.sections) {
                    item { AliveCard(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), contentPadding = PaddingValues(16.dp)) { AliveLabel("Executive picture"); ProseSkeleton() } }
                }
                sectionCard("What changed", b.changes, b, open, onToggle, onOpenMeeting)
                sectionCard("Decisions to make", b.decisionsRequired, b, open, onToggle, onOpenMeeting)
                sectionCard("Decisions", b.decisions, b, open, onToggle, onOpenMeeting)
                sectionCard("You owe", b.youOwe, b, open, onToggle, onOpenMeeting)
                sectionCard("They owe", b.theyOwe, b, open, onToggle, onOpenMeeting)
                sectionCard("Risks", b.risks, b, open, onToggle, onOpenMeeting)
                sectionCard("Open questions", b.questions, b, open, onToggle, onOpenMeeting)
                sectionCard("Next 7 days", b.next7, b, open, onToggle, onOpenMeeting)
                if (b.recommended.isNotEmpty()) {
                    proseCard("Recommended next conversation", b, b.recommended, open, onToggle, onOpenMeeting)
                }
                // No model, or the prose failed: the sections are complete, the summary is a note with a retry.
                if (!writing && !b.hasProse && b.citedItemIds.isNotEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp).testTag("brief_no_prose")) {
                        Text(
                            "No written summary. It needs a model, and everything above comes straight from your record.",
                            fontSize = 14.sp, lineHeight = 21.sp, color = c.inkSecondary
                        )
                        AliveRowAction("Try again", onRefresh, Modifier.padding(top = 6.dp))
                    }
                }
                if (b.citedItemIds.isEmpty()) item {
                    Text(
                        "Nothing on record for this yet. Confirm a recording's Wrap-up and its decisions and promises land here.",
                        fontSize = 14.sp, lineHeight = 21.sp, color = c.inkMuted, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                }
                item { BriefActions(b, options, writing, exportMenu, onExportMenu, onCopy, onExport, onRefresh, aiReport) }
            }
        }
    }
}

@Composable
private fun BriefTopBar(onNavigateBack: () -> Unit, onShape: () -> Unit, onShare: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onNavigateBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink) }
        Spacer(Modifier.weight(1f))
        AliveChip("Shape", onClick = onShape)
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = onShare) { Icon(Icons.Filled.Share, "Share brief", tint = MM.colors.ink) }
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK, tint = MM.colors.ink)
    }
}

/** The eyebrow ("Brief · audience · range"), the title, the kind chips and the status line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BriefHeader(b: Brief, options: BriefOptions, target: BriefTarget, onOpenTarget: ((BriefTarget) -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        KindChips(target, onOpenTarget)
        AliveEyebrow("Brief · ${options.audience.label} · ${briefRangeLabel(b)}", modifier = Modifier.padding(top = 10.dp))
        AliveTitle(b.title, modifier = Modifier.padding(top = 6.dp).testTag("brief_title"), size = 30)
        BriefStatusBanner(b)
    }
}

/** The status in one line, from the brief's status and its commitments. Colour: warning when it needs attention. */
@Composable
private fun BriefStatusBanner(b: Brief) {
    val c = MM.colors
    val attention = b.status == BriefStatus.ATTENTION
    val tone = if (attention) c.warning else c.success
    val line = buildString {
        append(b.status.label)
        b.progress?.let { (done, total) -> append(" · $done of $total commitments done") }
    }
    Row(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(AliveTileShape).background(aliveWash(tone)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AliveDot(tone, size = 12.dp)
        Text(
            line, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.ink,
            modifier = Modifier.weight(1f).testTag("brief_status")
        )
    }
}

/** Kept and open promises as one bar. The brief counts completed commitments only, so there is no late segment. */
@Composable
private fun PromisesCard(progress: Pair<Int, Int>) {
    val c = MM.colors
    val (done, total) = progress
    if (total <= 0) return
    val kept = done.coerceIn(0, total)
    val open = total - kept
    AliveCard(Modifier.padding(horizontal = 16.dp).padding(top = 14.dp), contentPadding = PaddingValues(16.dp)) {
        AliveLabel("Promises", trailing = "$kept of $total kept")
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp).height(14.dp).clip(CircleShape).background(c.surfaceSunk)
        ) {
            if (kept > 0) Box(Modifier.weight(kept.toFloat()).fillMaxHeight().background(c.success))
            if (open > 0) Box(Modifier.weight(open.toFloat()).fillMaxHeight().background(c.warning))
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            PromiseLegend(c.success, "$kept kept")
            PromiseLegend(c.warning, "$open open")
        }
    }
}

@Composable
private fun PromiseLegend(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AliveDot(color, size = 8.dp)
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = MM.colors.inkSecondary)
    }
}

/** The brief's kind, and the other kinds it can open. Only kinds that need no new id are offered. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KindChips(target: BriefTarget, onOpenTarget: ((BriefTarget) -> Unit)?) {
    val kinds = listOfNotNull(target.kind, BriefKind.WEEKLY.takeIf { onOpenTarget != null && target.kind != BriefKind.WEEKLY })
    if (kinds.size < 2) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        kinds.forEach { kind ->
            Chip(kind.label, selected = kind == target.kind) { if (kind != target.kind) onOpenTarget?.invoke(BriefTarget.weekly) }
        }
    }
}

/** A section of the brief as a card: its label and count, then each line; a line opens its evidence quotes. */
private fun LazyListScope.sectionCard(
    title: String, lines: List<BriefLine>, b: Brief, open: Set<String>, toggle: (String) -> Unit, onOpenMeeting: (String, Long?) -> Unit
) {
    if (lines.isEmpty()) return
    item(key = "section-$title") {
        AliveCard(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
            AliveLabel(title, trailing = "${lines.size}")
            lines.forEachIndexed { i, l ->
                val key = "$title-${l.itemId}-$i"
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MM.colors.lineSoft))
                BriefLineRow(
                    line = l,
                    evidence = b.evidence.filter { it.itemId == l.itemId },
                    expanded = key in open,
                    onToggle = { toggle(key) },
                    onOpenMeeting = onOpenMeeting
                )
            }
        }
    }
}

/** The model's paragraph as a card: each sentence with its numbered citations; a citation opens its quote. */
@OptIn(ExperimentalLayoutApi::class)
private fun LazyListScope.proseCard(
    title: String, b: Brief, sentences: List<BriefSentence>, open: Set<String>, toggle: (String) -> Unit, onOpenMeeting: (String, Long?) -> Unit
) {
    item(key = "prose-$title") {
        AliveCard(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), contentPadding = PaddingValues(16.dp)) {
            AliveLabel(title)
            sentences.forEachIndexed { i, s ->
                val key = "p-$title-${s.text.hashCode()}-$i"
                val evidence = s.cites.mapNotNull { cite -> b.evidence.indexOfFirst { it.itemId == cite || it.evidenceId == cite }.takeIf { it >= 0 } }.distinct()
                Column(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                    Text(s.text, style = MM.type.scripture, color = MM.colors.ink)
                    if (evidence.isNotEmpty()) FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        evidence.forEach { n -> CiteChip(n + 1, onClick = { toggle(key) }) }
                    }
                    if (key in open) evidence.forEach { n ->
                        Spacer(Modifier.height(6.dp))
                        EvidenceQuote(b.evidence[n], onOpenMeeting)
                    }
                }
            }
        }
    }
}

/** One line of a section. Tapping it shows the quotes it stands on, each with play. */
@Composable
private fun BriefLineRow(line: BriefLine, evidence: List<BriefEvidence>, expanded: Boolean, onToggle: () -> Unit, onOpenMeeting: (String, Long?) -> Unit) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).heightIn(min = 48.dp).padding(vertical = 10.dp).testTag("brief_line")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f)) {
                Text(line.text, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
                line.detail?.let { Text(it, fontSize = 12.5.sp, color = c.inkMuted, modifier = Modifier.padding(top = 2.dp)) }
            }
            if (evidence.isNotEmpty()) {
                Text(
                    "${evidence.size} source${if (evidence.size == 1) "" else "s"}",
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = aliveInk(c.accent)
                )
            }
            Icon(
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide evidence" else "Show evidence",
                tint = c.inkMuted,
                modifier = Modifier.size(18.dp)
            )
        }
        if (expanded) {
            if (evidence.isEmpty()) {
                Text("No recording behind this one.", fontSize = 12.5.sp, color = c.inkMuted, modifier = Modifier.padding(top = 6.dp))
            } else {
                evidence.forEach { e ->
                    Spacer(Modifier.height(8.dp))
                    EvidenceQuote(e, onOpenMeeting)
                }
            }
        }
    }
}

/** A quote from the appendix: where it was said, and play. Without a recording there is no play. */
@Composable
private fun EvidenceQuote(e: BriefEvidence, onOpenMeeting: (String, Long?) -> Unit) {
    val meetingId = e.meetingId
    AliveSourceQuote(
        from = listOfNotNull(
            e.meetingTitle?.ifBlank { null },
            e.meetingAt?.let { dayLabel(it) },
            e.startMs?.let { formatTime(it) }
        ).joinToString(" · "),
        quote = e.quote,
        onPlay = if (meetingId != null) ({ onOpenMeeting(meetingId, e.startMs) }) else null
    )
}

/** Copy, export, refresh and the AI report, then the footer line that says what the brief was built from. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BriefActions(
    b: Brief,
    options: BriefOptions,
    writing: Boolean,
    exportMenu: Boolean,
    onExportMenu: (Boolean) -> Unit,
    onCopy: () -> Unit,
    onExport: (ExportFormat) -> Unit,
    onRefresh: () -> Unit,
    aiReport: @Composable (Brief) -> Unit
) {
    val c = MM.colors
    val meetings = b.evidence.mapNotNull { it.meetingId }.distinct().size
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AliveRowAction("Copy", onCopy)
            Box {
                AliveRowAction("Export", { onExportMenu(true) })
                DropdownMenu(expanded = exportMenu, onDismissRequest = { onExportMenu(false) }) {
                    DropdownMenuItem(text = { Text("PDF") }, onClick = { onExportMenu(false); onExport(ExportFormat.PDF) })
                    DropdownMenuItem(text = { Text("Word") }, onClick = { onExportMenu(false); onExport(ExportFormat.DOCX) })
                    DropdownMenuItem(text = { Text("Markdown") }, onClick = { onExportMenu(false); onExport(ExportFormat.MARKDOWN) })
                }
            }
            Spacer(Modifier.weight(1f))
            // Play's AI-content policy: the brief can be reported. Confidential briefs stay on the phone.
            if (!writing) aiReport(b)
            AliveRowAction(if (writing) "Writing…" else "Refresh", { if (!writing) onRefresh() })
        }
        Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WhereItRan(onDevice = b.confidential)
            Text(
                if (writing) "Writing the summary…" else "For ${options.audience.label.lowercase()} · ${options.tone.label.lowercase()} · ${options.language}",
                fontSize = 12.5.sp, color = c.inkMuted, modifier = Modifier.weight(1f)
            )
        }
        if (options.footer) {
            Text(
                buildString {
                    append(
                        if (meetings > 0) "Built from $meetings ${if (meetings == 1) "meeting" else "meetings"} behind these lines. Every line links to where it was said. "
                        else "Built from confirmed records. "
                    )
                    append(BriefCopy.footer(b))
                },
                fontSize = 12.5.sp, lineHeight = 18.sp, color = c.inkMuted,
                modifier = Modifier.padding(top = 12.dp).testTag("brief_footer")
            )
        }
    }
}

/** "Shape this brief": audience, tone, length, language, sections and footer. Changes the wording or the lines, never a fact. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShapeSheet(options: BriefOptions, onChange: (BriefOptions) -> Unit, onDismiss: () -> Unit) {
    val c = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surface, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 20.dp).testTag("brief_shape_sheet")) {
            Text("Shape this brief", style = MM.type.title, color = c.ink)
            Text(
                "Audience, tone and language change the written paragraphs. Length and sections choose which lines print. The facts never change.",
                style = MM.type.secondary, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp)
            )
            ShapeGroup("Audience") {
                BriefAudience.entries.forEach { a -> ShapeChoice(a.label, options.audience == a) { onChange(options.copy(audience = a)) } }
            }
            ShapeGroup("Tone") {
                BriefTone.entries.forEach { t -> ShapeChoice(t.label, options.tone == t) { onChange(options.copy(tone = t)) } }
            }
            ShapeGroup("Length") {
                BriefLength.entries.forEach { l -> ShapeChoice(l.label, options.length == l) { onChange(options.copy(length = l)) } }
            }
            ShapeGroup("Language") {
                BriefOptions.LANGUAGES.forEach { lang -> ShapeChoice(lang, options.language == lang) { onChange(options.copy(language = lang)) } }
            }
            ShapeGroup("Sections") {
                Column(Modifier.fillMaxWidth()) {
                    BriefSection.entries.forEach { s ->
                        val on = s in options.sections
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                                .clickable {
                                    onChange(options.copy(sections = if (on) options.sections - s else options.sections + s))
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = on, onCheckedChange = null)
                            Text(s.label, style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
                            if (s == BriefSection.EXECUTIVE || s == BriefSection.RECOMMENDED) Text("AI", style = MM.type.caption, color = c.accent)
                        }
                    }
                }
            }
            Text(
                "The evidence appendix also turns off the quotes and playback behind each line.",
                style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp)
            )
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Footer", style = MM.type.body, color = c.ink, modifier = Modifier.weight(1f))
                Switch(checked = options.footer, onCheckedChange = { onChange(options.copy(footer = it)) })
            }
            Text("Confidential material is never included.", style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp))
            AlivePrimaryButton("Done", onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShapeGroup(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = 14.dp)) {
        AliveLabel(label)
        FlowRow(Modifier.padding(top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

@Composable
private fun ShapeChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    AliveChip(label, onClick = onClick, tone = if (selected) AliveChipTone.SELECTED else AliveChipTone.NEUTRAL)
}

/** Copies the brief with both a formatted (HTML) and a plain-text form, so either paste works. */
private fun copy(context: Context, b: Brief, options: BriefOptions) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newHtmlText(b.title, BriefCopy.plain(b, options), BriefCopy.html(b, options)))
    Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
}

/** "This month", "1 Nov – 30 Nov", "since 1 Nov", or "all time", from the brief's own range. */
private fun briefRangeLabel(b: Brief): String {
    val fmt = SimpleDateFormat("d MMM", Locale.getDefault())
    val from = b.from ?: return "all time"
    val to = b.to ?: return "since ${fmt.format(Date(from))}"
    return "${fmt.format(Date(from))} – ${fmt.format(Date(to))}"
}

/** Three grey bars where the paragraphs will be: the sections are already on screen. */
@Composable
private fun ProseSkeleton() {
    val c = MM.colors
    Column(Modifier.fillMaxWidth().padding(top = 10.dp).testTag("brief_skeleton"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth(0.96f).height(12.dp).clip(MM.radius.small).background(c.surfaceSunk))
        Box(Modifier.fillMaxWidth(0.88f).height(12.dp).clip(MM.radius.small).background(c.surfaceSunk))
        Box(Modifier.fillMaxWidth(0.6f).height(12.dp).clip(MM.radius.small).background(c.surfaceSunk))
    }
}
