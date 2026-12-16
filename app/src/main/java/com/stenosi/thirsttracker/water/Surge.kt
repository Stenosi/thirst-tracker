package com.stenosi.thirsttracker.water

import kotlin.math.abs
import kotlin.math.max

/**
 * Le ondate grandi: acque basse in 1D lungo il pelo dell'acqua, tra due pareti.
 * Quello che esce da una cella entra nella vicina, quindi il volume non cambia mai.
 */
class Surge(val size: Int = 64) {
    val heights = FloatArray(size)
    private val flux = FloatArray(size + 1)

    /** Spostamento medio dell'acqua verso destra (positivo) o sinistra. */
    var flow = 0f
        private set

    /** [force] > 0 spinge l'acqua verso u = 1. */
    fun step(force: Float, dt: Float) {
        val sub = dt / SUBSTEPS
        val push = force.coerceIn(-MAX_FORCE, MAX_FORCE)
        repeat(SUBSTEPS) {
            for (i in 1 until size) {
                val slope = (heights[i] - heights[i - 1]) * size
                flux[i] += (push - SPEED2 * slope) * sub
                flux[i] /= 1f + (FRICTION + DRAG * abs(flux[i])) * sub
            }
            for (i in 0 until size) heights[i] -= (flux[i + 1] - flux[i]) * size * sub
        }
        var sum = 0f
        for (f in flux) sum += f
        flow = sum / size
    }

    fun at(u: Float): Float = heights[(u.coerceIn(0f, 1f) * (size - 1)).toInt()]

    fun peak(): Float {
        var p = 0f
        for (h in heights) p = max(p, abs(h))
        return p
    }

    private companion object {
        const val SUBSTEPS = 4
        const val SPEED2 = 4.4f
        const val FRICTION = 0.9f
        const val DRAG = 3f
        const val MAX_FORCE = 2.2f
    }
}
