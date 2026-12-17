package com.stenosi.thirsttracker.water

/** Quanti fotogrammi al secondo: meno consumo, l'equilibrio, o tutto quello che dà lo schermo. */
enum class Fluidity {
    SAVER, BALANCED, MAX;

    /** Fotogrammi al secondo su uno schermo che arriva a [screenHz]. */
    fun framesPerSecond(screenHz: Float): Int = when (this) {
        SAVER -> 30
        BALANCED -> 60
        MAX -> screenHz.toInt().coerceIn(60, 165)
    }
}
