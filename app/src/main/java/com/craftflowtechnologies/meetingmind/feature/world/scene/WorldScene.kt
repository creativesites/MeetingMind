package com.craftflowtechnologies.meetingmind.feature.world.scene

import com.craftflowtechnologies.meetingmind.feature.world.engine.Env
import com.craftflowtechnologies.meetingmind.feature.world.engine.Pool
import com.craftflowtechnologies.meetingmind.feature.world.engine.V3
import com.craftflowtechnologies.meetingmind.feature.world.kit.DayTime
import com.craftflowtechnologies.meetingmind.feature.world.kit.Outfit
import com.craftflowtechnologies.meetingmind.feature.world.kit.Prop

/** A lake or river: a disc of water at [level]. */
class Water(val level: Float, val x: Float, val z: Float, val rx: Float, val rz: Float) {
    fun pool() = Pool(x, level, z, rx, rz)
}

/** The land of a place. */
class Ground(
    val height: (Float, Float) -> Float,
    val colour: (Float, Float) -> V3,
    val grass: IntArray,
    val hills: IntArray,
    val hillsAt: Float = -19f,
    val water: Water? = null,
    val pools: List<Pool> = emptyList(),
    /** True where grass, flowers and hops don't go. */
    val avoid: (Float, Float) -> Boolean = { _, _ -> false }
)

/** Something tappable: a point, how near counts (in dp), what it means and what it says. */
class Hit(
    val at: V3,
    val tap: WorldTap? = null,
    val radius: Float = 44f,
    val id: String = "",
    val says: List<String> = emptyList()
)

class Flame(val at: V3, val glow: Int, val glowAlpha: Float, val size: Float, /** How much it lights what is round it. */ val light: Float = 1f)

/** How the finishing pass colours a picture. The defaults are the bright look most places have. */
class Grade(
    val saturation: Float = 1.13f, val exposure: Float = 1f, val contrast: Float = 1.05f,
    val pivot: Float = .3f, val vignette: Float = .3f
)

/** A place's own light: its skies through the day, its finish, and whether the storybook extras show. */
class Look(
    val env: (DayTime) -> Env,
    val grade: Grade = Grade(),
    /** Clouds, birds, meadow flowers and fireflies. */
    val extras: Boolean = false
)

/** A name pinned to a point in the world. */
class Mark(val id: String, val text: String, val at: V3)

/** A [Mark] as it lands on the screen, in pixels. */
data class Pin(val id: String, val text: String, val x: Int, val y: Int)

/** One scene: a place, a journal view, the map or a vignette. It draws data and reports taps; it never navigates. */
abstract class WorldScene {
    /** Scenes with the same key are the same place: the camera and companion stay put when data changes. */
    abstract val key: String
    open val ground: Ground? = null
    /** A place that is always at one time of day; null follows the clock. */
    open val fixedTime: DayTime? = null
    open val pose: Pose = Pose()
    /** The pose for a view of this shape ([aspect] is width over height). */
    open fun poseFor(aspect: Float): Pose = pose
    /** Whether the soft-focus finishing pass runs; small views go without. */
    open val finishing: Boolean = true
    /** How far a sideways drag can turn the view. */
    open val turn: Float = .75f
    open val shadowSize: Float = 9.5f
    /** Where the fog starts and ends; null follows the camera. */
    open val fog: Pair<Float, Float>? = null
    /** Strength of the miniature soft focus. */
    open val tilt: Float = .85f
    open val outfit: Outfit = Outfit()
    open val prop: Prop = Prop.NONE
    open val greeting: String? = null
    open val start: Pair<Float, Float> = 0f to 1.9f
    open val companionScale: Float = .95f
    /** Whether the companion is in this scene and can be tapped to hop. */
    open val hasCompanion: Boolean = true
    /** What the scene shows, for screen readers. */
    abstract val description: String

    /** This place's own light; null is the shared bright one. */
    open val light: Look? = null
    /** Names to pin over things, read each frame. */
    open fun marks(s: Stage): List<Mark> = emptyList()
    /** A tap on open ground at [x], [z]. True when the scene walks there itself. */
    open fun walkTo(s: Stage, x: Float, z: Float): Boolean = false
    /** Scenery that never moves; merged into a few meshes and built once. */
    open fun build(s: Stage) {}
    abstract fun draw(s: Stage)
    open fun update(s: Stage, dt: Float) {}
    open fun hits(s: Stage): List<Hit> = emptyList()
    open fun flame(s: Stage): Flame? = null
    /** Where the companion stands: x, y, z. */
    open fun companionAt(): Triple<Float, Float, Float> = Triple(start.first, ground?.height?.invoke(start.first, start.second) ?: 0f, start.second)
    /** How far the picture is lifted; null follows the card. */
    open val shift: Float? get() = null
    /** True while the camera is looking up at the sky. */
    open val lookingUp: Boolean get() = false
    /** Called each time this scene is shown: on arrival, and again when its data changes ([previous] then has the same key). */
    open fun shown(s: Stage, previous: WorldScene?) {}
    /** True when a sideways swipe means newer or older rather than turning the view. */
    open val swipes: Boolean get() = false
    /** A card button that moves something here ("water", "up", "paddle"…). */
    open fun act(s: Stage, action: String) {}
    /** A drag began at [x], [y]: what it takes hold of, or null to look around. */
    open fun grab(s: Stage, x: Float, y: Float): Grab? = null
    /** A finger rests at [x], [y]. True when something starts that needs holding. */
    open fun press(s: Stage, x: Float, y: Float): Boolean = false
    /** The finger has left. True when holding it did something, so it wasn't also a tap. */
    open fun unpress(s: Stage): Boolean = false
    /** A tap the scene handles itself, before [hits]. */
    open fun tapped(s: Stage, x: Float, y: Float): Boolean = false
    /** True while something of the scene's own is moving, so a still view keeps drawing. */
    open fun busy(s: Stage): Boolean = false
    /** Drawn after the scene, over everything, for lines and labels in the sky. */
    open fun overlay(s: Stage) {}
}
