package com.stenosi.thirsttracker.domain

import com.stenosi.thirsttracker.water.Fluidity
import com.stenosi.thirsttracker.water.ViewMode

/** Come si comporta l'app. [reminderHours] a 0 vuol dire niente promemoria. */
data class AppPreferences(
    val view: ViewMode = ViewMode.AUTO,
    val motion: Boolean = true,
    val haptics: Boolean = true,
    val autoHide: Boolean = true,
    val reminderHours: Int = 0,
    val fluidity: Fluidity = Fluidity.BALANCED,
    val containers3d: Boolean = true,
    val units: UnitSystem = UnitSystem.METRIC,
) {
    /** In risparmio i recipienti 3D si spengono da soli. */
    val show3d get() = containers3d && fluidity != Fluidity.SAVER

    /**
     * Le preferenze in vigore. Col telefono in risparmio energetico l'app è in Risparmio,
     * finché in quell'occasione non si sceglie a mano un'altra fluidità ([chosenNow]).
     * In Risparmio i sensori di movimento restano spenti e l'acqua è come a telefono dritto e fermo.
     */
    fun inEffect(phoneSaving: Boolean, chosenNow: Boolean): AppPreferences {
        val current = if (phoneSaving && !chosenNow) copy(fluidity = Fluidity.SAVER) else this
        return if (current.fluidity == Fluidity.SAVER) current.copy(motion = false, view = ViewMode.UPRIGHT) else current
    }
}
