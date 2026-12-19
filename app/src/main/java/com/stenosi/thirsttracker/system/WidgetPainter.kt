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
import com.stenosi.thirsttracker.domain.UnitSystem
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/** Il widget con i recipienti: quanti e quali dipende da quanto hai bevuto e da quanto è grande. */
internal object WidgetPainter {
    /** Oltre questa dimensione l'immagine di un widget peserebbe troppo. */
    private const val MAX_PIXELS = 720f

    suspend fun views(
        context: Context, manager: AppWidgetManager, id: Int, tracker: Tracker, units: UnitSystem,
    ): RemoteViews {
        val options = manager.getAppWidgetOptions(id)
        // In verticale: larghezza minima e altezza massima sono quelle reali.
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).takeIf { it > 0 } ?: 250
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).takeIf { it > 0 } ?: 110
        val low = height < 140
        // Basso: figura a sinistra e testo a destra. Alto: figura sopra e testo sotto.
        // In alto a sinistra: la bottiglia più vicina al tuo obiettivo (per difetto), tante volte quante
        // l'hai già finita, e un segno quando l'obiettivo è raggiunto.
        val unit = ContainerPlanner.unitFor(tracker.goalMl)
        val unitMl = if (unit == Container.GLASS) tracker.glassMl else unit.ml
        val (finished, rest) = ContainerPlanner.split(tracker.todayMl, unitMl)
        val reached = tracker.reached
        val strip = if (finished > 0 || reached) 40 else 0
        val areaWidth = (if (low) (width - 90).coerceAtLeast(48) else width - 20) - strip
        val areaHeight = if (low) height - 14 else height - 40
        val views = RemoteViews(context.packageName, if (low) R.layout.widget_row else R.layout.widget_column)

        val plan = ContainerPlanner.plan(rest, tracker.glassMl, areaWidth.toFloat(), areaHeight.toFloat())
        val density = context.resources.displayMetrics.density
        val pixels = min(density, MAX_PIXELS / maxOf(areaWidth + strip, areaHeight))
        views.setImageViewBitmap(R.id.widget_image, paint(plan, areaWidth, areaHeight, strip, Corner(unit, finished, reached), pixels))

        val locale = Language.locale(context)
        val wide = !low && width >= 180
        val drunk = units.amount(tracker.todayMl, locale)
        views.setTextViewText(
            R.id.widget_amount,
            if (wide) "$drunk / ${units.amount(tracker.goalMl, locale)}" else drunk,
        )
        views.setContentDescription(R.id.widget_image, Language.wrap(context).getString(R.string.widget_description))
        return views
    }

    private suspend fun paint(plan: Plan, width: Int, height: Int, strip: Int, corner: Corner, pixels: Float): Bitmap {
        val bitmap = Bitmap.createBitmap(
            ((width + strip) * pixels).roundToInt().coerceAtLeast(1),
            (height * pixels).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(bitmap)
        val scale = plan.scale * pixels
        val perRow = ceil(plan.portions.size / plan.rows.toFloat()).toInt()
        val rows = plan.portions.chunked(perRow)
        val total = rows.sumOf { row -> (row.maxOf { it.container.heightCm } * scale).toDouble() }.toFloat()
        val left = strip * pixels
        var y = (bitmap.height - total) / 2f
        for (row in rows) {
            val rowHeight = row.maxOf { it.container.heightCm } * scale
            var x = left + (bitmap.width - left - row.sumOf { (it.container.widthCm * scale).toDouble() }.toFloat()) / 2f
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
        if (strip > 0) drawCorner(canvas, corner, pixels)
        if (plan.times > 1) {
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 15f * pixels
                isFakeBoldText = true
                setShadowLayer(6f, 0f, 0f, Color.BLACK)
            }
            canvas.drawText("×${plan.times}", left + 4f * pixels, 16f * pixels, text)
        }
        return bitmap
    }

    private class Corner(val unit: Container, val finished: Int, val reached: Boolean)

    /** In alto a sinistra: la bottiglia già finita con il conto, e la spunta se l'obiettivo è raggiunto. */
    private suspend fun drawCorner(canvas: Canvas, corner: Corner, pixels: Float) {
        val c = corner.unit
        val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 12f * pixels
            isFakeBoldText = true
            setShadowLayer(5f, 0f, 0f, Color.BLACK)
        }
        var y = 3f * pixels
        if (corner.reached) {
            label.color = Color.rgb(0xB6, 0xFF, 0xE0)
            label.textSize = 15f * pixels
            canvas.drawText("✓", 4f * pixels, y + 13f * pixels, label)
            label.color = Color.WHITE
            label.textSize = 12f * pixels
            y += 18f * pixels
        }
        if (corner.finished > 0) {
            val scale = 1.0f * pixels
            val w = (c.widthCm * scale).roundToInt()
            val h = (c.heightCm * scale).roundToInt()
            ContainerRenderer.render(c, 1f, w, h, lookFor(c))?.let { canvas.drawBitmap(it, 3f * pixels, y, null) }
            if (corner.finished > 1) canvas.drawText("×${corner.finished}", 3f * pixels, y + h + 13f * pixels, label)
        }
    }

    /** L'inquadratura che riempie esattamente l'ingombro del recipiente. */
    private fun lookFor(c: Container) = Look(
        yaw = 0.55f,
        elevation = if (c == Container.GLASS) 0.38f else 0.12f,
        viewHeight = c.heightCm,
        targetY = c.heightCm / 2.16f,
    )
}
