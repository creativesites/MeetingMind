package com.craftflowtechnologies.meetingmind.feature.world.android

import android.opengl.GLES20
import com.craftflowtechnologies.meetingmind.feature.world.engine.Gl
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** [Gl] on OpenGL ES 2. Call it only on the thread that owns the context. */
internal class AndroidGl : Gl {
    private val names = IntArray(1)
    private val depthBuffers = HashMap<Int, Int>()
    /** Reused for the points that change every frame, so drawing doesn't allocate. */
    private var scratch: FloatBuffer = floats(4096)

    private fun floats(count: Int): FloatBuffer = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun shader(type: Int, source: String): Int {
        val id = GLES20.glCreateShader(type)
        GLES20.glShaderSource(id, source)
        GLES20.glCompileShader(id)
        GLES20.glGetShaderiv(id, GLES20.GL_COMPILE_STATUS, names, 0)
        check(names[0] != 0) { "shader: " + GLES20.glGetShaderInfoLog(id) }
        return id
    }

    override fun program(vertex: String, fragment: String): Int {
        val p = GLES20.glCreateProgram()
        val v = shader(GLES20.GL_VERTEX_SHADER, vertex)
        val f = shader(GLES20.GL_FRAGMENT_SHADER, fragment)
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        Gl.ATTRIBS.forEachIndexed { i, name -> GLES20.glBindAttribLocation(p, i, name) }
        GLES20.glLinkProgram(p)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, names, 0)
        check(names[0] != 0) { "link: " + GLES20.glGetProgramInfoLog(p) }
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }

    override fun uniformLocation(program: Int, name: String) = GLES20.glGetUniformLocation(program, name)
    override fun useProgram(program: Int) = GLES20.glUseProgram(program)
    override fun uniform1i(location: Int, v: Int) = GLES20.glUniform1i(location, v)
    override fun uniform1f(location: Int, v: Float) = GLES20.glUniform1f(location, v)
    override fun uniform2f(location: Int, x: Float, y: Float) = GLES20.glUniform2f(location, x, y)
    override fun uniform3f(location: Int, x: Float, y: Float, z: Float) = GLES20.glUniform3f(location, x, y, z)
    override fun uniform4fv(location: Int, values: FloatArray) = GLES20.glUniform4fv(location, values.size / 4, values, 0)
    override fun uniformMatrix3(location: Int, m: FloatArray) = GLES20.glUniformMatrix3fv(location, 1, false, m, 0)
    override fun uniformMatrix4(location: Int, m: FloatArray) = GLES20.glUniformMatrix4fv(location, 1, false, m, 0)

    override fun createBuffer(): Int {
        GLES20.glGenBuffers(1, names, 0)
        return names[0]
    }

    override fun deleteBuffer(buffer: Int) {
        names[0] = buffer
        GLES20.glDeleteBuffers(1, names, 0)
    }

    override fun vertexData(buffer: Int, data: FloatArray, length: Int, dynamic: Boolean) {
        val b = if (dynamic) {
            if (scratch.capacity() < length) scratch = floats(length * 2)
            scratch
        } else floats(length)
        b.clear()
        b.put(data, 0, length)
        b.flip()
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, buffer)
        GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, length * 4, b, if (dynamic) GLES20.GL_DYNAMIC_DRAW else GLES20.GL_STATIC_DRAW)
    }

    override fun indexData(buffer: Int, data: ShortArray) {
        val b = ByteBuffer.allocateDirect(data.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().put(data)
        b.flip()
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, buffer)
        GLES20.glBufferData(GLES20.GL_ELEMENT_ARRAY_BUFFER, data.size * 2, b, GLES20.GL_STATIC_DRAW)
    }

    override fun bindMesh(vbo: Int, ibo: Int) {
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
        GLES20.glBindBuffer(GLES20.GL_ELEMENT_ARRAY_BUFFER, ibo)
        for (i in 0..3) GLES20.glEnableVertexAttribArray(i)
        GLES20.glVertexAttribPointer(0, 3, GLES20.GL_FLOAT, false, 40, 0)
        GLES20.glVertexAttribPointer(1, 3, GLES20.GL_FLOAT, false, 40, 12)
        GLES20.glVertexAttribPointer(2, 3, GLES20.GL_FLOAT, false, 40, 24)
        GLES20.glVertexAttribPointer(3, 1, GLES20.GL_FLOAT, false, 40, 36)
    }

    override fun drawTriangles(indexCount: Int) = GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, 0)
    override fun drawPoints(count: Int) = GLES20.glDrawArrays(GLES20.GL_POINTS, 0, count)

    override fun createTexture(width: Int, height: Int, rgba: ByteArray?, linear: Boolean, alpha: Boolean): Int {
        GLES20.glGenTextures(1, names, 0)
        val t = names[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, t)
        val format = if (alpha) GLES20.GL_RGBA else GLES20.GL_RGB
        val data = rgba?.let { ByteBuffer.allocateDirect(it.size).put(it).apply { flip() } }
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, format, width, height, 0, format, GLES20.GL_UNSIGNED_BYTE, data)
        val filter = if (linear) GLES20.GL_LINEAR else GLES20.GL_NEAREST
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, filter)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, filter)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        return t
    }

    override fun bindTexture(unit: Int, texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
    }

    override fun deleteTexture(texture: Int) {
        names[0] = texture
        GLES20.glDeleteTextures(1, names, 0)
    }

    override fun createFramebuffer(texture: Int, width: Int, height: Int, depth: Boolean): Int {
        GLES20.glGenFramebuffers(1, names, 0)
        val f = names[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, f)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, texture, 0)
        if (depth) {
            GLES20.glGenRenderbuffers(1, names, 0)
            val r = names[0]
            GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, r)
            // 16 bits is the depth ES 2 promises; the packed shadow colour carries the precision.
            GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, width, height)
            GLES20.glFramebufferRenderbuffer(GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT, GLES20.GL_RENDERBUFFER, r)
            depthBuffers[f] = r
        }
        check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "framebuffer" }
        return f
    }

    override fun bindFramebuffer(framebuffer: Int) = GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)

    override fun deleteFramebuffer(framebuffer: Int) {
        depthBuffers.remove(framebuffer)?.let { names[0] = it; GLES20.glDeleteRenderbuffers(1, names, 0) }
        names[0] = framebuffer
        GLES20.glDeleteFramebuffers(1, names, 0)
    }

    override fun copyScreen(width: Int, height: Int) = GLES20.glCopyTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGB, 0, 0, width, height, 0)

    override fun viewport(width: Int, height: Int) = GLES20.glViewport(0, 0, width, height)

    override fun clear(r: Float, g: Float, b: Float, color: Boolean, depth: Boolean) {
        GLES20.glClearColor(r, g, b, 1f)
        GLES20.glClear((if (color) GLES20.GL_COLOR_BUFFER_BIT else 0) or (if (depth) GLES20.GL_DEPTH_BUFFER_BIT else 0))
    }

    override fun depthTest(on: Boolean) { if (on) GLES20.glEnable(GLES20.GL_DEPTH_TEST) else GLES20.glDisable(GLES20.GL_DEPTH_TEST) }
    override fun depthWrite(on: Boolean) = GLES20.glDepthMask(on)

    override fun blend(on: Boolean, additive: Boolean) {
        if (on) {
            GLES20.glEnable(GLES20.GL_BLEND)
            GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, if (additive) GLES20.GL_ONE else GLES20.GL_ONE_MINUS_SRC_ALPHA)
        } else GLES20.glDisable(GLES20.GL_BLEND)
    }

    override fun maxTextureSize(): Int {
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, names, 0)
        return names[0]
    }
}
