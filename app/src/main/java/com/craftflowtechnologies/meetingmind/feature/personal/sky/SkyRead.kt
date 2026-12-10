package com.craftflowtechnologies.meetingmind.feature.personal.sky

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.core.billing.Capability
import com.craftflowtechnologies.meetingmind.core.billing.FeatureGate
import com.craftflowtechnologies.meetingmind.core.billing.TieringMode
import com.craftflowtechnologies.meetingmind.core.billing.TieringModeStore
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.ModelTier
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.first
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile

/**
 * Where Zuri's read is written. [CLOUD] follows the journal: Journal helpers' "Where Zuri thinks" is
 * "Like your notes" and the notes use the internet. Otherwise [ON_DEVICE], with the phone's own
 * model. [NONE] means neither is available (no cloud for this person and no on-device model yet).
 */
enum class SkyRoute { CLOUD, ON_DEVICE, NONE }

/** What Zuri's read came to. */
sealed interface SkyReadOutcome {
    data class Written(val text: String, val cloud: Boolean = false) : SkyReadOutcome

    /** No on-device model is installed: the card offers Setup. */
    data object NoModel : SkyReadOutcome

    /** The model gave nothing usable in time: one honest line. */
    data class Failed(val line: String) : SkyReadOutcome
}

/** Writes Zuri's read across a constellation's reflections. An interface so the sky can be tested without a model. */
interface SkyReader {
    /** Whether [read] can run here, so the card can say so before anything is written. */
    suspend fun route(): SkyRoute

    /** [entries] are already selected and cut by [SkyReadInput]. */
    suspend fun read(name: String, entries: List<String>): SkyReadOutcome
}

/**
 * The only model source for Zuri's read: the on-device model. It has no cloud method at all, so the
 * read cannot send a reflection anywhere else. Returns null when no on-device model is installed.
 */
fun interface LocalSkyModel {
    suspend fun resolve(): LanguageModel?

    /**
     * The resolved model's whole token budget (prompt and reply together), read after [resolve]. The read is cut
     * to fit it: the small on-device model holds about 1,280 tokens, and a longer prompt can crash the engine.
     */
    fun contextTokens(): Int = SkyReadInput.SMALLEST_CONTEXT_TOKENS

    /** Frees the on-device model once a read is done, as the guided sessions do. */
    suspend fun release() {}
}

/** The app's on-device summarisation model, resolved the same way the guided sessions resolve it. */
class DeviceSkyModel(private val context: Context) : LocalSkyModel {
    @Volatile private var tokens = SkyReadInput.SMALLEST_CONTEXT_TOKENS

    override suspend fun resolve(): LanguageModel? {
        val resolved = runCatching {
            val factory = com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
                context = context,
                modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context),
                geminiTransport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(context)
            )
            factory.resolveLocal(ModelCapability.SUMMARIZATION, ModelTier.RECOMMENDED)
        }.getOrNull()
        tokens = resolved?.contextLengthTokens ?: SkyReadInput.SMALLEST_CONTEXT_TOKENS
        com.craftflowtechnologies.meetingmind.core.diagnostics.Breadcrumbs.log("sky", "model: ${resolved?.modelId ?: "none"}, context $tokens")
        return resolved?.languageModel
    }

    override fun contextTokens(): Int = tokens

    override suspend fun release() {
        runCatching { com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager.release() }
    }
}

/**
 * What a paid read may send: at most [MAX_ENTRIES] reflections, each cut to [MAX_CHARS], and all of them together
 * cut to what the on-device model can hold ([fit]).
 */
object SkyReadInput {
    const val MAX_ENTRIES = 12
    const val MAX_CHARS = 1200

    /** The smallest on-device model's whole budget, assumed until the real one is known. */
    const val SMALLEST_CONTEXT_TOKENS = 1280

    /** Kept for the reply, and for the prompt's own instructions. */
    const val REPLY_TOKENS = 300
    const val INSTRUCTION_TOKENS = 220

    /** How many characters of reflections a model with [contextTokens] can take: 2.5 characters a token, cautiously. */
    fun budgetChars(contextTokens: Int): Int =
        ((contextTokens - REPLY_TOKENS - INSTRUCTION_TOKENS).coerceAtLeast(200) * 5) / 2

    /**
     * [texts] (newest first) cut to [budgetChars] in all: whole entries while they fit, then the start of the next,
     * then nothing. At least the start of the newest is always kept.
     */
    fun fit(texts: List<String>, budgetChars: Int): List<String> {
        var left = budgetChars
        val kept = mutableListOf<String>()
        for (t in texts) {
            if (left < MIN_PART_CHARS && kept.isNotEmpty()) break
            val part = t.take(left.coerceAtLeast(MIN_PART_CHARS))
            kept += part
            left -= part.length + ENTRY_OVERHEAD_CHARS
        }
        return kept
    }

    private const val MIN_PART_CHARS = 80
    private const val ENTRY_OVERHEAD_CHARS = 12

    /**
     * The newest reflections first, up to [MAX_ENTRIES], each cut to [MAX_CHARS] characters. With the
     * theme's [name], each reflection's sentences about it come first, so a cut never drops the part
     * the read is about; a mood the person circled leads the entry ("Mood: Heavy.").
     */
    fun select(entries: List<ReflectionEntry>, name: String? = null): List<String> = entries
        .sortedByDescending { it.createdAt }
        .take(MAX_ENTRIES)
        .map { e ->
            val body = name?.let { aboutFirst(e.text, it) } ?: e.text.trim()
            val mood = e.mood?.takeIf(String::isNotBlank)?.let { "Mood: $it. " }.orEmpty()
            (mood + body).take(MAX_CHARS)
        }

    private val SENTENCE_BREAK = Regex("(?<=[.!?])\\s+|\\n+")

    private fun aboutFirst(text: String, name: String): String {
        val key = SkyInsights.keyOf(name)
        val sentences = text.trim().split(SENTENCE_BREAK).map { it.trim() }.filter { it.isNotEmpty() }
        val (about, rest) = sentences.partition { SkyInsights.sentenceAbout(it, key) != null }
        return (about + rest).joinToString(" ")
    }
}

/** The prompt and the reply check. The model writes a short reflection; it never advises. */
object SkyReadPrompt {
    fun prompt(name: String, entries: List<String>): String = buildString {
        append("You are Zuri, a gentle companion. Below are a person's private reflections, written in their own words. ")
        append("They all come back to the theme \"").append(name).append("\".\n")
        append("Write a short reflection of two to four sentences, in plain English. ")
        append("Notice what the entries share, using their own words. Do not give advice, diagnosis or judgement. ")
        append("Do not invent details. Do not use headings, lists or quotation marks. Speak to the person as \"you\". ")
        append("Where an entry starts with a mood, it is the mood they chose for that day.\n\n")
        entries.forEachIndexed { i, text -> append("Entry ${i + 1}: ").append(text).append('\n') }
    }

    /** The reply as text, or null when the model gave nothing usable. */
    fun parse(reply: String): String? =
        com.craftflowtechnologies.meetingmind.core.notes.AiMarkdown.plainReply(reply).removeSurrounding("\"").trim().takeIf { it.isNotEmpty() }
}

/**
 * Who may ask for Zuri's read. The rule is the one Deep Synthesis uses: a paid entitlement that
 * includes it, or the closed-testing build mode.
 */
fun interface SkyAccess {
    fun allowsZuri(): Boolean

    companion object {
        fun allows(canDeepSynthesis: Boolean, mode: TieringMode): Boolean =
            canDeepSynthesis || mode == TieringMode.CLOSED_TESTING

        fun gate(context: Context): SkyAccess = SkyAccess {
            allows(FeatureGate.can(Capability.DEEP_SYNTHESIS), TieringModeStore.current(context))
        }
    }
}

/**
 * Zuri's read on the phone's on-device model only. Reflections are private, so nothing is sent to
 * the cloud. With no on-device model installed, the read says so and offers Setup.
 */
class ModelSkyReader(private val local: LocalSkyModel) : SkyReader {

    override suspend fun route(): SkyRoute = if (local.resolve() != null) SkyRoute.ON_DEVICE else SkyRoute.NONE

    override suspend fun read(name: String, entries: List<String>): SkyReadOutcome {
        val model = local.resolve() ?: return SkyReadOutcome.NoModel
        val fitted = SkyReadInput.fit(entries, SkyReadInput.budgetChars(local.contextTokens()))
        val raw = withTimeoutOrNull(DEVICE_TIMEOUT_MS) {
            runCatching { model.generate(SkyReadPrompt.prompt(name, fitted), maxOutputTokens = SkyReadInput.REPLY_TOKENS) }.getOrNull()
        }
        local.release()
        if (raw !is AiResult.Success) {
            val why = when (raw) {
                null -> "no answer within ${DEVICE_TIMEOUT_MS / 1000} s"
                is AiResult.Failed -> "failed: ${raw.message}"
                else -> raw::class.simpleName ?: "unknown"
            }
            com.craftflowtechnologies.meetingmind.core.diagnostics.Breadcrumbs.log("sky", "read: $why")
        }
        val text = (raw as? AiResult.Success)?.value?.let { SkyReadPrompt.parse(it) }
        return text?.let { SkyReadOutcome.Written(it) } ?: SkyReadOutcome.Failed(FAILED)
    }

    companion object {
        const val DEVICE_TIMEOUT_MS = 90_000L
        const val FAILED = "Zuri couldn't write the read just now. Your reflections are unchanged."
    }
}

/**
 * The cloud model for Zuri's read, or null when the read should stay on the phone. Follows the
 * journal page writer: only when Journal helpers' "Where Zuri thinks" is "Like your notes" and the
 * notes themselves use the internet.
 */
fun interface CloudSkyModel {
    suspend fun resolve(): LanguageModel?
}

class AppCloudSkyModel(private val context: Context) : CloudSkyModel {
    override suspend fun resolve(): LanguageModel? = runCatching {
        if (com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalHelpersStore.read(context).phoneOnly) return null
        val profile = com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context.applicationContext)
            .preferencesFlow.first().processingProfile
        if (profile != ProcessingProfile.INTERNET) return null
        val factory = com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
            context = context,
            modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context),
            geminiTransport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(context)
        )
        factory.resolve(profile, ModelCapability.SYNTHESIS)?.takeIf { it.isCloud }?.languageModel
    }.getOrNull()
}

/** Zuri's read in the cloud, in the app's own process (nothing native runs, so nothing can crash it). */
class CloudSkyReader(private val cloud: CloudSkyModel) : SkyReader {
    override suspend fun route(): SkyRoute = if (cloud.resolve() != null) SkyRoute.CLOUD else SkyRoute.NONE

    override suspend fun read(name: String, entries: List<String>): SkyReadOutcome {
        val model = cloud.resolve() ?: return SkyReadOutcome.NoModel
        val raw = withTimeoutOrNull(CLOUD_TIMEOUT_MS) {
            runCatching { model.generate(SkyReadPrompt.prompt(name, entries), maxOutputTokens = SkyReadInput.REPLY_TOKENS) }.getOrNull()
        }
        val text = (raw as? AiResult.Success)?.value?.let { SkyReadPrompt.parse(it) }
        if (text == null) {
            com.craftflowtechnologies.meetingmind.core.diagnostics.Breadcrumbs.log(
                "sky", "cloud read: ${when (raw) { null -> "no answer in time"; is AiResult.Failed -> "failed: ${raw.message}"; else -> raw::class.simpleName }}"
            )
        }
        return text?.let { SkyReadOutcome.Written(it, cloud = true) } ?: SkyReadOutcome.Failed(ModelSkyReader.FAILED)
    }

    companion object {
        const val CLOUD_TIMEOUT_MS = 60_000L
    }
}
