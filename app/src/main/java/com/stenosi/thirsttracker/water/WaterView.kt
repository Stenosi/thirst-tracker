package com.stenosi.thirsttracker.water

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.HapticFeedbackConstants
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

    /** La vibrazione quando un'ondata sbatte. */
    var haptics = true

    init {
        renderer.onImpact = {
            post { if (haptics) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
        }
    }

    fun setFill(fill: Float, pouredMl: Int = 0, snap: Boolean = false) =
        queueEvent { renderer.setFill(fill, pouredMl, snap) }

    fun setBehaviour(mode: ViewMode, motion: Boolean) = queueEvent {
        renderer.viewMode = mode
        renderer.motion = motion
    }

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
