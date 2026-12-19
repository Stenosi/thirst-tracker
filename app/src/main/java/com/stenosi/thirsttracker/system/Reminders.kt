package com.stenosi.thirsttracker.system

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.data.DrinkRepository
import com.stenosi.thirsttracker.domain.UnitSystem
import com.stenosi.thirsttracker.ui.MainActivity
import java.util.Calendar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Promemoria gentili: ogni tante ore, di giorno, e solo se l'obiettivo non è raggiunto.
 * Sveglie "approssimative": Android le raggruppa e non consumano batteria.
 */
object Reminders {
    private const val CHANNEL = "reminders"

    fun schedule(context: Context, hours: Int) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context, 2, Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        alarms.cancel(intent)
        if (hours <= 0) return
        val interval = hours * AlarmManager.INTERVAL_HOUR
        alarms.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + interval, interval, intent,
        )
    }

    fun show(context: Context, drunk: Int, goal: Int, units: UnitSystem) {
        val texts = Language.wrap(context)
        val locale = Language.locale(context)
        if (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) !in 9..21) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, texts.getString(R.string.reminders), NotificationManager.IMPORTANCE_DEFAULT),
            )
            Notification.Builder(context, CHANNEL)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(context)
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        manager.notify(
            1,
            builder.setSmallIcon(R.drawable.ic_stat_drop)
                .setContentTitle(texts.getString(R.string.notification_title))
                .setContentText(
                    texts.getString(R.string.notification_text, units.amount(drunk, locale), units.amount(goal, locale)),
                )
                .setContentIntent(open)
                .setAutoCancel(true)
                .build(),
        )
    }
}

/** Fa scattare il promemoria e lo rimette in calendario dopo il riavvio del telefono. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repository = DrinkRepository(app)
                if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
                    Reminders.schedule(app, repository.preferences.first().reminderHours)
                } else {
                    val tracker = repository.tracker.first()
                    if (!tracker.reached) Reminders.show(app, tracker.todayMl, tracker.goalMl, repository.preferences.first().units)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
