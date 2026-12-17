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
)
