package com.craftflowtechnologies.meetingmind.feature.world.scene.work

import com.craftflowtechnologies.meetingmind.feature.world.scene.Zone
import com.craftflowtechnologies.meetingmind.feature.world.scene.Thing
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.tint
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import kotlin.math.abs

private fun shadeAt(i: Int) = (-1.8f + i * 1.8f) to (if (i == 1) -.2f else -.55f)

private fun Stage.thatch(x: Float, z: Float, r: Float) {
    for (a in floatArrayOf(-1f, 1f)) rod(null, v(x + a * r * .8f, 0f, z - .1f), v(x + a * r * .8f, 1.15f, z - .1f), .035f, 0x70492c)
    D(Shapes.cone, M(null, x, 1.1f, z - .1f, sx = r * 1.25f, sy = .55f, sz = r * 1.25f), 0xc9a45a, rim = .3f)
    D(Shapes.ring, M(null, x, 1.12f, z - .1f, PI / 2, 0f, 0f, r * 1.2f, r * 1.2f, .4f), 0xa8853f)
}

/** The next three meetings, each under its own thatch with the day and time over it. */
class MeetingsWorld(private val meetings: List<MeetingSpot>) : WorkScene("meetings") {
    override val pose = pose(11.5f, .5f, .7f, -.6f)
    override val start = -1.6f to 1.3f
    override val ground = meadowGround(paved(0f, -.3f, 2.9f, 1.5f, 0xd9bd8c))
    override val description = if (meetings.isEmpty()) "A quiet green with a clock tower: nothing booked"
    else "Meeting places: " + meetings.joinToString(", ") { it.label }

    override fun build(s: Stage) = with(s) {
        around(-4f)
        path(listOf(-3.4f to .9f, -1.6f to .35f, 0f to .7f, 1.6f to .35f, 3.4f to .9f), .5f)
        D(Shapes.box, M(null, 0f, 1.2f, -2.4f, sx = .45f, sy = 1.2f, sz = .4f), 0xf0dbb0)
        D(PYRAMID, M(null, 0f, 2.4f, -2.4f, 0f, PI / 4, 0f, .8f, .75f, .75f), 0xb5562f)
    }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.disc, M(null, 0f, 1.9f, -1.98f, PI / 2, 0f, 0f, .3f), 0xfff8e4, em = .45f)
        rod(null, v(0f, 1.9f, -1.95f), v(.17f, 2f, -1.95f), .022f, 0x3a2a1a)
        rod(null, v(0f, 1.9f, -1.94f), v(0f, 2.16f, -1.94f), .012f, 0xe5484d)
        meetings.take(3).forEachIndexed { i, m ->
            val (x, z) = shadeAt(i)
            thatch(x, z, .55f)
            D(Shapes.disc, M(null, x, .42f, z, sx = .32f), 0xa9794c)
            D(Shapes.cylinder, M(null, x, 0f, z, sx = .05f, sy = .42f, sz = .05f), 0x6e4a33)
            tag(x, 1.95f, z - .1f, 1.25f, m.label.uppercase(), 80f, bg = if (m.next) 0xffd15c else 0xfff6df)
            if (m.next) gem(x, 2.2f, z)
        }
        person(null, 1.9f, 1.05f, ry = -.5f, dress = 0x8a66cc)
    }

    override fun hits(s: Stage): List<Hit> = meetings.take(3).mapIndexed { i, m -> open(shadeAt(i).first, .7f, shadeAt(i).second, "meeting:${m.id}") }
}

private val SEATS = listOf(Triple(-1.55f, -.55f, 1.1f), Triple(1.55f, -.55f, -1.1f), Triple(0f, -1.7f, 0f))
private val CARDS = intArrayOf(0xffe08a, 0xbfe6ff, 0xffc4da, 0xd9f2dd)

/** The meeting as a table: who sits there, and a card for each thing on your agenda. */
class PrepareWorld(private val agenda: Int, private val people: List<PersonSpot>, private val id: String = "") : WorkScene("prepare_$id") {
    override val pose = pose(9.8f, .62f, .6f, -.35f)
    override val start = 1.6f to .85f
    override val ground = meadowGround(paved(0f, -.2f, 2.2f, 1.8f, 0xd9bd8c))
    override val description = "A table with $agenda agenda cards" + if (people.isEmpty()) "" else " and " + people.joinToString(", ") { it.name }

    override fun build(s: Stage) = with(s) {
        around(-3.6f, flowers = false)
        border(-2.7f, 1.6f, .6f, .6f, 14, listOf(Bloom.DAISY, Bloom.TULIP))
        border(2.7f, 1.6f, .6f, .6f, 14, listOf(Bloom.GOLD, Bloom.LAVENDER))
        lamp(-2.2f, -1.2f); lamp(2.2f, -1.2f)
    }

    override fun draw(s: Stage) = with(s) {
        D(Shapes.cylinder, M(null, 0f, 0f, -.2f, sx = .1f, sy = .66f, sz = .1f), 0x6e4a33)
        D(Shapes.disc, M(null, 0f, .68f, -.2f, sx = 1.05f), 0xa9794c, gloss = .2f)
        D(Shapes.cylinder, M(null, 0f, .6f, -.2f, sx = 1.06f, sy = .07f, sz = 1.06f), 0x8b5a36)
        val n = agenda.coerceIn(0, 6)
        for (i in 0 until n) {
            val x = if (n == 1) 0f else -.65f + i * (1.3f / (n - 1))
            val z = .05f - abs(i - (n - 1) / 2f) * .12f
            paper(x, .72f, z, (i - n / 2) * -.2f, CARDS[i % CARDS.size])
        }
        people.take(SEATS.size).forEachIndexed { i, p ->
            val (x, z, ry) = SEATS[i]
            person(null, x, z, ry = ry, dress = p.colour)
            tag(x, 1.6f, z, .75f, p.name.substringBefore(' ').uppercase(), 110f)
        }
        D(POT, M(null, .05f, .69f, -.6f, sx = .2f), 0xc9744f)
        D(Shapes.leaf, M(null, .05f, .93f, -.6f, 1.3f, tm * .2f, 0f, .12f, .1f, .2f), 0x5aa64c)
    }
}

private val CRATES = listOf(Triple("DECIDED", 0xffd15c, -1.25f), Triple("TO DO", 0x8f91f4, 0f), Triple("OWED TO YOU", 0x6fc3a5, 1.25f))

/**
 * Sorting what came out of a meeting: three crates, and the card in hand. A kept card flies into
 * its crate; [left] is how many are still to check.
 */
class WrapUpWorld(
    private val decided: Int,
    private val todo: Int,
    private val owed: Int,
    private val left: Int,
    private val id: String = "",
    /** The card in hand, when it can simply be kept or left out. */
    private val card: String? = null
) : WorkScene("wrapup_$id") {
    override val pose = pose(10f, .62f, .6f, -.3f)
    override val start = -2.25f to .6f
    override val ground = meadowGround(paved(0f, -.2f, 2.4f, 1.7f, 0xd9bd8c))
    override val description = "Three crates: $decided decided, $todo to do, $owed owed to you. $left still to check"

    override fun build(s: Stage) = with(s) { around(-3.6f, flowers = false); lamp(-2.5f, -.8f); lamp(2.5f, -.8f) }

    override fun draw(s: Stage) = with(s) {
        table(0f, .66f, -.35f, 1.95f, .75f)
        val counts = intArrayOf(decided, todo, owed)
        CRATES.forEachIndexed { i, (label, colour, x) ->
            val z = -.6f
            D(Shapes.box, M(null, x, .76f, z, sx = .47f, sy = .04f, sz = .36f), tint(colour, .8f))
            for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, x + side * .47f, .9f, z, sx = .035f, sy = .16f, sz = .36f), colour)
            D(Shapes.box, M(null, x, .9f, z - .36f, sx = .47f, sy = .16f, sz = .035f), colour)
            D(Shapes.box, M(null, x, .86f, z + .36f, sx = .47f, sy = .11f, sz = .035f), colour)
            for (j in 0 until counts[i].coerceAtMost(8)) paper(x, .82f + j * .03f, z, sin(j * 7f) * .2f, s = 1.1f)
            tag(x, .45f, .42f, 1.1f, if (counts[i] > 0) "$label  ${counts[i]}" else label, if (label.length > 7) 78f else 96f)
        }
        D(Shapes.cylinder, M(null, 2.35f, 0f, .45f, sx = .3f, sy = .5f, sz = .3f), 0x8a8f9c, gloss = .4f)
        D(Shapes.ring, M(null, 2.35f, .5f, .45f, PI / 2, 0f, 0f, .31f, .31f, .5f), 0x5f6470)
        if (left > 0 && card == null) paper(0f, .83f + if (reduced) 0f else sin(t * 3f) * .05f, .12f, sin(tm) * .1f, 0xffffff, 1.35f)
        drawFlights()
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? WrapUpWorld ?: return
        val grown = listOf(decided to before.decided, todo to before.todo, owed to before.owed).indexOfFirst { (now, was) -> now > was }
        if (grown >= 0 && !s.byHand()) s.fly("paper", v(0f, .9f, .12f), v(CRATES[grown].third, .95f, -.6f), 0xfbf6ec, .7f, 1f)
    }

    override fun things(s: Stage): List<Thing> = listOfNotNull(card?.let { c ->
        Thing(c, v(0f, .85f, .12f), radius = 60f) { at, held ->
            paper(at.x, at.y + if (reduced || held) 0f else sin(t * 3f) * .05f, at.z, if (held) 0f else sin(tm) * .1f, 0xffffff, if (held) 1.6f else 1.35f)
        }
    })

    override fun zones(s: Stage, thing: String): List<Zone> = listOf(Zone("keep", v(0f, .95f, -.75f), "Keep", 85f), Zone("drop", v(2.35f, .55f, .45f), "Drop", 75f))
}
