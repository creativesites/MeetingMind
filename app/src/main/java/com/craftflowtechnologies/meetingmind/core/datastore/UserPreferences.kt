package com.craftflowtechnologies.meetingmind.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.DiarizationStrategy
import com.craftflowtechnologies.meetingmind.core.model.NotePolishMode
import com.craftflowtechnologies.meetingmind.core.model.TranscriptCleanupMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * The starting default for a fresh install — deliberately a single, easy-to-change constant
 * rather than something baked into multiple call sites. Set to MODERATE, not CONSERVATIVE: v11's
 * real-device testing showed Conservative-equivalent behavior reads as "too conservative" for the
 * product's actual goal, and the whole point of this pass is to measure all three modes against
 * real recordings before committing to a production default — starting fresh installs on
 * Conservative would bias that comparison before it even begins. Change this one line to change
 * the default; no other code needs to move.
 */
val DEFAULT_TRANSCRIPT_CLEANUP_MODE = TranscriptCleanupMode.MODERATE

/** Default post-transcription note formatting & AI polish mode. */
val DEFAULT_NOTE_POLISH_MODE = NotePolishMode.DEEP

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "meetmind_preferences")

data class AppPreferencesState(
    val onboardingCompleted: Boolean = false,
    val selectedAsrModelId: String = ModelCatalog.parakeetTdtV3Int8.id,
    val selectedLlmModelId: String = ModelCatalog.qwen25_1_5bInstruct.id,
    val batterySaverMode: Boolean = false,
    /** Off by default — a first-run user who taps "Get" on a model shouldn't silently get nothing
     * until they happen to be on Wi-Fi. Users on a limited mobile plan can turn this on themselves
     * in Settings; the models involved are hundreds of MB to a few GB, so the row states that. */
    val wifiOnlyDownload: Boolean = false,
    val audioQualitySampleRate: Int = 16000,
    val autoStopSilenceMinutes: Int = 15,
    val cloudSyncEnabled: Boolean = false,
    val themeMode: String = "DARK",
    val selectedLanguage: String = com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
    val aiResponseLanguage: String = com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
    val summaryLanguage: String = com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
    val translationTargetLanguage: String = com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
    val autoDetectLanguage: Boolean = false,
    val appLanguage: String? = null,
    val appearance: com.craftflowtechnologies.meetingmind.ui.theme.Appearance = com.craftflowtechnologies.meetingmind.ui.theme.Appearance(),
    /** Display-only: hides "uh"/"um"-style hesitation noise in the transcript. The verbatim ASR
     * text is always what's stored, so toggling this back off restores it exactly, with no
     * reprocessing. See [com.craftflowtechnologies.meetingmind.core.common.FillerWordCleaner]. */
    val cleanFillerWords: Boolean = true,
    /** How interventionist AI transcript cleanup is allowed to be. See [TranscriptCleanupMode]. */
    val transcriptCleanupMode: TranscriptCleanupMode = DEFAULT_TRANSCRIPT_CLEANUP_MODE,
    /** How recordings are turned into structured, formatted notes after transcription. See [NotePolishMode]. */
    val notePolishMode: NotePolishMode = DEFAULT_NOTE_POLISH_MODE,
    /** Which engine decides speaker assignments. See [DiarizationStrategy]. */
    val diarizationStrategy: DiarizationStrategy = DiarizationStrategy.AUTO,
    /** How recordings are processed. Defaults to the private, on-device profile — MeetingMind
     * never starts sending recordings to a cloud service without the user choosing to. */
    val processingProfile: com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile = com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.OFFLINE,
    /** The user's own name, typed by them during onboarding — never inferred from a device name,
     * account, or contact card (Phase 15 §5). Null until they set it; a blank onboarding answer
     * stays null rather than storing an empty string. Used for personalization (e.g. Ask AI
     * addressing them by name) — NOT for the single-speaker "You" label, which stays literal
     * regardless of this value (see docs/ARCHITECTURE.md §4b). */
    val userName: String? = null,
    /** The workflow Record last started with. */
    val lastRecordingType: com.craftflowtechnologies.meetingmind.core.model.RecordingType = com.craftflowtechnologies.meetingmind.core.model.RecordingType.MEETING,
    /** Bible id for verse text. BSB by default: openly licensed, always available. Only open translations are kept. */
    val bibleVersionId: Int = com.craftflowtechnologies.meetingmind.core.scripture.BibleVersions.DEFAULT_ID,
    /** Faith notes need unlocking with fingerprint, face or screen lock (PLAN_V1 §6, privacy). */
    val faithLockEnabled: Boolean = false,
    /** Optional whole-app lock (docs/APP_LOCK.md). Off until the owner has authenticated once. */
    val appLockEnabled: Boolean = false,
    /** The journal asks for the owner's fingerprint or screen lock before it opens. Off until the owner authenticates once. */
    val journalLockEnabled: Boolean = false,
    /** Show upcoming events from the phone's calendars on Home (PLAN_V1 M8). Off until turned on. */
    val calendarEnabled: Boolean = false,
    /** The person closed the "see your upcoming meetings" invitation on Home. */
    val calendarPromptDismissed: Boolean = false,
    /** Who the app is for: spaces used, look, avatar (PLAN_V2 F0). */
    val identity: com.craftflowtechnologies.meetingmind.core.identity.AppIdentity = com.craftflowtechnologies.meetingmind.core.identity.AppIdentity(),
    /** Timeline layers the person turned on; null = the defaults for their spaces. */
    val timelineLayers: Set<String>? = null,
    /** The calendar view Home last showed: DAY, WEEK, MONTH, AGENDA or RIVER. */
    val timelineView: String = "AGENDA",
    /** "Remind me later" on the setup card: hidden until this time (epoch ms), then it's back. */
    val setupSnoozedUntil: Long = 0,
    /** The first-run guided tour of Home has been shown (finished or skipped). */
    val tourCompleted: Boolean = false,
    /** The "Getting started" checklist on Home was closed. */
    val gettingStartedDismissed: Boolean = false,
    /** What to display on the Home Hero card: daily scripture, daily quote, or counting stats. */
    val homeHeroDisplayMode: HomeHeroDisplayMode = HomeHeroDisplayMode.DAILY_SCRIPTURE,
    /** Which onboarding design the saved progress belongs to; a different version restarts the flow from the welcome. */
    val onboardingVersion: Int = 0,
    /** Where the person got to in onboarding (an OnboardingStep name), so a killed app resumes there. */
    val onboardingStep: String? = null,
    /** "SAMPLE" or "RECORD": how they chose to start. */
    val onboardingEntryRoute: String? = null,
    /** What they capture (CaptureGoal names) and what they want from recordings (DesiredOutcome names). */
    val onboardingGoals: Set<String> = emptySet(),
    val onboardingOutcomes: Set<String> = emptySet(),
    /** They watched the example recording to its notes. This is never a personal recording. */
    val sampleViewed: Boolean = false,
    /** When a paywall was last shown unasked (epoch ms), how often it was closed, and whether the first-result offer has been shown. */
    val paywallLastShownAt: Long = 0,
    val paywallDismissals: Int = 0,
    val firstResultOfferShown: Boolean = false,
    /** Uninvited triggers that may be shown only once ever (PaywallTrigger names), see PaywallPolicy. */
    val paywallOnceShown: Set<String> = emptySet(),
    /** When each uninvited offer was shown (epoch ms), for the weekly limit and the 30-day cap. */
    val paywallUninvitedShownAt: List<Long> = emptyList(),
    /** Uninvited offers are paused until this time (epoch ms) after three dismissals in a row. Zero means not paused. */
    val paywallPausedUntil: Long = 0,
    /** The last usage warning shown ("<period end>:<level>"), so each level is shown once a period. */
    val usageWarned: String? = null,
    /** The end (epoch ms) of the free trial whose in-app card the person kept on "Keep Pro"; 0 when none. */
    val trialCardDismissedFor: Long = 0,
    /** The home guide's Internet-mode chip was closed for good (until the allowance nears its limit). */
    val phoneAiChipHidden: Boolean = false,
    /** The period tag ("<period end>") the near-limit card was closed in. */
    val phoneAiNearLimitSeen: String? = null,
    /** The period tag the "allowance used up, phone took over" notice was OK'd in. */
    val phoneAiSwitchedSeen: String? = null,
    /** The takeover card is a small chip until this time (epoch ms), after "Later". */
    val phoneAiTakeoverShrunkUntil: Long = 0L
)

enum class HomeHeroDisplayMode {
    DAILY_SCRIPTURE,
    DAILY_QUOTE,
    STATS
}

class UserPreferencesManager(private val context: Context) {
    /** Every setting, for a backup (docs/PRD_M0.md §4.3). */
    suspend fun exportAll(): Map<String, Any?> = context.dataStore.data.first().asMap().mapKeys { it.key.name }

    /** Replaces every setting with [values] from a backup. Unknown value types are skipped. */
    suspend fun importAll(values: Map<String, Any>) {
        context.dataStore.edit { prefs ->
            prefs.clear()
            values.forEach { (name, value) ->
                @Suppress("UNCHECKED_CAST")
                when (value) {
                    is Boolean -> prefs[androidx.datastore.preferences.core.booleanPreferencesKey(name)] = value
                    is Int -> prefs[androidx.datastore.preferences.core.intPreferencesKey(name)] = value
                    is Long -> prefs[androidx.datastore.preferences.core.longPreferencesKey(name)] = value
                    is Float -> prefs[androidx.datastore.preferences.core.floatPreferencesKey(name)] = value
                    is Double -> prefs[androidx.datastore.preferences.core.doublePreferencesKey(name)] = value
                    is String -> prefs[androidx.datastore.preferences.core.stringPreferencesKey(name)] = value
                    is Set<*> -> prefs[androidx.datastore.preferences.core.stringSetPreferencesKey(name)] = value as Set<String>
                }
            }
        }
    }

    private val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    private val SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
    private val AI_RESPONSE_LANGUAGE = stringPreferencesKey("ai_response_language")
    private val SUMMARY_LANGUAGE = stringPreferencesKey("summary_language")
    private val TRANSLATION_TARGET_LANGUAGE = stringPreferencesKey("translation_target_language")
    private val AUTO_DETECT_LANGUAGE = booleanPreferencesKey("auto_detect_language")
    private val APP_LANGUAGE = stringPreferencesKey("app_language")
    private val SELECTED_ASR_MODEL = stringPreferencesKey("selected_asr_model")
    private val SELECTED_LLM_MODEL = stringPreferencesKey("selected_llm_model")
    private val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
    private val WIFI_ONLY_DOWNLOAD = booleanPreferencesKey("wifi_only_download")
    private val AUDIO_SAMPLE_RATE = intPreferencesKey("audio_sample_rate")
    private val AUTO_STOP_MINUTES = intPreferencesKey("auto_stop_minutes")
    private val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
    private val THEME_MODE = stringPreferencesKey("theme_mode")
    private val APPEARANCE = stringPreferencesKey("appearance")
    private val CLEAN_FILLER_WORDS = booleanPreferencesKey("clean_filler_words")
    private val TRANSCRIPT_CLEANUP_MODE = stringPreferencesKey("transcript_cleanup_mode")
    private val NOTE_POLISH_MODE = stringPreferencesKey("note_polish_mode")
    private val DIARIZATION_STRATEGY = stringPreferencesKey("diarization_strategy")
    private val PROCESSING_PROFILE = stringPreferencesKey("processing_profile")
    private val USER_NAME = stringPreferencesKey("user_name")
    private val LAST_RECORDING_TYPE = stringPreferencesKey("last_recording_type")
    private val BIBLE_VERSION_ID = intPreferencesKey("bible_version_id")
    private val FAITH_LOCK = booleanPreferencesKey("faith_lock")
    private val APP_LOCK = booleanPreferencesKey("app_lock")
    private val JOURNAL_LOCK = booleanPreferencesKey("journal_lock")
    private val CALENDAR_ENABLED = booleanPreferencesKey("calendar_enabled")
    private val CALENDAR_PROMPT_DISMISSED = booleanPreferencesKey("calendar_prompt_dismissed")
    private val SPACES = stringSetPreferencesKey("identity_spaces")
    private val LOOK = stringPreferencesKey("identity_look")
    private val AVATAR_PATH = stringPreferencesKey("identity_avatar")
    private val TIMELINE_LAYERS = stringSetPreferencesKey("timeline_layers")
    private val CARD_STYLE = stringPreferencesKey("identity_card_style")
    private val TIMELINE_VIEW = stringPreferencesKey("timeline_view")
    private val SETUP_SNOOZED_UNTIL = androidx.datastore.preferences.core.longPreferencesKey("setup_snoozed_until")
    private val TOUR_COMPLETED = booleanPreferencesKey("tour_completed")
    private val GETTING_STARTED_DISMISSED = booleanPreferencesKey("getting_started_dismissed")
    private val HOME_HERO_DISPLAY_MODE = stringPreferencesKey("home_hero_display_mode")
    private val ONBOARDING_VERSION = intPreferencesKey("onboarding_version")
    private val ONBOARDING_STEP = stringPreferencesKey("onboarding_step")
    private val ONBOARDING_ENTRY = stringPreferencesKey("onboarding_entry")
    private val ONBOARDING_GOALS = stringSetPreferencesKey("onboarding_goals")
    private val ONBOARDING_OUTCOMES = stringSetPreferencesKey("onboarding_outcomes")
    private val SAMPLE_VIEWED = booleanPreferencesKey("sample_viewed")
    private val PAYWALL_LAST_SHOWN = androidx.datastore.preferences.core.longPreferencesKey("paywall_last_shown_at")
    private val PAYWALL_DISMISSALS = intPreferencesKey("paywall_dismissals")
    private val FIRST_RESULT_OFFER_SHOWN = booleanPreferencesKey("first_result_offer_shown")
    private val PAYWALL_ONCE_SHOWN = stringSetPreferencesKey("paywall_once_shown")
    private val PAYWALL_UNINVITED_SHOWN = stringSetPreferencesKey("paywall_uninvited_shown_at")
    private val PAYWALL_PAUSED_UNTIL = androidx.datastore.preferences.core.longPreferencesKey("paywall_paused_until")
    private val USAGE_WARNED = stringPreferencesKey("usage_warned")
    private val TRIAL_CARD_DISMISSED_FOR = longPreferencesKey("trial_card_dismissed_for")
    private val PHONE_AI_CHIP_HIDDEN = booleanPreferencesKey("phone_ai_chip_hidden")
    private val PHONE_AI_NEAR_LIMIT_SEEN = stringPreferencesKey("phone_ai_near_limit_seen")
    private val PHONE_AI_SWITCHED_SEEN = stringPreferencesKey("phone_ai_switched_seen")
    private val PHONE_AI_TAKEOVER_SHRUNK_UNTIL = androidx.datastore.preferences.core.longPreferencesKey("phone_ai_takeover_shrunk_until")
    private val WORK_SETTINGS = stringPreferencesKey("work_settings")
    private val PULSE_SEEN_AT = androidx.datastore.preferences.core.longPreferencesKey("pulse_seen_at")

    /** When the Work Pulse was last on screen long enough to be read; "what changed" is measured from it. */
    val pulseSeenAt: Flow<Long?> = context.dataStore.data.map { it[PULSE_SEEN_AT] }

    suspend fun setPulseSeenAt(epochMs: Long) {
        context.dataStore.edit { it[PULSE_SEEN_AT] = epochMs }
    }

    /** Work profile, words, rhythm, outputs and privacy (docs/PLAN_PROFESSIONAL.md §8). */
    val workSettings: Flow<com.craftflowtechnologies.meetingmind.core.work.WorkSettings> =
        context.dataStore.data.map { com.craftflowtechnologies.meetingmind.core.work.WorkSettings.fromJson(it[WORK_SETTINGS]) }

    suspend fun setWorkSettings(settings: com.craftflowtechnologies.meetingmind.core.work.WorkSettings) {
        context.dataStore.edit { it[WORK_SETTINGS] = settings.toJson() }
        syncWorkRhythm(settings)
    }

    suspend fun updateWorkSettings(change: (com.craftflowtechnologies.meetingmind.core.work.WorkSettings) -> com.craftflowtechnologies.meetingmind.core.work.WorkSettings) {
        var updated = com.craftflowtechnologies.meetingmind.core.work.WorkSettings()
        context.dataStore.edit {
            updated = change(com.craftflowtechnologies.meetingmind.core.work.WorkSettings.fromJson(it[WORK_SETTINGS]))
            it[WORK_SETTINGS] = updated.toJson()
        }
        syncWorkRhythm(updated)
    }

    /** Whether the person uses the Work space at all: the Work nudges only ever run for them. */
    suspend fun usesWork(): Boolean =
        com.craftflowtechnologies.meetingmind.core.identity.AppIdentity.parseSpaces(context.dataStore.data.first()[SPACES])
            .contains(com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.WORK)

    /** Sets the Work nudges (morning, Prep, weekly review) to the settings just kept. */
    suspend fun syncWorkRhythm(settings: com.craftflowtechnologies.meetingmind.core.work.WorkSettings) {
        runCatching { com.craftflowtechnologies.meetingmind.core.work.WorkRhythmScheduler.sync(context, settings, usesWork()) }
    }

    private val DEVOTIONAL_PROFILE = stringPreferencesKey("devotional_profile")

    /** How the person wants their daily devotional (PLAN_V2 F2). */
    val devotionalProfile: Flow<com.craftflowtechnologies.meetingmind.core.devotional.DevotionalProfile> =
        context.dataStore.data.map { com.craftflowtechnologies.meetingmind.core.devotional.DevotionalProfile.fromJson(it[DEVOTIONAL_PROFILE]) }

    private val DEVOTIONAL_TIP_DISMISSED = booleanPreferencesKey("devotional_tip_dismissed")

    /** Whether the one-time "you can write one with AI" tip on the devotional page has been dismissed. Once true, never shown again. */
    val devotionalTipDismissed: Flow<Boolean> = context.dataStore.data.map { it[DEVOTIONAL_TIP_DISMISSED] ?: false }

    suspend fun dismissDevotionalTip() {
        context.dataStore.edit { it[DEVOTIONAL_TIP_DISMISSED] = true }
    }

    private val FAITH_REMINDERS = stringPreferencesKey("faith_reminders")

    /** Prayer, reading, evening and meeting reminders (PLAN_V2 F6). */
    val reminderSettings: Flow<com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings> =
        context.dataStore.data.map { com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings.fromJson(it[FAITH_REMINDERS]) }

    suspend fun setReminderSettings(settings: com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings) {
        context.dataStore.edit { it[FAITH_REMINDERS] = settings.toJson() }
        com.craftflowtechnologies.meetingmind.core.faith.ReminderScheduler.sync(context, settings)
    }

    suspend fun setDevotionalProfile(profile: com.craftflowtechnologies.meetingmind.core.devotional.DevotionalProfile) {
        context.dataStore.edit { it[DEVOTIONAL_PROFILE] = profile.toJson() }
    }

    val preferencesFlow: Flow<AppPreferencesState> = context.dataStore.data.map { prefs ->
        // Every on-device AI stage follows the person's chosen model, not only the summary.
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.userSelectedModelId = prefs[SELECTED_LLM_MODEL]
        AppPreferencesState(
            onboardingCompleted = prefs[ONBOARDING_COMPLETED] ?: false,
            selectedAsrModelId = prefs[SELECTED_ASR_MODEL] ?: ModelCatalog.parakeetTdtV3Int8.id,
            selectedLlmModelId = prefs[SELECTED_LLM_MODEL] ?: ModelCatalog.qwen25_1_5bInstruct.id,
            batterySaverMode = prefs[BATTERY_SAVER] ?: false,
            wifiOnlyDownload = prefs[WIFI_ONLY_DOWNLOAD] ?: false,
            audioQualitySampleRate = prefs[AUDIO_SAMPLE_RATE] ?: 16000,
            autoStopSilenceMinutes = prefs[AUTO_STOP_MINUTES] ?: 15,
            cloudSyncEnabled = prefs[CLOUD_SYNC_ENABLED] ?: false,
            themeMode = prefs[THEME_MODE] ?: "DARK",
            selectedLanguage = prefs[SELECTED_LANGUAGE] ?: com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
            aiResponseLanguage = prefs[AI_RESPONSE_LANGUAGE] ?: com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
            summaryLanguage = prefs[SUMMARY_LANGUAGE] ?: com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
            translationTargetLanguage = prefs[TRANSLATION_TARGET_LANGUAGE] ?: com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH,
            autoDetectLanguage = prefs[AUTO_DETECT_LANGUAGE] ?: false,
            appLanguage = prefs[APP_LANGUAGE],
            appearance = com.craftflowtechnologies.meetingmind.ui.theme.Appearance.decode(prefs[APPEARANCE], existingInstall = prefs[ONBOARDING_COMPLETED] == true),
            cleanFillerWords = prefs[CLEAN_FILLER_WORDS] ?: true,
            // A stored value from a future/renamed enum constant falls back to the current default
            // rather than crashing — the same defensive parse pattern already used throughout this
            // codebase for RecordingType/MeetingStatus.
            transcriptCleanupMode = prefs[TRANSCRIPT_CLEANUP_MODE]?.let {
                runCatching { TranscriptCleanupMode.valueOf(it) }.getOrNull()
            } ?: DEFAULT_TRANSCRIPT_CLEANUP_MODE,
            notePolishMode = prefs[NOTE_POLISH_MODE]?.let {
                runCatching { NotePolishMode.valueOf(it) }.getOrNull()
            } ?: DEFAULT_NOTE_POLISH_MODE,
            diarizationStrategy = prefs[DIARIZATION_STRATEGY]?.let {
                runCatching { DiarizationStrategy.valueOf(it) }.getOrNull()
            } ?: DiarizationStrategy.AUTO,
            // Same defensive parse, and it matters more here than anywhere else: an unreadable
            // value resolves to OFFLINE, so a corrupted preference can never silently start
            // uploading recordings.
            processingProfile = com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile.fromNameOrDefault(prefs[PROCESSING_PROFILE]),
            userName = prefs[USER_NAME],
            lastRecordingType = prefs[LAST_RECORDING_TYPE]?.let {
                runCatching { com.craftflowtechnologies.meetingmind.core.model.RecordingType.valueOf(it) }.getOrNull()
            } ?: com.craftflowtechnologies.meetingmind.core.model.RecordingType.MEETING,
            bibleVersionId = prefs[BIBLE_VERSION_ID]?.takeIf { it < 0 } ?: com.craftflowtechnologies.meetingmind.core.scripture.BibleVersions.DEFAULT_ID,
            faithLockEnabled = prefs[FAITH_LOCK] ?: false,
            appLockEnabled = prefs[APP_LOCK] ?: false,
            journalLockEnabled = prefs[JOURNAL_LOCK] ?: false,
            calendarEnabled = prefs[CALENDAR_ENABLED] ?: false,
            calendarPromptDismissed = prefs[CALENDAR_PROMPT_DISMISSED] ?: false,
            identity = com.craftflowtechnologies.meetingmind.core.identity.AppIdentity(
                spaces = com.craftflowtechnologies.meetingmind.core.identity.AppIdentity.parseSpaces(prefs[SPACES]),
                look = prefs[LOOK]?.let { runCatching { com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel.valueOf(it) }.getOrNull() }
                    ?: com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel.PROFESSIONAL,
                displayName = prefs[USER_NAME],
                avatarPath = prefs[AVATAR_PATH],
                cardStyle = prefs[CARD_STYLE]?.let { runCatching { com.craftflowtechnologies.meetingmind.core.identity.CardStyle.valueOf(it) }.getOrNull() }
                    ?: com.craftflowtechnologies.meetingmind.core.identity.CardStyle.CLASSIC
            ),
            timelineLayers = prefs[TIMELINE_LAYERS],
            timelineView = prefs[TIMELINE_VIEW] ?: "AGENDA",
            setupSnoozedUntil = prefs[SETUP_SNOOZED_UNTIL] ?: 0L,
            tourCompleted = prefs[TOUR_COMPLETED] ?: false,
            gettingStartedDismissed = prefs[GETTING_STARTED_DISMISSED] ?: false,
            homeHeroDisplayMode = prefs[HOME_HERO_DISPLAY_MODE]?.let {
                runCatching { HomeHeroDisplayMode.valueOf(it) }.getOrNull()
            } ?: HomeHeroDisplayMode.DAILY_SCRIPTURE,
            onboardingVersion = prefs[ONBOARDING_VERSION] ?: 0,
            onboardingStep = prefs[ONBOARDING_STEP],
            onboardingEntryRoute = prefs[ONBOARDING_ENTRY],
            onboardingGoals = prefs[ONBOARDING_GOALS] ?: emptySet(),
            onboardingOutcomes = prefs[ONBOARDING_OUTCOMES] ?: emptySet(),
            sampleViewed = prefs[SAMPLE_VIEWED] ?: false,
            paywallLastShownAt = prefs[PAYWALL_LAST_SHOWN] ?: 0L,
            paywallDismissals = prefs[PAYWALL_DISMISSALS] ?: 0,
            firstResultOfferShown = prefs[FIRST_RESULT_OFFER_SHOWN] ?: false,
            paywallOnceShown = prefs[PAYWALL_ONCE_SHOWN] ?: emptySet(),
            paywallUninvitedShownAt = (prefs[PAYWALL_UNINVITED_SHOWN] ?: emptySet()).mapNotNull { it.toLongOrNull() }.sorted(),
            paywallPausedUntil = prefs[PAYWALL_PAUSED_UNTIL] ?: 0L,
            usageWarned = prefs[USAGE_WARNED],
            trialCardDismissedFor = prefs[TRIAL_CARD_DISMISSED_FOR] ?: 0L,
            phoneAiChipHidden = prefs[PHONE_AI_CHIP_HIDDEN] ?: false,
            phoneAiNearLimitSeen = prefs[PHONE_AI_NEAR_LIMIT_SEEN],
            phoneAiSwitchedSeen = prefs[PHONE_AI_SWITCHED_SEEN],
            phoneAiTakeoverShrunkUntil = prefs[PHONE_AI_TAKEOVER_SHRUNK_UNTIL] ?: 0L
        )
    }

    /** Saves where onboarding is up to, so a process death resumes it instead of restarting. */
    suspend fun saveOnboardingProgress(version: Int, step: String, entryRoute: String?, goals: Set<String>, outcomes: Set<String>) {
        context.dataStore.edit {
            it[ONBOARDING_VERSION] = version
            it[ONBOARDING_STEP] = step
            if (entryRoute == null) it.remove(ONBOARDING_ENTRY) else it[ONBOARDING_ENTRY] = entryRoute
            it[ONBOARDING_GOALS] = goals
            it[ONBOARDING_OUTCOMES] = outcomes
        }
    }

    /**
     * An offer for [trigger] was put in front of the person at [nowMs]. Uninvited triggers are also added to the
     * history the caps read, and once-ever triggers are marked used. Use [PaywallGate.markShown] rather than this.
     */
    suspend fun markPaywallShown(nowMs: Long, trigger: com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger) {
        context.dataStore.edit {
            it[PAYWALL_LAST_SHOWN] = nowMs
            if (trigger == com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger.FIRST_RESULT) it[FIRST_RESULT_OFFER_SHOWN] = true
            if (trigger in com.craftflowtechnologies.meetingmind.core.billing.PaywallPolicy.ONCE_EVER) {
                it[PAYWALL_ONCE_SHOWN] = (it[PAYWALL_ONCE_SHOWN] ?: emptySet()) + trigger.name
            }
            if (trigger.uninvited) {
                it[PAYWALL_UNINVITED_SHOWN] = (it[PAYWALL_UNINVITED_SHOWN] ?: emptySet()) + nowMs.toString()
            }
        }
    }

    /** "Keep Pro" on the trial card: that trial's card stays hidden (a later trial shows its own card). */
    suspend fun dismissTrialCard(trialEndsAtMs: Long) {
        context.dataStore.edit { it[TRIAL_CARD_DISMISSED_FOR] = trialEndsAtMs }
    }

    suspend fun markUsageWarned(tag: String) {
        context.dataStore.edit { it[USAGE_WARNED] = tag }
    }

    /** The home guide's chip: closed for good (true), or back (false). */
    suspend fun setPhoneAiChipHidden(hidden: Boolean) {
        context.dataStore.edit { it[PHONE_AI_CHIP_HIDDEN] = hidden }
    }

    /** "Later" on the near-limit card, for this period tag. */
    suspend fun setPhoneAiNearLimitSeen(tag: String) {
        context.dataStore.edit { it[PHONE_AI_NEAR_LIMIT_SEEN] = tag }
    }

    /** OK on the switched notice, for this period tag. */
    suspend fun setPhoneAiSwitchedSeen(tag: String) {
        context.dataStore.edit { it[PHONE_AI_SWITCHED_SEEN] = tag }
    }

    /** "Later" on the takeover: it shrinks to the chip until this time. */
    suspend fun setPhoneAiTakeoverShrunkUntil(epochMs: Long) {
        context.dataStore.edit { it[PHONE_AI_TAKEOVER_SHRUNK_UNTIL] = epochMs }
    }

    /**
     * An offer was closed without buying. Dismissals count in a row; the third pauses uninvited offers for
     * [com.craftflowtechnologies.meetingmind.core.billing.PaywallPolicy.PAUSE_MS] and starts the count again.
     */
    suspend fun recordPaywallDismissed(nowMs: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            val outcome = com.craftflowtechnologies.meetingmind.core.billing.PaywallPolicy.afterDismissal(it[PAYWALL_DISMISSALS] ?: 0, nowMs)
            it[PAYWALL_DISMISSALS] = outcome.consecutive
            outcome.pausedUntilMs?.let { until -> it[PAYWALL_PAUSED_UNTIL] = until }
        }
    }

    /** The person opened an offer and tapped buy, or bought: dismissals in a row and any pause are cleared. */
    suspend fun markPaywallEngaged() {
        context.dataStore.edit {
            it[PAYWALL_DISMISSALS] = 0
            it.remove(PAYWALL_PAUSED_UNTIL)
        }
    }

    suspend fun setSampleViewed(viewed: Boolean) {
        context.dataStore.edit { it[SAMPLE_VIEWED] = viewed }
    }

    suspend fun setBibleVersionId(id: Int) {
        context.dataStore.edit { it[BIBLE_VERSION_ID] = id }
    }

    suspend fun setSpaces(spaces: Set<com.craftflowtechnologies.meetingmind.core.model.NotebookSpace>) {
        context.dataStore.edit { it[SPACES] = spaces.ifEmpty { com.craftflowtechnologies.meetingmind.core.identity.AppIdentity.DEFAULT_SPACES }.map { s -> s.name }.toSet() }
    }

    suspend fun setLook(look: com.craftflowtechnologies.meetingmind.core.identity.LookAndFeel) {
        context.dataStore.edit { it[LOOK] = look.name }
    }

    suspend fun setCardStyle(style: com.craftflowtechnologies.meetingmind.core.identity.CardStyle) {
        context.dataStore.edit { it[CARD_STYLE] = style.name }
    }

    suspend fun setAvatarPath(path: String?) {
        context.dataStore.edit { if (path == null) it.remove(AVATAR_PATH) else it[AVATAR_PATH] = path }
    }

    suspend fun setTimelineLayers(layers: Set<String>) {
        context.dataStore.edit { it[TIMELINE_LAYERS] = layers }
    }

    suspend fun setTimelineView(view: String) {
        context.dataStore.edit { it[TIMELINE_VIEW] = view }
    }

    suspend fun setCalendarEnabled(enabled: Boolean) {
        context.dataStore.edit { it[CALENDAR_ENABLED] = enabled }
    }

    suspend fun setCalendarPromptDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[CALENDAR_PROMPT_DISMISSED] = dismissed }
    }

    /** Only [com.craftflowtechnologies.meetingmind.core.applock.AppLockSettings] should call this — it verifies the owner first. */
    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[APP_LOCK] = enabled }
    }

    /** Only the journal lock's settings (which verify the owner first) should call this. */
    suspend fun setJournalLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[JOURNAL_LOCK] = enabled }
    }

    suspend fun setFaithLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[FAITH_LOCK] = enabled }
    }

    suspend fun setSetupSnoozedUntil(epochMs: Long) {
        context.dataStore.edit { it[SETUP_SNOOZED_UNTIL] = epochMs }
    }

    suspend fun setGettingStartedDismissed(dismissed: Boolean) {
        context.dataStore.edit { it[GETTING_STARTED_DISMISSED] = dismissed }
    }

    suspend fun setTourCompleted(done: Boolean) {
        context.dataStore.edit { it[TOUR_COMPLETED] = done }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit {
            // A new install settles on the default home (Everyday) now, so a later release can never move it.
            if (completed && it[APPEARANCE] == null) it[APPEARANCE] = com.craftflowtechnologies.meetingmind.ui.theme.Appearance().encode()
            it[ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun setSelectedLanguage(languageCode: String) {
        context.dataStore.edit {
            it[SELECTED_LANGUAGE] = languageCode
            if (com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.isAfricanLanguage(languageCode)) {
                val current = it[SELECTED_ASR_MODEL]
                if (current != ModelCatalog.omnilingualAsr1bInt8.id) {
                    it[SELECTED_ASR_MODEL] = ModelCatalog.omnilingualAsr300mInt8.id
                }
            } else if (com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.isWhisperPreferredLanguage(languageCode)) {
                val current = it[SELECTED_ASR_MODEL]
                if (current != ModelCatalog.whisperLargeV3Int8.id) {
                    it[SELECTED_ASR_MODEL] = ModelCatalog.whisperTurboInt8.id
                }
            }
        }
    }

    suspend fun setAiResponseLanguage(languageCode: String) {
        context.dataStore.edit { it[AI_RESPONSE_LANGUAGE] = languageCode }
    }

    suspend fun setSummaryLanguage(languageCode: String) {
        context.dataStore.edit { it[SUMMARY_LANGUAGE] = languageCode }
    }

    suspend fun setTranslationTargetLanguage(languageCode: String) {
        context.dataStore.edit { it[TRANSLATION_TARGET_LANGUAGE] = languageCode }
    }

    suspend fun setAutoDetectLanguage(enabled: Boolean) {
        context.dataStore.edit { it[AUTO_DETECT_LANGUAGE] = enabled }
    }

    suspend fun setSelectedAsrModel(modelId: String) {
        context.dataStore.edit { it[SELECTED_ASR_MODEL] = modelId }
    }

    suspend fun setSelectedLlmModel(modelId: String) {
        com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmModelResolver.userSelectedModelId = modelId
        context.dataStore.edit { it[SELECTED_LLM_MODEL] = modelId }
    }

    suspend fun setBatterySaverMode(enabled: Boolean) {
        context.dataStore.edit { it[BATTERY_SAVER] = enabled }
    }

    suspend fun setWifiOnlyDownload(wifiOnly: Boolean) {
        context.dataStore.edit { it[WIFI_ONLY_DOWNLOAD] = wifiOnly }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setAppearance(a: com.craftflowtechnologies.meetingmind.ui.theme.Appearance) {
        context.dataStore.edit { it[APPEARANCE] = a.encode() }
    }

    suspend fun setThemeMode(mode: String) {
        context.dataStore.edit { it[THEME_MODE] = mode }
    }

    suspend fun setCleanFillerWords(enabled: Boolean) {
        context.dataStore.edit { it[CLEAN_FILLER_WORDS] = enabled }
    }

    suspend fun setTranscriptCleanupMode(mode: TranscriptCleanupMode) {
        context.dataStore.edit { it[TRANSCRIPT_CLEANUP_MODE] = mode.name }
    }

    suspend fun setNotePolishMode(mode: NotePolishMode) {
        context.dataStore.edit { it[NOTE_POLISH_MODE] = mode.name }
    }

    suspend fun setLastRecordingType(type: com.craftflowtechnologies.meetingmind.core.model.RecordingType) {
        context.dataStore.edit { it[LAST_RECORDING_TYPE] = type.name }
    }

    suspend fun setProcessingProfile(profile: com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile) {
        context.dataStore.edit { it[PROCESSING_PROFILE] = profile.name }
    }

    suspend fun setDiarizationStrategy(strategy: DiarizationStrategy) {
        context.dataStore.edit { it[DIARIZATION_STRATEGY] = strategy.name }
    }

    /** A blank/whitespace-only [name] clears the stored value rather than persisting an empty
     * string — "typed nothing" and "no name set" are the same state. */
    suspend fun setUserName(name: String) {
        context.dataStore.edit {
            val trimmed = name.trim()
            if (trimmed.isEmpty()) it.remove(USER_NAME) else it[USER_NAME] = trimmed
        }
    }

    suspend fun setHomeHeroDisplayMode(mode: HomeHeroDisplayMode) {
        context.dataStore.edit { it[HOME_HERO_DISPLAY_MODE] = mode.name }
    }

    suspend fun setAppLanguage(tag: String?) {
        context.dataStore.edit {
            val trimmed = tag?.trim()
            if (trimmed.isNullOrEmpty()) it.remove(APP_LANGUAGE) else it[APP_LANGUAGE] = trimmed
        }
    }
}
