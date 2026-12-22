package com.craftflowtechnologies.meetingmind.feature.importing

import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import android.app.Application
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.audio.AudioExtractor
import com.craftflowtechnologies.meetingmind.core.audio.NoAudioTrackException
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.Meeting
import com.craftflowtechnologies.meetingmind.core.model.MeetingSource
import com.craftflowtechnologies.meetingmind.core.repository.MeetingRepository
import com.craftflowtechnologies.meetingmind.core.ui.SectionCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkFaint
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.LineFaint
import com.craftflowtechnologies.meetingmind.ui.theme.LineSoft

data class ImportMediaState(
    val uri: Uri? = null,
    val fileName: String? = null,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val isVideo: Boolean = false,
    val isExtracting: Boolean = false,
    val extractionProgress: Float = 0f,
    val meetingId: String? = null,
    val extractedAudioFile: File? = null,
    val youtubeUrl: String? = null,
    val youtubeVideoId: String? = null,
    val error: String? = null,
    /** Import creates the meeting the instant a file is picked (so extraction can start right
     * away), before there's been any chance to ask what it is — this is filled in afterward,
     * once a real file exists to attach context to. Defaults mirror RecordingContext's own. */
    val recordingType: com.craftflowtechnologies.meetingmind.core.model.RecordingType = com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL,
    val customContextText: String = "",
    val speakerCountPreference: Int? = null
)

class ImportViewModel @JvmOverloads constructor(
    application: Application,
    private val audioExtractor: AudioExtractor = AudioExtractor(application),
    private val meetingRepository: MeetingRepository = MeetingRepository(application, MeetMindDatabase.getInstance(application))
) : AndroidViewModel(application) {

    private val _importState = MutableStateFlow(ImportMediaState())
    val importState: StateFlow<ImportMediaState> = _importState.asStateFlow()

    private var extractionJob: Job? = null

    fun handleSelectedUri(uri: Uri) {
        cancelExtraction()
        extractionJob = viewModelScope.launch {
            _importState.value = _importState.value.copy(
                isExtracting = true,
                extractionProgress = 0f,
                error = null
            )
            try {
                val meetingId = UUID.randomUUID().toString()
                val info = audioExtractor.importAndExtract(uri, meetingId) { progress ->
                    _importState.value = _importState.value.copy(extractionProgress = progress)
                }

                val importedName = info.fileName.substringBeforeLast(".")
                val meeting = meetingRepository.createInitialMeeting(
                    id = meetingId,
                    title = importedName,
                    source = if (info.isVideo) MeetingSource.IMPORTED_VIDEO else MeetingSource.IMPORTED_AUDIO,
                    audioFilePath = info.outputFile.absolutePath,
                    // A recorder's "AUD_0042" is not a title. Only a name that actually says
                    // something about the content is frozen as IMPORT; everything else keeps the
                    // AI source so processing can give it a real title from what was said.
                    titleSource = if (
                        com.craftflowtechnologies.meetingmind.core.common.MeetingTitleGenerator
                            .isUsableImportedTitle(importedName)
                    ) {
                        com.craftflowtechnologies.meetingmind.core.model.TitleSource.IMPORT
                    } else {
                        com.craftflowtechnologies.meetingmind.core.model.TitleSource.AI
                    }
                )

                // If this file came from the Work Inbox, link the new Meeting back to the Inbox item
                // so transcription progress, AI summary, and Note links stay connected end-to-end.
                runCatching {
                    val inboxDao = MeetMindDatabase.getInstance(getApplication()).inboxDao()
                    val matched = uri.path?.let { inboxDao.getByUri(it) } ?: inboxDao.getByUri(uri.toString())
                    if (matched != null) {
                        inboxDao.updateTranscription(
                            id = matched.id,
                            status = "TRANSCRIBING",
                            meetingId = meeting.id,
                            durationMs = info.durationMs.takeIf { it > 0L }
                        )
                    }
                }

                _importState.value = ImportMediaState(
                    uri = uri,
                    fileName = info.fileName,
                    durationMs = info.durationMs,
                    sizeBytes = info.sizeBytes,
                    isVideo = info.isVideo,
                    isExtracting = false,
                    extractionProgress = 1f,
                    meetingId = meeting.id,
                    extractedAudioFile = info.outputFile
                )
            } catch (e: CancellationException) {
                _importState.value = _importState.value.copy(
                    isExtracting = false,
                    extractionProgress = 0f
                )
            } catch (e: NoAudioTrackException) {
                _importState.value = _importState.value.copy(
                    isExtracting = false,
                    extractionProgress = 0f,
                    error = e.localizedMessage ?: "This video does not contain an audio track."
                )
            } catch (e: Exception) {
                _importState.value = _importState.value.copy(
                    isExtracting = false,
                    extractionProgress = 0f,
                    error = "Failed to import file: ${e.localizedMessage}"
                )
            }
        }
    }

    fun handleYouTubeUrl(rawUrl: String, customTitle: String? = null) {
        cancelExtraction()
        val parsed = com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.parse(rawUrl)
        if (parsed == null) {
            _importState.value = _importState.value.copy(
                error = "Please enter a valid YouTube link (e.g. youtube.com/watch?v=... or youtu.be/...)."
            )
            return
        }
        extractionJob = viewModelScope.launch {
            try {
                val meetingId = UUID.randomUUID().toString()
                val initialTitle = customTitle?.trim()?.takeIf { it.isNotEmpty() }
                    ?: "YouTube Video (${parsed.videoId})"
                val meeting = meetingRepository.createInitialMeeting(
                    id = meetingId,
                    title = initialTitle,
                    source = MeetingSource.YOUTUBE_VIDEO,
                    audioFilePath = parsed.canonicalWatchUrl,
                    recordingType = _importState.value.recordingType,
                    speakerCountPreference = 1,
                    titleSource = if (!customTitle.isNullOrBlank()) {
                        com.craftflowtechnologies.meetingmind.core.model.TitleSource.USER
                    } else {
                        com.craftflowtechnologies.meetingmind.core.model.TitleSource.AI
                    }
                )
                runCatching {
                    val inboxDao = MeetMindDatabase.getInstance(getApplication()).inboxDao()
                    val matched = inboxDao.getByUri(parsed.canonicalWatchUrl) ?: inboxDao.getByUri(rawUrl.trim())
                    if (matched != null) {
                        inboxDao.updateTranscription(
                            id = matched.id,
                            status = "TRANSCRIBING",
                            meetingId = meeting.id
                        )
                    }
                }
                _importState.value = ImportMediaState(
                    fileName = parsed.canonicalWatchUrl,
                    isVideo = true,
                    meetingId = meeting.id,
                    youtubeUrl = parsed.canonicalWatchUrl,
                    youtubeVideoId = parsed.videoId,
                    recordingType = com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL,
                    speakerCountPreference = 1
                )
            } catch (e: Exception) {
                _importState.value = _importState.value.copy(
                    error = "Could not prepare YouTube link: ${e.localizedMessage}"
                )
            }
        }
    }

    fun clearSelection() {
        cancelExtraction()
        _importState.value = ImportMediaState()
    }

    fun cancelExtraction() {
        extractionJob?.cancel()
        extractionJob = null
        if (_importState.value.isExtracting) {
            _importState.value = _importState.value.copy(
                isExtracting = false,
                extractionProgress = 0f
            )
        }
    }

    fun selectRecordingType(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType) {
        _importState.value = _importState.value.copy(recordingType = type)
    }

    fun updateCustomContext(text: String) {
        _importState.value = _importState.value.copy(customContextText = text)
    }

    fun selectSpeakerCount(count: Int?) {
        _importState.value = _importState.value.copy(speakerCountPreference = count)
    }

    /** Persists the type/speaker context the user just chose onto the meeting row import already
     * created, then hands off to processing — called right before [onStartProcessing] so the
     * pipeline sees the real context on its very first read, never a stale GENERAL default. */
    /** The kind and "listen out for" chosen in the video flow, saved before the video is read. */
    suspend fun applyYouTubeChoice(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType) {
        val meetingId = _importState.value.meetingId ?: return
        val videoId = com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.parse(_importState.value.youtubeUrl)?.videoId
        meetingRepository.updateRecordingContext(
            meetingId,
            com.craftflowtechnologies.meetingmind.core.model.RecordingContext(
                recordingType = type,
                speakerCountPreference = 1,
                customContext = videoId?.let { com.craftflowtechnologies.meetingmind.feature.youtube.YouTubeFocus.take(it) }
            )
        )
    }

    suspend fun applyRecordingContext() {
        val meetingId = _importState.value.meetingId ?: return
        val state = _importState.value
        meetingRepository.updateRecordingContext(
            meetingId,
            com.craftflowtechnologies.meetingmind.core.model.RecordingContext(
                recordingType = state.recordingType,
                speakerCountPreference = state.speakerCountPreference,
                customContext = state.customContextText.trim().ifBlank { null }.takeIf { state.recordingType == com.craftflowtechnologies.meetingmind.core.model.RecordingType.CUSTOM }
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportScreen(
    viewModel: ImportViewModel,
    onNavigateBack: () -> Unit,
    onStartProcessing: (meetingId: String, audioPath: String, durationMs: Long) -> Unit
) {
    val state by viewModel.importState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    var showAllTypes by remember { mutableStateOf(false) }
    var showSpeakerPicker by remember { mutableStateOf(false) }
    var youtubeInput by remember { mutableStateOf("") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        uri?.let { viewModel.handleSelectedUri(it) }
    }

    Scaffold(containerColor = SurfaceBase) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
        ) {
            // #5c header: a back chevron and a plain title. No app bar, no elevation.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 22.dp, end = 22.dp, top = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "‹",
                    fontSize = 20.sp,
                    color = InkSecondary,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onNavigateBack)
                        .testTag("import_back_btn")
                        .wrapContentSize(Alignment.Center)
                )
                Text("Import audio or YouTube", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
                com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
            }

            val fileName = state.fileName
            if (fileName == null) {
                // Nothing picked yet: allow picking an audio/video file OR pasting a YouTube link.
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 22.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, LineSoft, RoundedCornerShape(20.dp))
                        .clickable { filePickerLauncher.launch(arrayOf("audio/*", "video/*")) }
                        .testTag("import_picker_card")
                        .padding(horizontal = 18.dp, vertical = 17.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ImportBarGlyph()
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Choose a file", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                            Text(
                                "Audio or video, from Files or any app",
                                fontSize = 12.5.sp,
                                color = InkMuted,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Text("Browse", fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = InkSecondary)
                    }
                }

                // YouTube URL Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 14.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, LineSoft, RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                        .testTag("import_youtube_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("YouTube video link", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                            Text(
                                "Sermons, lectures, motivation & life skills — transcribed into bytes",
                                fontSize = 12.5.sp,
                                color = InkMuted,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Text(
                            text = "Paste",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Accent,
                            modifier = Modifier
                                .clickable {
                                    val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                    val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                    if (clipText.isNotEmpty()) {
                                        youtubeInput = clipText
                                        if (com.craftflowtechnologies.meetingmind.core.youtube.YouTubeUrlParser.isYouTubeUrl(clipText)) {
                                            viewModel.handleYouTubeUrl(clipText)
                                        }
                                    }
                                }
                                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp)
                                .testTag("import_youtube_paste_btn")
                        )
                    }
                    OutlinedTextField(
                        value = youtubeInput,
                        onValueChange = { youtubeInput = it },
                        placeholder = { Text("https://www.youtube.com/watch?v=...", fontSize = 13.sp) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp)
                            .testTag("import_youtube_input")
                    )
                    if (youtubeInput.isNotBlank()) {
                        Button(
                            onClick = { viewModel.handleYouTubeUrl(youtubeInput) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = OnInk),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .testTag("import_youtube_load_btn")
                        ) {
                            Text("Use YouTube link", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            } else {
                // The picked file or YouTube link: glyph, name, facts, Change.
                val isYouTube = state.youtubeUrl != null
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 22.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, LineSoft, RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 17.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        ImportBarGlyph()
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                fileName,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isYouTube) {
                                    "YouTube video · ID ${state.youtubeVideoId.orEmpty()} · Gemini 3.8 Flash"
                                } else {
                                    listOfNotNull(
                                        Formatters.formatDurationSummary(state.durationMs).takeIf { state.durationMs > 0 },
                                        Formatters.formatBytes(state.sizeBytes).takeIf { state.sizeBytes > 0 },
                                        if (state.isVideo) "video" else null
                                    ).joinToString(" · ")
                                },
                                fontSize = 12.5.sp,
                                color = InkMuted,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Text(
                            "Change",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = InkSecondary,
                            modifier = Modifier
                                .clickable {
                                    if (isYouTube) viewModel.clearSelection()
                                    else filePickerLauncher.launch(arrayOf("audio/*", "video/*"))
                                }
                                .testTag("import_change_btn")
                        )
                    }
                }
            }

            if (state.isExtracting) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Accent
                        )
                        val progressText = if (state.extractionProgress > 0f) {
                            "Extracting audio track… ${(state.extractionProgress * 100).toInt()}%"
                        } else {
                            "Extracting audio track…"
                        }
                        Text(
                            text = progressText,
                            fontSize = 13.sp,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Cancel",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = InkSecondary,
                        modifier = Modifier
                            .clickable { viewModel.cancelExtraction() }
                            .padding(start = 12.dp)
                            .testTag("import_cancel_extraction_btn")
                    )
                }
            }

            val error = state.error
            if (error != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 18.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, LineSoft, RoundedCornerShape(20.dp))
                        .padding(horizontal = 18.dp, vertical = 17.dp)
                        .testTag("import_error_card")
                ) {
                    Text(
                        text = "Could not import file",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Ink
                    )
                    Text(
                        text = error,
                        fontSize = 13.sp,
                        color = InkMuted,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
                    )
                    Button(
                        onClick = { filePickerLauncher.launch(arrayOf("audio/*", "video/*")) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = OnInk),
                        modifier = Modifier.testTag("import_choose_another_btn")
                    ) {
                        Text("Choose another file", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (state.fileName != null) {
                val isYouTube = state.youtubeUrl != null
                SectionLabel("What is it")
                // For YouTube links, surface Auto-detect, Sermon, Lecture, Motivation, Life skills;
                // for audio files, preserve the existing 4 chips + More types.
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isYouTube) {
                        ImportTypeChip(
                            label = "Auto-detect",
                            selected = state.recordingType == com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL,
                            onClick = { viewModel.selectRecordingType(com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL) }
                        )
                    }
                    val quickTypes = if (isYouTube) {
                        listOf(
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.SERMON,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.LECTURE,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.MOTIVATION,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.LIFE_SKILLS,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.INTERVIEW
                        )
                    } else {
                        listOf(
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.MEETING,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.INTERVIEW,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.LECTURE,
                            com.craftflowtechnologies.meetingmind.core.model.RecordingType.VOICE_MEMO
                        )
                    }
                    quickTypes.forEach { type ->
                        ImportTypeChip(
                            label = type.displayName,
                            selected = state.recordingType == type,
                            onClick = { viewModel.selectRecordingType(type) }
                        )
                    }
                    val inQuickOrAuto = state.recordingType in quickTypes ||
                        (isYouTube && state.recordingType == com.craftflowtechnologies.meetingmind.core.model.RecordingType.GENERAL)
                    ImportTypeChip(
                        label = if (inQuickOrAuto) "More types" else state.recordingType.displayName,
                        selected = !inQuickOrAuto,
                        onClick = { showAllTypes = !showAllTypes }
                    )
                }

                if (showAllTypes) {
                    Box(modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)) {
                        com.craftflowtechnologies.meetingmind.core.ui.RecordingTypeGrid(
                            selected = state.recordingType,
                            onSelect = {
                                viewModel.selectRecordingType(it)
                                showAllTypes = false
                            }
                        )
                    }
                }

                if (state.recordingType == com.craftflowtechnologies.meetingmind.core.model.RecordingType.CUSTOM) {
                    OutlinedTextField(
                        value = state.customContextText,
                        onValueChange = { viewModel.updateCustomContext(it) },
                        label = { Text("What should MeetingMind focus on?") },
                        placeholder = { Text("e.g. Focus on pricing objections and next steps") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 8.dp)
                            .testTag("import_custom_context_field")
                    )
                }

                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(top = 26.dp)) {
                    ImportValueRow(
                        title = "Speakers expected",
                        subtitle = "Helps split the transcript",
                        value = state.speakerCountPreference?.toString() ?: "Not sure",
                        monospaceValue = state.speakerCountPreference != null,
                        onClick = { showSpeakerPicker = !showSpeakerPicker }
                    )
                    if (showSpeakerPicker) {
                        Box(modifier = Modifier.padding(bottom = 10.dp)) {
                            com.craftflowtechnologies.meetingmind.core.ui.SpeakerCountRow(
                                selected = state.speakerCountPreference,
                                onSelect = {
                                    viewModel.selectSpeakerCount(it)
                                    showSpeakerPicker = false
                                }
                            )
                        }
                    }
                    ImportValueRow(
                        title = "Language",
                        // Said honestly: the app transcribes English today, and the frame's
                        // "detected from the first minute" would be a claim about behaviour that
                        // does not exist.
                        subtitle = "English — the only language the installed models handle",
                        value = "English",
                        onClick = {}
                    )
                }

                val targetPath = state.youtubeUrl ?: state.extractedAudioFile?.absolutePath
                Button(
                    onClick = {
                        val mId = state.meetingId
                        if (mId != null && targetPath != null) {
                            coroutineScope.launch {
                                viewModel.applyRecordingContext()
                                onStartProcessing(mId, targetPath, state.durationMs)
                            }
                        }
                    },
                    enabled = state.meetingId != null && targetPath != null,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink, contentColor = OnInk),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp)
                        .padding(top = 26.dp, bottom = 28.dp)
                        .height(50.dp)
                        .testTag("import_transcribe_btn")
                ) {
                    Text(
                        if (state.youtubeUrl != null) "Extract transcript & bytes" else "Start processing",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.6.sp,
        color = InkMuted,
        modifier = Modifier.padding(horizontal = 22.dp).padding(top = 26.dp)
    )
}

/** The bar-meter glyph #5c uses in place of a file-type icon. */
@Composable
private fun ImportBarGlyph() {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.height(34.dp)
    ) {
        listOf(12, 26, 19, 34, 15, 24).forEach { barHeight ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(barHeight.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(InkFaint)
            )
        }
    }
}

@Composable
private fun ImportTypeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) Ink else SurfaceBase,
        border = if (selected) null else BorderStroke(1.dp, Line),
        modifier = Modifier.testTag("import_type_${label.lowercase().replace(' ', '_')}")
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            color = if (selected) OnInk else InkSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun ImportValueRow(
    title: String,
    subtitle: String,
    value: String,
    onClick: () -> Unit,
    monospaceValue: Boolean = false
) {
    Column {
        HorizontalDivider(color = LineFaint)
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 15.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 14.dp)) {
                Text(title, fontSize = 15.5.sp, color = Ink)
                Text(subtitle, fontSize = 12.5.sp, color = InkMuted, modifier = Modifier.padding(top = 2.dp))
            }
            Text(
                text = value,
                fontSize = 12.5.sp,
                color = Ink,
                fontFamily = if (monospaceValue) FontFamily.Monospace else null
            )
        }
    }
}
