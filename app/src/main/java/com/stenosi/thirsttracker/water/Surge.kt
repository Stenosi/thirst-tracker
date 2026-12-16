package com.stenosi.thirsttracker.water

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Le ondate grandi: equazioni delle acque basse (non lineari) lungo il pelo dell'acqua,
 * tra due pareti. L'acqua si ammassa da un lato, le onde si impennano e si frangono
 * contro le pareti. Quello che esce da una cella entra nella vicina: il volume non cambia.
 */
class Surge(val size: Int = 64) {
    /** Scostamento dal livello di riposo, in larghezze di schermo. */
    val heights = FloatArray(size)

    private val depth = FloatArray(size) { DEPTH }
    private val momentum = FloatArray(size)
    private val massFlux = FloatArray(size + 1)
    private val momentumFlux = FloatArray(size + 1)

    /** Velocità media dell'acqua: positiva verso u = 1. */
    var flow = 0f
        private set

    /** [force] > 0 spinge l'acqua verso u = 1; [weight] scala la gravità (scosse verticali). */
    fun step(force: Float, dt: Float, weight: Float = 1f) {
        val sub = dt / SUBSTEPS
        val push = force.coerceIn(-MAX_FORCE, MAX_FORCE)
        val g = GRAVITY * weight.coerceIn(0.3f, 2f)
        repeat(SUBSTEPS) { substep(push, g, sub) }
        var sum = 0f
        for (i in 0 until size) {
            heights[i] = depth[i] - DEPTH
            sum += momentum[i]
        }
        flow = sum / (size * DEPTH)
    }

    private fun substep(push: Float, g: Float, dt: Float) {
        for (face in 0..size) {
            // Alle pareti la cella di fronte è lo specchio: stessa altezza, velocità opposta.
            val l = max(face - 1, 0)
            val r = min(face, size - 1)
            val hl = depth[l]
            val hr = depth[r]
            val ql = if (face == 0) -momentum[r] else momentum[l]
            val qr = if (face == size) -momentum[l] else momentum[r]
            val ul = ql / hl
            val ur = qr / hr
            val cl = sqrt(g * hl)
            val cr = sqrt(g * hr)
            val slow = min(min(ul - cl, ur - cr), 0f)
            val fast = max(max(ul + cl, ur + cr), 0f)
            val span = fast - slow
            val pl = ql * ul + 0.5f * g * hl * hl
            val pr = qr * ur + 0.5f * g * hr * hr
            massFlux[face] = (fast * ql - slow * qr + fast * slow * (hr - hl)) / span
            momentumFlux[face] = (fast * pl - slow * pr + fast * slow * (qr - ql)) / span
        }
        massFlux[0] = 0f
        massFlux[size] = 0f
        val ratio = dt * size
        for (i in 0 until size) {
            depth[i] -= (massFlux[i + 1] - massFlux[i]) * ratio
            var q = momentum[i] - (momentumFlux[i + 1] - momentumFlux[i]) * ratio + depth[i] * push * dt
            q /= 1f + FRICTION * dt
            // Sul fondo quasi asciutto la velocità non deve esplodere.
            val limit = depth[i] * MAX_SPEED
            momentum[i] = if (depth[i] < DRY) 0f else q.coerceIn(-limit, limit)
        }
    }

    fun at(u: Float): Float = heights[(u.coerceIn(0f, 1f) * (size - 1)).toInt()]

    /** Velocità dell'acqua nel punto [u]. */
    fun speedAt(u: Float): Float {
        val i = (u.coerceIn(0f, 1f) * (size - 1)).toInt()
        return momentum[i] / max(depth[i], DRY)
    }

    fun peak(): Float {
        var p = 0f
        for (h in heights) p = max(p, abs(h))
        return p
    }

    private companion object {
        const val SUBSTEPS = 10
        const val DEPTH = 0.32f
        const val GRAVITY = 8f
        const val FRICTION = 0.7f
        const val MAX_FORCE = 4.5f
        const val MAX_SPEED = 4f
        const val DRY = 0.012f
    }
}
