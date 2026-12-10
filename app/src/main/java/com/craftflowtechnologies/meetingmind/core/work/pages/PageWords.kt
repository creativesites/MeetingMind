package com.craftflowtechnologies.meetingmind.core.work.pages

/**
 * A page asked for in words ("a one-pager for the board on the risks"). The words go to the
 * composer as they are; the only thing read out of them here is who the page is for.
 */
object PageWords {
    const val MAX_REQUEST = 400

    private val client = listOf("client", "customer", "vendor", "supplier", "partner", "external", "outside")
    private val board = listOf("board", "sponsor", "investor", "exec", "leadership", "director", "steering", "boss", "manager")
    private val team = listOf("team", "standup", "stand-up", "everyone", "crew", "colleagues", "staff")

    /** Who the page is for, read from the request. With no hint it is for the person themselves. */
    fun audienceOf(request: String): PageAudience {
        val words = request.lowercase()
        fun any(list: List<String>) = list.any { Regex("\\b" + Regex.escape(it)).containsMatchIn(words) }
        return when {
            any(client) -> PageAudience.CLIENT
            any(board) -> PageAudience.BOARD
            any(team) -> PageAudience.TEAM
            else -> PageAudience.ME
        }
    }

    /** The request as it is sent: trimmed, on one line, and not longer than [MAX_REQUEST]. */
    fun clean(request: String): String = request.trim().replace(Regex("\\s+"), " ").take(MAX_REQUEST)
}
