package com.stenosi.thirsttracker.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.domain.DayLog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DrinkRepository(application)

    val log = repository.log.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add() = update { it.add() }
    fun undo() = update { it.undo() }
    fun settings(goal: Int, glassMl: Int) = update { it.withSettings(goal, glassMl) }

    /** Rilegge il giorno quando l'app torna in primo piano. */
    fun refresh() = update { it }

    private fun update(change: (DayLog) -> DayLog) {
        viewModelScope.launch { repository.update(change) }
    }
}
