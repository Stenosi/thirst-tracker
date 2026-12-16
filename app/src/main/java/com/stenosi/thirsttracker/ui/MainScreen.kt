package com.stenosi.thirsttracker.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.domain.Tracker
import com.stenosi.thirsttracker.water.WaterSimulation
import com.stenosi.thirsttracker.water.WaterView
import java.util.Locale

private val textShadow = TextStyle(shadow = Shadow(Color(0xCC00101F), blurRadius = 18f))

private enum class Panel { NONE, SETTINGS, BOTTLE, HISTORY }

@Composable
fun MainScreen(viewModel: MainViewModel, water: WaterView) {
    val state by viewModel.tracker.collectAsStateWithLifecycle()
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    val view = LocalView.current
    val update by viewModel.update.collectAsStateWithLifecycle()
    // Al primo caricamento il livello compare già; dopo, l'acqua in più si versa.
    val shown = remember(water) { booleanArrayOf(false) }

    LaunchedEffect(state?.todayMl, state?.goalMl) {
        val t = state ?: return@LaunchedEffect
        water.setFill(WaterSimulation.fillFor(t.todayMl, t.goalMl), pour = shown[0])
        shown[0] = true
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { water }, modifier = Modifier.fillMaxSize())

        val tracker = state ?: return@Box
        fun add(ml: Int) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            if (!tracker.reached && tracker.todayMl + ml >= tracker.goalMl) water.celebrate()
            viewModel.add(ml)
        }

        TopBar(tracker, onHistory = { panel = Panel.HISTORY }, onSettings = { panel = Panel.SETTINGS })

        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 84.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "${glasses(tracker)} di ${tracker.goal}",
                color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light, style = textShadow,
            )
            Text("${tracker.todayMl} ml", color = Color(0xFFCDEBFA), fontSize = 18.sp, style = textShadow)
            if (tracker.reached) {
                Text(
                    "Obiettivo raggiunto!",
                    color = Color(0xFFB6FFE0), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    style = textShadow, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassButton(
                { viewModel.undo() }, Modifier.size(60.dp), CircleShape,
                enabled = tracker.todayMl > 0, label = "Annulla",
            ) { Icon(R.drawable.ic_undo) }
            GlassButton({ add(tracker.glassMl) }, Modifier.width(180.dp).height(72.dp), strength = 1.9f) {
                Text(
                    "+ ${tracker.glassMl} ml",
                    color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, style = textShadow,
                )
            }
            GlassButton({ panel = Panel.BOTTLE }, Modifier.size(60.dp), CircleShape, label = "Da una bottiglia") {
                Icon(R.drawable.ic_bottle)
            }
        }

        when (panel) {
            Panel.SETTINGS -> SettingsSheet(
                tracker, update, viewModel::checkForUpdate, onClose = { panel = Panel.NONE },
            ) { goal, ml ->
                viewModel.settings(goal, ml)
                panel = Panel.NONE
            }
            Panel.BOTTLE -> BottleSheet({ panel = Panel.NONE }) { ml ->
                add(ml)
                panel = Panel.NONE
            }
            Panel.HISTORY -> HistorySheet(tracker) { panel = Panel.NONE }
            Panel.NONE -> Unit
        }
    }
}

@Composable
private fun TopBar(tracker: Tracker, onHistory: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassButton(onHistory, Modifier.height(48.dp), label = "Streak e storico") {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (tracker.reached) R.drawable.ic_flame_on else R.drawable.ic_flame)
                Spacer(Modifier.width(6.dp))
                Text("${tracker.streak()}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        GlassButton(onSettings, Modifier.size(48.dp), CircleShape, label = "Opzioni") { Icon(R.drawable.ic_tune) }
    }
}

@Composable
private fun Icon(id: Int) {
    Image(painterResource(id), contentDescription = null, modifier = Modifier.size(24.dp))
}

private fun glasses(tracker: Tracker): String {
    if (tracker.todayMl % tracker.glassMl == 0) return "${tracker.todayMl / tracker.glassMl}"
    // Per difetto: l'obiettivo deve comparire solo quando è davvero raggiunto.
    return String.format(Locale.ITALY, "%.1f", (tracker.todayMl * 10 / tracker.glassMl) / 10f)
}
