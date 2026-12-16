package com.stenosi.thirsttracker.water

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Disegna la simulazione: uno shader a tutto schermo per l'acqua, poi gocce e bolle. */
class WaterRenderer(private val input: SensorInput) : GLSurfaceView.Renderer {
    var simulation: WaterSimulation? = null
        private set
    private var pendingFill = 0f
    var reducedMotion = false

    private var scene = 0
    private var sprites = 0
    private var texture = 0
    private var surgeTexture = 0
    private lateinit var surgeBuffer: FloatBuffer
    private var vbo = 0
    private var width = 1
    private var height = 1
    private var lastFrame = 0L
    private var time = 0f
    private val uniforms = HashMap<String, Int>()

    private lateinit var rippleBuffer: FloatBuffer
    private var spriteData = FloatArray(0)
    private lateinit var spriteBuffer: FloatBuffer

    fun setFill(fill: Float, pour: Boolean) {
        pendingFill = fill
        val sim = simulation ?: return
        if (pour) sim.pourTo(fill) else sim.snapFill(fill)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        scene = program(Shaders.SCENE_VERTEX, Shaders.SCENE_FRAGMENT)
        sprites = program(Shaders.SPRITE_VERTEX, Shaders.SPRITE_FRAGMENT)
        uniforms.clear()
        val names = listOf("uRes", "uTime", "uUp", "uLevel", "uFlat", "uFill", "uChord", "uSway", "uTilt", "uRipple", "uSurge")
        for (name in names) {
            uniforms[name] = GLES30.glGetUniformLocation(scene, name)
        }
        uniforms["uHeight"] = GLES30.glGetUniformLocation(sprites, "uHeight")

        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES30.glGenTextures(1, ids, 0)
        surgeTexture = ids[0]
        GLES30.glGenBuffers(1, ids, 0)
        vbo = ids[0]
        lastFrame = 0L
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        this.width = width
        this.height = height
        GLES30.glViewport(0, 0, width, height)
        val aspect = height.toFloat() / width
        val current = simulation
        val sim = if (current == null || abs(current.height - aspect) > 0.01f) {
            WaterSimulation(aspect).also { it.snapFill(pendingFill) }
        } else {
            current
        }
        simulation = sim

        val field = sim.ripples
        rippleBuffer = floats(field.cols * field.rows)
        createTexture(texture, field.cols, field.rows)
        surgeBuffer = floats(sim.surge.size)
        createTexture(surgeTexture, sim.surge.size, 1)
        // Fino a due quadrilateri per particella (la scia delle gocce veloci).
        spriteData = FloatArray(sim.particles.capacity * 2 * 6 * FLOATS_PER_VERTEX)
        spriteBuffer = floats(spriteData.size)
    }

    override fun onDrawFrame(gl: GL10?) {
        val sim = simulation ?: return
        val now = System.nanoTime()
        val dt = if (lastFrame == 0L) WaterSimulation.STEP else min((now - lastFrame) / 1e9f, 0.1f)
        lastFrame = now
        time = (time + if (reducedMotion) 0f else dt) % 600f

        sim.reducedMotion = reducedMotion
        input.applyTo(sim)
        sim.advance(dt)

        val field = sim.ripples
        rippleBuffer.clear()
        rippleBuffer.put(field.heights).flip()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glTexSubImage2D(
            GLES30.GL_TEXTURE_2D, 0, 0, 0, field.cols, field.rows,
            GLES30.GL_RED, GLES30.GL_FLOAT, rippleBuffer,
        )

        surgeBuffer.clear()
        surgeBuffer.put(sim.surge.heights).flip()
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, surgeTexture)
        GLES30.glTexSubImage2D(
            GLES30.GL_TEXTURE_2D, 0, 0, 0, sim.surge.size, 1,
            GLES30.GL_RED, GLES30.GL_FLOAT, surgeBuffer,
        )

        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glUseProgram(scene)
        GLES30.glUniform2f(uniform("uRes"), width.toFloat(), height.toFloat())
        GLES30.glUniform1f(uniform("uTime"), time)
        GLES30.glUniform2f(uniform("uUp"), sim.upX, sim.upY)
        GLES30.glUniform1f(uniform("uLevel"), sim.level)
        GLES30.glUniform1f(uniform("uFlat"), sim.flatness)
        GLES30.glUniform1f(uniform("uFill"), sim.fill)
        GLES30.glUniform2f(uniform("uChord"), sim.sMin, sim.sMax)
        GLES30.glUniform1f(uniform("uSway"), sim.sway)
        GLES30.glUniform2f(uniform("uTilt"), input.tiltX, input.tiltY)
        GLES30.glUniform1i(uniform("uRipple"), 0)
        GLES30.glUniform1i(uniform("uSurge"), 1)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        drawParticles(sim)
    }

    private fun drawParticles(sim: WaterSimulation) {
        val p = sim.particles
        var n = 0
        fun vertex(x: Float, y: Float, lx: Float, ly: Float, kind: Float) {
            spriteData[n++] = x; spriteData[n++] = y
            spriteData[n++] = lx; spriteData[n++] = ly
            spriteData[n++] = kind
        }
        // (ux, uy) è l'asse verticale locale della goccia.
        fun quad(cx: Float, cy: Float, ux: Float, uy: Float, rx: Float, ry: Float, kind: Float) {
            val axX = uy * rx
            val axY = -ux * rx
            val ayX = ux * ry
            val ayY = uy * ry
            vertex(cx - axX - ayX, cy - axY - ayY, -1f, -1f, kind)
            vertex(cx + axX - ayX, cy + axY - ayY, 1f, -1f, kind)
            vertex(cx + axX + ayX, cy + axY + ayY, 1f, 1f, kind)
            vertex(cx - axX - ayX, cy - axY - ayY, -1f, -1f, kind)
            vertex(cx + axX + ayX, cy + axY + ayY, 1f, 1f, kind)
            vertex(cx - axX + ayX, cy - axY + ayY, -1f, 1f, kind)
        }
        val visibility = 1f - sim.flatness * sim.flatness
        for (i in 0 until p.capacity) {
            val kind = p.type[i]
            if (kind == Particles.NONE) continue
            var r = p.radius[i]
            val flying = kind == Particles.DROP || kind == Particles.POUR
            if (!flying) r *= visibility
            // Sul tavolo la goccia versata si rimpicciolisce mentre scende.
            if (kind == Particles.POUR && sim.flatness > 0.7f) r *= 2.2f - p.age[i] * 4f
            if (r < 0.001f) continue
            val speed = hypot(p.vx[i], p.vy[i])
            if (flying && speed > 0.15f) {
                val dx = p.vx[i] / speed
                val dy = p.vy[i] / speed
                val stretch = 1f + min(speed * 0.55f, 1.6f)
                quad(p.x[i], p.y[i], dx, dy, r * 1.05f / sqrt(sqrt(stretch)), r * stretch, TEARDROP)
                // Gocciolina satellite in scia.
                if (speed > 0.9f && i % 3 == 0) {
                    val back = r * (stretch + 1.6f)
                    quad(p.x[i] - dx * back, p.y[i] - dy * back, dx, dy, r * 0.35f, r * 0.4f, ROUND)
                }
            } else if (kind == Particles.GLASS) {
                val wobble = 1f + 0.08f * sin(i * 1.7f)
                val a = 0.12f * cos(i * 2.9f)
                quad(p.x[i], p.y[i], sim.upX + a, sim.upY, r, r * wobble, kind.toFloat())
            } else {
                quad(p.x[i], p.y[i], sim.upX, sim.upY, r, r, if (flying) ROUND else kind.toFloat())
            }
        }
        if (n == 0) return

        spriteBuffer.clear()
        spriteBuffer.put(spriteData, 0, n).flip()
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUseProgram(sprites)
        GLES30.glUniform1f(uniform("uHeight"), sim.height)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, n * 4, spriteBuffer, GLES30.GL_STREAM_DRAW)
        val stride = FLOATS_PER_VERTEX * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glVertexAttribPointer(1, 2, GLES30.GL_FLOAT, false, stride, 8)
        GLES30.glVertexAttribPointer(2, 1, GLES30.GL_FLOAT, false, stride, 16)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, n / FLOATS_PER_VERTEX)
        GLES30.glDisableVertexAttribArray(0)
        GLES30.glDisableVertexAttribArray(1)
        GLES30.glDisableVertexAttribArray(2)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, 0)
    }

    private fun createTexture(id: Int, w: Int, h: Int) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R16F, w, h, 0, GLES30.GL_RED, GLES30.GL_FLOAT, null)
    }

    private fun uniform(name: String) = uniforms.getValue(name)

    private fun floats(size: Int): FloatBuffer =
        ByteBuffer.allocateDirect(size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private fun program(vertex: String, fragment: String): Int {
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, shader(GLES30.GL_VERTEX_SHADER, vertex))
        GLES30.glAttachShader(program, shader(GLES30.GL_FRAGMENT_SHADER, fragment))
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] != 0) { "Link shader fallito: " + GLES30.glGetProgramInfoLog(program) }
        return program
    }

    private fun shader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] != 0) { "Compilazione shader fallita: " + GLES30.glGetShaderInfoLog(shader) }
        return shader
    }

    private companion object {
        const val FLOATS_PER_VERTEX = 5
        const val ROUND = 1f
        const val TEARDROP = 4f
    }
}
