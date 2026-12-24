package com.craftflowtechnologies.meetingmind.feature.youtube

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.NoteRecipes
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreview
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubePreviews
import com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser
import com.craftflowtechnologies.meetingmind.feature.importing.YouTubeClipboard
import com.craftflowtechnologies.meetingmind.feature.importing.YouTubeLinks
import com.craftflowtechnologies.meetingmind.feature.navigation.Routes
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/** What the person asked to have listened for, held until the import picks it up. */
object YouTubeFocus {
    private val byVideo = HashMap<String, String>()

    @Synchronized fun set(videoId: String, focus: String) {
        if (focus.isBlank()) byVideo.remove(videoId) else byVideo[videoId] = focus
    }

    @Synchronized fun take(videoId: String): String? = byVideo.remove(videoId)
}

/** "Listen out for": the chips, and the instruction each adds to the reading. */
internal val FOCUS_CHOICES: List<Pair<String, String>> = listOf(
    "Key definitions" to "Give every term the speaker defines, with the definition.",
    "Things to do" to "Note everything the speaker asks or suggests the listener do.",
    "Numbers and studies" to "Note the figures, dates and studies mentioned.",
    "Anything about exams" to "Note anything said about exams, tests or what will be assessed."
)

/** The note a kind of video becomes, in the words its recipe uses. */
internal fun lensSections(kind: RecordingType): List<String> =
    if (kind == RecordingType.GENERAL) listOf("The big idea", "Worth remembering", "The parts that matter", "What to try")
    else NoteRecipes.forType(kind).sections.map { it.title }.take(5)

private fun lensLine(kind: RecordingType): String = when (kind) {
    RecordingType.GENERAL -> "I'll work out what it is and write it up to suit."
    RecordingType.LECTURE -> "For a class you want to be ready for."
    RecordingType.SERMON -> "The message, the passages, and what to live out."
    RecordingType.MOTIVATION -> "A talk you want to act on."
    RecordingType.LIFE_SKILLS -> "Steps you can follow along."
    else -> "Notes shaped for ${kind.displayName.lowercase()}."
}

/**
 * The first two steps of "notes from a video", over the whole screen: paste the link and see which
 * video it is, then choose how it should be listened to.
 */
@Composable
fun YouTubeFlow(
    from: NotebookSpace?,
    initialLink: String?,
    courseId: String?,
    onDismiss: () -> Unit,
    onGo: (String) -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        YouTubeFlowContent(from, initialLink, courseId, onDismiss, onGo)
    }
}

@Composable
internal fun YouTubeFlowContent(
    from: NotebookSpace?,
    initialLink: String?,
    courseId: String?,
    onDismiss: () -> Unit,
    onGo: (String) -> Unit,
    preview: suspend (String) -> YouTubePreview? = { link -> YouTubeUrlParser.parse(link)?.let { YouTubePreviews.fetch(it) } }
) {
    val context = LocalContext.current
    val spaces = LocalAppIdentity.current.spaces
    // Pre-filled from the clipboard only when Android already says it holds a link; Paste reads it on request.
    var link by rememberSaveable { mutableStateOf(initialLink ?: YouTubeClipboard.youTubeLink(context).orEmpty()) }
    val kinds = remember(spaces) { YouTubeLinks.kindsFor(spaces) }
    var kind by rememberSaveable { mutableStateOf(YouTubeLinks.startKind(from, spaces)) }
    var listening by rememberSaveable { mutableStateOf(false) }
    var focus by rememberSaveable { mutableStateOf(emptySet<String>().toList()) }
    val ready by produceState<Boolean?>(null) { value = runCatching { CloudAi.transport(context).refreshConfigured() }.getOrDefault(false) }
    val parsed = remember(link) { YouTubeUrlParser.parse(link) }
    val found by produceState<YouTubePreview?>(null, parsed?.videoId) {
        value = null
        if (parsed != null) {
            delay(250)
            value = preview(parsed.canonicalWatchUrl)
        }
    }

    BackHandler(enabled = listening) { listening = false }

    fun setUp() = onGo(Routes.MODELS)
    fun go() {
        val video = parsed ?: return
        YouTubeFocus.set(video.videoId, FOCUS_CHOICES.filter { it.first in focus }.joinToString(" ") { it.second })
        onGo(YouTubeLinks.route(video.canonicalWatchUrl, kind))
    }

    if (!listening) {
        YouTubeStage(
            eyebrow = "Notes from a video",
            title = if (parsed == null) "Which video shall we watch?" else "That's the one?",
            modifier = Modifier.testTag("youtube_sheet"),
            navigationIcon = Icons.Rounded.Close,
            navigationLabel = "Close",
            onNavigate = onDismiss,
            scene = {
                Column(Modifier.padding(horizontal = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    VideoScreen3D(parsed?.let { YouTubePreviews.thumbnailUrl(it.videoId) }, found?.title, Modifier.weight(1f, fill = false))
                    Spacer(Modifier.height(MM.space.m))
                    StageCompanion(
                        say = when {
                            parsed == null -> "Paste me a link and I'll watch it with you."
                            found != null -> "Found it. I'll take careful notes."
                            else -> "A video! I'll take careful notes."
                        },
                        state = if (parsed == null) CompanionState.CURIOUS else CompanionState.PROUD,
                        size = 88.dp
                    )
                }
            },
            panel = {
                LinkField(link, parsed == null) { link = it }
                found?.let {
                    Spacer(Modifier.height(MM.space.s))
                    Text(it.title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("youtube_preview_title"))
                    it.channel?.let { name -> Text(name, style = MM.type.caption, color = MM.colors.inkSecondary) }
                }
                Spacer(Modifier.height(MM.space.s))
                Text("Or share a video here straight from the YouTube app.", style = MM.type.caption, color = MM.colors.inkMuted)
                if (courseId != null) {
                    Text("The notes go into the course you chose.", style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.testTag("youtube_sheet_course"))
                }
                if (ready == false) SetUpNotice(::setUp)
                Spacer(Modifier.height(MM.space.m))
                StageButton(
                    text = "Choose how to listen",
                    onClick = { listening = true },
                    enabled = parsed != null,
                    modifier = Modifier.testTag("youtube_sheet_next")
                )
            }
        )
    } else {
        LensStage(
            kinds = kinds,
            kind = kind,
            onKind = { kind = it },
            focus = focus.toSet(),
            onFocus = { label -> focus = if (label in focus) focus - label else focus + label },
            ready = ready,
            onSetUp = ::setUp,
            onBack = { listening = false },
            onWatch = ::go
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LensStage(
    kinds: List<RecordingType>,
    kind: RecordingType,
    onKind: (RecordingType) -> Unit,
    focus: Set<String>,
    onFocus: (String) -> Unit,
    ready: Boolean?,
    onSetUp: () -> Unit,
    onBack: () -> Unit,
    onWatch: () -> Unit
) {
    val c = MM.colors
    val reduced = MM.motion.reduced
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(initialPage = kinds.indexOf(kind).coerceAtLeast(0)) { kinds.size }
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect { page -> kinds.getOrNull(page)?.let(onKind) }
    }
    fun choose(k: RecordingType) {
        onKind(k)
        val page = kinds.indexOf(k)
        scope.launch { if (reduced) pager.scrollToPage(page) else pager.animateScrollToPage(page) }
    }
    YouTubeStage(
        eyebrow = "How should I listen?",
        title = "Pick a lens",
        modifier = Modifier.testTag("youtube_sheet"),
        navigationIcon = Icons.AutoMirrored.Rounded.ArrowBack,
        onNavigate = onBack,
        scene = {
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(horizontal = 56.dp),
                pageSpacing = 12.dp,
                modifier = Modifier.fillMaxWidth().testTag("youtube_lens_pager")
            ) { page ->
                val k = kinds[page]
                Surface(
                    onClick = { choose(k) },
                    color = c.surface,
                    shape = MM.radius.card,
                    border = BorderStroke(if (k == kind) 2.dp else 1.dp, if (k == kind) c.accent else c.line),
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.92f)
                        .graphicsLayer {
                            // Cards beside the chosen one turn away, like pages in a ring.
                            val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                            if (!reduced) {
                                rotationY = off.coerceIn(-1f, 1f) * 28f
                                cameraDistance = 12f * density
                            }
                            val scale = 1f - 0.1f * off.absoluteValue.coerceAtMost(1f)
                            scaleX = scale
                            scaleY = scale
                        }
                        .semantics { role = Role.RadioButton }
                ) {
                    Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)) {
                        Text(YouTubeLinks.label(k), style = MM.type.title, color = c.ink)
                        Text(lensLine(k), style = MM.type.caption, color = c.inkSecondary)
                        Spacer(Modifier.height(MM.space.m))
                        Text("YOUR NOTE WILL HAVE", style = MM.type.overline, color = c.inkMuted)
                        lensSections(k).forEach { Text("•  $it", style = MM.type.secondary, color = c.ink, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
            }
        },
        panel = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                kinds.forEach { k -> Choice(YouTubeLinks.label(k), k == kind, "youtube_kind_${k.name.lowercase()}") { choose(k) } }
            }
            Spacer(Modifier.height(MM.space.s))
            Text("LISTEN OUT FOR (OPTIONAL)", style = MM.type.overline, color = c.inkMuted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FOCUS_CHOICES.forEach { (label, _) -> Choice(label, label in focus, "youtube_focus") { onFocus(label) } }
            }
            if (ready == false) SetUpNotice(onSetUp)
            Spacer(Modifier.height(MM.space.m))
            StageButton("Watch it for me", onWatch, enabled = ready != false, gold = true, modifier = Modifier.testTag("youtube_sheet_go"))
        }
    )
}

@Composable
private fun Choice(label: String, selected: Boolean, tag: String, onClick: () -> Unit) {
    val c = MM.colors
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MM.type.secondary) },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.surfaceRaised, labelColor = c.inkSecondary,
            selectedContainerColor = c.accentWash, selectedLabelColor = c.ink
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun LinkField(link: String, invalid: Boolean, onChange: (String) -> Unit) {
    val context = LocalContext.current
    val c = MM.colors
    OutlinedTextField(
        value = link,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text("youtube.com/watch?v=… or youtu.be/…", style = MM.type.body, color = c.inkMuted) },
        trailingIcon = {
            IconButton(onClick = { YouTubeClipboard.text(context)?.let { onChange(it.trim()) } }, modifier = Modifier.testTag("youtube_sheet_paste")) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = c.accent)
            }
        },
        isError = link.isNotBlank() && invalid,
        supportingText = if (link.isNotBlank() && invalid) {
            { Text("That isn't a YouTube video link.", style = MM.type.caption, color = c.danger) }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = c.ink, unfocusedTextColor = c.ink,
            focusedBorderColor = c.accent, unfocusedBorderColor = c.line, cursorColor = c.accent
        ),
        modifier = Modifier.fillMaxWidth().testTag("youtube_sheet_link")
    )
}

@Composable
private fun ColumnScope.SetUpNotice(onSetUp: () -> Unit) {
    val c = MM.colors
    Spacer(Modifier.height(MM.space.s))
    Surface(shape = MM.radius.card, color = c.surfaceSunk, border = BorderStroke(1.dp, c.line), modifier = Modifier.fillMaxWidth().testTag("youtube_sheet_setup")) {
        Column(Modifier.padding(MM.space.m)) {
            Text("Needs Internet mode with Google's AI", style = MM.type.bodyStrong, color = c.ink)
            Text("Videos are read online, so turn on Google's AI first. Your recordings still stay on-device.", style = MM.type.caption, color = c.inkSecondary)
            TextButton(onClick = onSetUp, contentPadding = PaddingValues(0.dp)) {
                Text("Set up Google's AI", style = MM.type.bodyStrong, color = c.accent)
            }
        }
    }
}
