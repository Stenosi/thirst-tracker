package com.stenosi.thirsttracker.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.size
import com.stenosi.thirsttracker.containers.ContainerRenderer
import com.stenosi.thirsttracker.containers.Look
import com.stenosi.thirsttracker.domain.Container
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Le inquadrature del design: stessa scala per tutte le bottiglie, così restano in proporzione. */
val GlassLook = Look(yaw = 0.4f, elevation = 0.42f, viewHeight = 14.5f, targetY = 5.5f)
val ButtonBottleLook = Look(yaw = 0.5f, elevation = 0.15f, viewHeight = 36f, targetY = 15.8f)
val PanelBottleLook = Look(yaw = 0.6f, elevation = 0.12f, viewHeight = 34.5f, targetY = 16.6f)

private const val FRAMES = 16

/** Un recipiente fermo; quando cambia il livello compare la nuova immagine appena pronta. */
@Composable
fun ContainerImage(
    container: Container,
    fill: Float,
    width: Dp,
    height: Dp,
    look: Look,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val w = with(density) { width.roundToPx() }
    val h = with(density) { height.roundToPx() }
    var image by remember(container, w, h) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(container, fill, w, h) {
        ContainerRenderer.render(container, fill, w, h, look)?.let { image = it.asImageBitmap() }
    }
    Canvas(modifier.size(width, height)) {
        image?.let { drawImage(it, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt())) }
    }
}

/**
 * Il bicchiere del bottone: fermo. A ogni [pours] in più l'acqua scende fino a zero mentre
 * le gocce cadono, poi torna piena. I livelli sono immagini preparate prima.
 */
@Composable
fun PouringGlass(pours: Int, size: Dp, modifier: Modifier = Modifier) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val frames = remember(px) { arrayOfNulls<ImageBitmap>(FRAMES + 1) }
    var ready by remember(px) { mutableStateOf(0) }
    val level = remember { Animatable(1f) }
    LaunchedEffect(px) {
        // Prima il bicchiere pieno; gli altri livelli dopo che l'app si è avviata, con calma,
        // perché ognuno impegna la GPU che sta anche disegnando l'acqua.
        for (i in FRAMES downTo 0) {
            if (i == FRAMES - 1) delay(2500)
            frames[i] = ContainerRenderer.render(Container.GLASS, i / FRAMES.toFloat(), px, px, GlassLook)
                ?.asImageBitmap()
            ready++
            delay(150)
        }
    }
    LaunchedEffect(pours) {
        if (pours == 0) return@LaunchedEffect
        level.animateTo(0f, tween(900, easing = FastOutSlowInEasing))
        delay(350)
        level.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
    }
    Canvas(modifier.size(size)) {
        if (ready == 0) return@Canvas
        val wanted = (level.value * FRAMES).roundToInt()
        (frames[wanted] ?: frames[FRAMES])?.let {
            drawImage(it, dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()))
        }
    }
}
