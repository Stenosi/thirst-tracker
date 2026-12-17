package com.stenosi.thirsttracker.containers

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLExt
import android.opengl.GLES30
import android.util.LruCache
import com.stenosi.thirsttracker.domain.Container
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/** Come si guarda il recipiente: rotazione, inclinazione, altezza inquadrata e centro, in cm. */
data class Look(val yaw: Float, val elevation: Float, val viewHeight: Float, val targetY: Float)

/** La forma di un recipiente, nei numeri che lo shader si aspetta. */
private class Shape(
    val type: Int, val h: Float, val r: Float, val yn: Float, val yc: Float, val rn: Float, val capR: Float,
    val petal: Float, val base: Float, val wall: Float, val inB: Float, val top: Float, val fillTop: Float,
    val labLow: Float = 0f, val labHigh: Float = 0f, val labStyle: Int = 0,
    val labBg: FloatArray = BLACK, val acc: FloatArray = BLACK, val cap: FloatArray = BLACK,
)

private val BLACK = floatArrayOf(0f, 0f, 0f)
private fun rgb(r: Float, g: Float, b: Float) = floatArrayOf(r, g, b)

private fun shapeOf(container: Container) = when (container) {
    Container.GLASS -> Shape(0, 11f, 3.8f, 0f, 0f, 0f, 0f, 0f, .3f, .24f, .9f, 13f, 9.7f)
    Container.BOTTLE_500 -> Shape(
        2, 21.5f, 3.4f, 19.4f, 20.1f, 1.3f, 1.55f, .16f, 1.8f, .06f, .25f, 20f, 15f, 2.2f, 8.4f, 0,
        rgb(.66f, .88f, .56f), rgb(.22f, .55f, .3f), rgb(.96f, .74f, .82f),
    )
    Container.BOTTLE_1000 -> Shape(
        3, 28f, 3.9f, 25.6f, 26.3f, 1.35f, 1.68f, 0f, .6f, .06f, .3f, 26.1f, 21.5f, 6f, 19.5f, 1,
        BLACK, rgb(.85f, .22f, .16f), rgb(.78f, .79f, .77f),
    )
    Container.BOTTLE_1500 -> Shape(
        4, 33f, 4.5f, 31f, 31.6f, 1.35f, 1.55f, .18f, 2.4f, .06f, .4f, 31.4f, 24.5f, 13f, 19.6f, 0,
        rgb(.18f, .36f, .78f), rgb(.08f, .18f, .5f), rgb(.8f, .82f, .96f),
    )
    Container.BOTTLE_2000 -> Shape(
        5, 32.5f, 5.2f, 30f, 30.9f, 1.35f, 1.55f, .22f, 3f, .07f, .5f, 30.7f, 22f, 3.6f, 13.8f, 0,
        rgb(.64f, .88f, .52f), rgb(.28f, .6f, .3f), rgb(.96f, .74f, .82f),
    )
}

/**
 * Disegna i recipienti fuori schermo e restituisce immagini trasparenti. Il calcolo è pesante,
 * quindi avviene una volta per immagine, su un thread suo, e il risultato si conserva:
 * a schermo e nei widget si mostra solo la figura già fatta.
 */
object ContainerRenderer {
    private val thread = Executors.newSingleThreadExecutor { Thread(it, "containers") }.asCoroutineDispatcher()
    private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private var ready = false
    private var program = 0
    private var texture = 0
    private var framebuffer = 0
    private val uniforms = HashMap<String, Int>()

    suspend fun render(container: Container, fill: Float, width: Int, height: Int, look: Look): Bitmap? {
        if (width <= 0 || height <= 0) return null
        val level = (fill.coerceIn(0f, 1f) * 100).toInt() / 100f
        val key = "${container.code}|$level|$width|$height|$look"
        cache.get(key)?.let { return it }
        return withContext(thread) {
            cache.get(key) ?: runCatching { draw(shapeOf(container), level, width, height, look) }
                .onFailure { android.util.Log.w("Containers", "Disegno fallito", it) }
                .getOrNull()
                ?.also { cache.put(key, it) }
        }
    }

    private fun draw(shape: Shape, fill: Float, width: Int, height: Int, look: Look): Bitmap {
        prepare()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, framebuffer)
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texture, 0,
        )
        GLES30.glViewport(0, 0, width, height)
        GLES30.glUseProgram(program)

        fun u(name: String) = uniforms.getOrPut(name) { GLES30.glGetUniformLocation(program, name) }
        fun set(name: String, value: Float) = GLES30.glUniform1f(u(name), value)
        GLES30.glUniform2f(u("uRes"), width.toFloat(), height.toFloat())
        GLES30.glUniform1i(u("uType"), shape.type)
        set("uAlpha", 1f)
        set("uTime", 3f)
        set("uR", shape.r); set("uYn", shape.yn); set("uYc", shape.yc); set("uH", shape.h)
        set("uRn", shape.rn); set("uCapR", shape.capR); set("uPetal", shape.petal); set("uBase", shape.base)
        set("uWall", shape.wall); set("uInB", shape.inB); set("uTop", shape.top)
        set("uLevel", if (fill < 0.004f) -5f else shape.inB + (shape.fillTop - shape.inB) * fill)
        set("uViewH", look.viewHeight)
        set("uTargetY", look.targetY)
        set("uEl", look.elevation)
        set("uFloor", 0f)
        set("uLabStyle", shape.labStyle.toFloat())
        GLES30.glUniform2f(u("uLab"), shape.labLow, shape.labHigh)

        // Rotazione attorno all'asse verticale: dall'oggetto al mondo e ritorno.
        val c = cos(look.yaw)
        val s = sin(look.yaw)
        GLES30.glUniformMatrix3fv(u("uOw"), 1, false, floatArrayOf(c, 0f, -s, 0f, 1f, 0f, s, 0f, c), 0)
        GLES30.glUniformMatrix3fv(u("uWo"), 1, false, floatArrayOf(c, 0f, s, 0f, 1f, 0f, -s, 0f, c), 0)
        GLES30.glUniform3f(u("uPiv"), 0f, shape.h / 2f, 0f)
        GLES30.glUniform3f(u("uN"), 0f, 1f, 0f)
        GLES30.glUniform3fv(u("uCap"), 1, shape.cap, 0)
        GLES30.glUniform3fv(u("uAcc"), 1, shape.acc, 0)
        GLES30.glUniform3fv(u("uLabBg"), 1, shape.labBg, 0)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)

        val pixels = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        GLES30.glReadPixels(0, 0, width, height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels)
        check(GLES30.glGetError() == GLES30.GL_NO_ERROR) { "Errore OpenGL" }
        // OpenGL parte dal basso, le immagini dall'alto: si ribaltano le righe.
        val flipped = ByteBuffer.allocateDirect(width * height * 4).order(ByteOrder.nativeOrder())
        val row = ByteArray(width * 4)
        for (y in height - 1 downTo 0) {
            pixels.position(y * width * 4)
            pixels.get(row)
            flipped.put(row)
        }
        flipped.rewind()
        // I colori escono già premoltiplicati, come li vuole Bitmap.
        return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(flipped) }
    }

    /** Un contesto OpenGL privato, senza finestra, che resta vivo per tutto il processo. */
    private fun prepare() {
        if (ready) return
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<android.opengl.EGLConfig>(1)
        val count = IntArray(1)
        val attributes = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_NONE,
        )
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0)
        val context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0,
        )
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        check(EGL14.eglMakeCurrent(display, surface, surface, context))

        program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, compile(GLES30.GL_VERTEX_SHADER, VERTEX))
        GLES30.glAttachShader(program, compile(GLES30.GL_FRAGMENT_SHADER, CONTAINER_SHADER))
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        check(status[0] != 0) { GLES30.glGetProgramInfoLog(program) }
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        texture = ids[0]
        GLES30.glGenFramebuffers(1, ids, 0)
        framebuffer = ids[0]
        ready = true
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        check(status[0] != 0) { GLES30.glGetShaderInfoLog(shader) }
        return shader
    }

    private const val VERTEX = """#version 300 es
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""
}
