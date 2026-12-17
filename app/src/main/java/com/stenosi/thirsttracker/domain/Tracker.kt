package com.stenosi.thirsttracker.domain

/** Una bevuta: quantità, minuto del giorno e codice del recipiente (vuoto se non si sa). */
data class Drink(val ml: Int, val minute: Int, val container: String = "")

/** Un giorno dello storico, con l'obiettivo che valeva quel giorno. */
data class Day(val day: Long, val goalMl: Int, val drinks: List<Drink>) {
    val totalMl get() = drinks.sumOf { it.ml }
    val reached get() = totalMl >= goalMl
}

/** Impostazioni e storico. [today] e le chiavi di [days] sono giorni locali (epoch day). */
data class Tracker(
    val today: Long,
    val goal: Int = 8,
    val glassMl: Int = 250,
    val days: Map<Long, Day> = emptyMap(),
    /** L'obiettivo si fissa in bicchieri ([goal]) oppure in millilitri ([targetMl]). */
    val goalInMl: Boolean = false,
    val targetMl: Int = 2000,
) {
    val goalMl get() = if (goalInMl) targetMl else goal * glassMl
    val todayMl get() = days[today]?.totalMl ?: 0
    val reached get() = todayMl >= goalMl

    /** L'ultima bottiglia usata, da mostrare sul bottone. */
    fun lastBottle(): Container = days.values.sortedByDescending { it.day }.asSequence()
        .flatMap { it.drinks.asReversed().asSequence() }
        .mapNotNull { Container.of(it.container) }
        .firstOrNull { it != Container.GLASS } ?: Container.BOTTLE_1500

    fun add(ml: Int, minute: Int, container: Container? = null): Tracker {
        if (ml <= 0) return this
        val current = days[today] ?: Day(today, goalMl, emptyList())
        return copy(days = days + (today to current.copy(drinks = current.drinks + Drink(ml, minute, container?.code.orEmpty()))))
    }

    /** Toglie l'ultima bevuta di oggi. */
    fun undo(): Tracker {
        val current = days[today] ?: return this
        val left = current.drinks.dropLast(1)
        return copy(days = if (left.isEmpty()) days - today else days + (today to current.copy(drinks = left)))
    }

    /** Il nuovo obiettivo vale da oggi: i giorni passati restano com'erano. */
    fun withSettings(
        goal: Int = this.goal,
        glassMl: Int = this.glassMl,
        goalInMl: Boolean = this.goalInMl,
        targetMl: Int = this.targetMl,
    ): Tracker {
        val next = copy(
            goal = goal.coerceIn(1, 30),
            glassMl = glassMl.coerceIn(50, 1000),
            goalInMl = goalInMl,
            targetMl = targetMl.coerceIn(100, 8000),
        )
        val current = days[today] ?: return next
        return next.copy(days = days + (today to current.copy(goalMl = next.goalMl)))
    }

    /** Giorni di fila con l'obiettivo raggiunto. Oggi, se non è ancora fatto, non la interrompe. */
    fun streak(): Int {
        var day = if (days[today]?.reached == true) today else today - 1
        var count = 0
        while (days[day]?.reached == true) {
            count++
            day--
        }
        return count
    }

    fun bestStreak(): Int {
        var best = 0
        var run = 0
        var previous = Long.MIN_VALUE
        for (d in days.values.filter { it.reached }.map { it.day }.sorted()) {
            run = if (d == previous + 1) run + 1 else 1
            previous = d
            best = maxOf(best, run)
        }
        return best
    }

    /** Una riga per giorno: `giorno|obiettivo|ml@minuto@recipiente,ml@minuto`. */
    fun encodeHistory(): String = days.values.sortedBy { it.day }.joinToString("\n") { d ->
        "${d.day}|${d.goalMl}|" + d.drinks.joinToString(",") {
            "${it.ml}@${it.minute}" + if (it.container.isEmpty()) "" else "@${it.container}"
        }
    }

    companion object {
        fun decodeHistory(text: String): Map<Long, Day> = text.lineSequence().mapNotNull { line ->
            val parts = line.split('|')
            if (parts.size != 3) return@mapNotNull null
            val day = parts[0].toLongOrNull() ?: return@mapNotNull null
            val goal = parts[1].toIntOrNull() ?: return@mapNotNull null
            val drinks = parts[2].split(',').mapNotNull { entry ->
                val fields = entry.split('@')
                val ml = fields[0].toIntOrNull() ?: return@mapNotNull null
                Drink(ml, fields.getOrNull(1)?.toIntOrNull() ?: 0, fields.getOrNull(2).orEmpty())
            }
            day to Day(day, goal, drinks)
        }.toMap()
    }
}
