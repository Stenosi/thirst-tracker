package com.stenosi.thirsttracker.water

/** Ultime letture dei sensori: scritte dal thread principale, lette dal thread grafico. */
class SensorInput {
    @Volatile var gravity = floatArrayOf(0f, 9.81f, 0f)
    @Volatile var linear = floatArrayOf(0f, 0f, 0f)
    @Volatile var spin = 0f

    val tiltX get() = gravity[0] / 9.81f
    val tiltY get() = gravity[1] / 9.81f

    fun applyTo(sim: WaterSimulation) {
        val g = gravity
        val a = linear
        sim.setGravity(g[0], g[1], g[2])
        sim.setLinearAcceleration(a[0], a[1], a[2])
        sim.setRotation(spin)
    }
}
