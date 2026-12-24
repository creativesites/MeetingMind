package com.craftflowtechnologies.meetingmind.feature.world.scene.work

import com.craftflowtechnologies.meetingmind.feature.world.scene.Zone
import com.craftflowtechnologies.meetingmind.feature.world.scene.Thing
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Pool
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.mix
import com.craftflowtechnologies.meetingmind.feature.world.engine.rgb
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.person
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs

private const val RIVER = -.55f

private fun mineSpot(i: Int) = (-1.95f + (i % 3) * .62f) to (.45f + (i / 3) * .55f)
private fun theirSpot(i: Int) = (.95f + i * .68f) to -1.85f

/**
 * Two sides of one river: what you owe waits on the near bank, what you are owed on the far one.
 * One marked done crosses the bridge.
 */
class PromisesWorld(
    private val mine: List<ParcelItem>,
    private val theirs: List<ParcelItem>,
    private val mineCount: Int = mine.size,
    private val theirCount: Int = theirs.size
) : WorkScene("promises") {
    override val pose = pose(12.4f, .62f, .3f, -.6f, near = .68f)
    override val start = 1.15f to .75f
    override val ground = run {
        val land = rolling(.6f, 6.5f)
        val colour = earth(0x72ad46, 0xa7c95c)
        val sand = rgb(0xd8c393)
        Ground(
            height = { x, z ->
                val r = abs(z - RIVER)
                if (r < .75f) { val k = clamp((.75f - r) / .3f, 0f, 1f); -.42f * k * k * (3 - 2 * k) } else land(x, z)
            },
            colour = { x, z -> mix(colour(x, z), sand, clamp((.85f - abs(z - RIVER)) * 5f, 0f, 1f)) },
            grass = intArrayOf(0x5e9a3a, 0xc6dd70),
            hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4),
            pools = listOf(Pool(0f, -.14f, RIVER, 14f, .66f)),
            avoid = { _, z -> abs(z - RIVER) < .9f }
        )
    }
    override val description = "A river with a bridge. $mineCount parcels you owe on this bank, $theirCount owed to you on the other"

    override fun build(s: Stage) = with(s) {
        around(-4f)
        for (i in 0 until 9) {
            val z = -1.45f + i * .225f
            D(Shapes.box, M(null, 0f, .07f + sin(i / 8f * PI) * .28f, z, sx = .5f, sy = .035f, sz = .1f), 0xa9744a)
        }
        for (side in floatArrayOf(-.5f, .5f)) for (i in 0..4) {
            val z = -1.45f + i * .45f
            val y = .07f + sin(i / 4f * PI) * .28f
            rod(null, v(side, y, z), v(side, y + .4f, z), .028f, 0x70492c)
        }
        for ((x, z) in listOf(-3f to .1f, 3.1f to .15f, -2.6f to -1.25f, 2.7f to -1.3f)) bush(x, z, .3f)
    }

    override fun draw(s: Stage) = with(s) {
        tag(-1.45f, .95f, .3f, 1.3f, "YOU OWE  $mineCount", 96f, bg = 0xffd15c)
        tag(1.45f, 1.05f, -1.95f, 1.6f, "OWED TO YOU  $theirCount", 88f, bg = 0xcfe4ff)
        theirs.take(4).forEachIndexed { i, p ->
            val (x, z) = theirSpot(i)
            parcel(x, 0f, z, p.colour, .9f, -i * .2f)
            if (p.late) gem(x, .55f, z)
        }
        person(null, 2.6f, -2.3f, ry = -.3f, dress = 0x4f8fd8, s = .9f)
        drawFlights()
    }

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? PromisesWorld ?: return
        if (s.byHand()) return
        before.mine.forEachIndexed { i, p ->
            if (i < 5 && mine.none { it.id == p.id } && mineCount < before.mineCount) {
                val (x, z) = mineSpot(i)
                s.fly("parcel", v(x, .3f, z), v(.2f, .5f, -1.9f), p.colour, 1.1f, 1.6f)
            }
        }
    }

    override fun hits(s: Stage): List<Hit> =
        theirs.take(4).mapIndexed { i, p -> open(theirSpot(i).first, .2f, theirSpot(i).second, "task:${p.id}", 30f) }

    override fun things(s: Stage): List<Thing> = mine.take(5).mapIndexed { i, p -> carried(p, mineSpot(i).first, mineSpot(i).second, 1f, i * .3f) }

    /** Over the bridge is done; along the bank is another day. */
    override fun zones(s: Stage, thing: String): List<Zone> = listOf(Zone("done", v(0f, .2f, -1.95f), "Done", 78f), Zone("tomorrow", v(2.2f, .1f, .75f), "Tomorrow", 70f))
}

/** One promise: its parcel on the table, or a green tick once it is kept. */
class PromiseWorld(
    private val parcel: ParcelItem,
    private val done: Boolean,
    private val who: Int = 0x2f8f6b,
    private val title: String = ""
) : WorkScene("promise_${parcel.id}") {
    override val pose = pose(6.6f, .42f, .85f, 0f, near = .86f)
    override val start = 1.05f to .6f
    override val ground = meadowGround(paved(0f, 0f, 1.8f, 1.4f, 0xd9bd8c))
    override val description = if (done) "A green tick over the table: $title is done" else "A parcel on a table: $title"

    override fun build(s: Stage) = with(s) {
        around(-3.4f, flowers = false)
        border(-2.2f, 1.2f, .6f, .6f, 14, listOf(Bloom.DAISY, Bloom.TULIP))
        border(2.3f, 1f, .6f, .6f, 14, listOf(Bloom.GOLD, Bloom.BLUE))
    }

    override fun draw(s: Stage) = with(s) {
        table(0f, .72f, -.1f, .95f, .55f)
        if (!done) {
            parcel(-.15f, .78f, -.1f, parcel.colour, 1.5f, sin(tm * .5f) * .12f)
            if (parcel.late) gem(-.15f, 1.75f, -.1f)
        } else {
            val pop = spring("tick", 1f, .3f, 120f, 8f)
            D(Shapes.disc, M(null, 0f, 1.2f, -.1f, PI / 2, 0f, 0f, .45f * pop), 0x3f9a52, em = .6f)
            rod(null, v(-.2f, 1.2f, -.05f), v(-.05f, 1.05f, -.05f), .05f, 0xffffff, em = 1f)
            rod(null, v(-.05f, 1.05f, -.05f), v(.25f, 1.38f, -.05f), .05f, 0xffffff, em = 1f)
        }
        person(null, -1.3f, -.25f, ry = .7f, dress = who)
    }
}
