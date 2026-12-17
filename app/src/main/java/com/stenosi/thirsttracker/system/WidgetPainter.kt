package com.stenosi.thirsttracker.system

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.widget.RemoteViews
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.containers.ContainerRenderer
import com.stenosi.thirsttracker.containers.Look
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.domain.ContainerPlanner
import com.stenosi.thirsttracker.domain.Plan
import com.stenosi.thirsttracker.domain.Tracker
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/** Il widget con i recipienti: quanti e quali dipende da quanto hai bevuto e da quanto è grande. */
internal object WidgetPainter {
    /** Oltre questa dimensione l'immagine di un widget peserebbe troppo. */
    private const val MAX_PIXELS = 720f

    suspend fun views(context: Context, manager: AppWidgetManager, id: Int, tracker: Tracker): RemoteViews {
        val options = manager.getAppWidgetOptions(id)
        // In verticale: larghezza minima e altezza massima sono quelle reali.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 250
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 110
        val low = height < 140
        // Basso: figura a sinistra e testo a destra. Alto: figura sopra e testo sotto.
        val areaWidth = if (low) (width - 90).coerceAtLeast(48) else width - 20
        val areaHeight = if (low) height - 14 else height - 40
        val views = RemoteViews(context.packageName, if (low) R.layout.widget_row else R.layout.widget_column)

        val plan = ContainerPlanner.plan(tracker.todayMl, tracker.glassMl, areaWidth.toFloat(), areaHeight.toFloat())
        val density = context.resources.displayMetrics.density
        val pixels = min(density, MAX_PIXELS / maxOf(areaWidth, areaHeight))
        views.setImageViewBitmap(R.id.widget_image, paint(plan, areaWidth, areaHeight, pixels))

        val drunk = String.format(Locale.ITALY, "%,d", tracker.todayMl)
        val wide = !low && width >= 180
        views.setTextViewText(
            R.id.widget_amount,
            if (wide) "$drunk / ${String.format(Locale.ITALY, "%,d", tracker.goalMl)} ml" else "$drunk ml",
        )
        return views
    }

    private suspend fun paint(plan: Plan, width: Int, height: Int, pixels: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(
            (width * pixels).roundToInt().coerceAtLeast(1),
            (height * pixels).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        val scale = plan.scale * pixels
        val perRow = ceil(plan.portions.size / plan.rows.toFloat()).toInt()
        val rows = plan.portions.chunked(perRow)
        val total = rows.sumOf { row -> (row.maxOf { it.container.heightCm } * scale).toDouble() }.toFloat()
        var y = (bitmap.height - total) / 2f
        for (row in rows) {
            val rowHeight = row.maxOf { it.container.heightCm } * scale
            var x = (bitmap.width - row.sumOf { (it.container.widthCm * scale).toDouble() }.toFloat()) / 2f
            for (portion in row) {
                val c = portion.container
                val w = (c.widthCm * scale).roundToInt()
                val h = (c.heightCm * scale).roundToInt()
                // Tutti appoggiati sulla stessa linea.
                val image = ContainerRenderer.render(c, portion.fill, w, h, lookFor(c))
                if (image != null) canvas.drawBitmap(image, x, y + rowHeight - h, null)
                x += c.widthCm * scale
            }
            y += rowHeight
        }
        if (plan.times > 1) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f * pixels
                isFakeBoldText = true
                setShadowLayer(6f, 0f, 0f, Color.BLACK)
            }
            canvas.drawText("×${plan.times}", 4f * pixels, 16f * pixels, text)
        }
        return bitmap
    }

    /** L'inquadratura che riempie esattamente l'ingombro del recipiente. */
    private fun lookFor(c: Container) = Look(
        yaw = 0.55f,
        elevation = if (c == Container.GLASS) 0.38f else 0.12f,
        viewHeight = c.heightCm,
        targetY = c.heightCm / 2.16f,
    )
}
