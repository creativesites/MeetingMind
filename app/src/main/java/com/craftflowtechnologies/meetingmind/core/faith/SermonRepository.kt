package com.craftflowtechnologies.meetingmind.core.faith

import com.craftflowtechnologies.meetingmind.ai.scene.SceneMap
import com.craftflowtechnologies.meetingmind.ai.scene.SemanticActivity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.scripture.BibleBooks
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/** A sermon with its service, ready to show: the entry, its recording and what happened when. */
data class SermonRecord(val entry: SermonEntry, val meetingId: String?, val audioPath: String?, val scenes: SceneMap?)

/** Reads sermons from the notes they already are. Nothing is stored twice. */
class SermonRepository(private val database: MeetMindDatabase) {
    suspend fun all(): List<SermonRecord> = withContext(Dispatchers.IO) {
        database.noteDao().observeByWorkflows(listOf(RecordingType.SERMON.name)).first().map { entity ->
            val note = entity.toDomain()
            // The longest recording is the service; short ones are add-ons.
            val meeting = database.noteDao().getMeetingsForNote(note.id).maxByOrNull { it.durationMs }
            val audio = meeting?.audioFilePath
            val scenes = audio?.let { runCatching { SceneMap.load(File(it)) }.getOrNull() }
            val refs = database.scriptureDao().getForNote(note.id)
            val main = refs.firstOrNull { it.origin == "AI" } ?: refs.firstOrNull()
            val reference = main?.let { BibleBooks.byUsfm(it.bookUsfm)?.let { book -> ScriptureReference(book, it.chapter, it.verseStart, it.verseEnd) } }
            val languages = scenes?.scenes.orEmpty().filter { it.activity == SemanticActivity.SERMON }.flatMap { it.languages }.distinct()
            SermonRecord(
                SermonEntry.of(note, reference = reference?.display().orEmpty(), book = reference?.book?.name.orEmpty(), languages = languages),
                meeting?.id, audio, scenes
            )
        }.sortedByDescending { it.entry.heldAt }
    }
}
