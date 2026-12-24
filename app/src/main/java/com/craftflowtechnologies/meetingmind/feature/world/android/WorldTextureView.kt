package com.craftflowtechnologies.meetingmind.feature.world.android

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.SurfaceTexture
import android.os.Handler
import android.os.Looper
import android.view.TextureView
import android.view.View
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap

/**
 * A view of one world. Every change goes to the world thread; taps come back on the main thread.
 * Gestures are read by the composable around it, so they share the page's scrolling.
 */
@SuppressLint("ViewConstructor")
class WorldTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {
    private val main = Handler(Looper.getMainLooper())
    private val surface = WorldSurface(WorldController())
    private var onScreen = true

    var onTap: (WorldTap) -> Unit = {}
    var onFailure: () -> Unit = {}
    var onLift: () -> Unit = {}

    init {
        surfaceTextureListener = this
        surface.controller.onTap = { tap -> main.post { onTap(tap) } }
        surface.controller.onLift = { main.post { onLift() } }
        surface.onFailure = { onFailure() }
    }

    fun show(scene: WorldScene) = WorldThread.post {
        surface.controller.show(scene)
        surface.dirty = true
    }

    /** Settings that change how (and whether) frames are drawn. */
    fun configure(reduced: Boolean, saver: Boolean, cardShare: Float, minuteOfDay: Int) = WorldThread.post {
        surface.reduced = reduced
        surface.saver = saver
        surface.controller.stage.reduced = reduced
        surface.controller.cardShare = cardShare
        surface.controller.minuteOfDay = minuteOfDay
        surface.dirty = true
    }

    /** False while scrolled out of sight. */
    fun setInView(inView: Boolean) = WorldThread.post {
        if (surface.inView == inView) return@post
        surface.inView = inView
        surface.lastFrame = 0L
        surface.dirty = true
    }

    private fun setRunning(running: Boolean) = WorldThread.post {
        surface.visible = running
        surface.lastFrame = 0L
        surface.dirty = true
    }

    fun tap(x: Float, y: Float) = WorldThread.post { surface.controller.tap(x, y); surface.dirty = true }
    fun grab(x: Float, y: Float) = WorldThread.post { surface.controller.grab(x, y); surface.dirty = true }
    fun drag(dx: Float, dy: Float) = WorldThread.post { surface.controller.drag(dx, dy); surface.dirty = true }
    fun press(x: Float, y: Float) = WorldThread.post { surface.controller.press(x, y); surface.dirty = true }
    fun unpress() = WorldThread.post { surface.controller.unpress(); surface.dirty = true }
    fun release() = WorldThread.post { surface.controller.release(); surface.dirty = true }
    fun lift(x: Float, y: Float) = WorldThread.post { surface.controller.lift(x, y); surface.dirty = true }
    fun carry(x: Float, y: Float) = WorldThread.post { surface.controller.carry(x, y); surface.dirty = true }
    fun drop() = WorldThread.post { surface.controller.drop(); surface.dirty = true }
    fun cancelCarry() = WorldThread.post { surface.controller.cancelCarry(); surface.dirty = true }
    /** A card button that moves something in the world. */
    fun act(action: String) = WorldThread.post { surface.controller.act(action); surface.dirty = true }

    override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) =
        WorldThread.attach(context.applicationContext, surface, texture, width, height, resources.displayMetrics.density)

    override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) =
        WorldThread.resize(surface, width, height, resources.displayMetrics.density)

    override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
        WorldThread.detach(surface, texture)
        return false
    }

    override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        val now = visibility == View.VISIBLE
        if (now != onScreen) { onScreen = now; setRunning(now) }
    }
}
