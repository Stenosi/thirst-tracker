package com.stenosi.thirsttracker.ui

import android.Manifest
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.domain.AppPreferences
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.domain.Tracker
import com.stenosi.thirsttracker.system.DrinkWidget
import com.stenosi.thirsttracker.system.WaterWallpaper
import com.stenosi.thirsttracker.water.Fluidity
import com.stenosi.thirsttracker.water.ViewMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Composable
private fun Confirm(label: String, onClick: () -> Unit) {
    FillButton(onClick, Modifier.fillMaxWidth().padding(top = 18.dp).height(56.dp), selected = true) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** Opzioni: ogni modifica si salva subito. */
@Composable
fun SettingsSheet(
    tracker: Tracker,
    preferences: AppPreferences,
    update: UpdateStatus,
    viewModel: MainViewModel,
    onClosing: () -> Unit,
    onClosed: () -> Unit,
) {
    // Copie locali: tenendo premuto + il numero non deve aspettare il salvataggio.
    var glasses by remember { mutableIntStateOf(tracker.goal) }
    var millilitres by remember { mutableIntStateOf(tracker.targetMl) }
    var inMl by remember { mutableStateOf(tracker.goalInMl) }
    val context = LocalContext.current
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Sheet("Opzioni", onClosing, onClosed) {
        Card("Obiettivo del giorno") {
            Segmented(listOf("Bicchieri", "Millilitri"), if (inMl) 1 else 0) {
                inMl = it == 1
                viewModel.goalInMillilitres(inMl)
            }
            if (inMl) {
                fun set(value: Int) {
                    millilitres = value.coerceIn(100, 8000)
                    viewModel.goalMillilitres(millilitres)
                }
                Stepper("$millilitres ml", { set((millilitres - 1) / 100 * 100) }, { set(millilitres / 100 * 100 + 100) })
            } else {
                fun set(value: Int) {
                    glasses = value.coerceIn(1, 30)
                    viewModel.goalGlasses(glasses)
                }
                Stepper("$glasses bicchieri", { set(glasses - 1) }, { set(glasses + 1) })
                Text(
                    "Con bicchieri da ${tracker.glassMl} ml: ${liters(glasses * tracker.glassMl)} al giorno",
                    color = Soft, fontSize = 12.sp,
                )
            }
        }

        Card("Visualizzazione") {
            Segmented(listOf("Automatica", "In piedi", "Sul tavolo"), preferences.view.ordinal) { index ->
                viewModel.configure { it.copy(view = ViewMode.entries[index]) }
            }
            Toggle("Movimento", preferences.motion, "Accelerometro e giroscopio") { on ->
                viewModel.configure { it.copy(motion = on) }
            }
            Toggle("Nascondi i comandi", preferences.autoHide, "Dopo qualche secondo resta solo l'acqua") { on ->
                viewModel.configure { it.copy(autoHide = on) }
            }
        }

        Card("Fluidità") {
            val screenHz = LocalView.current.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
            Segmented(listOf("Risparmio", "Bilanciata", "Massima"), preferences.fluidity.ordinal) { index ->
                viewModel.chooseFluidity(Fluidity.entries[index])
            }
            Text(
                when (preferences.fluidity) {
                    Fluidity.SAVER -> "30 fotogrammi al secondo: il consumo più basso."
                    Fluidity.BALANCED -> "60 fotogrammi al secondo."
                    Fluidity.MAX -> if (screenHz > 61f) {
                        "${screenHz.roundToInt()} fotogrammi al secondo, come il tuo schermo. Consuma di più."
                    } else {
                        "Il tuo schermo arriva a 60: non cambia nulla rispetto a Bilanciata."
                    }
                },
                color = Soft, fontSize = 12.sp,
            )
        }

        Card("Recipienti") {
            val saver = preferences.fluidity == Fluidity.SAVER
            Toggle(
                "Recipienti 3D", preferences.show3d,
                if (saver) "Spenti con la fluidità Risparmio" else "Bicchiere e bottiglie veri; spenti mostra le icone",
            ) { on ->
                if (!saver) viewModel.configure { it.copy(containers3d = on) }
            }
        }

        Card("Sensazioni") {
            Toggle("Vibrazione", preferences.haptics, "Ai tocchi e quando l'onda sbatte") { on ->
                viewModel.configure { it.copy(haptics = on) }
            }
        }

        Card("Promemoria") {
            val hours = listOf(0, 1, 2, 3)
            val selected = hours.indexOf(preferences.reminderHours).coerceAtLeast(0)
            Segmented(listOf("No", "1 ora", "2 ore", "3 ore"), selected) { i ->
                if (i > 0 && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                viewModel.configure { it.copy(reminderHours = hours[i]) }
            }
            Text("Tra le 9 e le 22, finché non raggiungi l'obiettivo.", color = Soft, fontSize = 12.sp)
        }

        Card("Fuori dall'app") {
            FillButton(
                {
                    context.startActivity(
                        Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            ComponentName(context, WaterWallpaper::class.java),
                        ),
                    )
                },
                Modifier.fillMaxWidth().height(46.dp),
            ) { Text("Usa l'acqua come sfondo", color = Color.White) }
            val widgets = AppWidgetManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= 26 && widgets.isRequestPinAppWidgetSupported) {
                FillButton(
                    { widgets.requestPinAppWidget(ComponentName(context, DrinkWidget::class.java), null, null) },
                    Modifier.fillMaxWidth().height(46.dp),
                ) { Text("Aggiungi il widget alla Home", color = Color.White) }
            }
        }

        Card(update.message ?: "Versione ${update.version}") {
            FillButton(viewModel::checkForUpdate, Modifier.fillMaxWidth().height(46.dp), enabled = !update.busy) {
                Text("Cerca aggiornamenti", color = Color.White)
            }
        }
    }
}

private val quarters = listOf("¼", "½", "¾", "Tutta")

/** "Cosa hai bevuto?": un bicchiere, oppure una bottiglia intera o a quarti. */
@Composable
fun AddSheet(
    tracker: Tracker,
    show3d: Boolean,
    onGlassSize: (Int) -> Unit,
    onClosing: () -> Unit,
    onClosed: () -> Unit,
    onAdd: (Int, Container) -> Unit,
) {
    var tab by remember { mutableIntStateOf(1) }
    var glass by remember { mutableIntStateOf(tracker.glassMl) }
    var bottle by remember { mutableStateOf(tracker.lastBottle()) }
    var quarter by remember { mutableIntStateOf(2) }

    Sheet("Cosa hai bevuto?", onClosing, onClosed) { close ->
        Spacer(Modifier.height(8.dp))
        Segmented(listOf("Bicchiere", "Bottiglia"), tab) { tab = it }
        if (tab == 0) {
            Card("Quanto tiene il tuo bicchiere") {
                if (show3d) {
                    ContainerImage(
                        Container.GLASS, 1f, 110.dp, 110.dp, GlassLook,
                        Modifier.align(Alignment.CenterHorizontally),
                    )
                } else {
                    Image(
                        painterResource(R.drawable.ic_glass), contentDescription = null,
                        modifier = Modifier.size(56.dp).align(Alignment.CenterHorizontally),
                    )
                }
                fun set(value: Int) {
                    glass = value.coerceIn(50, 1000)
                    onGlassSize(glass)
                }
                Stepper("$glass ml", { set(glass - 10) }, { set(glass + 10) })
            }
            Confirm("Aggiungi un bicchiere") {
                onAdd(glass, Container.GLASS)
                close()
            }
        } else {
            Card("Quale bottiglia") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Container.bottles.forEach { b ->
                        val name = if (b.ml < 1000) "${b.ml} ml" else liters(b.ml)
                        FillButton(
                            { bottle = b }, Modifier.weight(1f).height(if (show3d) 156.dp else 44.dp),
                            shape = RoundedCornerShape(18.dp), selected = b == bottle,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                if (show3d) {
                                    // Nella bottiglia scelta resta quello che non hai bevuto.
                                    val left = if (b == bottle) 1f - quarter / 4f else 1f
                                    ContainerImage(b, left, 64.dp, 128.dp, PanelBottleLook)
                                }
                                Text(name, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
            Card("Quanta ne hai bevuta") {
                Slider(
                    value = quarter.toFloat(),
                    onValueChange = { quarter = it.roundToInt() },
                    valueRange = 1f..4f,
                    // Il cursore si ferma solo sui quarti.
                    steps = 2,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White, activeTrackColor = Aqua, inactiveTrackColor = Color(0x40FFFFFF),
                    ),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    quarters.forEachIndexed { i, name ->
                        Text(
                            name, color = if (i + 1 == quarter) Color.White else Soft, fontSize = 14.sp,
                            fontWeight = if (i + 1 == quarter) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
            val ml = bottle.ml * quarter / 4
            Confirm("Aggiungi $ml ml") {
                onAdd(ml, bottle)
                close()
            }
        }
    }
}

@Composable
fun HistorySheet(tracker: Tracker, onClosing: () -> Unit, onClosed: () -> Unit) {
    val date = remember { dayFormat("EEE d MMM") }
    val month = remember { dayFormat("MMMM yyyy") }
    Sheet("Il tuo storico", onClosing, onClosed) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("${tracker.streak()}", "giorni di fila", Modifier.weight(1f))
            Stat("${tracker.bestStreak()}", "record", Modifier.weight(1f))
            Stat("${tracker.days.values.count { it.reached }}", "obiettivi", Modifier.weight(1f))
        }
        Card(month(tracker.today)) { MonthCalendar(tracker) }
        val past = tracker.days.values.sortedByDescending { it.day }
        Card("Giorno per giorno") {
            if (past.isEmpty()) Text("Ancora niente: il primo bicchiere comparirà qui.", color = Soft)
            past.take(90).forEach {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(date(it.day), color = Color.White)
                    Text(
                        "${it.totalMl} / ${it.goalMl} ml" + if (it.reached) "  ✓" else "",
                        color = if (it.reached) Color(0xFF9FF5D0) else Soft,
                    )
                }
            }
        }
    }
}

/** Il mese in corso: cerchio pieno se l'obiettivo è raggiunto, velato in proporzione se no. */
@Composable
private fun MonthCalendar(tracker: Tracker) {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    calendar.timeInMillis = tracker.today * 86_400_000L
    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
    val length = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val first = tracker.today - dayOfMonth + 1
    calendar.timeInMillis = first * 86_400_000L
    // Le settimane cominciano di lunedì.
    val lead = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7

    Row(Modifier.fillMaxWidth()) {
        listOf("L", "M", "M", "G", "V", "S", "D").forEach {
            Text(it, color = Soft, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
    }
    for (week in 0 until (lead + length + 6) / 7) {
        Row(Modifier.fillMaxWidth()) {
            for (weekday in 0 until 7) {
                val number = week * 7 + weekday - lead + 1
                Box(Modifier.weight(1f).aspectRatio(1f).padding(2.dp), contentAlignment = Alignment.Center) {
                    if (number in 1..length) {
                        val entry = tracker.days[first + number - 1]
                        val done = if (entry == null) 0f else entry.totalMl.toFloat() / entry.goalMl
                        val fill = when {
                            done >= 1f -> Color(0xFF2FB6F0)
                            done > 0f -> Color(0xFF2FB6F0).copy(alpha = 0.15f + done * 0.4f)
                            else -> Color.Transparent
                        }
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(fill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "$number", fontSize = 13.sp,
                                color = if (number > dayOfMonth) Color(0x66FFFFFF) else Color.White,
                                fontWeight = if (number == dayOfMonth) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(Color.White.copy(alpha = 0.10f)).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Light)
        Text(label, color = Soft, fontSize = 12.sp)
    }
}

private fun dayFormat(pattern: String): (Long) -> String {
    val format = SimpleDateFormat(pattern, Locale.ITALY)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return { day -> format.format(Date(day * 86_400_000L)) }
}

fun liters(ml: Int): String =
    String.format(Locale.ITALY, "%.2f", ml / 1000f).trimEnd('0').trimEnd(',') + " L"
