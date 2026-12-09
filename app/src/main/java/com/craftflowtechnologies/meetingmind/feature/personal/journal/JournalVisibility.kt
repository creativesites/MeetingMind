package com.craftflowtechnologies.meetingmind.feature.personal.journal

import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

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

    /** What Zuri says instead of reading a journal page while the journal is locked. */
    const val LOCKED_LINE = "That's in your journal, which is locked. Open the journal to unlock it first."
}
