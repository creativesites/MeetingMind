package com.craftflowtechnologies.meetingmind.core.usage

import android.content.Context
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageMeter
import com.craftflowtechnologies.meetingmind.ai.cloud.UsageState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

/** What a ledger row was spent on. ON_PHONE work never counts against the allowance. */
enum class AiUsageKind { LISTENING, THINKING, ON_PHONE }

/**
 * One row of "Where it went". [seconds] is cloud transcription time, [actions] is AI actions
 * (asks, summaries, lessons, follow-ups). Plain data; never note text beyond the title the person already sees.
 */
data class LedgerEntry(
    val atMs: Long,
    val kind: AiUsageKind,
    val noteId: String?,
    val title: String,
    val seconds: Long = 0,
    val actions: Long = 0
)

/** The usage the ledger last saw. Kept on disk, so an increase is measured across restarts. */
data class UsageBaseline(val periodEndMs: Long, val audioUsedSeconds: Long, val actionsUsed: Long)

data class LedgerDocument(val baseline: UsageBaseline?, val entries: List<LedgerEntry>)

/** Where the ledger is kept. The app uses a file in app storage; tests use a fake. */
interface LedgerFile {
    fun read(): String?
    fun write(text: String)
}

/** Title for cloud work that had no current job (asks, follow-ups typed by the person). */
const val ASKS_AND_WRITING = "Asks and writing"

fun UsageState.baseline(): UsageBaseline = UsageBaseline(periodEndMs, audioUsedSeconds, actionsUsed)

/**
 * Pure. Turns the change between the last seen usage and [next] into ledger rows. Nothing is
 * attributed across a period boundary, and a fall in usage (a reset, a server correction) is ignored.
 */
internal fun attributeUsage(previous: UsageBaseline?, next: UsageBaseline, job: ActiveAiJob?, nowMs: Long): List<LedgerEntry> {
    if (previous == null || previous.periodEndMs != next.periodEndMs) return emptyList()
    val audio = (next.audioUsedSeconds - previous.audioUsedSeconds).coerceAtLeast(0)
    val actions = (next.actionsUsed - previous.actionsUsed).coerceAtLeast(0)
    if (audio == 0L && actions == 0L) return emptyList()
    val title = job?.title?.takeIf { it.isNotBlank() } ?: ASKS_AND_WRITING
    val noteId = job?.noteId
    return buildList {
        if (audio > 0) add(LedgerEntry(nowMs, AiUsageKind.LISTENING, noteId, title, seconds = audio))
        if (actions > 0) add(LedgerEntry(nowMs, AiUsageKind.THINKING, noteId, title, actions = actions))
    }
}

/** Month a timestamp falls in, in UTC: the same month the allowance refills on. */
internal fun monthOf(atMs: Long): YearMonth = YearMonth.from(Instant.ofEpochMilli(atMs).atZone(ZoneOffset.UTC))

/** Keeps the current and the previous month; older rows are pruned. */
internal fun keepForLedger(atMs: Long, nowMs: Long): Boolean =
    monthOf(atMs) >= monthOf(nowMs).minusMonths(1)

/** Rows of the month that contains [nowMs]. */
fun monthEntries(entries: List<LedgerEntry>, nowMs: Long): List<LedgerEntry> {
    val month = monthOf(nowMs)
    return entries.filter { monthOf(it.atMs) == month }
}

/**
 * The on-phone AI usage ledger. Cloud rows come from [UsageMeter] (the change between two observed
 * usages, attributed to the current [AiActivity] job); on-phone rows come from [recordOnPhone].
 *
 * Stored as a small JSON file in app storage (not Room). Two months are kept.
 */
object AiUsageLedger {
    private const val FILE_NAME = "ai_usage_ledger.json"

    private val lock = Any()
    private var file: LedgerFile? = null
    private var clock: () -> Long = System::currentTimeMillis
    private var doc = LedgerDocument(null, emptyList())
    private var recording: Job? = null
    private val _entries = MutableStateFlow<List<LedgerEntry>>(emptyList())

    /** Every row kept (this month and last), newest last. */
    val entries: StateFlow<List<LedgerEntry>> = _entries.asStateFlow()

    /** Points the ledger at app storage. Safe to call on every composition: it loads only once. */
    fun attach(context: Context) {
        synchronized(lock) {
            if (file != null) return
        }
        attach(AppLedgerFile(File(context.applicationContext.filesDir, FILE_NAME)))
    }

    /** Points the ledger at [store] and loads it. [now] is the clock, pinned in tests. */
    fun attach(store: LedgerFile, now: () -> Long = System::currentTimeMillis) {
        synchronized(lock) {
            file = store
            clock = now
            doc = AiUsageLedgerCodec.decode(store.read())
            commit()
        }
    }

    /** Records the change in cloud usage since the last observation. Called for every new [UsageMeter] state. */
    fun observe(usage: UsageState, job: ActiveAiJob? = null, nowMs: Long = clock()) {
        if (!usage.known) return
        synchronized(lock) {
            val next = usage.baseline()
            val rows = attributeUsage(doc.baseline, next, job, nowMs)
            doc = doc.copy(baseline = next, entries = doc.entries + rows)
            commit()
        }
    }

    /** Records work done on this phone. It is shown as Free and never counts. */
    fun recordOnPhone(
        noteId: String?,
        title: String,
        kind: AiUsageKind = AiUsageKind.ON_PHONE,
        seconds: Long = 0,
        actions: Long = 0
    ) {
        synchronized(lock) {
            val row = LedgerEntry(clock(), kind, noteId, title.ifBlank { ASKS_AND_WRITING }, seconds, actions)
            doc = doc.copy(entries = doc.entries + row)
            commit()
        }
    }

    /**
     * Starts watching [UsageMeter] in [scope] (on IO). Idempotent: a second call while the first is
     * running returns it. Call once from the application scope; the host also calls it.
     */
    fun startRecording(scope: CoroutineScope): Job {
        synchronized(lock) {
            recording?.takeIf { it.isActive }?.let { return it }
            val job = scope.launch(Dispatchers.IO) {
                UsageMeter.state.collect { observe(it, AiActivity.job.value) }
            }
            recording = job
            return job
        }
    }

    /** Drops rows outside the current and previous month, then saves. */
    private fun commit() {
        val now = clock()
        doc = doc.copy(entries = doc.entries.filter { keepForLedger(it.atMs, now) })
        _entries.value = doc.entries
        file?.write(AiUsageLedgerCodec.encode(doc))
    }

    /** Test hook: forget the in-memory ledger and any recording. */
    internal fun resetForTest() {
        synchronized(lock) {
            recording?.cancel()
            recording = null
            file = null
            clock = System::currentTimeMillis
            doc = LedgerDocument(null, emptyList())
            _entries.value = emptyList()
        }
    }
}

private class AppLedgerFile(private val target: File) : LedgerFile {
    override fun read(): String? = runCatching { if (target.exists()) target.readText() else null }.getOrNull()

    override fun write(text: String) {
        runCatching {
            val temp = File(target.parentFile, target.name + ".tmp")
            temp.writeText(text)
            if (!temp.renameTo(target)) {
                target.writeText(text)
                temp.delete()
            }
        }
    }
}

/** JSON for the ledger file. Tolerant on read: a damaged file reads as an empty ledger. */
internal object AiUsageLedgerCodec {
    private const val VERSION = 1

    fun encode(doc: LedgerDocument): String {
        val root = JSONObject().put("version", VERSION)
        doc.baseline?.let {
            root.put(
                "baseline",
                JSONObject()
                    .put("periodEndMs", it.periodEndMs)
                    .put("audioUsedSeconds", it.audioUsedSeconds)
                    .put("actionsUsed", it.actionsUsed)
            )
        }
        val rows = JSONArray()
        doc.entries.forEach { e ->
            rows.put(
                JSONObject()
                    .put("atMs", e.atMs)
                    .put("kind", e.kind.name)
                    .put("noteId", e.noteId ?: JSONObject.NULL)
                    .put("title", e.title)
                    .put("seconds", e.seconds)
                    .put("actions", e.actions)
            )
        }
        return root.put("entries", rows).toString()
    }

    fun decode(text: String?): LedgerDocument {
        if (text.isNullOrBlank()) return LedgerDocument(null, emptyList())
        return runCatching {
            val root = JSONObject(text)
            val baseline = root.optJSONObject("baseline")?.let {
                UsageBaseline(it.getLong("periodEndMs"), it.getLong("audioUsedSeconds"), it.getLong("actionsUsed"))
            }
            val rows = root.optJSONArray("entries") ?: JSONArray()
            val entries = (0 until rows.length()).mapNotNull { i ->
                val o = rows.getJSONObject(i)
                val kind = AiUsageKind.entries.firstOrNull { it.name == o.optString("kind") } ?: return@mapNotNull null
                LedgerEntry(
                    atMs = o.getLong("atMs"),
                    kind = kind,
                    noteId = if (o.isNull("noteId")) null else o.getString("noteId"),
                    title = o.optString("title", ASKS_AND_WRITING),
                    seconds = o.optLong("seconds", 0),
                    actions = o.optLong("actions", 0)
                )
            }
            LedgerDocument(baseline, entries)
        }.getOrElse { LedgerDocument(null, emptyList()) }
    }
}
