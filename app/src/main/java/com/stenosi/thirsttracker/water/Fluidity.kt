package com.stenosi.thirsttracker.water

/** Quanti fotogrammi al secondo: meno consumo, l'equilibrio, o tutto quello che dà lo schermo. */
enum class Fluidity {
    SAVER, BALANCED, MAX;

    /** Fotogrammi al secondo su uno schermo che arriva a [screenHz]. */
    fun framesPerSecond(screenHz: Float, powerSave: Boolean = false): Int = when {
        powerSave || this == SAVER -> 30
        this == BALANCED -> 60
        else -> screenHz.toInt().coerceIn(60, 165)
    }
}
