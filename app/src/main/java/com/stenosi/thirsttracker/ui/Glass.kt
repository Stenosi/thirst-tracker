package com.stenosi.thirsttracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Pill: Shape = RoundedCornerShape(50)
val Aqua = Color(0xFF8BE0FF)
val Soft = Color(0xFFBFE3F5)

/** Vetro: velo chiaro che sfuma e bordo con il riflesso in alto. */
fun Modifier.glass(shape: Shape, strength: Float = 1f): Modifier = this
    .clip(shape)
    .background(Color(0x40001A30))
    .background(
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (0.24f * strength).coerceAtMost(0.6f)),
                Color(0xFF7FD4FF).copy(alpha = (0.08f * strength).coerceAtMost(0.3f)),
            ),
        ),
    )
    .border(
        1.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.65f), Color.White.copy(alpha = 0.10f))),
        shape,
    )

/** Superficie di vetro premibile, che si schiaccia un poco come una goccia. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = Pill,
    strength: Float = 1f,
    enabled: Boolean = true,
    label: String? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(
        modifier
            .graphicsLayer {
                val scale = if (pressed) 0.94f else 1f
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.4f
            }
            .glass(shape, if (pressed) strength * 1.6f else strength)
            .clickable(source, indication = null, enabled = enabled, onClick = onClick)
            .semantics { if (label != null) contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
fun Stepper(value: String, onLess: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        RoundSymbol("−", onLess)
        Text(value, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Light)
        RoundSymbol("+", onMore)
    }
}

@Composable
private fun RoundSymbol(symbol: String, onClick: () -> Unit) {
    GlassButton(onClick, Modifier.size(48.dp), CircleShape) {
        Text(symbol, color = Color.White, fontSize = 24.sp)
    }
}
