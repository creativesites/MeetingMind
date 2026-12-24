package preview

import com.craftflowtechnologies.meetingmind.feature.world.engine.Renderer
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldController
import org.lwjgl.glfw.GLFW.*
import org.lwjgl.opengl.GL
import org.lwjgl.system.MemoryUtil.NULL
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** A phone screen at 2x: 390 x 780 dp. */
private const val WIDTH = 780
private const val HEIGHT = 1560

fun main(args: Array<String>) {
    val out = File(args.getOrElse(0) { "out" }).apply { mkdirs() }
    val only = args.getOrNull(1)
    check(glfwInit()) { "no display" }
    glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE)
    glfwWindowHint(GLFW_SAMPLES, 4)
    val window = glfwCreateWindow(WIDTH, HEIGHT, "world", NULL, NULL)
    check(window != NULL) { "no window" }
    glfwMakeContextCurrent(window)
    GL.createCapabilities()
    val gl = DesktopGl(WIDTH, HEIGHT)
    val renderer = Renderer(gl, DesktopPlatform())

    for (shot in allShots()) {
        if (only != null && !shot.name.contains(only)) continue
        val world = WorldController()
        world.resize(WIDTH, shot.height, 2f)
        world.cardShare = shot.cardShare
        world.minuteOfDay = shot.minute
        world.show(shot.scene, arriving = false)
        // As on the phone, a frame follows every step: springs take their targets while drawing.
        repeat(shot.frames) { world.advance(1f / 30); world.frame() }
        shot.then(world)
        var frame = world.frame()
        renderer.render(frame, WIDTH, shot.height)
        val began = System.nanoTime()
        world.advance(1f / 30)
        frame = world.frame()
        renderer.render(frame, WIDTH, shot.height)
        org.lwjgl.opengl.GL11.glFinish()
        val ms = (System.nanoTime() - began) / 1_000_000
        val pixels = gl.read()
        val image = BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB)
        image.setRGB(0, 0, WIDTH, HEIGHT, pixels, 0, WIDTH)
        // GL draws from the bottom, so a short view sits at the foot of the window.
        ImageIO.write(image.getSubimage(0, HEIGHT - shot.height, WIDTH, shot.height), "png", File(out, "${shot.name}.png"))
        println("${shot.name}: ${frame.cmds.size} draws, ${frame.signs.size} signs, ${ms}ms")
    }
    glfwDestroyWindow(window)
    glfwTerminate()
}
