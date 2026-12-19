package com.stenosi.thirsttracker.system

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * La lingua scelta nell'app. "" vuol dire quella del telefono; se non è tra quelle
 * tradotte si vede l'inglese. Sta nelle SharedPreferences perché serve subito,
 * prima ancora di disegnare la prima schermata.
 */
object Language {
    val choices = listOf("", "it", "en")

    private fun store(context: Context) = context.getSharedPreferences("language", Context.MODE_PRIVATE)

    fun chosen(context: Context): String = store(context).getString("tag", "").orEmpty()

    fun choose(context: Context, tag: String) = store(context).edit().putString("tag", tag).apply()

    /** Un contesto che legge testi, numeri e date nella lingua scelta. */
    fun wrap(context: Context): Context {
        val tag = chosen(context)
        if (tag.isEmpty()) return context
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(configuration)
    }

    fun locale(context: Context): Locale = wrap(context).resources.configuration.locales[0]
}
