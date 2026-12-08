package com.craftflowtechnologies.meetingmind.core.work.stats

import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectHealthRulesTest {
    @Test
    fun highRiskIsAtRiskFirst() {
        val v = ProjectHealthRules.assess(stats(high = 1, settled = 3, scope = 10, done = 9))
        assertEquals(ProjectHealth.AT_RISK, v.health)
        assertEquals("1 high risk still open.", v.reason)
    }

    @Test
    fun overdueShareOverQuarterAndAtLeastTwoIsAtRisk() {
        val v = ProjectHealthRules.assess(stats(scope = 10, done = 6, overdue = 2))
        assertEquals(ProjectHealth.AT_RISK, v.health)
        assertEquals("2 of 4 open tasks are past due.", v.reason)
    }

    @Test
    fun oneOverdueTaskAloneIsNotAtRisk() {
        assertEquals(ProjectHealth.ON_TRACK, ProjectHealthRules.assess(stats(scope = 10, done = 4, overdue = 1)).health)
    }

    @Test
    fun twoSettledButOpenIsDrifting() {
        val v = ProjectHealthRules.assess(stats(scope = 23, done = 9, settled = 2))
        assertEquals(ProjectHealth.DRIFTING, v.health)
        assertEquals("2 tasks were settled in a meeting but are still open.", v.reason)
    }

    @Test
    fun nineDayOldQuestionAloneIsNotDrifting() {
        assertEquals(ProjectHealth.ON_TRACK, ProjectHealthRules.assess(stats(scope = 23, done = 14, questionAgeDays = 9)).health)
    }

    @Test
    fun fourteenDayOldQuestionIsDrifting() {
        val v = ProjectHealthRules.assess(stats(scope = 10, done = 5, questionAgeDays = 14))
        assertEquals(ProjectHealth.DRIFTING, v.health)
        assertEquals("A question has been open 14 days.", v.reason)
    }

    @Test
    fun eightyPercentIsAlmostThere() {
        val v = ProjectHealthRules.assess(stats(scope = 11, done = 9, ageDays = 90))
        assertEquals(ProjectHealth.ALMOST_THERE, v.health)
        assertEquals("9 of 11 tasks done, 2 to go.", v.reason)
    }

    @Test
    fun youngProjectWithFewDoneIsStarting() {
        val v = ProjectHealthRules.assess(stats(scope = 9, done = 2, ageDays = 10))
        assertEquals(ProjectHealth.STARTING, v.health)
        assertEquals("2 of 9 tasks done, 10 days in.", v.reason)
    }

    @Test
    fun oldProjectWithFewDoneIsNotStarting() {
        assertEquals(ProjectHealth.ON_TRACK, ProjectHealthRules.assess(stats(scope = 9, done = 2, ageDays = 60)).health)
    }

    @Test
    fun midProgressProjectIsOnTrack() {
        val v = ProjectHealthRules.assess(stats(scope = 23, done = 14, ageDays = 60))
        assertEquals(ProjectHealth.ON_TRACK, v.health)
        assertEquals("61% done, 14 of 23 tasks.", v.reason)
    }

    @Test
    fun labelsMatchTheBoards() {
        assertEquals("On track", ProjectHealth.ON_TRACK.label)
        assertEquals("Almost there", ProjectHealth.ALMOST_THERE.label)
    }
}
