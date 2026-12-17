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
 * 2. le ondate che corrono da una parete all'altra ([Surge]);
 * 3. un campo di increspature 2D (le onde piccole).
 */
class WaterSimulation(val height: Float, private val random: Random = Random.Default) {
    val ripples = RippleField(64, 128)
    val particles = Particles()
    val surge = Surge()
    val splashes = SplashFluid()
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

    /** Di quanto si è spostata di lato la massa d'acqua: trascina luci e bolle. */
    var sway = 0f
        private set

    var targetFill = 0f
        private set

    /** Acqua già arrivata a destinazione: il resto è ancora in volo. */
    private var landed = 0f
    var fill = 0f
        private set
    private var fillVelocity = 0f
    private var drainSpeed = 0f
    private var splashCooldown = 0f
    var level = 0f
        private set
    val sMin get() = solver.sMin
    val sMax get() = solver.sMax

    var reducedMotion = false
    var viewMode = ViewMode.AUTO

    /** Accelerometro e giroscopio: se spenti l'acqua resta in posa. */
    var motion = true

    /** Forza dell'ultima ondata contro una parete, per la vibrazione; chi la legge la azzera. */
    var impact = 0f

    private var dropsLeft = 0
    private var dropRate = 0f
    private var dropClock = 0f
    private var dropVolume = 0f
    private var accumulator = 0f

    /**
     * Durata di un passo. A 60 fotogrammi o meno è [STEP]; sopra diventa quella del fotogramma,
     * così l'acqua si muove davvero a ogni immagine. Increspature e schizzi restano a 60.
     */
    var tick = STEP
    private var slowClock = 0f

    init {
        solveLevel()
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
        landed = value
        fill = value
        fillVelocity = 0f
        drainSpeed = 0f
        splashes.clear()
        dropsLeft = 0
        solveLevel()
        if (value > 0f) repeat(14) { spawnGlassDrop() }
    }

    /**
     * Si è bevuto: [ml] millilitri cadono dall'alto, più gocce per quantità più grandi,
     * e il livello sale verso [value] man mano che arrivano.
     */
    fun pourTo(value: Float, ml: Int = 250) {
        setTarget(value)
        var flying = 0f
        for (i in 0 until particles.capacity) {
            if (particles.type[i] == Particles.POUR) flying += particles.volume[i]
        }
        val drops = dropsFor(ml)
        dropsLeft = drops
        dropRate = drops / ((0.3f + sqrt(ml.toFloat()) / 30f).coerceIn(0.35f, 1.9f) / STEP)
        dropClock = 1f
        dropVolume = (targetFill - landed - flying).coerceAtLeast(0f) / drops
    }

    /** Cambia il livello senza versare (annulla, nuovo obiettivo, nuovo giorno). */
    fun setTarget(value: Float) {
        if (value >= targetFill) {
            targetFill = value
            return
        }
        targetFill = value
        landed = min(landed, value)
        dropsLeft = 0
        for (i in 0 until particles.capacity) {
            if (particles.type[i] == Particles.POUR) particles.volume[i] = 0f
            if (value <= 0f) particles.type[i] = Particles.NONE
        }
        if (value <= 0f) splashes.clear()
    }

    fun celebrate() {
        repeat(90) {
            spawnBubble(jitter(0.48f), jitter(height / 2f - 0.05f))
        }
        ripples.disturb(0.5f, 0.5f, 0.05f, 10)
    }

    /** Tocco in ([x], [y]), coordinate schermo della simulazione. */
    fun poke(x: Float, y: Float, strength: Float = 1f, extras: Boolean = true) {
        if (fill < DRY) return
        if (flatness > 0.7f) {
            ripples.disturb(x + 0.5f, y / height + 0.5f, -0.018f * strength, 4)
            return
        }
        val u = surfaceU(x, y)
        val depth = level - (x * upX + y * upY)
        if (depth > -0.05f) {
            ripples.disturb(u, 0.15f, -0.025f * strength, 4)
            ripples.disturb(u, 0.85f, -0.012f * strength, 4)
            if (extras && depth > 0.05f) {
                repeat(3) { spawnBubble(x + jitter(0.03f), y + jitter(0.03f)) }
            }
        } else if (extras) {
            particles.spawn(Particles.DROP, x, y, jitter(0.1f), jitter(0.1f), 0.012f)
        }
    }

    /** Avanza di [dt] secondi con passo fisso. */
    fun advance(dt: Float) {
        accumulator += min(dt, 0.1f)
        while (accumulator >= tick - 0.0001f) {
            step()
            accumulator -= tick
        }
    }

    private fun step() {
        // Quanto vale questo passo rispetto a uno da 1/60: scala le probabilità.
        val rate = tick / STEP
        slowClock += tick
        val slow = slowClock >= STEP - 0.0001f
        if (slow) slowClock -= STEP

        // Con i sensori spenti il telefono "è" in piedi; la vista fissa ignora come è tenuto.
        if (!motion) {
            gx = 0f; gy = 9.81f; gz = 0f
            ax = 0f; ay = 0f; az = 0f
            spin = 0f
        }
        if (viewMode == ViewMode.UPRIGHT) gz = 0f

        val planar = hypot(gx, gy) / 9.81f
        val norm = sqrt(gx * gx + gy * gy + gz * gz).coerceAtLeast(0.01f)
        val tilted = if (viewMode == ViewMode.FLAT) 1f else abs(gz) / norm
        flatness += (tilted - flatness) * 0.12f * rate

        // In piano la proiezione della gravità è rumore: si tiene l'ultimo angolo valido.
        val authority = smooth(0.12f, 0.38f, planar)
        val error = if (authority > 0f) wrap(atan2(gx, gy) - angle) else 0f
        val angleAcceleration = error * 60f * authority - angleVelocity * 12f
        angleVelocity += angleAcceleration * tick
        angle = wrap(angle + angleVelocity * tick)
        upX = sin(angle)
        upY = cos(angle)

        val along = ax * upY - ay * upX
        val calm = 1f - flatness
        val wet = fill >= DRY

        // L'acqua resta indietro rispetto al telefono: spinta opposta all'accelerazione.
        val vertical = ax * upX + ay * upY
        val push = (-deadZone(along) * 0.6f - angleAcceleration * 0.06f - deadZone(spin) * 0.1f) * calm
        surge.step(if (wet) push else 0f, tick, 1f + deadZone(vertical) / 9.81f * calm)
        sway += (surge.flow * 0.25f - sway * 2.5f) * tick

        val shake = sqrt(ax * ax + ay * ay + az * az)
        if (wet && shake > 1.2f) {
            val power = min(shake - 1.2f, 14f)
            if (random.nextFloat() < 0.55f * rate) {
                ripples.disturb(random.nextFloat(), random.nextFloat(), jitter(0.004f * power), 3)
            }
        }
        if (slow) splashStep(shake, along, wet)
        // In piano, inclinare appena il telefono muove la superficie dal lato basso.
        if (wet && flatness > 0.8f && abs(angleVelocity) + shake > 0.5f && random.nextFloat() < 0.2f * rate) {
            ripples.disturb(0.5f - gx * 0.2f, 0.5f - gy * 0.2f, 0.003f, 6)
        }
        // Sul tavolo ogni tanto cade una goccia: si vedono i cerchi allargarsi.
        if (wet && flatness > 0.8f && !reducedMotion && random.nextFloat() < 0.014f * rate) {
            ripples.disturb(random.nextFloat(), random.nextFloat(), -0.009f, 2)
        }

        if (dropsLeft <= 0 && particles.count(Particles.POUR) == 0) landed = targetFill
        if (landed < fill - 0.0005f && fillVelocity <= 0.001f) {
            // Si svuota come una bottiglia: prende velocità e va fino in fondo, senza rallentare.
            drainSpeed = min(drainSpeed + DRAIN_ACCELERATION * tick, DRAIN_SPEED)
            fill = max(fill - drainSpeed * tick, landed)
            fillVelocity = 0f
            if (random.nextFloat() < 0.3f * rate) ripples.disturb(random.nextFloat(), random.nextFloat(), 0.004f, 3)
        } else {
            drainSpeed = 0f
            fillVelocity += ((landed - fill) * 30f - fillVelocity * 10f) * tick
            fill = (fill + fillVelocity * tick).coerceIn(0f, 1f)
        }
        solveLevel()

        if (slow) ripples.step()
        pourStep()
        particleStep()
        if (fill >= DRY && !reducedMotion && random.nextFloat() < 0.035f * rate && particles.count(Particles.BUBBLE) < 36) {
            val s = solver.sMin + (solver.sMax - solver.sMin) * random.nextFloat()
            val d = level - 0.1f - random.nextFloat() * 0.8f
            val px = upY * s + upX * d
            val py = -upX * s + upY * d
            if (inside(px, py)) spawnBubble(px, py)
        }
        if (fill >= DRY && random.nextFloat() < 0.004f * rate && particles.count(Particles.GLASS) < 18) spawnGlassDrop()
    }

    /**
     * Pieno al massimo il pelo dell'acqua esce dallo schermo in alto; avvicinandosi a zero
     * scende sotto il bordo in basso, così l'acqua se ne va senza dissolvenze.
     */
    private fun solveLevel() {
        val solved = solver.solve(upX, upY, fill)
        level = solved + smooth(0.93f, 1f, fill) * OVERFLOW - (1f - smooth(0f, 0.07f, fill)) * UNDERFLOW
    }

    /** Pezzi d'acqua che si staccano quando le ondate sbattono o il telefono viene scosso. */
    private fun splashStep(shake: Float, along: Float, wet: Boolean) {
        splashCooldown -= STEP
        if (wet && flatness < 0.6f && fill < 0.96f && splashCooldown <= 0f) {
            val wall = if (surge.flow > 0f) 0.96f else 0.04f
            if (abs(surge.flow) > 0.22f && surge.at(wall) > 0.04f) {
                // L'onda risale la parete e si stacca verso l'alto e verso l'interno.
                val inward = if (wall > 0.5f) -1f else 1f
                val speed = min(abs(surge.flow) * 2.2f, 1.6f)
                burst(wall, 0.5f + speed, inward * (0.1f + speed * 0.3f), (10 + speed * 24).toInt())
                splashCooldown = 0.2f
                impact = max(impact, speed)
            } else if (shake > 6f) {
                val power = min(shake - 6f, 14f)
                burst(
                    0.15f + random.nextFloat() * 0.7f,
                    0.5f + power * 0.07f,
                    -along * 0.08f + jitter(0.25f),
                    (8 + power * 1.7f).toInt(),
                )
                splashCooldown = 0.18f
            }
        }

        // In aria agiscono la gravità e, al contrario, i movimenti del telefono.
        val halfH = height / 2f
        splashes.step(
            -upX * SPLASH_GRAVITY - deadZone(ax) * 0.25f,
            -upY * SPLASH_GRAVITY - deadZone(ay) * 0.25f,
            STEP, 0.5f, halfH,
        )
        var i = 0
        while (i < splashes.count) {
            val px = splashes.x[i]
            val py = splashes.y[i]
            val d = px * upX + py * upY
            val u = surfaceU(px, py)
            val falling = splashes.velocityX(i) * upX + splashes.velocityY(i) * upY < 0f
            val back = falling && d < level + surfaceOffset(u, 0.3f) - 0.01f && splashes.age(i) > 0.08f
            if (back || splashes.age(i) > 4f || !wet || flatness > 0.7f) {
                if (back && random.nextFloat() < 0.12f) {
                    ripples.disturb(u, random.nextFloat(), -0.006f, 2)
                }
                splashes.remove(i)
            } else {
                i++
            }
        }
    }

    private fun burst(u: Float, up: Float, side: Float, amount: Int) {
        val s = solver.sMin + (solver.sMax - solver.sMin) * u
        val d = level + surfaceOffset(u, 0.3f)
        val cx = upY * s + upX * d
        val cy = -upX * s + upY * d
        repeat(amount) {
            // Un grumo compatto, con velocità diverse al suo interno: in volo si allunga e si rompe.
            val ox = jitter(0.035f)
            val oy = jitter(0.035f)
            val lift = up * (0.7f + random.nextFloat() * 0.6f)
            val slide = side + jitter(0.18f)
            splashes.add(
                (cx + ox).coerceIn(-0.5f, 0.5f), cy + oy,
                upX * lift + upY * slide, upY * lift - upX * slide,
            )
        }
    }

    private fun pourStep() {
        if (dropsLeft <= 0) return
        dropClock += dropRate * tick / STEP
        val top = 0.5f * abs(upX) + height / 2f * abs(upY) + 0.03f
        // I versamenti grandi fanno un getto più largo.
        val spread = 0.025f + dropRate * 0.012f
        while (dropClock >= 1f && dropsLeft > 0) {
            dropClock -= 1f
            dropsLeft--
            val r = 0.009f + random.nextFloat() * 0.012f
            val flat = flatness > 0.7f
            val s = jitter(spread)
            // Sul tavolo le gocce arrivano dall'alto, cioè verso lo schermo.
            val x = if (flat) jitter(0.3f) else (upY * s + upX * top).coerceIn(-0.48f, 0.48f)
            val y = if (flat) {
                jitter(0.5f)
            } else {
                (-upX * s + upY * top).coerceIn(-height / 2f + 0.02f, height / 2f - 0.02f)
            }
            val speed = if (flat) 0f else 1.4f + jitter(0.3f)
            if (!particles.spawn(Particles.POUR, x, y, -upX * speed, -upY * speed, r, dropVolume)) {
                landed = min(landed + dropVolume, targetFill)
            }
        }
    }

    /** La goccia versata entra in acqua: livello, cerchi, schizzi e bollicine. */
    private fun land(i: Int, u: Float) {
        val p = particles
        landed = min(landed + p.volume[i], targetFill)
        val v = if (flatness > 0.7f) p.y[i] / height + 0.5f else 0.2f + random.nextFloat() * 0.6f
        val across = if (flatness > 0.7f) p.x[i] + 0.5f else u
        ripples.disturb(across, v, -p.radius[i] * 0.9f, 2)
        if (flatness <= 0.7f && random.nextFloat() < 0.5f) {
            val side = jitter(0.35f)
            val up = 0.25f + random.nextFloat() * 0.45f
            particles.spawn(
                Particles.DROP,
                p.x[i] + upX * 0.02f, p.y[i] + upY * 0.02f,
                upX * up + upY * side, upY * up - upX * side,
                p.radius[i] * 0.35f,
            )
            spawnBubble(p.x[i] - upX * 0.05f + jitter(0.02f), p.y[i] - upY * 0.05f + jitter(0.02f))
        }
        p.type[i] = Particles.NONE
    }

    private fun particleStep() {
        val halfH = height / 2f
        val p = particles
        for (i in 0 until p.capacity) {
            val kind = p.type[i]
            if (kind == Particles.NONE) continue
            p.age[i] += tick
            val d = p.x[i] * upX + p.y[i] * upY
            val s = p.x[i] * upY - p.y[i] * upX
            val u = ((s - solver.sMin) / (solver.sMax - solver.sMin)).coerceIn(0f, 1f)
            val surface = level + surfaceOffset(u, 0.3f)
            when (kind) {
                Particles.DROP, Particles.POUR -> {
                    if (kind == Particles.POUR && flatness > 0.7f) {
                        if (p.age[i] > 0.35f) land(i, u)
                        continue
                    }
                    val pull = 3.2f * (1f - flatness)
                    p.vx[i] -= upX * pull * tick
                    p.vy[i] -= upY * pull * tick
                    p.x[i] += p.vx[i] * tick
                    p.y[i] += p.vy[i] * tick
                    if (p.x[i] < -0.5f || p.x[i] > 0.5f) {
                        p.vx[i] *= -0.4f
                        p.x[i] = p.x[i].coerceIn(-0.5f, 0.5f)
                    }
                    if (p.y[i] < -halfH || p.y[i] > halfH) {
                        p.vy[i] *= -0.4f
                        p.y[i] = p.y[i].coerceIn(-halfH, halfH)
                    }
                    val falling = p.vx[i] * upX + p.vy[i] * upY < 0f
                    val hit = falling && d < surface && p.age[i] > 0.05f && fill >= DRY
                    // Sul fondo asciutto la prima acqua si raccoglie senza superficie da colpire.
                    val bottom = kind == Particles.POUR && abs(p.y[i]) >= halfH - 0.001f && d < 0f
                    if (hit || bottom) {
                        if (kind == Particles.POUR) {
                            land(i, u)
                        } else {
                            val impact = hypot(p.vx[i], p.vy[i]) * p.radius[i]
                            ripples.disturb(u, 0.2f + random.nextFloat() * 0.6f, -impact * 0.9f, 2)
                            p.type[i] = Particles.NONE
                        }
                    } else if (p.age[i] > 3f) {
                        if (kind == Particles.POUR) land(i, u) else p.type[i] = Particles.NONE
                    }
                }
                Particles.BUBBLE -> {
                    val rise = (0.08f + p.radius[i] * 9f) * (1f - flatness)
                    val wobble = sin(p.age[i] * 9f + i) * 0.025f
                    val drift = wobble + surge.flow * 0.8f
                    p.x[i] += (upX * rise + upY * drift) * tick
                    p.y[i] += (upY * rise - upX * drift) * tick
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
                        p.x[i] -= upX * slide * tick
                        p.y[i] -= upY * slide * tick
                    }
                    if (fill < DRY || d < surface || !inside(p.x[i], p.y[i]) || p.age[i] > 60f) {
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
        surge.at(u) * surgeScale + ripples.heightAt(u, v)

    /** Con poca acqua le ondate sono piccole. */
    val surgeScale get() = (fill * 4f).coerceAtMost(1f)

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

        /** Sotto questa soglia lo schermo è asciutto. */
        const val DRY = 0.001f
        private const val OVERFLOW = 0.4f
        private const val UNDERFLOW = 0.3f
        private const val DRAIN_SPEED = 0.55f
        private const val DRAIN_ACCELERATION = 1.6f
        private const val SPLASH_GRAVITY = 3.4f

        /** Quante gocce per una bevuta: anche un sorso ne ha qualcuna. */
        fun dropsFor(ml: Int): Int = (6 + ml / 7).coerceIn(7, 220)

        /** Parte di schermo da riempire: niente a zero, tutto lo schermo all'obiettivo. */
        fun fillFor(ml: Int, goalMl: Int): Float {
            if (ml <= 0) return 0f
            val done = (ml.toFloat() / goalMl.coerceAtLeast(1)).coerceAtMost(1f)
            return if (done >= 1f) 1f else 0.07f + 0.9f * done
        }
    }
}
