package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.AttachmentKind
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec.toDomain
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.feature.notes.editor.MediaImporter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

/** What the Plant a seed form hands over. */
data class SeedForm(
    val name: String,
    val details: String,
    val kind: SeedKind,
    val tags: List<String>,
    val link: String?,
    val check: SeedCheck,
    val photo: Uri? = null,
    /** A voice note already recorded into a scratch file. */
    val voice: File? = null
)

/** Seeds with details: planting one, watering it, and what it grows into. */
class SeedViewModel(app: Application) : AndroidViewModel(app) {
    private val db = MeetMindDatabase.getInstance(app)
    private val notes = NoteRepository(app, db)
    private val jar = SeedJarRepository(app, db)
    private val importer = MediaImporter(app, notes)

    val seeds: StateFlow<List<SeedUi>?> = notes.observeNotesForWorkflows(listOf(RecordingType.IDEA))
        .map { list -> list.sortedByDescending { it.createdAt }.map(SeedKeys::ui) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Every tag used so far, most used first, for suggestions. */
    fun knownTags(all: List<SeedUi>): List<String> =
        all.flatMap { it.d.tags }.groupingBy { it.lowercase() }.eachCount().entries.sortedByDescending { it.value }
            .mapNotNull { e -> all.flatMap { it.d.tags }.firstOrNull { it.lowercase() == e.key } }.take(10)

    /** Plants the seed: an idea note with its words, details, photo and voice. Returns its id. */
    suspend fun plant(form: SeedForm, today: LocalDate = LocalDate.now()): String? {
        val name = form.name.trim()
        if (name.isEmpty()) return null
        val details = SeedDetails(kind = form.kind, tags = SeedKeys.cleanTags(form.tags), checkOn = SeedKeys.checkDate(form.check, today), link = form.link?.trim()?.takeIf { it.isNotEmpty() })
        val blocks = form.details.trim().split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }.mapIndexed { i, p ->
            NoteBlock(id = NoteRepository.newId("block"), noteId = "", position = i, type = NoteBlockType.PARAGRAPH, content = RichText.plain(p))
        }
        val note = notes.createNote(workflow = RecordingType.IDEA, title = name, metadata = SeedKeys.write(details), initialBlocks = blocks, useTemplate = false)
        var d = details
        form.photo?.let { uri -> importer.import(note.id, uri)?.let { a -> appendBlock(note.id, a); d = d.copy(photo = a.path) } }
        form.voice?.let { f -> adoptVoice(note.id, f)?.let { a -> appendBlock(note.id, a); d = d.copy(voice = a.path, voiceMs = a.durationMs) } }
        if (d != details) SeedKeys.write(d).forEach { (k, v) -> if (k == SeedKeys.PHOTO || k == SeedKeys.VOICE || k == SeedKeys.VOICE_MS) notes.setMetadata(note.id, k, v) }
        SeedReminders.schedule(getApplication(), note.id, details.checkOn)
        return note.id
    }

    /** Waters a seed: a note, a photo or a voice note, dated now. */
    fun water(seed: SeedUi, text: String?, photo: Uri?, voice: File?) = write {
        val now = System.currentTimeMillis()
        val added = buildList {
            text?.trim()?.takeIf { it.isNotEmpty() }?.let { add(SeedWater(now, text = it)) }
            photo?.let { uri -> importer.import(seed.id, uri)?.let { a -> appendBlock(seed.id, a); add(SeedWater(now, path = a.path, kind = SeedWater.PHOTO)) } }
            voice?.let { f -> adoptVoice(seed.id, f)?.let { a -> appendBlock(seed.id, a); add(SeedWater(now, path = a.path, kind = SeedWater.VOICE, durationMs = a.durationMs)) } }
        }
        if (added.isEmpty()) return@write
        val current = notes.getNote(seed.id)?.metadata?.let(SeedKeys::read) ?: seed.d
        notes.setMetadata(seed.id, SeedKeys.WATERS, SeedKeys.encodeWaters(current.waters + added))
    }

    fun setCheck(seed: SeedUi, check: SeedCheck) = write {
        val on = SeedKeys.checkDate(check, LocalDate.now())
        notes.setMetadata(seed.id, SeedKeys.CHECK, on?.toString().orEmpty())
        SeedReminders.schedule(getApplication(), seed.id, on)
    }

    fun makeTask(id: String) = write { jar.makeTask(id) }

    /** Lets a seed go: archived (it can still be found in archived notes), and its reminder cancelled. */
    fun letGo(id: String) = write {
        notes.archiveNote(id)
        SeedReminders.schedule(getApplication(), id, null)
    }

    /** A scratch file for the voice recorder, moved into the seed's folder once kept. */
    fun scratchVoice(): File = File(getApplication<Application>().cacheDir, "seed_voice_${System.currentTimeMillis()}.m4a")

    private suspend fun adoptVoice(noteId: String, scratch: File): Attachment? {
        if (!scratch.exists() || scratch.length() == 0L) return null
        val (target, _) = importer.newCaptureTarget(noteId, "m4a")
        val moved = runCatching { scratch.copyTo(target, overwrite = true); scratch.delete(); true }.getOrDefault(false)
        if (!moved) return null
        return importer.adopt(noteId, target, "audio/mp4")?.let { notes.addAttachment(it.copy(caption = "Voice note")) }
    }

    private suspend fun appendBlock(noteId: String, a: Attachment) {
        val blocks = db.noteDao().getBlocks(noteId).map { it.toDomain() }
        val type = when (a.kind) { AttachmentKind.IMAGE -> NoteBlockType.IMAGE; AttachmentKind.VIDEO -> NoteBlockType.VIDEO; else -> NoteBlockType.AUDIO }
        notes.saveBlocks(noteId, blocks + NoteBlock(
            id = NoteRepository.newId("block"), noteId = noteId, position = (blocks.maxOfOrNull { it.position } ?: -1) + 1, type = type,
            payload = mapOf(NoteBlock.PAYLOAD_ATTACHMENT_ID to a.id)
        ))
    }

    private fun write(block: suspend () -> Unit) = viewModelScope.launch {
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) {
            android.util.Log.w("SeedViewModel", "A seed change was not saved", e)
        }
    }
}
