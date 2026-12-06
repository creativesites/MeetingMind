package com.craftflowtechnologies.meetingmind.feature.work.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.InboxItemEntity
import com.craftflowtechnologies.meetingmind.core.documents.DocumentReadState
import com.craftflowtechnologies.meetingmind.core.ui.work.ProgressRing
import com.craftflowtechnologies.meetingmind.core.ui.work.SourceChip
import com.craftflowtechnologies.meetingmind.core.ui.work.TrustKind
import com.craftflowtechnologies.meetingmind.core.ui.work.TrustMark
import com.craftflowtechnologies.meetingmind.core.ui.work.WhereItRan
import com.craftflowtechnologies.meetingmind.core.ui.work.projectColor
import com.craftflowtechnologies.meetingmind.core.work.Filing
import com.craftflowtechnologies.meetingmind.core.work.FilingAction
import com.craftflowtechnologies.meetingmind.core.work.InboxStatus
import com.craftflowtechnologies.meetingmind.feature.work.InboxInlineAudioPlayer
import com.craftflowtechnologies.meetingmind.feature.work.InboxLinkedMeeting
import com.craftflowtechnologies.meetingmind.feature.work.WorkViewModel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveKindPill
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTopBar
import com.craftflowtechnologies.meetingmind.feature.work.alive.MiniTower
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveRise
import com.craftflowtechnologies.meetingmind.feature.work.alive.aliveWash
import com.craftflowtechnologies.meetingmind.feature.work.formatImportDateTime
import com.craftflowtechnologies.meetingmind.feature.work.formatSource
import com.craftflowtechnologies.meetingmind.feature.work.kindMeta
import com.craftflowtechnologies.meetingmind.feature.work.relativeTimeLabel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.WorkAliveColors
import kotlinx.coroutines.launch
import java.io.File

/**
 * The item screen for one inbox item. It replaces the list inside the same Work Inbox route. Order: the stacked paper
 * (a document) or the player (audio and video) · title and source · the filed card once filed · the reading or
 * transcribing state · a failed state · what it says (the summary and its key lines, each with its page) · provenance
 * · honest notes · open document · MeetingMind suggests (the destination, why, the tasks to make, File it / Change) ·
 * the transcript with the grounded sentence highlighted.
 *
 * Nothing is filed until "File it" is tapped; the ticked tasks are the only ones filed.
 *
 * @param onOpenDocument opens the viewer; the page is the one a line names, or null for the first page.
 * @param onOpenProject opens the project a filed item went to.
 */
@Composable
fun InboxItemScreen(
    item: InboxItemEntity,
    linked: InboxLinkedMeeting?,
    viewModel: WorkViewModel,
    onBack: () -> Unit,
    onChange: () -> Unit,
    onDismiss: () -> Unit,
    onOpenDocument: ((Int?) -> Unit)?,
    onOpenProject: ((String) -> Unit)?,
    onOpenNote: (() -> Unit)?,
    onOpenTranscript: (() -> Unit)?,
    onRetryTranscription: () -> Unit,
    onRetryRead: () -> Unit,
    onConfigureTranscribe: (() -> Unit)?,
    onFailed: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val c = MM.colors

    val kindLabel = kindMeta(item.kind).label
    val isDocument = InboxRules.isDocument(item)
    val isYouTube = InboxRules.isYouTube(item)
    val isMediaItem = InboxRules.isMedia(item) || isYouTube
    val readState = DocumentReadState.from(item.readStatus, item.pageCount, item.readPages)
    val filed = item.status == InboxStatus.FILED.name
    val suggestion = InboxRules.suggestion(item)
    val proposal = suggestion?.takeIf { !filed && item.status == InboxStatus.PROPOSED.name }
    val summary = InboxRules.summaryOf(item, linked)
    val transcript = linked?.transcriptPreview?.takeIf { it.isNotBlank() }
    val runsOnDevice = viewModel.inboxRunsOnDevice()
    val keys = keysOf(suggestion)

    // The tasks the person has unticked. Everything the suggestion holds starts ticked.
    var unticked by remember(item.id) { mutableStateOf<Set<String>>(emptySet()) }

    val transcriptionFailed = item.transcriptionStatus == "FAILED"
    val readFailed = readState == DocumentReadState.Locked || readState == DocumentReadState.Failed
    val problem = transcriptionFailed || readFailed
    val reading = isDocument && (readState == DocumentReadState.Pending || readState is DocumentReadState.Reading)
    val waitingForSuggestion = isDocument && !filed && proposal == null &&
        (readState == DocumentReadState.Pending || readState is DocumentReadState.Reading)
    val title = displayTitle(item, linked)
    val sourceLine = listOf(
        formatSource(item.source)?.let { "From $it" } ?: kindLabel,
        relativeTimeLabel(item.createdAt)
    ).joinToString(" · ")

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 32.dp)
    ) {
        AliveTopBar(onBack = onBack, title = if (filed) "Filed" else "Inbox")

        // The document as a stacked paper object (#8b). Its label and lines come from the item, not from a sample.
        if (isDocument) {
            DocumentPaper(
                label = listOfNotNull(
                    kindLabel.uppercase(),
                    item.pageCount?.takeIf { it > 0 }?.let { "$it PAGES" }
                ).joinToString(" · "),
                title = title,
                labelColor = WorkAliveColors.KindFile,
                modifier = Modifier.fillMaxWidth().height(210.dp).aliveRise()
            )
        }

        // The player for audio and video (#8b).
        if (isMediaItem) {
            item.uri?.let { path ->
                Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    InboxInlineAudioPlayer(filePath = path, durationMs = item.mediaDurationMs)
                }
            }
        }

        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            AliveTitle(title, size = 24)
            Text(sourceLine, style = MM.type.secondary, color = c.inkMuted, modifier = Modifier.padding(top = 4.dp))
        }

        // Once filed: a card with where it went. Tapping it opens the project (or the note).
        if (filed) {
            val target = suggestion?.targetId
            val destination = suggestion?.let { destinationName(it) } ?: "a note"
            val projectOpener: (() -> Unit)? = if (onOpenProject != null && target != null) ({ onOpenProject(target) }) else null
            val open: (() -> Unit)? = projectOpener ?: onOpenNote
            AliveCard(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 14.dp),
                color = if (target != null) aliveWash(projectColor(target)) else aliveWash(c.accent),
                onClick = open,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (target != null) {
                        MiniTower(color = projectColor(target), width = 34.dp)
                    } else {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = c.success, modifier = Modifier.size(26.dp))
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text("Filed to $destination", style = MM.type.bodyStrong, color = c.ink)
                        Text(
                            "Find it in the project's notes. Tasks you added are in Tasks.",
                            style = MM.type.caption,
                            color = c.inkSecondary,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    if (open != null) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Open", tint = c.ink, modifier = Modifier.size(18.dp))
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { viewModel.unfileInbox(item.id) }) { Text("Undo") }
            }
        }

        // Provenance: From, the recognised person, Arrived, File and size.
        val fileSize = item.uri?.let { path -> runCatching { File(path).length() }.getOrNull() }
        ItemPanel {
            KeyRow("From", formatSource(item.source) ?: kindLabel)
            proposal?.takeIf { isPersonTarget(it) }?.let { KeyRow("Recognised as", it.targetLabel ?: "a person") }
            KeyRow("Arrived", formatImportDateTime(item.createdAt))
            KeyRow("File", listOfNotNull(item.uri?.let { File(it).name }, fileSize?.let { formatBytes(it) }).joinToString(" · ").ifBlank { "Not kept" })
            if (isDocument && readState is DocumentReadState.Done) {
                KeyRow("Pages", InboxRules.pagesLabel(readState.pageCount))
            }
        }

        // A recording or YouTube link that has not been transcribed yet: start it here, or change its settings.
        if (isMediaItem && item.transcriptionStatus == "PENDING" && !filed) {
            ItemPanel {
                AliveLabel(if (isYouTube) "Extract the YouTube transcript" else "Not transcribed yet", color = c.ink)
                Text(
                    "Transcribe it to read what was said. You can leave; it carries on.",
                    style = MM.type.caption,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlivePrimaryButton("Transcribe", onClick = onRetryTranscription)
                    onConfigureTranscribe?.let { settings ->
                        AliveSecondaryButton("Settings…", onClick = settings)
                    }
                }
            }
        }

        // Reading state with page progress (#8c).
        if (reading) {
            ItemPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val read = readState as? DocumentReadState.Reading
                    ProgressRing(done = read?.readPages ?: 0, total = read?.pageCount ?: 1)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            InboxRules.stateLine(item)?.text ?: "Reading on this phone",
                            style = MM.type.bodyStrong,
                            color = c.ink
                        )
                        Text(
                            "You can leave. When it finishes, MeetingMind suggests where it belongs, and every claim cites its page.",
                            style = MM.type.caption,
                            color = c.inkSecondary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
        }

        // Failed state (#8f): the reason in plain words, then what to do next.
        if (problem && !filed) {
            ItemPanel(color = aliveWash(c.danger)) {
                Text("This couldn't be read", style = MM.type.bodyStrong, color = c.danger)
                Text(
                    if (transcriptionFailed) "The recording is safe. It couldn't be transcribed on this phone."
                    else readState.message().orEmpty(),
                    style = MM.type.secondary,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (transcriptionFailed && isMediaItem) {
                        AlivePrimaryButton("Try again", onClick = onRetryTranscription)
                    } else if (readState == DocumentReadState.Failed) {
                        AlivePrimaryButton("Try again", onClick = onRetryRead)
                    }
                    AliveSecondaryButton("Choose a place", onClick = onChange)
                }
                Row(Modifier.padding(top = 4.dp)) {
                    TextButton(onClick = onDismiss) { Text("Dismiss") }
                }
            }
        }

        // What it says (#8c2): the summary, marked as a suggestion, then the key lines, each with its page.
        if (summary != null || keys.isNotEmpty()) {
            ItemPanel {
                AliveLabel("What it says")
                summary?.let {
                    Text(it, style = MM.type.body, color = c.ink, modifier = Modifier.padding(top = 8.dp))
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TrustMark(TrustKind.SUGGESTED)
                        WhereItRan(onDevice = runsOnDevice)
                    }
                }
                if (keys.isNotEmpty()) {
                    Column(Modifier.padding(top = 10.dp)) {
                        keys.forEach { key -> KeyLine(key, onOpenDocument) }
                    }
                    if (keys.any { it.page != null } && onOpenDocument != null) {
                        Text(
                            "Tap a line to open that page. Nothing here becomes a task until you say so.",
                            style = MM.type.caption,
                            color = c.inkMuted,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }

        // Honest notes (#8c4 and the other states): what could not be done, and why.
        val note: String? = when {
            isYouTube -> null
            item.kind == "URL" -> "Reading web pages: later. Links are filed by name for now."
            isDocument && !problem -> readState.message()
            else -> null
        }
        note?.let {
            ItemPanel {
                Text(it, style = MM.type.secondary, color = c.inkSecondary)
            }
        }

        if (isDocument) {
            ItemPanel {
                AlivePrimaryButton(
                    "Open document",
                    onClick = { onOpenDocument?.invoke(null) },
                    color = c.surfaceSunk,
                    contentColor = c.ink,
                    enabled = onOpenDocument != null,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // MeetingMind suggests (#8b, #8c2): the destination, why, the tasks to make, and File it / Change.
        if (proposal != null) {
            val tasks = proposal.tasks
            val checked = tasks.filter { it !in unticked }
            val decision = proposal.decision
            ItemPanel {
                AliveLabel("MeetingMind suggests", color = c.accent)
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AliveDot(color = proposal.targetId?.let { projectColor(it) } ?: c.accent, size = 10.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(destinationLine(proposal), style = MM.type.bodyStrong, color = c.ink)
                }
                Text(
                    "Why: " + (proposal.reason ?: "from what was shared"),
                    style = MM.type.caption,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                if (tasks.isNotEmpty()) {
                    Text("Tasks to make", style = MM.type.caption, color = c.inkMuted, modifier = Modifier.padding(top = 10.dp))
                }
                tasks.forEach { task ->
                    val page = proposal.citations[task]?.page
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = task !in unticked,
                            onCheckedChange = { on -> unticked = if (on) unticked - task else unticked + task }
                        )
                        Text(
                            task,
                            style = MM.type.secondary,
                            color = c.ink,
                            modifier = Modifier.weight(1f)
                        )
                        page?.let { p ->
                            SourceChip(label = "p. $p", onClick = { onOpenDocument?.invoke(p) })
                        }
                    }
                }
                decision?.let { d ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Decision: $d", style = MM.type.secondary, color = c.ink, modifier = Modifier.weight(1f))
                        proposal.citations[d]?.page?.let { p ->
                            SourceChip(label = "p. $p", onClick = { onOpenDocument?.invoke(p) })
                        }
                    }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlivePrimaryButton(
                        "File it",
                        onClick = {
                            // Only the ticked tasks are filed. With none ticked, the item is filed as a note.
                            val action = if (proposal.action == FilingAction.TASKS && checked.isEmpty()) FilingAction.NOTE else proposal.action
                            val toFile = proposal.copy(
                                action = action,
                                tasks = checked,
                                citations = proposal.citations.filterKeys { it in checked || it == decision }
                            )
                            scope.launch {
                                if (!viewModel.fileInbox(item, toFile)) onFailed("Couldn't file it")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AliveSecondaryButton("Change", onClick = onChange)
                }
            }
        } else if (waitingForSuggestion) {
            ItemPanel {
                Text(
                    "The suggestion comes when reading finishes. Nothing is filed until you confirm.",
                    style = MM.type.secondary,
                    color = c.inkSecondary
                )
            }
        } else if (!filed) {
            ItemPanel {
                AliveLabel("No suggestion yet", color = c.ink)
                Text(
                    "Works without AI. Pick a place; MeetingMind remembers for next time.",
                    style = MM.type.caption,
                    color = c.inkSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
                Row(Modifier.padding(top = 12.dp)) {
                    AlivePrimaryButton("File to…", onClick = onChange)
                }
            }
        }

        // Transcript with the grounded sentence highlighted (#8b).
        transcript?.let { text ->
            val highlight = c.accentWash
            val span = remember(text, claimsOf(proposal)) { InboxRules.groundedSpan(text, claimsOf(proposal)) }
            val annotated = remember(text, span, highlight) {
                buildAnnotatedString {
                    val r = span
                    if (r == null) {
                        append(text)
                    } else {
                        append(text.substring(0, r.first))
                        withStyle(SpanStyle(background = highlight)) { append(text.substring(r.first, r.last + 1)) }
                        append(text.substring(r.last + 1))
                    }
                }
            }
            ItemPanel {
                AliveLabel("Transcript")
                Text(annotated, style = MM.type.secondary, color = c.ink, modifier = Modifier.padding(top = 6.dp))
                onOpenTranscript?.let {
                    TextButton(onClick = it, modifier = Modifier.padding(top = 4.dp)) { Text("Open transcript") }
                }
            }
        }
    }
}

/** One key line from the extracted data: a task or the decision, and the page it was found on. */
private data class ItemKey(val kind: String, val text: String, val page: Int?, val color: Color)

/** The key lines of a suggestion: each task, then the decision, with the page each was read from. */
private fun keysOf(filing: Filing?): List<ItemKey> {
    if (filing == null) return emptyList()
    val tasks = filing.tasks.map { ItemKey("Task", it, filing.citations[it]?.page, WorkAliveColors.KindChange) }
    val decision = filing.decision?.let { ItemKey("Decision", it, filing.citations[it]?.page, WorkAliveColors.KindDecision) }
    return tasks + listOfNotNull(decision)
}

/** One key line: its kind pill, the text, and the page. Tapping it opens that page when the document can be opened. */
@Composable
private fun KeyLine(key: ItemKey, onOpenDocument: ((Int?) -> Unit)?) {
    val open = onOpenDocument
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = key.page != null && open != null, role = Role.Button) { open?.invoke(key.page) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AliveKindPill(key.kind, key.color)
        Text(key.text, style = MM.type.secondary, color = MM.colors.ink, modifier = Modifier.weight(1f))
        key.page?.let { Text("p. $it", style = MM.type.caption, color = MM.colors.inkMuted) }
    }
}

/**
 * The document as a stack of paper: two sheets behind, turned a little, and the front sheet with its label, title and
 * text lines. The lines are a texture, not the text of the document.
 */
@Composable
private fun DocumentPaper(label: String, title: String, labelColor: Color, modifier: Modifier = Modifier) {
    val c = MM.colors
    val sheet = RoundedCornerShape(10.dp)
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 150.dp, height = 196.dp)
                .graphicsLayer {
                    rotationZ = -6f
                    translationX = -10.dp.toPx()
                    translationY = 6.dp.toPx()
                }
                .clip(sheet)
                .background(c.surfaceRaised)
                .border(1.dp, c.lineSoft, sheet)
        )
        Box(
            Modifier
                .size(width = 150.dp, height = 196.dp)
                .graphicsLayer {
                    rotationZ = 4f
                    translationX = 8.dp.toPx()
                    translationY = 2.dp.toPx()
                }
                .clip(sheet)
                .background(c.surfaceRaised)
                .border(1.dp, c.lineSoft, sheet)
        )
        Column(
            Modifier
                .size(width = 150.dp, height = 196.dp)
                .shadow(14.dp, sheet, ambientColor = c.ink.copy(alpha = 0.06f), spotColor = c.ink.copy(alpha = 0.18f))
                .clip(sheet)
                .background(c.surfaceRaised)
                .border(1.dp, c.lineSoft, sheet)
                .padding(14.dp)
        ) {
            Text(label, style = MM.type.caption, fontWeight = FontWeight.ExtraBold, color = labelColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                title,
                style = MM.type.bodyStrong,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp)
            )
            val widths = listOf(1f, 0.92f, 0.96f, 0.7f, 1f, 0.88f, 0.94f, 0.6f, 0.8f)
            widths.forEachIndexed { i, w ->
                Box(
                    Modifier
                        .padding(top = if (i == 0) 12.dp else 7.dp)
                        .height(5.dp)
                        .fillMaxWidth(w)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (i == 3 || i == 6) WorkAliveColors.KindTheyOwe.copy(alpha = 0.55f) else c.lineSoft)
                )
            }
        }
    }
}

private fun claimsOf(filing: Filing?): List<String> =
    filing?.let { it.tasks + listOfNotNull(it.decision) }.orEmpty()

private fun destinationLine(filing: Filing): String = when (filing.action) {
    FilingAction.NOTE -> "Keep as a note in ${filing.targetLabel ?: "Inbox"}"
    FilingAction.TASKS -> "Make tasks in ${filing.targetLabel ?: "Inbox"}"
    FilingAction.DECISION -> "Record a decision in ${filing.targetLabel ?: "Inbox"}"
    FilingAction.CONTACT -> "Add ${filing.contactName ?: filing.contactEmail ?: "a person"} to people"
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1_000_000L -> "%.1f MB".format(bytes / 1_000_000.0)
    bytes >= 1_000L -> "%d KB".format(bytes / 1_000L)
    else -> "$bytes B"
}

/** A panel on the item page: a Work card with the page's side margins. */
@Composable
private fun ItemPanel(
    modifier: Modifier = Modifier,
    color: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AliveCard(
        modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        color = color ?: MM.colors.surfaceRaised,
        contentPadding = PaddingValues(16.dp),
        content = content
    )
}

@Composable
private fun KeyRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
        Text(label, style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.width(104.dp))
        Text(value, style = MM.type.secondary, color = MM.colors.ink, modifier = Modifier.weight(1f))
    }
}
