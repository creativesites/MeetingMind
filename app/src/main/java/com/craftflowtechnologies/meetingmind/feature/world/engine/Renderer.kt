package com.craftflowtechnologies.meetingmind.feature.world.engine

import java.util.IdentityHashMap

/**
 * Draws a [Frame]: shadows, sky, the lit world, painted words, water, glass, glows, then the
 * finishing pass. One renderer per GL context; call it only on that context's thread.
 */
class Renderer(private val gl: Gl, private val platform: Platform) {
    private class Program(val gl: Gl, vertex: String, fragment: String) {
        val id = gl.program(vertex, fragment)
        private val locations = HashMap<String, Int>()
        operator fun get(name: String): Int = locations.getOrPut(name) { gl.uniformLocation(id, name) }
    }

    private class Uploaded(val vbo: Int, val ibo: Int, val count: Int, var used: Long)
    private class Target(val texture: Int, val framebuffer: Int, val width: Int, val height: Int)

    private val lit = Program(gl, Shaders.LIT_V, Shaders.LIT_F)
    private val depth = Program(gl, Shaders.DEPTH_V, Shaders.DEPTH_F)
    private val sky = Program(gl, Shaders.SKY_V, Shaders.SKY_F)
    private val sign = Program(gl, Shaders.SIGN_V, Shaders.SIGN_F)
    private val water = Program(gl, Shaders.WATER_V, Shaders.WATER_F)
    private val points = Program(gl, Shaders.POINTS_V, Shaders.POINTS_F)
    private val blur by lazy { Program(gl, Shaders.POST_V, Shaders.BLUR_F) }
    private val grade by lazy { Program(gl, Shaders.POST_V, Shaders.GRADE_F) }

    private val meshes = IdentityHashMap<Mesh, Uploaded>()
    private val textures = LinkedHashMap<String, Int>(64, .75f, true)
    private var frames = 0L
    private val pointBuffer = gl.createBuffer()

    private var shadowSize = 1024
    private var shadow: Target? = null
    private var post: Array<Target>? = null
    private var full = 0
    private var fullWidth = 0
    private var fullHeight = 0

    /** The finishing pass; a slow phone turns it off, then halves the shadows. */
    var finishing = true
    private var slow = 0

    fun watchSpeed(seconds: Float) {
        slow = if (seconds > .04f) slow + 1 else maxOf(0, slow - 1)
        if (slow > 90) {
            slow = 0
            if (finishing) finishing = false else if (shadowSize > 512) { shadowSize = 512; shadow?.let(::drop); shadow = null }
        }
    }

    private fun upload(mesh: Mesh): Uploaded = meshes.getOrPut(mesh) {
        val vbo = gl.createBuffer()
        val data = mesh.interleaved()
        gl.vertexData(vbo, data, data.size, dynamic = false)
        val ibo = gl.createBuffer()
        gl.indexData(ibo, ShortArray(mesh.indices.size) { mesh.indices[it].toShort() })
        Uploaded(vbo, ibo, mesh.indices.size, frames)
    }.also { it.used = frames }

    private fun draw(mesh: Mesh) {
        val m = upload(mesh)
        gl.bindMesh(m.vbo, m.ibo)
        gl.drawTriangles(m.count)
    }

    private fun target(width: Int, height: Int, depthBuffer: Boolean, linear: Boolean): Target {
        val t = gl.createTexture(width, height, null, linear)
        return Target(t, gl.createFramebuffer(t, width, height, depthBuffer), width, height)
    }

    private fun drop(t: Target) { gl.deleteFramebuffer(t.framebuffer); gl.deleteTexture(t.texture) }

    private fun texture(s: Sign): Int = textures.getOrPut(s.key) {
        val bytes = platform.rasterize(s.pxWidth, s.pxHeight, s.paint)
        gl.createTexture(s.pxWidth, s.pxHeight, bytes, linear = true)
    }

    fun render(f: Frame, width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        frames++
        val env = f.env
        val sun = env.dir.normalized()
        val lightVp = mul(orthographic(f.shadowSize, 1f, 80f), lookAt(f.shadowCenter + sun * 40f, f.shadowCenter))

        // shadows
        val sh = shadow ?: target(shadowSize, shadowSize, depthBuffer = true, linear = false).also { shadow = it }
        gl.depthTest(true); gl.depthWrite(true); gl.blend(false)
        gl.bindFramebuffer(sh.framebuffer); gl.viewport(sh.width, sh.height); gl.clear(1f, 1f, 1f)
        gl.bindTexture(0, 0)
        gl.useProgram(depth.id); gl.uniformMatrix4(depth["uLVP"], lightVp); gl.uniform1f(depth["uT"], f.time); gl.uniform3f(depth["uFoot"], f.foot.x, f.foot.y, f.foot.z)
        for (c in f.cmds) {
            if (c.noCast || c.alpha >= 0f) continue
            gl.uniformMatrix4(depth["uM"], c.model); gl.uniform1f(depth["uWind"], c.wind)
            draw(c.mesh)
        }

        // sky
        gl.bindFramebuffer(gl.screen); gl.viewport(width, height); gl.clear(env.hor.x, env.hor.y, env.hor.z)
        val th = kotlin.math.tan(f.fov / 2f)
        val aspect = width.toFloat() / height
        gl.useProgram(sky.id); gl.depthWrite(false)
        fun set(name: String, a: V3, program: Program) = gl.uniform3f(program[name], a.x, a.y, a.z)
        set("uF", f.forward + f.up * (-th * f.shift), sky); set("uR", f.right * (th * aspect), sky); set("uU", f.up * th, sky)
        set("uTop", env.top, sky); set("uMid", env.mid, sky); set("uHor", env.hor, sky); set("uSun", f.sunSky, sky)
        set("uSunC", env.sunC, sky); set("uMoon", f.moon, sky)
        gl.uniform1f(sky["uNight"], env.night); gl.uniform1f(sky["uDay"], 1f - env.night); gl.uniform1f(sky["uT"], f.time)
        draw(Shapes.quad)
        gl.depthWrite(true)

        // the lit world
        gl.useProgram(lit.id); gl.bindTexture(0, sh.texture); gl.uniform1i(lit["uSh"], 0); gl.uniform1f(lit["uTexel"], 1f / sh.width)
        gl.uniformMatrix4(lit["uVP"], f.viewProjection); gl.uniformMatrix4(lit["uLVP"], lightVp); gl.uniform1f(lit["uT"], f.time); set("uFoot", f.foot, lit)
        set("uEye", f.eye, lit); set("uSun", sun, lit); set("uSunC", env.lit, lit); set("uSky", env.sky, lit); set("uGnd", env.gnd, lit)
        set("uRimC", env.rim, lit); set("uFog", env.hor, lit); gl.uniform2f(lit["uFogR"], f.fogNear, f.fogFar)
        set("uLP", f.lightAt, lit); set("uLC", f.lightColor, lit)
        for (c in f.cmds) if (c.alpha < 0f) drawLit(c)

        // painted words and pictures
        if (f.signs.isNotEmpty()) {
            gl.blend(true)
            gl.useProgram(sign.id); gl.uniformMatrix4(sign["uVP"], f.viewProjection); set("uEye", f.eye, sign); set("uFog", env.hor, sign)
            gl.uniform2f(sign["uFogR"], f.fogNear, f.fogFar); gl.uniform1i(sign["uTex"], 1)
            val light = mix(v(1.04f, 1f, .94f), v(.56f, .62f, .9f), env.night)
            for (s in f.signs) {
                val tx = texture(s)
                gl.bindTexture(1, tx)
                gl.uniformMatrix4(sign["uM"], s.model)
                set("uLight", mix(light, v(1f, 1f, 1f), s.em), sign)
                draw(Shapes.quad)
            }
            trimTextures()
        }

        // water
        if (f.pools.isNotEmpty()) {
            gl.blend(true)
            gl.useProgram(water.id); gl.uniformMatrix4(water["uVP"], f.viewProjection); set("uEye", f.eye, water)
            set("uDeep", env.water, water); set("uRefl", mix(env.mid, env.hor, .55f), water); set("uSun", f.sunWater, water)
            set("uSunC", env.sunC, water); set("uFog", env.hor, water); gl.uniform2f(water["uFogR"], f.fogNear, f.fogFar)
            gl.uniform4fv(water["uRip"], f.ripples); gl.uniform1f(water["uT"], f.time); gl.uniform1f(water["uNight"], env.night)
            for (p in f.pools) {
                gl.uniformMatrix4(water["uM"], M(null, p.x, p.y, p.z, sx = p.rx, sy = 1f, sz = p.rz))
                draw(Shapes.disc)
            }
        }

        // glass
        gl.blend(true); gl.depthWrite(false)
        gl.useProgram(lit.id); gl.bindTexture(0, sh.texture)
        for (c in f.cmds) if (c.alpha >= 0f) drawLit(c)

        // glows and particles
        if (f.points.size > 0) {
            gl.blend(true, additive = f.glowAdditive)
            gl.useProgram(points.id); gl.uniformMatrix4(points["uVP"], f.viewProjection)
            gl.uniform1f(points["uH"], height / (2f * th))
            gl.vertexData(pointBuffer, f.points.data, f.points.size, dynamic = true)
            gl.bindMesh(pointBuffer, 0)
            gl.drawPoints(f.points.size / 10)
            gl.blend(true)
        }
        gl.depthWrite(true)

        if (finishing && f.finishing) finish(f, width, height)
        if (frames % 240 == 0L) trimMeshes()
    }

    private fun drawLit(c: Cmd) {
        gl.uniformMatrix4(lit["uM"], c.model); gl.uniform1f(lit["uWind"], c.wind)
        gl.uniformMatrix3(lit["uNm"], normalMatrix(c.model))
        gl.uniform3f(lit["uCol"], c.color.x, c.color.y, c.color.z)
        gl.uniform1f(lit["uEm"], c.em); gl.uniform1f(lit["uA"], if (c.alpha < 0f) 1f else c.alpha)
        gl.uniform1f(lit["uRim"], c.rim); gl.uniform1f(lit["uGloss"], c.gloss); gl.uniform1f(lit["uRecv"], if (c.noRecv) 0f else 1f)
        draw(c.mesh)
    }

    private fun finish(f: Frame, width: Int, height: Int) {
        val w = maxOf(1, width / 4); val h = maxOf(1, height / 4)
        if (post == null || fullWidth != width || fullHeight != height) {
            post?.forEach(::drop)
            if (full != 0) gl.deleteTexture(full)
            full = gl.createTexture(width, height, null, linear = true, alpha = false)
            fullWidth = width; fullHeight = height
            post = arrayOf(target(w, h, depthBuffer = false, linear = true), target(w, h, depthBuffer = false, linear = true))
        }
        val (a, b) = post!!
        gl.bindFramebuffer(gl.screen)
        gl.bindTexture(2, full); gl.copyScreen(width, height)
        gl.depthTest(false); gl.blend(false)
        gl.useProgram(blur.id); gl.uniform1i(blur["uTex"], 2)
        fun pass(source: Int, into: Target, x: Float, y: Float) {
            gl.bindFramebuffer(into.framebuffer); gl.viewport(into.width, into.height); gl.bindTexture(2, source)
            gl.uniform2f(blur["uStep"], x, y); draw(Shapes.quad)
        }
        pass(full, a, 1f / w, 0f); pass(a.texture, b, 0f, 1f / h); pass(b.texture, a, 1.6f / w, 0f); pass(a.texture, b, 0f, 1.6f / h)
        gl.bindFramebuffer(gl.screen); gl.viewport(width, height)
        gl.useProgram(grade.id); gl.bindTexture(2, full); gl.uniform1i(grade["uTex"], 2); gl.bindTexture(3, b.texture); gl.uniform1i(grade["uSoft"], 3)
        gl.uniform1f(grade["uFocus"], f.focus); gl.uniform1f(grade["uTilt"], f.tilt)
        gl.uniform1f(grade["uSat"], f.grade[0]); gl.uniform1f(grade["uExp"], f.grade[1]); gl.uniform1f(grade["uCon"], f.grade[2])
        gl.uniform1f(grade["uPivot"], f.grade[3]); gl.uniform1f(grade["uVig"], f.grade[4])
        draw(Shapes.quad)
        gl.depthTest(true)
    }

    private fun trimTextures() {
        if (textures.size <= 80) return
        val it = textures.entries.iterator()
        while (textures.size > 50 && it.hasNext()) { gl.deleteTexture(it.next().value); it.remove() }
    }

    /** Frees meshes of scenes no longer shown. */
    private fun trimMeshes() {
        val it = meshes.entries.iterator()
        while (it.hasNext()) {
            val e = it.next()
            if (frames - e.value.used > 240) { gl.deleteBuffer(e.value.vbo); gl.deleteBuffer(e.value.ibo); it.remove() }
        }
    }
}
