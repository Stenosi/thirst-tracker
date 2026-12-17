package com.stenosi.thirsttracker.system

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.PowerManager
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.ViewConfiguration
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.sensors.TiltProvider
import com.stenosi.thirsttracker.water.FramePacer
import com.stenosi.thirsttracker.water.GlassScene
import com.stenosi.thirsttracker.water.WaterRenderer
import com.stenosi.thirsttracker.water.WaterSimulation
import kotlin.math.hypot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Lo sfondo animato: la stessa acqua dell'app, al livello di oggi.
 *
 * Consumi: si anima (e legge i sensori) solo a schermo acceso e con la Home o il blocco in vista.
 * Nelle app recenti e nel cassetto resta un fotogramma fermo; coperto da un'app o a schermo
 * spento non fa nulla. Va a 30 fotogrammi al secondo e a risoluzione ridotta.
 */
class WaterWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = WaterEngine()

    private inner class WaterEngine : Engine() {
        private val tilt = TiltProvider(this@WaterWallpaper)
        private val renderer = WaterRenderer(tilt.input, GlassScene())
        private val scope = CoroutineScope(Dispatchers.Main + Job())
        private val pacer = FramePacer { view?.requestRender() }.apply { fps = FPS }
        private var view: Surface? = null
        private var watching: Job? = null
        private var zoomedOut = false
        private var animating = false

        // Dimensioni dello schermo: i tocchi arrivano in questi pixel, non in quelli ridotti.
        private var screenWidth = 0
        private var screenHeight = 0
        private var downX = 0f
        private var downY = 0f
        private var lastWake = 0L

        /** Una GLSurfaceView che disegna sulla superficie dello sfondo. */
        private inner class Surface : GLSurfaceView(this@WaterWallpaper) {
            override fun getHolder(): SurfaceHolder = this@WaterEngine.surfaceHolder
            fun release() = super.onDetachedFromWindow()
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
            view = Surface().apply {
                setEGLContextClientVersion(3)
                preserveEGLContextOnPause = true
                setRenderer(renderer)
                renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (screenWidth == 0) {
                screenWidth = width
                screenHeight = height
                if (width > MAX_WIDTH) holder.setFixedSize(MAX_WIDTH, height * MAX_WIDTH / width)
            }
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                view?.onResume()
                watch()
            } else {
                watching?.cancel()
                view?.onPause()
            }
            refresh()
        }

        /** Il launcher allontana lo sfondo nelle app recenti e nel cassetto (Android 11+). */
        override fun onZoomChanged(zoom: Float) {
            val out = zoom > 0.6f
            if (out != zoomedOut) {
                zoomedOut = out
                refresh()
            }
        }

        /** Decide se animare o restare fermo. */
        private fun refresh() {
            val power = getSystemService(Context.POWER_SERVICE) as PowerManager
            val should = isVisible && !zoomedOut && power.isInteractive && !power.isPowerSaveMode
            if (should != animating) {
                animating = should
                if (should) {
                    tilt.start()
                    pacer.start()
                } else {
                    tilt.stop()
                    pacer.stop()
                }
            }
            if (isVisible && !should) view?.requestRender()
        }

        private fun watch() {
            watching?.cancel()
            val repository = DrinkRepository(applicationContext)
            var first = true
            watching = scope.launch {
                repository.tracker.combine(repository.preferences) { t, p -> t to p }.collect { (t, p) ->
                    val fill = WaterSimulation.fillFor(t.todayMl, t.goalMl)
                    val snap = first
                    first = false
                    view?.queueEvent {
                        renderer.viewMode = p.view
                        renderer.motion = p.motion
                        renderer.setFill(fill, 0, snap)
                    }
                    if (!animating) view?.requestRender()
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (!animating || screenWidth == 0) return
            val x = event.x / screenWidth - 0.5f
            val y = (screenHeight / 2f - event.y) / screenWidth
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                }
                // Scorrendo tra le schermate solo un'increspatura leggera, senza gocce.
                MotionEvent.ACTION_MOVE -> if (event.eventTime - lastWake > 90) {
                    lastWake = event.eventTime
                    view?.queueEvent { renderer.simulation?.poke(x, y, 0.1f, extras = false) }
                }
                // Un tocco vero fa la stessa cosa che fa nell'app.
                MotionEvent.ACTION_UP -> {
                    val slop = ViewConfiguration.get(this@WaterWallpaper).scaledTouchSlop
                    if (hypot(event.x - downX, event.y - downY) < slop) {
                        view?.queueEvent { renderer.simulation?.poke(x, y, 1f) }
                    }
                }
            }
        }

        override fun onDestroy() {
            scope.cancel()
            pacer.stop()
            tilt.stop()
            view?.release()
            view = null
            super.onDestroy()
        }
    }

    private companion object {
        const val FPS = 30
        const val MAX_WIDTH = 720
    }
}
