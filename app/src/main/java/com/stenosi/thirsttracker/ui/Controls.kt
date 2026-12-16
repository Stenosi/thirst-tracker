package com.stenosi.thirsttracker.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Gruppo di opzioni con il suo titolo. */
@Composable
fun Card(title: String, content: @Composable ColumnScope.() -> Unit) {
    Text(
        title.uppercase(), color = Soft, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 6.dp),
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White.copy(alpha = 0.09f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Scelta tra poche voci, con la pastiglia che scorre su quella selezionata. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(42.dp).clip(Pill).background(Color.Black.copy(alpha = 0.22f)).padding(3.dp),
    ) {
        val part = maxWidth / options.size
        val x by animateDpAsState(part * selected, spring(0.8f, 700f), label = "segment")
        Box(
            Modifier.offset(x = x).width(part).fillMaxHeight().clip(Pill)
                .background(Color.White.copy(alpha = 0.26f)).border(1.dp, Color.White.copy(alpha = 0.4f), Pill),
        )
        Row {
            options.forEachIndexed { index, option ->
                Box(
                    Modifier.width(part).fillMaxHeight()
                        .clickable(remember { MutableInteractionSource() }, indication = null) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        option, color = Color.White, fontSize = 14.sp,
                        fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

@Composable
fun Toggle(label: String, checked: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, color = Color.White, fontSize = 16.sp)
            if (detail != null) Text(detail, color = Soft, fontSize = 12.sp)
        }
        Switch(
            checked, onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF2FB6F0),
                uncheckedThumbColor = Color.White, uncheckedTrackColor = Color(0x33FFFFFF),
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

/** Numero con − e +. Tenendo premuto continua da solo, accelerando quanto basta per fermarsi in tempo. */
@Composable
fun Stepper(value: String, onLess: () -> Unit, onMore: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RepeatButton("−", onLess)
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light)
        RepeatButton("+", onMore)
    }
}

@Composable
private fun RepeatButton(symbol: String, onStep: () -> Unit) {
    val step by rememberUpdatedState(onStep)
    val scope = rememberCoroutineScope()
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        var repeats = 0
                        val job = scope.launch {
                            delay(450)
                            while (true) {
                                step()
                                repeats++
                                delay(if (repeats < 5) 220L else if (repeats < 15) 140L else 95L)
                            }
                        }
                        // Il tocco singolo conta al rilascio, così scorrendo non si cambia nulla.
                        val released = tryAwaitRelease()
                        job.cancel()
                        if (released && repeats == 0) step()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(symbol, color = Color.White, fontSize = 24.sp)
    }
}
