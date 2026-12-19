package com.stenosi.thirsttracker.domain

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** Le unità mostrate. Lo storico resta sempre in millilitri: si converte solo a schermo. */
enum class UnitSystem(
    private val unitMl: Double,
    private val gallonMl: Double,
    val unit: String,
    private val goalStep: Double,
    private val glassStep: Double,
) {
    METRIC(1.0, 0.0, "ml", 100.0, 10.0),
    US(29.5735, 3785.41, "fl oz", 4.0, 0.5),
    UK(28.4131, 4546.09, "fl oz", 4.0, 0.5);

    /** La quantità nell'unità base, senza il nome: "1.250" oppure "42.3". */
    fun number(ml: Int, locale: Locale): String =
        if (this == METRIC) String.format(locale, "%d", ml) else trimmed(ml / unitMl, 1, locale)

    /** La quantità con la sua unità; da un gallone in su si parla in galloni. */
    fun amount(ml: Int, locale: Locale): String =
        if (this != METRIC && ml >= gallonMl * 0.995) {
            trimmed(ml / gallonMl, 2, locale) + " gal"
        } else {
            number(ml, locale) + " " + unit
        }

    /** Come [amount], ma per le bottiglie metriche dal litro in su usa i litri. */
    fun size(ml: Int, locale: Locale): String =
        if (this == METRIC && ml >= 1000) trimmed(ml / 1000.0, 2, locale) + " L" else amount(ml, locale)

    /** Un passo dell'obiettivo in su (+1) o in giù (-1), su numeri tondi nell'unità scelta. */
    fun stepGoal(ml: Int, direction: Int): Int = step(ml, direction, goalStep)

    fun stepGlass(ml: Int, direction: Int): Int = step(ml, direction, glassStep)

    private fun step(ml: Int, direction: Int, size: Double): Int {
        val position = ml / unitMl / size
        // Quello che a schermo si legge uguale (8,45 once = "8.5") conta come già raggiunto.
        val tolerance = 0.06 / size
        val next = if (direction > 0) floor(position + tolerance) + 1 else ceil(position - tolerance) - 1
        return (next * size * unitMl).roundToInt()
    }

    private fun trimmed(value: Double, decimals: Int, locale: Locale): String {
        val text = String.format(locale, "%.${decimals}f", value)
        return text.trimEnd('0').trimEnd('.', ',')
    }

    companion object {
        /** Le unità abituali del paese del telefono. */
        fun forCountry(country: String) = when (country.uppercase(Locale.ROOT)) {
            "US", "LR", "MM" -> US
            "GB" -> UK
            else -> METRIC
        }
    }
}
