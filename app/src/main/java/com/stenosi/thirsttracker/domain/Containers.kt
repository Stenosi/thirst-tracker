package com.stenosi.thirsttracker.domain

import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * I recipienti dell'app. [code] finisce nello storico; [heightCm] e [widthCm] sono
 * l'ingombro reale, per disegnarli in proporzione tra loro.
 */
enum class Container(val code: String, val ml: Int, val heightCm: Float, val widthCm: Float) {
    BOTTLE_2000("b2000", 2000, 35.1f, 12.0f),
    BOTTLE_1500("b1500", 1500, 35.6f, 10.4f),
    BOTTLE_1000("b1000", 1000, 30.2f, 9.0f),
    BOTTLE_500("b500", 500, 23.2f, 7.8f),

    /** La capienza vera del bicchiere è quella scelta dall'utente. */
    GLASS("g", 250, 11.9f, 8.7f);

    companion object {
        val bottles = listOf(BOTTLE_500, BOTTLE_1000, BOTTLE_1500, BOTTLE_2000)
        fun of(code: String) = entries.firstOrNull { it.code == code }
    }
}

/** Un recipiente nel widget, con quanto è pieno da 0 a 1. */
data class Portion(val container: Container, val fill: Float)

/**
 * Cosa disegnare: le porzioni, in quante righe, a quanti dp per centimetro.
 * [times] > 1 vuol dire che la prima porzione sta per tante uguali, piene.
 */
data class Plan(val portions: List<Portion>, val rows: Int, val scale: Float, val times: Int = 1)

/**
 * Sceglie i recipienti per i millilitri bevuti: il più grande che serve e che ci sta,
 * altrimenti più recipienti piccoli, fino ai bicchieri. Dal più grande al più piccolo.
 */
object ContainerPlanner {
    private const val MIN_SCALE = 3.4f
    private const val MAX_SCALE = 8f


    /**
     * La bottiglia "unità" del widget: la più grande che sta nell'obiettivo, per difetto
     * (obiettivo 1,1 L: bottiglia da 1 L). Sotto i 500 ml è il bicchiere.
     */
    fun unitFor(goalMl: Int): Container = Container.bottles.lastOrNull { it.ml <= goalMl } ?: Container.GLASS

    /**
     * Quante bottiglie "unità" ([size] ml) hai già finito (primo valore) e quanto resta nella
     * corrente (secondo valore, da 1 ml a [size]): il resto è quello che il widget disegna al centro.
     */
    fun split(ml: Int, size: Int): Pair<Int, Int> {
        if (ml <= 0 || size <= 0) return 0 to maxOf(ml, 0)
        val finished = (ml - 1) / size
        return finished to ml - finished * size
    }

    fun plan(ml: Int, glassMl: Int, widthDp: Float, heightDp: Float): Plan {
        fun capacity(c: Container) = if (c == Container.GLASS) glassMl else c.ml
        // Dal più capiente al meno capiente, bicchiere compreso (può essere più grande di 500 ml).
        val all = Container.entries.sortedByDescending { capacity(it) }

        if (ml <= 0) {
            val empty = all.firstOrNull { it.ml <= 500 && fits(listOf(Portion(it, 0f)), 1, widthDp, heightDp) }
                ?: Container.GLASS
            return Plan(listOf(Portion(empty, 0f)), 1, scaleFor(listOf(Portion(empty, 0f)), 1, widthDp, heightDp))
        }

        for (largest in all) {
            val size = capacity(largest)
            val allowed = all.filter { capacity(it) <= size }
            val full = ml / size
            val rest = ml - full * size
            if (full + (if (rest > 0) 1 else 0) > 12) break
            val portions = MutableList(full) { Portion(largest, 1f) }
            if (rest > 0) {
                val holder = allowed.lastOrNull { capacity(it) >= rest } ?: largest
                portions += Portion(holder, (rest.toFloat() / capacity(holder)).coerceAtMost(1f))
            }
            for (rows in 1..3) {
                if (rows > portions.size) break
                if (fits(portions, rows, widthDp, heightDp)) {
                    return Plan(portions, rows, scaleFor(portions, rows, widthDp, heightDp))
                }
            }
        }

        // Non ci stanno: un solo recipiente pieno con il suo "×n", più quello in corso.
        val largest = all.firstOrNull { fits(listOf(Portion(it, 1f), Portion(it, 1f)), 1, widthDp, heightDp) }
            ?: Container.GLASS
        val size = capacity(largest)
        val full = ml / size
        val rest = ml - full * size
        val portions = buildList {
            if (full > 0) add(Portion(largest, 1f))
            if (rest > 0) add(Portion(largest, rest.toFloat() / size))
        }
        return Plan(portions, 1, scaleFor(portions, 1, widthDp, heightDp), times = max(full, 1))
    }

    private fun fits(portions: List<Portion>, rows: Int, width: Float, height: Float) =
        rawScale(portions, rows, width, height) >= MIN_SCALE

    private fun scaleFor(portions: List<Portion>, rows: Int, width: Float, height: Float) =
        min(rawScale(portions, rows, width, height), MAX_SCALE)

    private fun rawScale(portions: List<Portion>, rows: Int, width: Float, height: Float): Float {
        val perRow = ceil(portions.size / rows.toFloat()).toInt()
        val lines = portions.chunked(perRow)
        val widest = lines.maxOf { line -> line.sumOf { it.container.widthCm.toDouble() }.toFloat() }
        val tall = lines.sumOf { line -> line.maxOf { it.container.heightCm }.toDouble() }.toFloat()
        return min(width / widest, height / tall)
    }
}
