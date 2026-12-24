package com.craftflowtechnologies.meetingmind.feature.world.scene.work

/*
 * What the Work scenes draw, and nothing else (design/work-next/stages.js). `feature/work/room`
 * builds these from the app's own data. A locked project arrives with no work in it, so a scene
 * cannot show what the page hides.
 */

enum class Health { GOOD, RISK, LATE }

/** A project as a house: a floor for each thing done, a bare frame for what is left. */
data class HouseItem(
    val id: String,
    val name: String,
    val done: Int = 0,
    val total: Int = 0,
    val health: Health = Health.GOOD,
    val colour: Int = 0x5b5bd6,
    val locked: Boolean = false,
    /** Things new since the project was last opened; lit as lanterns. */
    val news: Int = 0,
    /** The notes give two answers and nobody has said which is right. */
    val clash: Boolean = false
)

/** A promise as a parcel by the river. */
data class ParcelItem(val id: String, val colour: Int, val late: Boolean = false)

data class MeetingSpot(val id: String, val label: String, val next: Boolean = false)

data class PersonSpot(val id: String, val name: String, val colour: Int, val open: Int = 0)

/** A disagreement as a signpost: two answers, and which one was picked, if either. */
data class ClashSign(val first: String, val second: String, val picked: Int? = null)
