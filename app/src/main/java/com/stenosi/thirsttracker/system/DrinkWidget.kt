package com.stenosi.thirsttracker.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Widget sulla Home: quanto si è bevuto oggi, nei recipienti. Toccandolo si apre l'app. */
class DrinkWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context)

    /** Ridimensionandolo cambiano i recipienti che ci stanno. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        draw(context)

    /** Tiene sveglio il processo finché le immagini non sono pronte. */
    private fun draw(context: Context) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                paint(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        /** Ridisegna i widget presenti, se ce ne sono. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            CoroutineScope(Dispatchers.IO).launch { paint(app) }
        }

        private suspend fun paint(app: Context) {
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, DrinkWidget::class.java))
            if (ids.isEmpty()) return
            val repository = DrinkRepository(app)
            val tracker = repository.tracker.first()
            val units = repository.preferences.first().units
            val open = PendingIntent.getActivity(
                app, 0, Intent(app, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            for (id in ids) {
                val views = WidgetPainter.views(app, manager, id, tracker, units)
                views.setOnClickPendingIntent(R.id.widget_root, open)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
