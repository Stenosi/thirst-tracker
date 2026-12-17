package com.stenosi.thirsttracker.water

import android.opengl.GLES30

/**
 * Il "liquid glass": la scena viene disegnata in una texture, se ne fa una copia sfocata a un
 * quarto, e ogni lastra la ricampiona deformandola come una lente spessa.
 */
internal class GlassPass(private val glass: GlassScene) {
    private var pane = 0
    private var blur = 0
    private val textures = IntArray(3)
    private val buffers = IntArray(3)
    private var width = 1
    private var height = 1
    private var smallWidth = 1
    private var smallHeight = 1
    private val uniforms = HashMap<String, Int>()

    fun create(link: (String, String) -> Int) {
        pane = link(GlassShaders.PANE_VERTEX, GlassShaders.PANE_FRAGMENT)
        blur = link(Shaders.SCENE_VERTEX, GlassShaders.BLUR_FRAGMENT)
        uniforms.clear()
        for (name in listOf("uRes", "uRect", "uRadius", "uPress", "uTouch", "uAlpha", "uPanel", "uDp", "uTilt", "uSharp", "uSoft")) {
            uniforms[name] = GLES30.glGetUniformLocation(pane, name)
        }
        uniforms["uSource"] = GLES30.glGetUniformLocation(blur, "uSource")
        uniforms["uStep"] = GLES30.glGetUniformLocation(blur, "uStep")
        GLES30.glGenTextures(3, textures, 0)
        GLES30.glGenFramebuffers(3, buffers, 0)
    }

    fun resize(w: Int, h: Int) {
        width = w
        height = h
        smallWidth = maxOf(w / 4, 1)
        smallHeight = maxOf(h / 4, 1)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        attach(0, width, height)
        attach(1, smallWidth, smallHeight)
        attach(2, smallWidth, smallHeight)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    /** Il framebuffer in cui disegnare la scena: quello dello schermo se non c'è vetro. */
    fun sceneTarget(): Int = if (glass.panes.values.none { it.alpha > 0.01f }) 0 else buffers[0]

    /** Porta la scena sullo schermo e ci appoggia sopra le lastre. */
    fun compose(tiltX: Float, tiltY: Float) {
        GLES30.glDisable(GLES30.GL_BLEND)
        copy(buffers[0], 0, width, height, GLES30.GL_NEAREST)
        copy(buffers[0], buffers[1], smallWidth, smallHeight, GLES30.GL_LINEAR)

        GLES30.glViewport(0, 0, smallWidth, smallHeight)
        GLES30.glUseProgram(blur)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glUniform1i(uniforms.getValue("uSource"), 3)
        repeat(2) {
            blurPass(1, 2, 1f / smallWidth, 0f)
            blurPass(2, 1, 0f, 1f / smallHeight)
        }

        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, width, height)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glUseProgram(pane)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[0])
        GLES30.glActiveTexture(GLES30.GL_TEXTURE4)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[1])
        GLES30.glUniform1i(uniforms.getValue("uSharp"), 3)
        GLES30.glUniform1i(uniforms.getValue("uSoft"), 4)

        val scale = width.toFloat() / glass.viewWidth.coerceAtLeast(1)
        GLES30.glUniform2f(uniforms.getValue("uRes"), width.toFloat(), height.toFloat())
        GLES30.glUniform1f(uniforms.getValue("uDp"), glass.density * scale)
        GLES30.glUniform2f(uniforms.getValue("uTilt"), tiltX, tiltY)
        // I pannelli per ultimi: stanno sopra ai bottoni.
        for (p in glass.panes.values.sortedBy { it.panel }) {
            if (p.alpha <= 0.01f) continue
            // Premendo, la goccia di vetro si gonfia.
            val grow = p.press * 3f * glass.density
            val w = (p.width + grow * 2f) * scale
            val h = (p.height + grow * 2f) * scale
            val x = (p.left - grow) * scale
            val y = height - (p.top - grow) * scale - h
            GLES30.glUniform4f(uniforms.getValue("uRect"), x, y, w, h)
            GLES30.glUniform1f(uniforms.getValue("uRadius"), minOf((p.radius + grow) * scale, w / 2f, h / 2f))
            GLES30.glUniform1f(uniforms.getValue("uPress"), p.press)
            GLES30.glUniform2f(
                uniforms.getValue("uTouch"),
                (p.left + p.touchX) * scale, height - (p.top + p.touchY) * scale,
            )
            GLES30.glUniform1f(uniforms.getValue("uAlpha"), p.alpha)
            GLES30.glUniform1f(uniforms.getValue("uPanel"), if (p.panel) 1f else 0f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
    }

    private fun attach(index: Int, w: Int, h: Int) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[index])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexImage2D(
            GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, w, h, 0, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, buffers[index])
        GLES30.glFramebufferTexture2D(
            GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, textures[index], 0,
        )
    }

    private fun copy(from: Int, to: Int, w: Int, h: Int, filter: Int) {
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, from)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, to)
        GLES30.glBlitFramebuffer(0, 0, width, height, 0, 0, w, h, GLES30.GL_COLOR_BUFFER_BIT, filter)
    }

    private fun blurPass(from: Int, to: Int, dx: Float, dy: Float) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, buffers[to])
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, textures[from])
        GLES30.glUniform2f(uniforms.getValue("uStep"), dx, dy)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
    }
}
