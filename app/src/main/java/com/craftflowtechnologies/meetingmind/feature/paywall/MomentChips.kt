package com.craftflowtechnologies.meetingmind.feature.paywall

import com.craftflowtechnologies.meetingmind.core.billing.PaywallTrigger

/**
 * What one real note holds, counted from the person's own data. A null count means it could not be read: it is
 * never shown as zero, and it is never guessed.
 */
data class NoteCounts(val decisions: Int?, val tasks: Int?, val promises: Int?)

enum class NoteCountKind { DECISIONS, TASKS, PROMISES }

data class NoteCountChip(val kind: NoteCountKind, val count: Int)

/**
 * The chips on the first-result card: only counts that are known and above zero, in a fixed order. A note with
 * nothing to show gets no chips at all, rather than "0 decisions".
 */
fun noteCountChips(counts: NoteCounts?): List<NoteCountChip> {
    if (counts == null) return emptyList()
    return listOfNotNull(
        counts.decisions?.takeIf { it > 0 }?.let { NoteCountChip(NoteCountKind.DECISIONS, it) },
        counts.tasks?.takeIf { it > 0 }?.let { NoteCountChip(NoteCountKind.TASKS, it) },
        counts.promises?.takeIf { it > 0 }?.let { NoteCountChip(NoteCountKind.PROMISES, it) }
    )
}

/** The ways on when the cloud allowance is used up, in the order they are shown. */
enum class AllowanceChoice { GET_PRO, NOTES_ON_PHONE, WAIT }

/**
 * Which choices the allowance sheet offers. "Get Pro" needs plans this build can sell; "notes on this phone" needs
 * an on-device path. Waiting is always there, so the person always has a free way forward.
 */
fun allowanceChoices(plansAvailable: Boolean, phoneAvailable: Boolean): List<AllowanceChoice> =
    listOfNotNull(
        AllowanceChoice.GET_PRO.takeIf { plansAvailable },
        AllowanceChoice.NOTES_ON_PHONE.takeIf { phoneAvailable },
        AllowanceChoice.WAIT
    )

/** The paywall moment an allowance choice opens, when it opens one. */
fun allowanceChoicePaywall(choice: AllowanceChoice): PaywallTrigger? =
    if (choice == AllowanceChoice.GET_PRO) PaywallTrigger.USAGE_EXHAUSTED else null

/** The weekly review's one quiet line is only worth showing when the week has meetings to draft follow-ups from. */
fun weeklyProLineWanted(meetings: Int): Boolean = meetings > 0
