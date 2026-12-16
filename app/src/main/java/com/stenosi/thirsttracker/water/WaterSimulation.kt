package com.stenosi.thirsttracker.water

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Fisica dell'acqua, senza dipendenze da Android: si testa sulla JVM e si potrà
 * riusare nel live wallpaper. Coordinate come in [LevelSolver].
 *
 * Il movimento è la somma di tre cose:
 * 1. l'angolo del pelo dell'acqua, che insegue la gravità con una molla smorzata;
 * 2. due "modi" di sciabordio (le onde grandi);
 * 3. un campo di increspature 2D (le onde piccole).
 */
class WaterSimulation(val height: Float, private val random: Random = Random.Default) {
    val ripples = RippleField(64, 128)
    val particles = Particles()
    private val solver = LevelSolver(height)

    // Ingressi dai sensori (m/s^2 e rad/s, assi del telefono).
    private var gx = 0f
    private var gy = 9.81f
    private var gz = 0f
    private var ax = 0f
    private var ay = 0f
    private var az = 0f
    private var spin = 0f

    var angle = 0f
        private set
    private var angleVelocity = 0f
    var upX = 0f
        private set
    var upY = 1f
        private set

    /** 0 = telefono in verticale, 1 = appoggiato in piano. */
    var flatness = 0f
        private set

    var slosh1 = 0f
        private set
    private var slosh1Velocity = 0f
    var slosh2 = 0f
        private set
    private var slosh2Velocity = 0f

    var targetFill = MIN_FILL
    var fill = MIN_FILL
        private set
    private var fillVelocity = 0f
    var level = 0f
        private set
    val sMin get() = solver.sMin
    val sMax get() = solver.sMax

    var reducedMotion = false

    private var pourLeft = 0f
    private var pourClock = 0f
    private var accumulator = 0f

    init {
        level = solver.solve(upX, upY, fill)
        repeat(14) { spawnGlassDrop() }
    }

    fun setGravity(x: Float, y: Float, z: Float) {
        gx = x; gy = y; gz = z
    }

    fun setLinearAcceleration(x: Float, y: Float, z: Float) {
        ax = x; ay = y; az = z
    }

    fun setRotation(zRate: Float) {
        spin = zRate
    }

    /** Porta subito il livello al valore richiesto (all'avvio). */
    fun snapFill(value: Float) {
        targetFill = value
        fill = value
        fillVelocity = 0f
        level = solver.solve(upX, upY, fill)
    }

    /** Versa dall'alto per [seconds] secondi. */
    fun pour(seconds: Float = 0.7f) {
        pourLeft = max(pourLeft, seconds)
    }

    fun celebrate() {
        repeat(70) {
            val s = random.nextFloat()
            val along = solver.sMin + (solver.sMax - solver.sMin) * s
            val speed = 0.7f + random.nextFloat() * 1.3f
            val side = jitter(0.35f)
            particles.spawn(
                Particles.DROP,
                upY * along + upX * level, -upX * along + upY * level,
                upX * speed + upY * side, upY * speed - upX * side,
                0.006f + random.nextFloat() * 0.012f,
            )
        }
        ripples.disturb(0.5f, 0.5f, 0.05f, 10)
    }

    /** Tocco in ([x], [y]), coordinate schermo della simulazione. */
    fun poke(x: Float, y: Float, strength: Float = 1f) {
        if (flatness > 0.7f) {
            ripples.disturb(x + 0.5f, y / height + 0.5f, -0.018f * strength, 4)
            return
        }
        val u = surfaceU(x, y)
        val depth = level - (x * upX + y * upY)
        if (depth > -0.05f) {
            ripples.disturb(u, 0.15f, -0.025f * strength, 4)
            ripples.disturb(u, 0.85f, -0.012f * strength, 4)
            if (depth > 0.05f) {
                repeat(3) { spawnBubble(x + jitter(0.03f), y + jitter(0.03f)) }
            }
        } else {
            particles.spawn(Particles.DROP, x, y, jitter(0.1f), jitter(0.1f), 0.012f)
        }
    }

    /** Avanza di [dt] secondi con passo fisso. */
    fun advance(dt: Float) {
        accumulator += min(dt, 0.1f)
        while (accumulator >= STEP) {
            step()
            accumulator -= STEP
        }
    }

    private fun step() {
        val planar = hypot(gx, gy) / 9.81f
        val norm = sqrt(gx * gx + gy * gy + gz * gz).coerceAtLeast(0.01f)
        flatness += (abs(gz) / norm - flatness) * 0.12f

        // In piano la proiezione della gravità è rumore: si tiene l'ultimo angolo valido.
        val authority = smooth(0.12f, 0.38f, planar)
        val error = if (authority > 0f) wrap(atan2(gx, gy) - angle) else 0f
        val angleAcceleration = error * 65f * authority - angleVelocity * 6.5f
        angleVelocity += angleAcceleration * STEP
        angle = wrap(angle + angleVelocity * STEP)
        upX = sin(angle)
        upY = cos(angle)

        val along = ax * upY - ay * upX
        val vertical = ax * upX + ay * upY
        val calm = 1f - flatness

        // L'inerzia spinge l'acqua dalla parte opposta all'accelerazione.
        slosh1Velocity += (-slosh1 * 62f - slosh1Velocity * 1.7f - deadZone(along) * 0.085f * calm -
            (angleAcceleration * 0.012f + deadZone(spin) * 0.02f) * calm) * STEP
        slosh1 = (slosh1 + slosh1Velocity * STEP).coerceIn(-0.16f, 0.16f)
        slosh2Velocity += (-slosh2 * 170f - slosh2Velocity * 2.6f +
            deadZone(vertical) * 0.05f * calm) * STEP
        slosh2 = (slosh2 + slosh2Velocity * STEP).coerceIn(-0.07f, 0.07f)

        val shake = sqrt(ax * ax + ay * ay + az * az)
        if (shake > 1.2f) {
            val power = min(shake - 1.2f, 14f)
            if (random.nextFloat() < 0.55f) {
                ripples.disturb(random.nextFloat(), random.nextFloat(), jitter(0.004f * power), 3)
            }
            if (shake > 7f && flatness < 0.7f && random.nextFloat() < 0.35f) splash(power)
        }
        // In piano, inclinare appena il telefono muove la superficie dal lato basso.
        if (flatness > 0.8f && abs(angleVelocity) + shake > 0.5f && random.nextFloat() < 0.2f) {
            ripples.disturb(0.5f - gx * 0.2f, 0.5f - gy * 0.2f, 0.003f, 6)
        }

        // Sul tavolo ogni tanto cade una goccia: si vedono i cerchi allargarsi.
        if (flatness > 0.8f && !reducedMotion && random.nextFloat() < 0.014f) {
            ripples.disturb(random.nextFloat(), random.nextFloat(), -0.009f, 2)
        }

        fillVelocity += ((targetFill - fill) * 14f - fillVelocity * 6f) * STEP
        fill = (fill + fillVelocity * STEP).coerceIn(0f, 0.98f)
        level = solver.solve(upX, upY, fill)

        ripples.step()
        pourStep()
        particleStep()
        if (!reducedMotion && random.nextFloat() < 0.035f && particles.count(Particles.BUBBLE) < 36) {
            val s = solver.sMin + (solver.sMax - solver.sMin) * random.nextFloat()
            val d = level - 0.1f - random.nextFloat() * 0.8f
            val px = upY * s + upX * d
            val py = -upX * s + upY * d
            if (inside(px, py)) spawnBubble(px, py)
        }
        if (random.nextFloat() < 0.004f && particles.count(Particles.GLASS) < 18) spawnGlassDrop()
    }

    private fun pourStep() {
        if (pourLeft <= 0f) return
        pourLeft -= STEP
        pourClock += STEP
        if (pourClock < 0.018f) return
        pourClock = 0f
        val top = 0.5f * abs(upX) + height / 2f * abs(upY) + 0.03f
        repeat(2) {
            val s = jitter(0.035f)
            particles.spawn(
                Particles.DROP,
                (upY * s + upX * top).coerceIn(-0.48f, 0.48f),
                (-upX * s + upY * top).coerceIn(-height / 2f + 0.02f, height / 2f - 0.02f),
                -upX * 1.6f, -upY * 1.6f,
                0.009f + random.nextFloat() * 0.012f,
            )
        }
    }

    private fun splash(power: Float) {
        val u = random.nextFloat()
        val s = solver.sMin + (solver.sMax - solver.sMin) * u
        val d = level + surfaceOffset(u, 0.3f)
        val speed = 0.25f + random.nextFloat() * power * 0.11f
        particles.spawn(
            Particles.DROP,
            upY * s + upX * d, -upX * s + upY * d,
            upX * speed + jitter(0.35f), upY * speed + jitter(0.35f),
            0.005f + random.nextFloat() * 0.014f,
        )
    }

    private fun particleStep() {
        val halfH = height / 2f
        val p = particles
        for (i in 0 until p.capacity) {
            val kind = p.type[i]
            if (kind == Particles.NONE) continue
            p.age[i] += STEP
            val d = p.x[i] * upX + p.y[i] * upY
            val s = p.x[i] * upY - p.y[i] * upX
            val u = ((s - solver.sMin) / (solver.sMax - solver.sMin)).coerceIn(0f, 1f)
            val surface = level + surfaceOffset(u, 0.3f)
            when (kind) {
                Particles.DROP -> {
                    val pull = 3.2f * (1f - flatness)
                    p.vx[i] -= upX * pull * STEP
                    p.vy[i] -= upY * pull * STEP
                    p.x[i] += p.vx[i] * STEP
                    p.y[i] += p.vy[i] * STEP
                    if (p.x[i] < -0.5f || p.x[i] > 0.5f) {
                        p.vx[i] *= -0.4f
                        p.x[i] = p.x[i].coerceIn(-0.5f, 0.5f)
                    }
                    if (p.y[i] < -halfH || p.y[i] > halfH) {
                        p.vy[i] *= -0.4f
                        p.y[i] = p.y[i].coerceIn(-halfH, halfH)
                    }
                    val falling = p.vx[i] * upX + p.vy[i] * upY < 0f
                    if (falling && d < surface && p.age[i] > 0.05f) {
                        val impact = hypot(p.vx[i], p.vy[i]) * p.radius[i]
                        ripples.disturb(u, 0.2f + random.nextFloat() * 0.6f, -impact * 0.9f, 2)
                        if (random.nextFloat() < 0.3f) {
                            spawnBubble(p.x[i] - upX * 0.04f, p.y[i] - upY * 0.04f)
                        }
                        p.type[i] = Particles.NONE
                    } else if (p.age[i] > 3f) {
                        p.type[i] = Particles.NONE
                    }
                }
                Particles.BUBBLE -> {
                    val rise = (0.08f + p.radius[i] * 9f) * (1f - flatness)
                    val wobble = sin(p.age[i] * 9f + i) * 0.025f
                    p.x[i] += (upX * rise + upY * wobble) * STEP
                    p.y[i] += (upY * rise - upX * wobble) * STEP
                    val popped = d > surface - p.radius[i] || !inside(p.x[i], p.y[i]) || p.age[i] > 9f
                    if (popped) {
                        if (p.age[i] <= 9f) ripples.disturb(u, random.nextFloat(), 0.0025f, 1)
                        p.type[i] = Particles.NONE
                    }
                }
                Particles.GLASS -> {
                    // Le gocce grandi scivolano sul vetro seguendo la gravità, a scatti.
                    if (p.radius[i] > 0.011f && sin(p.age[i] * 1.7f + i * 2.3f) > 0.72f) {
                        val slide = (p.radius[i] - 0.009f) * 14f * (1f - flatness)
                        p.x[i] -= upX * slide * STEP
                        p.y[i] -= upY * slide * STEP
                    }
                    if (d < surface || !inside(p.x[i], p.y[i]) || p.age[i] > 60f) {
                        p.type[i] = Particles.NONE
                    }
                }
            }
        }
    }

    private fun spawnBubble(x: Float, y: Float) {
        particles.spawn(Particles.BUBBLE, x, y, 0f, 0f, 0.004f + random.nextFloat() * 0.009f)
    }

    private fun spawnGlassDrop() {
        val x = random.nextFloat() - 0.5f
        val y = (random.nextFloat() - 0.5f) * height
        if (x * upX + y * upY > level + 0.05f) {
            val r = random.nextFloat()
            particles.spawn(Particles.GLASS, x, y, 0f, 0f, 0.005f + r * r * 0.016f)
        }
    }

    /** Scostamento del pelo dell'acqua in [u] (0..1 lungo la corda), come nello shader. */
    fun surfaceOffset(u: Float, v: Float): Float =
        slosh1 * sin(PI.toFloat() * (u - 0.5f)) +
            slosh2 * cos(2f * PI.toFloat() * u) +
            ripples.heightAt(u, v)

    private fun surfaceU(x: Float, y: Float): Float =
        ((x * upY - y * upX - solver.sMin) / (solver.sMax - solver.sMin)).coerceIn(0f, 1f)

    private fun inside(x: Float, y: Float) = abs(x) <= 0.5f && abs(y) <= height / 2f

    private fun jitter(amount: Float) = (random.nextFloat() - 0.5f) * 2f * amount

    private fun deadZone(value: Float) = when {
        value > 0.25f -> value - 0.25f
        value < -0.25f -> value + 0.25f
        else -> 0f
    }

    private fun smooth(from: Float, to: Float, value: Float): Float {
        val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    private fun wrap(a: Float): Float {
        var r = a
        while (r > PI) r -= (2 * PI).toFloat()
        while (r < -PI) r += (2 * PI).toFloat()
        return r
    }

    companion object {
        const val STEP = 1f / 60f

        /** Anche a zero bicchieri resta un fondo d'acqua da guardare. */
        const val MIN_FILL = 0.16f
        const val MAX_FILL = 0.88f

        fun fillFor(glasses: Int, goal: Int): Float =
            MIN_FILL + (MAX_FILL - MIN_FILL) * (glasses.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f)
    }
}
