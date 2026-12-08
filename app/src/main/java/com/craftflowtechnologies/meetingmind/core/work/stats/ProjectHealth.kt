package com.craftflowtechnologies.meetingmind.core.work.stats

/**
 * A project's health, from [ProjectHealthRules]. Labels are the words the boards use.
 */
enum class ProjectHealth(val label: String) {
    ON_TRACK("On track"),
    DRIFTING("Drifting"),
    AT_RISK("At risk"),
    STARTING("Starting"),
    ALMOST_THERE("Almost there")
}

/** The health and the one-line plain-English reason for it. */
data class HealthVerdict(val health: ProjectHealth, val reason: String)

/**
 * Deterministic health rules. The first rule that matches wins, in this order:
 *
 * 1. **AT_RISK** if any open HIGH risk exists, or if more than [OVERDUE_SHARE_AT_RISK] (25%) of open
 *    tasks are overdue and there are at least [MIN_OVERDUE_FOR_AT_RISK] (2) of them.
 * 2. **DRIFTING** if at least [SETTLED_OPEN_FOR_DRIFT] (2) commitments were settled in a meeting but their
 *    tasks are still open, or an open question is at least [STALE_QUESTION_DAYS] (14) days old.
 * 3. **ALMOST_THERE** if [ProjectStats.percent] is at least [ALMOST_THERE_PERCENT] (80).
 * 4. **STARTING** if the project is at most [STARTING_MAX_DAYS] (21) days old and at most
 *    [STARTING_MAX_DONE] (3) tasks are done.
 * 5. **ON_TRACK** otherwise.
 *
 * Only these fields are read: risksBySeverity, overdue, openTasks, settledButOpen, openQuestions,
 * percent, scope, done, ageDays. Nothing depends on the clock beyond what [ProjectStats] already holds.
 */
object ProjectHealthRules {
    const val OVERDUE_SHARE_AT_RISK = 0.25
    const val MIN_OVERDUE_FOR_AT_RISK = 2
    const val SETTLED_OPEN_FOR_DRIFT = 2
    const val STALE_QUESTION_DAYS = 14
    const val ALMOST_THERE_PERCENT = 80
    const val STARTING_MAX_DAYS = 21
    const val STARTING_MAX_DONE = 3

    fun assess(s: ProjectStats): HealthVerdict {
        val highRisks = s.risksBySeverity["HIGH"] ?: 0
        val overdueShare = if (s.openTasks == 0) 0.0 else s.overdue.toDouble() / s.openTasks
        val staleQuestion = s.openQuestions.firstOrNull { it.ageDays >= STALE_QUESTION_DAYS }
        return when {
            highRisks > 0 -> HealthVerdict(
                ProjectHealth.AT_RISK, "${plural(highRisks, "high risk", "high risks")} still open."
            )
            s.overdue >= MIN_OVERDUE_FOR_AT_RISK && overdueShare > OVERDUE_SHARE_AT_RISK -> HealthVerdict(
                ProjectHealth.AT_RISK, "${s.overdue} of ${s.openTasks} open tasks are past due."
            )
            s.settledButOpen >= SETTLED_OPEN_FOR_DRIFT -> HealthVerdict(
                ProjectHealth.DRIFTING, "${s.settledButOpen} tasks were settled in a meeting but are still open."
            )
            staleQuestion != null -> HealthVerdict(
                ProjectHealth.DRIFTING, "A question has been open ${staleQuestion.ageDays} days."
            )
            s.percent >= ALMOST_THERE_PERCENT -> HealthVerdict(
                ProjectHealth.ALMOST_THERE, "${s.done} of ${s.scope} tasks done, ${s.scope - s.done} to go."
            )
            s.ageDays <= STARTING_MAX_DAYS && s.done <= STARTING_MAX_DONE -> HealthVerdict(
                ProjectHealth.STARTING, "${s.done} of ${s.scope} tasks done, ${s.ageDays} days in."
            )
            else -> HealthVerdict(ProjectHealth.ON_TRACK, "${s.percent}% done, ${s.done} of ${s.scope} tasks.")
        }
    }
}
