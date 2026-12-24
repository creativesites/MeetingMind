package com.craftflowtechnologies.meetingmind.core.circles2

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechScript
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechSegment
import com.craftflowtechnologies.meetingmind.ai.voice.VoiceSettings
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.devotional.Devotional
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalVoice
import com.craftflowtechnologies.meetingmind.core.devotional.LocalDay
import com.craftflowtechnologies.meetingmind.core.devotional.sharedVoice
import com.craftflowtechnologies.meetingmind.core.scripture.PassageResult
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Reads a shared devotional or sermon aloud on the receiver's own phone. Only words were shared, so the voice is
 * made here: in the sharer's voice settings when they sent them, otherwise in the listener's. The audio is cached,
 * so the second listen starts at once; nothing is added to the person's devotionals or notes.
 */
class SharedReader(private val context: Context) {

    /** Whether [kind] is something to be listened to. */
    fun reads(kind: ShareKind) = kind == ShareKind.Devotional || kind == ShareKind.Sermon

    /** The listener's voice, changed to the sharer's where they sent their settings. */
    suspend fun voiceFor(thing: SharedThing): VoiceSettings {
        val mine = UserPreferencesManager(context).devotionalProfile.first().voice
        val theirs = (thing as? SharedThing.Devotional)?.voice ?: return mine
        val json = JSONObject().put("style", theirs.style).put("gender", theirs.gender).put("rate", theirs.rate.toDouble()).put("speakPrayer", theirs.speakPrayer)
        return sharedVoice(json.toString(), mine) ?: mine
    }

    /** The audio of [thing], made now or found from before. [path] is the shared file's path, which names the cache. */
    suspend fun audio(thing: SharedThing, path: String, from: String, onProgress: (Float) -> Unit = {}): File? = withContext(Dispatchers.IO) {
        val voice = voiceFor(thing)
        val key = "${path.hashCode().toUInt()}_${voice.voiceName}_${voice.rate}_${voice.speakPrayer}"
        val dir = File(context.cacheDir, "shared_audio")
        val m4a = File(dir, "$key.m4a")
        listOf(m4a, File(dir, "$key.wav")).firstOrNull { it.length() > 0 }?.let { return@withContext it }
        val segments = segments(thing, from, voice)
        if (segments.isEmpty()) return@withContext null
        DevotionalVoice(context).readToFile(segments, voice, m4a, onProgress)
    }

    private suspend fun segments(thing: SharedThing, from: String, voice: VoiceSettings): List<SpeechSegment> {
        val name = UserPreferencesManager(context).preferencesFlow.first().identity.displayName?.substringBefore(' ')
        return when (thing) {
            is SharedThing.Devotional -> {
                val refs = thing.scripture.mapNotNull { ScriptureReferenceParser.parse(it) }
                SpeechScript.build(
                    Devotional(
                        day = LocalDay(thing.day),
                        origin = runCatching { DevotionalOrigin.valueOf(thing.origin.orEmpty()) }.getOrDefault(DevotionalOrigin.CLOUD_AI)
                            // "From a classic devotional" is only true of a classic with a named source.
                            .let { if (it == DevotionalOrigin.CLASSIC) DevotionalOrigin.MINE else it },
                        title = thing.title, scripture = refs, keyText = thing.keyText, reflection = thing.reflection,
                        application = thing.application, liveItToday = thing.liveItToday, prayer = thing.prayer,
                        motivation = thing.motivation, question = thing.question, label = thing.label
                    ),
                    verses(refs), voice, name
                )
            }
            is SharedThing.Sermon -> {
                val refs = thing.scripture.mapNotNull { ScriptureReferenceParser.parse(it) }
                sermonScript(thing, from.substringBefore(" · "), refs, verses(refs), name)
            }
            else -> emptyList()
        }
    }

    private suspend fun verses(refs: List<ScriptureReference>): Map<ScriptureReference, String> {
        val scripture = ScriptureService(context)
        return refs.mapNotNull { ref ->
            val text = (runCatching { scripture.passage(ref) }.getOrNull() as? PassageResult.Found)?.passage?.text
            text?.let { ref to it }
        }.toMap()
    }
}

/**
 * A shared sermon as speech: what it is and who sent it, the passage, then what the preacher said, part by part.
 * Nothing is added in the app's own voice beyond the few words that say which part comes next.
 */
internal fun sermonScript(
    s: SharedThing.Sermon, from: String, refs: List<ScriptureReference>, verseText: Map<ScriptureReference, String>,
    name: String? = null, hour: Int = java.time.LocalTime.now().hour
): List<SpeechSegment> = buildList {
    if (s.isEmpty) return@buildList
    fun say(kind: SpeechSegment.Kind, text: String, pause: Long = 600) { if (text.isNotBlank()) add(SpeechSegment(kind, text, pause)) }
    fun sentence(text: String) = text.trim().let { if (it.isEmpty() || it.last() in ".?!”\"") it else "$it." }
    val hello = SpeechScript.greetingFor(hour) + name?.takeIf { it.isNotBlank() }?.let { ", $it" }.orEmpty()
    say(SpeechSegment.Kind.INTRO, "$hello. This is a sermon $from shared: ${sentence(s.title)}", 800)
    refs.forEach { ref ->
        val text = verseText[ref]
        say(SpeechSegment.Kind.SCRIPTURE, if (text != null) "${SpeechScript.spoken(ref)}. ${SpeechScript.clean(text)}" else "The reading is ${SpeechScript.spoken(ref)}.", 900)
    }
    s.mainMessage?.let { say(SpeechSegment.Kind.REFLECTION, "The main message. ${sentence(it)}", 800) }
    if (s.keyPoints.isNotEmpty()) {
        say(SpeechSegment.Kind.REFLECTION, "The key points.", 500)
        s.keyPoints.forEach { say(SpeechSegment.Kind.REFLECTION, sentence(it)) }
    }
    s.outline.forEach { say(SpeechSegment.Kind.REFLECTION, sentence(it.text), 450) }
    if (s.quotes.isNotEmpty()) {
        say(SpeechSegment.Kind.QUOTE, "Words worth keeping.", 500)
        s.quotes.forEach { say(SpeechSegment.Kind.QUOTE, sentence(it), 800) }
    }
    s.application?.let { say(SpeechSegment.Kind.APPLICATION, "What the preacher asked us to do. ${sentence(it)}", 800) }
    if (s.questions.isNotEmpty()) {
        say(SpeechSegment.Kind.QUESTION, "To think about.", 500)
        s.questions.forEach { say(SpeechSegment.Kind.QUESTION, it, 1500) }
    }
    if (s.prayerPoints.isNotEmpty()) {
        say(SpeechSegment.Kind.PRAYER, "Prayer points.", 700)
        s.prayerPoints.forEach { say(SpeechSegment.Kind.PRAYER, sentence(it), 1200) }
    }
    s.notes.forEach { say(SpeechSegment.Kind.REFLECTION, sentence(it)) }
    say(SpeechSegment.Kind.OUTRO, "That is the end of the sermon notes.", 0)
}
