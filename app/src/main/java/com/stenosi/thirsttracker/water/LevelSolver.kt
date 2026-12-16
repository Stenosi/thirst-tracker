package com.stenosi.thirsttracker.water

import kotlin.math.abs

/**
 * Trova il pelo dell'acqua che mantiene costante il volume visibile.
 *
 * Coordinate: origine al centro dello schermo, larghezza = 1, altezza = [height], y verso l'alto.
 * L'acqua occupa i punti con `dot(p, up) <= level`.
 */
class LevelSolver(private val height: Float) {
    private val cornersX = floatArrayOf(-0.5f, 0.5f, 0.5f, -0.5f)
    private val cornersY = floatArrayOf(-height / 2f, -height / 2f, height / 2f, height / 2f)
    private val polyX = FloatArray(8)
    private val polyY = FloatArray(8)

    /** Estremi del pelo dell'acqua lungo la tangente, aggiornati da [solve]. */
    var sMin = -0.5f
        private set
    var sMax = 0.5f
        private set

    /** Frazione di schermo sotto la retta di livello [level]. */
    fun fraction(upX: Float, upY: Float, level: Float): Float {
        var n = 0
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val di = cornersX[i] * upX + cornersY[i] * upY - level
            val dj = cornersX[j] * upX + cornersY[j] * upY - level
            if (di <= 0f) {
                polyX[n] = cornersX[i]; polyY[n] = cornersY[i]; n++
            }
            if ((di < 0f && dj > 0f) || (di > 0f && dj < 0f)) {
                val k = di / (di - dj)
                polyX[n] = cornersX[i] + (cornersX[j] - cornersX[i]) * k
                polyY[n] = cornersY[i] + (cornersY[j] - cornersY[i]) * k
                n++
            }
        }
        var area = 0f
        for (i in 0 until n) {
            val j = (i + 1) % n
            area += polyX[i] * polyY[j] - polyX[j] * polyY[i]
        }
        return abs(area) / 2f / height
    }

    fun solve(upX: Float, upY: Float, fill: Float): Float {
        val extent = 0.5f * abs(upX) + height / 2f * abs(upY)
        var lo = -extent
        var hi = extent
        repeat(24) {
            val mid = (lo + hi) / 2f
            if (fraction(upX, upY, mid) < fill) lo = mid else hi = mid
        }
        val level = (lo + hi) / 2f
        updateChord(upX, upY, level)
        return level
    }

    private fun updateChord(upX: Float, upY: Float, level: Float) {
        val tx = upY
        val ty = -upX
        var min = Float.MAX_VALUE
        var max = -Float.MAX_VALUE
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            val di = cornersX[i] * upX + cornersY[i] * upY - level
            val dj = cornersX[j] * upX + cornersY[j] * upY - level
            if (di * dj <= 0f && di != dj) {
                val k = di / (di - dj)
                val x = cornersX[i] + (cornersX[j] - cornersX[i]) * k
                val y = cornersY[i] + (cornersY[j] - cornersY[i]) * k
                val s = x * tx + y * ty
                if (s < min) min = s
                if (s > max) max = s
            }
        }
        if (max - min < 0.2f) {
            val c = if (min <= max) (min + max) / 2f else 0f
            min = c - 0.1f
            max = c + 0.1f
        }
        sMin = min
        sMax = max
    }
}
