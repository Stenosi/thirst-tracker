package com.stenosi.thirsttracker.system

import android.opengl.GLSurfaceView
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.sensors.TiltProvider
import com.stenosi.thirsttracker.water.GlassScene
import com.stenosi.thirsttracker.water.WaterRenderer
import com.stenosi.thirsttracker.water.WaterSimulation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Lo sfondo animato: la stessa acqua dell'app, al livello di oggi. Lavora solo quando si vede. */
class WaterWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = WaterEngine()

    private inner class WaterEngine : Engine() {
        private val tilt = TiltProvider(this@WaterWallpaper)
        private val renderer = WaterRenderer(tilt.input, GlassScene())
        private val scope = CoroutineScope(Dispatchers.Main + Job())
        private var view: Surface? = null
        private var watching: Job? = null
        private var width = 1
        private var height = 1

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
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            this.width = width
            this.height = height
        }

        override fun onVisibilityChanged(visible: Boolean) {
            if (visible) {
                view?.onResume()
                tilt.start()
                watch()
            } else {
                watching?.cancel()
                tilt.stop()
                view?.onPause()
            }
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
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked != MotionEvent.ACTION_DOWN && event.actionMasked != MotionEvent.ACTION_MOVE) return
            val x = event.x / width - 0.5f
            val y = (height / 2f - event.y) / width
            view?.queueEvent { renderer.simulation?.poke(x, y, 0.6f) }
        }

        override fun onDestroy() {
            scope.cancel()
            tilt.stop()
            view?.release()
            view = null
            super.onDestroy()
        }
    }
}
