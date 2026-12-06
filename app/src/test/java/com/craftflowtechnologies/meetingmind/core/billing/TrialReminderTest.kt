package com.craftflowtechnologies.meetingmind.core.billing

import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class TrialReminderTest {
    private val zone: ZoneId = ZoneId.of("UTC")
    private val day = TrialTerms.DAY_MS

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int = 0): Long =
        LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()

    /** A running yearly trial that ends at [end]; the store will renew it. */
    private fun trial(end: Long, now: Long, willRenew: Boolean = true): TrialInfo? =
        TrialStatus.of(Entitlements(Plan.PRO, EntitlementState.TRIAL, end, willRenew, now), now)

    private fun quiet(start: Int, end: Int, on: Boolean = true) =
        WorkSettings(quietHoursOn = on, quietStartMinute = start, quietEndMinute = end)

    @Test fun `the trial is fourteen days and the reminder is two days before it ends`() {
        assertEquals(14, TrialTerms.DAYS)
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 14 * day)!!
        assertEquals(end - 2 * day, t.remindAtMs)
        assertEquals(2, trial(end, t.remindAtMs)!!.daysLeft)
    }

    @Test fun `the reminder is due at its own time when that is still ahead`() {
        val end = at(2026, 12, 20, 9)
        val now = end - 13 * day
        val t = trial(end, now)!!
        assertEquals(t.remindAtMs, TrialReminderTiming.fireAtMs(t, now, null, zone))
    }

    @Test fun `a reminder that is already due goes out now, while the trial still runs`() {
        val end = at(2026, 12, 20, 9)
        val now = end - 1 * day
        val t = trial(end, now)!!
        assertEquals(now, TrialReminderTiming.fireAtMs(t, now, null, zone))
    }

    @Test fun `nothing is sent once the trial has ended`() {
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 5 * day)!!
        assertNull(TrialReminderTiming.fireAtMs(t, end, null, zone))
        assertNull(TrialReminderTiming.fireAtMs(t, end + day, null, zone))
    }

    @Test fun `a reminder in quiet hours moves to the end of quiet hours`() {
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 5 * day)!!
        // Quiet 22:00 to 08:00. Make the reminder land at 22:30.
        val tt = t.copy(remindAtMs = at(2026, 12, 18, 22, 30))
        val fire = TrialReminderTiming.fireAtMs(tt, tt.remindAtMs - day, quiet(22 * 60, 8 * 60), zone)
        assertEquals(at(2026, 12, 19, 8, 0), fire)
    }

    @Test fun `early morning quiet hours end the same day`() {
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 5 * day)!!
        val tt = t.copy(remindAtMs = at(2026, 12, 18, 3, 0))
        assertEquals(at(2026, 12, 18, 8, 0), TrialReminderTiming.fireAtMs(tt, tt.remindAtMs - day, quiet(22 * 60, 8 * 60), zone))
    }

    @Test fun `a daytime quiet window that does not cross midnight is respected`() {
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 5 * day)!!
        val tt = t.copy(remindAtMs = at(2026, 12, 18, 13, 30))
        assertEquals(at(2026, 12, 18, 14, 0), TrialReminderTiming.fireAtMs(tt, tt.remindAtMs - day, quiet(13 * 60, 14 * 60), zone))
    }

    @Test fun `when quiet hours would push the reminder past the charge it stays in place`() {
        val end = at(2026, 12, 18, 23, 0)
        val t = trial(end, end - 5 * day)!!
        val tt = t.copy(remindAtMs = at(2026, 12, 18, 22, 0))
        // Quiet ends at 08:00 on the 19th, after the trial ends at 23:00 on the 18th.
        assertEquals(tt.remindAtMs, TrialReminderTiming.fireAtMs(tt, tt.remindAtMs - 1000, quiet(22 * 60, 8 * 60), zone))
    }

    @Test fun `quiet hours switched off change nothing`() {
        val end = at(2026, 12, 20, 9)
        val t = trial(end, end - 5 * day)!!
        val tt = t.copy(remindAtMs = at(2026, 12, 18, 22, 30))
        assertEquals(tt.remindAtMs, TrialReminderTiming.fireAtMs(tt, tt.remindAtMs - 1000, quiet(22 * 60, 8 * 60, on = false), zone))
    }

    @Test fun `quiet end is the next occurrence after the moment`() {
        assertEquals(LocalDateTime.of(2026, 12, 19, 8, 0), TrialReminderTiming.quietEndAfter(LocalDateTime.of(2026, 12, 18, 23, 0), 8 * 60))
        assertEquals(LocalDateTime.of(2026, 12, 18, 8, 0), TrialReminderTiming.quietEndAfter(LocalDateTime.of(2026, 12, 18, 3, 0), 8 * 60))
    }

    @Test fun `a trial the person cancelled, or a paid plan, gets no reminder`() {
        val now = at(2026, 12, 10, 9)
        val end = now + 4 * day
        assertNull(TrialReminderTiming.trialToRemind(Entitlements(Plan.PRO, EntitlementState.TRIAL, end, false, now), now))
        assertNull(TrialReminderTiming.trialToRemind(Entitlements(Plan.PRO, EntitlementState.ACTIVE, end, true, now), now))
        assertNull(TrialReminderTiming.trialToRemind(Entitlements(), now))
        val running = TrialReminderTiming.trialToRemind(Entitlements(Plan.PRO, EntitlementState.TRIAL, end, true, now), now)
        assertEquals(end, running?.endsAtMs)
    }
}
