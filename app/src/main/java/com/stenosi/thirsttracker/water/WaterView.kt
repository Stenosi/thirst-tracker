package com.stenosi.thirsttracker.water

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.PowerManager
import android.view.HapticFeedbackConstants
import android.view.MotionEvent

@SuppressLint("ViewConstructor")
class WaterView(context: Context, input: SensorInput, val glass: GlassScene) : GLSurfaceView(context) {
    private val renderer = WaterRenderer(input, glass)

    init {
        setEGLContextClientVersion(3)
        preserveEGLContextOnPause = true
        setRenderer(renderer)
        // I fotogrammi li chiede il FramePacer.
        renderMode = RENDERMODE_WHEN_DIRTY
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

    private val pacer = FramePacer { requestRender() }

    override fun onResume() {
        super.onResume()
        applyFluidity()
        pacer.start()
    }

    override fun onPause() {
        pacer.stop()
        super.onPause()
    }

    var fluidity = Fluidity.BALANCED
        set(value) {
            field = value
            applyFluidity()
        }

    /** La frequenza più alta che lo schermo può dare. */
    val screenHz: Float
        get() {
            val screen = display ?: return 60f
            return screen.supportedModes.maxOf { it.refreshRate }
        }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyFluidity()
    }

    private fun applyFluidity() {
        val power = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val fps = fluidity.framesPerSecond(screenHz, power.isPowerSaveMode)
        pacer.fps = fps
        // Per andare oltre i 60 bisogna chiederlo anche allo schermo.
        (context as? Activity)?.window?.let { window ->
            val wanted = if (fps > 60) screenHz else 0f
            if (window.attributes.preferredRefreshRate != wanted) {
                window.attributes = window.attributes.apply { preferredRefreshRate = wanted }
            }
        }
        queueEvent { renderer.framesPerSecond = fps }
    }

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
