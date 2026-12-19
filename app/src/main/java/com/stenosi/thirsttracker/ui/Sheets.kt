package com.stenosi.thirsttracker.ui

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.domain.AppPreferences
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.domain.Day
import com.stenosi.thirsttracker.domain.UnitSystem
import com.stenosi.thirsttracker.system.Language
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
    val units = preferences.units
    val locale = LocalConfiguration.current.locales[0]
    val data by viewModel.dataMessage.collectAsStateWithLifecycle()
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.exportData(uri)
    }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importData(uri)
    }
    val context = LocalContext.current
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    Sheet(stringResource(R.string.options), onClosing, onClosed) {
        Card(stringResource(R.string.daily_goal)) {
            Segmented(listOf(stringResource(R.string.glasses), stringResource(R.string.volume)), if (inMl) 1 else 0) {
                inMl = it == 1
                viewModel.goalInMillilitres(inMl)
            }
            if (inMl) {
                fun set(value: Int) {
                    millilitres = value.coerceIn(100, 8000)
                    viewModel.goalMillilitres(millilitres)
                }
                Stepper(
                    units.amount(millilitres, locale),
                    { set(units.stepGoal(millilitres, -1)) }, { set(units.stepGoal(millilitres, 1)) },
                )
            } else {
                fun set(value: Int) {
                    glasses = value.coerceIn(1, 30)
                    viewModel.goalGlasses(glasses)
                }
                Stepper(
                    pluralStringResource(R.plurals.glass_count, glasses, glasses),
                    { set(glasses - 1) }, { set(glasses + 1) },
                )
                Text(
                    stringResource(
                        R.string.glasses_per_day,
                        units.amount(tracker.glassMl, locale), units.size(glasses * tracker.glassMl, locale),
                    ),
                    color = Soft, fontSize = 12.sp,
                )
            }
        }

        Card(stringResource(R.string.units)) {
            Segmented(
                listOf(R.string.units_metric, R.string.units_us, R.string.units_uk).map { stringResource(it) },
                units.ordinal,
            ) { index -> viewModel.configure { it.copy(units = UnitSystem.entries[index]) } }
        }

        Card(stringResource(R.string.language)) {
            Segmented(
                listOf(stringResource(R.string.language_system), "Italiano", "English"),
                Language.choices.indexOf(Language.chosen(context)).coerceAtLeast(0),
            ) { index ->
                Language.choose(context, Language.choices[index])
                DrinkWidget.refresh(context)
                (context as? Activity)?.recreate()
            }
        }

        Card(stringResource(R.string.display)) {
            val saving = preferences.fluidity == Fluidity.SAVER
            if (saving) Text(stringResource(R.string.display_saver), color = Soft, fontSize = 12.sp)
            Segmented(listOf(R.string.view_auto, R.string.view_upright, R.string.view_flat).map { stringResource(it) }, preferences.view.ordinal) { index ->
                if (!saving) viewModel.configure { it.copy(view = ViewMode.entries[index]) }
            }
            Toggle(stringResource(R.string.motion), preferences.motion, stringResource(R.string.motion_detail)) { on ->
                if (!saving) viewModel.configure { it.copy(motion = on) }
            }
            Toggle(stringResource(R.string.auto_hide), preferences.autoHide, stringResource(R.string.auto_hide_detail)) { on ->
                viewModel.configure { it.copy(autoHide = on) }
            }
        }

        Card(stringResource(R.string.smoothness)) {
            val screenHz = LocalView.current.display?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 60f
            Segmented(listOf(R.string.saver, R.string.balanced, R.string.maximum).map { stringResource(it) }, preferences.fluidity.ordinal) { index ->
                viewModel.chooseFluidity(Fluidity.entries[index])
            }
            Text(
                when (preferences.fluidity) {
                    Fluidity.SAVER -> stringResource(R.string.saver_detail)
                    Fluidity.BALANCED -> stringResource(R.string.balanced_detail)
                    Fluidity.MAX -> if (screenHz > 61f) {
                        stringResource(R.string.max_detail, screenHz.roundToInt())
                    } else {
                        stringResource(R.string.max_same)
                    }
                },
                color = Soft, fontSize = 12.sp,
            )
        }

        Card(stringResource(R.string.containers)) {
            val saver = preferences.fluidity == Fluidity.SAVER
            Toggle(
                stringResource(R.string.containers_3d), preferences.show3d,
                stringResource(if (saver) R.string.containers_saver else R.string.containers_detail),
            ) { on ->
                if (!saver) viewModel.configure { it.copy(containers3d = on) }
            }
        }

        Card(stringResource(R.string.feel)) {
            Toggle(stringResource(R.string.vibration), preferences.haptics, stringResource(R.string.vibration_detail)) { on ->
                viewModel.configure { it.copy(haptics = on) }
            }
        }

        Card(stringResource(R.string.reminders)) {
            val hours = listOf(0, 1, 2, 3)
            val selected = hours.indexOf(preferences.reminderHours).coerceAtLeast(0)
            Segmented(listOf(R.string.off, R.string.hours_1, R.string.hours_2, R.string.hours_3).map { stringResource(it) }, selected) { i ->
                if (i > 0 && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                viewModel.configure { it.copy(reminderHours = hours[i]) }
            }
            Text(stringResource(R.string.reminders_detail), color = Soft, fontSize = 12.sp)
        }

        Card(stringResource(R.string.outside)) {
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
            ) { Text(stringResource(R.string.use_wallpaper), color = Color.White) }
            val widgets = AppWidgetManager.getInstance(context)
            if (Build.VERSION.SDK_INT >= 26 && widgets.isRequestPinAppWidgetSupported) {
                FillButton(
                    { widgets.requestPinAppWidget(ComponentName(context, DrinkWidget::class.java), null, null) },
                    Modifier.fillMaxWidth().height(46.dp),
                ) { Text(stringResource(R.string.add_widget), color = Color.White) }
            }
        }

        Card(stringResource(R.string.data)) {
            Text(stringResource(data ?: R.string.data_detail), color = Soft, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FillButton({ export.launch("thirst-tracker-backup.txt") }, Modifier.weight(1f).height(46.dp)) {
                    Text(stringResource(R.string.export), color = Color.White)
                }
                FillButton({ import.launch(arrayOf("text/*", "application/octet-stream")) }, Modifier.weight(1f).height(46.dp)) {
                    Text(stringResource(R.string.import_data), color = Color.White)
                }
            }
        }

        val status = update.message?.let { stringResource(it, update.detail) }
        Card(status ?: stringResource(R.string.version, update.version)) {
            FillButton(viewModel::checkForUpdate, Modifier.fillMaxWidth().height(46.dp), enabled = !update.busy) {
                Text(stringResource(R.string.check_updates), color = Color.White)
            }
        }
    }
}

/** "Cosa hai bevuto?": un bicchiere, oppure una bottiglia intera o a quarti. */
@Composable
fun AddSheet(
    tracker: Tracker,
    preferences: AppPreferences,
    onGlassSize: (Int) -> Unit,
    onClosing: () -> Unit,
    onClosed: () -> Unit,
    onAdd: (Int, Container) -> Unit,
) {
    var tab by remember { mutableIntStateOf(1) }
    var glass by remember { mutableIntStateOf(tracker.glassMl) }
    var bottle by remember { mutableStateOf(tracker.lastBottle()) }
    var quarter by remember { mutableIntStateOf(2) }
    val show3d = preferences.show3d
    val units = preferences.units
    val locale = LocalConfiguration.current.locales[0]
    val quarters = listOf("¼", "½", "¾", stringResource(R.string.whole))

    Sheet(stringResource(R.string.what_drank), onClosing, onClosed) { close ->
        Spacer(Modifier.height(8.dp))
        Segmented(listOf(stringResource(R.string.glass), stringResource(R.string.bottle)), tab) { tab = it }
        if (tab == 0) {
            Card(stringResource(R.string.your_glass)) {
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
                Stepper(units.amount(glass, locale), { set(units.stepGlass(glass, -1)) }, { set(units.stepGlass(glass, 1)) })
            }
            Confirm(stringResource(R.string.add_one_glass)) {
                onAdd(glass, Container.GLASS)
                close()
            }
        } else {
            Card(stringResource(R.string.which_bottle)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Container.bottles.forEach { b ->
                        val name = units.size(b.ml, locale)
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
                                Text(name, color = Color.White, fontSize = if (units == UnitSystem.METRIC) 13.sp else 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
            }
            Card(stringResource(R.string.how_much)) {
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
            Confirm(stringResource(R.string.add_amount, units.amount(ml, locale))) {
                onAdd(ml, bottle)
                close()
            }
        }
    }
}

@Composable
fun HistorySheet(tracker: Tracker, units: UnitSystem, onClosing: () -> Unit, onClosed: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale) { dayFormat("EEE d MMM", locale) }
    val month = remember(locale) { dayFormat("MMMM yyyy", locale) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    Sheet(stringResource(R.string.your_history), onClosing, onClosed) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("${tracker.streak()}", stringResource(R.string.days_in_row), Modifier.weight(1f))
            Stat("${tracker.bestStreak()}", stringResource(R.string.record), Modifier.weight(1f))
            Stat("${tracker.days.values.count { it.reached }}", stringResource(R.string.goals), Modifier.weight(1f))
        }
        Card(month(tracker.today)) {
            MonthCalendar(tracker, locale, selected) { selected = if (selected == it) null else it }
        }
        selected?.let { DayDetail(tracker.days[it], date(it), units, locale) }
        val past = tracker.days.values.sortedByDescending { it.day }
        Card(stringResource(R.string.day_by_day)) {
            if (past.isEmpty()) Text(stringResource(R.string.nothing_yet), color = Soft)
            past.take(90).forEach {
                Row(
                    Modifier.fillMaxWidth().clickable { selected = it.day },
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(date(it.day), color = Color.White)
                    Text(
                        "${units.amount(it.totalMl, locale)} / ${units.amount(it.goalMl, locale)}" +
                            if (it.reached) "  ✓" else "",
                        color = if (it.reached) Color(0xFF9FF5D0) else Soft,
                    )
                }
            }
        }
    }
}

/** Le bevute di un giorno: a che ora, con cosa, quanto. */
@Composable
private fun DayDetail(day: Day?, title: String, units: UnitSystem, locale: Locale) {
    Card(title) {
        if (day == null) {
            Text(stringResource(R.string.nothing_that_day), color = Soft)
            return@Card
        }
        day.drinks.forEach { drink ->
            val container = Container.of(drink.container)
            val name = when (container) {
                null -> stringResource(R.string.drink_other)
                Container.GLASS -> stringResource(R.string.glass)
                else -> stringResource(R.string.drink_bottle, units.size(container.ml, locale))
            }
            // Le bevute più vecchie non hanno l'ora.
            val time = if (drink.minute > 0) String.format(locale, "%02d:%02d", drink.minute / 60, drink.minute % 60) else "—"
            Row(Modifier.fillMaxWidth()) {
                Text(time, color = Soft, modifier = Modifier.width(56.dp))
                Text(name, color = Color.White, modifier = Modifier.weight(1f))
                Text(units.amount(drink.ml, locale), color = Color.White)
            }
        }
        Text(
            "${units.amount(day.totalMl, locale)} / ${units.amount(day.goalMl, locale)}",
            color = if (day.reached) Color(0xFF9FF5D0) else Soft, fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Il mese in corso: cerchio pieno se l'obiettivo è raggiunto, velato in proporzione se no. */
@Composable
private fun MonthCalendar(tracker: Tracker, locale: Locale, selected: Long?, onSelect: (Long) -> Unit) {
    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    calendar.timeInMillis = tracker.today * 86_400_000L
    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
    val length = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    val first = tracker.today - dayOfMonth + 1
    calendar.timeInMillis = first * 86_400_000L
    // Le settimane cominciano di lunedì.
    val lead = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7

    Row(Modifier.fillMaxWidth()) {
        val initial = dayFormat("EEEEE", locale)
        // Il giorno 4 dell'epoca era un lunedì.
        (4L..10L).forEach {
            Text(initial(it).uppercase(), color = Soft, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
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
                        val day = first + number - 1
                        Box(
                            Modifier.size(34.dp).clip(CircleShape).background(fill)
                                .border(2.dp, if (day == selected) Color.White else Color.Transparent, CircleShape)
                                .clickable(enabled = number <= dayOfMonth) { onSelect(day) },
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

private fun dayFormat(pattern: String, locale: Locale): (Long) -> String {
    val format = SimpleDateFormat(pattern, locale)
    format.timeZone = TimeZone.getTimeZone("UTC")
    return { day -> format.format(Date(day * 86_400_000L)) }
}
