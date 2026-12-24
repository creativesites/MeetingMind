package com.craftflowtechnologies.meetingmind.core.circles2

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.faith.SermonNoteBuilder
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalNotes
import com.craftflowtechnologies.meetingmind.core.model.ScriptureOrigin
import com.craftflowtechnologies.meetingmind.core.model.ScriptureRef
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.devotional.DailyDevotional
import com.craftflowtechnologies.meetingmind.core.devotional.Devotional
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalOrigin
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository
import com.craftflowtechnologies.meetingmind.core.devotional.DevotionalVoice
import com.craftflowtechnologies.meetingmind.core.devotional.LocalDay
import com.craftflowtechnologies.meetingmind.core.devotional.META_SHARED_DAY
import com.craftflowtechnologies.meetingmind.core.devotional.META_SHARED_FROM
import com.craftflowtechnologies.meetingmind.core.devotional.META_SHARED_VOICE
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.NoteBlockType
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptCopyOptions
import com.craftflowtechnologies.meetingmind.core.notes.TranscriptText
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.repository.TranscriptRepository
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReferenceParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/** Which kind of share a note makes; null for a note that is never shared (a journal page). */
fun shareKindOf(note: Note): ShareKind? = if (note.metadata[DevotionalNotes.META_DAY] != null) ShareKind.Devotional else when (note.workflow) {
    RecordingType.JOURNAL -> null
    RecordingType.SERMON -> ShareKind.Sermon
    RecordingType.MEETING, RecordingType.INTERVIEW, RecordingType.CLIENT_CALL, RecordingType.ONE_ON_ONE, RecordingType.STANDUP,
    RecordingType.CONSULTATION, RecordingType.CONVERSATION, RecordingType.LECTURE -> ShareKind.Meeting
    RecordingType.PRAYER, RecordingType.PRAYER_REQUEST -> ShareKind.Prayer
    else -> if (note.metadata.keys.any { it.startsWith("journal") }) null else ShareKind.Note
}

/** What the person chose to send with a meeting. The recording itself never leaves the phone. */
data class MeetingParts(val summary: Boolean = true, val actions: Boolean = true, val transcript: Boolean = false)

/** What the person chose to send with a sermon, besides the sermon's own notes. Both are off unless asked for. */
data class SermonParts(val myNotes: Boolean = false, val transcript: Boolean = false)

/** A sermon's sections that are the sharer's own and private: they are never read for sharing. */
private val SERMON_PRIVATE = setOf("my_response", "my_prayer", SermonNoteBuilder.KEY_STATUS)

/** The sermon note's [blocks] as a shared sermon: section by section, leaving out what is private. */
internal fun sharedSermon(title: String, date: Long?, blocks: List<NoteBlock>, parts: SermonParts): SharedThing.Sermon {
    val ordered = blocks.sortedBy { it.position }.filter {
        it.sectionKey !in SERMON_PRIVATE && it.type != NoteBlockType.HEADING_2 && it.type != NoteBlockType.DIVIDER
    }
    fun of(key: String) = ordered.filter { it.sectionKey == key }.map { it.content.text.trim() }.filter { it.isNotEmpty() }
    val main = of("main_scripture")
    val scripture = main.ifEmpty { of(SermonNoteBuilder.KEY_ALL_SCRIPTURE).take(3) }
    val outline = ordered.filter { it.sectionKey == SermonNoteBuilder.KEY_POLISHED }.mapNotNull { b ->
        val text = b.content.text.trim()
        if (text.isEmpty()) return@mapNotNull null
        SharedBlock(
            when (b.type) {
                NoteBlockType.HEADING_1, NoteBlockType.HEADING_3 -> "h"
                NoteBlockType.BULLET, NoteBlockType.NUMBERED, NoteBlockType.CHECKLIST -> "bullet"
                NoteBlockType.QUOTE, NoteBlockType.SCRIPTURE -> "quote"
                else -> "p"
            }, text
        )
    }
    // Anything the person typed outside the sermon's own sections is theirs too: it goes only with their notes.
    val known = setOf("main_scripture", "key_message", "key_points", "quotes", "application", "prayer_points", "reflection_questions", SermonNoteBuilder.KEY_ALL_SCRIPTURE, SermonNoteBuilder.KEY_TRANSCRIPT, SermonNoteBuilder.KEY_POLISHED)
    val mine = if (parts.myNotes) ordered.filter { it.sectionKey !in known && it.type.isText }.map { it.content.text.trim() }.filter { it.isNotEmpty() } else emptyList()
    val transcript = if (parts.transcript) of(SermonNoteBuilder.KEY_TRANSCRIPT).joinToString("\n\n").take(SharePayload.MAX_TRANSCRIPT).ifBlank { null } else null
    return SharedThing.Sermon(
        title = title, date = date, scripture = scripture,
        mainMessage = of("key_message").joinToString(" ").ifBlank { null },
        keyPoints = of("key_points"), quotes = of("quotes"),
        application = of("application").joinToString(" ").ifBlank { null },
        prayerPoints = of("prayer_points"), questions = of("reflection_questions"),
        outline = outline, notes = mine, transcript = transcript
    )
}

/**
 * Turns the app's own things into shared files and back. Builds a [SharedThing] from a devotional or a note, and
 * keeps a [SharedThing] someone shared as the person's own devotional, meeting or note (with Undo: [undo]).
 */
class ShareBridge(private val context: Context) {
    private val db by lazy { MeetMindDatabase.getInstance(context) }
    private val notes by lazy { NoteRepository(context, db) }

    // ---- Out -------------------------------------------------------------------------------------------------

    /** [whole] off sends the heart of it: the passage, the opening line and the reflection, without the rest. */
    suspend fun fromDevotional(daily: DailyDevotional, whole: Boolean, withVoiceSettings: Boolean): SharedThing.Devotional = withContext(Dispatchers.IO) {
        val d = daily.devotional
        val mine = d.origin == DevotionalOrigin.MINE
        val reflection = if (mine) {
            daily.document.blocks.sortedBy { it.position }
                .filter { it.type.isText && it.type != NoteBlockType.HEADING_1 && it.type != NoteBlockType.HEADING_2 && it.type != NoteBlockType.HEADING_3 }
                .map { it.content.text.trim() }.filter { it.isNotEmpty() }
        } else d.reflection
        val voice = if (withVoiceSettings) UserPreferencesManager(context).devotionalProfile.first().voice.let { v ->
            SharedVoice(v.style.name, v.gender.name, v.rate, v.speakPrayer)
        } else null
        SharedThing.Devotional(
            title = d.title,
            day = d.day.iso,
            scripture = d.scripture.map { it.display() },
            keyText = d.keyText,
            reflection = reflection,
            application = if (whole) d.application else emptyList(),
            liveItToday = d.liveItToday.takeIf { whole },
            prayer = d.prayer.takeIf { whole },
            motivation = d.motivation,
            question = d.question.takeIf { whole },
            label = if (mine) "Written by the person who shared it" else d.label,
            origin = d.origin.name,
            voice = voice
        )
    }

    /** The devotional's recording, when it has one this phone made and it is small enough to send. */
    suspend fun recordingOf(daily: DailyDevotional): SharedRecording? = withContext(Dispatchers.IO) {
        val file = DevotionalVoice(context).audioOf(daily) ?: return@withContext null
        val mime = when (file.extension.lowercase()) { "m4a", "mp4" -> "audio/mp4"; "aac" -> "audio/aac"; "ogg" -> "audio/ogg"; else -> return@withContext null }
        if (file.length() > MediaKind.Voice.maxBytes) return@withContext null
        val att = daily.note.metadata[DevotionalVoice.META_AUDIO]?.let { notes.getAttachment(it) }
        SharedRecording(file.readBytes(), mime, att?.durationMs)
    }

    /** Whether the devotional has a recording that could be sent (without reading it). */
    suspend fun hasRecording(daily: DailyDevotional): Boolean = withContext(Dispatchers.IO) {
        DevotionalVoice(context).audioOf(daily)?.let { it.extension.lowercase() in setOf("m4a", "mp4", "aac", "ogg") && it.length() <= MediaKind.Voice.maxBytes } == true
    }

    /** A note as a shared thing. Null for a note that is never shared. Only the words go: no audio, no photos. */
    suspend fun fromNote(noteId: String, parts: MeetingParts = MeetingParts(), sermon: SermonParts = SermonParts()): SharedThing? = withContext(Dispatchers.IO) {
        val doc = notes.getDocument(noteId) ?: return@withContext null
        val note = doc.note
        val kind = shareKindOf(note) ?: return@withContext null
        val title = note.title.ifBlank { note.workflow.displayName }
        val blocks = doc.blocks.sortedBy { it.position }
        // A daily devotional shared from the notes list goes as a devotional, so others can hear it and keep it.
        if (kind == ShareKind.Devotional) {
            val read = DevotionalNotes.read(doc) ?: return@withContext null
            return@withContext fromDevotional(DailyDevotional(note, read, doc), whole = true, withVoiceSettings = true)
        }
        if (kind == ShareKind.Sermon) return@withContext sharedSermon(title, note.eventDate, blocks, sermon)
        if (kind == ShareKind.Meeting) {
            val textBlocks = blocks.filter { it.type.isText && it.type != NoteBlockType.CHECKLIST && it.sectionKey?.contains("transcript") != true }
            val summary = if (parts.summary) textBlocks.map { it.content.text.trim() }.filter { it.isNotEmpty() } else emptyList()
            val actions = if (parts.actions) blocks.filter { it.type == NoteBlockType.CHECKLIST && it.content.text.isNotBlank() }.map { SharedAction(it.content.text.trim(), it.checked) } else emptyList()
            val meetingId = runCatching { notes.observeRecordingIds(noteId).first().firstOrNull() }.getOrNull()
                ?: blocks.firstNotNullOfOrNull { it.payload[NoteBlock.PAYLOAD_MEETING_ID] }
            var minutes: Int? = null
            val transcript = if (meetingId != null) {
                val repo = TranscriptRepository(db)
                val segments = runCatching { repo.getTranscriptDirect(meetingId).segments }.getOrDefault(emptyList())
                minutes = segments.maxOfOrNull { it.endMs }?.let { (it / 60_000L).toInt().coerceAtLeast(1) }
                if (parts.transcript && segments.isNotEmpty()) {
                    val speakers = runCatching { repo.getSpeakersDirect(meetingId) }.getOrDefault(emptyList())
                    TranscriptText.format(segments, speakers, TranscriptCopyOptions(speakers = true)).take(SharePayload.MAX_TRANSCRIPT).ifBlank { null }
                } else null
            } else null
            SharedThing.Meeting(title, note.eventDate, minutes, summary, actions, transcript, lecture = note.workflow == RecordingType.LECTURE)
        } else {
            val shared = blocks.mapNotNull { b ->
                val text = b.content.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                when (b.type) {
                    NoteBlockType.HEADING_1, NoteBlockType.HEADING_2, NoteBlockType.HEADING_3 -> SharedBlock("h", text)
                    NoteBlockType.BULLET, NoteBlockType.NUMBERED -> SharedBlock("bullet", text)
                    NoteBlockType.CHECKLIST -> SharedBlock("todo", text, b.checked)
                    NoteBlockType.QUOTE, NoteBlockType.SCRIPTURE -> SharedBlock("quote", text)
                    NoteBlockType.PARAGRAPH, NoteBlockType.MARKDOWN -> SharedBlock("p", text)
                    else -> null
                }
            }
            SharedThing.Written(kind, title, shared)
        }
    }

    // ---- In --------------------------------------------------------------------------------------------------

    /**
     * Keeps [thing] as the person's own. [from] is "Ruth · Tuesday group". [recording] is the shared recording's
     * bytes, if it came with one. Returns the new note's id, for Undo, or null when it couldn't be saved.
     */
    suspend fun keep(thing: SharedThing, from: String, recording: SharedRecording? = null): String? = withContext(Dispatchers.IO) {
        when (thing) {
            is SharedThing.Devotional -> keepDevotional(thing, from, recording)
            is SharedThing.Sermon -> keepSermon(thing, from)
            is SharedThing.Meeting -> keepMeeting(thing, from)
            is SharedThing.Written -> keepWritten(thing, from)
        }
    }

    /** Takes a kept thing back out: it goes to the Trash, where it can still be found. */
    suspend fun undo(noteId: String) { notes.moveToTrash(noteId) }

    private suspend fun keepDevotional(t: SharedThing.Devotional, from: String, recording: SharedRecording?): String? {
        val origin = runCatching { DevotionalOrigin.valueOf(t.origin.orEmpty()) }.getOrDefault(DevotionalOrigin.CLASSIC)
            .let { if (it == DevotionalOrigin.MINE || it == DevotionalOrigin.CARE) DevotionalOrigin.CLASSIC else it }
        val d = Devotional(
            day = LocalDay(java.time.LocalDate.now().toString()),
            origin = origin,
            title = t.title.ifBlank { "Shared devotional" },
            scripture = t.scripture.mapNotNull { ScriptureReferenceParser.parse(it) },
            keyText = t.keyText,
            reflection = t.reflection,
            application = t.application,
            liveItToday = t.liveItToday,
            prayer = t.prayer,
            motivation = t.motivation,
            question = t.question,
            label = listOfNotNull(t.label.ifBlank { null }, "Shared by $from").joinToString(" · ")
        )
        val extra = buildMap {
            put(META_SHARED_FROM, from)
            put(META_SHARED_DAY, t.day)
            t.voice?.let { v -> put(META_SHARED_VOICE, JSONObject().put("style", v.style).put("gender", v.gender).put("rate", v.rate.toDouble()).put("speakPrayer", v.speakPrayer).toString()) }
        }
        val saved = DevotionalRepository(context, db, notes).importShared(d, extra) ?: return null
        if (recording != null) runCatching {
            val tmp = File(context.cacheDir, "shared_recording_${saved.note.id}").apply { writeBytes(recording.bytes) }
            DevotionalVoice(context, notes).adoptRecording(saved.note.id, d.title, tmp, recording.mime, recording.durationMs, from.substringBefore(" · "))
        }
        return saved.note.id
    }

    private fun block(type: NoteBlockType, text: String, section: String? = null, checked: Boolean = false) =
        NoteBlock(NoteRepository.newId("blk"), "", 0, type, RichText.plain(text), sectionKey = section, checked = checked)

    /**
     * A kept sermon is a sermon note of the person's own, in the same sections as one they recorded, with their own
     * empty notes, response and prayer to fill in. Its passages are indexed like any sermon's.
     */
    private suspend fun keepSermon(t: SharedThing.Sermon, from: String): String {
        val titles = Workflows.template(RecordingType.SERMON).sections.associate { it.key to it.title }
        val blocks = mutableListOf<NoteBlock>()
        val refs = mutableListOf<Pair<String, ScriptureReference>>()
        fun heading(key: String, title: String = titles[key] ?: key) { blocks += block(NoteBlockType.HEADING_2, title, key) }
        fun add(key: String, type: NoteBlockType, text: String, payload: Map<String, String> = emptyMap()) {
            blocks += block(type, text, key).copy(payload = payload)
        }
        add("shared_from", NoteBlockType.PARAGRAPH, "Shared by $from")
        if (t.scripture.isNotEmpty()) {
            heading("main_scripture")
            t.scripture.forEach { line ->
                val ref = ScriptureReferenceParser.parse(line)
                if (ref == null) add("main_scripture", NoteBlockType.PARAGRAPH, line)
                else {
                    val refId = NoteRepository.newId("scripture")
                    add("main_scripture", NoteBlockType.SCRIPTURE, ref.display(), mapOf(NoteBlock.PAYLOAD_SCRIPTURE_REF_ID to refId, "reference" to ref.display()))
                    refs += refId to ref
                }
            }
        }
        t.mainMessage?.let {
            heading("key_message")
            add("key_message", NoteBlockType.CALLOUT, it, mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "KEY_TAKEAWAY", NoteBlock.PAYLOAD_CALLOUT_TITLE to "Main message"))
        }
        if (t.keyPoints.isNotEmpty()) { heading("key_points"); t.keyPoints.forEach { add("key_points", NoteBlockType.NUMBERED, it) } }
        if (t.quotes.isNotEmpty()) { heading("quotes"); t.quotes.forEach { add("quotes", NoteBlockType.QUOTE, it) } }
        t.application?.let {
            heading("application")
            add("application", NoteBlockType.CALLOUT, it, mapOf(NoteBlock.PAYLOAD_CALLOUT_KIND to "APPLICATION", NoteBlock.PAYLOAD_CALLOUT_TITLE to "Application"))
        }
        if (t.prayerPoints.isNotEmpty()) { heading("prayer_points"); t.prayerPoints.forEach { add("prayer_points", NoteBlockType.BULLET, it) } }
        if (t.questions.isNotEmpty()) { heading("reflection_questions"); t.questions.forEach { add("reflection_questions", NoteBlockType.BULLET, it) } }
        if (t.outline.isNotEmpty()) {
            heading(SermonNoteBuilder.KEY_POLISHED, "Outline")
            t.outline.forEach { b ->
                add(SermonNoteBuilder.KEY_POLISHED, when (b.type) { "h" -> NoteBlockType.HEADING_3; "bullet" -> NoteBlockType.BULLET; "quote" -> NoteBlockType.QUOTE; else -> NoteBlockType.PARAGRAPH }, b.text)
            }
        }
        if (t.notes.isNotEmpty()) { heading("shared_notes", "Their notes"); t.notes.forEach { add("shared_notes", NoteBlockType.PARAGRAPH, it) } }
        // Room for the person's own: what stood out, what they will do, what they pray.
        listOf("my_notes" to NoteBlockType.PARAGRAPH, "my_response" to NoteBlockType.CHECKLIST, "my_prayer" to NoteBlockType.PARAGRAPH).forEach { (key, type) ->
            heading(key); add(key, type, "")
        }
        t.transcript?.let { tr ->
            heading(SermonNoteBuilder.KEY_TRANSCRIPT, "Transcript")
            tr.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(SermonNoteBuilder.KEY_TRANSCRIPT, NoteBlockType.PARAGRAPH, it) }
        }
        val saved = notes.createNote(
            workflow = RecordingType.SERMON, title = t.title.ifBlank { "Shared sermon" }, eventDate = t.date,
            metadata = mapOf("sharedFrom" to from), initialBlocks = blocks, useTemplate = false
        )
        val now = System.currentTimeMillis()
        notes.addScriptureRefs(refs.mapNotNull { (refId, ref) ->
            val blockId = blocks.firstOrNull { it.payload[NoteBlock.PAYLOAD_SCRIPTURE_REF_ID] == refId }?.id ?: return@mapNotNull null
            ScriptureRef(refId, saved.id, blockId, ref.usfm, ref.chapter, ref.verseStart, ref.verseEnd, null, ScriptureOrigin.USER, createdAt = now)
        })
        return saved.id
    }

    private suspend fun keepMeeting(t: SharedThing.Meeting, from: String): String {
        val blocks = buildList {
            add(block(NoteBlockType.PARAGRAPH, "Shared by $from"))
            if (t.summary.isNotEmpty()) { add(block(NoteBlockType.HEADING_2, "Summary", "summary")); t.summary.forEach { add(block(NoteBlockType.PARAGRAPH, it, "summary")) } }
            if (t.actions.isNotEmpty()) { add(block(NoteBlockType.HEADING_2, "Actions", "action_items")); t.actions.forEach { add(block(NoteBlockType.CHECKLIST, it.text, "action_items", it.done)) } }
            t.transcript?.let { tr ->
                add(block(NoteBlockType.HEADING_2, "Transcript", "shared_transcript"))
                tr.split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }.forEach { add(block(NoteBlockType.PARAGRAPH, it, "shared_transcript")) }
            }
        }
        return notes.createNote(
            workflow = if (t.lecture) RecordingType.LECTURE else RecordingType.MEETING,
            title = t.title, eventDate = t.date,
            metadata = mapOf("sharedFrom" to from),
            initialBlocks = blocks, useTemplate = false
        ).id
    }

    private suspend fun keepWritten(t: SharedThing.Written, from: String): String {
        val blocks = buildList {
            add(block(NoteBlockType.PARAGRAPH, "Shared by $from"))
            t.verseRef?.let { add(block(NoteBlockType.QUOTE, it)) }
            t.blocks.forEach { b ->
                add(when (b.type) {
                    "h" -> block(NoteBlockType.HEADING_2, b.text)
                    "bullet" -> block(NoteBlockType.BULLET, b.text)
                    "todo" -> block(NoteBlockType.CHECKLIST, b.text, checked = b.checked)
                    "quote" -> block(NoteBlockType.QUOTE, b.text)
                    else -> block(NoteBlockType.PARAGRAPH, b.text)
                })
            }
        }
        val workflow = if (t.kind == ShareKind.Prayer) RecordingType.PRAYER_REQUEST else RecordingType.GENERAL
        return notes.createNote(workflow = workflow, title = t.title, metadata = mapOf("sharedFrom" to from), initialBlocks = blocks, useTemplate = false).id
    }
}
