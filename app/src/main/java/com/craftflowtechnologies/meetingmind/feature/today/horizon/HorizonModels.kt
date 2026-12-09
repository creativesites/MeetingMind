package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace

// ---------------------------------------------------------------------------------------------
// The Horizon home (design: canvas "MeetingMind: Today home, reimagined", and design/home-first-light
// for the hero): the page rises out of a living sky. These are the stateless models every Horizon composable draws; HorizonHome builds them
// from TodayViewModel, so screenshots and previews can feed them directly. Nothing is invented: an
// empty list draws nothing.
// ---------------------------------------------------------------------------------------------

/** One of today's events or notes, as a stop on the day's thread under the hero. */
@Immutable
data class HorizonStop(
    val key: String,
    /** "9:30", in the phone's 12/24-hour format. */
    val time: String,
    val title: String,
    val color: Color,
    /** True once it has started; past stops are drawn softer. */
    val past: Boolean,
    val onClick: () -> Unit
)

/** One thing the hero could say, with the action that thing needs. HorizonHome lists them in order; the first is said. */
@Immutable
data class HorizonLine(
    val key: String,
    val text: String,
    /** The hero's one button for this line; it starts exactly what it names. Null: the hero offers Record. */
    val cta: String? = null,
    val onCta: (() -> Unit)? = null,
    /** True when [cta] starts a recording: the button carries the red dot. */
    val records: Boolean = false
)

/**
 * The First Light hero (design/home-first-light): the sky for this minute and theme, one headline, one sentence and
 * one action, with a quiet way to the companion.
 */
@Immutable
data class HorizonHeroModel(
    /** The clock the sky follows. */
    val hour: Int,
    val minute: Int,
    /** "Wed 9 Dec · 8:12". */
    val eyebrow: String,
    /** "Good morning, Amara." or, for someone new, what the app is for. */
    val headline: String,
    /** The one sentence under the headline. Null: none. */
    val lead: String? = null,
    /** True when [lead] is the companion speaking (set in the serif italic); false for plain explanation. */
    val leadIsVoice: Boolean = true,
    val primaryLabel: String,
    /** True when the action starts a recording. */
    val primaryRecords: Boolean = false,
    val onPrimary: () -> Unit,
    /** "Talk to Zuri", "Meet Zuri". Null when the companion is not shown. */
    val companionLabel: String? = null,
    val onCompanion: () -> Unit = {},
    val companionState: CompanionState = CompanionState.IDLE
)

/** One of the three things that make the app different, for someone new. */
@Immutable
data class HorizonReason(val title: String, val line: String)

/** Another way to begin, for someone new: quieter than the hero's action. */
@Immutable
data class HorizonStart(val key: String, val title: String, val line: String, val onClick: () -> Unit)

/** A real line from a real note, with the plays it can start. */
@Immutable
data class HorizonSpark(
    val quote: String,
    /** "Pricing review · Mon". */
    val source: String,
    val onOpen: () -> Unit,
    /** The chips under it: label and what each starts on the companion's stage. */
    val plays: List<Pair<String, () -> Unit>>
)

/** The card that rises out of the horizon: the next event, counted down. */
@Immutable
data class HorizonUpNext(
    /** "Up next · Work". */
    val eyebrow: String,
    val title: String,
    /** "9:30–10:15 · Meet · Thandi, Joel +2". */
    val meta: String?,
    /** "Last time: pricing was left open." Null hides the memory row. */
    val memory: String?,
    /** The ring's number and unit: "78" / "min", "3h" / "6 min", "Now" / "". */
    val countNumber: String,
    val countUnit: String,
    /** 0..1: how much of the wait has passed; the ring fills as it gets close. */
    val progress: Float,
    val color: Color,
    val primaryLabel: String,
    val onPrimary: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null,
    val onClick: () -> Unit
)

@Immutable
data class HorizonDayLine(val where: String, val text: String, val color: Color)

/** After dark the Up next card gives way to this: today in a few lines, then tomorrow. */
@Immutable
data class HorizonCloseDay(
    val eyebrow: String,
    val title: String,
    val lines: List<HorizonDayLine>,
    val primaryLabel: String,
    val onPrimary: () -> Unit,
    val secondaryLabel: String? = null,
    val onSecondary: (() -> Unit)? = null
)

enum class HorizonNeedKind { TASK, PROCESSING, READING }

/** One card in the "Needs you" deck. */
@Immutable
data class HorizonNeed(
    val key: String,
    val kind: HorizonNeedKind,
    val eyebrow: String,
    val title: String,
    val sub: String?,
    val color: Color,
    /** 0..1 for PROCESSING, drawn as a shimmering bar; null otherwise. */
    val progress: Float? = null,
    /** "Done", "Open", "Listen". */
    val actionLabel: String,
    val onAction: () -> Unit,
    val onClick: () -> Unit
)

/** A door into a space. [space] null is Tasks. */
@Immutable
data class HorizonPortal(
    val space: NotebookSpace?,
    val title: String,
    val line: String?,
    val onClick: () -> Unit
)

/** A recent note on the shelf. */
@Immutable
data class HorizonNote(
    val key: String,
    /** "Work · Meeting". */
    val kind: String,
    val title: String,
    val line: String?,
    /** "Mon · 42 min". */
    val meta: String,
    val color: Color,
    /** True for recordings: the card draws a waveform seeded by [key]. */
    val audio: Boolean,
    val onClick: () -> Unit
)

/** "A year ago today" and "Your week", side by side. Either may be missing. */
@Immutable
data class HorizonMemory(val label: String, val title: String, val onClick: () -> Unit)

@Immutable
data class HorizonWeek(
    /** Each ring 0..1, outer to inner, with its colour. At most three. */
    val rings: List<Pair<Float, Color>>,
    /** "4 h 12 m captured · 11 notes · 9 tasks done". */
    val line: String,
    val onClick: () -> Unit
)

/** What the capture orb offers. A tap opens the fan; a long press starts [onRecord] at once. */
@Immutable
data class HorizonCapture(
    val onRecord: () -> Unit,
    val onNote: () -> Unit,
    val onImport: () -> Unit,
    val onVideo: () -> Unit
)
