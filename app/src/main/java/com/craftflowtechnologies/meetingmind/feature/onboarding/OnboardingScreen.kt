package com.craftflowtechnologies.meetingmind.feature.onboarding

import android.app.Application
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.billing.PaywallGate
import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger
import com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector
import com.craftflowtechnologies.meetingmind.core.companion.CompanionForm
import com.craftflowtechnologies.meetingmind.core.companion.CompanionRoster
import com.craftflowtechnologies.meetingmind.core.companion.CompanionSettingsSource
import com.craftflowtechnologies.meetingmind.core.companion.CompanionSettingsStore
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.i18n.AppLanguage
import com.craftflowtechnologies.meetingmind.core.i18n.AppLocaleManager
import com.craftflowtechnologies.meetingmind.core.model.DeviceCapabilities
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** How MeetingMind thinks, chosen on the setup step. Internet is pre-selected and always saved (decision D1). */
enum class SetupChoice { INTERNET, ON_DEVICE }

class OnboardingViewModel(
    application: Application,
    private val companionSettings: CompanionSettingsSource,
    /** The moments ledger for the hello First Keep; null is the app's store (tests pass their own). */
    private val momentStore: com.craftflowtechnologies.meetingmind.core.companion.MomentLedgerStore? = null
) : AndroidViewModel(application) {
    constructor(application: Application) : this(application, CompanionSettingsStore(application))

    private val prefs = UserPreferencesManager(application)

    val appLanguage: StateFlow<String?> = prefs.preferencesFlow
        .map { it.appLanguage }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setAppLanguage(tag: String?) {
        viewModelScope.launch {
            // Save first: applying can recreate the activity, which must then read the new value.
            prefs.setAppLanguage(tag)
            AppLocaleManager.applyLocale(getApplication(), tag)
        }
    }

    /** Who keeps the person company (Z-15). Zuri is pre-selected; null is "No companion". Saved on Continue. */
    private val _companion = MutableStateFlow<CompanionForm?>(CompanionForm.ZURI)
    val companion: StateFlow<CompanionForm?> = _companion.asStateFlow()
    fun setCompanion(form: CompanionForm?) { _companion.value = form }

    /** Writes the companion choice to the settings store; runs when the step's Continue is pressed. */
    fun commitCompanion() {
        val form = _companion.value
        viewModelScope.launch { runCatching { companionSettings.setForm(form) } }
    }

    val deviceCapabilities: DeviceCapabilities = DeviceCapabilityDetector.detect(application)

    /** What the person typed for the companion to call them. Never pre-filled from the device or an account
     * (Phase 15 §5). Staying blank is a valid choice. */
    private val _userName = MutableStateFlow("")
    val userName: StateFlow<String> = _userName.asStateFlow()
    fun setUserName(name: String) { _userName.value = name }

    // Where the person is in the flow. Saved on every move, so a killed app resumes here.
    private val _step = MutableStateFlow(OnboardingStep.WELCOME)
    val step: StateFlow<OnboardingStep> = _step.asStateFlow()
    private val _route = MutableStateFlow(EntryRoute.SAMPLE)
    val route: StateFlow<EntryRoute> = _route.asStateFlow()
    private val _sampleKind = MutableStateFlow(SampleKind.MEETING)
    val sampleKind: StateFlow<SampleKind> = _sampleKind.asStateFlow()
    private var sampleKindTouched = false
    private var moved = false

    /** The four spaces, all on by default (founder decision, 2026-11-17). */
    private val _spaces = MutableStateFlow(OnboardingSpaces.toSet())
    val spaces: StateFlow<Set<com.craftflowtechnologies.meetingmind.core.model.NotebookSpace>> = _spaces.asStateFlow()

    private fun restore() {
        viewModelScope.launch {
            // An unreadable store just means a fresh start, never a crash.
            val saved = runCatching { prefs.preferencesFlow.first() }.getOrNull() ?: return@launch
            // Only resume an unfinished flow of this design, and never after the person has already moved.
            if (saved.onboardingCompleted || moved || saved.onboardingVersion != ONBOARDING_VERSION) return@launch
            _route.value = EntryRoute.entries.firstOrNull { it.name == saved.onboardingEntryRoute } ?: EntryRoute.SAMPLE
            // The spaces travel in the progress record's "goals" slot (names of NotebookSpace).
            val savedSpaces = OnboardingSpaces.filter { it.name in saved.onboardingGoals }.toSet()
            if (savedSpaces.isNotEmpty()) applySpaces(savedSpaces)
            val resumed = restoredStep(saved.onboardingStep, saved.onboardingVersion)
            val steps = stepsFor(_route.value)
            _step.value = if (resumed in steps) resumed else OnboardingStep.WELCOME
            // Past the companion step, the pick was already saved on its Continue: show that one again.
            if (steps.indexOf(_step.value) > steps.indexOf(OnboardingStep.COMPANION)) {
                _companion.value = runCatching { companionSettings.settings.first().form }.getOrDefault(_companion.value)
            }
        }
    }

    private fun goTo(step: OnboardingStep) { moved = true; _step.value = step; persist() }

    private fun persist() {
        // The offer is not a step a restart can return to: a killed app resumes at the step before it.
        val step = (if (_step.value == OnboardingStep.OFFER) stepsFor(_route.value).last() else _step.value).name
        val route = _route.value.name
        val spaces = _spaces.value.map { it.name }.toSet()
        viewModelScope.launch { runCatching { prefs.saveOnboardingProgress(ONBOARDING_VERSION, step, route, spaces, emptySet()) } }
    }

    /** "Get started": pick a companion first, then the spaces and the example. */
    fun startSample() { _route.value = EntryRoute.SAMPLE; goTo(OnboardingStep.COMPANION) }

    /**
     * "Record something now": pick a companion (unless that's done already, as when leaving the example),
     * then the AI choice, then the recorder.
     */
    fun startRecordNow() {
        val pickedAlready = _step.value != OnboardingStep.WELCOME && _step.value != OnboardingStep.COMPANION
        _route.value = EntryRoute.RECORD
        goTo(if (pickedAlready) OnboardingStep.SETUP else OnboardingStep.COMPANION)
    }

    fun setSampleKind(kind: SampleKind) { sampleKindTouched = true; _sampleKind.value = kind }

    fun toggleSpace(space: com.craftflowtechnologies.meetingmind.core.model.NotebookSpace) {
        applySpaces(com.craftflowtechnologies.meetingmind.feature.onboarding.toggleSpace(_spaces.value, space))
        persist()
    }

    private fun applySpaces(spaces: Set<com.craftflowtechnologies.meetingmind.core.model.NotebookSpace>) {
        _spaces.value = spaces
        // The example follows the spaces until the person picks one themselves.
        if (!sampleKindTouched) _sampleKind.value = sampleKindFor(spaces)
    }

    /**
     * The hello First Keep, Zuri's first reveal (signature moments §2.2, decision 1): when the example's notes
     * appear, the sample note gets its own once-ever First Keep (ledger key `peak.first.hello`), so the person
     * meets the moment every one of their recordings will get. Nothing is recorded. It plays at most once.
     */
    private val _hello = MutableStateFlow<com.craftflowtechnologies.meetingmind.core.companion.moment.MomentPlan.FirstKeep?>(null)
    val hello: StateFlow<com.craftflowtechnologies.meetingmind.core.companion.moment.MomentPlan.FirstKeep?> = _hello.asStateFlow()
    private var helloPlanned = false
    /** Set when Continue on the example starts the reveal: closing it then moves on. */
    private var continueAfterHello: (() -> Unit)? = null

    /** True when [playHello] has nothing left to show (it ran, or the moment was already used). */
    val helloDone: Boolean get() = helloPlanned

    fun playHello(kind: SampleKind, then: (() -> Unit)? = null) {
        if (helloPlanned) { then?.invoke(); return }
        helloPlanned = true
        continueAfterHello = then
        val app = getApplication<Application>()
        viewModelScope.launch {
            val plan = runCatching {
                val now = System.currentTimeMillis()
                val clock = com.craftflowtechnologies.meetingmind.core.companion.LocalClock(now, java.util.TimeZone.getDefault().getOffset(now).toLong())
                val space = when (kind) {
                    SampleKind.SERMON -> com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH
                    SampleKind.LECTURE -> com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.LEARNING
                    SampleKind.MEETING -> com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK
                }
                val store = momentStore ?: com.craftflowtechnologies.meetingmind.core.companion.MomentLedgerStore(app)
                store.issueTicket(com.craftflowtechnologies.meetingmind.core.companion.moment.UnveilTicket.hello(SampleNoteId, now, space).copy(sermon = kind == SampleKind.SERMON))
                store.planOpen(SampleNoteId, clock) { ticket, ledger, rotation ->
                    com.craftflowtechnologies.meetingmind.core.companion.moment.MomentFacts(
                        noteId = SampleNoteId, ticket = ticket, space = space, sermon = kind == SampleKind.SERMON,
                        device = com.craftflowtechnologies.meetingmind.core.companion.moment.MomentEnvironment.read(app),
                        companionShown = _companion.value != null, clock = clock, ledger = ledger, rotation = rotation
                    )
                }.plan
            }.getOrNull()
            val firstKeep = plan as? com.craftflowtechnologies.meetingmind.core.companion.moment.MomentPlan.FirstKeep
            _hello.value = firstKeep
            // Nothing to show (already used on this phone): carry straight on.
            if (firstKeep == null) continueAfterHello?.let { continueAfterHello = null; it() }
        }
    }

    fun closeHello() {
        _hello.value = null
        continueAfterHello?.let { continueAfterHello = null; it() }
    }

    /** Set when "You're all set" sends the person back to change one answer: Continue then comes straight back. */
    private var returnTo: OnboardingStep? = null

    /** From "You're all set": change one answer ([step]), then Continue returns to the end. */
    fun edit(step: OnboardingStep) {
        if (_step.value != OnboardingStep.READY) return
        returnTo = OnboardingStep.READY
        goTo(step)
    }

    /** The end-of-onboarding offer, once the gate allowed it at the finish. Null when it is not shown. */
    private val _offer = MutableStateFlow<OnboardingOffer?>(null)
    val offer: StateFlow<OnboardingOffer?> = _offer.asStateFlow()
    /** Where the finish was going when the offer appeared: its buttons carry on there. */
    private var offerDestination: (() -> Unit)? = null
    /** True once the finish has started, so a second tap (or a second way out of the last step) does nothing. */
    private var finishing = false

    /**
     * The finish of onboarding, for every route and every way out of the last step. The end-of-onboarding offer comes
     * first when the paywall gate allows it; otherwise this is [completeOnboarding] straight away.
     */
    fun finishOnboarding(onCompleted: () -> Unit) {
        if (finishing) return
        finishing = true
        viewModelScope.launch {
            val offer = loadOnboardingOffer(getApplication())
            if (offer == null) {
                completeOnboarding(onCompleted)
            } else {
                PaywallGate.markShown(getApplication(), PaywallTrigger.ONBOARDING)
                offerDestination = onCompleted
                _offer.value = offer
                goTo(OnboardingStep.OFFER)
            }
        }
    }

    /** "Start N free days of Pro" (or "Start with Pro"): finish, then the paywall opens over the destination. */
    fun chooseOfferPro(openPaywall: () -> Unit) {
        val destination = offerDestination ?: return
        offerDestination = null
        completeOnboarding { destination(); openPaywall() }
    }

    /** "Start free": the offer is closed without buying, and onboarding finishes as it always did. */
    fun chooseOfferFree() {
        val destination = offerDestination ?: return
        offerDestination = null
        viewModelScope.launch { PaywallGate.markDismissed(getApplication()) }
        completeOnboarding(destination)
    }

    fun next(steps: List<OnboardingStep>, finish: () -> Unit) {
        if (_step.value == OnboardingStep.COMPANION) commitCompanion()
        returnTo?.let { target ->
            returnTo = null
            if (target in steps) { goTo(target); return }
        }
        val advance = {
            val i = steps.indexOf(_step.value)
            if (i < 0 || i >= steps.lastIndex) finishOnboarding(finish) else goTo(steps[i + 1])
        }
        // Zuri's first reveal is part of onboarding: leaving the example before its notes appeared still plays it.
        if (_step.value == OnboardingStep.SAMPLE && !helloPlanned) playHello(_sampleKind.value, then = advance) else advance()
    }

    fun back(steps: List<OnboardingStep>) {
        returnTo = null
        val i = steps.indexOf(_step.value)
        if (i > 0) goTo(steps[i - 1])
    }

    /** Internet is pre-selected (decision D1); on this phone means a guided setup right after onboarding. */
    private val _setup = MutableStateFlow(SetupChoice.INTERNET)
    val setup: StateFlow<SetupChoice> = _setup.asStateFlow()
    fun setSetup(choice: SetupChoice) { _setup.value = choice }

    /** The phone's free storage in bytes, or null when it can't be read. Read once: onboarding is short. */
    private val freeBytes: Long? = runCatching { DeviceCapabilityDetector.getAvailableStorageMb() }.getOrNull()
        ?.takeIf { it > 0 }?.let { it * 1_048_576L }

    /**
     * The models already on the phone (a reinstall can keep them). Read through the same storage the setup guide uses,
     * so the pack never counts them again and the saved speech model never replaces one.
     */
    private val modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(application)
    private fun isInstalled(id: String): Boolean = runCatching { modelStorage.isInstalled(id) }.getOrDefault(false)

    /** The language recordings will most likely be in: the app language picked here, else the phone's. */
    private fun startingRecordingLanguage(tag: String? = appLanguage.value): String? =
        recordingLanguageFor(tag ?: java.util.Locale.getDefault().language)

    /**
     * The on-phone download for this phone and language, as the setup guide will fetch it. Shown as a size and the
     * room it leaves, never a catalogue. Follows the language picked on the welcome.
     */
    val phonePack: StateFlow<PhonePack> = appLanguage
        .map { tag -> phonePackFor(deviceCapabilities.totalRamGb, startingRecordingLanguage(tag), freeBytes, ::isInstalled) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, phonePackFor(deviceCapabilities.totalRamGb, startingRecordingLanguage(null), freeBytes, ::isInstalled))

    private fun lookFor(spaces: Set<com.craftflowtechnologies.meetingmind.core.model.NotebookSpace>) =
        // Faith on its own (or with Personal) suggests the warm look; everything else the professional one.
        if (com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH in spaces &&
            spaces.all { it == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH || it == com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL })
            com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel.SANCTUARY
        else com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel.PROFESSIONAL

    /** True once [completeOnboarding] has started: a second tap (two actions at once) must not finish twice. */
    private var completing = false

    /** How far [completeOnboarding] got, for tests: a save that never returns shows which one it was. */
    @Volatile internal var finishStage: String = "not started"
        private set

    fun completeOnboarding(onCompleted: () -> Unit) {
        if (completing) return
        completing = true
        finishStage = "started"
        viewModelScope.launch {
            // A failed save (full or unreadable storage) must never crash or trap the person in onboarding:
            // they still go on, and anything not saved falls back to its default.
            runCatching {
                finishStage = "companion"
                companionSettings.setForm(_companion.value)
                // The person's saved choices, read before anything below changes them.
                finishStage = "read saved"
                val saved = prefs.preferencesFlow.first()
                // Recordings start in the language the app is read in, when it's one we can record in, so the setup
                // downloads the speech model that understands it (a Bemba reader gets Omnilingual, not Parakeet).
                val language = startingRecordingLanguage()
                finishStage = "language"
                language?.let { prefs.setSelectedLanguage(it) }
                // The models for this phone and language, so the on-device setup and the AI engine agree from the
                // start. One already on the phone is kept: onboarding never pushes another model over it. The disk is
                // checked off the main thread.
                finishStage = "models"
                val ramMb = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.ramMbOf(deviceCapabilities.totalRamGb)
                val (speechId, thinkerId) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val installedSpeech = com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver.speechModels
                        .map { it.id }.filter(::isInstalled).toSet()
                    onboardingSpeechModelId(installedSpeech, saved.selectedAsrModelId, language ?: java.util.Locale.getDefault().language, ramMb) to
                        onboardingThinkerModelId(modelStorage, saved.selectedLlmModelId, deviceCapabilities.totalRamGb)
                }
                finishStage = "save models"
                prefs.setSelectedAsrModel(speechId)
                prefs.setSelectedLlmModel(thinkerId)
                finishStage = "profile"
                prefs.setUserName(_userName.value)
                prefs.setSpaces(_spaces.value)
                prefs.setLook(lookFor(_spaces.value))
                if (com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK in _spaces.value) {
                    // The kind of work is asked when Work is first opened; until then the general set.
                    prefs.setWorkSettings(com.craftflowtechnologies.meetingmind.core.work.WorkSettings.forProfile(com.craftflowtechnologies.meetingmind.core.work.WorkProfile.GENERAL))
                }
                // The devotional and faith reminders follow the spaces just chosen.
                finishStage = "schedules"
                runCatching { com.craftflowtechnologies.meetingmind.core.navigation.SpaceSchedules.sync(getApplication()) }
                finishStage = "mode"
                // The choice is always saved, so the stored mode is never left at a default the person didn't pick.
                prefs.setProcessingProfile(if (_setup.value == SetupChoice.ON_DEVICE) ProcessingProfile.OFFLINE else ProcessingProfile.INTERNET)
                // Large on-phone downloads wait for Wi-Fi unless the person changes it (decision D7).
                if (_setup.value == SetupChoice.ON_DEVICE) prefs.setWifiOnlyDownload(true)
            }
            finishStage = "completed flag"
            runCatching { prefs.setOnboardingCompleted(true) }
            finishStage = "done"
            onCompleted()
        }
    }

    // Last, so every field it fills is already initialised.
    init { restore() }
}

/**
 * What the "Choose how you read" step does to the devotional profile: a plan sets the source to a plan and its id;
 * "Write one with AI" sets the source to AI (Morning and Evening stays as the fallback). Nothing else changes.
 */
fun commitReading(profile: com.craftflowtechnologies.meetingmind.core.devotional.DevotionalProfile, choice: String) =
    if (choice == PlanChoice.AI) profile.copy(source = com.craftflowtechnologies.meetingmind.core.devotional.DevotionalSource.AI)
    else profile.copy(source = com.craftflowtechnologies.meetingmind.core.devotional.DevotionalSource.CLASSIC, planId = choice)


/**
 * First run: a welcome that offers an example or the recorder, then step 1 of both routes, "Pick who keeps
 * you company" (ZURI_EXPERIENCE §5.1). On the example route come the example itself (with the hello First
 * Keep), what the person captures, how the AI runs, the Bible and reading steps for Faith, and the two
 * permissions that matter, then "You're all set" with the first thing to do. The record route goes from the
 * companion to the AI choice and then the recorder. Every move is saved, so a killed app resumes where it was.
 * Everything can be changed later.
 *
 * Always drawn in the light palette, whatever the app's dark or light setting (founder request, 2026-11-19).
 */
@Composable
fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onFinishOnboarding: () -> Unit,
    onRecordNow: () -> Unit = onFinishOnboarding,
    /** Picked "On this phone": onboarding ends on the guided on-device setup instead of Home. */
    onSetUpOnDevice: () -> Unit = onFinishOnboarding,
    /** Opens the paywall for [PaywallTrigger.ONBOARDING]: the end-of-onboarding offer's Pro button. */
    onOpenPaywall: (PaywallTrigger) -> Unit = {}
) {
    AlwaysLight { OnboardingContent(viewModel, onFinishOnboarding, onRecordNow, onSetUpOnDevice, onOpenPaywall) }
}

@Composable
private fun OnboardingContent(
    viewModel: OnboardingViewModel,
    onFinishOnboarding: () -> Unit,
    onRecordNow: () -> Unit,
    onSetUpOnDevice: () -> Unit,
    onOpenPaywall: (PaywallTrigger) -> Unit
) {
    val step by viewModel.step.collectAsState()
    val route by viewModel.route.collectAsState()
    var forward by remember { mutableStateOf(true) }
    val userName by viewModel.userName.collectAsState()
    val spaces by viewModel.spaces.collectAsState()
    val sampleKind by viewModel.sampleKind.collectAsState()
    val setup by viewModel.setup.collectAsState()
    val companion by viewModel.companion.collectAsState()
    val pack by viewModel.phonePack.collectAsState()
    val youTube = com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet.current
    val offer by viewModel.offer.collectAsState()
    val steps = stepsWithOffer(stepsFor(route), offer != null)
    val index = steps.indexOf(step).coerceAtLeast(0)
    val finish = when {
        route == EntryRoute.RECORD -> onRecordNow
        setup == SetupChoice.ON_DEVICE -> onSetUpOnDevice
        else -> onFinishOnboarding
    }
    fun next() { forward = true; viewModel.next(steps, finish) }
    fun back() { forward = false; viewModel.back(steps) }
    val c = MM.colors
    val motion = MM.motion

    Box(Modifier.fillMaxSize().testTag("onboarding")) {
        val shownOffer = offer
        if (step == OnboardingStep.OFFER && shownOffer != null) {
            OnboardingOfferStep(
                companion = companion,
                offer = shownOffer,
                total = steps.size - 1,
                onStartPro = { viewModel.chooseOfferPro { onOpenPaywall(PaywallTrigger.ONBOARDING) } },
                onStartFree = viewModel::chooseOfferFree
            )
        } else {
            // Paper, with the accent's soft light at the top; it runs under the transparent system bars.
            LightBackdrop()

            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                if (step == OnboardingStep.WELCOME) {
                    var showLanguagePicker by rememberSaveable { mutableStateOf(false) }
                    val currentLanguageTag by viewModel.appLanguage.collectAsState()
                    val activeLang = AppLanguage.fromTag(currentLanguageTag)
                    val displayLabel = activeLang?.nativeName ?: stringResource(R.string.settings_language_follow_system)

                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = MM.space.l, vertical = MM.space.s),
                        horizontalArrangement = Arrangement.End
                    ) {
                        LanguagePill(displayLabel) { showLanguagePicker = true }
                    }

                    if (showLanguagePicker) {
                        OnboardingLanguageDialog(
                            currentTag = currentLanguageTag,
                            onSelect = { tag ->
                                viewModel.setAppLanguage(tag)
                                showLanguagePicker = false
                            },
                            onDismiss = { showLanguagePicker = false }
                        )
                    }
                } else {
                    // Back, then the progress through the steps after the welcome.
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = MM.space.xs, vertical = MM.space.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { back() }, modifier = Modifier.testTag("onboarding_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = c.ink)
                        }
                        val total = (steps.size - 1).coerceAtLeast(1)
                        PathProgress(
                            index = (index - 1).coerceIn(0, total - 1), total = total, form = companion,
                            description = stringResource(R.string.onboarding_progress_step, index.coerceIn(1, total), total),
                            modifier = Modifier.weight(1f).padding(horizontal = MM.space.m)
                        )
                        // Balances the back button, so the path sits in the middle.
                        Spacer(Modifier.width(MMSize.minTouch))
                    }
                }
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        // A short slide in the direction of travel; a cut when animations are off (the motion tokens snap).
                        val dir = if (forward) 1 else -1
                        (slideInHorizontally(motion.enter()) { it / 6 * dir } + fadeIn(motion.enter())) togetherWith
                            (slideOutHorizontally(motion.standard()) { -it / 6 * dir } + fadeOut(motion.quick()))
                    },
                    label = "step", modifier = Modifier.weight(1f)
                ) { s ->
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = MM.space.xl)) {
                        when (s) {
                            OnboardingStep.WELCOME -> Welcome(companion)
                            OnboardingStep.COMPANION -> {
                                CompanionPickStep(companion, viewModel::setCompanion, userName = userName)
                                CompanionNameField(companion, userName, viewModel::setUserName)
                            }
                            OnboardingStep.SPACES -> SpacesStep(spaces, viewModel::toggleSpace, form = companion, userName = userName)
                            OnboardingStep.SAMPLE -> SampleStep(
                                kind = sampleKind, onKind = viewModel::setSampleKind,
                                onViewed = { viewModel.playHello(sampleKind) },
                                onRecordInstead = { forward = true; viewModel.startRecordNow() },
                                form = companion
                            )
                            OnboardingStep.SETUP -> SetupStep(pack, setup, viewModel::setSetup)
                            OnboardingStep.READY -> ReadyStepWithAccount(companion, userName, spaces, setup, pack) { forward = false; viewModel.edit(it) }
                            // Shown full screen above (see OnboardingOfferStep), never inside the flow column.
                            OnboardingStep.OFFER -> Unit
                        }
                    }
                }
                // One main action per step, pinned above the navigation bar.
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = MM.space.xl).padding(top = MM.space.m, bottom = MM.space.l),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (step == OnboardingStep.WELCOME) {
                        GlowButton(stringResource(R.string.onboarding_button_get_started), "onboarding_next_btn", Modifier.fillMaxWidth()) {
                            forward = true; viewModel.startSample()
                        }
                        com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction(
                            stringResource(R.string.onboarding_button_record_now),
                            onClick = { forward = true; viewModel.startRecordNow() },
                            modifier = Modifier.padding(top = MM.space.s).testTag("onboarding_record_now_btn")
                        )
                    } else if (step == OnboardingStep.READY) {
                        ReadyActions(readyActionsFor(setup, phoneReady = pack.ready)) { action ->
                            when (action) {
                                ReadyAction.RECORD -> viewModel.finishOnboarding(onRecordNow)
                                // Home first, then the sheet over it: it lives above the navigation, so it survives the move.
                                ReadyAction.YOUTUBE -> viewModel.finishOnboarding { onFinishOnboarding(); youTube.open() }
                                ReadyAction.SET_UP_PHONE -> viewModel.finishOnboarding(onSetUpOnDevice)
                                ReadyAction.LOOK_AROUND -> viewModel.finishOnboarding(onFinishOnboarding)
                            }
                        }
                    } else {
                        val last = index >= steps.lastIndex
                        GlowButton(
                            when {
                                step == OnboardingStep.SAMPLE -> stringResource(R.string.onboarding_button_make_it_mine)
                                last && route == EntryRoute.RECORD -> stringResource(R.string.onboarding_button_start_recording)
                                last && setup == SetupChoice.ON_DEVICE -> stringResource(R.string.onboarding_button_set_up_phone)
                                last -> stringResource(R.string.onboarding_button_start_using)
                                else -> stringResource(R.string.onboarding_button_continue)
                            },
                            "onboarding_next_btn",
                            Modifier.fillMaxWidth()
                        ) { next() }
                    }
                }
            }
        }
        val hello by viewModel.hello.collectAsState()
        hello?.let { plan ->
            val sample = SampleContent.of(sampleKind)
            com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.FirstKeepOverlay(
                plan = plan,
                form = companion,
                note = com.craftflowtechnologies.meetingmind.core.ui.mm.companion.moment.FirstKeepNote(sample.title, "${sample.length} · ${stringResource(R.string.companion_moment_hello_example)}", sample.actions.take(3)),
                headline = stringResource(R.string.companion_moment_hello_headline),
                subline = stringResource(R.string.companion_moment_hello_sub),
                openLabel = stringResource(R.string.companion_moment_open_note),
                shareLabel = stringResource(R.string.companion_moment_hello_record),
                announcement = stringResource(R.string.companion_moment_hello_headline),
                key = "firstkeep:$SampleNoteId",
                onOpen = viewModel::closeHello,
                onShare = { viewModel.closeHello(); forward = true; viewModel.startRecordNow() }
            )
        }
    }
}

/** The onboarding example's id for the moments ledger and ticket. It is never a real note. */
internal const val SampleNoteId = "onboarding.sample"

@Composable
private fun LanguagePill(label: String, onClick: () -> Unit) {
    val c = MM.colors
    Surface(
        onClick = onClick, shape = MM.radius.pill, color = c.surface, border = BorderStroke(MMSize.hairline, c.line),
        modifier = Modifier.heightIn(min = MMSize.minTouch).testTag("onboarding_language_btn")
    ) {
        Row(Modifier.padding(horizontal = MM.space.m, vertical = MM.space.s), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Language, contentDescription = stringResource(R.string.onboarding_language_selector_hint), tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
            Spacer(Modifier.width(MM.space.s))
            Text(label, style = MM.type.bodyStrong, color = c.ink, maxLines = 1)
            Spacer(Modifier.width(MM.space.xs))
            Icon(Icons.Filled.ExpandMore, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
        }
    }
}

/**
 * The welcome: the companion asleep on a soft light. Tapping it wakes it (a hop, listening rings and a hello), which
 * is the one gesture worth learning first: the companion is the record button. Nothing waits on the tap; Get started
 * is always there.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Welcome(companion: CompanionForm?) {
    val c = MM.colors
    // Shorter phones get a smaller stage, so the promise and its pills stay in view above the buttons.
    val compact = LocalConfiguration.current.screenHeightDp < 720
    var awake by rememberSaveable { mutableStateOf(false) }
    val stage = if (compact) 128.dp else 216.dp
    val name = companion?.let { stringResource(CompanionRoster.displayName(it)) }
    Column(Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else MM.space.s), horizontalAlignment = Alignment.CenterHorizontally) {
        // The hint (then the hello) tucks under the bottom of the light, so the stage costs less height.
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.size(stage), contentAlignment = Alignment.Center) {
                Glow(Modifier.fillMaxSize())
                if (awake) ListeningRings(Modifier.size(stage * 0.74f))
                val wake = Modifier.clip(CircleShape).then(
                    if (companion != null) Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.onboarding_wake_action, name ?: "")) { awake = true }
                    else Modifier
                )
                Hop(awake, Modifier.size(stage * 0.8f).then(wake).testTag("onboarding_wake")) {
                    if (companion != null) {
                        CompanionMark(companion, stage * 0.62f, if (awake) CompanionState.CELEBRATING else CompanionState.SLEEPY, contentDescription = name)
                    } else {
                        com.craftflowtechnologies.meetingmind.core.ui.AppIconTile(size = stage * 0.36f)
                    }
                }
            }
            if (companion != null) {
                AnimatedContent(awake, label = "hello", modifier = Modifier.padding(top = stage - MM.space.l)) { isAwake ->
                    if (isAwake) {
                        SpeechBubble(stringResource(R.string.onboarding_wake_hello), tag = "onboarding_wake_hello")
                    } else {
                        WakeHint(stringResource(R.string.onboarding_wake_hint, name ?: ""))
                    }
                }
            }
        }
        // The name is on the icon the person just tapped; short phones skip it to keep the pills in view.
        if (!compact) Text("MeetingMind", style = MM.type.overline, color = c.accent, modifier = Modifier.padding(top = MM.space.l))
        Text(
            stringResource(R.string.onboarding_headline), style = if (compact) MM.type.title else MM.type.display, color = c.ink,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = if (compact) MM.space.m else MM.space.s)
        )
        Text(
            stringResource(R.string.onboarding_body), style = MM.type.body, color = c.inkSecondary,
            textAlign = TextAlign.Center, modifier = Modifier.padding(top = MM.space.m, start = MM.space.s, end = MM.space.s)
        )
        // Wraps to a second line on narrow screens instead of squeezing a pill into a column of letters.
        FlowRow(
            Modifier.padding(top = if (compact) MM.space.m else MM.space.l, bottom = MM.space.l),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            Pill(Icons.Filled.Lock, stringResource(R.string.onboarding_pill_private), "welcome_pill_private")
            Pill(Icons.Filled.PhoneAndroid, stringResource(R.string.onboarding_pill_offline), "welcome_pill_offline")
            Pill(com.craftflowtechnologies.meetingmind.ui.icons.AiMark, stringResource(R.string.onboarding_pill_ai), "welcome_pill_ai")
        }
    }
}

/** "Tap Zuri to say hello": a soft pill that breathes until the companion is woken. */
@Composable
private fun WakeHint(text: String) {
    val c = MM.colors
    val animate = onboardingAnimates()
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "hint")
    val s by t.animateFloat(
        1f, 1.04f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1100), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "breathe"
    )
    Text(
        text, style = MM.type.bodyStrong, color = c.accent,
        modifier = Modifier.graphicsLayer { if (animate) { scaleX = s; scaleY = s } }
            .clip(MM.radius.pill).background(c.accentWash)
            .padding(horizontal = MM.space.l, vertical = MM.space.s)
    )
}

@Composable
private fun OnboardingLanguageDialog(
    currentTag: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val c = MM.colors
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(MM.radius.card)
                .background(c.surface)
                .padding(MM.space.xl)
        ) {
            Text(stringResource(R.string.settings_language_title), style = MM.type.title, color = c.ink)
            Spacer(Modifier.height(MM.space.xs))
            Text(stringResource(R.string.settings_language_asr_notice), style = MM.type.secondary, color = c.inkSecondary)
            Spacer(Modifier.height(MM.space.l))

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .selectableGroup()
            ) {
                // System default option
                val isDefault = currentTag.isNullOrBlank()
                LanguageRow(
                    title = stringResource(R.string.settings_language_follow_system),
                    subtitle = stringResource(R.string.settings_language_follow_system_summary),
                    selected = isDefault
                ) { onSelect(null) }

                Spacer(Modifier.height(MM.space.xs))

                AppLanguage.SUPPORTED.forEach { lang ->
                    val isSelected = !isDefault && currentTag.equals(lang.tag, ignoreCase = true)
                    LanguageRow(title = lang.nativeName, subtitle = lang.englishName, selected = isSelected) { onSelect(lang.tag) }
                }
            }

            Spacer(Modifier.height(MM.space.m))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction(stringResource(R.string.action_done), onClick = onDismiss)
            }
        }
    }
}

@Composable
private fun LanguageRow(title: String, subtitle: String, selected: Boolean, onClick: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.small)
            .background(if (selected) c.accentWash else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = MM.space.m, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = if (selected) MM.type.bodyStrong else MM.type.body, color = c.ink)
            Text(subtitle, style = MM.type.caption, color = c.inkMuted)
        }
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(MMSize.iconSmall))
    }
}

@Composable
private fun Pill(icon: ImageVector, label: String, tag: String) {
    val c = MM.colors
    Row(
        Modifier.testTag(tag).clip(MM.radius.pill).background(c.surface)
            .border(MMSize.hairline, c.line, MM.radius.pill)
            .padding(horizontal = MM.space.m, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(MM.space.s))
        Text(label, style = MM.type.caption, color = c.inkSecondary, maxLines = 1, softWrap = false)
    }
}

/** A step's title and its one-line explanation: the display face, then the body in the secondary ink. */
@Composable
internal fun StepTitle(title: String, line: String) {
    Text(title, style = MM.type.display, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.l))
    Text(line, style = MM.type.body, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = MM.space.s, bottom = MM.space.xl))
}

/**
 * How MeetingMind thinks (design 1d). A picture first: over the internet a spark of audio rises to the cloud and
 * comes back as notes; on this phone the cloud is crossed out and the spark circles inside a locked phone. Then two
 * plain choices with their real trade-offs, Internet pre-selected (decision D1). No model catalogue here: "On this
 * phone" hands over to the guided setup after onboarding. The backup text provider is disclosed (decision D10):
 * text, never audio, and only in Internet mode.
 */
@Composable
private fun SetupStep(pack: PhonePack, choice: SetupChoice, onChoice: (SetupChoice) -> Unit) {
    val c = MM.colors
    val motion = MM.motion
    var compare by rememberSaveable { mutableStateOf(false) }
    val internet = choice == SetupChoice.INTERNET
    StepTitle(stringResource(R.string.onboarding_setup_title), stringResource(R.string.onboarding_setup_line))
    SetupPicture(internet)
    // The choice: two segments on a sunk track.
    Row(
        Modifier.fillMaxWidth().padding(top = MM.space.m).clip(MM.radius.card).background(c.surfaceSunk).padding(MM.space.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        Segment(stringResource(R.string.onboarding_setup_internet), internet, "setup_choice_internet", Modifier.weight(1f)) { onChoice(SetupChoice.INTERNET) }
        Segment(stringResource(R.string.onboarding_setup_device), !internet, "setup_choice_device", Modifier.weight(1f)) { onChoice(SetupChoice.ON_DEVICE) }
    }
    AnimatedContent(internet, label = "choice", modifier = Modifier.padding(top = MM.space.m)) { isInternet ->
        Column(
            Modifier.fillMaxWidth().clip(OnboardingCard).background(c.surface)
                .border(1.5.dp, c.accent, OnboardingCard).padding(MM.space.l)
                .testTag(if (isInternet) "setup_detail_internet" else "setup_detail_device")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (isInternet) R.string.onboarding_setup_internet else R.string.onboarding_setup_device),
                    style = MM.type.heading, color = c.ink, modifier = Modifier.weight(1f)
                )
                Text(
                    stringResource(if (isInternet) R.string.onboarding_setup_internet_badge else R.string.onboarding_setup_device_badge),
                    style = MM.type.caption, color = c.accent,
                    modifier = Modifier.clip(MM.radius.pill).background(c.accentWash).padding(horizontal = MM.space.s, vertical = 2.dp)
                )
            }
            Text(
                stringResource(if (isInternet) R.string.onboarding_setup_internet_line else R.string.onboarding_setup_device_line),
                style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = MM.space.xs)
            )
            if (isInternet) {
                SetupFacts(
                    stringResource(R.string.onboarding_setup_internet_fact_1),
                    stringResource(R.string.onboarding_setup_internet_fact_2),
                    stringResource(R.string.onboarding_setup_internet_fact_3)
                )
            } else {
                SetupFacts(
                    stringResource(R.string.onboarding_setup_device_fact_1),
                    if (pack.ready) stringResource(R.string.onboarding_setup_device_fact_ready)
                    else stringResource(R.string.onboarding_setup_device_fact_2, SetupGuide.formatBytes(pack.bytes)),
                    stringResource(R.string.onboarding_setup_device_fact_3)
                )
                // The room the download leaves, or a plain warning when this phone is short of space. Nothing when it's
                // all on the phone already.
                if (!pack.ready) when (pack.fits) {
                    true -> pack.freeAfterBytes?.let {
                        Text(
                            stringResource(R.string.onboarding_setup_device_fits, SetupGuide.formatBytes(it)),
                            style = MM.type.caption, color = c.inkMuted,
                            modifier = Modifier.padding(top = MM.space.s).testTag("setup_pack_fits")
                        )
                    }
                    false -> com.craftflowtechnologies.meetingmind.core.ui.mm.StatusLine(
                        com.craftflowtechnologies.meetingmind.core.ui.mm.StatusKind.Warning,
                        stringResource(R.string.onboarding_setup_device_tight, SetupGuide.formatBytes(pack.freeBytes ?: 0L)),
                        modifier = Modifier.padding(top = MM.space.s).testTag("setup_pack_tight")
                    )
                    null -> Unit
                }
            }
        }
    }
    com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction(
        stringResource(if (compare) R.string.onboarding_setup_compare_hide else R.string.onboarding_setup_compare),
        onClick = { compare = !compare },
        modifier = Modifier.padding(top = MM.space.xs).testTag("setup_compare")
    )
    AnimatedVisibility(
        visible = compare,
        enter = fadeIn(motion.standard()) + expandVertically(motion.standard()),
        exit = fadeOut(motion.quick()) + shrinkVertically(motion.standard())
    ) {
        Column(
            Modifier.fillMaxWidth().clip(MM.radius.card).background(c.surfaceSunk).padding(MM.space.l),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            Text(stringResource(R.string.onboarding_setup_always_online), style = MM.type.secondary, color = c.inkSecondary)
            Text(stringResource(R.string.onboarding_setup_backup_disclosure), style = MM.type.secondary, color = c.inkSecondary)
            Text(stringResource(R.string.onboarding_setup_confidential), style = MM.type.secondary, color = c.inkSecondary)
        }
    }
    Text(
        stringResource(R.string.onboarding_setup_change_later), style = MM.type.caption, color = c.inkMuted,
        modifier = Modifier.padding(top = MM.space.s, bottom = MM.space.l)
    )
}

/** One half of the setup choice: lifted white when chosen, quiet on the track when not. */
@Composable
private fun Segment(label: String, selected: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val c = MM.colors
    Box(
        modifier.heightIn(min = MMSize.minTouch)
            .then(if (selected) Modifier.shadow(MMSize.hairline * 3, MM.radius.small) else Modifier)
            .clip(MM.radius.small).background(if (selected) c.surface else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = MM.space.s).testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MM.type.bodyStrong, color = if (selected) c.ink else c.inkSecondary, textAlign = TextAlign.Center, maxLines = 2)
    }
}

/**
 * The setup picture: a cloud above a phone. Over the internet, a warm spark (the person's audio) rises to the cloud
 * and comes back down. On this phone the cloud is crossed out, a lock sits on the phone and the spark circles inside.
 * Still (spark at rest) when animations are off.
 */
@Composable
private fun SetupPicture(internet: Boolean) {
    val c = MM.colors
    val animate = onboardingAnimates()
    val spark = com.craftflowtechnologies.meetingmind.ui.theme.OnboardingColors.Spark
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "spark")
    val p by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(2800, easing = androidx.compose.animation.core.LinearEasing)),
        label = "p"
    )
    val cloudAlpha by androidx.compose.animation.core.animateFloatAsState(if (internet) 1f else 0.35f, MM.motion.standard(), label = "cloud")
    Box(
        Modifier.fillMaxWidth().height(196.dp).clip(OnboardingCard).background(c.surface)
            .border(MMSize.hairline, c.line, OnboardingCard).testTag("setup_picture")
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2
            val u = 1.dp.toPx()
            // The cloud.
            val cloudTop = 18 * u
            val cloud = androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - 18 * u, cloudTop + 46 * u)
                lineTo(cx + 20 * u, cloudTop + 46 * u)
                cubicTo(cx + 40 * u, cloudTop + 46 * u, cx + 42 * u, cloudTop + 18 * u, cx + 22 * u, cloudTop + 18 * u)
                cubicTo(cx + 18 * u, cloudTop - 2 * u, cx - 14 * u, cloudTop - 4 * u, cx - 16 * u, cloudTop + 14 * u)
                cubicTo(cx - 40 * u, cloudTop + 14 * u, cx - 40 * u, cloudTop + 46 * u, cx - 18 * u, cloudTop + 46 * u)
                close()
            }
            drawPath(cloud, c.accentWash.copy(alpha = cloudAlpha))
            drawPath(cloud, c.accent.copy(alpha = cloudAlpha), style = androidx.compose.ui.graphics.drawscope.Stroke(2 * u))
            if (!internet) {
                drawLine(c.inkMuted, androidx.compose.ui.geometry.Offset(cx - 26 * u, cloudTop + 2 * u), androidx.compose.ui.geometry.Offset(cx + 26 * u, cloudTop + 44 * u), 2.5f * u, androidx.compose.ui.graphics.StrokeCap.Round)
            }
            // The phone, standing in from the bottom edge.
            val pw = 68 * u
            val ph = 108 * u
            val left = cx - pw / 2
            val top = size.height - ph + 18 * u
            drawRoundRect(c.background, androidx.compose.ui.geometry.Offset(left, top), androidx.compose.ui.geometry.Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(16 * u))
            drawRoundRect(c.ink, androidx.compose.ui.geometry.Offset(left, top), androidx.compose.ui.geometry.Size(pw, ph), androidx.compose.ui.geometry.CornerRadius(16 * u), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f * u))
            drawRoundRect(c.ink, androidx.compose.ui.geometry.Offset(cx - 9 * u, top + 6 * u), androidx.compose.ui.geometry.Size(18 * u, 4 * u), androidx.compose.ui.geometry.CornerRadius(2 * u))
            val phoneMid = androidx.compose.ui.geometry.Offset(cx, top + 40 * u)
            if (internet) {
                // Up to the cloud and back: rise, pause, fall, fading at both ends.
                val v = if (animate) p else 0.5f
                val rise = when {
                    v < 0.44f -> v / 0.44f
                    v < 0.56f -> 1f
                    else -> 1f - (v - 0.56f) / 0.44f
                }
                val ease = (1f - kotlin.math.cos(rise * Math.PI.toFloat())) / 2f
                val from = top - 8 * u
                val to = cloudTop + 30 * u
                val y = from + (to - from) * ease
                val a = if (animate) minOf(1f, minOf(v, 1f - v) / 0.12f) else 1f
                drawCircle(spark.copy(alpha = 0.25f * a), 11 * u, androidx.compose.ui.geometry.Offset(cx, y))
                drawCircle(spark.copy(alpha = a), 6 * u, androidx.compose.ui.geometry.Offset(cx, y))
            } else {
                // The lock, and the spark going round it.
                drawCircle(c.accent, 12 * u, phoneMid)
                drawRoundRect(c.onAccent, androidx.compose.ui.geometry.Offset(cx - 5 * u, phoneMid.y - 1 * u), androidx.compose.ui.geometry.Size(10 * u, 7 * u), androidx.compose.ui.geometry.CornerRadius(1.5f * u))
                drawArc(
                    c.onAccent, 180f, 180f, false, androidx.compose.ui.geometry.Offset(cx - 3.5f * u, phoneMid.y - 6 * u), androidx.compose.ui.geometry.Size(7 * u, 8 * u),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.8f * u)
                )
                val ang = (if (animate) p else 0.15f) * 2f * Math.PI.toFloat()
                val r = 22 * u
                drawCircle(spark, 5 * u, androidx.compose.ui.geometry.Offset(cx + r * kotlin.math.cos(ang), phoneMid.y + r * kotlin.math.sin(ang)))
            }
        }
        Text(
            stringResource(if (internet) R.string.onboarding_setup_pic_internet_up else R.string.onboarding_setup_pic_device_up),
            style = MM.type.caption, color = c.inkSecondary,
            modifier = Modifier.align(Alignment.BottomStart).padding(MM.space.m).widthIn(max = 112.dp)
        )
        Text(
            stringResource(if (internet) R.string.onboarding_setup_pic_internet_back else R.string.onboarding_setup_pic_device_back),
            style = MM.type.caption, color = c.inkSecondary, textAlign = TextAlign.End,
            modifier = Modifier.align(Alignment.BottomEnd).padding(MM.space.m).widthIn(max = 112.dp)
        )
    }
}

@Composable
private fun SetupFacts(vararg facts: String) {
    val c = MM.colors
    Column(Modifier.padding(top = MM.space.m), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        facts.forEach { fact ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = c.accent, modifier = Modifier.padding(top = 2.dp).size(14.dp))
                Spacer(Modifier.width(MM.space.s))
                Text(fact, style = MM.type.secondary, color = c.inkSecondary)
            }
        }
    }
}

/**
 * The "You're all set" step with the Circles account behind its Sign in with Google. The account comes from the
 * Circles repository; if that can't be built (no Firebase in this build or a test), the step still shows, signed out.
 */
@Composable
private fun ReadyStepWithAccount(
    companion: CompanionForm?,
    userName: String,
    spaces: Set<com.craftflowtechnologies.meetingmind.core.model.NotebookSpace>,
    setup: SetupChoice,
    pack: PhonePack,
    onEdit: (OnboardingStep) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val repo = remember { runCatching { com.craftflowtechnologies.meetingmind.core.circles2.Circles2.repository(context) }.getOrNull() }
    val account: com.craftflowtechnologies.meetingmind.feature.circles2.AccountViewModel? = repo?.let {
        androidx.lifecycle.viewmodel.compose.viewModel(factory = com.craftflowtechnologies.meetingmind.feature.circles2.AccountViewModel.Factory(it))
    }
    val state = account?.state?.collectAsState()?.value ?: com.craftflowtechnologies.meetingmind.feature.circles2.AccountUiState()
    ReadyStep(
        companion = companion, userName = userName, spaces = spaces, setup = setup, pack = pack, account = state,
        onLink = { ctx -> account?.link(ctx) },
        onSwitchAccount = { account?.switchAccount() },
        onDismissConflict = { account?.dismissConflict() },
        onEdit = onEdit
    )
}
