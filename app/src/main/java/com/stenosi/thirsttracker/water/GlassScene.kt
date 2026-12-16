package com.stenosi.thirsttracker.water

import java.util.concurrent.ConcurrentHashMap

/** Una lastra di vetro da disegnare sopra l'acqua, in pixel dell'interfaccia (y verso il basso). */
data class GlassPane(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val radius: Float,
    /** 0 a riposo, 1 premuto (può superare di poco 1 per il rimbalzo). */
    val press: Float = 0f,
    val touchX: Float = 0f,
    val touchY: Float = 0f,
    val alpha: Float = 1f,
    /** I pannelli sono più sfocati e scuri dei bottoni, per leggere il testo. */
    val panel: Boolean = false,
)

/**
 * Il ponte tra interfaccia e grafica: Compose dice dove sta il vetro, il renderer lo disegna
 * rifrangendo l'acqua che ci sta dietro.
 */
class GlassScene {
    val panes = ConcurrentHashMap<String, GlassPane>()

    /** Larghezza in pixel dell'area in cui sono espresse le lastre. */
    @Volatile var viewWidth = 0

    /** Pixel per dp. */
    @Volatile var density = 3f
}
