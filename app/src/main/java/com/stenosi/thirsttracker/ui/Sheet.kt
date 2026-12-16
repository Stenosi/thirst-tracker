package com.stenosi.thirsttracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val sheetRadius = 38.dp
private const val OFF_SCREEN = 10_000f

/**
 * Pannello di vetro che sale dal basso con una molla e si trascina giù per chiuderlo.
 * Al contenuto viene data la funzione per chiuderlo con la sua animazione.
 */
@Composable
fun Sheet(
    title: String,
    onClosing: () -> Unit,
    onClosed: () -> Unit,
    content: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var height by remember { mutableFloatStateOf(0f) }
    val offset = remember { Animatable(OFF_SCREEN) }

    fun settle(velocity: Float, dismiss: Boolean) {
        scope.launch {
            if (dismiss) {
                // I comandi tornano mentre il pannello sta ancora scendendo.
                onClosing()
                offset.animateTo(height * 1.05f, spring(1f, 1800f, visibilityThreshold = 8f), velocity)
                onClosed()
            } else {
                offset.animateTo(0f, spring(0.85f, 1100f), velocity)
            }
        }
    }

    fun drag(delta: Float): Float {
        val before = offset.value
        val next = (before + delta).coerceAtLeast(0f)
        scope.launch { offset.snapTo(next) }
        return next - before
    }

    fun release(velocity: Float) =
        settle(velocity, dismiss = velocity > 1400f || (velocity > -200f && offset.value > height * 0.3f))

    val close = { settle(0f, dismiss = true) }
    BackHandler(onBack = close)

    // Un solo effetto che aspetta la misura: non deve ripartire se la misura cambia.
    LaunchedEffect(Unit) {
        snapshotFlow { height }.first { it > 0f }
        offset.snapTo(height)
        offset.animateTo(0f, spring(0.85f, 1100f))
    }

    // Trascinando il contenuto oltre l'inizio dello scorrimento si trascina il pannello.
    val nested = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y < 0f && offset.value > 0f) {
                    Offset(0f, drag(available.y))
                } else {
                    Offset.Zero
                }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    Offset(0f, drag(available.y))
                } else {
                    Offset.Zero
                }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (offset.value <= 0f) return Velocity.Zero
                release(available.y)
                return available
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxHeight = maxHeight
        val shown = if (height > 0f) (1f - offset.value / height).coerceIn(0f, 1f) else 0f
        Box(
            Modifier.fillMaxSize().background(Color(0xFF000A14).copy(alpha = 0.28f * shown))
                .pointerInput(Unit) { detectTapGestures { close() } },
        )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 8.dp)
                .offset { IntOffset(0, offset.value.roundToInt()) }
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.82f)
                .onSizeChanged { height = it.height.toFloat() }
                .liquidGlass("sheet", sheetRadius, panel = true)
                .clip(RoundedCornerShape(sheetRadius))
                .pointerInput(Unit) { detectTapGestures { } }
                .draggable(
                    rememberDraggableState { drag(it) },
                    Orientation.Vertical,
                    onDragStopped = { release(it) },
                )
                .nestedScroll(nested)
                .padding(horizontal = 24.dp),
        ) {
            Box(
                Modifier.align(Alignment.CenterHorizontally).padding(top = 10.dp, bottom = 12.dp)
                    .size(40.dp, 5.dp).clip(Pill).background(Color.White.copy(alpha = 0.45f)),
            )
            Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Light)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 20.dp)) {
                content(close)
            }
        }
    }
}
