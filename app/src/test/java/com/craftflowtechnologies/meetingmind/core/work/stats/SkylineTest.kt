package com.craftflowtechnologies.meetingmind.core.work.stats

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SkylineTest {
    @Test
    fun capsAtSixMostActiveAndSkipsEndedAndEmpty() {
        val projects = (1..7).map { i -> stats(projectId = "p$i", name = "P$i", scope = 10, done = 5, recentActivity = i) } +
            stats(projectId = "empty", scope = 0, done = 0, recentActivity = 99) +
            stats(projectId = "ended", status = "Done", recentActivity = 50)
        val towers = Skyline.towers(projects)
        assertEquals(6, towers.size)
        assertEquals(listOf("p7", "p6", "p5", "p4", "p3", "p2"), towers.map { it.projectId })
    }

    @Test
    fun heightIsScopeRelativeToLargestShownAndLitIsPercent() {
        val towers = Skyline.towers(
            listOf(
                stats(projectId = "big", scope = 20, done = 5, recentActivity = 2),
                stats(projectId = "small", scope = 10, done = 9, recentActivity = 1)
            )
        )
        assertEquals(1f, towers[0].heightFraction, 0.0001f)
        assertEquals(0.5f, towers[1].heightFraction, 0.0001f)
        assertEquals(0.25f, towers[0].litFraction, 0.0001f)
        assertEquals(0.9f, towers[1].litFraction, 0.0001f)
    }

    @Test
    fun driftingAndAtRiskAreCloud() {
        val towers = Skyline.towers(
            listOf(
                stats(projectId = "drift", scope = 23, done = 9, settled = 2),
                stats(projectId = "risk", high = 1),
                stats(projectId = "fine", scope = 23, done = 14)
            )
        )
        val byId = towers.associateBy { it.projectId }
        assertTrue(byId.getValue("drift").cloud)
        assertTrue(byId.getValue("risk").cloud)
        assertFalse(byId.getValue("fine").cloud)
        assertEquals(ProjectHealth.DRIFTING, byId.getValue("drift").health)
    }
}
