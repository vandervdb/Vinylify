package org.vander.android.vinylify.feature.widget

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader

private const val BRONZE_LIGHT = 0xFF96603A.toInt()
private const val BRONZE_DARK = 0xFF633F29.toInt()
private const val BRONZE_RING = 0x8C9A6A45.toInt()
private const val LABEL_GREY = 0xFF474E59.toInt()
private const val AXLE = 0xFFCED5DF.toInt()
private const val AXLE_HOLE = 0xFF0A0D12.toInt()

/** Étiquette de bronze et axe argenté au centre du disque ; grise quand Spotify n'est pas relié. */
internal fun drawRecordLabel(
    canvas: Canvas,
    x: Float,
    y: Float,
    radius: Float,
    axle: Float,
    linked: Boolean,
) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    if (linked) {
        paint.shader =
            RadialGradient(x - radius * 0.24f, y - radius * 0.36f, radius * 1.5f, BRONZE_LIGHT, BRONZE_DARK, Shader.TileMode.CLAMP)
    } else {
        paint.color = LABEL_GREY
    }
    canvas.drawCircle(x, y, radius, paint)
    paint.shader = null
    if (linked) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = radius * 0.07f
        paint.color = BRONZE_RING
        canvas.drawCircle(x, y, radius * 0.85f, paint)
        paint.style = Paint.Style.FILL
    }
    paint.color = AXLE
    canvas.drawCircle(x, y, axle, paint)
    paint.color = AXLE_HOLE
    canvas.drawCircle(x, y, axle / 3f, paint)
}
