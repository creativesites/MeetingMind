package com.craftflowtechnologies.meetingmind.core.work

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Quiet hours (which may cross midnight), the per-event Prepare switch, and the nudge setting's JSON. Plain JVM:
 * the rules are pure functions over [WorkSettings] and java.time. 7 October 2026 is a Wednesday.
 */
class QuietHoursAndPrepSwitchTest {
    private val zone = ZoneId.systemDefault()
    private fun at(h: Int, m: Int = 0, day: Int = 7) = LocalDateTime.of(2026, 10, day, h, m)
    private fun ms(t: LocalDateTime) = t.atZone(zone).toInstant().toEpochMilli()

    private val client = WorkSettings()
    private val quiet1800to0800 = client.copy(quietHoursOn = true, quietStartMinute = 18 * 60, quietEndMinute = 8 * 60)
    private val quiet2000to0700 = client.copy(quietHoursOn = true, quietStartMinute = 20 * 60, quietEndMinute = 7 * 60)

    // ------------------------------------------------------------------ quiet hours

    @Test fun quietHoursOffMeansNoWindow() {
        assertFalse(WorkWindow.inQuietHours(client, 22 * 60))
        assertFalse(WorkWindow.inQuietHours(client, 3 * 60))
    }

    @Test fun aWindowThatCrossesMidnightCoversBothEnds() {
        // 18:00 to 08:00: the evening and the night are quiet, the middle of the day is not.
        assertFalse(WorkWindow.inQuietHours(quiet1800to0800, 17 * 60 + 59))
        assertTrue(WorkWindow.inQuietHours(quiet1800to0800, 18 * 60))        // the first minute is quiet
        assertTrue(WorkWindow.inQuietHours(quiet1800to0800, 23 * 60 + 59))
        assertTrue(WorkWindow.inQuietHours(quiet1800to0800, 0))               // just after midnight
        assertTrue(WorkWindow.inQuietHours(quiet1800to0800, 8 * 60 - 1))
        assertFalse(WorkWindow.inQuietHours(quiet1800to0800, 8 * 60))        // the end is not quiet
        assertFalse(WorkWindow.inQuietHours(quiet1800to0800, 12 * 60))
    }

    @Test fun aSecondWindowCrossingMidnightWorksToo() {
        assertTrue(WorkWindow.inQuietHours(quiet2000to0700, 20 * 60))
        assertTrue(WorkWindow.inQuietHours(quiet2000to0700, 6 * 60 + 59))
        assertFalse(WorkWindow.inQuietHours(quiet2000to0700, 7 * 60))
        assertFalse(WorkWindow.inQuietHours(quiet2000to0700, 19 * 60 + 59))
    }

    @Test fun aWindowWithoutMidnightInsideItWorks() {
        val afternoon = client.copy(quietHoursOn = true, quietStartMinute = 13 * 60, quietEndMinute = 14 * 60)
        assertTrue(WorkWindow.inQuietHours(afternoon, 13 * 60 + 30))
        assertFalse(WorkWindow.inQuietHours(afternoon, 14 * 60))
        assertFalse(WorkWindow.inQuietHours(afternoon, 2 * 60))
    }

    @Test fun equalStartAndEndMeansNoWindow() {
        val none = client.copy(quietHoursOn = true, quietStartMinute = 9 * 60, quietEndMinute = 9 * 60)
        assertFalse(WorkWindow.inQuietHours(none, 9 * 60))
        assertFalse(WorkWindow.inQuietHours(none, 0))
    }

    @Test fun quietHoursSilenceEveryNudgeInside() {
        // Wednesday 10:00 is inside working hours and outside the quiet window: open.
        assertTrue(WorkWindow.open(quiet1800to0800, at(10)))
        // Inside working hours but inside a quiet window that covers them: closed.
        val daytime = client.copy(quietHoursOn = true, quietStartMinute = 9 * 60, quietEndMinute = 11 * 60)
        assertFalse(WorkWindow.open(daytime, at(10)))
        assertFalse(WorkWindow.openForReview(daytime.copy(weeklyReviewDay = 4), at(10)))
        assertTrue(WorkWindow.openForReview(daytime.copy(weeklyReviewDay = 4), at(12)))
    }

    @Test fun morningPrepAndStartNowAreSilencedInQuietHours() {
        val s = quiet1800to0800.copy(workStartMinute = 0, workEndMinute = 24 * 60 - 1, notifyStartNow = true)
        val night = at(23, 0)
        assertNull(WorkNotices.morning(s, night, MorningFacts(2, "Acme", "10:30", 3, 1)))
        val e = PulseEvent("e1@1", "Acme", ms(night.plusMinutes(5)), ms(night.plusMinutes(35)), listOf("Ana"))
        assertNull(WorkNotices.prep(s, night, e, PulseDayLine(e, 1, 0, 0, 0, "Ana", false), zone))
        assertNull(WorkNotices.startNow(s, night, e.copy(begin = ms(night)), "MEETING", zone))
        assertNull(WorkNotices.weekly(s.copy(weeklyReviewDay = 7), at(19, 0, day = 10), 1, 1))
    }

    // ------------------------------------------------------------------ the per-event Prepare switch

    private val soon = PulseEvent("evt-1", "Design sync", ms(at(9, 30)), ms(at(10, 15)), listOf("Thandi"))
    private val now = at(9, 0)
    private val known = PulseDayLine(soon, 1, 0, 0, 0, "Thandi", firstMeeting = false)
    private val stranger = PulseDayLine(soon, 0, 0, 0, 0, null, firstMeeting = true)

    @Test fun theDecisionFollowsTheGlobalSettingWhenThereIsNoSwitch() {
        assertTrue(PrepReminders.shouldPrep(null, globalOn = true, hasKnownPeople = true))
        assertFalse(PrepReminders.shouldPrep(null, globalOn = true, hasKnownPeople = false))
        assertFalse(PrepReminders.shouldPrep(null, globalOn = false, hasKnownPeople = true))
    }

    @Test fun anOnSwitchFiresEvenForStrangersAndWhenGloballyOff() {
        assertTrue(PrepReminders.shouldPrep(true, globalOn = false, hasKnownPeople = false))
        assertTrue(PrepReminders.shouldPrep(true, globalOn = true, hasKnownPeople = false))
    }

    @Test fun anOffSwitchNeverFires() {
        assertFalse(PrepReminders.shouldPrep(false, globalOn = true, hasKnownPeople = true))
        assertFalse(PrepReminders.shouldPrep(false, globalOn = false, hasKnownPeople = false))
    }

    @Test fun remindAtIsTheBeginLessTheLead() {
        assertEquals(ms(at(9, 15)), PrepReminders.remindAt(ms(at(9, 30)), 15))
        assertEquals(ms(at(9, 20)), PrepReminders.remindAt(ms(at(9, 30)), 10))
    }

    @Test fun prepNoticeRespectsTheSwitchThroughWorkNotices() {
        // Ten minutes before, with a lead of 15 and a stranger: only an on switch gives a reminder.
        val begin = at(9, 10)
        val e = soon.copy(begin = ms(begin), end = ms(begin.plusMinutes(45)))
        val off = client.copy(notifyPrep = true)
        assertNull(WorkNotices.prep(off, now, e, stranger, zone, override = null))
        assertNotNull(WorkNotices.prep(off, now, e, stranger, zone, override = true))
        assertNotNull(WorkNotices.prep(off, now, e, known, zone, override = null))
        assertNull(WorkNotices.prep(off, now, e, known, zone, override = false))
        // Globally off, a switch on still fires for this one event.
        assertNotNull(WorkNotices.prep(client.copy(notifyPrep = false), now, e, known, zone, override = true))
        assertNull(WorkNotices.prep(client.copy(notifyPrep = false), now, e, known, zone, override = null))
    }

    @Test fun prepNoticeWithAnOnSwitchStillWaitsForItsWindowAndQuietHours() {
        val far = soon.copy(begin = ms(at(10, 0)))
        assertNull(WorkNotices.prep(client, now, far, stranger, zone, override = true)) // 60 min away, lead 15
        val quietNow = at(19, 0)
        val e = soon.copy(begin = ms(quietNow.plusMinutes(10)))
        assertNull(WorkNotices.prep(quiet1800to0800, quietNow, e, known, zone, override = true))
    }

    @Test fun theStoreEncodesAndDecodesAChoice() {
        assertEquals(true, PrepReminders.decode(PrepReminders.encode(true, 1_000L)))
        assertEquals(false, PrepReminders.decode(PrepReminders.encode(false, 1_000L)))
        assertNull(PrepReminders.decode(null))
        assertNull(PrepReminders.decode("garbage"))
        assertEquals(1_000L, PrepReminders.beginOf(PrepReminders.encode(true, 1_000L)))
    }

    @Test fun oldRecordsArePrunedAndUnreadableOnesToo() {
        val now = ms(at(12, 0))
        val fresh = PrepReminders.encode(true, now - 3_600_000L)
        val dayOld = PrepReminders.encode(true, now - PrepReminders.KEEP_MS - 1)
        assertFalse(PrepReminders.isStale(fresh, now))
        assertTrue(PrepReminders.isStale(dayOld, now))
        assertTrue(PrepReminders.isStale("garbage", now))
        assertTrue(PrepReminders.isStale(null, now))
    }

    // ------------------------------------------------------------------ settings JSON

    @Test fun theNewFieldsSurviveTheirJson() {
        val s = WorkSettings(quietHoursOn = true, quietStartMinute = 20 * 60, quietEndMinute = 7 * 60, suggestNudges = false)
        assertEquals(s, WorkSettings.fromJson(s.toJson()))
    }

    @Test fun settingsSavedBeforeTheseFieldsReadAsTheDefaults() {
        val old = WorkSettings.fromJson("""{"profile":"CLIENT_WORK","nPrep":true}""")
        assertFalse(old.quietHoursOn)
        assertEquals(18 * 60, old.quietStartMinute)
        assertEquals(8 * 60, old.quietEndMinute)
        assertTrue(old.suggestNudges)
    }
}
