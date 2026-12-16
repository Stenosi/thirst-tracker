package com.stenosi.thirsttracker

import com.stenosi.thirsttracker.domain.DayLog
import com.stenosi.thirsttracker.water.LevelSolver
import com.stenosi.thirsttracker.water.Particles
import com.stenosi.thirsttracker.water.WaterSimulation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterTest {
    @Test
    fun volumeStaysConstantAtEveryAngle() {
        val solver = LevelSolver(2.2f)
        for (degrees in 0 until 360 step 5) {
            val a = degrees * PI.toFloat() / 180f
            for (fill in listOf(0.1f, 0.5f, 0.88f)) {
                val level = solver.solve(sin(a), cos(a), fill)
                assertEquals(fill, solver.fraction(sin(a), cos(a), level), 0.001f)
                assertTrue(solver.sMax > solver.sMin)
            }
        }
    }

    @Test
    fun surfaceFollowsGravityAndSettles() {
        val sim = WaterSimulation(2.2f, Random(1))
        sim.setGravity(9.81f, 0f, 0f)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(1f, sim.upX, 0.01f)
        assertEquals(0f, sim.upY, 0.01f)
        assertTrue(abs(sim.slosh1) < 0.002f)
    }

    @Test
    fun flatPhoneKeepsLastAngle() {
        val sim = WaterSimulation(2.2f, Random(2))
        sim.setGravity(4f, 8.9f, 0f)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        val angle = sim.angle
        sim.setGravity(0.1f, -0.1f, 9.8f)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(angle, sim.angle, 0.02f)
        assertTrue(sim.flatness > 0.95f)
    }

    @Test
    fun violentShakingStaysBounded() {
        val sim = WaterSimulation(2.2f, Random(3))
        val random = Random(4)
        fun wild(range: Float) = (random.nextFloat() - 0.5f) * 2f * range
        repeat(1200) {
            sim.setGravity(wild(10f), wild(10f), wild(10f))
            sim.setLinearAcceleration(wild(30f), wild(30f), 0f)
            sim.advance(WaterSimulation.STEP)
        }
        assertTrue(sim.ripples.heights.all { it.isFinite() && abs(it) < 0.5f })
        assertTrue(abs(sim.slosh1) <= 0.16f)
    }

    @Test
    fun pouringMakesDropsAndRaisesLevel() {
        val sim = WaterSimulation(2.2f, Random(5))
        sim.targetFill = WaterSimulation.fillFor(4, 8)
        sim.pour()
        repeat(20) { sim.advance(WaterSimulation.STEP) }
        assertTrue(sim.particles.count(Particles.DROP) > 0)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(WaterSimulation.fillFor(4, 8), sim.fill, 0.005f)
    }

    @Test
    fun newDayStartsFromZeroAndKeepsSettings() {
        val log = DayLog(day = 10).withSettings(goal = 6, glassMl = 300).add().add()
        assertEquals(600, log.totalMl)
        assertEquals(DayLog(day = 11, glasses = 0, goal = 6, glassMl = 300), log.on(11))
        assertEquals(1, log.undo().glasses)
    }
}
