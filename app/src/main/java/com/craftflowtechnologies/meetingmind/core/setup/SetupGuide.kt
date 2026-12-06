package com.craftflowtechnologies.meetingmind.core.setup

import android.content.Context
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelDownloadWorker
import com.craftflowtechnologies.meetingmind.core.common.DeviceCapabilityDetector
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart

/**
 * The three things the app needs to work offline, in the words a person would use. People don't
 * know that "Parakeet" hears, a diarization model tells voices apart and a language model writes
 * the summary — they download one LLM and think they're done. So setup is framed as jobs, not
 * model names, and each job says what breaks without it.
 */
enum class SetupPart(val title: String, val job: String, val without: String) {
    HEAR(
        "Hearing", "Turns speech into words.",
        "Without it, recordings stay as audio, with no transcript."
    ),
    SPEAKERS(
        "Who spoke", "Tells voices apart, so notes say who said what.",
        "Without it, everyone in the room is “Speaker 1”."
    ),
    THINK(
        "Thinking", "Writes summaries and to-dos, and answers your questions about recordings.",
        "Without it, you get a transcript but no notes, summary or Ask."
    );

    companion object
}

data class PartStatus(
    val part: SetupPart,
    /** What this job needs on the phone: the installed model(s) doing it, or the suggested ones to fetch. */
    val models: List<AiModelInfo>,
    val installed: Boolean,
    val downloading: Boolean = false,
    /** 0–1 over this part's missing models. */
    val progress: Float = 0f,
    val failed: Boolean = false,
    /** The model that does this job now, when the job is done. Any model counts, not only the suggested one. */
    val inUse: AiModelInfo? = null,
    /** HEAR only: speech models on the phone that can't hear the recording language. */
    val notForLanguage: List<AiModelInfo> = emptyList(),
    /** HEAR only: the recording language, as the app's code ("en", "sna"), when one is set. */
    val language: String? = null
) {
    /** What's still to fetch for this part. */
    val remainingBytes: Long get() = if (installed) 0 else models.sumOf { it.sizeBytes }
    val modelNames: String get() = models.joinToString(" + ") { it.name }

    /** A speech model is on the phone, just not one for this language: it is kept, and one more is suggested. */
    val languageMismatch: Boolean get() = !installed && notForLanguage.isNotEmpty()

    /** The model to suggest when the job isn't done: the main one of [models] (never the small silence helper). */
    val suggested: AiModelInfo? get() = if (installed) null else models.lastOrNull()
}

data class SetupState(
    val parts: List<PartStatus>,
    val profile: ProcessingProfile = ProcessingProfile.OFFLINE,
    val hasGeminiKey: Boolean = false
) {
    fun part(p: SetupPart) = parts.first { it.part == p }
    val offlineReady: Boolean get() = parts.all { it.installed }
    /** Internet mode with a cloud route (the person's key or MeetingMind's own service) does all three jobs. */
    val internetReady: Boolean get() = profile.requiresNetwork && hasGeminiKey

    /**
     * The app can turn speech into text: an installed speech model that hears the recording language
     * (with the voice helper), or Internet mode. The record screen's banner and the un-snoozable home
     * reminder follow this; the quieter home guide ([PhoneAiGuide]) asks for all three jobs.
     */
    val canTranscribe: Boolean get() = part(SetupPart.HEAR).installed || internetReady

    /** What it costs to become able to transcribe offline: the Hearing part only. */
    val essentialBytes: Long get() = part(SetupPart.HEAR).remainingBytes
    val ready: Boolean get() = offlineReady || internetReady
    val downloading: Boolean get() = parts.any { it.downloading }
    val doneCount: Int get() = parts.count { it.installed }
    val remainingBytes: Long get() = parts.sumOf { it.remainingBytes }
    val progress: Float get() = if (parts.isEmpty()) 1f else parts.sumOf { (if (it.installed) 1f else it.progress).toDouble() }.toFloat() / parts.size

    /**
     * The classic mistake: a language model (or two) downloaded, but nothing to hear with. Said
     * plainly, because the app otherwise looks set up and recordings quietly fail.
     */
    val thinkingOnly: Boolean get() = part(SetupPart.THINK).installed && !part(SetupPart.HEAR).installed && !internetReady

    /** The jobs not done yet on this phone, in order. */
    val missing: List<PartStatus> get() = parts.filterNot { it.installed }

    /** "Who spoke and Thinking". */
    val missingTitles: String get() = SetupGuide.joinTitles(missing.map { it.part })

    /** One line for the card. Counts all three jobs: one speech model alone is not "ready". */
    val headline: String get() {
        val hear = part(SetupPart.HEAR)
        return when {
            offlineReady -> "All set on this phone"
            downloading -> "Getting your phone ready… ${(progress * 100).toInt()}%"
            hear.languageMismatch -> "${hear.notForLanguage.first().let { SetupGuide.shortName(it) }} can't hear ${SetupGuide.languageName(hear.language)}"
            else -> "$doneCount of ${parts.size} ready on this phone"
        }
    }

    val detail: String get() {
        val hear = part(SetupPart.HEAR)
        return when {
            offlineReady -> "Recordings become notes on this phone, even in airplane mode."
            downloading -> "It keeps going in the background. You can keep using the app."
            hear.languageMismatch -> "Keep it. Add one that hears ${SetupGuide.languageName(hear.language)} and those recordings become notes too."
            !hear.installed && internetReady -> "Internet mode does the work now. Get ${missingTitles} as a backup for when you're offline or out of minutes."
            !hear.installed -> "Get Hearing so recordings become transcripts, then Who spoke and Thinking for real notes. One of each is enough."
            else -> "Recordings become transcripts. Add $missingTitles for real notes."
        }
    }

    /** Nothing can transcribe: the record screen says so, and the home guide comes back the next day after Later. */
    val needsAttention: Boolean get() = !canTranscribe
}

object SetupGuide {

    /** The language model that suits this phone: see [DeviceCapabilityDetector.recommendedLlmModelId]. */
    fun recommendedThinker(totalRamGb: Float): AiModelInfo =
        ModelCatalog.entries.firstOrNull { it.id == DeviceCapabilityDetector.recommendedLlmModelId(totalRamGb) } ?: ModelCatalog.qwen25_0_5bInstruct

    /** The speech model that suits this phone and [language]: Parakeet, Whisper or Omnilingual. */
    fun recommendedHearer(totalRamGb: Float, language: String? = null): AiModelInfo =
        AsrModelResolver.recommended(AsrModelResolver.ramMbOf(totalRamGb), language)

    fun modelsFor(part: SetupPart, totalRamGb: Float, language: String? = null): List<AiModelInfo> = when (part) {
        SetupPart.HEAR -> listOf(ModelCatalog.sileroVad, recommendedHearer(totalRamGb, language))
        SetupPart.SPEAKERS -> listOf(ModelCatalog.speakerDiarization)
        SetupPart.THINK -> listOf(recommendedThinker(totalRamGb))
    }

    private val thinkers: List<AiModelInfo>
        get() = ModelCatalog.entries.filter { ModelCapability.SUMMARIZATION in it.capability }

    /**
     * HEAR needs the voice-activity helper and *a* speech model that hears the recording language —
     * any of them. With one installed, that one is listed (nothing more to fetch for it); with none,
     * or only ones that can't hear this language, the suggested one for the language is. Processing
     * asks the same resolver, so the page never says Ready for a recording that would stop.
     */
    private fun hearingModels(totalRamGb: Float, language: String?, isInstalled: (String) -> Boolean): List<AiModelInfo> {
        val installed = AsrModelResolver.speechModels.filter { isInstalled(it.id) }.map { it.id }.toSet()
        val ramMb = AsrModelResolver.ramMbOf(totalRamGb)
        val speech = AsrModelResolver.resolve(installed, null, language, ramMb)
            ?: recommendedHearer(totalRamGb, language)
        return listOf(ModelCatalog.sileroVad, speech)
    }

    /**
     * Pure: works out each part from what's installed and what's downloading. THINK counts as done
     * with *any* language model, and HEAR with the helper plus *any* speech model, not just the
     * recommended ones.
     */
    fun compute(
        totalRamGb: Float,
        isInstalled: (String) -> Boolean,
        downloads: Map<String, DownloadProgress> = emptyMap(),
        profile: ProcessingProfile = ProcessingProfile.OFFLINE,
        hasGeminiKey: Boolean = false,
        language: String? = null,
        selectedAsrId: String? = null,
        selectedLlmId: String? = null
    ): SetupState {
        val ramMb = AsrModelResolver.ramMbOf(totalRamGb)
        val speechInstalled = AsrModelResolver.speechModels.filter { isInstalled(it.id) }
        val hearer = AsrModelResolver.resolve(speechInstalled.map { it.id }.toSet(), selectedAsrId, language, ramMb)
        val thinker = thinkers.firstOrNull { it.id == selectedLlmId && isInstalled(it.id) }
            ?: thinkers.filter { isInstalled(it.id) }.maxByOrNull { it.tier.ordinal }
        val lang = AsrModelResolver.normalizeLanguage(language).ifBlank { null }
        val parts = SetupPart.entries.map { part ->
            val models = if (part == SetupPart.HEAR) hearingModels(totalRamGb, language, isInstalled) else modelsFor(part, totalRamGb, language)
            val installed = if (part == SetupPart.THINK) thinkers.any { isInstalled(it.id) } else models.all { isInstalled(it.id) }
            val missing = models.filterNot { isInstalled(it.id) }
            val active = missing.mapNotNull { downloads[it.id] }
            val total = missing.sumOf { it.sizeBytes }.coerceAtLeast(1)
            val done = missing.sumOf { m -> downloads[m.id]?.let { if (it.total > 0) it.done * m.sizeBytes / it.total else 0L } ?: 0L }
            // A thinker (or speech model) downloading that isn't the recommended one still counts as progress here.
            val otherThinker = if (part == SetupPart.THINK && !installed) thinkers.mapNotNull { downloads[it.id] }.firstOrNull { it.running } else null
            val otherHearer = if (part == SetupPart.HEAR && !installed && active.none { it.running }) {
                AsrModelResolver.speechModels.filter { it !in models }.mapNotNull { downloads[it.id] }.firstOrNull { it.running }
            } else null
            PartStatus(
                part, models, installed,
                inUse = if (!installed) null else when (part) {
                    SetupPart.HEAR -> hearer
                    SetupPart.SPEAKERS -> ModelCatalog.speakerDiarization
                    SetupPart.THINK -> thinker
                },
                notForLanguage = if (part == SetupPart.HEAR && hearer == null) speechInstalled else emptyList(),
                language = if (part == SetupPart.HEAR) lang else null,
                downloading = !installed && (active.any { it.running } || otherThinker != null || otherHearer != null),
                progress = if (installed) 1f else otherThinker?.fraction ?: otherHearer?.fraction ?: (done.toFloat() / total).coerceIn(0f, 1f),
                failed = !installed && active.any { it.failed } && active.none { it.running }
            )
        }
        return SetupState(parts, profile, hasGeminiKey)
    }

    /** Live setup state: installed files, running downloads, mode and key. */
    fun observe(context: Context): Flow<SetupState> {
        val app = context.applicationContext
        val ram = DeviceCapabilityDetector.detect(app).totalRamGb
        val storage = LocalModelStorage(app)
        val downloads = runCatching { WorkManager.getInstance(app).getWorkInfosByTagFlow(ModelDownloadWorker.TAG_ALL) }.getOrNull()
            ?.onStart { emit(emptyList()) }?.catch { emit(emptyList()) } ?: flowOf(emptyList())
        // The model table changes when a model is removed (and when one finishes): files on disk have no
        // flow of their own, so this is what makes a removal show at once.
        val inventory = runCatching {
            com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(app).aiModelDao().getAllModels()
        }.getOrNull()?.catch { emit(emptyList()) } ?: flowOf(emptyList())
        return combine(
            downloads,
            UserPreferencesManager(app).preferencesFlow,
            GeminiCredentialStore(app).apiKeyFlow.catch { emit(null) },
            inventory
        ) { infos, prefs, key, _ ->
            // Internet mode works with the person's key or through MeetingMind's own service (the proxy).
            val cloud = key != null || com.craftflowtechnologies.meetingmind.BuildConfig.GEMINI_PROXY_URL.trim().startsWith("https://")
            compute(ram, storage::isInstalled, progressOf(infos), prefs.processingProfile, cloud, prefs.selectedLanguage, prefs.selectedAsrModelId, prefs.selectedLlmModelId)
        }
    }

    fun progressOf(infos: List<WorkInfo>): Map<String, DownloadProgress> = buildMap {
        infos.forEach { info ->
            val id = info.tags.firstOrNull { it.startsWith(ModelDownloadWorker.modelTag("")) }?.removePrefix(ModelDownloadWorker.modelTag("")) ?: return@forEach
            val running = info.state == WorkInfo.State.RUNNING || info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.BLOCKED
            val p = DownloadProgress(
                done = info.progress.getLong(ModelDownloadWorker.KEY_DONE, 0L),
                total = info.progress.getLong(ModelDownloadWorker.KEY_TOTAL, 0L),
                running = running,
                failed = info.state == WorkInfo.State.FAILED
            )
            // Several runs of one model: the live one wins.
            val prev = get(id)
            if (prev == null || (!prev.running && running)) put(id, p)
        }
    }

    /**
     * The parts one tap fetches. Asking for Hearing also brings Who spoke (31 MB), so nobody ends up
     * with every voice as one speaker by accident (founder decision, 2026-12-03).
     */
    fun partsToFetch(parts: Collection<SetupPart>): Set<SetupPart> =
        if (SetupPart.HEAR in parts) parts.toSet() + SetupPart.SPEAKERS else parts.toSet()

    /** Starts every missing piece in one go ("Set up in one tap"). */
    fun downloadMissing(context: Context, state: SetupState, wifiOnly: Boolean, parts: Collection<SetupPart> = SetupPart.entries) {
        val storage = LocalModelStorage(context)
        val wanted = partsToFetch(parts)
        state.parts.filter { it.part in wanted && !it.installed && !it.downloading }.forEach { status ->
            status.models.filterNot { storage.isInstalled(it.id) }.forEach { ModelDownloadWorker.enqueue(context, it.id, wifiOnly) }
        }
    }

    /** "Hearing", "Hearing and Thinking", "Hearing, Who spoke and Thinking". */
    fun joinTitles(parts: List<SetupPart>): String {
        val t = parts.map { it.title }
        return when (t.size) {
            0 -> ""
            1 -> t[0]
            else -> t.dropLast(1).joinToString(", ") + " and " + t.last()
        }
    }

    /** "Shona" for "sna", "English" for blank: the language in a sentence, without its own-language name. */
    fun languageName(code: String?): String {
        val c = AsrModelResolver.normalizeLanguage(code).ifBlank { com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.ENGLISH }
        return com.craftflowtechnologies.meetingmind.ai.asr.SupportedLanguages.displayName(c).substringBefore(" (").substringBefore(" /")
    }

    /** The short name a person sees for a model ("Parakeet", "Qwen 2.5 · 1.5B"). */
    fun shortName(model: AiModelInfo): String = ModelWords.of(model).name

    fun formatBytes(bytes: Long): String = when {
        bytes >= 1_000_000_000L -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1e9)
        bytes >= 1_000_000L -> "${bytes / 1_000_000L} MB"
        else -> "${(bytes / 1000L).coerceAtLeast(1)} KB"
    }
}

data class DownloadProgress(val done: Long, val total: Long, val running: Boolean, val failed: Boolean = false) {
    val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
}
