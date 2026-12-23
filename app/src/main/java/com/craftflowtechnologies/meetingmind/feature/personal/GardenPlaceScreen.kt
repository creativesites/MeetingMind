package com.craftflowtechnologies.meetingmind.feature.personal

import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.billing.PaywallFeature
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPageHeader
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenTheme
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace
import com.craftflowtechnologies.meetingmind.core.applock.AuthPrompt
import com.craftflowtechnologies.meetingmind.core.applock.AuthResult
import com.craftflowtechnologies.meetingmind.core.applock.BiometricPromptAuthenticator
import com.craftflowtechnologies.meetingmind.core.personal.PersonalRepository
import com.craftflowtechnologies.meetingmind.core.personal.PersonalSanctuaryLock
import kotlinx.coroutines.launch
import java.util.Calendar
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.personal.IdeaStage
import com.craftflowtechnologies.meetingmind.core.personal.JournalMoodVibe
import com.craftflowtechnologies.meetingmind.core.personal.LifeChapter
import com.craftflowtechnologies.meetingmind.core.personal.PersonalNoteMeta
import com.craftflowtechnologies.meetingmind.core.ui.mm.EmptyState
import com.craftflowtechnologies.meetingmind.core.ui.mm.InsetPanel
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.feature.work.noteTimeLabel
import com.craftflowtechnologies.meetingmind.feature.work.previewOf
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * One Personal capability on its own garden page. Each page keeps the Sanctuary's logic and data (the
 * same view model and repository); the look is the garden's, through [GardenTheme]. The places are
 * listed in [GardenPlace]; there is no tab strip. The sanctuary lock and screenshot shield apply to
 * every page.
 */
@Composable
fun GardenPlaceScreen(
    place: GardenPlace,
    viewModel: SanctuaryViewModel,
    onRecordJournal: () -> Unit,
    onRecordIdea: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenPlace: (GardenPlace) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onOpenPaywall: (PaywallTrigger, PaywallFeature?) -> Unit
) {
    // The Living journal and Keepsakes show journal pages: behind the journal lock.
    if (place == GardenPlace.JOURNAL || place == GardenPlace.KEEPSAKES) {
        if (com.craftflowtechnologies.meetingmind.feature.personal.journal.journalItemLocked(place, { "JOURNAL" }, onBack)) return
    }
    GardenTheme {
        GardenPlaceContent(
            place = place,
            viewModel = viewModel,
            onRecordJournal = onRecordJournal,
            onRecordIdea = onRecordIdea,
            onOpenNote = onOpenNote,
            onOpenYouTube = onOpenYouTube,
            onOpenPlace = onOpenPlace,
            onBack = onBack,
            onHome = onHome,
            autopilotUnlocked = AutopilotWorkspace.isUnlocked(LocalContext.current),
            onOpenPaywall = onOpenPaywall
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GardenPlaceContent(
    place: GardenPlace,
    viewModel: SanctuaryViewModel,
    onRecordJournal: () -> Unit,
    onRecordIdea: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenYouTube: () -> Unit,
    onOpenPlace: (GardenPlace) -> Unit,
    onBack: () -> Unit,
    onHome: () -> Unit,
    autopilotUnlocked: Boolean,
    onOpenPaywall: (PaywallTrigger, PaywallFeature?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val hostActivity = remember(context) { context.findFragmentActivity() }
    val biometricAuth = remember(hostActivity) { hostActivity?.let { BiometricPromptAuthenticator(it) } }

    LaunchedEffect(place) { viewModel.selectTab(place.tab ?: PersonalTab.JOURNAL) }
    LifecycleResumeEffect(Unit) {
        viewModel.refreshTodayIfNeeded()
        onPauseOrDispose {}
    }

    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val journalMode by viewModel.journalViewMode.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val sessionUnlocked by PersonalSanctuaryLock.sessionUnlocked.collectAsStateWithLifecycle()

    var lockEnabled by remember { mutableStateOf(PersonalSanctuaryLock.isLockEnabled(context)) }
    var recentsShieldEnabled by remember { mutableStateOf(PersonalSanctuaryLock.isRecentsShieldEnabled(context)) }
    var lockError by remember { mutableStateOf<String?>(null) }

    // Apply FLAG_SECURE while Personal Sanctuary is visible and Recents Shield is enabled.
    DisposableEffect(hostActivity, recentsShieldEnabled) {
        val window = hostActivity?.window
        if (window != null && recentsShieldEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
        onDispose {
            if (window != null && recentsShieldEnabled) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var showIntentionDialog by remember { mutableStateOf(false) }
    var showQuickWriteSheet by remember { mutableStateOf(false) }
    var showSparkDialog by remember { mutableStateOf(false) }
    var showCapsuleDialog by remember { mutableStateOf(false) }
    var showLifeChapterDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var chapterDetailTarget by remember { mutableStateOf<LifeChapter?>(null) }
    var showLettingGoSheet by remember { mutableStateOf(false) }
    var memoryCeremonyTarget by remember { mutableStateOf<Note?>(null) }

    val obsidianFolderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = uri.lastPathSegment?.substringAfterLast(':')?.ifBlank { "Obsidian Vault" } ?: "Obsidian Vault"
            viewModel.pinObsidianFolder(uri.toString(), label)
        }
    }

    val dayOneJsonPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!raw.isNullOrBlank()) {
                viewModel.importDayOneJson(raw)
            } else {
                viewModel.showInfoBanner("Couldn't read that file. Pick an uncompressed Day One JSON export.")
            }
        }
    }

    fun triggerBiometricUnlock() {
        val auth = biometricAuth
        if (auth == null) {
            PersonalSanctuaryLock.markUnlocked()
            return
        }
        scope.launch {
            lockError = null
            when (val res = auth.authenticate(AuthPrompt("Unlock Personal Sanctuary", "Confirm it's you to view private journals & capsules"))) {
                AuthResult.Success -> PersonalSanctuaryLock.markUnlocked()
                AuthResult.Cancelled -> Unit
                is AuthResult.Unavailable -> {
                    // If the device has no screen lock enrolled, don't trap the user out.
                    PersonalSanctuaryLock.markUnlocked()
                    lockError = "No screen lock enrolled on this device."
                }
                is AuthResult.LockedOut -> lockError = "Too many attempts — try again in a moment."
                is AuthResult.Error -> lockError = res.message.ifBlank { "Authentication failed." }
            }
        }
    }

    val c = MM.colors

    if (lockEnabled && !sessionUnlocked) {
        SanctuaryLockGate(
            onUnlockClick = { triggerBiometricUnlock() },
            onGoToday = onHome,
            errorMessage = lockError
        )
        return
    }

    val lastSyncLabel = remember(ui.lastObsidianSyncMs) {
        if (ui.lastObsidianSyncMs > 0L) {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(ui.lastObsidianSyncMs))
        } else null
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MM.colors.background)
                .statusBarsPadding()
                .testTag("garden_place_${place.name.lowercase()}")
        ) {
            GardenPageHeader(
                title = place.title,
                onBack = onBack,
                modifier = Modifier.padding(top = MM.space.xs),
                actions = {
                    TextAction(stringResource(R.string.personal_action_today), onClick = onHome)
                    AppMenuButton(focus = NotebookSpace.PERSONAL)
                }
            )

                banner?.let { msg ->
                    Box(Modifier.padding(horizontal = MM.space.l, vertical = MM.space.xs)) {
                        StatusLine(StatusKind.Info, msg, actionLabel = stringResource(R.string.personal_action_dismiss), onAction = viewModel::dismissBanner)
                    }
                }

                when (place) {
                    GardenPlace.JOURNAL -> LivingJournalTabContent(
                        ui = ui,
                        onTapIntention = { showIntentionDialog = true },
                        viewMode = journalMode,
                        onSelectViewMode = viewModel::selectJournalViewMode,
                        onRecordJournal = onRecordJournal,
                        onQuickWrite = { showQuickWriteSheet = true },
                        onOpenLettingGo = { showLettingGoSheet = true },
                        onOpenNote = onOpenNote,
                        autopilot = {
                            PersonalAutopilotCard(
                                autopilotUnlocked = autopilotUnlocked,
                                isAutopilotRunning = ui.isAutopilotRunning,
                                onRunPersonalAutopilot = { recipe ->
                                    viewModel.runPersonalAutopilot(recipe) { noteId -> onOpenNote(noteId) }
                                },
                                onOpenPaywall = onOpenPaywall
                            )
                        }
                    )
                    GardenPlace.SEED_JAR -> IdeaStudioTabContent(
                        ui = ui,
                        onRecordIdea = onRecordIdea,
                        onQuickSpark = { showSparkDialog = true },
                        onAdvanceStage = viewModel::advanceIdeaStage,
                        onGraduateToChapter = viewModel::graduateIdeaToChapter,
                        onConnectCollision = viewModel::connectCollidedIdeas,
                        onDismissCollision = viewModel::dismissIdeaCollision,
                        onOpenNote = onOpenNote,
                        onOpenYouTube = onOpenYouTube
                    )
                    GardenPlace.KEEPSAKES -> MemoryVaultTabContent(
                        ui = ui,
                        onSealCapsule = { showCapsuleDialog = true },
                        onTapLockedCapsule = { msg -> viewModel.showInfoBanner(msg) },
                        onOpenUnlockedCapsule = { memoryCeremonyTarget = it },
                        onOpenNote = onOpenNote,
                        onCreateLifeChapter = { showLifeChapterDialog = true },
                        onOpenLifeChapter = { chapterDetailTarget = it },
                        onAddInnerCirclePerson = { showAddPersonDialog = true },
                        onAddPersonalTask = viewModel::addPersonalTask,
                        onTogglePersonalTask = viewModel::togglePersonalTask
                    )
                    GardenPlace.PRIVACY -> PrivacySyncPage(
                        lockEnabled = lockEnabled,
                        recentsShieldEnabled = recentsShieldEnabled,
                        obsidianVaultLabel = ui.obsidianVaultLabel,
                        lastSyncLabel = lastSyncLabel,
                        onToggleLock = { enabled ->
                            lockEnabled = enabled
                            PersonalSanctuaryLock.setLockEnabled(context, enabled)
                            if (enabled) PersonalSanctuaryLock.markUnlocked()
                        },
                        onToggleRecentsShield = { enabled ->
                            recentsShieldEnabled = enabled
                            PersonalSanctuaryLock.setRecentsShieldEnabled(context, enabled)
                        },
                        onLockNow = { PersonalSanctuaryLock.lockNow() },
                        onPickObsidianFolder = { obsidianFolderPicker.launch(null) },
                        onSyncObsidianNow = { viewModel.syncObsidianVault() },
                        onImportDayOneJson = { dayOneJsonPicker.launch(arrayOf("application/json", "text/plain", "*/*")) }
                    )
                }
            }

    }

    // ---- Dialogs & Sheets ----

    if (showIntentionDialog) {
        SingleInputDialog(
            title = "Today's Intention",
            subtitle = "One calm anchor stitched onto Today's Journal page.",
            initialValue = ui.dailyPlan.intentionText,
            placeholder = "Move unhurriedly and protect one deep focus block…",
            confirmLabel = "Save intention",
            onDismiss = { showIntentionDialog = false },
            onConfirm = { text ->
                showIntentionDialog = false
                viewModel.setTodayIntention(text)
            }
        )
    }

    if (showQuickWriteSheet) {
        QuickJournalSheet(
            onDismiss = { showQuickWriteSheet = false },
            onSave = { heading, text ->
                showQuickWriteSheet = false
                viewModel.saveQuickJournalEntry(heading, text)
            }
        )
    }

    if (showSparkDialog) {
        TitleBodyDialog(
            title = "Capture a Spark",
            titlePlaceholder = "Short idea title",
            bodyPlaceholder = "What's the core thought or experiment?",
            confirmLabel = "Save spark",
            onDismiss = { showSparkDialog = false },
            onConfirm = { title, body ->
                showSparkDialog = false
                viewModel.captureQuickSpark(title, body)
            }
        )
    }

    if (showCapsuleDialog) {
        SealCapsuleDialog(
            onDismiss = { showCapsuleDialog = false },
            onRecordVoice = {
                showCapsuleDialog = false
                onRecordJournal()
            },
            onSeal = { title, body, days, label ->
                showCapsuleDialog = false
                viewModel.sealTimeCapsule(title, body, days, label)
            }
        )
    }

    chapterDetailTarget?.let { chapter ->
        LifeChapterDetailSheet(
            chapter = chapter,
            notesFlow = viewModel.observeNotesInChapter(chapter.id),
            candidateNotes = ui.journalNotes + ui.ideaNotes,
            onOpenNote = { nId ->
                chapterDetailTarget = null
                onOpenNote(nId)
            },
            onAssignNote = { nId, chId, chTitle ->
                viewModel.assignNoteToChapter(nId, chId, chTitle)
            },
            onArchiveChapter = {
                chapterDetailTarget = null
                viewModel.archiveLifeChapter(chapter.id, chapter.title)
            },
            onDismiss = { chapterDetailTarget = null }
        )
    }

    if (showLifeChapterDialog) {
        TitleBodyDialog(
            title = "Start a Life Chapter",
            titlePlaceholder = "Chapter title (e.g. Moving to Cape Town)",
            bodyPlaceholder = "What makes this season meaningful right now?",
            confirmLabel = "Create Chapter",
            onDismiss = { showLifeChapterDialog = false },
            onConfirm = { title, subtitle ->
                showLifeChapterDialog = false
                viewModel.createLifeChapter(title, subtitle)
            }
        )
    }

    if (showLettingGoSheet) {
        LettingGoSheet(onDismiss = { showLettingGoSheet = false })
    }

    if (showAddPersonDialog) {
        AddInnerCirclePersonDialog(
            onDismiss = { showAddPersonDialog = false },
            onAdd = { name, relationship, notes ->
                showAddPersonDialog = false
                viewModel.addInnerCirclePerson(name, relationship, notes)
            }
        )
    }

    memoryCeremonyTarget?.let { mem ->
        MemoryUnsealCeremonySheet(
            memoryNote = mem,
            onDismiss = { memoryCeremonyTarget = null },
            onOpenOriginal = {
                memoryCeremonyTarget = null
                onOpenNote(mem.id)
            },
            onReplyToPastSelf = { replyText ->
                memoryCeremonyTarget = null
                viewModel.replyToPastMemory(mem.id, replyText, onCreated = onOpenNote)
            }
        )
    }

}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

// ====================================================================== TAB 1: SANCTUARY (PERSONAL TODAY)

// ====================================================================== TAB 2: LIVING JOURNAL

@Composable
private fun LivingJournalTabContent(
    ui: SanctuaryUiState,
    onTapIntention: () -> Unit,
    viewMode: JournalViewMode,
    onSelectViewMode: (JournalViewMode) -> Unit,
    onRecordJournal: () -> Unit,
    onQuickWrite: () -> Unit,
    onOpenLettingGo: () -> Unit,
    onOpenNote: (String) -> Unit,
    autopilot: @Composable () -> Unit = {}
) {
    val c = MM.colors
    val now = System.currentTimeMillis()
    val monthFormat = remember { SimpleDateFormat("MMMM yyyy", Locale.getDefault()) }
    var searchQuery by remember { mutableStateOf("") }
    var moodFilter by remember { mutableStateOf<JournalMoodVibe?>(null) }
    var selectedVolumeMonth by remember { mutableStateOf<String?>(null) }
    var selectedCalendarDay by remember { mutableStateOf<Long?>(null) }
    val initCal = remember { Calendar.getInstance() }
    var calYear by remember { mutableStateOf(initCal.get(Calendar.YEAR)) }
    var calMonth by remember { mutableStateOf(initCal.get(Calendar.MONTH)) }

    val filteredJournals = remember(ui.journalNotes, searchQuery, moodFilter) {
        val q = searchQuery.trim().lowercase()
        ui.journalNotes.filter { note ->
            val matchesMood = moodFilter == null ||
                JournalMoodVibe.fromNameOrNull(note.metadata[PersonalNoteMeta.MOOD_VIBE]) == moodFilter
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.plainText.lowercase().contains(q)
            matchesMood && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("personal_journal_tab"),
        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        item(key = "journal_autopilot") { autopilot() }

        item(key = "journal_intention") {
            val intention = ui.dailyPlan.intentionText
            MMCard(onClick = onTapIntention) {
                Text("TODAY'S INTENTION", style = MM.type.overline, color = c.inkMuted)
                Spacer(Modifier.height(MM.space.xs))
                Text(
                    intention.ifBlank { "Set one calm intention for today" },
                    style = if (intention.isBlank()) MM.type.secondary else MM.type.bodyStrong,
                    color = if (intention.isBlank()) c.inkSecondary else c.ink
                )
            }
        }

        // View Switcher + Search + Mood Filter + Quick Actions
        item(key = "journal_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    JournalViewMode.entries.forEach { mode ->
                        FilterChip(
                            selected = viewMode == mode,
                            onClick = { onSelectViewMode(mode) },
                            label = { Text(mode.label, style = MM.type.caption) }
                        )
                    }
                }
                if (ui.journalNotes.isNotEmpty()) {
                    InsetPanel {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Search, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(MM.space.s))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                textStyle = MM.type.body.copy(color = c.ink),
                                cursorBrush = SolidColor(c.accent),
                                singleLine = true,
                                modifier = Modifier.weight(1f).testTag("journal_search_input"),
                                decorationBox = { inner ->
                                    Box {
                                        if (searchQuery.isEmpty()) {
                                            Text(stringResource(R.string.personal_journal_search_placeholder), style = MM.type.body, color = c.inkMuted)
                                        }
                                        inner()
                                    }
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                TextAction("Clear", onClick = { searchQuery = "" })
                            }
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        item(key = "mood_all") {
                            FilterChip(
                                selected = moodFilter == null,
                                onClick = { moodFilter = null },
                                label = { Text("All", style = MM.type.caption) }
                            )
                        }
                        items(JournalMoodVibe.entries, key = { it.name }) { vibe ->
                            FilterChip(
                                selected = moodFilter == vibe,
                                onClick = { moodFilter = if (moodFilter == vibe) null else vibe },
                                label = { Text(vibe.label, style = MM.type.caption) }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    PrimaryButton(
                        text = "Voice Entry",
                        onClick = onRecordJournal,
                        leadingIcon = Icons.Rounded.Mic,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Add to Today",
                        onClick = onQuickWrite,
                        leadingIcon = Icons.Rounded.EditNote,
                        modifier = Modifier.weight(1f)
                    )
                }
                TextAction("Vent & Release (let a heavy thought go)", onClick = onOpenLettingGo)
            }
        }

        if (ui.journalNotes.isEmpty()) {
            item(key = "journal_empty") {
                EmptyState(
                    title = stringResource(R.string.personal_journal_empty_title),
                    body = stringResource(R.string.personal_journal_empty_body)
                )
            }
        } else {
            when (viewMode) {
                JournalViewMode.VOLUMES -> {
                    val grouped = filteredJournals.groupBy { monthFormat.format(Date(it.eventDate ?: it.createdAt)) }
                    item(key = "volumes_shelf") {
                        SectionHeader(
                            title = "3D Bound Volumes",
                            count = grouped.size,
                            actionLabel = if (selectedVolumeMonth != null) "Show all" else null,
                            onAction = if (selectedVolumeMonth != null) { { selectedVolumeMonth = null } } else null
                        )
                        Spacer(Modifier.height(MM.space.s))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.m)) {
                            items(grouped.entries.toList(), key = { it.key }) { (month, notes) ->
                                val isSelected = selectedVolumeMonth == month
                                JournalVolume3DCard(
                                    title = month,
                                    subtitle = "${notes.size} ${if (notes.size == 1) "page" else "pages"} kept",
                                    entryCount = notes.size,
                                    accent = if (isSelected) c.accent else c.speaker3,
                                    onClick = {
                                        selectedVolumeMonth = if (isSelected) null else month
                                    }
                                )
                            }
                        }
                    }
                    val visible = if (selectedVolumeMonth != null) {
                        grouped[selectedVolumeMonth].orEmpty()
                    } else filteredJournals
                    items(visible, key = { "vol_note_${it.id}" }) { note ->
                        JournalEntryCard(note = note, now = now, onClick = { onOpenNote(note.id) })
                    }
                }
                JournalViewMode.MOSAIC -> {
                    val byEpochDay = filteredJournals.groupBy { note ->
                        note.metadata[PersonalNoteMeta.DAY_PAGE_EPOCH_DAY]?.toLongOrNull()
                            ?: PersonalRepository.epochDayOf(note.eventDate ?: note.createdAt)
                    }
                    item(key = "calendar_grid") {
                        JournalCalendarGridCard(
                            year = calYear,
                            monthZeroBased = calMonth,
                            todayEpochDay = ui.todayEpochDay,
                            selectedEpochDay = selectedCalendarDay,
                            notesByEpochDay = byEpochDay,
                            onPrevMonth = {
                                if (calMonth == 0) { calMonth = 11; calYear -= 1 } else { calMonth -= 1 }
                            },
                            onNextMonth = {
                                if (calMonth == 11) { calMonth = 0; calYear += 1 } else { calMonth += 1 }
                            },
                            onSelectDay = { selectedCalendarDay = it }
                        )
                    }
                    val visible = if (selectedCalendarDay != null) {
                        byEpochDay[selectedCalendarDay].orEmpty()
                    } else filteredJournals
                    if (selectedCalendarDay != null && visible.isEmpty()) {
                        item(key = "calendar_day_empty") {
                            EmptyState(
                                title = "No entries on that day",
                                body = "Tap another highlighted day or tap the selected day again to see all entries."
                            )
                        }
                    } else {
                        items(visible, key = { "mos_note_${it.id}" }) { note ->
                            JournalEntryCard(note = note, now = now, onClick = { onOpenNote(note.id) })
                        }
                    }
                }
                JournalViewMode.STREAM -> {
                    if (filteredJournals.isEmpty()) {
                        item(key = "stream_no_match") {
                            EmptyState(
                                title = "No matching entries",
                                body = "Try clearing your search or mood filter."
                            )
                        }
                    } else {
                        items(filteredJournals, key = { "stream_${it.id}" }) { note ->
                            JournalEntryCard(note = note, now = now, onClick = { onOpenNote(note.id) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JournalEntryCard(note: Note, now: Long, onClick: () -> Unit) {
    val c = MM.colors
    val mood = JournalMoodVibe.fromNameOrNull(note.metadata[PersonalNoteMeta.MOOD_VIBE])
    val sourceRef = note.metadata[PersonalNoteMeta.SOURCE_NOTE_TITLE]
    MMCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(noteTimeLabel(note.updatedAt, now).uppercase(), style = MM.type.caption, color = c.inkMuted)
            if (mood != null) {
                Spacer(Modifier.width(MM.space.s))
                Text("· ${mood.label}", style = MM.type.caption, color = c.speaker3)
            }
        }
        Spacer(Modifier.height(MM.space.xs))
        Text(note.title.ifBlank { "Journal entry" }, style = MM.type.heading, color = c.ink)
        if (!sourceRef.isNullOrBlank()) {
            Text("Linked to: $sourceRef", style = MM.type.caption, color = c.accent)
        }
        if (note.plainText.isNotBlank()) {
            Spacer(Modifier.height(MM.space.xs))
            Text(
                previewOf(note.plainText),
                style = MM.type.secondary,
                color = c.inkSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// ====================================================================== TAB 3: IDEA STUDIO

@Composable
private fun IdeaStudioTabContent(
    ui: SanctuaryUiState,
    onRecordIdea: () -> Unit,
    onQuickSpark: () -> Unit,
    onAdvanceStage: (String, IdeaStage) -> Unit,
    onGraduateToChapter: (String) -> Unit,
    onConnectCollision: (String, String) -> Unit,
    onDismissCollision: (String, String) -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenYouTube: () -> Unit
) {
    val c = MM.colors
    var stageFilter by remember { mutableStateOf<IdeaStage?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("personal_ideas_tab"),
        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        item(key = "idea_actions") {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    PrimaryButton(
                        text = "Voice Spark",
                        onClick = onRecordIdea,
                        leadingIcon = Icons.Rounded.Mic,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "Quick Note",
                        onClick = onQuickSpark,
                        leadingIcon = Icons.Rounded.Add,
                        modifier = Modifier.weight(1f)
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    item {
                        FilterChip(
                            selected = stageFilter == null,
                            onClick = { stageFilter = null },
                            label = { Text("All (${ui.ideaNotes.size})", style = MM.type.caption) }
                        )
                    }
                    items(IdeaStage.entries, key = { it.name }) { stage ->
                        FilterChip(
                            selected = stageFilter == stage,
                            onClick = { stageFilter = stage },
                            label = { Text(stage.label, style = MM.type.caption) }
                        )
                    }
                }
            }
        }

        // Offline Idea Collision Card
        ui.ideaCollision?.let { col ->
            item(key = "idea_collision") {
                MMCard {
                    Text("IDEA COLLISION · ${col.sharedThemes.joinToString(" · ").uppercase()}", style = MM.type.overline, color = c.gold)
                    Spacer(Modifier.height(MM.space.xs))
                    Text("Two sparks might belong together", style = MM.type.heading, color = c.ink)
                    Text(
                        "\"${col.first.title.ifBlank { "Earlier spark" }}\" + \"${col.second.title.ifBlank { "Recent spark" }}\"",
                        style = MM.type.secondary,
                        color = c.inkSecondary
                    )
                    Spacer(Modifier.height(MM.space.s))
                    Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalAlignment = Alignment.CenterVertically) {
                        SecondaryButton(
                            text = "Link into Story Thread",
                            onClick = { onConnectCollision(col.first.id, col.second.id) }
                        )
                        TextAction(
                            text = "Not related",
                            onClick = { onDismissCollision(col.first.id, col.second.id) }
                        )
                    }
                }
            }
        }

        val filtered = ui.ideaNotes.filter { note ->
            stageFilter == null || IdeaStage.fromNameOrDefault(note.metadata[PersonalNoteMeta.IDEA_STAGE]) == stageFilter
        }
        if (filtered.isEmpty()) {
            item(key = "ideas_empty") {
                EmptyState(
                    title = stringResource(R.string.personal_ideas_empty_title),
                    body = stringResource(R.string.personal_ideas_empty_body)
                )
            }
        } else {
            items(filtered, key = { "idea_${it.id}" }) { note ->
                val stage = IdeaStage.fromNameOrDefault(note.metadata[PersonalNoteMeta.IDEA_STAGE])
                MMCard(onClick = { onOpenNote(note.id) }) {
                    Text(note.title.ifBlank { "Untitled spark" }, style = MM.type.heading, color = c.ink)
                    if (note.plainText.isNotBlank()) {
                        Spacer(Modifier.height(MM.space.xs))
                        Text(previewOf(note.plainText), style = MM.type.secondary, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(MM.space.s))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        items(IdeaStage.entries, key = { "${note.id}_${it.name}" }) { st ->
                            FilterChip(
                                selected = stage == st,
                                onClick = { if (stage != st) onAdvanceStage(note.id, st) },
                                label = { Text(st.label, style = MM.type.caption) }
                            )
                        }
                    }
                    if (stage != IdeaStage.SHIPPED) {
                        Spacer(Modifier.height(MM.space.xs))
                        TextAction("Turn into a Life Chapter", onClick = { onGraduateToChapter(note.id) })
                    }
                }
            }
        }

        item(key = "g_playbooks_title") { SectionHeader(title = "Playbooks", count = ui.growthPlaybooks.size) }
        item(key = "g_playbooks_hdr") {
            MMCard(onClick = onOpenYouTube) {
                Text("MOTIVATION & LIFE SKILLS", style = MM.type.overline, color = c.gold)
                Spacer(Modifier.height(MM.space.xs))
                Text("Turn a YouTube talk into a personal playbook", style = MM.type.heading, color = c.ink)
                Text(
                    "Paste any public YouTube video link to extract retention bytes, quotes, and an actionable checklist.",
                    style = MM.type.secondary,
                    color = c.inkSecondary
                )
            }
        }
        if (ui.growthPlaybooks.isEmpty()) {
            item(key = "pb_empty") {
                EmptyState(
                    title = "No playbooks yet",
                    body = "Import a Motivation or Life Skills talk from YouTube or audio to build your personal playbook shelf."
                )
            }
        } else {
            items(ui.growthPlaybooks, key = { "pb_${it.id}" }) { pb ->
                MMCard(onClick = { onOpenNote(pb.id) }) {
                    Text(pb.workflow.displayName.uppercase(), style = MM.type.overline, color = c.gold)
                    Spacer(Modifier.height(MM.space.xs))
                    Text(pb.title.ifBlank { "Personal playbook" }, style = MM.type.heading, color = c.ink)
                    Text(previewOf(pb.plainText), style = MM.type.secondary, color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ====================================================================== TAB 5: MEMORY VAULT & TIME CAPSULES

@Composable
private fun MemoryVaultTabContent(
    ui: SanctuaryUiState,
    onSealCapsule: () -> Unit,
    onTapLockedCapsule: (String) -> Unit,
    onOpenUnlockedCapsule: (Note) -> Unit,
    onOpenNote: (String) -> Unit,
    onCreateLifeChapter: () -> Unit,
    onOpenLifeChapter: (LifeChapter) -> Unit,
    onAddInnerCirclePerson: () -> Unit,
    onAddPersonalTask: (String) -> Unit,
    onTogglePersonalTask: (String) -> Unit
) {
    val c = MM.colors
    val now = System.currentTimeMillis()
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("personal_vault_tab"),
        contentPadding = PaddingValues(horizontal = MM.space.l, vertical = MM.space.m),
        verticalArrangement = Arrangement.spacedBy(MM.space.m)
    ) {
        item(key = "vault_header_card") {
            MMCard {
                Text("3D TIME CAPSULES", style = MM.type.overline, color = c.gold)
                Spacer(Modifier.height(MM.space.xs))
                Text("Letters to your future self", style = MM.type.heading, color = c.ink)
                Text(
                    "Seal a voice or written reflection until a future date. It stays locked privately on your phone until the day arrives.",
                    style = MM.type.secondary,
                    color = c.inkSecondary
                )
                Spacer(Modifier.height(MM.space.m))
                PrimaryButton(
                    text = "Seal a Time Capsule",
                    onClick = onSealCapsule,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (ui.timeCapsules.isNotEmpty()) {
            item(key = "capsules_hdr") { SectionHeader(title = "Your Capsules", count = ui.timeCapsules.size) }
            items(ui.timeCapsules, key = { "cap_${it.id}" }) { cap ->
                val unlockAt = cap.metadata[PersonalNoteMeta.CAPSULE_UNLOCK_AT_MS]?.toLongOrNull() ?: 0L
                val unlocked = now >= unlockAt
                val label = cap.metadata[PersonalNoteMeta.CAPSULE_LABEL].orEmpty().ifBlank { "Future date" }
                TimeCapsule3DCard(
                    title = cap.title.ifBlank { "Time Capsule" },
                    sealLabel = label,
                    isUnlocked = unlocked,
                    preview = previewOf(cap.plainText),
                    onClick = {
                        if (unlocked) {
                            onOpenUnlockedCapsule(cap)
                        } else {
                            val daysLeft = ((unlockAt - now + 86_399_999L) / 86_400_000L).coerceAtLeast(1L)
                            val dateStr = dateFmt.format(Date(unlockAt))
                            onTapLockedCapsule("Sealed until $dateStr — $daysLeft ${if (daysLeft == 1L) "day" else "days"} to go.")
                        }
                    }
                )
            }
        }

        item(key = "g_chapters_hdr") {
            SectionHeader(
                title = "Life Chapters",
                count = ui.lifeChapters.size,
                actionLabel = "New chapter",
                onAction = onCreateLifeChapter
            )
        }
        if (ui.lifeChapters.isEmpty()) {
            item(key = "ch_empty") {
                EmptyState(
                    title = "Name your current season",
                    body = "Group journals, sparks, and milestones around a real chapter of your life—like a move, a goal, or a fresh season."
                )
            }
        } else {
            items(ui.lifeChapters, key = { "lch_${it.id}" }) { ch ->
                MMCard(onClick = { onOpenLifeChapter(ch) }) {
                    Text(
                        "${ch.noteCount} ${if (ch.noteCount == 1) "NOTE" else "NOTES"} · LIFE CHAPTER",
                        style = MM.type.overline,
                        color = c.speaker3
                    )
                    Spacer(Modifier.height(MM.space.xs))
                    Text(ch.title, style = MM.type.heading, color = c.ink)
                    if (ch.subtitle.isNotBlank()) {
                        Text(ch.subtitle, style = MM.type.secondary, color = c.inkSecondary)
                    }
                }
            }
        }
        item(key = "inner_circle_section") {
            InnerCircleSectionCard(
                people = ui.innerCirclePeople,
                mentionsByPersonId = ui.mentionsByPersonId,
                onAddPerson = onAddInnerCirclePerson,
                onOpenNote = onOpenNote
            )
        }
        item(key = "personal_life_lists") {
            PersonalLifeListsCard(
                tasks = ui.personalTasks,
                onAddTask = onAddPersonalTask,
                onToggleTask = onTogglePersonalTask
            )
        }
    }
}

// ====================================================================== DIALOGS & SHEETS

@Composable
private fun SingleInputDialog(
    title: String,
    subtitle: String,
    initialValue: String,
    placeholder: String,
    confirmLabel: String,
    allowBlank: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val c = MM.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        title = { Text(title, style = MM.type.heading, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Text(subtitle, style = MM.type.secondary, color = c.inkSecondary)
                InsetPanel {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = MM.type.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch * 2),
                        decorationBox = { inner ->
                            Box { if (text.isEmpty()) Text(placeholder, style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = allowBlank || text.isNotBlank()) {
                Text(confirmLabel, style = MM.type.bodyStrong, color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = MM.type.body, color = c.inkSecondary) }
        }
    )
}

@Composable
private fun TitleBodyDialog(
    title: String,
    titlePlaceholder: String,
    bodyPlaceholder: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var head by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val c = MM.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        title = { Text(title, style = MM.type.heading, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                InsetPanel {
                    BasicTextField(
                        value = head,
                        onValueChange = { head = it },
                        textStyle = MM.type.bodyStrong.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box { if (head.isEmpty()) Text(titlePlaceholder, style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
                InsetPanel {
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = MM.type.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch * 2),
                        decorationBox = { inner ->
                            Box { if (body.isEmpty()) Text(bodyPlaceholder, style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(head, body) }, enabled = head.isNotBlank() || body.isNotBlank()) {
                Text(confirmLabel, style = MM.type.bodyStrong, color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = MM.type.body, color = c.inkSecondary) }
        }
    )
}

@Composable
private fun SealCapsuleDialog(
    onDismiss: () -> Unit,
    onRecordVoice: () -> Unit,
    onSeal: (title: String, body: String, daysAhead: Int, label: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val options = listOf(30 to "1 Month", 90 to "3 Months", 180 to "6 Months", 365 to "1 Year")
    var selected by remember { mutableStateOf(options[2]) }
    val c = MM.colors

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceRaised,
        title = { Text("Seal a Time Capsule", style = MM.type.heading, color = c.ink) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                InsetPanel {
                    BasicTextField(
                        value = title,
                        onValueChange = { title = it },
                        textStyle = MM.type.bodyStrong.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            Box { if (title.isEmpty()) Text("Title (e.g. To my future self)", style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
                InsetPanel {
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = MM.type.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch * 2),
                        decorationBox = { inner ->
                            Box { if (body.isEmpty()) Text("Write what you want your future self to hear…", style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
                Text("UNLOCK IN", style = MM.type.overline, color = c.inkMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                    items(options, key = { it.first }) { opt ->
                        FilterChip(
                            selected = selected == opt,
                            onClick = { selected = opt },
                            label = { Text(opt.second, style = MM.type.caption) }
                        )
                    }
                }
                TextAction("Or record a voice reflection instead", onClick = onRecordVoice)
            }
        },
        confirmButton = {
            TextButton(onClick = { onSeal(title, body, selected.first, selected.second) }, enabled = body.isNotBlank()) {
                Text("Seal Capsule", style = MM.type.bodyStrong, color = c.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", style = MM.type.body, color = c.inkSecondary) }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickJournalSheet(
    onDismiss: () -> Unit,
    onSave: (heading: String, text: String) -> Unit
) {
    val prompts = listOf("Check-in", "Gratitude", "What stood out", "Evening reflection")
    var selectedHeading by remember { mutableStateOf(prompts.first()) }
    var body by remember { mutableStateOf("") }
    val c = MM.colors

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = MM.space.l)
                .padding(bottom = MM.space.xl),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            Text("Add to Today's Journal", style = MM.type.title, color = c.ink)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                items(prompts, key = { it }) { p ->
                    FilterChip(
                        selected = selectedHeading == p,
                        onClick = { selectedHeading = p },
                        label = { Text(p, style = MM.type.caption) }
                    )
                }
            }
            InsetPanel {
                BasicTextField(
                    value = body,
                    onValueChange = { body = it },
                    textStyle = MM.type.body.copy(color = c.ink),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch * 3),
                    decorationBox = { inner ->
                        Box {
                            if (body.isEmpty()) Text("Write freely—it stitches straight into Today's Day Page…", style = MM.type.body, color = c.inkMuted)
                            inner()
                        }
                    }
                )
            }
            PrimaryButton(
                text = "Keep in Today's Journal",
                onClick = { onSave(selectedHeading, body) },
                enabled = body.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LettingGoSheet(onDismiss: () -> Unit) {
    var thought by remember { mutableStateOf("") }
    var released by remember { mutableStateOf(false) }
    val c = MM.colors

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised) {
        Column(
            Modifier
                .navigationBarsPadding()
                .padding(horizontal = MM.space.l)
                .padding(bottom = MM.space.xl),
            verticalArrangement = Arrangement.spacedBy(MM.space.m)
        ) {
            Text(
                if (released) "Released." else "Vent & Release",
                style = MM.type.title,
                color = c.ink
            )
            Text(
                if (released) "Nothing here was saved. Tilt your phone gently as the embers drift away."
                else "Write down a worry or frustration you don't want to keep. Releasing it lets it dissolve without saving.",
                style = MM.type.secondary,
                color = c.inkSecondary
            )
            LettingGoEmbersStage(isReleasing = released)
            if (!released) {
                InsetPanel {
                    BasicTextField(
                        value = thought,
                        onValueChange = { thought = it },
                        textStyle = MM.type.body.copy(color = c.ink),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch * 2),
                        decorationBox = { inner ->
                            Box { if (thought.isEmpty()) Text("What are you ready to put down right now?", style = MM.type.body, color = c.inkMuted); inner() }
                        }
                    )
                }
                PrimaryButton(
                    text = "Let it go",
                    onClick = { thought = ""; released = true },
                    enabled = thought.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                PrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
