package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

/**
 * "Locked means locked everywhere." While the journal lock is on and not unlocked, journal content stays out of
 * every list, search, preview and Zuri answer in the app, not only the journal's own screens.
 *
 * Journal content: notes (and their recordings) of the kinds the journal shows: journal pages, reflections and
 * gratitude. Screens and Zuri filter with this; background work (writing a spoken page, backups) is never
 * filtered, because [JournalLock.hidesJournal] is false in a process whose screens never started the lock.
 */
object JournalVisibility {
    /** Workflow names (notes) and recording types (recordings) that are journal content. */
    val KINDS: Set<String> = JournalViewModel.JOURNAL_WORKFLOWS.map { it.name }.toSet()

    /** True while journal content must stay hidden. Read once; screens that stay open should use [hidden]. */
    fun hiddenNow(): Boolean = JournalLock.hidesJournal.value

    /** Follows the lock: true while journal content must stay hidden. */
    val hidden: Flow<Boolean> get() = JournalLock.hidesJournal

    fun isJournal(kind: String?): Boolean = kind != null && kind in KINDS
    fun isJournal(kind: RecordingType?): Boolean = kind != null && kind.name in KINDS

    /** Whether something of this kind must be left out right now. */
    fun hides(kind: String?): Boolean = isJournal(kind) && hiddenNow()
    fun hides(kind: RecordingType?): Boolean = isJournal(kind) && hiddenNow()

    /** [items] without journal content while the lock hides it. */
    fun <T> filter(items: List<T>, hide: Boolean = hiddenNow(), kindOf: (T) -> String?): List<T> =
        if (!hide) items else items.filterNot { isJournal(kindOf(it)) }

    /** A list that drops journal content while the lock hides it, and brings it back the moment it is unlocked. */
    fun <T> Flow<List<T>>.withoutJournalWhenLocked(kindOf: (T) -> String?): Flow<List<T>> =
        combine(this, hidden) { items, hide -> filter(items, hide, kindOf) }

    /** What a journal recording is called where its title would show outside the app (notifications, media controls). */
    const val NEUTRAL_TITLE = "A journal page"

    /** Whether the journal lock is turned on (locked or not). Fails closed when the setting can't be read. */
    suspend fun lockOn(context: android.content.Context): Boolean = runCatching {
        com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager(context.applicationContext).preferencesFlow.first().journalLockEnabled
    }.getOrDefault(true)

    /**
     * [title] for places outside the app that stay visible after unlocking ends: the notification shade and the lock
     * screen's media controls. With the journal lock on, a journal recording is [NEUTRAL_TITLE] there, whether or not
     * the journal is unlocked right now. [kind] is only read when needed.
     */
    suspend fun titleOutside(context: android.content.Context, title: String, kind: suspend () -> String?): String {
        val journal = runCatching { isJournal(kind()) }.getOrDefault(false)
        return if (journal && lockOn(context)) NEUTRAL_TITLE else title
    }

    /** Whether the journal lock is on, from what this process has loaded (assumed on until it has). */
    fun lockOnNow(): Boolean = !JournalLock.controller.ready.value ||
        JournalLock.controller.state.value != com.craftflowtechnologies.meetingmind.core.applock.AppLockState.Disabled

    /** The title the player shows (the app's mini player and the phone's media controls, lock screen included). */
    fun mediaTitle(title: String, kind: String?): String = if (isJournal(kind) && lockOnNow()) NEUTRAL_TITLE else title

    /** What Zuri says instead of reading a journal page while the journal is locked. */
    const val LOCKED_LINE = "That's in your journal, which is locked. Open the journal to unlock it first."
}

/** What kind of thing an id is, for [JournalItemGate]: a recording's type (or its note's workflow), or a note's workflow. */
object JournalKinds {
    suspend fun ofMeeting(context: android.content.Context, meetingId: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val db = com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(context)
        val m = db.meetingDao().getMeetingById(meetingId) ?: return@withContext null
        if (JournalVisibility.isJournal(m.recordingType)) m.recordingType
        else m.noteId?.let { db.noteDao().getById(it)?.workflow } ?: m.recordingType
    }

    suspend fun ofNote(context: android.content.Context, noteId: String): String? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase.getInstance(context).noteDao().getById(noteId)?.workflow
    }
}
