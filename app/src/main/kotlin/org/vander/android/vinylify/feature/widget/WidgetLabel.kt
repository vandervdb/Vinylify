package org.vander.android.vinylify.feature.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import kotlin.math.ceil

/**
 * Un libellé en image : un widget est dessiné par le lanceur, qui ignore les polices de
 * l'application.
 *
 * @param size corps du texte, en dp.
 */
internal fun widgetLabel(
    text: String,
    size: Float,
    color: Int,
    typeface: Typeface?,
    density: Float,
): Bitmap {
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size * density
            letterSpacing = 0.1f
            this.color = color
            this.typeface = typeface
        }
    val metrics = paint.fontMetrics
    val width = ceil(paint.measureText(text)).toInt().coerceAtLeast(1)
    val height = ceil(metrics.descent - metrics.ascent).toInt().coerceAtLeast(1)
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
        Canvas(it).drawText(text, 0f, -metrics.ascent, paint)
    }
}
