package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import android.util.Log
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory
import com.craftflowtechnologies.meetingmind.ai.routing.ResolvedLanguageModel
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.ModelTier
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.model.TranscriptSegment
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import java.io.File
import java.time.Instant
import java.time.ZoneId

/**
 * The processing step for a spoken journal page: once the recording is transcribed, the words
 * become a page. Zuri (a model, where the person's helpers allow one) tidies them and finds a
 * title, a mood, the day drawn out and a question for the margin. Without a model, or if it fails,
 * the simple tidy keeps every word. Either way the note holds the whole page, never a snippet.
 */
object JournalPageStep {
    private const val TAG = "JournalPageStep"
    /** Room kept for the reply inside the model's budget, in tokens. */
    private const val REPLY_TOKENS = 1_400
    private const val EXTRAS_REPLY_TOKENS = 300

    suspend fun run(
        context: Context,
        database: MeetMindDatabase,
        factory: LanguageModelFactory,
        meetingId: String,
        segments: List<TranscriptSegment>,
        profile: ProcessingProfile,
        progress: suspend (String, Int) -> Unit = { _, _ -> }
    ) {
        val meeting = database.meetingDao().getMeetingById(meetingId) ?: return
        val noteId = meeting.noteId ?: return
        val notes = NoteRepository(context, database)
        val h = JournalHelpersStore.read(context)
        val ordered = segments.sortedBy { it.startMs }
        val gaps = ordered.mapIndexed { i, s -> if (i == 0) 0L else (s.startMs - ordered[i - 1].endMs).coerceAtLeast(0) }
        val words = ordered.map { (it.cleanedText ?: it.text).trim() }
        val transcript = words.joinToString(" ").trim()
        val tidied = JournalTidy.tidy(words, gaps)

        val written = if (transcript.isEmpty() || !h.anyAi) null else {
            progress("Zuri is writing your page…", 96)
            runCatching { writeWithModel(context, factory, transcript, h, profile) }
                .onFailure { Log.w(TAG, "Zuri could not write the page; keeping the tidied words", it) }
                .getOrNull()
        }
        val page = written?.page?.takeIf { it.isNotBlank() } ?: tidied
        val result = (written ?: WrittenPage(null, page, null, null, null, byZuri = false)).copy(page = page)

        // The page replaces the generic note body; a recording block stays so the audio can be played.
        val keep = database.noteDao().getBlocks(noteId).map { it.toDomain() }
            .filter { it.type == NoteBlockType.RECORDING || it.type == NoteBlockType.AUDIO }
        notes.saveBlocks(noteId, SpokenNote.blocks(page) + keep.mapIndexed { i, b -> b.copy(position = 1_000 + i) })
        val date = Instant.ofEpochMilli(meeting.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
        notes.renameNote(noteId, result.title ?: JournalDates.title(date))
        SpokenNote.metadata(result, meeting.durationMs).forEach { (k, v) -> notes.setMetadata(noteId, k, v) }

        if (!h.keepAudio) runCatching { meeting.audioFilePath?.let { File(it).takeIf(File::exists)?.delete() } }
    }

    private suspend fun writeWithModel(
        context: Context,
        factory: LanguageModelFactory,
        transcript: String,
        h: JournalHelpers,
        profile: ProcessingProfile
    ): WrittenPage? {
        val model: ResolvedLanguageModel = (if (h.phoneOnly) factory.resolveLocal(ModelCapability.SYNTHESIS, ModelTier.RECOMMENDED)
            else factory.resolveWithFallback(profile, ModelCapability.SYNTHESIS)) ?: return null
        // A small on-device model cannot rewrite a long entry in one go: it then gives only the
        // extras, from the start of the entry, and the page keeps the simple tidy.
        val fitsWhole = model.isCloud || estimateTokens(transcript) + 400 + REPLY_TOKENS <= model.contextLengthTokens
        val text = if (fitsWhole) transcript
            else transcript.take(((model.contextLengthTokens - 400 - EXTRAS_REPLY_TOKENS).coerceAtLeast(200) * 5) / 2)
        val prompt = JournalWriterPrompt.prompt(text, h, pageOnly = !fitsWhole)
        val reply = model.languageModel.generate(prompt, maxOutputTokens = if (fitsWhole) REPLY_TOKENS else EXTRAS_REPLY_TOKENS)
        return when (reply) {
            is AiResult.Success -> JournalWriterPrompt.parse(reply.value, h, pageOnly = !fitsWhole, said = text)
            else -> null
        }
    }

    /** About two and a half characters a token, the same rough rule the sky uses. */
    private fun estimateTokens(s: String) = (s.length * 2) / 5
}
