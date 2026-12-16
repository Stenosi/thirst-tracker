package com.stenosi.thirsttracker.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import com.stenosi.thirsttracker.water.GlassPane
import com.stenosi.thirsttracker.water.GlassScene

val Pill: Shape = RoundedCornerShape(50)
val Aqua = Color(0xFF8BE0FF)
val Soft = Color(0xFFBFE3F5)

val LocalGlassScene = staticCompositionLocalOf<GlassScene> { error("Manca la GlassScene") }

private class Bounds(val origin: Offset, val width: Float, val height: Float)

/**
 * Registra una lastra di vetro nel posto occupato da questo elemento: a disegnarla, con la
 * rifrazione dell'acqua, è il renderer. [key] deve essere unica sullo schermo.
 */
@Composable
fun Modifier.liquidGlass(
    key: String,
    radius: Dp,
    press: Float = 0f,
    touch: Offset = Offset.Zero,
    alpha: Float = 1f,
    panel: Boolean = false,
): Modifier {
    val scene = LocalGlassScene.current
    val radiusPx = with(LocalDensity.current) { radius.toPx() }
    var bounds by remember { mutableStateOf<Bounds?>(null) }
    // Letto qui, in composizione: così un cambio di posizione fa ripartire il SideEffect.
    val current = bounds
    SideEffect {
        current?.let {
            scene.panes[key] = GlassPane(
                it.origin.x, it.origin.y, it.width, it.height, radiusPx,
                press, touch.x, touch.y, alpha, panel,
            )
        }
    }
    DisposableEffect(key) { onDispose { scene.panes.remove(key) } }
    return this.onGloballyPositioned {
        val size = it.size.toSize()
        bounds = Bounds(it.positionInRoot(), size.width, size.height)
    }
}

/** Bottone di vetro liquido: premendolo si gonfia, si illumina sotto il dito e rimbalza. */
@Composable
fun GlassButton(
    key: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    radius: Dp = 40.dp,
    enabled: Boolean = true,
    visibility: Float = 1f,
    label: String? = null,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    var touch by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(source) {
        source.interactions.collect { if (it is PressInteraction.Press) touch = it.pressPosition }
    }
    val press by animateFloatAsState(
        if (pressed) 1f else 0f,
        spring(dampingRatio = 0.45f, stiffness = 500f),
        label = "press",
    )
    val dim = if (enabled) 1f else 0.45f
    Box(
        modifier
            .liquidGlass(key, radius, press, touch, visibility)
            .clickable(source, indication = null, enabled = enabled && visibility > 0.9f, onClick = onClick)
            .semantics { if (label != null) contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.graphicsLayer {
                scaleX = 1f + press * 0.08f
                scaleY = 1f + press * 0.08f
                this.alpha = dim * visibility
            },
        ) { content() }
    }
}

/**
 * Controllo dentro un pannello di vetro. Come fa Apple, niente vetro sopra altro vetro:
 * solo un velo, che si accende quando è premuto o scelto.
 */
@Composable
fun FillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = Pill,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, spring(0.5f, 600f), label = "press")
    val fill = if (selected) 0.34f else 0.13f
    Box(
        modifier
            .graphicsLayer {
                scaleX = 1f - press * 0.05f
                scaleY = 1f - press * 0.05f
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(shape)
            .background(Color.White.copy(alpha = (fill + press * 0.2f).coerceIn(0f, 1f)))
            .border(1.dp, Color.White.copy(alpha = if (selected) 0.6f else 0.16f), shape)
            .clickable(source, indication = null, enabled = enabled, onClick = onClick),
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
    FillButton(onClick, Modifier.size(48.dp), CircleShape) {
        Text(symbol, color = Color.White, fontSize = 24.sp)
    }
}
