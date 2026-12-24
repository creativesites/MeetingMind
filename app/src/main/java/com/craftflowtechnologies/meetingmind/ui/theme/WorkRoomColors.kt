package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * The Work pages' paper (design/work-next/style.css): warm paper by day, deep indigo with a lamp's
 * gold at night. The pages stand under a small world, so they keep their own paper.
 */
@Immutable
data class WorkRoom(
    val isDark: Boolean,
    val paper: Color,
    val card: Color,
    val ink: Color,
    val soft: Color,
    val line: Color,
    val accent: Color,
    val primary: Color,
    val onPrimary: Color,
    val bad: Color,
    val warn: Color,
    val warnBg: Color,
    val ok: Color,
    val scrim: Color,
    /** The Professional view: white pages, hairlines, no shadows. */
    val pro: Boolean = false,
    /** Behind a side menu or a quiet block. */
    val fill: Color = paper
)

object WorkRoomColors {
    private val Day = WorkRoom(
        isDark = false,
        paper = Color(0xFFFAF7F1), card = Color(0xFFFFFFFF), ink = Color(0xFF1F1C3D), soft = Color(0xFF65627F),
        line = Color(0xFFE8E3D8), accent = Color(0xFF4B46C4), primary = Color(0xFF25224B), onPrimary = Color(0xFFFFFFFF),
        bad = Color(0xFFC2303A), warn = Color(0xFF8A5009), warnBg = Color(0xFFFDF0D5), ok = Color(0xFF25743D),
        scrim = Color(0x730C081E)
    )
    private val Night = WorkRoom(
        isDark = true,
        paper = Color(0xFF141529), card = Color(0xFF1E2040), ink = Color(0xFFF1EEFF), soft = Color(0xFFAEAAD2),
        line = Color(0xFF32345C), accent = Color(0xFFB4B1FF), primary = Color(0xFFF2BC55), onPrimary = Color(0xFF231C08),
        bad = Color(0xFFFF8C93), warn = Color(0xFFF2BC55), warnBg = Color(0xFF3A2F14), ok = Color(0xFF7FD79A),
        scrim = Color(0x8C04021A)
    )

    private val ProDay = Day.copy(
        pro = true, paper = Color(0xFFFFFFFF), ink = Color(0xFF17171F), soft = Color(0xFF60606D), line = Color(0xFFE4E4EA),
        primary = Color(0xFF4B46C4), warnBg = Color(0xFFFFF6E0), fill = Color(0xFFF5F5F8)
    )
    private val ProNight = Night.copy(
        pro = true, paper = Color(0xFF131318), card = Color(0xFF1A1A21), ink = Color(0xFFF0F0F5), soft = Color(0xFFA5A5B3), line = Color(0xFF2C2C36),
        accent = Color(0xFFB9B6FF), primary = Color(0xFFB9B6FF), onPrimary = Color(0xFF16143A), fill = Color(0xFF1F1F28)
    )

    fun of(dark: Boolean, pro: Boolean = false): WorkRoom = when {
        pro -> if (dark) ProNight else ProDay
        dark -> Night
        else -> Day
    }

    /** People keep one of these clothes, in the world and on their face in a list. */
    val People: List<Color> = listOf(
        Color(0xFF7C5AC8), Color(0xFF2F8F6B), Color(0xFFC9744F), Color(0xFF2F6F9F), Color(0xFF8A66CC), Color(0xFFB0586E)
    )

    /** White text on a face. */
    val OnFace = Color(0xFFFFFFFF)
    val SwitchThumb = Color(0xFFFFFFFF)
}
