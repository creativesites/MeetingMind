package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

/** How many cloud-sorted drops the person has used in one calendar month. */
data class DropTally(val month: String, val used: Int)

/**
 * The Free allowance for pastes Zuri reads: 50 a month (founder decision, 2026-12-10: a small
 * limit means nobody uses it). Pro (DEEP_SYNTHESIS) and the
 * closed-testing build are unlimited. Pure, so the counter and the month roll-over are tested
 * without a Context. A drop that falls back to the deterministic split does not use one.
 */
object DropAllowance {
    const val FREE_PER_MONTH = 50

    fun monthOf(epochMs: Long, zone: ZoneId): String = YearMonth.from(Instant.ofEpochMilli(epochMs).atZone(zone)).toString()

    /** A tally for [month]: the stored one when it is this month, otherwise a fresh zero. */
    fun forMonth(stored: DropTally, month: String): DropTally = if (stored.month == month) stored else DropTally(month, 0)

    fun remaining(stored: DropTally, month: String): Int = (FREE_PER_MONTH - forMonth(stored, month).used).coerceAtLeast(0)

    /** Whether a cloud-sorted drop may run now. */
    fun mayUseCloud(unlimited: Boolean, stored: DropTally, month: String): Boolean = unlimited || remaining(stored, month) > 0

    /** The tally after one cloud-sorted drop. Unlimited plans are not counted. */
    fun spend(stored: DropTally, month: String, unlimited: Boolean): DropTally {
        val current = forMonth(stored, month)
        return if (unlimited) current else current.copy(used = current.used + 1)
    }

    /** The rule the screen uses: the DEEP_SYNTHESIS entitlement, or the closed-testing build mode. */
    fun unlimited(canDeepSynthesis: Boolean, closedTesting: Boolean): Boolean = canDeepSynthesis || closedTesting
}

/** Where the tally is kept between launches. */
interface DropTallyStore {
    fun read(): DropTally
    fun write(tally: DropTally)
}

/** SharedPreferences-backed tally. Small, and the only state the allowance needs. */
class PrefsDropTallyStore(context: Context) : DropTallyStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    override fun read(): DropTally = DropTally(
        month = prefs.getString(KEY_MONTH, "") ?: "",
        used = prefs.getInt(KEY_USED, 0)
    )

    override fun write(tally: DropTally) {
        prefs.edit().putString(KEY_MONTH, tally.month).putInt(KEY_USED, tally.used).apply()
    }

    private companion object {
        const val PREFS = "meetmind_drop_allowance"
        const val KEY_MONTH = "month"
        const val KEY_USED = "used"
    }
}
