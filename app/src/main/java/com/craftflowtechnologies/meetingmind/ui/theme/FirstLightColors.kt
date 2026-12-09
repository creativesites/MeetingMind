package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color
import com.craftflowtechnologies.meetingmind.core.timeline.SkyPhase

/**
 * One sky of the First Light hero (design/home-first-light): a three-stop wash that ends in the page's own background,
 * the light (sun or moon) with its halo, and the far ridge. The page's ink is the theme's ink in every sky, so text is
 * dark on the paper skies and light on the deep ones.
 */
data class FirstLightSky(
    val top: Color,
    val middle: Color,
    /** The light's centre and edge: a soft disc, never a hard circle. */
    val discLight: Color,
    val discBody: Color,
    val halo: Color,
    /** The one ridge behind the page's edge. */
    val ridge: Color,
    /** 0..1: how much of the star field shows. Only the deep skies have stars. */
    val stars: Float = 0f
)

/**
 * The twelve skies: six parts of the day, each painted twice. "Paper skies" for the light theme are washes of colour on
 * warm paper; night there is moonlit paper, never a dark sky. "Deep skies" for the dark theme are the cinematic set.
 * Neither set is the other inverted.
 */
object FirstLightColors {

    fun sky(phase: SkyPhase, dark: Boolean): FirstLightSky = if (dark) deep(phase) else paper(phase)

    private fun paper(phase: SkyPhase): FirstLightSky = when (phase) {
        SkyPhase.DAWN -> FirstLightSky(
            top = Color(0xFFEDE6F3), middle = Color(0xFFFBE4D6),
            discLight = Color(0xFFFFE9D9), discBody = Color(0xFFF6B08A), halo = Color(0x8CF6B08A), ridge = Color(0xFFF0D9CF)
        )
        SkyPhase.MORNING -> FirstLightSky(
            top = Color(0xFFE6EEF6), middle = Color(0xFFFBF0DC),
            discLight = Color(0xFFFFF3D6), discBody = Color(0xFFF9C56B), halo = Color(0x8CF9C56B), ridge = Color(0xFFEADFCB)
        )
        SkyPhase.DAY -> FirstLightSky(
            top = Color(0xFFE1ECF8), middle = Color(0xFFF4F3EA),
            discLight = Color(0xFFFFF8E3), discBody = Color(0xFFFBD98B), halo = Color(0x80FBD98B), ridge = Color(0xFFE2E6DC)
        )
        SkyPhase.GOLDEN -> FirstLightSky(
            top = Color(0xFFF4E8DC), middle = Color(0xFFF9D9C0),
            discLight = Color(0xFFFFE1BF), discBody = Color(0xFFF29E5C), halo = Color(0x80F29E5C), ridge = Color(0xFFF1D6BE)
        )
        SkyPhase.DUSK -> FirstLightSky(
            top = Color(0xFFE8E2F3), middle = Color(0xFFF6D9D8),
            discLight = Color(0xFFFFD9CC), discBody = Color(0xFFE8866E), halo = Color(0x73E8866E), ridge = Color(0xFFEAD3DB)
        )
        SkyPhase.NIGHT -> FirstLightSky(
            top = Color(0xFFE1E4F1), middle = Color(0xFFF1EEF3),
            discLight = Color(0xFFFFFFFF), discBody = Color(0xFFE6E9F8), halo = Color(0xE6C9CDEA), ridge = Color(0xFFE0E1ED)
        )
    }

    private fun deep(phase: SkyPhase): FirstLightSky = when (phase) {
        SkyPhase.DAWN -> FirstLightSky(
            top = Color(0xFF121833), middle = Color(0xFF3A2A4A),
            discLight = Color(0xFFFFD9C7), discBody = Color(0xFFF2A48B), halo = Color(0x66F2A48B), ridge = Color(0xFF241F3C), stars = 0.35f
        )
        SkyPhase.MORNING -> FirstLightSky(
            top = Color(0xFF0E2036), middle = Color(0xFF1F3B54),
            discLight = Color(0xFFFFF0CF), discBody = Color(0xFFF7D08A), halo = Color(0x5CF7D08A), ridge = Color(0xFF16293D)
        )
        SkyPhase.DAY -> FirstLightSky(
            top = Color(0xFF0D1F34), middle = Color(0xFF18364E),
            discLight = Color(0xFFFFF6DD), discBody = Color(0xFFFFE2A6), halo = Color(0x52FFE2A6), ridge = Color(0xFF13273A)
        )
        SkyPhase.GOLDEN -> FirstLightSky(
            top = Color(0xFF1A172F), middle = Color(0xFF4A2A33),
            discLight = Color(0xFFFFDDB5), discBody = Color(0xFFF4A261), halo = Color(0x66F4A261), ridge = Color(0xFF2A1C2C)
        )
        SkyPhase.DUSK -> FirstLightSky(
            top = Color(0xFF141332), middle = Color(0xFF3B2147),
            discLight = Color(0xFFFFCFC4), discBody = Color(0xFFE9837A), halo = Color(0x5CE9837A), ridge = Color(0xFF221733), stars = 0.4f
        )
        SkyPhase.NIGHT -> FirstLightSky(
            top = Color(0xFF070B16), middle = Color(0xFF141D38),
            discLight = Color(0xFFFFFFFF), discBody = Color(0xFFCFD8FF), halo = Color(0x6B6E7DE6), ridge = Color(0xFF111930), stars = 1f
        )
    }

    /** The star field on the deep skies. */
    val Star = Color(0xFFFFFFFF)

    /** The small dot on the hero's action when it starts a recording. */
    val RecordDot = Color(0xFFE5484D)

    // The companion's stage: one deep room and one paper room, lit from above by the companion's own light.
    val StageDeepTop = Color(0xFF1B2550)
    val StageDeepBottom = Color(0xFF0C111B)
    val StagePaperTop = Color(0xFFE9E6F6)
    val StagePaperBottom = Color(0xFFFAFAF9)
    val StageHaloDeep = Color(0x736E7DE6)
    val StageHaloPaper = Color(0xB3C9CDEA)
}
