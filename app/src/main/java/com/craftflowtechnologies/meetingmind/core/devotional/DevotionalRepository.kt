package com.craftflowtechnologies.meetingmind.core.devotional

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalAsk
import com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalEngine
import com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalUnavailable
import com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter
import com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalSignals
import com.craftflowtechnologies.meetingmind.ai.devotional.ModelCandidate
import com.craftflowtechnologies.meetingmind.core.biblestudy.JournalMeta
import com.craftflowtechnologies.meetingmind.core.biblestudy.JournalSession
import com.craftflowtechnologies.meetingmind.core.biblestudy.SessionKind
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.model.ModelCapability
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NoteDocument
import com.craftflowtechnologies.meetingmind.core.model.NoteStatus
import com.craftflowtechnologies.meetingmind.core.model.ProcessingProfile
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.repository.NoteCodec
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.scripture.PassageResult
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId

/** The devotional of a day, as its note and what was read back from it. */
/** One saved devotional, as the archive lists it. */
data class ArchiveItem(
    val noteId: String,
    val day: String,
    val title: String,
    val passage: String?,
    val format: DevotionalFormat?,
    val series: String?,
    val favourite: Boolean,
    val evening: Boolean,
    val origin: DevotionalOrigin?,
    val text: String,
    /** What the person wrote under this devotional's question (its journal entry), if anything. */
    val reflection: String? = null,
    /** "Ruth · Tuesday group" when it was kept from a circle. */
    val sharedFrom: String? = null
) {
    val hasReflection: Boolean get() = !reflection.isNullOrBlank()

    /** The first line of the reflection, for the archive row. */
    val reflectionLine: String? get() = reflection?.let { DevotionalJournal.firstLine(it) }

    /** Title, passage, series, format, the devotional's words or the person's own reflection — what the archive's search box matches. */
    fun matches(query: String): Boolean {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return true
        return listOfNotNull(title, passage, series, format?.label, text, reflection).any { it.lowercase().contains(q) }
    }
}

data class DailyDevotional(val note: Note, val devotional: Devotional, val document: NoteDocument) {
    val response: String get() = DevotionalNotes.response(document)
    val feedback: String? get() = note.metadata[DevotionalNotes.META_FEEDBACK]
}

/**
 * Finds, writes and keeps the daily devotional (PLAN_V2 F2). What it knows about the person is
 * gathered here, on the phone; private lines only reach a cloud model with the person's say-so.
 */
private const val META_VARIANT = "devotionalVariant"
const val META_ASKED = "devotionalAsked"
const val META_WRITER = "devotionalWriter"
/** Which plan a plan reading came from, so changing plan only swaps readings of another plan. */
const val META_PLAN = "devotionalPlan"
private const val EARLIER = "-earlier-"
/** The key of a devotional kept from a circle: listed in the archive, never the day's current one. */
private const val SHARED = "-shared-"
const val META_SHARED_FROM = "devotionalSharedFrom"
const val META_SHARED_DAY = "devotionalSharedDay"
/** The sharer's reading voice (VoiceSettings as JSON), used when this phone records it. */
const val META_SHARED_VOICE = "devotionalSharedVoice"

class DevotionalRepository(
    private val context: Context,
    private val database: MeetMindDatabase = MeetMindDatabase.getInstance(context),
    private val notes: NoteRepository = NoteRepository(context, database),
    private val prefs: UserPreferencesManager = UserPreferencesManager(context)
) {
    private val noteDao = database.noteDao()

    val profile: Flow<DevotionalProfile> get() = prefs.devotionalProfile

    suspend fun setProfile(profile: DevotionalProfile) {
        val before = prefs.devotionalProfile.first()
        prefs.setDevotionalProfile(profile)
        // Scheduled only while the Faith space is on (core/navigation/SpaceSchedules.kt).
        DevotionalScheduler.sync(context, com.craftflowtechnologies.meetingmind.core.navigation.SpaceSchedules.devotionalFor(profile, prefs.preferencesFlow.first().identity.spaces))
        // Changing plan keeps the archive; today's plan reading, if that is what is on the page, becomes the new plan's.
        if (profile.source == DevotionalSource.CLASSIC && (before.planId != profile.planId || before.source != DevotionalSource.CLASSIC)) {
            runCatching { switchTodayToPlan(java.time.LocalDate.now(), profile) }
        }
    }

    /**
     * After a change of plan: if today's current devotional is a plan reading, write the new plan's reading for
     * today and set the old one aside (it stays in the archive). Anything else on the page - an AI devotional, the
     * person's own page - is left alone.
     */
    suspend fun switchTodayToPlan(date: LocalDate, profile: DevotionalProfile): DailyDevotional? = writing.withLock {
        withContext(Dispatchers.IO) {
            val current = find(LocalDay.of(date))
            if (current != null && current.devotional.origin != DevotionalOrigin.CLASSIC) return@withContext current
            if (current != null && (current.note.metadata[META_PLAN] ?: DevotionalPlans.DEFAULT_ID) == profile.plan.id) return@withContext current
            val (devotional, reason) = write(date, profile, false, planAsk())
            val saved = save(devotional, profile, false, reason, extra = mapOf(META_VARIANT to "0", META_WRITER to DevotionalWriter.CLASSIC.name))
            if (saved != null && current != null && current.note.id != saved.note.id) setAside(current)
            saved
        }
    }

    private fun planAsk() = DevotionalAsk(writer = DevotionalWriter.CLASSIC)

    private fun pattern(key: String) = "%\"${DevotionalNotes.META_KEY}\":\"$key\"%"

    fun observe(day: LocalDay, evening: Boolean = false): Flow<DailyDevotional?> =
        noteDao.observeByMetadata(pattern(DevotionalNotes.key(day, evening)))
            .map { entity -> entity?.takeIf { it.archivedAt == null }?.let { load(it.id) } }
            .flowOn(Dispatchers.IO)

    /**
     * Every devotional of [day] (morning), oldest first: the day's current one and any the person
     * asked for or set aside. Nothing written for the day is ever thrown away.
     */
    fun observeDay(day: LocalDay): Flow<List<DailyDevotional>> =
        noteDao.observeAllByMetadata("%\"${DevotionalNotes.META_KEY}\":\"${day.iso}%")
            .map { list ->
                list.filter { e -> keyOf(e.metadataJson).let { it == day.iso || it == DevotionalNotes.key(day, true) || it?.startsWith("${day.iso}$EARLIER") == true } }
                    .mapNotNull { load(it.id) }
            }
            .flowOn(Dispatchers.IO)

    private fun keyOf(metadataJson: String?): String? =
        runCatching { org.json.JSONObject(metadataJson ?: "{}").optString(DevotionalNotes.META_KEY) }.getOrNull()?.takeIf { it.isNotBlank() }

    /** Makes [daily] the day's devotional (the one stories, widgets and Home show); the current one steps aside. */
    suspend fun makeCurrent(daily: DailyDevotional) = writing.withLock {
        withContext(Dispatchers.IO) {
            val day = daily.devotional.day
            val key = DevotionalNotes.key(day)
            if (daily.note.metadata[DevotionalNotes.META_KEY] == key) return@withContext
            find(day)?.let { setAside(it) }
            editMeta(daily.note.id) { it + (DevotionalNotes.META_KEY to key) }
        }
    }

    suspend fun find(day: LocalDay, evening: Boolean = false): DailyDevotional? = withContext(Dispatchers.IO) {
        noteDao.findByMetadata(pattern(DevotionalNotes.key(day, evening)))?.takeIf { it.archivedAt == null }?.let { load(it.id) }
    }

    /** A devotional by its note — for opening one from the archive. Never writes anything. */
    suspend fun byId(noteId: String): DailyDevotional? = withContext(Dispatchers.IO) { load(noteId) }

    suspend fun setFavourite(noteId: String, favourite: Boolean) =
        editMeta(noteId) { m -> if (favourite) m + (DevotionalNotes.META_FAVOURITE to "1") else m - DevotionalNotes.META_FAVOURITE }

    /** Every devotional ever saved, newest first, as light rows for the archive. */
    suspend fun archive(limit: Int = 2000): List<ArchiveItem> = withContext(Dispatchers.IO) {
        val reflections = reflections()
        recent(limit).filter { it.archivedAt == null }.map { n ->
            val m = n.metadata
            ArchiveItem(
                noteId = n.id,
                day = m[DevotionalNotes.META_DAY].orEmpty(),
                title = n.title,
                passage = m[DevotionalNotes.META_PASSAGE],
                format = m[DevotionalNotes.META_FORMAT]?.let { runCatching { DevotionalFormat.valueOf(it) }.getOrNull() },
                series = m[DevotionalNotes.META_SERIES],
                favourite = m[DevotionalNotes.META_FAVOURITE] == "1",
                evening = m[DevotionalNotes.META_EVENING] == "1",
                origin = runCatching { DevotionalOrigin.valueOf(m[DevotionalNotes.META_ORIGIN].orEmpty()) }.getOrNull(),
                text = n.plainText,
                reflection = reflections[n.id],
                sharedFrom = m[META_SHARED_FROM]
            )
        }.sortedWith(compareByDescending<ArchiveItem> { it.day }.thenByDescending { it.evening })
    }

    private suspend fun load(noteId: String): DailyDevotional? {
        val doc = notes.getDocument(noteId) ?: return null
        val d = DevotionalNotes.read(doc) ?: return null
        return DailyDevotional(doc.note, d, doc)
    }

    private val writing = Mutex()

    /**
     * The day's devotional, never empty. The first thing written for a morning is always the chosen plan's
     * reading for [date] - no network, no key, no model - so a devotional is there however the AI fares.
     *
     * The AI comes after, and only when the person asked for it ([ask] wants AI) or the source is AI (or a mix,
     * on its AI days) and a model is set up. An AI devotional becomes the day's current one; the plan reading
     * is set aside, not deleted, so it stays in the archive. If the AI fails on its own, the plan reading stands
     * and says so in one plain line; if the person asked for AI by name, the failure is thrown so the page can
     * say it and offer a retry.
     *
     * With [another], a new one is written for the day and becomes current; the one before is kept (set aside,
     * still listed for the day). If writing fails nothing changes - the error is thrown, never a blank page saved.
     */
    suspend fun ensure(
        date: LocalDate = LocalDate.now(), another: Boolean = false, evening: Boolean = false,
        ask: DevotionalAsk? = null
    ): DailyDevotional? = writing.withLock {
        withContext(Dispatchers.IO) {
            val day = LocalDay.of(date)
            var existing = find(day, evening)
            if (existing != null && !another) return@withContext existing
            val profile = prefs.devotionalProfile.first()
            val askedForAi = ask?.wantsAi == true
            val planOnly = ask?.writer == DevotionalWriter.CLASSIC
            var planFirst = false
            if (existing == null && !evening && profile.source != DevotionalSource.MINE) {
                // Which plan reading, and whether an AI is going to follow it (so the page can say why it's a plan reading).
                val aiFollows = !planOnly && (askedForAi || profile.writesWithAiOn(date))
                val noAi = !askedForAi && !planOnly && profile.writesWithAiOn(date) && candidates(prefs.preferencesFlow.first().processingProfile, DevotionalWriter.AUTO).isEmpty()
                val reason = if (noAi) "No AI is set up, so today's reading is from ${profile.plan.title}." else null
                val (plan, _) = write(date, profile, false, planAsk())
                existing = save(plan, profile, false, reason, extra = mapOf(META_VARIANT to "0", META_WRITER to DevotionalWriter.CLASSIC.name))
                planFirst = true
                if (!aiFollows || noAi) return@withContext existing
            }
            // Each new one steps further, so it never repeats what was just read.
            // The first AI devotional on top of a plan reading is the day's first AI one (variant 0).
            val variant = when {
                !another -> 0
                askedForAi && !planOnly && existing?.devotional?.origin == DevotionalOrigin.CLASSIC -> 0
                else -> (existing?.note?.metadata?.get(META_VARIANT)?.toIntOrNull() ?: 0) + 1
            }
            val request = (ask ?: DevotionalAsk()).copy(variant = variant)
            val (devotional, reason) = try {
                write(date, profile, evening, request)
            } catch (e: DevotionalUnavailable) {
                // The plan reading stands, with the reason in one line, unless the person asked for AI by name.
                if (planFirst && !askedForAi) { noteFallback(existing, e.message); return@withContext existing }
                throw e
            }
            // An attempt at AI that fell back to a plan reading must not file a second copy of it.
            if (!planOnly && (askedForAi || profile.writesWithAiOn(date)) && devotional.origin == DevotionalOrigin.CLASSIC && existing?.devotional?.origin == DevotionalOrigin.CLASSIC) {
                noteFallback(existing, reason ?: engineReason)
                return@withContext existing
            }
            val saved = save(devotional, profile, evening, reason, extra = buildMap {
                put(META_VARIANT, variant.toString())
                ask?.about?.takeIf { it.isNotBlank() }?.let { put(META_ASKED, it.take(300)) }
                put(META_WRITER, request.writer.name)
            })
            if (saved != null && existing != null && existing.note.id != saved.note.id) setAside(existing)
            saved
        }
    }

    /** The day's first entry for the timetable and the page: the plan's reading (or the person's own page). No AI, no network. */
    suspend fun ensureBase(date: LocalDate = LocalDate.now()): DailyDevotional? {
        val profile = prefs.devotionalProfile.first()
        return ensure(date, ask = if (profile.source == DevotionalSource.MINE) null else planAsk())
    }

    /**
     * Today's AI-written devotional on top of the day's first entry, for a source that writes with AI. Returns the
     * day's AI devotional if there already is one; otherwise writes it (throwing if the AI can't) and sets the plan
     * reading aside. It never replaces the plan reading with nothing.
     */
    suspend fun ensureAi(date: LocalDate = LocalDate.now()): DailyDevotional? {
        val current = find(LocalDay.of(date))
        if (current != null && current.devotional.origin.let { it == DevotionalOrigin.CLOUD_AI || it == DevotionalOrigin.DEVICE_AI }) return current
        return ensure(date, another = current != null, ask = DevotionalAsk(aiOnly = true))
    }

    /** Whether any AI model is set up (a Gemini key, or the on-device model), so an AI write has a chance. */
    suspend fun aiAvailable(): Boolean = withContext(Dispatchers.IO) {
        candidates(prefs.preferencesFlow.first().processingProfile, DevotionalWriter.AUTO).isNotEmpty()
    }

    /** After the AI step gave up for the day: one plain line on today's plan reading saying why it is not an AI devotional. */
    suspend fun explainPlanReading(date: LocalDate, reason: String?) {
        val current = find(LocalDay.of(date)) ?: return
        if (current.devotional.origin == DevotionalOrigin.CLASSIC) noteFallback(current, reason)
    }

    /** Adds one plain line to a devotional saying why it is the plan's reading and not an AI one. */
    private suspend fun noteFallback(daily: DailyDevotional?, reason: String?) {
        if (daily == null) return
        val line = "The AI couldn't write one just now (${reason?.trimEnd('.') ?: "unavailable"}), so today's reading is from ${daily.devotional.engine?.substringAfter(", ") ?: "your plan"}."
        editMeta(daily.note.id) { it + ("devotionalFallback" to line) }
    }

    /** Last fallback reason, shown quietly under a classic that stood in for an AI devotional. */
    var lastFallbackReason: String? = null
        private set

    /** Why the engine's last write fell back, for the plain line under a plan reading that stood in for an AI one. */
    private var engineReason: String? = null

    private suspend fun write(date: LocalDate, profile: DevotionalProfile, evening: Boolean, ask: DevotionalAsk?): Pair<Devotional, String?> {
        val app = prefs.preferencesFlow.first()
        val scripture = ScriptureService(context)
        val engine = DevotionalEngine(
            candidates = { candidates(app.processingProfile, ask?.writer ?: com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.AUTO) },
            verseText = { ref -> (scripture.passage(ref) as? PassageResult.Found)?.passage?.text },
            classics = ClassicDevotionals.get(context, profile.planId),
            quotes = Quotes.get(context),
            verseOfTheDay = { d -> runCatching { scripture.verseOfTheDay(d.dayOfYear) }.getOrNull() }
        )
        val signals = if (profile.source == DevotionalSource.CLASSIC || ask?.writer == DevotionalWriter.CLASSIC) DevotionalSignals() else signals(date)
        return try {
            // The last fortnight, so today's is new: passage window, format rotation, novelty check.
            val memory = com.craftflowtechnologies.meetingmind.ai.devotional.memoryOf(runCatching { recent(20) }.getOrDefault(emptyList()), date)
            val morning = if (evening) find(LocalDay.of(date), false)?.devotional else null
            val d = engine.write(date, profile, signals, app.identity.displayName?.substringBefore(' '), evening, ask, memory = memory, morning = morning)
            engineReason = engine.lastFallbackReason
            d to engine.lastFallbackReason.takeIf { d.origin == DevotionalOrigin.CLASSIC && profile.source != DevotionalSource.CLASSIC }
        } finally {
            runCatching { com.craftflowtechnologies.meetingmind.ai.modelmanagement.LlmEngineManager.release() }
        }
    }

    private suspend fun candidates(processing: ProcessingProfile, writer: com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter): List<ModelCandidate> {
        val factory = com.craftflowtechnologies.meetingmind.ai.routing.LanguageModelFactory(
            context = context,
            modelStorage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context),
            geminiTransport = com.craftflowtechnologies.meetingmind.ai.cloud.CloudAi.transport(context)
        )
        fun local() = runCatching { factory.resolveLocal(ModelCapability.SUMMARIZATION, com.craftflowtechnologies.meetingmind.core.model.ModelTier.RECOMMENDED) }.getOrNull()
        // Asking for Gemini by name uses it even when recordings stay offline: it's this one request.
        suspend fun cloud() = runCatching { factory.resolve(ProcessingProfile.INTERNET, ModelCapability.SUMMARIZATION) }.getOrNull()?.takeIf { it.isCloud }
        val chosen = when (writer) {
            com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.DEVICE -> listOfNotNull(local())
            com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.GEMINI -> listOfNotNull(cloud())
            com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.CLASSIC -> emptyList()
            // Gemini first whenever a key is set, whatever the recording profile: a devotional carries
            // no recording, and personal context is gated separately (personal touch, sharePrivateWithCloud).
            // The stored processing profile defaults to OFFLINE for anyone who never chose, which used to
            // turn every scheduled devotional into a classic despite a working key.
            com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.AUTO -> {
                val first = cloud() ?: runCatching { factory.resolve(processing, ModelCapability.SUMMARIZATION) }.getOrNull()
                listOfNotNull(first, if (first?.isCloud == true) local() else null)
            }
        }
        return chosen.map { ModelCandidate(it.languageModel, it.modelId, it.isCloud) }
    }

    /** Which writers can run now, for the "New devotional" sheet. */
    suspend fun writersAvailable(): Set<com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter> = withContext(Dispatchers.IO) {
        val storage = com.craftflowtechnologies.meetingmind.ai.modelmanagement.LocalModelStorage(context)
        buildSet {
            add(com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.CLASSIC)
            add(com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.AUTO)
            if (com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog.entries.any { ModelCapability.SUMMARIZATION in it.capability && storage.isInstalled(it.id) }) add(com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.DEVICE)
            if (com.craftflowtechnologies.meetingmind.ai.cloud.GeminiCredentialStore(context).getApiKey() != null) add(com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.GEMINI)
        }
    }

    /** What's been happening lately, sorted by who may read it. */
    suspend fun signals(date: LocalDate): DevotionalSignals = withContext(Dispatchers.IO) {
        val zone = ZoneId.systemDefault()
        val since = date.minusDays(21).atStartOfDay(zone).toInstant().toEpochMilli()
        val recent = noteDao.getUpdatedSince(since).map { with(NoteCodec) { it.toDomain() } }
        val general = mutableListOf<String>()
        val private = mutableListOf<String>()
        val words = mutableListOf<String>()
        val threeDays = date.minusDays(3).atStartOfDay(zone).toInstant().toEpochMilli()

        recent.filter { it.workflow == RecordingType.SERMON }.take(3).forEach { n ->
            general += "Heard a sermon: \"${n.title.take(80)}\"" + (n.metadata["speaker"]?.takeIf { it.isNotBlank() }?.let { " by $it" } ?: "")
        }
        recent.filter { it.metadata[DevotionalNotes.META_FEEDBACK] != null }.take(6).forEach { n ->
            when (n.metadata[DevotionalNotes.META_FEEDBACK]) {
                "up", "more" -> general += "Found this devotional helpful: \"${n.title.take(60)}\""
                "down", "less" -> general += "Didn't connect with: \"${n.title.take(60)}\""
            }
        }
        recent.filter { it.workflow == RecordingType.PRAYER_REQUEST && it.status == NoteStatus.OPEN }.take(4).forEach {
            private += "Praying about: ${it.title.take(80)}"
        }
        recent.filter { it.workflow == RecordingType.PRAYER_REQUEST && it.status == NoteStatus.ANSWERED }.take(2).forEach {
            general += "Recently saw an answered prayer"
        }
        recent.filter { it.workflow in setOf(RecordingType.JOURNAL, RecordingType.REFLECTION, RecordingType.GRATITUDE) }.take(3).forEach {
            it.plainText.lineSequence().map { l -> l.trim() }.firstOrNull { l -> l.length > 20 && l != it.title }?.let { l -> private += "Wrote: ${l.take(140)}" }
        }
        // The care check reads the person's own recent words — on the phone, never sent.
        recent.filter { it.updatedAt >= threeDays && it.metadata[DevotionalNotes.META_DAY] == null }
            .filter { it.workflow in com.craftflowtechnologies.meetingmind.core.model.Workflows.faith || it.workflow == RecordingType.JOURNAL }
            .forEach { words += it.plainText.take(2000) }

        runCatching {
            val prefsNow = prefs.preferencesFlow.first()
            val calendar = com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvents(context)
            if (prefsNow.calendarEnabled && calendar.hasPermission()) {
                val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
                val count = calendar.between(start, start + 86_400_000L).count { !it.allDay }
                if (count >= 5) general += "A full day ahead: $count events on the calendar"
                else if (count in 1..4) general += "$count events on the calendar today"
            }
        }
        DevotionalSignals(general, private, words)
    }

    private suspend fun save(d: Devotional, profile: DevotionalProfile, evening: Boolean, reason: String?, extra: Map<String, String> = emptyMap()): DailyDevotional? {
        lastFallbackReason = reason
        val zone = ZoneId.systemDefault()
        val at = d.day.date.atStartOfDay(zone).toInstant().toEpochMilli() + profile.deliveryMinutes * 60_000L + (if (evening) 12 * 3_600_000L else 0L)
        val note = notes.createNote(
            workflow = RecordingType.DEVOTIONAL,
            title = d.title,
            isPrivate = false,
            eventDate = at,
            metadata = DevotionalNotes.metadata(d, evening) + extra + (if (d.origin == DevotionalOrigin.CLASSIC && META_SHARED_FROM !in extra) mapOf(META_PLAN to profile.plan.id) else emptyMap()) + (reason?.let { mapOf("devotionalFallback" to it) } ?: emptyMap()),
            initialBlocks = listOf(com.craftflowtechnologies.meetingmind.core.model.NoteBlock("tmp", "tmp", 0, com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.PARAGRAPH)),
            useTemplate = false
        )
        if (d.origin == DevotionalOrigin.MINE) {
            // "My own": the person's usual devotional page, starting from the day's passage.
            val blocks = com.craftflowtechnologies.meetingmind.core.model.Workflows.startingBlocks(RecordingType.DEVOTIONAL, note.id, forRecording = false)
            notes.saveBlocks(note.id, blocks)
            d.scripture.firstOrNull()?.let { ref ->
                val (withVerse, refs) = DevotionalNotes.build(note.id, d.copy(reflection = emptyList()))
                val verseBlocks = withVerse.filter { it.sectionKey == DevotionalNotes.S_SCRIPTURE && it.type == com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.SCRIPTURE }
                val merged = blocks.toMutableList()
                val at2 = merged.indexOfFirst { it.sectionKey == "scripture" && it.type != com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.HEADING_2 }
                if (at2 >= 0) merged[at2] = verseBlocks.first().copy(sectionKey = "scripture") else merged.addAll(0, verseBlocks)
                notes.saveBlocks(note.id, merged)
                notes.addScriptureRefs(refs.take(1))
            }
        } else {
            val (blocks, refs) = DevotionalNotes.build(note.id, d)
            notes.saveBlocks(note.id, blocks)
            notes.addScriptureRefs(refs)
        }
        return load(note.id)
    }

    /**
     * Keeps a devotional someone shared in a circle as one of the person's own: it joins the archive (the shelf) under
     * today, never as the day's current devotional, so nothing they had for today is replaced. [extra] carries who
     * shared it and, when they sent them, their voice settings.
     */
    suspend fun importShared(d: Devotional, extra: Map<String, String>): DailyDevotional? = writing.withLock {
        withContext(Dispatchers.IO) {
            val profile = prefs.devotionalProfile.first()
            val key = "${d.day.iso}$SHARED${System.currentTimeMillis()}"
            save(d, profile, false, null, extra = extra + (DevotionalNotes.META_KEY to key))
        }
    }

    /** Moves a devotional out of the day's current slot, keeping it (and its response) for the day. */
    private suspend fun setAside(old: DailyDevotional) {
        val key = old.note.metadata[DevotionalNotes.META_KEY] ?: return
        editMeta(old.note.id) { it + (DevotionalNotes.META_KEY to "$key$EARLIER${System.currentTimeMillis()}") }
    }

    /**
     * Paints the day's picture with Gemini and makes it the devotional's cover — it becomes the
     * story background, the timeline card and the share card's first choice. No-op offline.
     */
    suspend fun paint(daily: DailyDevotional, profile: DevotionalProfile): Boolean {
        if (daily.note.metadata[NoteRepository.COVER_KEY] != null) return true
        val images = com.craftflowtechnologies.meetingmind.core.share.ImageBackgrounds(context)
        if (!images.available()) return false
        val style = runCatching { com.craftflowtechnologies.meetingmind.core.share.ImageStyle.valueOf(profile.imageStyle) }.getOrDefault(com.craftflowtechnologies.meetingmind.core.share.ImageStyle.LANDSCAPE)
        val theme = listOfNotNull(daily.devotional.title, daily.devotional.scripture.firstOrNull()?.display(), daily.devotional.motivation).joinToString(" — ")
        val target = java.io.File(java.io.File(context.filesDir, "devotional_images").apply { mkdirs() }, "${daily.note.id}.png")
        val file = (images.generate(theme, style, com.craftflowtechnologies.meetingmind.core.share.ShareFormat.STORY, target) as? com.craftflowtechnologies.meetingmind.ai.common.AiResult.Success)?.value ?: return false
        val attachment = notes.addAttachment(
            com.craftflowtechnologies.meetingmind.core.model.Attachment(
                id = NoteRepository.newId("att"), noteId = daily.note.id, kind = com.craftflowtechnologies.meetingmind.core.model.AttachmentKind.IMAGE, path = file.path,
                mimeType = "image/png", sizeBytes = file.length(), caption = "Picture for ${daily.devotional.title} (AI-generated)", createdAt = System.currentTimeMillis()
            )
        )
        editMeta(daily.note.id) { it + (NoteRepository.COVER_KEY to attachment.id) }
        return true
    }

    /** Changes a devotional's metadata on the stored note as it is now, so concurrent edits aren't lost. */
    private suspend fun editMeta(noteId: String, change: (Map<String, String>) -> Map<String, String>) = writingMeta.withLock {
        val fresh = notes.getNote(noteId) ?: return@withLock
        notes.updateNote(fresh.copy(metadata = change(fresh.metadata)))
    }
    private val writingMeta = Mutex()

    suspend fun setFeedback(daily: DailyDevotional, value: String?) {
        editMeta(daily.note.id) { m -> if (value == null) m - DevotionalNotes.META_FEEDBACK else m + (DevotionalNotes.META_FEEDBACK to value) }
        if (value == "more" || value == "less") {
            val topics = daily.devotional.scripture.flatMap { TopicPassages.topicsOf(it) }.toSet()
            if (topics.isNotEmpty()) {
                val p = prefs.devotionalProfile.first()
                prefs.setDevotionalProfile(
                    if (value == "more") p.copy(moreOf = p.moreOf + topics, lessOf = p.lessOf - topics)
                    else p.copy(lessOf = p.lessOf + topics, moreOf = p.moreOf - topics)
                )
            }
        }
    }

    suspend fun markOpened(daily: DailyDevotional) {
        if (daily.note.metadata[DevotionalNotes.META_OPENED] != null) return
        editMeta(daily.note.id) { it + (DevotionalNotes.META_OPENED to System.currentTimeMillis().toString()) }
    }

    // ------------------------------------------------------------ the reflection journal

    private val sessions = mutableMapOf<String, JournalSession>()
    private val sessionLock = Mutex()

    private fun journalPattern(devotionalNoteId: String) = "%\"${JournalMeta.DEVOTIONAL_NOTE}\":\"$devotionalNoteId\"%"

    /** The study journal entry that holds the reflection for [devotionalNoteId], if the person has written one. */
    suspend fun journalFor(devotionalNoteId: String): Note? = withContext(Dispatchers.IO) {
        noteDao.findByMetadata(journalPattern(devotionalNoteId))?.let { with(NoteCodec) { it.toDomain() } }
    }

    /**
     * What the person has written under [daily]'s question: its journal entry, or, for a devotional
     * saved before reflections moved to the journal, the response kept in the devotional's own note.
     */
    suspend fun reflectionOf(daily: DailyDevotional): String = withContext(Dispatchers.IO) {
        val entry = journalFor(daily.note.id) ?: return@withContext daily.response
        notes.getDocument(entry.id)?.let { DevotionalJournal.textOf(it.blocks) }.orEmpty()
    }

    /**
     * Saves the reflection into the study journal through the same [JournalSession] a guided session uses:
     * the entry is created on the first keystroke and never before, so a devotional nobody wrote on leaves
     * nothing, and it is then kept up to date. The entry is linked to the devotional and its passage.
     */
    suspend fun saveReflection(daily: DailyDevotional, text: String) {
        val passage = DevotionalJournal.passageOf(daily.devotional, daily.note)
        if (passage == null) { saveResponse(daily, text); return }
        val session = sessionLock.withLock {
            sessions.getOrPut(daily.note.id) {
                JournalSession(
                    notes, passage, SessionKind.DEVOTIONAL,
                    extraMeta = DevotionalJournal.links(daily), resumeNoteId = journalFor(daily.note.id)?.id
                )
            }
        }
        session.onChanged(DevotionalJournal.state(daily.devotional.question, text))
    }

    /** Every written reflection by the devotional it answers. */
    private suspend fun reflections(): Map<String, String> {
        val entries = noteDao.findAllByMetadata("%\"${JournalMeta.SESSION_KIND}\":\"${SessionKind.DEVOTIONAL.key}\"%", 2000).map { with(NoteCodec) { it.toDomain() } }
        return entries.mapNotNull { n ->
            val devotional = n.metadata[JournalMeta.DEVOTIONAL_NOTE] ?: return@mapNotNull null
            val text = notes.getDocument(n.id)?.let { DevotionalJournal.textOf(it.blocks) }.orEmpty()
            if (text.isBlank()) null else devotional to text
        }.toMap()
    }

    suspend fun saveResponse(daily: DailyDevotional, text: String) {
        val doc = notes.getDocument(daily.note.id) ?: return
        notes.saveBlocks(doc.note.id, DevotionalNotes.withResponse(doc, text))
    }

    /** Recent devotionals, newest first — for streaks and the "past days" row. */
    suspend fun recent(limit: Int = 30): List<Note> = withContext(Dispatchers.IO) {
        noteDao.findAllByMetadata("%\"${DevotionalNotes.META_DAY}\":%", limit).map { with(NoteCodec) { it.toDomain() } }
    }
}
