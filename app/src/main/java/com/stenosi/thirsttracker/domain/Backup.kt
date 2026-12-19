package com.stenosi.thirsttracker.domain

/** Il file di esportazione: impostazioni dell'obiettivo e storico, in testo leggibile. */
object Backup {
    private const val HEADER = "thirsttracker-backup 1"

    fun encode(tracker: Tracker): String = buildString {
        appendLine(HEADER)
        appendLine("settings|${tracker.goal}|${tracker.glassMl}|${tracker.goalInMl}|${tracker.targetMl}")
        append(tracker.encodeHistory())
    }

    /**
     * Unisce il file allo storico attuale: nei giorni presenti in entrambi vale il file.
     * Restituisce null se il testo non è un nostro file.
     */
    fun restore(current: Tracker, text: String): Tracker? {
        val lines = text.lines()
        if (lines.firstOrNull()?.trim() != HEADER) return null
        val settings = lines.getOrNull(1)?.trim()?.split('|') ?: return null
        if (settings.size != 5 || settings[0] != "settings") return null
        val days = Tracker.decodeHistory(lines.drop(2).joinToString("\n") { it.trim() })
        return current.copy(days = current.days + days).withSettings(
            goal = settings[1].toIntOrNull() ?: current.goal,
            glassMl = settings[2].toIntOrNull() ?: current.glassMl,
            goalInMl = settings[3].toBoolean(),
            targetMl = settings[4].toIntOrNull() ?: current.targetMl,
        )
    }
}
