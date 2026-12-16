package com.stenosi.thirsttracker.water

import kotlin.math.abs
import kotlin.math.max

/** Equazione delle onde su una griglia: le increspature della superficie. */
class RippleField(val cols: Int, val rows: Int) {
    val heights = FloatArray(cols * rows)
    private val velocity = FloatArray(cols * rows)

    /** Ampiezza residua: quando è ~0 l'acqua è ferma e il passo viene saltato. */
    var energy = 0f
        private set

    fun step() {
        if (energy < REST) return
        var peak = 0f
        for (y in 0 until rows) {
            val row = y * cols
            val above = if (y > 0) row - cols else row
            val below = if (y < rows - 1) row + cols else row
            for (x in 0 until cols) {
                val i = row + x
                val left = if (x > 0) heights[i - 1] else heights[i]
                val right = if (x < cols - 1) heights[i + 1] else heights[i]
                val laplacian = left + right + heights[above + x] + heights[below + x] - 4f * heights[i]
                velocity[i] = (velocity[i] + laplacian * SPEED) * DAMPING
            }
        }
        var meanHeight = 0f
        var meanVelocity = 0f
        for (i in heights.indices) {
            heights[i] = (heights[i] + velocity[i]) * SETTLE
            meanHeight += heights[i]
            meanVelocity += velocity[i]
        }
        // Le increspature non aggiungono né tolgono acqua: si toglie sempre la media.
        meanHeight /= heights.size
        meanVelocity /= heights.size
        for (i in heights.indices) {
            heights[i] -= meanHeight
            velocity[i] -= meanVelocity
            peak = max(peak, abs(heights[i]) + abs(velocity[i]))
        }
        energy = peak
        if (peak < REST) {
            heights.fill(0f)
            velocity.fill(0f)
        }
    }

    /** Spinge la superficie in ([u], [v]) in 0..1, con raggio in celle. */
    fun disturb(u: Float, v: Float, amount: Float, radius: Int) {
        val cx = (u.coerceIn(0f, 1f) * (cols - 1)).toInt()
        val cy = (v.coerceIn(0f, 1f) * (rows - 1)).toInt()
        val r2 = (radius * radius).toFloat()
        for (y in max(0, cy - radius)..minOf(rows - 1, cy + radius)) {
            for (x in max(0, cx - radius)..minOf(cols - 1, cx + radius)) {
                val d2 = ((x - cx) * (x - cx) + (y - cy) * (y - cy)).toFloat()
                if (d2 <= r2) velocity[y * cols + x] += amount * (1f - d2 / (r2 + 1f))
            }
        }
        energy = max(energy, abs(amount))
    }

    fun heightAt(u: Float, v: Float): Float {
        val x = (u.coerceIn(0f, 1f) * (cols - 1)).toInt()
        val y = (v.coerceIn(0f, 1f) * (rows - 1)).toInt()
        return heights[y * cols + x]
    }

    private companion object {
        const val SPEED = 0.30f
        const val DAMPING = 0.985f
        const val SETTLE = 0.998f
        const val REST = 0.0005f
    }
}
