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
) {
    /** In risparmio i recipienti 3D si spengono da soli. */
    val show3d get() = containers3d && fluidity != Fluidity.SAVER

    /**
     * Le preferenze in vigore. Col telefono in risparmio energetico l'app entra in Risparmio,
     * a meno che in questa sessione non si sia scelta un'altra fluidità.
     */
    fun inEffect(phoneSaving: Boolean, chosenNow: Boolean) =
        if (phoneSaving && !chosenNow) copy(fluidity = Fluidity.SAVER) else this
}
