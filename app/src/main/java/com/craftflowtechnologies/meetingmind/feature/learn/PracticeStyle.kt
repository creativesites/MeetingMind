package com.craftflowtechnologies.meetingmind.feature.learn

import com.craftflowtechnologies.meetingmind.core.model.LearningActivityType

/**
 * The practice styles on the Learning home's "Practise the way exams ask" tiles. A style is a simple filter on
 * the activity type of what is due. [PastPaper] is the mixed round: every type, like the real paper.
 * The route carries it as `style=<param>`; no param means the round as it always was.
 */
enum class PracticeStyle(val param: String, private val types: Set<LearningActivityType>?) {
    WORKED("worked", setOf(LearningActivityType.WORKED_PROBLEM)),
    EXPLAIN("explain", setOf(LearningActivityType.EXPLAIN_WHY, LearningActivityType.ARGUE, LearningActivityType.APPLICATION)),
    PAST_PAPER("past", null),
    RECALL("recall", setOf(LearningActivityType.RECALL, LearningActivityType.MULTIPLE_CHOICE));

    /** True when an activity of [type] belongs in a round of this style. */
    fun accepts(type: LearningActivityType): Boolean = types == null || type in types

    companion object {
        /** The style named by a route parameter, or null for none or an unknown name. */
        fun fromParam(param: String?): PracticeStyle? = entries.firstOrNull { it.param == param }
    }
}
