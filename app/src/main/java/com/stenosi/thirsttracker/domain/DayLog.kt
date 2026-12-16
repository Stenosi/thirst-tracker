package com.stenosi.thirsttracker.domain

/** Cosa si è bevuto in un giorno. [day] è il giorno locale (epoch day). */
data class DayLog(
    val day: Long,
    val glasses: Int = 0,
    val goal: Int = 8,
    val glassMl: Int = 250,
) {
    val totalMl get() = glasses * glassMl
    val reached get() = glasses >= goal

    /** Al cambio di giorno si riparte da zero, mantenendo le impostazioni. */
    fun on(today: Long) = if (today == day) this else copy(day = today, glasses = 0)

    fun add() = copy(glasses = (glasses + 1).coerceAtMost(MAX_GLASSES))
    fun undo() = copy(glasses = (glasses - 1).coerceAtLeast(0))

    fun withSettings(goal: Int, glassMl: Int) =
        copy(goal = goal.coerceIn(1, 30), glassMl = glassMl.coerceIn(50, 1000))

    private companion object {
        const val MAX_GLASSES = 99
    }
}
