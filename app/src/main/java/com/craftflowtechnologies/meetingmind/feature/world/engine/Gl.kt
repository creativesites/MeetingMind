package com.craftflowtechnologies.meetingmind.feature.world.engine

/**
 * The few OpenGL ES 2 calls the world needs. The phone implements it with GLES20
 * (feature/world/android) and tools/worldpreview with desktop OpenGL, so the same scenes draw both.
 */
interface Gl {
    /** Compiles and links, with [ATTRIBS] bound in order. Throws with the driver's log on failure. */
    fun program(vertex: String, fragment: String): Int
    fun uniformLocation(program: Int, name: String): Int
    fun useProgram(program: Int)
    fun uniform1i(location: Int, v: Int)
    fun uniform1f(location: Int, v: Float)
    fun uniform2f(location: Int, x: Float, y: Float)
    fun uniform3f(location: Int, x: Float, y: Float, z: Float)
    fun uniform4fv(location: Int, values: FloatArray)
    fun uniformMatrix3(location: Int, m: FloatArray)
    fun uniformMatrix4(location: Int, m: FloatArray)

    fun createBuffer(): Int
    fun deleteBuffer(buffer: Int)
    fun vertexData(buffer: Int, data: FloatArray, length: Int, dynamic: Boolean)
    fun indexData(buffer: Int, data: ShortArray)
    /** Binds [vbo] (10 floats a vertex: position, normal, colour, extra) and [ibo] (0: none). */
    fun bindMesh(vbo: Int, ibo: Int)
    fun drawTriangles(indexCount: Int)
    fun drawPoints(count: Int)

    /** A texture from straight-alpha RGBA bytes, or empty when [rgba] is null. */
    fun createTexture(width: Int, height: Int, rgba: ByteArray?, linear: Boolean, alpha: Boolean = true): Int
    fun bindTexture(unit: Int, texture: Int)
    fun deleteTexture(texture: Int)
    /** A framebuffer drawing into [texture], with a depth buffer when [depth]. */
    fun createFramebuffer(texture: Int, width: Int, height: Int, depth: Boolean): Int
    fun bindFramebuffer(framebuffer: Int)
    fun deleteFramebuffer(framebuffer: Int)
    /** Copies the screen into the texture bound on the active unit. */
    fun copyScreen(width: Int, height: Int)

    fun viewport(width: Int, height: Int)
    fun clear(r: Float, g: Float, b: Float, color: Boolean = true, depth: Boolean = true)
    fun depthTest(on: Boolean)
    fun depthWrite(on: Boolean)
    fun blend(on: Boolean, additive: Boolean = false)
    fun maxTextureSize(): Int

    /** The framebuffer that is the screen. */
    val screen: Int get() = 0

    companion object {
        val ATTRIBS = listOf("aP", "aN", "aC", "aS")
    }
}
