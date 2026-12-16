package com.stenosi.thirsttracker.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stenosi.thirsttracker.domain.Day
import com.stenosi.thirsttracker.domain.Drink
import com.stenosi.thirsttracker.domain.Tracker
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("drinks")

class DrinkRepository(private val context: Context) {
    private val historyKey = stringPreferencesKey("history")
    private val goalKey = intPreferencesKey("goal")
    private val glassMlKey = intPreferencesKey("glass_ml")

    // Chiavi della 0.1.1, che salvava solo il conteggio del giorno.
    private val oldDayKey = longPreferencesKey("day")
    private val oldGlassesKey = intPreferencesKey("glasses")

    val tracker: Flow<Tracker> = context.store.data.map { read(it) }

    suspend fun update(change: (Tracker) -> Tracker) {
        context.store.edit { prefs ->
            val next = change(read(prefs))
            prefs[historyKey] = next.encodeHistory()
            prefs[goalKey] = next.goal
            prefs[glassMlKey] = next.glassMl
            prefs.remove(oldDayKey)
            prefs.remove(oldGlassesKey)
        }
    }

    private fun read(prefs: Preferences): Tracker {
        val goal = prefs[goalKey] ?: 8
        val glassMl = prefs[glassMlKey] ?: 250
        val history = prefs[historyKey]?.let { Tracker.decodeHistory(it) } ?: run {
            val day = prefs[oldDayKey]
            val glasses = prefs[oldGlassesKey] ?: 0
            if (day == null || glasses <= 0) {
                emptyMap()
            } else {
                mapOf(day to Day(day, goal * glassMl, List(glasses) { Drink(glassMl, 0) }))
            }
        }
        return Tracker(today(), goal, glassMl, history)
    }

    private fun today(): Long {
        val now = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        return utc.timeInMillis / 86_400_000L
    }
}
