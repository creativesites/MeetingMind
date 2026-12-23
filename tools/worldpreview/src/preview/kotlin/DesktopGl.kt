package preview

import com.craftflowtechnologies.meetingmind.feature.world.engine.Gl
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11.*
import org.lwjgl.opengl.GL13.*
import org.lwjgl.opengl.GL15.*
import org.lwjgl.opengl.GL20.*
import org.lwjgl.opengl.GL30.*
import org.lwjgl.opengl.GL32.GL_PROGRAM_POINT_SIZE
import java.nio.ByteBuffer

/** [Gl] on desktop OpenGL 2.1 with framebuffer objects: the same shaders as the phone. */
class DesktopGl(private val screenWidth: Int, private val screenHeight: Int) : Gl {
    private val depthBuffers = HashMap<Int, Int>()

    init {
        glEnable(GL_PROGRAM_POINT_SIZE)
        glEnable(0x8861) // GL_POINT_SPRITE, so gl_PointCoord works
    }

    private fun shader(type: Int, source: String): Int {
        val id = glCreateShader(type)
        glShaderSource(id, "${System.getenv("WORLD_GLSL") ?: "#version 120"}\n$source")
        glCompileShader(id)
        check(glGetShaderi(id, GL_COMPILE_STATUS) != 0) { "shader: " + glGetShaderInfoLog(id) }
        return id
    }

    override fun program(vertex: String, fragment: String): Int {
        val p = glCreateProgram()
        glAttachShader(p, shader(GL_VERTEX_SHADER, vertex))
        glAttachShader(p, shader(GL_FRAGMENT_SHADER, fragment))
        Gl.ATTRIBS.forEachIndexed { i, name -> glBindAttribLocation(p, i, name) }
        glLinkProgram(p)
        check(glGetProgrami(p, GL_LINK_STATUS) != 0) { "link: " + glGetProgramInfoLog(p) }
        return p
    }

    override fun uniformLocation(program: Int, name: String) = glGetUniformLocation(program, name)
    override fun useProgram(program: Int) = glUseProgram(program)
    override fun uniform1i(location: Int, v: Int) = glUniform1i(location, v)
    override fun uniform1f(location: Int, v: Float) = glUniform1f(location, v)
    override fun uniform2f(location: Int, x: Float, y: Float) = glUniform2f(location, x, y)
    override fun uniform3f(location: Int, x: Float, y: Float, z: Float) = glUniform3f(location, x, y, z)
    override fun uniform4fv(location: Int, values: FloatArray) = glUniform4fv(location, values)
    override fun uniformMatrix3(location: Int, m: FloatArray) = glUniformMatrix3fv(location, false, m)
    override fun uniformMatrix4(location: Int, m: FloatArray) = glUniformMatrix4fv(location, false, m)

    override fun createBuffer() = glGenBuffers()
    override fun deleteBuffer(buffer: Int) = glDeleteBuffers(buffer)
    override fun vertexData(buffer: Int, data: FloatArray, length: Int, dynamic: Boolean) {
        val b = BufferUtils.createFloatBuffer(length).put(data, 0, length).apply { flip() }
        glBindBuffer(GL_ARRAY_BUFFER, buffer)
        glBufferData(GL_ARRAY_BUFFER, b, if (dynamic) GL_DYNAMIC_DRAW else GL_STATIC_DRAW)
    }

    override fun indexData(buffer: Int, data: ShortArray) {
        val b = BufferUtils.createShortBuffer(data.size).put(data).apply { flip() }
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, buffer)
        glBufferData(GL_ELEMENT_ARRAY_BUFFER, b, GL_STATIC_DRAW)
    }

    override fun bindMesh(vbo: Int, ibo: Int) {
        glBindBuffer(GL_ARRAY_BUFFER, vbo)
        glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ibo)
        val stride = 40
        for (i in 0..3) glEnableVertexAttribArray(i)
        glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0L)
        glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 12L)
        glVertexAttribPointer(2, 3, GL_FLOAT, false, stride, 24L)
        glVertexAttribPointer(3, 1, GL_FLOAT, false, stride, 36L)
    }

    override fun drawTriangles(indexCount: Int) = glDrawElements(GL_TRIANGLES, indexCount, GL_UNSIGNED_SHORT, 0L)
    override fun drawPoints(count: Int) = glDrawArrays(GL_POINTS, 0, count)

    override fun createTexture(width: Int, height: Int, rgba: ByteArray?, linear: Boolean, alpha: Boolean): Int {
        val t = glGenTextures()
        glBindTexture(GL_TEXTURE_2D, t)
        val format = if (alpha) GL_RGBA else GL_RGB
        val data: ByteBuffer? = rgba?.let { BufferUtils.createByteBuffer(it.size).put(it).apply { flip() } }
        glTexImage2D(GL_TEXTURE_2D, 0, format, width, height, 0, format, GL_UNSIGNED_BYTE, data)
        val filter = if (linear) GL_LINEAR else GL_NEAREST
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, filter)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, filter)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        return t
    }

    override fun bindTexture(unit: Int, texture: Int) {
        glActiveTexture(GL_TEXTURE0 + unit)
        glBindTexture(GL_TEXTURE_2D, texture)
    }

    override fun deleteTexture(texture: Int) = glDeleteTextures(texture)

    override fun createFramebuffer(texture: Int, width: Int, height: Int, depth: Boolean): Int {
        val f = glGenFramebuffers()
        glBindFramebuffer(GL_FRAMEBUFFER, f)
        glFramebufferTexture2D(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, texture, 0)
        if (depth) {
            val r = glGenRenderbuffers()
            glBindRenderbuffer(GL_RENDERBUFFER, r)
            glRenderbufferStorage(GL_RENDERBUFFER, GL_DEPTH_COMPONENT24, width, height)
            glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, r)
            depthBuffers[f] = r
        }
        check(glCheckFramebufferStatus(GL_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE) { "framebuffer" }
        return f
    }

    override fun bindFramebuffer(framebuffer: Int) = glBindFramebuffer(GL_FRAMEBUFFER, framebuffer)
    override fun deleteFramebuffer(framebuffer: Int) {
        depthBuffers.remove(framebuffer)?.let { glDeleteRenderbuffers(it) }
        glDeleteFramebuffers(framebuffer)
    }

    override fun copyScreen(width: Int, height: Int) = glCopyTexImage2D(GL_TEXTURE_2D, 0, GL_RGB, 0, 0, width, height, 0)

    override fun viewport(width: Int, height: Int) = glViewport(0, 0, width, height)
    override fun clear(r: Float, g: Float, b: Float, color: Boolean, depth: Boolean) {
        glClearColor(r, g, b, 1f)
        glClear((if (color) GL_COLOR_BUFFER_BIT else 0) or (if (depth) GL_DEPTH_BUFFER_BIT else 0))
    }

    override fun depthTest(on: Boolean) { if (on) glEnable(GL_DEPTH_TEST) else glDisable(GL_DEPTH_TEST) }
    override fun depthWrite(on: Boolean) = glDepthMask(on)
    override fun blend(on: Boolean, additive: Boolean) {
        if (on) {
            glEnable(GL_BLEND)
            glBlendFunc(GL_SRC_ALPHA, if (additive) GL_ONE else GL_ONE_MINUS_SRC_ALPHA)
        } else glDisable(GL_BLEND)
    }

    override fun maxTextureSize() = glGetInteger(GL_MAX_TEXTURE_SIZE)

    fun read(): IntArray {
        val b = BufferUtils.createByteBuffer(screenWidth * screenHeight * 4)
        glReadPixels(0, 0, screenWidth, screenHeight, GL_RGBA, GL_UNSIGNED_BYTE, b)
        val out = IntArray(screenWidth * screenHeight)
        for (y in 0 until screenHeight) for (x in 0 until screenWidth) {
            val i = ((screenHeight - 1 - y) * screenWidth + x) * 4
            out[y * screenWidth + x] = ((b.get(i).toInt() and 255) shl 16) or ((b.get(i + 1).toInt() and 255) shl 8) or (b.get(i + 2).toInt() and 255)
        }
        return out
    }
}
