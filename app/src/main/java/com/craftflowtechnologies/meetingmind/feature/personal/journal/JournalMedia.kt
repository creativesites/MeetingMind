package com.craftflowtechnologies.meetingmind.feature.personal.journal

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.core.model.Attachment
import com.craftflowtechnologies.meetingmind.core.model.AttachmentKind
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import com.craftflowtechnologies.meetingmind.core.notify.DeepLink
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.TimeUnit

/** What a page can hold besides words. */
enum class PageMediaKind { PHOTO, VIDEO, VOICE, DOODLE, TICKET }

/** One photo, video, voice note, doodle or ticket on a page: a note attachment, copied into the app. */
data class PageMedia(
    val id: String,
    val kind: PageMediaKind,
    val path: String,
    val durationMs: Long? = null,
    val caption: String? = null,
    val width: Int? = null,
    val height: Int? = null
) {
    val isPicture: Boolean get() = kind == PageMediaKind.PHOTO || kind == PageMediaKind.DOODLE || kind == PageMediaKind.TICKET

    companion object {
        /** Captions that mark an image as something other than a photo. */
        const val DOODLE = "Doodle"
        const val TICKET = "Ticket"
        const val VOICE = "Voice note"

        fun from(a: Attachment): PageMedia? {
            val kind = when (a.kind) {
                AttachmentKind.IMAGE -> when (a.caption) { DOODLE -> PageMediaKind.DOODLE; TICKET -> PageMediaKind.TICKET; else -> PageMediaKind.PHOTO }
                AttachmentKind.VIDEO -> PageMediaKind.VIDEO
                AttachmentKind.AUDIO -> PageMediaKind.VOICE
                AttachmentKind.FILE -> return null
            }
            val caption = a.caption?.takeUnless { it == DOODLE || it == TICKET || it == VOICE }
            return PageMedia(a.id, kind, a.path, a.durationMs, caption, a.width, a.height)
        }
    }
}

/** The stickers on the sheet. Drawn in [JournalStickerArt]; never emoji. */
enum class JournalSticker(val label: String) {
    SUN("Sun"), LEAF("Leaf"), HEART("Heart"), RAIN("Rain cloud"), STAR("Star"), TEA("Cup of tea"), MOON("Moon"), FLOWER("Flower")
}

/** The weather stamp. No location or network: the person picks it. */
enum class JournalWeather(val label: String) {
    SUNNY("Sunny"), CLOUDY("Cloudy"), RAIN("Rain"), STORM("Storm"), WINDY("Windy"), SNOW("Snow"), HOT("Hot"), COLD("Cold")
}

/** The small things taped to a page: stickers, the place and weather postmark, a song. */
data class PageExtras(
    val stickers: List<JournalSticker> = emptyList(),
    val place: String? = null,
    val weather: JournalWeather? = null,
    val temperature: String? = null,
    val song: String? = null
) {
    val isEmpty: Boolean get() = stickers.isEmpty() && place == null && weather == null && song == null
    val hasStamp: Boolean get() = place != null || weather != null
}

/** Where a page's extras, seal and book live in the note's metadata. */
object PageKeys {
    const val STICKERS = "journal_stickers"
    const val PLACE = "journal_place"
    const val WEATHER = "journal_weather"
    const val TEMPERATURE = "journal_temperature"
    const val SONG = "journal_song"
    const val SEALED_UNTIL = "journal_sealed_until"
    const val SEAL_LINE = "journal_seal_line"
    const val BOOK = "journal_book"
    const val NO_RESURFACE = "journal_no_resurface"

    fun extras(m: Map<String, String>) = PageExtras(
        stickers = m[STICKERS].orEmpty().split(',').mapNotNull { s -> JournalSticker.entries.firstOrNull { it.name == s.trim() } }.take(MAX_STICKERS),
        place = m[PLACE]?.trim()?.takeIf { it.isNotEmpty() },
        weather = m[WEATHER]?.let { w -> JournalWeather.entries.firstOrNull { it.name == w } },
        temperature = m[TEMPERATURE]?.trim()?.takeIf { it.isNotEmpty() },
        song = m[SONG]?.trim()?.takeIf { it.isNotEmpty() }
    )

    fun sealedUntil(m: Map<String, String>): LocalDate? = m[SEALED_UNTIL]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    const val MAX_STICKERS = 6
}

/** The covers a book can have. Colours live in [com.craftflowtechnologies.meetingmind.ui.theme.JournalColors]. */
enum class BookCover(val label: String) { GREEN_LEATHER("Green leather"), BLUE_LINEN("Blue linen"), KRAFT("Kraft"), NIGHT_VELVET("Night velvet"), CLAY("Clay") }

/** The paper inside a book. */
enum class BookPaper(val label: String) { LINED("Lined"), DOTTED("Dotted"), PLAIN("Plain"), KRAFT("Kraft") }

/** A book for one thing: a trip, gratitude, a child. Its pages also show in the main journal. */
data class TopicBook(val id: String, val name: String, val cover: BookCover, val paper: BookPaper, val createdAt: Long)

/** The shelf: the main journal's cover and name, and the books for one thing. */
data class JournalShelf(
    val owner: String = "",
    val cover: BookCover = BookCover.GREEN_LEATHER,
    val paper: BookPaper = BookPaper.LINED,
    val books: List<TopicBook> = emptyList(),
    val sundayMemories: Boolean = false
) {
    fun book(id: String?): TopicBook? = id?.let { b -> books.firstOrNull { it.id == b } }

    fun toJson(): String = JSONObject()
        .put("owner", owner).put("cover", cover.name).put("paper", paper.name).put("sunday", sundayMemories)
        .put("books", JSONArray(books.map { b ->
            JSONObject().put("id", b.id).put("name", b.name).put("cover", b.cover.name).put("paper", b.paper.name).put("createdAt", b.createdAt)
        })).toString()

    companion object {
        fun fromJson(json: String?): JournalShelf {
            val o = json?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return JournalShelf()
            val books = o.optJSONArray("books")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val b = a.optJSONObject(i) ?: return@mapNotNull null
                    val id = b.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    TopicBook(
                        id = id, name = b.optString("name").ifBlank { "A book" },
                        cover = enumOr(b.optString("cover"), BookCover.BLUE_LINEN), paper = enumOr(b.optString("paper"), BookPaper.DOTTED),
                        createdAt = b.optLong("createdAt")
                    )
                }
            }.orEmpty()
            return JournalShelf(
                owner = o.optString("owner"), cover = enumOr(o.optString("cover"), BookCover.GREEN_LEATHER),
                paper = enumOr(o.optString("paper"), BookPaper.LINED), books = books, sundayMemories = o.optBoolean("sunday")
            )
        }

        private inline fun <reified E : Enum<E>> enumOr(name: String, fallback: E): E = enumValues<E>().firstOrNull { it.name == name } ?: fallback
    }
}

/** The shelf, kept in shared preferences (small, and read by the Sunday worker too). */
object JournalShelfStore {
    private const val FILE = "journal_shelf"
    private const val KEY = "shelf"
    private val cache = MutableStateFlow<JournalShelf?>(null)

    /** The book a new page goes into, while the person writes from inside it (null: the main journal). */
    @Volatile var writingInto: String? = null

    fun read(context: Context): JournalShelf = cache.value ?: JournalShelf.fromJson(
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null)
    ).also { cache.value = it }

    fun observe(context: Context): StateFlow<JournalShelf?> { read(context); return cache.asStateFlow() }

    fun write(context: Context, shelf: JournalShelf) {
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString(KEY, shelf.toJson()).apply()
        cache.value = shelf
    }
}

/** Records a short voice note for a page, straight into the note's folder. */
class JournalVoiceRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var startedAt = 0L

    val isRecording: Boolean get() = recorder != null

    fun start(file: File): Boolean = runCatching {
        val r = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
        r.setAudioSource(MediaRecorder.AudioSource.MIC)
        r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        r.setAudioSamplingRate(44_100)
        r.setAudioEncodingBitRate(96_000)
        r.setMaxDuration(MAX_VOICE_MS.toInt())
        r.setOutputFile(file.absolutePath)
        r.prepare()
        r.start()
        recorder = r
        startedAt = System.currentTimeMillis()
        true
    }.getOrElse { recorder?.release(); recorder = null; false }

    /** Stops and returns how long it ran, or null if nothing usable was recorded. */
    fun stop(): Long? {
        val r = recorder ?: return null
        recorder = null
        val ok = runCatching { r.stop() }.isSuccess
        r.release()
        return (System.currentTimeMillis() - startedAt).takeIf { ok && it >= 700 }
    }

    fun cancel() { recorder?.let { runCatching { it.stop() }; it.release() }; recorder = null }

    companion object { const val MAX_VOICE_MS = 5 * 60_000L }
}

/** Notifications for the journal: a sealed page ready to open, and the Sunday memory. */
object JournalReminders {
    fun scheduleSealOpen(context: Context, noteId: String, until: LocalDate, zone: ZoneId = ZoneId.systemDefault()) {
        val at = until.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val request = OneTimeWorkRequestBuilder<JournalSealWorker>()
            .setInitialDelay((at - System.currentTimeMillis()).coerceAtLeast(60_000L), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(JournalSealWorker.KEY_NOTE to noteId))
            .build()
        runCatching { WorkManager.getInstance(context).enqueueUniqueWork("journal-seal-$noteId", ExistingWorkPolicy.REPLACE, request) }
    }

    fun syncSundayMemories(context: Context, on: Boolean) {
        val wm = runCatching { WorkManager.getInstance(context) }.getOrNull() ?: return
        if (!on) { wm.cancelUniqueWork(SUNDAY_WORK); return }
        val request = PeriodicWorkRequestBuilder<JournalMemoryWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(delayToNextSunday(LocalDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
            .build()
        wm.enqueueUniquePeriodicWork(SUNDAY_WORK, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    /** Time until the next Sunday at 9:00 (a week if it is Sunday after nine). */
    fun delayToNextSunday(now: LocalDateTime): Duration {
        var next = now.toLocalDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).atTime(LocalTime.of(9, 0))
        if (!next.isAfter(now)) next = next.plusWeeks(1)
        return Duration.between(now, next)
    }

    private const val SUNDAY_WORK = "journal-sunday-memory"
}

class JournalSealWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_NOTE) ?: return Result.success()
        // Only the fact that a page is ready, never its words (lock-screen privacy).
        AppNotifications.personalReminder(applicationContext, 900 + (id.hashCode() and 0xFF), "A sealed page is ready", "Open your journal to break the seal.", DeepLink.Journal)
        return Result.success()
    }

    companion object { const val KEY_NOTE = "note_id" }
}

class JournalMemoryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!JournalShelfStore.read(applicationContext).sundayMemories) return Result.success()
        AppNotifications.personalReminder(applicationContext, 950, "A page from your journal", "One of your days came back. Have a look.", DeepLink.Journal)
        return Result.success()
    }
}
