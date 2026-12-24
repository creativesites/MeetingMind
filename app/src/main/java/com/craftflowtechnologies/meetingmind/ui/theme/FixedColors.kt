package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Colours for content drawn on a fixed dark backdrop (the prayer room, the testimony cards). They do not follow the
 * light or dark theme on purpose: the backdrop is dark in both. Values are the exact ones those screens always used.
 */
val FixedWhite: Color = Color.White

/** The live prayer room's aurora and accents. */
object PrayRoomColors {
    val Ink = Color(0xFF07060F)
    val Gold = Color(0xFFF6D365)
    val Amber = Color(0xFFE8A33A)
    val Cyan = Color(0xFF5EE7FF)
    val Indigo = Color(0xFF6366F1)
    val Violet = Color(0xFFA78BFA)
    val Rose = Color(0xFFF472B6)
    val Night = Color(0xFF1E1B4B)
    val Sky = Color(0xFF0EA5E9)
    val Slate = Color(0xFF64748B)
    val SlateDeep = Color(0xFF334155)
    val Red = Color(0xFFEF4444)
    val Blush = Color(0xFFFCA5A5)
    /** Pray with me's clearing: the sky before it draws, the sheet over it, the unlit and filling button. */
    val Dusk = Color(0xFF0E0B1A)
    val Sheet = Color(0xEB181330)
    val Unlit = Color(0xFF3A3550)
    val Kindle = Color(0xFFFF9F4A)
}

/**
 * The Today home's illustrated tiles. Their artwork is light in both themes, so the ink drawn on it stays dark in
 * both too, the same reasoning as [PrayRoomColors].
 */
object BentoColors {
    val Ink = Color(0xFF1C1F2A)
    val InkSoft = Color(0xFF4A4560)
    val Paper = Color(0xFFFFFFFF)
    val Violet = Color(0xFF6D5FD0)
    val GoldInk = Color(0xFF7A4F24)
    val GoldText = Color(0xFF6B5A44)
    val GoldPill = Color(0xFF5B3F1F)
    val ClayInk = Color(0xFF7A4F3A)
    val ClayText = Color(0xFF5D5249)
    val TealInk = Color(0xFF2F6F6A)
    val TealText = Color(0xFF355E5A)
    val CircleGold = Color(0xFFF5C86B)
    val CircleLilac = Color(0xFFC9BDE6)
    val CircleMint = Color(0xFF9FD1C9)
    val IndigoInk = Color(0xFF3F3A74)
    val BrownInk = Color(0xFF6B4A3A)
    val BrownText = Color(0xFF6B5A4E)
    val PrayerScrim = Color(0xFF1C1A44)
    /** The Today plan card's hairline border, and the ring around each plan row's checkbox. */
    val PlanBorder = Color(0xFFECEBF3)
    val PlanRing = Color(0xFFC9C4E3)
}

/**
 * The Bible home's Continue hero: a fixed deep indigo card with parchment type and gold, the same in both themes.
 */
object BibleColors {
    val Parchment = Color(0xFFFBF6EC)
    val Indigo = Color(0xFF1F1B2D)
    val IndigoLift = Color(0xFF3A3370)
    val GoldLight = Color(0xFFE7B35A)
}

/** The artwork behind the Today home's illustrated tiles (drawn in code, see feature/today/home/BentoScenes.kt). */
object BentoArtColors {
    // Faith: sunrise over lavender hills.
    val SunriseTop = Color(0xFFF9E6D8)
    val SunriseMid = Color(0xFFEFDCEA)
    val SunriseLow = Color(0xFFDCD3F2)
    val SunGlow = Color(0xFFFFF6D8)
    val SunDisc = Color(0xFFFFF3CF)
    val HillLight = Color(0xFFC9BDE6)
    val HillMid = Color(0xFFA99BD6)
    val HillDeep = Color(0xFF8A7CC6)

    // Devotional: warm paper, a beam of light, an open book.
    val PaperCenter = Color(0xFFFFFAF0)
    val PaperEdge = Color(0xFFEEDCC0)
    val Beam = Color(0xFFFFF8EA)
    val BookEdge = Color(0xFFA7784A)

    // Prayer: night sky, crescent moon, stars.
    val NightTop = Color(0xFF241F52)
    val NightLow = Color(0xFF5A4F9A)
    val MoonGlow = Color(0xFFF6E7B8)
    val Moon = Color(0xFFF6EED8)
    val MoonCut = Color(0xFF2E2A62)
    val NightHill = Color(0xFF1C1A44)

    // Create: watercolour blooms.
    val Watercolor = Color(0xFFF4EFE9)
    val BloomClay = Color(0xFFF2B8A2)
    val BloomSage = Color(0xFFB9D8CF)
    val BloomGold = Color(0xFFF6DC9C)

    // Circles: rings and a member.
    val CirclePaper = Color(0xFFEEF5F3)
    val Ring = Color(0xFF5FA7A0)

    // Work: dot grid and trend line.
    val Dot = Color(0xFFB9B3D6)

    // Personal: a window and a plant.
    val WallTop = Color(0xFFFBF1E6)
    val WallBottom = Color(0xFFEEDCCB)
    val Arch = Color(0xFFFFFAF2)
    val ArchEdge = Color(0xFFE0CDB9)
    val Mullion = Color(0xFFE8D8C6)
    val LeafSoft = Color(0xFF9FC7B0)
    val LeafGreen = Color(0xFF7FB59B)

    // Journal: ruled paper.
    val RuledPaper = Color(0xFFF8F4EA)
    val Rule = Color(0xFFD9D2C4)
    val CornerFold = Color(0xFFE9DCC2)
}

/** Fixed design-token palette for Circles (indigo accents, hero covers, status badges, and pastel avatars). */
object CirclesFixedColors {
    val White = Color.White
    val Accent = Color(0xFF5B5BD6)
    val AccentSoft = Color(0xFFECEAFD)
    val AccentDeep = Color(0xFF4B3FC0)
    val CoverStart = Color(0xFF312E81)
    val CoverEnd = Color(0xFF818CF8)
    val WarmBg = Color(0xFFFEF3C7)
    val WarmBorder = Color(0xFFFDE68A)
    val WarmInk = Color(0xFFB45309)
    val GreenBg = Color(0xFFDCFCE7)
    val GreenInk = Color(0xFF15803D)
    val OnlineDot = Color(0xFF22C55E)
    val RoseBg = Color(0xFFFEE2E2)
    val RoseInk = Color(0xFFB91C1C)

    val AvatarPairs = listOf(
        Color(0xFFFBCFE8) to Color(0xFF9D174D), // Pink
        Color(0xFFBFDBFE) to Color(0xFF1E40AF), // Blue
        Color(0xFFFDE68A) to Color(0xFF92400E), // Amber
        Color(0xFFD1FAE5) to Color(0xFF047857), // Emerald
        Color(0xFFECEAFD) to Color(0xFF4B3FC0)  // Violet
    )
}


/**
 * Fixed palette for Study's night sky (Study home "Your sky", Round complete hero). The sky is dark
 * in both Paper and Midnight, so these do not follow the theme. Mockups: design/study/.
 */
object StudyFixedColors {
    /** The sky itself. */
    val Night = Color(0xFF0F1622)
    /** A shining star, its halo (draw at 18% alpha) and the lines between related ideas (40% alpha). */
    val Star = Color(0xFF5CC8DD)
    /** The bright core of a star that just lit up. */
    val StarCore = Color(0xFFE8FAFD)
    /** A "worth a look" sparkle. */
    val Gold = Color(0xFFE0B25A)
    /** Star labels on the sky (passes 4.5:1 on [Night]). */
    val Label = Color(0xFFC9D3E0)
    /** Dashed ring of a new idea and secondary text on the sky. */
    val Faint = Color(0xFF8995A8)
    /** Headline text on the sky. */
    val Ink = Color(0xFFF0F3F8)
    /** Body text on the sky. */
    val InkSoft = Color(0xFFB7C0CF)
    /** Zuri's orb in Study, light to deep. */
    val OrbLight = Color(0xFFA8E6F1)
    val OrbMid = Color(0xFF1F9AB5)
    val OrbDeep = Color(0xFF0B5568)
}

/**
 * Rich, accessible academic design tokens for Learning courses, mastery indicators, semantic callouts,
 * offline syntax highlighting, and double-entry accounting tables across Light and Dark themes.
 */
object LearningFixedColors {
    val White = Color.White

    // Hero & course cover accents
    val SapphireDeep = Color(0xFF1E3A8A)
    val SapphireMid = Color(0xFF2563EB)
    val SapphireSoft = Color(0xFFDBEAFE)
    val TealAccent = Color(0xFF0D9488)
    val AmberHighlight = Color(0xFFD97706)

    // Mastery state accents & soft pill washes
    val MasteryNew = Color(0xFF64748B)
    val MasteryNewBg = Color(0xFFF1F5F9)
    val MasteryLearning = Color(0xFF2563EB)
    val MasteryLearningBg = Color(0xFFDBEAFE)
    val MasteryDeveloping = Color(0xFFD97706)
    val MasteryDevelopingBg = Color(0xFFFEF3C7)
    val MasteryStrong = Color(0xFF059669)
    val MasteryStrongBg = Color(0xFFD1FAE5)
    val MasteryNeedsReview = Color(0xFFDC2626)
    val MasteryNeedsReviewBg = Color(0xFFFEE2E2)

    // Semantic academic callout accents
    val DefinitionAccent = Color(0xFF2563EB)
    val TheoremAccent = Color(0xFF7C3AED)
    val FormulaAccent = Color(0xFF0D9488)
    val ExamTipAccent = Color(0xFFD97706)
    val PitfallAccent = Color(0xFFE11D48)
    val WorkedExampleAccent = Color(0xFF059669)
    val ObjectiveAccent = Color(0xFF0284C7)
    val EnrichmentAccent = Color(0xFF6366F1)

    // Multi-language syntax token colors (balanced contrast on both Paper and Graphite surfaces)
    val SyntaxKeyword = Color(0xFF8B5CF6)
    val SyntaxString = Color(0xFF0EA57A)
    val SyntaxComment = Color(0xFF64748B)
    val SyntaxNumber = Color(0xFFE07C10)
    val SyntaxType = Color(0xFF0284C7)

    // Accounting Debit/Credit balance status pills
    val BalancedBg = Color(0xFFDCFCE7)
    val BalancedInk = Color(0xFF15803D)
    val UnbalancedBg = Color(0xFFFEE2E2)
    val UnbalancedInk = Color(0xFFB91C1C)
}

/**
 * The Learning shelf's book spines, one colour per course by its place on the shelf. A spine is a fixed
 * colour in both themes, with white type and a gold ribbon whose height is the solid share.
 * Mockup: design/learning-homes/SpaceHome.dc.html.
 */
object LearningShelfColors {
    /** A spine's cover and the ribbon drawn on it. */
    data class Spine(val cover: Color, val ribbon: Color)

    val Teal = Spine(cover = Color(0xFF0E7490), ribbon = Color(0xFFF5C46B))
    val Amber = Spine(cover = Color(0xFFB45309), ribbon = Color(0xFFFDE7C2))
    val Violet = Spine(cover = Color(0xFF6D28D9), ribbon = Color(0xFFDDD6FE))
    val Rose = Spine(cover = Color(0xFF9D174D), ribbon = Color(0xFFFBCFE8))
    val Blue = Spine(cover = Color(0xFF1D4ED8), ribbon = Color(0xFFBFDBFE))
    val Green = Spine(cover = Color(0xFF047857), ribbon = Color(0xFFA7F3D0))

    val palette: List<Spine> = listOf(Teal, Amber, Violet, Rose, Blue, Green)

    /** The spine for a shelf position. Positions wrap, so any index has a colour. */
    fun at(index: Int): Spine = palette[Math.floorMod(index, palette.size)]

    /** The dashed "Add a course" spine and the empty shelf's outline. */
    val Outline = Color(0xFFC9C5BA)
}

/**
 * The exam week hero: a fixed deep navy card with white type and gold, the same in both themes (like
 * the study night sky). Mockup: design/learning-homes/SpaceExamWeek.dc.html.
 */
object ExamWeekColors {
    val Navy = Color(0xFF10324A)
    val Gold = Color(0xFFF5C46B)
    val Ink = Color(0xFFFFFFFF)
    val InkSoft = Color(0xFFA7DCE8)
    val Track = Color(0x24FFFFFF)
    val Bar = Color(0xFF7FDBEC)
    val Chip = Color(0xFF18181B)
}

/** Fixed editorial tokens for the redesigned Testimonies Wall of Remembrance. */
object TestimonyColors {
    val HeroDeepIndigo = Color(0xFF1C1633)
    val HeroVelvetPlum = Color(0xFF35244E)
    val HeroDawnBronze = Color(0xFF5A3B22)
    val HeroGoldGlow = Color(0xFFF5C97B)
    val HeroOnDark = Color(0xFFFFFFFF)
    val HeroSubtleOnDark = Color(0xFFE7DFD3)

    // Category badge tints (readable on both light & dark themes via soft alpha backgrounds)
    val CategoryHealing = Color(0xFF059669)
    val CategoryProvision = Color(0xFFD97706)
    val CategoryBreakthrough = Color(0xFF7C3AED)
    val CategoryFamily = Color(0xFFE11D48)
    val CategoryGuidance = Color(0xFF0284C7)
    val CategoryGratitude = Color(0xFFB45309)

    // Story beats & Scripture callouts
    val SpotlightTintLight = Color(0xFFFFF8EC)
    val SpotlightTintDark = Color(0xFF282118)
    val ScriptureWashLight = Color(0xFFFAF3E3)
    val ScriptureWashDark = Color(0xFF252019)
    val DraftAmber = Color(0xFFB45309)
    val DraftWash = Color(0xFFFEF3C7)
    val CircleSage = Color(0xFF0F766E)
    val CircleWash = Color(0xFFCCFBF1)
}

/** The light theme's ink, fixed: for surfaces that are dark in both themes (the full player) and glyphs on a white disc. */
val FixedInk: Color = Color(0xFF0F172A)
