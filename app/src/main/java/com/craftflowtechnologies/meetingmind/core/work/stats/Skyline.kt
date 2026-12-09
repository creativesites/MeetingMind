package com.craftflowtechnologies.meetingmind.core.work.stats

/**
 * One tower on the Work home skyline. [heightFraction] is scope relative to the largest shown tower;
 * [litFraction] is the share of work done. [cloud] is true for DRIFTING and AT_RISK projects.
 */
data class SkylineTower(
    val projectId: String,
    val name: String,
    val heightFraction: Float,
    val litFraction: Float,
    val health: ProjectHealth,
    val reason: String,
    val cloud: Boolean
)

object Skyline {
    const val MAX_TOWERS = 6

    /**
     * Active projects only ([ProjectStats.active]), ranked by [ProjectStats.recentActivity] (then scope,
     * then name), capped at [MAX_TOWERS]. Heights are relative to the largest of the shown towers.
     */
    fun towers(projects: List<ProjectStats>): List<SkylineTower> {
        val shown = projects
            .filter { it.active }
            .sortedWith(
                compareByDescending<ProjectStats> { it.recentActivity }
                    .thenByDescending { it.scope }
                    .thenBy { it.name }
            )
            .take(MAX_TOWERS)
        val largest = shown.maxOfOrNull { it.scope } ?: 0
        return shown.map { p ->
            val verdict = ProjectHealthRules.assess(p)
            SkylineTower(
                projectId = p.projectId,
                name = p.name,
                heightFraction = if (largest == 0) 0f else p.scope.toFloat() / largest,
                litFraction = p.percent / 100f,
                health = verdict.health,
                reason = verdict.reason,
                cloud = verdict.health == ProjectHealth.DRIFTING || verdict.health == ProjectHealth.AT_RISK
            )
        }
    }
}
