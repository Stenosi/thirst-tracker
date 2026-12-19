package com.stenosi.thirsttracker.data

import android.content.Context
import android.content.res.Resources
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.stenosi.thirsttracker.domain.AppPreferences
import com.stenosi.thirsttracker.domain.Day
import com.stenosi.thirsttracker.domain.Drink
import com.stenosi.thirsttracker.domain.Tracker
import com.stenosi.thirsttracker.domain.UnitSystem
import com.stenosi.thirsttracker.system.DrinkWidget
import com.stenosi.thirsttracker.water.Fluidity
import com.stenosi.thirsttracker.water.ViewMode
import java.util.Calendar
import java.util.TimeZone
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("drinks")

class DrinkRepository(private val context: Context) {
    private val historyKey = stringPreferencesKey("history")
    private val goalKey = intPreferencesKey("goal")
    private val glassMlKey = intPreferencesKey("glass_ml")
    private val goalInMlKey = booleanPreferencesKey("goal_in_ml")
    private val targetMlKey = intPreferencesKey("target_ml")
    private val viewKey = stringPreferencesKey("view")
    private val motionKey = booleanPreferencesKey("motion")
    private val hapticsKey = booleanPreferencesKey("haptics")
    private val autoHideKey = booleanPreferencesKey("auto_hide")
    private val reminderKey = intPreferencesKey("reminder_hours")
    private val fluidityKey = stringPreferencesKey("fluidity")
    private val containersKey = booleanPreferencesKey("containers_3d")
    private val unitsKey = stringPreferencesKey("units")

    // Chiavi della 0.1.1, che salvava solo il conteggio del giorno.
    private val oldDayKey = longPreferencesKey("day")
    private val oldGlassesKey = intPreferencesKey("glasses")

    val tracker: Flow<Tracker> = context.store.data.map { read(it) }

    val preferences: Flow<AppPreferences> = context.store.data.map { readPreferences(it) }

    suspend fun configure(change: (AppPreferences) -> AppPreferences) {
        context.store.edit { prefs ->
            val next = change(readPreferences(prefs))
            prefs[viewKey] = next.view.name
            prefs[motionKey] = next.motion
            prefs[hapticsKey] = next.haptics
            prefs[autoHideKey] = next.autoHide
            prefs[reminderKey] = next.reminderHours
            prefs[fluidityKey] = next.fluidity.name
            prefs[containersKey] = next.containers3d
            prefs[unitsKey] = next.units.name
        }
        DrinkWidget.refresh(context)
    }

    private fun readPreferences(prefs: Preferences) = AppPreferences(
        view = ViewMode.entries.firstOrNull { it.name == prefs[viewKey] } ?: ViewMode.AUTO,
        motion = prefs[motionKey] ?: true,
        haptics = prefs[hapticsKey] ?: true,
        autoHide = prefs[autoHideKey] ?: true,
        reminderHours = prefs[reminderKey] ?: 0,
        fluidity = Fluidity.entries.firstOrNull { it.name == prefs[fluidityKey] } ?: Fluidity.BALANCED,
        containers3d = prefs[containersKey] ?: true,
        units = UnitSystem.entries.firstOrNull { it.name == prefs[unitsKey] }
            ?: UnitSystem.forCountry(Resources.getSystem().configuration.locales[0].country),
    )

    suspend fun update(change: (Tracker) -> Tracker) {
        context.store.edit { prefs ->
            val next = change(read(prefs))
            prefs[historyKey] = next.encodeHistory()
            prefs[goalKey] = next.goal
            prefs[glassMlKey] = next.glassMl
            prefs[goalInMlKey] = next.goalInMl
            prefs[targetMlKey] = next.targetMl
            prefs.remove(oldDayKey)
            prefs.remove(oldGlassesKey)
        }
        DrinkWidget.refresh(context)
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
        return Tracker(
            today(), goal, glassMl, history,
            goalInMl = prefs[goalInMlKey] ?: false,
            targetMl = prefs[targetMlKey] ?: 2000,
        )
    }

    private fun today(): Long {
        val now = Calendar.getInstance()
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.clear()
        utc.set(now.get(Calendar.YEAR), now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH))
        return utc.timeInMillis / 86_400_000L
    }
}
