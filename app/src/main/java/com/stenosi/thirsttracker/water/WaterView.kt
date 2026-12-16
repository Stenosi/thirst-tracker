package com.stenosi.thirsttracker.water

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent

@SuppressLint("ViewConstructor")
class WaterView(context: Context, input: SensorInput, val glass: GlassScene) : GLSurfaceView(context) {
    private val renderer = WaterRenderer(input, glass)

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    fun setFill(fill: Float, pour: Boolean) = queueEvent { renderer.setFill(fill, pour) }

    fun setReducedMotion(reduced: Boolean) = queueEvent { renderer.reducedMotion = reduced }

    fun celebrate() = queueEvent { renderer.simulation?.celebrate() }

    /** Si disegna a risoluzione ridotta: l'acqua è morbida e la GPU lavora molto meno. */
    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        glass.viewWidth = w
        glass.density = resources.displayMetrics.density
        if (w > MAX_RENDER_WIDTH) {
            holder.setFixedSize(MAX_RENDER_WIDTH, h * MAX_RENDER_WIDTH / w)
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val strength = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> 1f
            MotionEvent.ACTION_MOVE -> 0.35f
            else -> return true
        }
        val x = event.x / width - 0.5f
        val y = (height / 2f - event.y) / width
        queueEvent { renderer.simulation?.poke(x, y, strength) }
        return true
    }

    private companion object {
        const val MAX_RENDER_WIDTH = 900
    }
}
