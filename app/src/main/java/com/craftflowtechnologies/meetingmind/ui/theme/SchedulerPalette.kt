package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Scheduler's fixed colours from design/work-agents/Scheduler.dc.html: the amber of the picked
 * slot and the focus block, the dark prompt card, the booked wash. Literal colours live in ui/theme
 * only (ColorLiteralGuardTest), so the Scheduler screen reads them from here.
 */
object SchedulerPalette {
    val Amber: Color = Color(0xFFF5B84B)
    val AmberWash: Color = Color(0xFFFFF7E8)
    val AmberInk: Color = Color(0xFF2A1B05)
    val AmberOrbLight: Color = Color(0xFFFFE2A8)
    val AmberOrbDark: Color = Color(0xFFD98E1F)
    val FocusInk: Color = Color(0xFF92400E)
    val PromptCard: Color = Color(0xFF111127)
    val BlockWash: Color = Color(0xFFE0E7FF)
    val BlockInk: Color = Color(0xFF312E81)
    val Indigo: Color = Color(0xFF4F46E5)
    val IndigoInk: Color = Color(0xFF4338CA)
    val BookedWash: Color = Color(0xFFECFDF5)
    val BookedInk: Color = Color(0xFF065F46)
    val BookedBody: Color = Color(0xFF064E3B)
    val BookedBorder: Color = Color(0xFFA7F3D0)
    val OnTime: Color = Color(0xFF15803D)
    /** Text and fills on the indigo and dark prompt surfaces. */
    val OnDark: Color = Color(0xFFFFFFFF)
}
