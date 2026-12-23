package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Crop
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.FoundMotif
import com.craftflowtechnologies.meetingmind.feature.world.kit.Mood
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.canoe
import com.craftflowtechnologies.meetingmind.feature.world.kit.crop
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.KeepsakesScene
import kotlin.math.cos

/*
 * The small scenes on the pages of single things: the page being written, a practice, a journey
 * and an opened capsule.
 */

/** The page being written: what it speaks of stands up as the words arrive; an open book until then. */
class WriteVignette(private val found: List<FoundMotif>, private val mood: DayTime?) : Vignette(wide = 2.35f, tall = 1.1f, lift = .55f, tiltDown = .34f) {
    override val key = "vignette-write"
    override val fixedTime: DayTime? get() = mood
    override val prop = Prop.BOOK
    override val companionScale = .55f
    private val beside = if (found.isEmpty()) 0f else .05f
    override val start = beside to .68f
    override fun companionAt() = Triple(beside, 0f, .68f)
    override val description =
        if (found.isEmpty()) "A small island with an open book: what you write will grow here"
        else "Your words standing up: " + found.joinToString { it.motif.name.lowercase() }

    override fun draw(s: Stage) = with(s) {
        island(if (found.size < 3) 1.85f else 2.3f)
        if (found.isEmpty()) {
            D(Shapes.box, M(null, 0f, .03f, .1f, 0f, .2f, 0f, .55f, .03f, .38f), 0xfbf6ec)
            D(Shapes.box, M(null, 0f, .075f, .1f, 0f, .2f, 0f, .02f, .012f, .38f), 0xc9b48a)
        } else standUp(found, .92f, 1.3f)
    }

    override fun update(s: Stage, dt: Float) = air(s, dt, found.firstNotNullOfOrNull { it.motif.weather }, mood == DayTime.NIGHT)
    override fun hits(s: Stage) = motifHits(found, .92f, 1.3f)
}

/** A practice's own bed, fuller the more it has grown, with the can out while today is still open. */
class PracticeVignette(private val plant: PlantItem, private val line: String) : Vignette(wide = 1.7f, tall = 1f, lift = .45f, tiltDown = .42f) {
    override val key = "vignette-practice-${plant.id}"
    override val prop = if (plant.tendedToday) Prop.NONE else Prop.CAN
    override val companionScale = .48f
    override val start = 1.15f to .3f
    override fun companionAt() = Triple(1.15f, 0f, .3f)
    override val description = "${plant.title}, growing in its bed"
    private val kind = listOf(Crop.LETTUCE, Crop.TOMATO, Crop.AUBERGINE, Crop.PEPPER)[Math.floorMod(plant.id.hashCode(), 4)]

    override fun shown(s: Stage, previous: WorldScene?) {
        s.companion.prop = prop
        val before = (previous as? PracticeVignette)?.plant ?: return
        if (!before.tendedToday && plant.tendedToday) {
            s.kick("grow-bed", 2.5f)
            s.burst(v(-.2f, .8f, 0f), 0xbfe8ff)
        }
    }

    override fun draw(s: Stage) = with(s) {
        island(1.65f, 1.05f)
        D(Shapes.box, M(null, -.2f, .1f, 0f, sx = .92f, sy = .12f, sz = .55f), 0xa9744a)
        D(Shapes.box, M(null, -.2f, .21f, 0f, sx = .84f, sy = .03f, sz = .48f), 0x6b4026)
        val grown = grow("bed")
        val size = (.3f + spring("size", plant.grown) * .68f + poked("bed")) * grown
        for (j in 0 until 6) crop(kind, -.75f + (j % 3) * .55f, .23f, if (j < 3) -.2f else .2f, maxOf(.02f, size))
    }

    override fun hits(s: Stage) = listOf(Hit(v(-.2f, .5f, 0f), id = "bed", says = listOf(line.ifBlank { "Gaps don’t undo it." })))
}

/** The river of a journey: a lamp for each stretch, lit behind the canoe. */
class JourneyVignette(private val data: JourneyData) : Vignette(wide = 2.6f, tall = 1f, lift = .4f, tiltDown = .5f) {
    override val key = "vignette-journey-${data.id}"
    private val posts = minOf(7, maxOf(1, data.total))
    private val lit = (0 until posts).count { data.step >= kotlin.math.ceil((it + 1) * data.total.toFloat() / posts).toInt() }
    override val fixedTime: DayTime? get() = if (data.total > 0 && data.step >= data.total) DayTime.DUSK else null
    override val companionScale = .42f
    override val description = "A river: day ${data.step} of ${data.total}"

    private fun postAt(i: Int) = v(-1.3f + i * .52f, .45f, -.72f + sin(i * 1.1f) * .22f)
    private fun boatX() = -1.55f + if (lit > 0) (lit - 1) * .52f + .25f else 0f
    override fun companionAt() = Triple(boatX() - .1f, .1f, .35f)

    override fun draw(s: Stage) = with(s) {
        D(Shapes.disc, M(null, 0f, -.02f, 0f, sx = 2.6f, sy = 1f, sz = 1.55f), 0x4fb3da, em = .2f, gloss = 1f, noCast = true)
        for (i in 0 until 3) {
            val k = (tm * .25f + i / 3f) % 1f
            D(Shapes.ring, M(null, -1.4f + i * 1.3f, 0f, .6f - i * .5f, PI / 2, 0f, 0f, .1f + k * .4f, .1f + k * .4f, .1f), 0xdff6ff, em = .8f, noCast = true)
        }
        for (i in 0 until posts) {
            val p = postAt(i)
            val on = i < lit
            D(Shapes.cylinder, M(null, p.x, -.1f, p.z, sx = .04f, sy = .45f, sz = .04f), 0x70492c)
            ball(null, p.x, .45f + poked("post-$i"), p.z, .1f, .1f, .1f, if (on) 0xffd15c else 0xd5d8cc, em = if (on) .9f else 0f)
        }
        val x = -1.55f + (boatX() + 1.55f) * grow("boat")
        val y = sin(tm * 1.6f) * .03f
        canoe(x, y - .02f, .35f, 0f, 0xa0522d)
        companion.place(x - .1f, y + .1f, .35f)
    }

    override fun hits(s: Stage) = List(posts) {
        Hit(postAt(it), radius = 30f, id = "post-$it", says = listOf(if (it < lit) "Behind you." else "Still ahead, whenever you’re ready."))
    }
}

/** A capsule on the day it opens: the lid off, the letter lifting out. */
class CapsuleVignette(private val id: String) : Vignette(wide = 1.6f, tall = 1.4f, lift = 1.0f, tiltDown = .3f) {
    override val key = "vignette-capsule-$id"
    override val fixedTime: DayTime = DayTime.DUSK
    override val companionScale = .46f
    override val start = .95f to .3f
    override fun companionAt() = Triple(.95f, 0f, .3f)
    override val description = "An opened capsule, with a letter lifting out of it"

    override fun shown(s: Stage, previous: WorldScene?) { s.companion.mood = Mood.UP }

    override fun draw(s: Stage) = with(s) {
        island(1.55f, 1f)
        val open = grow("lid")
        val pot = M(null, 0f, 0f, 0f, 0f, 0f, poked("pot"))
        D(KeepsakesScene.POT, M(pot, 0f, 0f, 0f, sx = 1.3f), 0xb5562f, gloss = .35f, rim = .4f)
        D(Shapes.ring, M(pot, 0f, .6f, 0f, PI / 2, 0f, 0f, .45f, .45f, .5f), 0xf4ead8)
        D(Shapes.sphere, M(pot, open * .75f, .97f + open * .75f, 0f, 0f, 0f, -open * .8f, .27f, .09f, .27f), 0x8a3f28, gloss = .5f)
        if (open > .3f) {
            val letter = M(pot, 0f, 1.5f + sin(tm * 2) * .07f, 0f, 0f, sin(tm) * .4f, 0f)
            D(Shapes.box, M(letter, 0f, 0f, 0f, sx = .38f, sy = .25f, sz = .025f), 0xfbf6ec, em = .5f)
            ball(letter, 0f, 0f, .045f, .09f, .09f, .04f, 0xc8506a)
        }
        for (i in 0 until 10) {
            val x = sin(i * 9 + tm * .3f) * 1.2f
            val y = .6f + (i * .31f) % 1.3f + sin(tm + i) * .1f
            glow(v(x, y, cos(i * 5 + tm * .2f) * .6f), 0xffe29a, .4f + .4f * sin(tm * 2 + i), .1f)
        }
    }

    override fun hits(s: Stage) = listOf(Hit(v(0f, .8f, 0f), id = "pot", says = listOf("It waited, and here it is.")))
}
