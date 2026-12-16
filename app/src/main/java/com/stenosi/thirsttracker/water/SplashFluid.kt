package com.stenosi.thirsttracker.water

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * L'acqua che si stacca: un piccolo fluido a particelle (doppio rilassamento della densità,
 * Clavet et al.). Le particelle vicine si attraggono, quindi volano in grumi che si allungano
 * e si spezzano. Il corpo principale resta a onde; qui vive solo quello che è in aria.
 */
class SplashFluid(val capacity: Int = 700) {
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    private val vx = FloatArray(capacity)
    private val vy = FloatArray(capacity)
    private val oldX = FloatArray(capacity)
    private val oldY = FloatArray(capacity)
    private val age = FloatArray(capacity)

    /** Le particelle vive occupano gli indici da 0 a [count] - 1. */
    var count = 0
        private set

    private val cellHead = HashMap<Int, Int>(capacity * 2)
    private val next = IntArray(capacity)
    private val near = IntArray(MAX_NEIGHBOURS)
    private val closeness = FloatArray(MAX_NEIGHBOURS)

    fun add(px: Float, py: Float, pvx: Float, pvy: Float): Boolean {
        if (count >= capacity) return false
        x[count] = px; y[count] = py
        vx[count] = pvx; vy[count] = pvy
        age[count] = 0f
        count++
        return true
    }

    fun clear() {
        count = 0
    }

    fun velocityX(i: Int) = vx[i]
    fun velocityY(i: Int) = vy[i]
    fun age(i: Int) = age[i]

    /** Toglie la particella spostando l'ultima al suo posto. */
    fun remove(i: Int) {
        val last = --count
        x[i] = x[last]; y[i] = y[last]
        vx[i] = vx[last]; vy[i] = vy[last]
        age[i] = age[last]
    }

    /** Un passo con accelerazione ([gx], [gy]) dentro un rettangolo di semilati [halfW] e [halfH]. */
    fun step(gx: Float, gy: Float, dt: Float, halfW: Float, halfH: Float) {
        if (count == 0) return
        for (i in 0 until count) {
            age[i] += dt
            vx[i] += gx * dt
            vy[i] += gy * dt
            oldX[i] = x[i]
            oldY[i] = y[i]
            x[i] += vx[i] * dt
            y[i] += vy[i] * dt
        }
        relax(dt)
        for (i in 0 until count) {
            vx[i] = (x[i] - oldX[i]) / dt
            vy[i] = (y[i] - oldY[i]) / dt
            val speed = sqrt(vx[i] * vx[i] + vy[i] * vy[i])
            if (speed > MAX_SPEED) {
                vx[i] *= MAX_SPEED / speed
                vy[i] *= MAX_SPEED / speed
            }
            // Le pareti frenano: l'acqua ci si appiccica un istante e scivola.
            if (abs(x[i]) > halfW) {
                x[i] = if (x[i] > 0f) halfW else -halfW
                vx[i] *= -0.25f
                vy[i] *= 0.9f
            }
            if (abs(y[i]) > halfH) {
                y[i] = if (y[i] > 0f) halfH else -halfH
                vy[i] *= -0.25f
                vx[i] *= 0.9f
            }
        }
    }

    private fun key(cx: Int, cy: Int) = cx * 4099 + cy

    private fun cell(v: Float) = kotlin.math.floor(v / RADIUS).toInt()

    private fun relax(dt: Float) {
        cellHead.clear()
        for (i in 0 until count) {
            val k = key(cell(x[i]), cell(y[i]))
            next[i] = cellHead.put(k, i) ?: -1
        }
        val dt2 = dt * dt
        for (i in 0 until count) {
            var n = 0
            var density = 0f
            var nearDensity = 0f
            val cx = cell(x[i])
            val cy = cell(y[i])
            for (ox in -1..1) {
                for (oy in -1..1) {
                    var j = cellHead[key(cx + ox, cy + oy)] ?: -1
                    while (j >= 0 && n < MAX_NEIGHBOURS) {
                        if (j != i) {
                            val dx = x[j] - x[i]
                            val dy = y[j] - y[i]
                            val d2 = dx * dx + dy * dy
                            if (d2 < RADIUS * RADIUS) {
                                val q = 1f - sqrt(d2) / RADIUS
                                near[n] = j
                                closeness[n] = q
                                density += q * q
                                nearDensity += q * q * q
                                n++
                            }
                        }
                        j = next[j]
                    }
                }
            }
            val pressure = STIFFNESS * (density - REST_DENSITY)
            val nearPressure = NEAR_STIFFNESS * nearDensity
            var mx = 0f
            var my = 0f
            for (k in 0 until n) {
                val j = near[k]
                val q = closeness[k]
                var dx = x[j] - x[i]
                var dy = y[j] - y[i]
                val d = sqrt(dx * dx + dy * dy)
                if (d < 1e-5f) continue
                dx /= d
                dy /= d
                val push = (dt2 * (pressure * q + nearPressure * q * q) * 0.5f)
                    .coerceIn(-RADIUS * 0.1f, RADIUS * 0.1f)
                x[j] += dx * push
                y[j] += dy * push
                mx -= dx * push
                my -= dy * push
            }
            x[i] += mx
            y[i] += my
        }
    }

    companion object {
        /** Raggio di interazione, in larghezze di schermo. */
        const val RADIUS = 0.045f
        private const val MAX_NEIGHBOURS = 24
        private const val REST_DENSITY = 3.5f
        private const val STIFFNESS = 1.6f
        private const val NEAR_STIFFNESS = 3.2f
        private const val MAX_SPEED = 4f
    }
}
