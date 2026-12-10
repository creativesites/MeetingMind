package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import org.json.JSONObject

/**
 * How much Zuri does in one project without being asked first. The person sets it per project.
 *
 * It never changes what Zuri may touch: every change still goes through the validator, is logged,
 * and can be undone. It only changes who presses the button.
 */
enum class ZuriDial(val key: String, val label: String, val line: String) {
    WATCH(
        "watch", "Watch",
        "Zuri reads and answers. It changes nothing until you tap."
    ),
    PROPOSE(
        "propose", "Propose",
        "Zuri lines up the changes. You file them with one tap."
    ),
    HANDLE(
        "handle", "Handle safe things",
        "Zuri files new notes, tasks and decisions at once, and you can undo. Changes to what is already there still wait for you."
    )
}

object ZuriDials {
    const val KEY = "zuri"
    val DEFAULT = ZuriDial.PROPOSE

    /** The dial stored on a project. Anything unreadable is the default. */
    fun of(propertiesJson: String?): ZuriDial {
        val key = runCatching { JSONObject(propertiesJson.orEmpty().ifBlank { "{}" }).optString(KEY) }.getOrDefault("")
        return ZuriDial.entries.firstOrNull { it.key == key } ?: DEFAULT
    }

    /** The project's properties with the dial set. Every other property is kept. */
    fun put(propertiesJson: String?, dial: ZuriDial): String {
        val props = runCatching { JSONObject(propertiesJson.orEmpty().ifBlank { "{}" }) }.getOrDefault(JSONObject())
        return props.put(KEY, dial.key).toString()
    }

    /**
     * The dial that is in force. "Handle safe things" is part of every paid plan; without it the
     * project behaves as Propose. A locked project never has Zuri act on its own.
     */
    fun inForce(stored: ZuriDial, mayHandle: Boolean, locked: Boolean): ZuriDial = when {
        stored == ZuriDial.HANDLE && (!mayHandle || locked) -> ZuriDial.PROPOSE
        else -> stored
    }

    /**
     * A safe change only adds something new. It never edits, closes, merges or moves what the
     * person already has, so undoing it leaves the project exactly as it was.
     */
    fun safe(change: Change): Boolean =
        change is Change.CreateNote || change is Change.CreateTask || change is Change.CreateItem

    /** The pieces Zuri may file at once under this dial. Empty unless the dial is Handle. */
    fun fileAtOnce(dial: ZuriDial, pieces: List<Change>): List<Change> =
        if (dial == ZuriDial.HANDLE) pieces.filter(::safe) else emptyList()
}
