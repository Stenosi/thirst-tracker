package com.stenosi.thirsttracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stenosi.thirsttracker.domain.Tracker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

/** Pannello di vetro scuro che sale dal basso, con l'acqua che si intravede dietro. */
@Composable
fun Sheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        Modifier.fillMaxSize().background(Color(0x55000A14))
            .pointerInput(Unit) { detectTapGestures { onClose() } }
            .statusBarsPadding().padding(top = 24.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(sheetShape)
                .background(Brush.verticalGradient(listOf(Color(0xDB123452), Color(0xF2061628))))
                .border(1.dp, Brush.verticalGradient(listOf(Color(0x99FFFFFF), Color(0x00FFFFFF))), sheetShape)
                .pointerInput(Unit) { detectTapGestures { } }
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
        ) {
            Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, color = Soft, fontSize = 14.sp, modifier = Modifier.padding(top = 12.dp, bottom = 8.dp))
}

@Composable
private fun Confirm(label: String, onClick: () -> Unit) {
    GlassButton(onClick, Modifier.fillMaxWidth().padding(top = 20.dp).height(56.dp), strength = 2f) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SettingsSheet(
    tracker: Tracker,
    update: UpdateStatus,
    onUpdate: () -> Unit,
    onClose: () -> Unit,
    onSave: (Int, Int) -> Unit,
) {
    var goal by remember { mutableIntStateOf(tracker.goal) }
    var ml by remember { mutableIntStateOf(tracker.glassMl) }
    Sheet("Opzioni", onClose) {
        Caption("Obiettivo in bicchieri")
        Stepper(
            "$goal",
            onLess = { goal = (goal - 1).coerceAtLeast(1) },
            onMore = { goal = (goal + 1).coerceAtMost(30) },
            modifier = Modifier.fillMaxWidth(),
        )
        Caption("Quanto tiene il tuo bicchiere")
        Stepper(
            "$ml ml",
            onLess = { ml = (ml - 50).coerceAtLeast(50) },
            onMore = { ml = (ml + 50).coerceAtMost(1000) },
            modifier = Modifier.fillMaxWidth(),
        )
        Caption("In tutto: ${liters(goal * ml)} al giorno")
        Confirm("Salva") { onSave(goal, ml) }

        Caption(update.message ?: "Versione ${update.version}")
        GlassButton(onUpdate, Modifier.fillMaxWidth().height(48.dp), strength = 0.6f, enabled = !update.busy) {
            Text("Cerca aggiornamenti", color = Color.White, fontSize = 16.sp)
        }
    }
}

private val bottles = listOf(330, 500, 1000, 1500, 2000)

@Composable
fun BottleSheet(onClose: () -> Unit, onAdd: (Int) -> Unit) {
    var size by remember { mutableIntStateOf(1500) }
    var percent by remember { mutableFloatStateOf(50f) }
    val rounded = (percent / 5f).roundToInt() * 5
    val ml = size * rounded / 100
    Sheet("Da una bottiglia", onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            bottles.forEach { b ->
                GlassButton({ size = b }, Modifier.weight(1f).height(44.dp), strength = if (b == size) 2.6f else 0.4f) {
                    Text(
                        if (b < 1000) "$b ml" else liters(b), color = Color.White, fontSize = 13.sp,
                        fontWeight = if (b == size) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }
        Caption("Quanta ne hai bevuta: $rounded%")
        Slider(
            value = percent, onValueChange = { percent = it }, valueRange = 5f..100f,
            colors = SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = Aqua, inactiveTrackColor = Color(0x40FFFFFF),
            ),
        )
        Confirm("Aggiungi $ml ml") { onAdd(ml) }
    }
}

@Composable
fun HistorySheet(tracker: Tracker, onClose: () -> Unit) {
    val weekday = remember { dayFormat("EEEEE") }
    val date = remember { dayFormat("EEE d MMM") }
    Sheet("Il tuo storico", onClose) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Stat("${tracker.streak()}", "giorni di fila", Modifier.weight(1f))
            Stat("${tracker.bestStreak()}", "record", Modifier.weight(1f))
            Stat("${tracker.days.values.count { it.reached }}", "obiettivi", Modifier.weight(1f))
        }
        Caption("Ultimi 7 giorni")
        Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            for (day in tracker.today - 6..tracker.today) {
                val entry = tracker.days[day]
                val done = if (entry == null) 0f else (entry.totalMl.toFloat() / entry.goalMl).coerceAtMost(1f)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.width(30.dp).weight(1f).glass(RoundedCornerShape(12.dp), 0.4f),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().fillMaxHeight(done)
                                .background(if (done >= 1f) Color(0xFF6FF0C4) else Color(0xFF38B8F0)),
                        )
                    }
                    Text(weekday(day).uppercase(), color = Soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        val past = tracker.days.values.sortedByDescending { it.day }
        if (past.isEmpty()) {
            Caption("Ancora niente: il primo bicchiere comparirà qui.")
        } else {
            Caption("Giorno per giorno")
            past.take(90).forEach {
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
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

@Composable
private fun Stat(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(20.dp), 0.6f).padding(vertical = 12.dp),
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
