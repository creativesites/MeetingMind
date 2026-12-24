package com.craftflowtechnologies.meetingmind.feature.world.scene.journal

import com.craftflowtechnologies.meetingmind.feature.world.engine.M
import com.craftflowtechnologies.meetingmind.feature.world.engine.PI
import com.craftflowtechnologies.meetingmind.feature.world.engine.Shapes
import com.craftflowtechnologies.meetingmind.feature.world.engine.sin
import kotlin.math.tan
import com.craftflowtechnologies.meetingmind.feature.world.engine.v
import com.craftflowtechnologies.meetingmind.feature.world.kit.Bloom
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.FoundMotif
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop
import com.craftflowtechnologies.meetingmind.feature.world.kit.Tree
import com.craftflowtechnologies.meetingmind.feature.world.kit.Weather
import com.craftflowtechnologies.meetingmind.feature.world.kit.border
import com.craftflowtechnologies.meetingmind.feature.world.kit.bush
import com.craftflowtechnologies.meetingmind.feature.world.kit.butterfly
import com.craftflowtechnologies.meetingmind.feature.world.kit.canopy
import com.craftflowtechnologies.meetingmind.feature.world.kit.motifsIn
import com.craftflowtechnologies.meetingmind.feature.world.kit.tree
import com.craftflowtechnologies.meetingmind.feature.world.scene.Ground
import com.craftflowtechnologies.meetingmind.feature.world.scene.Hit
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pose
import com.craftflowtechnologies.meetingmind.feature.world.scene.Stage
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.earth
import com.craftflowtechnologies.meetingmind.feature.world.scene.rolling
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Behind the reading board: the journal glade, with a wooden ledge under the board where Zuri sits
 * and what the current paragraph names stands up. [ledge] is how far down the screen the ledge lies,
 * from the top (0) to the bottom (1).
 */
class ReadScene(
    private val motifs: List<FoundMotif>,
    private val sky: DayTime,
    private val ledge: Float,
    override val description: String = "The journal glade behind the reading board"
) : WorldScene() {
    override val key = "read"
    override val fixedTime get() = sky
    override val start = ZURI_X to 0f
    override val companionScale = .56f
    override val prop = Prop.NONE
    override val turn = 0f
    override val tilt = .5f
    override val shift: Float get() = 1f - 2f * ledge

    override fun poseFor(aspect: Float): Pose {
        // The ledge spans the width of a phone; a wide screen stands a little further back.
        val dist = (SPAN / 2 / (tan(FOV / 2) * aspect)).coerceIn(7.5f, 11f)
        return Pose(tx = 0f, ty = LEDGE_Y, tz = 0f, dist = dist, pitch = .06f, fov = FOV)
    }

    override val ground = Ground(
        height = rolling(.7f, 9f),
        colour = earth(0x7cad46, 0xb3c65c, path = { x, z -> 1.3f - hypot(x * .7f, z + 1f) * .6f }),
        grass = intArrayOf(0x669a3a, 0xd0d56c),
        hills = intArrayOf(0x93bd74, 0x8eb197, 0xa6bac2),
        // Zuri stays on the ledge: a tap on the grass does not send them off it.
        avoid = { x, z -> abs(x) < 4.1f && z > -2.3f && z < 4.6f }
    )

    override fun companionAt() = Triple(ZURI_X, LEDGE_Y, .08f)

    private var leaving: List<FoundMotif> = emptyList()
    private var shownAt = 0f

    override fun shown(s: Stage, previous: WorldScene?) {
        val before = (previous as? ReadScene)
        leaving = before?.motifs.orEmpty().filter { b -> motifs.none { it.motif.id == b.motif.id } }
        shownAt = s.t
    }

    override fun build(s: Stage) = with(s) {
        fun trunk(x: Float, z: Float, top: Float) = rod(null, v(x, 0f, z), v(x - .2f, top, z), .3f, 0x7a5238, rim = .2f)
        trunk(-2.9f, -3.6f, 4.2f)
        swaying(.008f) {
            for (c in listOf(floatArrayOf(-2.8f, 5.2f, 1.7f), floatArrayOf(-1.2f, 5.9f, 1.3f), floatArrayOf(-4.2f, 4.4f, 1.1f), floatArrayOf(1.9f, 6.3f, 1f)))
                canopy(c[0], c[1], -3.6f, c[2], intArrayOf(0x4a9446, 0x5ca94c, 0x3d823f, 0x6db556), Math.round(100 * c[2]), .66f, .11f)
        }
        border(-2.2f, -2.2f, .9f, .6f, 24, listOf(Bloom.DAISY, Bloom.BLUE, Bloom.LAVENDER))
        border(2.1f, -2f, .9f, .6f, 24, listOf(Bloom.TULIP, Bloom.DAISY, Bloom.GOLD))
        border(0f, 1.6f, 2.4f, .5f, 40, listOf(Bloom.LAVENDER, Bloom.DAISY, Bloom.GOLD, Bloom.TULIP))
        bush(-3.3f, -1f, .55f); bush(3.2f, -1.2f, .6f)
        tree(Tree.ACACIA, 4.6f, -6f, 1.3f); tree(Tree.BLOSSOM, -5.6f, -8f, 1.2f); tree(Tree.OAK, 2.6f, -10f, 1.2f)
        // The ledge: two posts and a plank with a lighter lip.
        for (x in floatArrayOf(-1.8f, 1.8f)) D(Shapes.cylinder, M(null, x, 0f, -.1f, sx = .09f, sy = LEDGE_Y - .1f, sz = .09f), 0x6e4a33)
        D(Shapes.box, M(null, 0f, LEDGE_Y - .09f, 0f, sx = 2.25f, sy = .085f, sz = .34f), 0xa9794c, gloss = .25f)
        D(Shapes.box, M(null, 0f, LEDGE_Y - .045f, .345f, sx = 2.25f, sy = .035f, sz = .012f), 0xd9b88a, gloss = .3f)
    }

    private fun Stage.stand(found: FoundMotif, slot: Int, up: Boolean, delay: Float) {
        val m = found.motif
        val due = up && (reduced || t - shownAt > delay)
        val k = spring("read-${m.id}", if (due) 1f else 0f, from = 0f, k = 62f, d = 8.6f)
        if (k < .02f) return
        val since = since("read-${m.id}")
        val poke = if (since != null && since < .5f && !reduced) (1 - since * 2) * sin(since * 22f) * .12f else 0f
        m.build.invoke(this, M(null, SLOTS[slot], LEDGE_Y, 0f, -(1 - minOf(1.15f, k)) * PI / 2, 0f, poke, SIZE, SIZE, SIZE))
    }

    /** Things that stand on a ledge: not the floor paintings (a lake, a road) or the things of the sky. */
    private val standing = motifs.filter { !it.motif.flat && !it.motif.sky }.take(SLOTS.size)

    override fun draw(s: Stage) = with(s) {
        leaving.filter { !it.motif.flat && !it.motif.sky }.take(SLOTS.size).forEachIndexed { i, f -> stand(f, i, up = false, delay = 0f) }
        standing.forEachIndexed { i, f -> stand(f, i, up = true, delay = .12f + i * .12f) }
        // Two lanterns hang either side of the board.
        for ((i, x) in floatArrayOf(-2.02f, 2.02f).withIndex()) {
            val d = if (reduced) 0f else sin(t * 1.1f + i * 1.7f) * .04f
            rod(null, v(x, LEDGE_Y + 1.5f, -.2f), v(x + d, LEDGE_Y + .95f, -.2f), .008f, 0x3a2a1a)
            D(Shapes.puff, M(null, x + d, LEDGE_Y + .82f, -.2f, sx = .1f, sy = .13f, sz = .1f), 0xffd98a, em = if (sky == DayTime.DAY) .5f else .95f)
        }
        if (sky == DayTime.DAY) butterfly(1.8f, LEDGE_Y + .9f, .5f, 2, 0x8fb4ff)
    }

    override fun update(s: Stage, dt: Float) {
        val w = motifs.firstNotNullOfOrNull { it.motif.weather }
        if (w != null && s.rnd() < dt * 30f) {
            val snow = w == Weather.SNOW
            s.emit(
                v(s.rnd(-3f, 3f), s.rnd(4f, 6f), s.rnd(-2.4f, -.4f)), v(0f, if (snow) -.7f else -3.4f, 0f), 0f,
                if (snow) 5f else 1.5f, if (snow) 0xffffff else 0xa9d4ff, if (snow) .09f else .07f, 1
            )
        }
        if (sky != DayTime.DAY && s.rnd() < dt * 4f) s.emit(v(s.rnd(-3f, 3f), s.rnd(.4f, 2.6f), s.rnd(-2f, 1f)), v(s.rnd(-.1f, .1f), s.rnd(.03f, .12f), 0f), 0f, 3f, 0xffd45e, .08f, 1)
    }

    override fun hits(s: Stage): List<Hit> = standing.mapIndexed { i, f ->
        val line = f.line
        val says = if (line.isEmpty()) f.motif.name else "“" + (if (line.length > 80) line.take(79).trimEnd() + "…" else line) + "”"
        Hit(v(SLOTS[i], LEDGE_Y + .45f, 0f), radius = 40f, id = "read-${f.motif.id}", says = listOf(says))
    }

    companion object {
        private const val LEDGE_Y = 1f
        private const val SPAN = 4.3f
        private const val FOV = .96f
        private const val ZURI_X = -1.45f
        private const val SIZE = .72f
        private val SLOTS = floatArrayOf(-.2f, .82f, 1.68f)

        private val NIGHT = Regex("""\b(night|tonight|midnight|stars?|bed)\b""", RegexOption.IGNORE_CASE)
        private val DUSK = Regex("""\b(evening|dinner|supper|sunset|tired|rain(ing|ed)?)\b""", RegexOption.IGNORE_CASE)

        /** The sky follows the paragraph being read. */
        fun skyOf(text: String): DayTime = when {
            NIGHT.containsMatchIn(text) -> DayTime.NIGHT
            DUSK.containsMatchIn(text) -> DayTime.DUSK
            else -> DayTime.DAY
        }

        /** What the paragraph names, to stand on the ledge. */
        fun motifsOf(text: String): List<FoundMotif> = motifsIn(text, 3)
    }
}
