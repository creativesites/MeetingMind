package com.craftflowtechnologies.meetingmind.feature.today.horizon

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.craftflowtechnologies.meetingmind.core.companion.CompanionState
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace

// ---------------------------------------------------------------------------------------------
// The Horizon home (design: canvas "MeetingMind: Today home, reimagined"): the page rises out of a
// living sky. These are the stateless models every Horizon composable draws; HorizonHome builds them
// from TodayViewModel, so screenshots and previews can feed them directly. Nothing is invented: an
// empty list draws nothing.
// ---------------------------------------------------------------------------------------------

/** One of today's events or notes, as a lantern on the day path (6:00 at the left, midnight at the right). */
@Immutable
data class HorizonLantern(
    val key: String,
    /** Local hour of day, 0..24 (9:30 = 9.5). Values before 6 are drawn at the left edge. */
    val hour: Float,
    /** "9:30", in the phone's 12/24-hour format. */
    val time: String,
    val title: String,
    val color: Color,
    /** True once it has started; past lanterns are drawn softer. */
    val past: Boolean,
    val onClick: () -> Unit
)

/** Something captured today, shown as a star in the night sky (drawn only when the sky is night). */
@Immutable
data class HorizonStar(
    val key: String,
    /** "Work · 9:30". */
    val kind: String,
    val title: String,
    val color: Color,
    val onClick: () -> Unit
)

/** One thing the companion says in the sky's bubble. The person taps the companion for the next one. */
@Immutable
data class HorizonLine(
    val key: String,
    val text: String,
    /** The bubble's one button; it starts exactly what it names. Null: no button. */
    val cta: String? = null,
    val onCta: (() -> Unit)? = null
)

/** The hero: the sky for this minute, the greeting, the day path and the companion. */
@Immutable
data class HorizonSkyModel(
    /** The clock the sky follows. */
    val hour: Int,
    val minute: Int,
    /** The Sanctuary look warms the sky (TimeOfDaySky.at(warm = true)). */
    val warm: Boolean,
    /** "Good morning, Amara": the whole greeting, from Greetings.pick. */
    val greeting: String,
    val contextLine: String?,
    /** "Tue 2 Dec · 8:12". */
    val dateLine: String,
    /** Today's verse, only when the person uses Faith. */
    val verse: String? = null,
    val onVerse: () -> Unit = {},
    val lanterns: List<HorizonLantern> = emptyList(),
    val stars: List<HorizonStar> = emptyList(),
    val lines: List<HorizonLine> = emptyList(),
    val companionState: CompanionState = CompanionState.IDLE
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
