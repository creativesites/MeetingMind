package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v

/** Something that can be picked up. [draw] is told where it is now and whether it is in the hand. */
class Thing(val id: String, val home: V3, val tap: WorldTap? = null, val radius: Float = 34f, val draw: Stage.(at: V3, held: Boolean) -> Unit)

/** Where a held thing can be put down. Every zone has a button on the page that does the same. */
class Zone(val id: String, val at: V3, val label: String, val radius: Float = 74f)

/** What is in the hand, and what is on its way back. */
internal class Holding {
    var thing: Thing? = null
    var at = v(0f, 0f, 0f)
    var over: Zone? = null

    /** Put down, waiting for the page to say what became of it: the thing, where it lies, and since when. */
    private class Resting(val id: String, val at: V3, val since: Float, val waits: Float)
    private val resting = ArrayList<Resting>()

    fun rest(id: String, from: V3, now: Float, waits: Float) { resting.removeAll { it.id == id }; resting.add(Resting(id, from, now, waits)) }

    /** Where [t] is drawn: in the hand, lying where it was put, gliding home, or at home. */
    fun place(t: Thing, now: Float): V3 {
        if (thing?.id == t.id) return at
        val r = resting.firstOrNull { it.id == t.id } ?: return t.home
        val k = ((now - r.since - r.waits) / HOME).coerceIn(0f, 1f)
        if (k >= 1f) { resting.remove(r); return t.home }
        val e = k * k * (3 - 2 * k)
        return r.at + (t.home - r.at) * e
    }

    val moving: Boolean get() = thing != null || resting.isNotEmpty()

    fun clear() { thing = null; over = null; resting.clear() }

    private companion object { const val HOME = .45f }
}

/** A ring on the spot and its name over it, brighter when the hand is above it. */
internal fun Stage.zone(z: Zone, over: Boolean) {
    val beat = if (reduced) 0f else sin(t * 4f) * .04f
    val r = (if (over) .52f else .4f) + beat
    D(Shapes.ring, M(null, z.at.x, z.at.y + .03f, z.at.z, PI / 2, 0f, 0f, r, r, .5f), if (over) 0x3f9a52 else 0xffd15c, em = .8f, noCast = true)
    board(null, z.at.x, z.at.y + .75f, z.at.z, .42f + z.label.length * .075f, .3f, listOf(Line(z.label, 104f)), bg = if (over) 0xd9f2dd else 0xfff6df, em = .5f)
}
