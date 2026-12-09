package com.craftflowtechnologies.meetingmind.ai.companion

import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiTransport
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.llm.LanguageModel
import com.craftflowtechnologies.meetingmind.ai.routing.DefaultAiModelRouter
import com.craftflowtechnologies.meetingmind.core.companion.play.LocalPlay
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayGuard
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayKind
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayLine
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNote
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayNotes
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayOrigin
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayParser
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayPersona
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayReply
import com.craftflowtechnologies.meetingmind.core.companion.play.PlayWho
import kotlin.random.Random

/**
 * Answers one play on the companion's stage (design/home-first-light).
 *
 * The route is the app's usual one: the cloud model when Internet mode is set up and nothing chosen
 * must stay on the phone (the managed proxy meters the plan's allowance as for any other AI call);
 * otherwise the on-device model; otherwise no model at all ([LocalPlay]), which still answers from
 * real notes. A model's answer is shown only if it parses and quotes nothing that isn't in the notes
 * ([PlayGuard]); if not, the no-model answer is given instead. So this never fails and never invents.
 */
class CompanionPlayEngine(
    private val transport: GeminiTransport,
    private val localModel: (suspend () -> LanguageModel?)? = null,
    /** The processing profile is Offline: nothing goes to a cloud model. */
    private val preferLocal: Boolean = false,
    /** True when any chosen note must stay on the phone (a confidential project, Work kept on device). */
    private val keepOnDevice: suspend (List<PlayNote>) -> Boolean = { false },
    /** The faith contract, put before the persona when a chosen note is a faith note. */
    private val faithContract: () -> String = { "" },
    /** Applied to anything said about a faith note. */
    private val faithClean: (String) -> String = { it },
    private val whenLabel: (Long) -> String,
    private val onLocalFinished: (suspend () -> Unit)? = null,
    private val random: Random = Random.Default
) {

    suspend fun play(
        kind: PlayKind, notes: List<PlayNote>, who: PlayWho,
        history: List<PlayLine> = emptyList(), question: String = "", now: Long = System.currentTimeMillis(), since: Long = 0L
    ): PlayReply {
        val chosen = PlayNotes.choose(kind, notes, random, now, since, question)
        val local = { LocalPlay.reply(kind, chosen, notes, who, random, whenLabel, question) }
        // With nothing to read there is nothing for a model to add: the plain answer is the true one.
        if (chosen.isEmpty()) return local()

        val faith = chosen.any { it.faith }
        val system = (if (faith) faithContract().takeIf { it.isNotBlank() }?.let { "$it\n\n" }.orEmpty() else "") + PlayPersona.system(who)
        val prompt = PlayPersona.prompt(kind, chosen, history, question, whenLabel)

        val cloudReady = !preferLocal && runCatching { transport.refreshConfigured() }.getOrDefault(false)
        val mustStay = runCatching { keepOnDevice(chosen) }.getOrDefault(true)

        val (raw, origin) = when {
            cloudReady && !mustStay -> {
                val result = runCatching {
                    transport.execute(
                        GeminiRequest(
                            modelId = DefaultAiModelRouter.GEMINI_INTELLIGENCE_MODEL, systemInstruction = system, prompt = prompt,
                            jsonOutput = true, temperature = 0.9f, timeoutMs = 30_000
                        )
                    )
                }.getOrNull()
                (result as? AiResult.Success)?.value to PlayOrigin.CLOUD
            }
            localModel != null -> {
                val model = runCatching { localModel?.invoke() }.getOrNull()
                val result = model?.let { m -> runCatching { m.generate("$system\n\n$prompt", maxOutputTokens = 320) }.getOrNull() }
                runCatching { onLocalFinished?.invoke() }
                (result as? AiResult.Success)?.value to PlayOrigin.PHONE_MODEL
            }
            else -> null to PlayOrigin.NOTES
        }

        val parsed = raw?.let { PlayParser.parse(it, kind, chosen, origin) }
            ?.let { r -> if (faith) r.copy(text = faithClean(r.text)) else r }
            ?.takeIf { it.text.isNotBlank() && PlayGuard.grounded(it.text, chosen) }
        return parsed ?: local()
    }
}
