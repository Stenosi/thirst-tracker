package com.stenosi.thirsttracker.system

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.ui.MainActivity
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Widget sulla Home: quanto si è bevuto oggi e un tasto per aggiungere un bicchiere. */
class DrinkWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refresh(context)

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ADD) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val now = Calendar.getInstance()
                val minute = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
                DrinkRepository(context.applicationContext).update { it.add(it.glassMl, minute) }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ADD = "com.stenosi.thirsttracker.ADD_GLASS"

        /** Ridisegna i widget presenti, se ce ne sono. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app) ?: return
            val ids = manager.getAppWidgetIds(ComponentName(app, DrinkWidget::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                val tracker = DrinkRepository(app).tracker.first()
                val views = RemoteViews(app.packageName, R.layout.widget)
                views.setTextViewText(R.id.widget_amount, "${tracker.todayMl} ml")
                views.setTextViewText(R.id.widget_goal, "di ${tracker.goalMl} ml")
                views.setProgressBar(R.id.widget_progress, tracker.goalMl, tracker.todayMl, false)
                views.setTextViewText(R.id.widget_add, "+ ${tracker.glassMl}")
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                views.setOnClickPendingIntent(
                    R.id.widget_add,
                    PendingIntent.getBroadcast(app, 1, Intent(app, DrinkWidget::class.java).setAction(ADD), flags),
                )
                views.setOnClickPendingIntent(
                    R.id.widget_root,
                    PendingIntent.getActivity(app, 0, Intent(app, MainActivity::class.java), flags),
                )
                manager.updateAppWidget(ids, views)
            }
        }
    }
}
