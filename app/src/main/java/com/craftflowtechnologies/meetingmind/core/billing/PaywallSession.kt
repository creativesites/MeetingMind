package com.craftflowtechnologies.meetingmind.core.billing

/**
 * What the paywall needs to remember about this app run, and nothing more: when it opened, and whether an
 * uninvited offer has already been shown in it. Kept in memory on purpose, so a fresh launch starts clean.
 * [com.craftflowtechnologies.meetingmind.MeetingMindApp] calls [start] when the process opens.
 */
object PaywallSession {
    @Volatile var startedAtMs: Long = 0L
        private set
    @Volatile var shownUninvited: Boolean = false
        private set

    fun start(nowMs: Long = System.currentTimeMillis()) {
        startedAtMs = nowMs
        shownUninvited = false
    }

    /** An uninvited offer was put in front of the person in this session. */
    fun markUninvitedShown() {
        shownUninvited = true
    }
}
