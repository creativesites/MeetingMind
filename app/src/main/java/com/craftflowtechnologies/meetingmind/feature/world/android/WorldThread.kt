package com.craftflowtechnologies.meetingmind.feature.world.android

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.Log
import android.view.Choreographer
import com.craftflowtechnologies.meetingmind.feature.world.engine.Renderer
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController

/** One on-screen world: its controller and the surface it draws to. Touched only on the world thread. */
internal class WorldSurface(val controller: WorldController) {
    var texture: SurfaceTexture? = null
    var egl: EGLSurface? = null
    /** Set only under apksim, where [egl] is off screen. */
    var mirror: SimulatorMirror? = null
    var width = 0
    var height = 0
    /** The window is showing, and the view is on the part of the page being looked at. */
    var visible = true
    var inView = true
    /** Still pictures only: draw when something changes. */
    var reduced = false
    /** Battery saver: half the frames. */
    var saver = false
    var dirty = true
    var lastFrame = 0L
    var onFailure: () -> Unit = {}

    val wantsFrames: Boolean get() = egl != null && visible && inView && width > 0 && (!reduced || dirty || controller.busy)
}

/**
 * The one thread, GL context and [Renderer] every world view shares, so a page with several small
 * scenes costs one context and one copy of each mesh.
 */
internal object WorldThread {
    private const val TAG = "World"
    private val thread by lazy { HandlerThread("world").apply { start() } }
    val handler by lazy { Handler(thread.looper) }
    private val main by lazy { Handler(Looper.getMainLooper()) }

    // Null until first used: the EGL14 "none" constants aren't there off a phone (Robolectric).
    private var display: EGLDisplay? = null
    private var context: EGLContext? = null
    private var config: EGLConfig? = null
    private var renderer: Renderer? = null
    private val surfaces = ArrayList<WorldSurface>()
    private var scheduled = false

    fun post(block: () -> Unit) {
        handler.post {
            block()
            wake()
        }
    }

    /** Starts drawing [surface] onto [texture]. */
    fun attach(app: Context, surface: WorldSurface, texture: SurfaceTexture, width: Int, height: Int, density: Float) = post {
        guard(surface) {
            handler.removeCallbacks(release)
            ensureContext(app)
            surface.texture = texture
            surface.width = width; surface.height = height; surface.dirty = true; surface.lastFrame = 0L
            open(surface)
            surface.controller.resize(width, height, density)
            if (surface !in surfaces) surfaces.add(surface)
        }
    }

    fun resize(surface: WorldSurface, width: Int, height: Int, density: Float) = post {
        surface.width = width; surface.height = height; surface.dirty = true
        // A window surface follows its texture; the simulator's off-screen one has to be made again.
        if (surface.mirror != null) guard(surface) { close(surface); open(surface) }
        surface.controller.resize(width, height, density)
    }

    private fun open(surface: WorldSurface) {
        val texture = checkNotNull(surface.texture)
        val made = if (SimulatorMirror.needed) {
            surface.mirror = SimulatorMirror(texture, surface.width, surface.height)
            val size = intArrayOf(EGL14.EGL_WIDTH, surface.width, EGL14.EGL_HEIGHT, surface.height, EGL14.EGL_NONE)
            EGL14.eglCreatePbufferSurface(display, config, size, 0)
        } else {
            EGL14.eglCreateWindowSurface(display, config, texture, intArrayOf(EGL14.EGL_NONE), 0)
        }
        check(made != null && made != EGL14.EGL_NO_SURFACE) { "no surface: ${EGL14.eglGetError()}" }
        surface.egl = made
    }

    private fun close(surface: WorldSurface) {
        surface.egl?.let { egl ->
            EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(display, egl)
        }
        surface.egl = null
        surface.mirror?.release()
        surface.mirror = null
    }

    /** Stops drawing and frees the surface. The texture is released here, once EGL has let go of it. */
    fun detach(surface: WorldSurface, texture: SurfaceTexture) = post {
        drop(surface)
        texture.release()
        if (surfaces.isEmpty()) handler.postDelayed(release, 10_000)
    }

    private fun drop(surface: WorldSurface) {
        surfaces.remove(surface)
        close(surface)
        surface.texture = null
    }

    /** Lets the context go when no world has been on screen for a while. */
    private val release = Runnable {
        if (surfaces.isNotEmpty()) return@Runnable
        renderer = null
        context?.let { EGL14.eglDestroyContext(display, it) }
        context = null
    }

    private fun ensureContext(app: Context) {
        if (context == null) {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "no EGL" }
            // Smooth edges where the GPU offers them.
            // Not under the simulator: a multisampled off-screen surface can't be read back.
            config = choose(samples = if (SimulatorMirror.needed) 0 else 4, depth = 24) ?: choose(samples = 0, depth = 24) ?: choose(samples = 0, depth = 16)
            checkNotNull(config) { "no EGL config" }
            context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
                .takeUnless { it == EGL14.EGL_NO_CONTEXT }
            checkNotNull(context) { "no GL context" }
            renderer = null
        }
        this.app = app.applicationContext
    }

    private var app: Context? = null

    private fun choose(samples: Int, depth: Int): EGLConfig? {
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE, if (SimulatorMirror.needed) EGL14.EGL_PBUFFER_BIT else EGL14.EGL_WINDOW_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_DEPTH_SIZE, depth,
            EGL14.EGL_SAMPLE_BUFFERS, if (samples > 0) 1 else 0,
            EGL14.EGL_SAMPLES, samples,
            EGL14.EGL_NONE
        )
        val found = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        return if (EGL14.eglChooseConfig(display, wanted, 0, found, 0, 1, count, 0) && count[0] > 0) found[0] else null
    }

    private fun wake() {
        if (scheduled || surfaces.none { it.wantsFrames }) return
        scheduled = true
        Choreographer.getInstance().postFrameCallback(tick)
    }

    private val tick: Choreographer.FrameCallback = Choreographer.FrameCallback { now ->
        scheduled = false
        for (surface in surfaces.toList()) {
            if (!surface.wantsFrames) continue
            val seconds = if (surface.lastFrame == 0L) 1f / 60 else (now - surface.lastFrame) / 1e9f
            // Battery saver draws every other vsync.
            if (surface.saver && surface.lastFrame != 0L && seconds < 1f / 36) continue
            surface.lastFrame = now
            guard(surface) { draw(surface, seconds.coerceIn(0f, .05f)) }
        }
        wake()
    }

    private fun draw(surface: WorldSurface, dt: Float) {
        val egl = surface.egl ?: return
        check(EGL14.eglMakeCurrent(display, egl, egl, context)) { "lost surface: ${EGL14.eglGetError()}" }
        val r = renderer ?: Renderer(AndroidGl(), AndroidPlatform(checkNotNull(app))).also { renderer = it }
        surface.controller.advance(dt)
        surface.dirty = false
        r.render(surface.controller.frame(), surface.width, surface.height)
        if (!surface.saver && !surface.reduced && surfaces.size == 1) r.watchSpeed(dt)
        surface.mirror?.present() ?: EGL14.eglSwapBuffers(display, egl)
    }

    /** A GPU that can't run the world must never take the app down: the screen falls back to the classic one. */
    private inline fun guard(surface: WorldSurface, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            Log.w(TAG, "The world can't be drawn here", e)
            drop(surface)
            main.post { surface.onFailure() }
        }
    }
}
