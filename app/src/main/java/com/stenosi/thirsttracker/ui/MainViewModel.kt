package com.stenosi.thirsttracker.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.data.Updater
import com.stenosi.thirsttracker.domain.AppPreferences
import com.stenosi.thirsttracker.domain.Backup
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.system.Reminders
import com.stenosi.thirsttracker.water.Fluidity
import com.stenosi.thirsttracker.domain.Tracker
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

/** [message] è un testo da tradurre a schermo, con [detail] come argomento. */
data class UpdateStatus(
    val version: String,
    val message: Int? = null,
    val detail: String = "",
    val busy: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = DrinkRepository(application)

    val tracker = repository.tracker.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(ml: Int, container: Container? = null) {
        val now = Calendar.getInstance()
        val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        update { it.add(ml, minute, container) }
    }

    fun undo() = update { it.undo() }
    private val phoneSaving = MutableStateFlow(false)
    private val episode = application.getSharedPreferences("saver", Context.MODE_PRIVATE)
    private val chosenNow = MutableStateFlow(episode.getBoolean("chosen", false))

    val preferences = combine(repository.preferences, phoneSaving, chosenNow) { saved, saving, chosen ->
        saved.inEffect(saving, chosen)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Uscendo dal risparmio energetico la scelta a mano decade: alla prossima volta torna Risparmio. */
    fun setPhoneSaving(saving: Boolean) {
        phoneSaving.value = saving
        if (!saving && chosenNow.value) setChosen(false)
    }

    private fun setChosen(value: Boolean) {
        chosenNow.value = value
        episode.edit().putBoolean("chosen", value).apply()
    }

    fun chooseFluidity(fluidity: Fluidity) {
        setChosen(true)
        configure { it.copy(fluidity = fluidity) }
    }

    fun goalGlasses(value: Int) = update { it.withSettings(goal = value) }
    fun goalMillilitres(value: Int) = update { it.withSettings(targetMl = value) }
    fun goalInMillilitres(value: Boolean) = update { it.withSettings(goalInMl = value) }
    fun glassSize(value: Int) = update { it.withSettings(glassMl = value) }

    fun configure(change: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            repository.configure(change)
            Reminders.schedule(getApplication(), repository.preferences.first().reminderHours)
        }
    }

    private val updater = Updater(application)
    private val updateState = MutableStateFlow(UpdateStatus(updater.installedVersion()))
    val update = updateState.asStateFlow()
    private var downloaded: File? = null

    /** Cerca, scarica e installa l'ultima versione. */
    fun checkForUpdate() {
        if (updateState.value.busy) return
        viewModelScope.launch {
            try {
                val apk = downloaded ?: run {
                    show(R.string.checking, busy = true)
                    val release = updater.check()
                    if (release == null) {
                        show(R.string.up_to_date)
                        return@launch
                    }
                    updater.download(release) { done ->
                        show(R.string.downloading, "${release.version}: ${(done * 100).toInt()}%", busy = true)
                    }.also { downloaded = it }
                }
                show(if (updater.install(apk)) R.string.confirm_install else R.string.allow_install)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                downloaded = null
                show(R.string.update_failed)
            }
        }
    }

    private fun show(message: Int, detail: String = "", busy: Boolean = false) {
        updateState.value = updateState.value.copy(message = message, detail = detail, busy = busy)
    }

    private val dataState = MutableStateFlow<Int?>(null)

    /** L'esito dell'ultima esportazione o importazione. */
    val dataMessage = dataState.asStateFlow()

    fun exportData(uri: Uri) = file(R.string.data_exported) {
        val text = Backup.encode(repository.tracker.first())
        val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
        checkNotNull(stream).use { it.write(text.toByteArray()) }
    }

    fun importData(uri: Uri) = file(R.string.data_imported) {
        val stream = getApplication<Application>().contentResolver.openInputStream(uri)
        val text = checkNotNull(stream).use { it.reader().readText() }
        var understood = false
        repository.update { current ->
            Backup.restore(current, text)?.also { understood = true } ?: current
        }
        check(understood)
    }

    private fun file(done: Int, work: suspend () -> Unit) {
        viewModelScope.launch {
            dataState.value = try {
                withContext(Dispatchers.IO) { work() }
                done
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                R.string.data_failed
            }
        }
    }

    /** Rilegge il giorno quando l'app torna in primo piano. */
    fun refresh() = update { it }

    private fun update(change: (Tracker) -> Tracker) {
        viewModelScope.launch { repository.update(change) }
    }
}
