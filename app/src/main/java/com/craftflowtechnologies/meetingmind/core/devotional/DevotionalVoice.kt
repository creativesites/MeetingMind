package com.craftflowtechnologies.meetingmind.core.devotional

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiInteractions
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.voice.DeviceSpeech
import com.craftflowtechnologies.meetingmind.ai.voice.GeminiSpeech
import com.craftflowtechnologies.meetingmind.ai.voice.Pcm
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechEngine
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechScript
import com.craftflowtechnologies.meetingmind.ai.voice.SpeechSegment
import com.craftflowtechnologies.meetingmind.ai.voice.VoiceSettings
import com.craftflowtechnologies.meetingmind.ai.voice.Wav
import com.craftflowtechnologies.meetingmind.core.audio.AacEncoder
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.AttachmentKind
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.scripture.PassageResult
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureService
import kotlinx.coroutines.flow.first
import java.io.File

/**
 * The preacher (PLAN_V2 F3): reads a devotional aloud and keeps the recording on its note.
 * Gemini's voice when Internet mode is on and a key is set; the phone's own voice otherwise, or
 * if Gemini fails — so "Listen" always works.
 */
class DevotionalVoice(
    private val context: Context,
    private val notes: NoteRepository = NoteRepository(context, MeetMindDatabase.getInstance(context)),
    private val prefs: UserPreferencesManager = UserPreferencesManager(context)
) {
    companion object {
        const val META_AUDIO = "devotionalAudio"
        const val META_AUDIO_VOICE = "devotionalAudioVoice"
        /** Where each section starts in the recording: [com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection.encode]. */
        const val META_AUDIO_MARKS = "devotionalAudioMarks"

        fun playbackId(noteId: String) = "devotional:$noteId"
    }

    /** Engines to try, best first. */
    private suspend fun engines(): List<SpeechEngine> {
        val cloud = prefs.preferencesFlow.first().processingProfile == ProcessingProfile.INTERNET
        val interactions = GeminiInteractions(GeminiCredentialStore(context))
        return listOfNotNull(
            if (cloud && interactions.isConfigured()) GeminiSpeech(interactions) else null,
            DeviceSpeech(context)
        )
    }

    private suspend fun synthesize(segments: List<SpeechSegment>, settings: VoiceSettings, onProgress: (Float) -> Unit): Pair<Pcm, String>? {
        for (engine in engines()) {
            val result = runCatching { engine.synthesize(segments, settings, onProgress) }.getOrNull()
            if (result is AiResult.Success) return result.value to engine.label
        }
        return null
    }

    /**
     * Records section by section, so each section's start is known exactly and a listener can
     * jump to it — or hear only the prayer. One engine reads the whole thing, so the voice never
     * changes mid-way.
     */
    private suspend fun synthesizeSections(segments: List<SpeechSegment>, settings: VoiceSettings, onProgress: (Float) -> Unit): Triple<Pcm, String, List<Pair<com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection, Long>>>? {
        val sections = mutableListOf<Pair<com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection, MutableList<SpeechSegment>>>()
        segments.forEach { s -> if (sections.lastOrNull()?.first == s.kind.section) sections.last().second += s else sections += s.kind.section to mutableListOf(s) }
        for (engine in engines()) {
            val clips = mutableListOf<Pcm>()
            val marks = mutableListOf<Pair<com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection, Long>>()
            var at = 0L
            var ok = true
            for ((i, section) in sections.withIndex()) {
                val result = runCatching { engine.synthesize(section.second, settings) { p -> onProgress((i + p) / sections.size) } }.getOrNull()
                val pcm = (result as? AiResult.Success)?.value
                if (pcm == null) { ok = false; break }
                marks += section.first to at
                clips += pcm
                at += pcm.durationMs
            }
            if (ok) Wav.concat(clips)?.let { return Triple(it, engine.label, marks) }
        }
        return null
    }

    /** Records [daily] aloud and attaches it. Returns the audio file, or null if no voice could read it. */
    suspend fun record(daily: DailyDevotional, onProgress: (Float) -> Unit = {}): File? {
        val profile = prefs.devotionalProfile.first()
        val scripture = ScriptureService(context)
        val verses = daily.devotional.scripture.associateWith { ref ->
            (runCatching { scripture.passage(ref) }.getOrNull() as? PassageResult.Found)?.passage?.text
        }.filterValues { it != null }.mapValues { it.value!! }
        val name = prefs.preferencesFlow.first().identity.displayName?.substringBefore(' ')
        // A devotional kept from a circle is read in the voice its sharer chose, when they sent it.
        val voice = daily.note.metadata[META_SHARED_VOICE]?.let { sharedVoice(it, profile.voice) } ?: profile.voice
        val segments = SpeechScript.build(daily.devotional, verses, voice, name)
        val (pcm, label, marks) = synthesizeSections(segments, voice, onProgress) ?: return null

        // Replace an earlier recording of the same devotional (first: it may share the file name).
        daily.note.metadata[META_AUDIO]?.let { old -> runCatching { notes.deleteAttachment(old) } }
        val dir = File(context.filesDir, "devotional_audio").apply { mkdirs() }
        val m4a = File(dir, "${daily.note.id}.m4a")
        val file = if (AacEncoder.encode(pcm, m4a)) m4a else File(dir, "${daily.note.id}.wav").also { Wav.write(pcm, it) }

        val attachment = notes.addAttachment(
            Attachment(
                id = NoteRepository.newId("att"), noteId = daily.note.id, kind = AttachmentKind.AUDIO, path = file.path,
                mimeType = if (file.extension == "m4a") "audio/mp4" else "audio/wav", sizeBytes = file.length(),
                durationMs = pcm.durationMs, caption = "Listen: ${daily.devotional.title}", createdAt = System.currentTimeMillis()
            )
        )
        val fresh = notes.getNote(daily.note.id) ?: return file
        notes.updateNote(fresh.copy(metadata = fresh.metadata + (META_AUDIO to attachment.id) + (META_AUDIO_VOICE to label) +
            (META_AUDIO_MARKS to com.craftflowtechnologies.meetingmind.ai.voice.VoiceSection.encode(marks))))
        return file
    }

    /**
     * Makes [file] (a recording someone shared with this devotional) its recording, as if it had been made here.
     * The file is moved into the app's devotional audio folder.
     */
    suspend fun adoptRecording(noteId: String, title: String, file: File, mime: String, durationMs: Long?, by: String) {
        val dir = File(context.filesDir, "devotional_audio").apply { mkdirs() }
        val ext = if (mime == "audio/ogg") "ogg" else if (mime == "audio/aac") "aac" else "m4a"
        val target = File(dir, "$noteId.$ext")
        if (!file.renameTo(target)) { file.copyTo(target, overwrite = true); file.delete() }
        val attachment = notes.addAttachment(
            Attachment(
                id = NoteRepository.newId("att"), noteId = noteId, kind = AttachmentKind.AUDIO, path = target.path,
                mimeType = mime, sizeBytes = target.length(), durationMs = durationMs, caption = "Listen: $title", createdAt = System.currentTimeMillis()
            )
        )
        val fresh = notes.getNote(noteId) ?: return
        notes.updateNote(fresh.copy(metadata = fresh.metadata + (META_AUDIO to attachment.id) + (META_AUDIO_VOICE to "Recorded by $by")))
    }

    /**
     * Reads [segments] aloud into [target] in the voice of [settings], without saving anything to the person's
     * devotionals: how something shared in a circle is heard before (or without) keeping it. Null if no voice could.
     */
    suspend fun readToFile(segments: List<SpeechSegment>, settings: VoiceSettings, target: File, onProgress: (Float) -> Unit = {}): File? {
        val (pcm, _) = synthesize(segments, settings, onProgress) ?: return null
        target.parentFile?.mkdirs()
        val part = File(target.path + ".part")
        val encoded = AacEncoder.encode(pcm, part)
        if (!encoded) Wav.write(pcm, part)
        // The name says what is inside: a phone without an AAC encoder gets a .wav beside the .m4a name.
        val out = if (encoded) target else File(target.parentFile, target.nameWithoutExtension + ".wav")
        return if (part.renameTo(out)) out else null
    }

    /** A few seconds in the chosen voice, for the settings sheet's "Hear it". */
    suspend fun preview(settings: VoiceSettings): File? {
        val segments = listOf(SpeechSegment(SpeechSegment.Kind.INTRO, "Grace and peace to you. This is how I'll read your devotional each morning.", 0))
        val (pcm, _) = synthesize(segments, settings) {} ?: return null
        val file = File(context.cacheDir, "voice_preview_${settings.voiceName}_${settings.rate}.wav")
        Wav.write(pcm, file)
        return file
    }

    /** The saved recording of [daily], if there is one and its file still exists. */
    suspend fun audioOf(daily: DailyDevotional): File? {
        val id = daily.note.metadata[META_AUDIO] ?: return null
        return notes.getAttachment(id)?.path?.let(::File)?.takeIf { it.exists() }
    }
}

/** Records a devotional's voice in the background, so leaving the screen doesn't stop it. */
class DevotionalVoiceWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val repo = DevotionalRepository(applicationContext)
        val day = inputData.getString(KEY_DAY)?.let { LocalDay(it) } ?: LocalDay.today()
        val daily = repo.find(day) ?: return Result.failure()
        val file = runCatching {
            DevotionalVoice(applicationContext).record(daily) { setProgressAsync(workDataOf(KEY_PROGRESS to it)) }
        }.getOrNull()
        return if (file != null) Result.success() else if (runAttemptCount < 1) Result.retry() else Result.failure()
    }

    companion object {
        const val KEY_DAY = "day"
        const val KEY_PROGRESS = "progress"
        const val UNIQUE = "devotional-voice"

        fun enqueue(context: Context, day: LocalDay = LocalDay.today()) {
            val request = OneTimeWorkRequestBuilder<DevotionalVoiceWorker>().setInputData(workDataOf(KEY_DAY to day.iso)).build()
            runCatching { WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE, ExistingWorkPolicy.REPLACE, request) }
        }

        fun observe(context: Context) = WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(UNIQUE)
    }
}

/** The reading voice a sharer sent ({"style":…,"gender":…,"rate":…,"speakPrayer":…}); unknown parts keep [base]. */
internal fun sharedVoice(json: String, base: VoiceSettings): VoiceSettings? = runCatching {
    val o = org.json.JSONObject(json)
    base.copy(
        style = runCatching { com.craftflowtechnologies.meetingmind.ai.voice.PreacherStyle.valueOf(o.optString("style")) }.getOrDefault(base.style),
        gender = runCatching { com.craftflowtechnologies.meetingmind.ai.voice.VoiceGender.valueOf(o.optString("gender")) }.getOrDefault(base.gender),
        rate = o.optDouble("rate", base.rate.toDouble()).toFloat().coerceIn(0.8f, 1.2f),
        speakPrayer = o.optBoolean("speakPrayer", base.speakPrayer)
    )
}.getOrNull()
