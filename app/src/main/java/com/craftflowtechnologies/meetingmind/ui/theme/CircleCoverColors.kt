package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The painted cover a circle wears until someone sets a cover image: a field at sunrise with two
 * trees. The sky's warmth follows the circle's space, so faith, work, study and community circles
 * are told apart at a glance. Content colours: the same in both themes.
 */
data class CircleCoverPalette(
    val skyTop: Color,
    val skyMid: Color,
    val skyLow: Color,
    val sun: Color,
    val field: Color,
    val fieldNear: Color,
    val tree: Color
)

object CircleCoverColors {
    private val Faith = CircleCoverPalette(
        Color(0xFFF5D49A), Color(0xFFF2C27D), Color(0xFFB7A15A), Color(0xFFFFF6DA), Color(0xFF8A9446), Color(0xFF6F7E3C), Color(0xFF4B3B24)
    )
    private val Work = CircleCoverPalette(
        Color(0xFFC9B5E8), Color(0xFFE9A9A0), Color(0xFF9A7A9E), Color(0xFFFFEEDD), Color(0xFF7D6290), Color(0xFF6B4E7A), Color(0xFF3E2A4A)
    )
    private val Study = CircleCoverPalette(
        Color(0xFFF3D9CF), Color(0xFFE6C3B4), Color(0xFFA9AFC6), Color(0xFFFFF4E6), Color(0xFF8A97B5), Color(0xFF6E7C9C), Color(0xFF3F4660)
    )
    private val Community = CircleCoverPalette(
        Color(0xFFD9E8C8), Color(0xFFA8C9A0), Color(0xFF6F9A66), Color(0xFFFFF8E0), Color(0xFF4F7B4A), Color(0xFF3E6A3A), Color(0xFF2D4A2C)
    )

    fun forSpace(space: String?, template: String?): CircleCoverPalette {
        val s = space?.lowercase().orEmpty()
        val t = template.orEmpty()
        return when {
            s == "work" || t in setOf("project_team", "client_engagement", "exec_board", "department", "custom_work") -> Work
            s == "learning" || t in setOf("study_group", "course_cohort", "exam_prep_room", "custom_learning") -> Study
            s == "general" || s == "community" || t in setOf("friends_group", "community_club", "book_club", "custom_general") -> Community
            else -> Faith
        }
    }

    /** A glass button over a cover photo: frosted dark, so it reads on any picture. */
    val Glass = Color(0x3D0B0D12)
    val GlassLine = Color(0x33FFFFFF)
    /** The badge for new things on a cover. */
    val NewBadge = Color(0xFFFFE39A)
    val NewBadgeInk = Color(0xFF5A3A06)
}
