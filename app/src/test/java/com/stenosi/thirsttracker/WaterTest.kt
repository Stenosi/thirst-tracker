package com.stenosi.thirsttracker

import com.stenosi.thirsttracker.domain.AppPreferences
import com.stenosi.thirsttracker.domain.Backup
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.domain.ContainerPlanner
import com.stenosi.thirsttracker.domain.Day
import com.stenosi.thirsttracker.domain.Drink
import com.stenosi.thirsttracker.domain.Tracker
import com.stenosi.thirsttracker.domain.UnitSystem
import com.stenosi.thirsttracker.water.Fluidity
import com.stenosi.thirsttracker.water.LevelSolver
import com.stenosi.thirsttracker.water.Particles
import com.stenosi.thirsttracker.water.ViewMode
import com.stenosi.thirsttracker.water.WaterSimulation
import java.io.File
import java.util.Locale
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
        assertTrue(sim.surge.peak() < 0.01f)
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
        sim.snapFill(0.5f)
        val random = Random(4)
        fun wild(range: Float) = (random.nextFloat() - 0.5f) * 2f * range
        repeat(1200) {
            sim.setGravity(wild(10f), wild(10f), wild(10f))
            sim.setLinearAcceleration(wild(30f), wild(30f), 0f)
            sim.advance(WaterSimulation.STEP)
        }
        assertTrue(sim.ripples.heights.all { it.isFinite() && abs(it) < 0.5f })
        assertTrue(sim.surge.heights.all { it.isFinite() && it > -0.33f && it < 1.5f })
        assertEquals(0f, sim.surge.heights.sum(), 0.05f)
    }

    @Test
    fun levelRisesOnlyWhenDropsLand() {
        val sim = WaterSimulation(2.2f, Random(5))
        sim.snapFill(0.3f)
        sim.pourTo(0.6f)
        repeat(12) { sim.advance(WaterSimulation.STEP) }
        assertTrue(sim.particles.count(Particles.POUR) > 0)
        assertEquals(0.3f, sim.fill, 0.01f)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(0.6f, sim.fill, 0.005f)
    }

    @Test
    fun tappingNeverChangesTheVolume() {
        val sim = WaterSimulation(2.2f, Random(6))
        sim.snapFill(1f)
        repeat(300) {
            sim.poke(0f, -0.3f)
            sim.advance(WaterSimulation.STEP)
        }
        assertEquals(1f, sim.fill, 0f)
        assertEquals(0f, sim.ripples.heights.average().toFloat(), 0.0005f)
    }

    @Test
    fun zeroMeansDryScreenAndGoalMeansFullScreen() {
        assertEquals(0f, WaterSimulation.fillFor(0, 2000), 0f)
        assertEquals(1f, WaterSimulation.fillFor(2000, 2000), 0f)
        val sim = WaterSimulation(2.2f, Random(7))
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(0, sim.particles.count(Particles.BUBBLE) + sim.particles.count(Particles.GLASS))
        sim.snapFill(1f)
        assertTrue(sim.level > 2.2f / 2f + 0.3f)
    }

    @Test
    fun shakingPilesTheWaterAgainstOneWall() {
        val sim = WaterSimulation(2.2f, Random(8))
        sim.snapFill(0.5f)
        // Il telefono accelera verso destra: l'acqua resta indietro, a sinistra.
        sim.setLinearAcceleration(6f, 0f, 0f)
        repeat(15) { sim.advance(WaterSimulation.STEP) }
        assertTrue(sim.surge.at(0f) > 0.03f)
        assertTrue(sim.surge.at(1f) < -0.03f)
    }

    @Test
    fun historyKeepsDaysAndCountsStreaks() {
        val full = listOf(Drink(2000, 600))
        val past = mapOf(7L to Day(7, 2000, full), 8L to Day(8, 2000, full), 9L to Day(9, 2000, full))
        val tracker = Tracker(today = 10, days = past)
        assertEquals(3, tracker.streak())
        assertEquals(4, tracker.add(2000, 500).streak())
        assertEquals(0, tracker.copy(today = 12).streak())
        assertEquals(3, tracker.copy(today = 12).bestStreak())
        val bottle = tracker.add(750, 700)
        assertEquals(750, bottle.todayMl)
        assertEquals(0, bottle.undo().todayMl)
        assertEquals(bottle.days, Tracker.decodeHistory(bottle.encodeHistory()))
        assertEquals(2000, bottle.withSettings(4, 250).days.getValue(9).goalMl)
    }

    @Test
    fun shakingThrowsWaterInTheAirAndItFallsBack() {
        val sim = WaterSimulation(2.2f, Random(9))
        sim.snapFill(0.5f)
        var airborne = 0
        repeat(120) { frame ->
            sim.setLinearAcceleration(if (frame / 12 % 2 == 0) 14f else -14f, 0f, 0f)
            sim.advance(WaterSimulation.STEP)
            airborne = maxOf(airborne, sim.splashes.count)
        }
        assertTrue(airborne > 50)
        sim.setLinearAcceleration(0f, 0f, 0f)
        repeat(600) { sim.advance(WaterSimulation.STEP) }
        assertEquals(0, sim.splashes.count)
        assertEquals(0.5f, sim.fill, 0f)
    }

    @Test
    fun emptyingDrainsSteadilyUntilTheWaterLeavesTheScreen() {
        val sim = WaterSimulation(2.2f, Random(10))
        sim.snapFill(0.5f)
        sim.pourTo(0f)
        var previous = sim.level
        var frames = 0
        while (sim.fill > 0f && frames < 600) {
            sim.advance(WaterSimulation.STEP)
            assertTrue(sim.level <= previous + 0.0001f)
            previous = sim.level
            frames++
        }
        assertEquals(0f, sim.fill, 0f)
        assertTrue(frames < 100)
        // Il pelo dell'acqua è uscito dal bordo in basso prima di sparire.
        assertTrue(sim.level < -1.1f - 0.2f)
    }

    @Test
    fun biggerDrinksDropMoreWater() {
        assertEquals(7, WaterSimulation.dropsFor(1))
        assertTrue(WaterSimulation.dropsFor(16) < WaterSimulation.dropsFor(250))
        assertTrue(WaterSimulation.dropsFor(2000) > 4 * WaterSimulation.dropsFor(250))
        val sim = WaterSimulation(2.2f, Random(11))
        sim.snapFill(0.3f)
        sim.pourTo(1f, 2000)
        repeat(900) { sim.advance(WaterSimulation.STEP) }
        assertEquals(1f, sim.fill, 0.005f)
    }

    @Test
    fun goalCanBeSetInMillilitres() {
        val tracker = Tracker(today = 10).withSettings(goalInMl = true, targetMl = 1500)
        assertEquals(1500, tracker.goalMl)
        assertTrue(tracker.add(1500, 0).reached)
        assertEquals(2000, tracker.withSettings(goalInMl = false).goalMl)
    }

    @Test
    fun fixedViewsIgnoreHowThePhoneIsHeld() {
        val sim = WaterSimulation(2.2f, Random(12))
        sim.viewMode = ViewMode.UPRIGHT
        sim.setGravity(0f, 0.2f, 9.8f)
        repeat(300) { sim.advance(WaterSimulation.STEP) }
        assertTrue(sim.flatness < 0.01f)
        sim.viewMode = ViewMode.FLAT
        repeat(300) { sim.advance(WaterSimulation.STEP) }
        assertTrue(sim.flatness > 0.99f)
        sim.viewMode = ViewMode.AUTO
        sim.motion = false
        sim.setGravity(9.8f, 0f, 0f)
        repeat(300) { sim.advance(WaterSimulation.STEP) }
        assertEquals(1f, sim.upY, 0.01f)
    }

    @Test
    fun fluidityPicksTheFrameRate() {
        assertEquals(30, Fluidity.SAVER.framesPerSecond(120f))
        assertEquals(60, Fluidity.BALANCED.framesPerSecond(120f))
        assertEquals(120, Fluidity.MAX.framesPerSecond(120f))
        assertEquals(60, Fluidity.MAX.framesPerSecond(60f))
        val mine = AppPreferences(fluidity = Fluidity.MAX)
        assertEquals(Fluidity.SAVER, mine.inEffect(phoneSaving = true, chosenNow = false).fluidity)
        assertTrue(!mine.inEffect(phoneSaving = true, chosenNow = false).show3d)
        assertEquals(Fluidity.MAX, mine.inEffect(phoneSaving = true, chosenNow = true).fluidity)
        // In Risparmio: niente sensori e vista dritta.
        val saving = AppPreferences(fluidity = Fluidity.BALANCED, motion = true, view = ViewMode.AUTO)
            .inEffect(phoneSaving = true, chosenNow = false)
        assertTrue(!saving.motion && saving.view == ViewMode.UPRIGHT)
        val chosen = AppPreferences(fluidity = Fluidity.BALANCED, motion = true, view = ViewMode.AUTO)
            .inEffect(phoneSaving = true, chosenNow = true)
        assertTrue(chosen.motion && chosen.view == ViewMode.AUTO)
        assertEquals(Fluidity.MAX, mine.inEffect(phoneSaving = false, chosenNow = false).fluidity)
    }

    @Test
    fun at120HzTheWaterMovesEveryFrameAndBehavesTheSame() {
        fun run(hz: Int): Pair<Float, Float> {
            val sim = WaterSimulation(2.2f, Random(13))
            sim.snapFill(0.5f)
            sim.tick = if (hz > 60) 1f / hz else WaterSimulation.STEP
            sim.setGravity(6f, 7.7f, 0f)
            repeat(hz / 4) { sim.advance(1f / hz) }
            val early = sim.angle
            sim.pourTo(0.7f)
            repeat(hz * 8) { sim.advance(1f / hz) }
            assertEquals(0.7f, sim.fill, 0.005f)
            return early to sim.angle
        }
        val slow = run(60)
        val fast = run(120)
        assertEquals(slow.first, fast.first, 0.03f)
        assertEquals(slow.second, fast.second, 0.001f)

        val sim = WaterSimulation(2.2f, Random(14))
        sim.tick = 1f / 120f
        sim.setGravity(9.81f, 0f, 0f)
        var previous = sim.angle
        repeat(20) {
            sim.advance(1f / 120f)
            assertTrue(sim.angle > previous)
            previous = sim.angle
        }
    }

    @Test
    fun widgetShowsTheContainersThatMatchTheAmount() {
        fun names(ml: Int, w: Float, h: Float) =
            ContainerPlanner.plan(ml, 250, w, h).portions.map { it.container }

        assertEquals(listOf(Container.BOTTLE_500), names(500, 340f, 200f))
        assertEquals(listOf(Container.BOTTLE_1000), names(1000, 340f, 200f))
        val oneAndABit = ContainerPlanner.plan(1300, 250, 340f, 200f).portions.single()
        assertEquals(Container.BOTTLE_1500, oneAndABit.container)
        assertEquals(1300f / 1500f, oneAndABit.fill, 0.001f)
        // Basso: ci stanno solo i bicchieri.
        assertTrue(names(1000, 340f, 55f).all { it == Container.GLASS })
        assertEquals(4, names(1000, 340f, 55f).size)
        // Minuscolo e tanto bevuto: un bicchiere con il suo "×n".
        val tiny = ContainerPlanner.plan(3000, 250, 70f, 50f)
        assertTrue(tiny.times > 1 && tiny.portions.size <= 2)
        assertEquals(0f, ContainerPlanner.plan(0, 250, 340f, 200f).portions.single().fill, 0f)
        // La bottiglia piccola in alto è la più grande che sta nell'obiettivo, per difetto.
        assertEquals(Container.BOTTLE_1000, ContainerPlanner.unitFor(1100))
        assertEquals(Container.BOTTLE_2000, ContainerPlanner.unitFor(2000))
        assertEquals(Container.BOTTLE_2000, ContainerPlanner.unitFor(5000))
        assertEquals(Container.BOTTLE_500, ContainerPlanner.unitFor(500))
        assertEquals(Container.GLASS, ContainerPlanner.unitFor(400))
        // Quante ne hai finite e cosa resta nella corrente.
        assertEquals(0 to 1300, ContainerPlanner.split(1300, 2000))
        assertEquals(0 to 1000, ContainerPlanner.split(1000, 1000))
        assertEquals(1 to 300, ContainerPlanner.split(1300, 1000))
        assertEquals(1 to 1000, ContainerPlanner.split(2000, 1000))
        assertEquals(2 to 1500, ContainerPlanner.split(5500, 2000))
    }

    @Test
    fun theContainerOfEachDrinkIsSaved() {
        val tracker = Tracker(today = 10).add(250, 1, Container.GLASS).add(500, 2, Container.BOTTLE_1000).add(100, 3)
        assertEquals(listOf("g", "b1000", ""), tracker.days.getValue(10).drinks.map { it.container })
        assertEquals(tracker.days, Tracker.decodeHistory(tracker.encodeHistory()))
        assertEquals(Container.BOTTLE_1000, tracker.lastBottle())
    }

    @Test
    fun unitsFormatAndStepOnRoundNumbers() {
        assertEquals("1250 ml", UnitSystem.METRIC.amount(1250, Locale.ITALY))
        assertEquals("1,5 L", UnitSystem.METRIC.size(1500, Locale.ITALY))
        assertEquals("8.5 fl oz", UnitSystem.US.amount(250, Locale.US))
        assertEquals("1 gal", UnitSystem.US.amount(3785, Locale.US))
        assertEquals(2100, UnitSystem.METRIC.stepGoal(2000, 1))
        assertEquals(1900, UnitSystem.METRIC.stepGoal(2000, -1))
        var ml = 2000
        repeat(5) { ml = UnitSystem.US.stepGoal(ml, 1) }
        assertEquals("84 fl oz", UnitSystem.US.amount(ml, Locale.US))
        assertEquals("9 fl oz", UnitSystem.US.amount(UnitSystem.US.stepGlass(250, 1), Locale.US))
        assertEquals(UnitSystem.UK, UnitSystem.forCountry("gb"))
        assertEquals(UnitSystem.METRIC, UnitSystem.forCountry("IT"))
    }

    @Test
    fun backupRestoresHistoryIntoAFreshInstall() {
        val old = Tracker(today = 10).withSettings(goal = 6, glassMl = 300).add(300, 500, Container.GLASS)
        val restored = Backup.restore(Tracker(today = 12), Backup.encode(old).replace("\n", "\r\n"))!!
        assertEquals(old.days, restored.days)
        assertEquals(6, restored.goal)
        assertEquals(300, restored.glassMl)
        assertEquals(null, Backup.restore(Tracker(today = 12), "altro file"))
    }

    @Test
    fun everyLanguageHasTheSameTexts() {
        fun keys(folder: String): Map<String, List<String>> {
            val xml = File("src/main/res/$folder/strings.xml").readText()
            return Regex("<string name=\"([^\"]+)\">(.*?)</string>").findAll(xml).associate { match ->
                match.groupValues[1] to Regex("%\\d\\$[sd]").findAll(match.groupValues[2]).map { it.value }.sorted().toList()
            }
        }
        val english = keys("values")
        assertTrue(english.size > 80)
        assertEquals(english, keys("values-it"))
    }
}

