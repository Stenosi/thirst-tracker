package com.stenosi.thirsttracker.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stenosi.thirsttracker.domain.DayLog
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("drinks")

class DrinkRepository(private val context: Context) {
    private val dayKey = longPreferencesKey("day")
    private val glassesKey = intPreferencesKey("glasses")
    private val goalKey = intPreferencesKey("goal")
    private val glassMlKey = intPreferencesKey("glass_ml")

    val log: Flow<DayLog> = context.store.data.map { read(it) }

    /** Applica [change] al registro di oggi. */
    suspend fun update(change: (DayLog) -> DayLog) {
        context.store.edit { prefs ->
            val next = change(read(prefs))
            prefs[dayKey] = next.day
            prefs[glassesKey] = next.glasses
            prefs[goalKey] = next.goal
            prefs[glassMlKey] = next.glassMl
        }
    }

    private fun read(prefs: Preferences) = DayLog(
        day = prefs[dayKey] ?: today(),
        glasses = prefs[glassesKey] ?: 0,
        goal = prefs[goalKey] ?: 8,
        glassMl = prefs[glassMlKey] ?: 250,
    ).on(today())

    private fun today(): Long {
        val now = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        return utc.timeInMillis / 86_400_000L
    }
}
