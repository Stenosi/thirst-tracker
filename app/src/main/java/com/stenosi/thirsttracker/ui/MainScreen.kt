package com.stenosi.thirsttracker.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stenosi.thirsttracker.domain.DayLog
import com.stenosi.thirsttracker.water.WaterSimulation
import com.stenosi.thirsttracker.water.WaterView
import kotlin.math.roundToInt

private val textShadow = TextStyle(shadow = Shadow(Color(0xCC00101F), blurRadius = 18f))
private val pill = RoundedCornerShape(50)

@Composable
fun MainScreen(viewModel: MainViewModel, water: WaterView) {
    val log by viewModel.log.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    val view = LocalView.current

    LaunchedEffect(log?.glasses, log?.goal) {
        log?.let { water.setFill(WaterSimulation.fillFor(it.glasses, it.goal)) }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { water }, modifier = Modifier.fillMaxSize())

        val today = log ?: return@Box
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "${today.glasses} di ${today.goal}",
                color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light, style = textShadow,
            )
            Text("${today.totalMl} ml", color = Color(0xFFCDEBFA), fontSize = 18.sp, style = textShadow)
            if (today.reached) {
                Text(
                    "Obiettivo raggiunto!",
                    color = Color(0xFF9FF5D0), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    style = textShadow, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SoftButton("Annulla", enabled = today.glasses > 0) { viewModel.undo() }
            Button(
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    water.pour()
                    if (today.glasses + 1 == today.goal) water.celebrate()
                    viewModel.add()
                },
                modifier = Modifier.height(64.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xE6EAF9FF), contentColor = Color(0xFF00324F),
                ),
            ) {
                Text("+ ${today.glassMl} ml", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            SoftButton("Opzioni") { editing = true }
        }

        if (editing) {
            SettingsDialog(today, onDismiss = { editing = false }) { goal, ml ->
                viewModel.settings(goal, ml)
                editing = false
            }
        }
    }
}

@Composable
private fun SoftButton(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled, modifier = Modifier.background(Color(0x66001424), pill)) {
        Text(label, color = if (enabled) Color.White else Color(0x80FFFFFF))
    }
}

@Composable
private fun SettingsDialog(log: DayLog, onDismiss: () -> Unit, onSave: (Int, Int) -> Unit) {
    var goal by remember { mutableFloatStateOf(log.goal.toFloat()) }
    var ml by remember { mutableFloatStateOf(log.glassMl.toFloat()) }
    val roundedGoal = goal.roundToInt()
    val roundedMl = (ml / 50f).roundToInt() * 50

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Opzioni") },
        text = {
            Column {
                Text("Obiettivo: $roundedGoal bicchieri")
                Slider(value = goal, onValueChange = { goal = it }, valueRange = 1f..20f)
                Text("Bicchiere: $roundedMl ml")
                Slider(value = ml, onValueChange = { ml = it }, valueRange = 100f..750f)
            }
        },
        confirmButton = { TextButton(onClick = { onSave(roundedGoal, roundedMl) }) { Text("Salva") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Chiudi") } },
    )
}
