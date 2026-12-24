package com.craftflowtechnologies.meetingmind.feature.world.scene.journal

import com.craftflowtechnologies.meetingmind.feature.world.engine.Draw
import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.engine.clamp
import com.craftflowtechnologies.meetingmind.feature.world.engine.cos
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.FoundMotif
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.Weather
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.motif
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.JournalData
import com.craftflowtechnologies.meetingmind.feature.world.scene.PageItem
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import kotlin.math.abs
import kotlin.math.hypot

/** The journal's own world: a pop-up book you can step into, a meadow of days, a line of photos and a shelf. */
abstract class JournalScene(val data: JournalData) : WorldScene() {
    override val key: String get() = "journal-" + data.view.name.lowercase()
    override val fog get() = 30f to 75f
    override val prop = Prop.NONE

    companion object {
        /** Gently rolling ground that stays flat around the book. */
        private fun rollLow(y: Float, a: Float): (Float, Float) -> Float = { x, z ->
            y + (sin(x * .33f) * cos(z * .29f) + sin(z * .17f) * .6f) * a * clamp((hypot(x, z) - 5f) / 8f, 0f, 1f)
        }

        internal fun stageGround() = Ground(
            height = rollLow(-.14f, .9f),
            colour = earth(0x74aa44, 0xa9c75a),
            grass = intArrayOf(0x62983a, 0xcbd86c),
            hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4),
            avoid = { x, z -> abs(x) < 3.15f && z > -2.5f && z < 3.5f }
        )

        internal fun memoryGround() = Ground(
            height = rollLow(0f, 1.1f),
            colour = earth(0x76ac45, 0xb4cb5e),
            grass = intArrayOf(0x5f9a3a, 0xd2dc6e),
            hills = intArrayOf(0x8fbf7e, 0x8cb3a0, 0xa3b9c4)
        )

        internal fun Draw.stageScenery() {
            tree(Tree.OAK, -4.6f, -5f, 1.25f, -.14f); tree(Tree.BLOSSOM, 4.6f, -6f, 1.15f, -.14f); tree(Tree.OAK, 3f, -12f, 1.5f, -.2f); tree(Tree.VIOLET, -4f, -13f, 1.5f, -.2f)
            bush(-3.7f, -2.2f, .55f, y = -.14f); bush(3.8f, -1.8f, .6f, y = -.14f)
            for ((x, z) in listOf(-3.6f to 1.6f, 3.6f to .6f, -3.3f to -.6f, 3.4f to 2.8f, -2.8f to -3.4f, 2.6f to -3.6f, -1f to -4f, 1.2f to -4.4f))
                border(x, z, .6f, .45f, 12, listOf(Bloom.DAISY, Bloom.GOLD, Bloom.LAVENDER, Bloom.BLUE, Bloom.TULIP))
            for ((x, z) in listOf(-3.2f to 2.6f, -3.45f to 2.35f)) {
                D(Shapes.cylinder, M(null, x, -.14f, z, sx = .06f, sy = .2f, sz = .06f), 0xf4ecd8)
                D(Shapes.sphere, M(null, x, .08f, z, sx = .17f, sy = .1f, sz = .17f), 0xd9534a, gloss = .6f)
            }
        }
    }
}

/** A scene that shows one page: its sky, its motifs standing up, and their words when touched. */
abstract class PageScene(data: JournalData) : JournalScene(data) {
    val page: PageItem? get() = data.page

    internal val motifs: List<FoundMotif> = motifsOf(data.page)

    override val fixedTime: DayTime get() = skyOf(page)

    /** When this page came into view. */
    internal var shownAt = 0f

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = previous as? PageScene
        shownAt = if (before != null && before.page?.id == page?.id) before.shownAt else s.t
    }

    /** How far up the [i]th motif stands, 0 to about 1. */
    internal fun Stage.risen(i: Int, folded: Boolean): Float {
        val id = "motif-${page?.id}-${motifs[i].motif.id}"
        val due = !folded && (reduced || t - shownAt > .35f + i * .11f)
        return spring(id, if (due) 1f else 0f, from = 0f, k = 11f * 6f, d = 4.2f * 2f)
    }

    /** Where each motif stands: floor slots, or two places overhead for things of the sky. */
    internal fun places(inside: Boolean): List<Pair<V3, Float>> {
        val slots = if (inside) WORLD_SLOTS else FLOOR_SLOTS
        var slot = 0
        var high = 0
        return motifs.map { found ->
            val m = found.motif
            if (m.flat) (if (inside) v(0f, 0f, -1.6f) to 2.1f else v(.05f, .07f, .22f) to 1.05f)
            else if (!inside && m.sky && high < 2) v(SKY_SLOTS[high][0], .07f, SKY_SLOTS[high][1]) to SKY_SLOTS[high++][2]
            else {
                val q = slots[slot++ % slots.size]
                v(q[0], if (inside) 0f else .07f, q[1]) to (if (inside) (if (m.sky) 1.9f else 1.65f) else q[2])
            }
        }
    }

    internal fun Stage.popups(inside: Boolean, folded: Boolean) {
        places(inside).forEachIndexed { i, (at, size) ->
            val m = motifs[i].motif
            val k = risen(i, folded)
            if (k < .02f) return@forEachIndexed
            val since = since("motif-${m.id}")
            val poke = if (since != null && since < .5f && !reduced) (1 - since * 2) * sin(since * 22f) * .12f else 0f
            val y = if (inside) ground!!.height(at.x, at.z) else at.y
            val base = if (m.flat || inside) {
                val wide = if (m.flat) size * k else size
                M(null, at.x, y, at.z, 0f, 0f, poke, wide, size * maxOf(.02f, if (inside) k else 1f), wide)
            } else M(null, at.x, y, at.z, -(1 - minOf(1.15f, k)) * PI / 2, 0f, poke, size, size, size)
            m.build.invoke(this, base)
        }
    }

    internal fun motifHits(inside: Boolean): List<Hit> = places(inside).mapIndexed { i, (at, size) ->
        val found = motifs[i]
        val m = found.motif
        val up = if (m.flat) .1f else if (m.sky) 1.3f * size else .55f * size
        val line = found.line
        val says = if (line.isEmpty()) m.name else "“" + (if (line.length > 80) line.take(79).trimEnd() + "…" else line) + "”"
        Hit(v(at.x, at.y + up, at.z), radius = 46f, id = "motif-${m.id}", says = listOf(says))
    }

    /** Rain or snow when the page says so. */
    internal fun weather(s: Stage, dt: Float, wide: Boolean) {
        val w = motifs.firstNotNullOfOrNull { it.motif.weather }
        if (w != null && s.rnd() < dt * if (wide) 45f else 16f) {
            val snow = w == Weather.SNOW
            s.emit(
                v(s.rnd(-1f, 1f) * if (wide) 5f else 2.1f, if (wide) s.rnd(3f, 5f) else s.rnd(2.4f, 3f), s.rnd(-1f, 1f) * (if (wide) 4f else 1.2f) - if (wide) 1f else 0f),
                v(0f, if (snow) -.6f else -3.2f, 0f), 0f, if (snow) 3.5f else 1f, if (snow) 0xffffff else 0xa9d4ff, if (snow) .09f else .07f, 1
            )
        }
    }

    companion object {
        private val FLOOR_SLOTS = listOf(floatArrayOf(-1.3f, -.35f, 1.2f), floatArrayOf(1.28f, -.3f, 1.2f), floatArrayOf(-.02f, -.7f, .95f), floatArrayOf(-1.36f, .85f, 1f), floatArrayOf(1.38f, .9f, 1f))
        private val SKY_SLOTS = listOf(floatArrayOf(1.82f, -1.05f, .95f), floatArrayOf(-1.82f, -1.05f, .95f))
        private val WORLD_SLOTS = listOf(floatArrayOf(-1.75f, -2.3f, 1f), floatArrayOf(1.85f, -2.7f, 1f), floatArrayOf(.1f, -4.6f, 1f), floatArrayOf(-1.6f, -.1f, 1f), floatArrayOf(1.7f, -.2f, 1f))

        private val NIGHT_WORDS = Regex("""\b(night|tonight|evening|late)\b""", RegexOption.IGNORE_CASE)

        /** A sealed page is always night; heavier days are dusk. */
        fun skyOf(page: PageItem?): DayTime = when {
            page == null -> DayTime.DAY
            page.sealed -> DayTime.NIGHT
            page.mood != 3 && NIGHT_WORDS.containsMatchIn(page.text) -> DayTime.NIGHT
            page.mood == 0 || page.mood == 1 -> DayTime.DUSK
            else -> DayTime.DAY
        }

        /** What stands up on a page: nothing when sealed, trees and flowers when nothing is named. */
        fun motifsOf(page: PageItem?): List<FoundMotif> {
            if (page == null || page.sealed) return emptyList()
            val found = motifsIn(page.text)
            if (found.isNotEmpty() || page.text.isBlank()) return found
            return listOf(FoundMotif(motif("trees"), 0, ""), FoundMotif(motif("flowers"), 0, ""))
        }
    }
}
