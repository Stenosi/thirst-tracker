package com.stenosi.thirsttracker.water

import android.view.Choreographer

/**
 * Chiede un fotogramma al ritmo voluto, agganciato allo schermo. Su un display a 120 Hz
 * disegnare sempre alla massima frequenza raddoppierebbe il lavoro senza che si noti.
 * Si usa dal thread principale.
 */
class FramePacer(private val draw: () -> Unit) : Choreographer.FrameCallback {
    var fps = 60
    private var running = false
    private var next = 0L

    fun start() {
        if (running) return
        running = true
        next = 0L
        Choreographer.getInstance().postFrameCallback(this)
    }

    fun stop() {
        running = false
        Choreographer.getInstance().removeFrameCallback(this)
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!running) return
        Choreographer.getInstance().postFrameCallback(this)
        val step = 1_000_000_000L / fps
        // Due millisecondi di tolleranza, per non saltare un giro del display per un soffio.
        if (frameTimeNanos >= next - 2_000_000L) {
            next = if (frameTimeNanos - next > step) frameTimeNanos + step else next + step
            draw()
        }
    }
}
