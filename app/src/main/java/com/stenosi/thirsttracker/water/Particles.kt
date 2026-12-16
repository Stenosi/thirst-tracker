package com.stenosi.thirsttracker.water

/** Gocce in volo, bollicine e gocce sul vetro, in un pool a dimensione fissa. */
class Particles(val capacity: Int = 420) {
    val type = IntArray(capacity)
    val x = FloatArray(capacity)
    val y = FloatArray(capacity)
    val vx = FloatArray(capacity)
    val vy = FloatArray(capacity)
    val radius = FloatArray(capacity)
    val age = FloatArray(capacity)

    /** Quanta parte di schermo aggiunge la goccia quando tocca l'acqua (solo [POUR]). */
    val volume = FloatArray(capacity)

    fun spawn(
        kind: Int, px: Float, py: Float, pvx: Float, pvy: Float, r: Float, carried: Float = 0f,
    ): Boolean {
        for (i in 0 until capacity) {
            if (type[i] == NONE) {
                type[i] = kind
                x[i] = px; y[i] = py
                vx[i] = pvx; vy[i] = pvy
                radius[i] = r
                age[i] = 0f
                volume[i] = carried
                return true
            }
        }
        return false
    }

    fun count(kind: Int): Int = type.count { it == kind }

    companion object {
        const val NONE = 0
        const val DROP = 1
        const val BUBBLE = 2
        const val GLASS = 3
        const val POUR = 4
    }
}
