package com.craftflowtechnologies.meetingmind.feature.world.scene.places

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Pool
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.TAU
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Feeling
import com.craftflowtechnologies.meetingmind.feature.world.kit.bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.Line
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.board
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.crest
import com.craftflowtechnologies.meetingmind.feature.world.kit.crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.fence
import com.craftflowtechnologies.meetingmind.feature.world.kit.hedge
import com.craftflowtechnologies.meetingmind.feature.world.kit.koi
import com.craftflowtechnologies.meetingmind.feature.world.kit.lilyPad
import com.craftflowtechnologies.meetingmind.feature.world.kit.littleBird
import com.craftflowtechnologies.meetingmind.feature.world.kit.lotus
import com.craftflowtechnologies.meetingmind.feature.world.kit.mushroom
import com.craftflowtechnologies.meetingmind.feature.world.kit.path
import com.craftflowtechnologies.meetingmind.feature.world.kit.rock
import com.craftflowtechnologies.meetingmind.feature.world.kit.rose
import com.craftflowtechnologies.meetingmind.feature.world.kit.roses
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Flame
import com.craftflowtechnologies.meetingmind.feature.world.scene.GardenData
import com.craftflowtechnologies.meetingmind.feature.world.scene.Grab
import com.craftflowtechnologies.meetingmind.feature.world.scene.MAX_WILD
import com.craftflowtechnologies.meetingmind.feature.world.scene.WildFlower
import com.craftflowtechnologies.meetingmind.feature.world.scene.wildToText
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlaceId
import com.craftflowtechnologies.meetingmind.feature.world.scene.PlantItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import com.craftflowtechnologies.meetingmind.feature.world.scene.sway
import kotlin.math.abs
import kotlin.math.hypot

/** The flower a practice grows as: always the same one for the same practice. */
internal fun flowerFor(id: String): Crop {
    val kinds = arrayOf(Crop.SUNFLOWER, Crop.ROSE, Crop.HERB, Crop.LETTUCE, Crop.TOMATO, Crop.PEPPER)
    return kinds[Math.floorMod(id.hashCode(), kinds.size)]
}

/** How big a crop stands for how much it has grown; a new one still shows. */
internal fun size(kind: Crop, grown: Float): Float = (.55f + .75f * grown) * when (kind) {
    Crop.SUNFLOWER -> .82f
    Crop.ROSE -> 1.25f
    else -> 1.45f
}

/** The rose garden: the person's practices grow in the planters, the lantern holds today's question. */
class GardenScene(private val data: GardenData, private val answeredToday: Boolean = false) : PlaceScene(PlaceId.GARDEN) {
    override val start = .1f to 1.9f
    override val outfit = Outfit(hat = 0xe0655f)
    override val prop = Prop.CAN
    override val greeting = "Welcome back to your garden."
    override val description = "Your garden: " + when (data.plants.size) {
        0 -> "nothing planted yet"
        1 -> "one practice growing"
        else -> "${data.plants.size} practices growing"
    }

    override val ground = Ground(
        height = rolling(.55f, 8f),
        colour = earth(0x6fae45, 0xa4c95a),
        grass = intArrayOf(0x5e9a3a, 0xc6dd70),
        hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4),
        pools = listOf(Pool(1.75f, .055f, 1.35f, 1.12f, 1f)),
        avoid = { x, z -> hypot((x - 1.75f) / 1.3f, (z - 1.35f) / 1.2f) < 1f || (abs(x) < .45f && z > -3.5f) || hypot(x - TEA_X, z - TEA_Z) < .6f }
    )

    private val shown = data.plants.take(MAX_PLANTS)

    /** Where the [i]th plant stands. */
    private fun spot(i: Int): V3 =
        if (i < 3) v(-2.02f + i * .47f, .3f, 1.21f - i * .055f)
        else v(1.1f + (i - 3) * .47f, .3f, 3.05f)

    override fun build(s: Stage) = with(s) {
        path(listOf(.6f to 5.6f, .15f to 3.5f, -.3f to 2.2f, .2f to .9f, 0f to -.9f, 0f to -3.6f))
        // the rose arch that carries the garden's name
        for (side in floatArrayOf(-1f, 1f)) {
            for (i in 0 until 8) {
                val y = .14f + i * .215f; val a = i * 2.1f
                val x = side * .96f + cos(a) * .13f; val z = -2.32f + sin(a) * .08f
                canopy(x, y, z, .23f, intArrayOf(0x3f8a3f, 0x54a348, 0x67b552), 26, .95f, .085f)
                for (k in 0 until 2) rose(
                    x + rnd(-.17f, .17f), y + rnd(-.1f, .12f), z + .23f, v(rnd(-.4f, .4f), .35f, 1f).normalized(),
                    intArrayOf(0xff4f7d, 0xff9fbd, 0xff7a5c, 0xffffff)[(i + k) % 4]
                )
            }
            roses(side * 1.42f, -2.3f, .34f, 0xff5f86)
        }
        fence(-7.5f, -1.55f, -3.7f); fence(1.55f, 7.5f, -3.7f); hedge(-7f, -1.3f, -4.45f, .62f); hedge(1.3f, 7f, -4.45f, .62f)
        tree(Tree.OAK, -3.15f, -2.7f, 1.15f); tree(Tree.BLOSSOM, 3.1f, -2.9f, 1.1f); tree(Tree.FRUIT, -5.6f, -6f, 1.1f)
        tree(Tree.VIOLET, 5.6f, -6.2f, 1.25f); tree(Tree.OAK, 1.9f, -7.5f); tree(Tree.ACACIA, -2.6f, -8.5f, 1.2f)
        border(-1.95f, -3.15f, .95f, .4f, 30, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.LAVENDER, Bloom.BLUE))
        border(2f, -3.15f, .9f, .4f, 28, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.TULIP))
        border(-2.6f, 3.35f, .95f, 1.05f, 50, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.LAVENDER, Bloom.DAISY, Bloom.GOLD, Bloom.BLUE))
        border(2.7f, 3.9f, .95f, .6f, 26, listOf(Bloom.GOLD, Bloom.LAVENDER, Bloom.TULIP, Bloom.DAISY))
        border(-3.3f, .1f, .55f, 1.1f, 22, listOf(Bloom.BLUE, Bloom.LAVENDER, Bloom.DAISY))
        border(3.35f, .2f, .5f, 1.2f, 22, listOf(Bloom.TULIP, Bloom.GOLD, Bloom.DAISY))
        bush(-3.55f, 1.35f, .45f); bush(3.5f, 2.2f, .5f); bush(3.3f, -1.15f, .42f); roses(-3.45f, -1.1f, .42f, 0xffffff)
        // pond: stones round the edge and reeds at the back
        for (i in 0 until 26) {
            val a = i / 26f * TAU
            rock(1.75f + cos(a) * 1.19f, 1.35f + sin(a) * 1.06f, rnd(.09f, .17f), -.03f, rnd.pick(listOf(0xc9c2b4, 0xb7b0a6, 0xd8cfbd)))
        }
        swaying(.03f) {
            for (i in 0 until 14) {
                val x = 2.5f + rnd(-.3f, .35f); val z = .55f + rnd(-.25f, .25f); val h = rnd(.45f, .9f)
                rod(null, v(x, 0f, z), v(x + rnd(-.08f, .08f), h, z), .013f, 0x6da34a)
                if (i % 3 == 0) D(Shapes.dot, M(null, x, h, z, sx = .035f, sy = .11f, sz = .035f), 0x8a5434)
            }
        }
        // bird bath
        D(BOWL, M(null, -1.85f, 0f, -.45f), 0xd9d2c4, rim = .4f)
        D(Shapes.disc, M(null, -1.85f, .865f, -.45f, sx = .47f), 0x8fd3e8, gloss = 1f, em = .25f, noCast = true)
        border(-1.85f, -.45f, .6f, .55f, 16, listOf(Bloom.DAISY, Bloom.BLUE))
        // bench under the blossom
        for (x in floatArrayOf(1.75f, 2.85f)) for (z in floatArrayOf(-1.65f, -1.3f)) D(Shapes.box, M(null, x, .2f, z, sx = .05f, sy = .2f, sz = .05f), 0x8a5a36)
        for (i in 0 until 3) D(Shapes.box, M(null, 2.3f, .42f, -1.66f + i * .17f, sx = .7f, sy = .03f, sz = .07f), 0xc08a58, gloss = .2f)
        for (y in floatArrayOf(.66f, .86f)) D(Shapes.box, M(null, 2.3f, y, -1.75f, -.1f, 0f, 0f, .7f, .07f, .03f), 0xc08a58)
        for (x in floatArrayOf(1.75f, 2.85f)) D(Shapes.box, M(null, x, .6f, -1.77f, -.1f, 0f, 0f, .04f, .35f, .035f), 0x8a5a36)
        D(Shapes.box, M(null, 2f, .5f, -1.45f, 0f, .2f, 0f, .17f, .05f, .14f), 0xe0655f)
        mushroom(-2.5f, -1.7f, .13f); mushroom(-2.3f, -1.55f, .09f); mushroom(2.9f, .9f, .11f)
        // the planter
        D(Shapes.box, M(null, -1.55f, .14f, 1.15f, 0f, .12f, 0f, .72f, .14f, .34f), 0xa9744a, gloss = .2f)
        D(Shapes.box, M(null, -1.55f, .29f, 1.15f, 0f, .12f, 0f, .64f, .02f, .28f), 0x5b3a24)
        for (side in floatArrayOf(-1f, 1f)) D(Shapes.box, M(null, -1.55f + side * .73f, .18f, 1.15f - side * .09f, 0f, .12f, 0f, .05f, .2f, .37f), 0x7a5230)
    }

    private class Swing { var angle = 0f; var speed = 0f; var riding = false }
    private class Food(val x: Float, val z: Float, val since: Float)

    private fun swing(s: Stage) = s.toy("swing") { Swing() }
    private fun wild(s: Stage) = s.toy("wild") { data.wild.toMutableList() }
    private fun pouring(s: Stage) = s.findToy<Boolean>("pouring") == true

    private fun seat(a: Float) = v(-2.45f, .62f + (1 - cos(a)) * 1.4f, -1.95f + sin(a) * 1.4f)

    /** A flower comes up where the water lands, unless the spot is taken. */
    private fun water(s: Stage, atX: Float, atZ: Float) {
        val x = clamp(atX, -3.6f, 3.6f); val z = clamp(atZ, -3f, 3.6f)
        if (hypot(x - 1.75f, z - 1.35f) < 1.25f) { s.ripple(x, z); return }
        if (hypot(x - TEA_X, z - TEA_Z) < .55f) return
        if (hypot((x + 1.55f) * .8f, z - 1.15f) < .65f) { shown.forEach { s.kick("plant-${it.id}", .9f) }; return }
        val flowers = wild(s)
        if (flowers.any { hypot(it.x - x, it.z - z) < .42f }) return
        if (flowers.size >= MAX_WILD) flowers.removeAt(0)
        flowers.add(WildFlower(x, z, Math.floorMod((x * 37 + z * 91).toInt(), Bloom.entries.size)))
        s.puff(v(x, .15f, z), 6, .5f, 1f, -2f, .5f, 0xc8f08a, .1f, 1)
    }

    private inner class Pour : Grab {
        override fun move(s: Stage, x: Float, y: Float) {
            val p = s.onPlane(x, y) ?: return
            s.setToy("canAt", p)
            repeat(2) { s.emit(v(p.x - .42f + s.rnd(-.05f, .05f), 1.12f, p.z), v(s.rnd(-.25f, .05f), -.3f, s.rnd(-.1f, .1f)), -7f, .5f, 0xbfe8ff, .075f, 1) }
            water(s, p.x - .5f, p.z)
        }

        override fun up(s: Stage) {
            s.setToy("canAt", null)
            s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
        }
    }

    private class Lamp { var angle = 0f; var speed = 0f }
    private class Pot(val since: Float)

    private fun lamp(s: Stage) = s.toy("lamp") { Lamp() }

    /** A swipe sets the lantern swinging and shakes light out of it. */
    private inner class Bat(private var lastX: Float) : Grab {
        override fun move(s: Stage, x: Float, y: Float) {
            val l = lamp(s)
            l.speed = clamp(l.speed + (x - lastX) / s.density * .05f, -4f, 4f)
            lastX = x
            if (abs(l.speed) > 1f && s.rnd() < .5f) s.emit(v(1.3f + s.rnd(-.1f, .1f), 1.15f, .05f), v(s.rnd(-.4f, .4f), .5f, s.rnd(-.3f, .3f)), -.4f, 1.1f, 0xffd76a, .09f, 2)
        }

        override fun up(s: Stage) {
            if (abs(lamp(s).speed) > 1.5f) s.say(if (data.plants.any { it.tendedToday }) "Careful. That’s today in there." else "Ding. It likes that.", seconds = 2f)
        }
    }

    private inner class Push(private var lastX: Float) : Grab {
        override fun move(s: Stage, x: Float, y: Float) {
            val w = swing(s)
            w.speed = clamp(w.speed + (x - lastX) / s.density * .03f, -2.5f, 2.5f)
            lastX = x
        }
    }

    override fun grab(s: Stage, x: Float, y: Float): Grab? = when {
        pouring(s) -> Pour().also { it.move(s, x, y) }
        s.near(seat(swing(s).angle) + v(0f, .15f, 0f), x, y, 46f) -> Push(x)
        s.near(v(1.3f, 1.15f, .05f), x, y, 34f) -> Bat(x)
        else -> null
    }

    override fun tapped(s: Stage, x: Float, y: Float): Boolean {
        if (pouring(s)) {
            s.onPlane(x, y)?.let { water(s, it.x, it.z); s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s)))) }
            return true
        }
        val w = swing(s)
        if (s.near(seat(w.angle) + v(0f, .15f, 0f), x, y, 46f)) {
            val c = s.companion
            if (w.riding) {
                w.riding = false
                c.hopTo(start.first, 0f, start.second, s.reduced)
                s.say("Wheeee!", seconds = 1.4f)
            } else c.hopTo(-2.35f, 0f, -1.5f, s.reduced) {
                w.riding = true
                w.speed = if (s.reduced) 0f else 1.6f
                c.feel(Feeling.GIGGLE, 4f)
                s.say("Push me! Swipe the swing.", seconds = 2.6f)
            }
            return true
        }
        val at = s.onPlane(x, y, .05f) ?: return false
        if (hypot((at.x - 1.75f) / 1.12f, at.z - 1.35f) >= 1f) return false
        s.setToy("food", Food(at.x, at.z, s.t))
        repeat(9) { s.emit(v(at.x + s.rnd(-.18f, .18f), 1f + s.rnd(0f, .3f), at.z + s.rnd(-.18f, .18f)), v(0f, -.4f, 0f), -5f, .62f, 0xc98a4b, .07f, 1) }
        s.ripple(at.x, at.z)
        s.companion.feel(Feeling.WONDER, 3f)
        val lines = listOf("They know your footsteps.", "The gold one is a bit greedy.", "Not a word about the bread.")
        val n = s.toy("fed") { IntArray(1) }
        s.say(lines[n[0]++ % lines.size], seconds = 2.4f)
        return true
    }

    override fun busy(s: Stage): Boolean =
        s.findToy<Lamp>("lamp")?.let { abs(it.speed) > .02f || abs(it.angle) > .02f } == true ||
            s.findToy<Pot>("pot")?.let { s.t - it.since < 1.6f } == true ||
            s.findToy<Food>("food")?.let { s.t - it.since < 5f } == true || swing(s).let { it.riding || abs(it.speed) > .02f }

    override fun update(s: Stage, dt: Float) {
        s.findToy<Lamp>("lamp")?.let {
            it.speed += (-it.angle * 14f - it.speed * .9f) * dt
            it.angle = clamp(it.angle + it.speed * dt, -1.1f, 1.1f)
        }
        val w = s.findToy<Swing>("swing") ?: return
        w.speed += (-w.angle * 6.2f - w.speed * .22f) * dt
        w.angle = clamp(w.angle + w.speed * dt, -1f, 1f)
        val c = s.companion
        if (w.riding && (c.held || c.hopping)) w.riding = false
        if (w.riding) seat(w.angle).let { c.x = it.x; c.y = it.y; c.z = it.z }
    }

    override fun draw(s: Stage) = with(s) {
        wild(s).forEach { f ->
            val size = spring("wild-${f.x}-${f.z}", 1f, from = 0f)
            if (size > .03f) stamp(proto("wild-${f.kind}") { bloom(Bloom.entries[f.kind % Bloom.entries.size], 0f, 0f) }, M(null, f.x, 0f, f.z, 0f, f.x * 9, 0f, size, size, size))
        }
        findToy<V3>("canAt")?.let { p ->
            val can = M(null, p.x, 1.05f, p.z, 0f, 0f, -.75f, 1.35f, 1.35f, 1.35f)
            D(Shapes.cylinder, M(can, 0f, -.17f, 0f, sx = .17f, sy = .28f, sz = .17f), 0x7fc4ea, gloss = .8f, rim = .5f)
            rod(can, v(.12f, -.04f, 0f), v(.42f, .2f, 0f), .035f, 0x7fc4ea, gloss = .6f)
            D(Shapes.ring, M(can, -.12f, .02f, 0f, sx = .12f, sy = .14f, sz = .2f), 0x5fa9d4)
        }
        crest(0f, -2.26f, "GARDEN", place.line, 2.3f, 1.95f)
        // a second planter once the first is full
        if (shown.size > 3) {
            D(Shapes.box, M(null, 1.57f, .14f, 3.05f, sx = .72f, sy = .14f, sz = .34f), 0xa9744a, gloss = .2f)
            D(Shapes.box, M(null, 1.57f, .29f, 3.05f, sx = .64f, sy = .02f, sz = .28f), 0x5b3a24)
        }
        shown.forEachIndexed { i, plant -> plant(plant, spot(i)) }
        val label = when {
            shown.isEmpty() -> "PLANT ONE"
            data.plants.size > MAX_PLANTS -> "+${data.plants.size - MAX_PLANTS} MORE"
            else -> "TODAY"
        }
        board(null, -1.51f, .14f, 1.515f, .72f, .19f, listOf(Line(label, 96f)), bg = 0xfff4d8, ry = .12f)
        // the lantern that holds today's question
        val on = if (answeredToday) 1f else .35f + env.night * .4f
        rod(null, v(.95f, 0f, .05f), v(.95f, 1.55f, .05f), .05f, 0x5a4632)
        rod(null, v(.95f, 1.55f, .05f), v(1.3f, 1.55f, .05f), .03f, 0x5a4632)
        val l = M(null, 1.3f, 1.5f, .05f, 0f, 0f, sway(1f) * 2 + (findToy<Lamp>("lamp")?.angle ?: 0f))
        D(Shapes.cone, M(l, 0f, -.14f, 0f, sx = .18f, sy = .14f, sz = .18f), 0xc7792e)
        D(Shapes.cylinder, M(l, 0f, -.42f, 0f, sx = .14f, sy = .28f, sz = .14f), 0xffe29a, em = on)
        D(Shapes.cylinder, M(l, 0f, -.46f, 0f, sx = .17f, sy = .05f, sz = .17f), 0xc7792e)
        stringLights(v(-2.5f, 2.75f, -1.9f), v(-.96f, 1.95f, -2.2f), 8, .35f)
        stringLights(v(.96f, 1.95f, -2.2f), v(3f, 2.7f, -2.2f), 10, .4f)
        teaTable()
        // bees at the newest flowers the person grew, or by the planter before there are any
        val grown = wild(this).takeLast(3)
        grown.forEachIndexed { i, f -> bee(f.x, .75f, f.z, i) }
        if (grown.isEmpty()) for (i in 0 until 2) bee(-2.4f, .95f, 2.3f + i * .5f, i)
        // swing on the old tree
        val pushed = findToy<Swing>("swing")?.takeIf { it.riding || abs(it.speed) > .02f || abs(it.angle) > .02f }
        val a = pushed?.angle ?: if (reduced) 0f else sin(t * 1.3f) * .09f
        val top = v(-2.45f, 2.05f, -1.95f); val seat = seat(a)
        for (d in floatArrayOf(-.22f, .22f)) rod(null, v(top.x + d, top.y, top.z), v(seat.x + d, seat.y, seat.z), .012f, 0xc9b183)
        D(Shapes.box, M(null, seat.x, seat.y, seat.z, a, 0f, 0f, .3f, .035f, .12f), 0xa9744a)
        // pond life
        for ((x, z, r) in listOf(Triple(1.2f, 1f, 1f), Triple(2.25f, 1.75f, .85f), Triple(1.45f, 1.95f, .7f), Triple(2.35f, .9f, .65f))) {
            lilyPad(x, .08f + sin(tm * 1.4f + x * 3) * .006f, z, x * 4 + if (reduced) 0f else sin(t * .3f + z) * .2f, r)
            if (x < 1.3f || x > 2.3f) lotus(x, .1f, z, z, r)
        }
        val food = findToy<Food>("food")
        val pull = food?.let { clamp((t - it.since - .3f) / 1.1f, 0f, 1f) * clamp(5f - (t - it.since), 0f, 1f) } ?: 0f
        for (i in 0 until 3) koi(1.75f, 1.35f, .068f, i, food?.let { it.x to it.z }, pull)
        littleBird(-2.2f, .9f, -.3f, .9f, 0x4f9fe0)
        littleBird(-1.5f, .9f, -.55f, -1.1f + sin(tm * .7f) * .4f, 0xff8a5c)
        butterfly(-2.2f, 1.1f, 2.4f, 0, 0xffb13c); butterfly(1.9f, 1.3f, -1.4f, 1, 0x8fb4ff); butterfly(.4f, 1.6f, -2.2f, 2, 0xff8fc4)
        butterfly(-2.6f, 1.2f, -.6f, 3, 0xc99bff); butterfly(2.4f, .9f, 3.2f, 4, 0xfff06a)
    }

    /** A slack line of bulbs that wake up as it gets dark. */
    private fun Stage.stringLights(a: V3, b: V3, n: Int, sag: Float) {
        var from = a
        for (i in 1..n) {
            val k = i / n.toFloat()
            val p = v(a.x + (b.x - a.x) * k, a.y + (b.y - a.y) * k - sin(k * PI) * sag, a.z + (b.z - a.z) * k)
            rod(null, from, p, .007f, 0x4a3a2a)
            if (i < n) ball(null, p.x, p.y - .07f, p.z, .045f, .06f, .045f, intArrayOf(0xffe29a, 0xffb3a0, 0xbfe6ff)[i % 3], em = .35f + .65f * env.night)
            from = p
        }
    }

    private fun Stage.teaTable() {
        val b = M(null, TEA_X, 0f, TEA_Z)
        D(Shapes.cylinder, M(b, 0f, 0f, 0f, sx = .4f, sy = .34f, sz = .4f), 0x8b6a4e, rim = .2f)
        D(Shapes.disc, M(b, 0f, .345f, 0f, sx = .42f), 0xd9b88a)
        D(Shapes.disc, M(b, 0f, .352f, 0f, sx = .34f), 0xf7dfe6, noCast = true)
        // the pot lifts and tips when tea begins
        val pour = findToy<Pot>("pot")?.let { clamp(1f - abs(t - it.since - .7f) / .7f, 0f, 1f) } ?: 0f
        val pot = M(b, .02f, .36f + pour * .2f, -.12f, 0f, -.5f, -pour * .75f, .85f, .85f, .85f)
        D(TEAPOT, pot, 0xf6c0d1, gloss = .9f, rim = .6f)
        ball(pot, 0f, .37f, 0f, .045f, .045f, .045f, 0xe0655f, gloss = .9f)
        rod(pot, v(-.2f, .12f, 0f), v(-.4f, .3f, 0f), .04f, 0xf6c0d1, gloss = .8f)
        D(Shapes.ring, M(pot, .29f, .18f, 0f, sx = .09f, sy = .11f, sz = .28f), 0xf6c0d1, gloss = .8f)
        for ((x, z, c) in listOf(Triple(-.2f, .1f, 0xffffff), Triple(.13f, .19f, 0xd9ecff))) {
            D(Shapes.cylinder, M(b, x, .355f, z, sx = .065f, sy = .085f, sz = .065f), c, gloss = .7f, rim = .4f)
            D(Shapes.disc, M(b, x, .442f, z, sx = .055f), 0x9a5a34, noCast = true)
        }
        if (pour > .2f) repeat(1) { emit(v(TEA_X + .2f, .62f, TEA_Z - .05f), v(.1f, -.3f, .05f), -5f, .4f, 0xb9713f, .05f, 1) }
        if (!reduced && rnd() < .08f) emit(v(TEA_X - .2f, .5f, TEA_Z + .1f), v(.02f, .24f, 0f), 0f, 1.2f, 0xffffff, .11f, 0)
        if (data.paperWaiting) {
            val roll = M(b, .3f, .44f, .08f, 0f, .25f, PI / 2, 1.5f, 1.3f, 1.5f)
            D(Shapes.cylinder, M(roll, 0f, -.16f, 0f, sx = .05f, sy = .32f, sz = .05f), 0xfbf6ea, rim = .4f)
            D(Shapes.ring, M(roll, 0f, 0f, 0f, PI / 2, 0f, 0f, .054f, .054f, .6f), 0xe0655f)
            glow(v(TEA_X + .26f, .5f, TEA_Z), 0xffe69a, .7f, .2f, 2)
        }
    }

    private fun Stage.bee(cx: Float, cy: Float, cz: Float, i: Int) {
        val at = (if (reduced) 0f else t * (1.1f + i * .2f)) + i * 2.4f
        val m = M(null, cx + sin(at) * .35f, cy + sin(at * 2.7f) * .09f, cz + cos(at * .9f) * .3f, 0f, at + PI / 2, 0f)
        ball(m, 0f, 0f, 0f, .034f, .032f, .05f, 0xffc531)
        for (z in floatArrayOf(-.012f, .02f)) D(Shapes.ring, M(m, 0f, 0f, z, sx = .034f, sy = .032f, sz = .35f), 0x2a1f1a, noCast = true)
        for (side in floatArrayOf(-1f, 1f)) ball(m, side * .038f, .034f + if (reduced) 0f else sin(t * 60f) * .006f, 0f, .042f, .008f, .026f, 0xffffff, em = .6f)
    }

    private fun Stage.plant(plant: PlantItem, at: V3) {
        val kind = flowerFor(plant.id)
        // Springs from a sprout the first time, and from the old size when it grows.
        val grown = spring("plant-${plant.id}", plant.grown, from = .1f)
        val dry = if (plant.resting) V3(.95f, .82f, .6f) else V3(1f, 1f, 1f)
        crop(kind, at.x, at.y, at.z, size(kind, grown), dry)
        if (plant.tendedToday) {
            val bob = if (reduced) 0f else sin(t * 2f + at.x * 7) * .04f
            glow(v(at.x, at.y + .75f + bob, at.z), 0xffe69a, .75f, .22f, 2)
        }
    }

    override fun act(s: Stage, action: String) {
        when (action) {
            "pour" -> {
                s.setToy("pouring", true)
                s.companion.feel(Feeling.WONDER, 3f)
                s.say("Go on, get everything wet.", seconds = 2.4f)
            }
            // For anyone who can't drag: one flower at a time, in open grass.
            "plant-one" -> {
                val n = wild(s).size
                water(s, -2.5f + (n % 6) * .5f, floatArrayOf(1.78f, 3.3f, 3.75f)[n / 6 % 3])
                s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
            }
            "pour-done" -> {
                s.setToy("pouring", null); s.setToy("canAt", null)
                if (wild(s).isNotEmpty()) { s.companion.feel(Feeling.PROUD, 3f); s.say("Those are staying. You grew those.", seconds = 3f) }
                s.report(WorldTap(WorldTap.Kind.WILD, wildToText(wild(s))))
            }
        }
        if (action == "tea-pour") { s.setToy("pot", Pot(s.t)); return }
        if (action != "water") return
        s.companion.prop = Prop.CAN
        s.companion.hopTo(-.55f, 0f, 1.7f, s.reduced) {
            shown.forEach { s.kick("plant-${it.id}", 3f) }
            s.burst(v(-1.55f, 1.2f, 1.15f), 0x8fd3ff)
        }
    }

    override fun flame(s: Stage) = Flame(v(1.3f, 1.2f, .05f), 0xffb347, if (answeredToday) .6f else .32f, 1.4f)

    override fun hits(s: Stage): List<Hit> {
        val plants = shown.mapIndexed { i, p -> Hit(spot(i) + v(0f, .4f, 0f), WorldTap(WorldTap.Kind.PLANT, p.id), 30f) }
        return plants + listOfNotNull(
            if (shown.isEmpty()) Hit(v(-1.55f, .45f, 1.15f), WorldTap(WorldTap.Kind.NEW_PLANT), 60f) else null,
            Hit(v(1.3f, 1.15f, .05f), WorldTap(WorldTap.Kind.QUESTION), 44f),
            Hit(v(TEA_X - .1f, .45f, TEA_Z), WorldTap(WorldTap.Kind.TEA), 34f),
            if (data.paperWaiting) Hit(v(TEA_X + .34f, .48f, TEA_Z), WorldTap(WorldTap.Kind.PAPER), 28f) else null,
            Hit(v(-1.85f, 1.05f, -.45f), id = "bird", says = listOf("Tweet! The water is lovely.", "Chirp."))

        )
    }

    companion object {
        const val MAX_PLANTS = 6
        private const val TEA_X = -1.12f
        private const val TEA_Z = 2.78f
        private val TEAPOT = Shapes.lathe(listOf(.02f to 0f, .17f to 0f, .25f to .1f, .26f to .2f, .2f to .31f, .11f to .35f, .02f to .35f), 20)
        private val BOWL = Shapes.lathe(listOf(.02f to 0f, .2f to .02f, .16f to .3f, .14f to .55f, .3f to .66f, .55f to .82f, .6f to .92f, .5f to .9f, .3f to .8f, .02f to .78f), 26)
    }
}
