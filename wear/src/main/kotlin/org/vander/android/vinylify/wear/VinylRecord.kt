package org.vander.android.vinylify.wear

import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb

internal val Ink = Color(0xFF0B0D12)
internal val Copper = Color(0xFFD9783F)
internal val CopperDim = Color(0xFF8C4F2E)
internal val CopperSoft = Color(0xFFF4BE95)
internal val TextPrimary = Color(0xFFEEF1F6)
internal val Muted = Color(0xFF92A0B2)
internal val Rim = Color(0xFF474E59)
private val Vinyl = Color(0xFF0E1014)
internal val Groove = Color(0xFF2E323A)
private val Gap = Color(0xFF07080A)
private val Metal = Color(0xFFDEE4EC)
private val MetalDim = Color(0xFF7F8A9B)

/** Les cotes de la maquette sont données pour un écran de 400 de côté. */
internal const val DESIGN_SIZE = 400f

private val DrawScope.unit: Float get() = size.width / DESIGN_SIZE

private fun DrawScope.ring(
    radius: Float,
    color: Color,
    width: Float,
) = drawCircle(color, radius * unit, style = Stroke(width * unit))

/** Le disque qui remplit l'écran : sillons marqués, plages, reflet et bord net. */
internal fun DrawScope.drawRecord() {
    drawCircle(Vinyl)
    var radius = 10f
    while (radius < 200f) {
        ring(radius, Groove, 2f)
        radius += 11f
    }
    val glint = Color.White.copy(alpha = 0.22f)
    val none = Color.Transparent
    drawCircle(
        Brush.sweepGradient(
            0f to none,
            0.34f to none,
            0.417f to glint,
            0.50f to none,
            0.84f to none,
            0.917f to glint,
            1f to none,
        ),
    )
    ring(104f, Gap, 9f)
    ring(129f, Gap, 9f)
    ring(149f, Gap, 6f)
    ring(186f, Ink, 10f)
    ring(181f, MetalDim, 1.5f)
}

/** Progression du titre sur la tranche. */
internal fun DrawScope.drawProgress(fraction: Float) {
    val radius = 195f * unit
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arc = Size(radius * 2, radius * 2)
    ring(195f, Rim, 3f)
    drawArc(Copper, -90f, 360f * fraction, useCenter = false, topLeft = topLeft, size = arc, style = Stroke(6f * unit, cap = StrokeCap.Round))
}

/** L'étiquette centrale ; ses repères montrent qu'elle tourne. */
internal fun DrawScope.drawLabel() {
    drawCircle(Ink, 85f * unit)
    drawCircle(Copper, 79f * unit)
    drawCircle(
        CopperDim,
        66f * unit,
        style = Stroke(2f * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f * unit, 7f * unit))),
    )
    drawCircle(Ink, 5f * unit, center.copy(y = center.y - 54f * unit))
}

internal fun DrawScope.drawTonearm() {
    fun at(
        x: Float,
        y: Float,
    ) = Offset(x * unit, y * unit)
    drawLine(Metal, at(372f, 92f), at(340f, 112f), 6f * unit, StrokeCap.Round)
    drawLine(Metal, at(340f, 112f), at(282f, 140f), 6f * unit, StrokeCap.Round)
    drawCircle(MetalDim, 13f * unit, at(372f, 92f))
    drawLine(CopperSoft, at(286f, 138f), at(270f, 147f), 12f * unit, StrokeCap.Round)
}

/** Un texte qui suit un sillon, en haut ou en bas du disque, cerné de sombre pour rester lisible. */
internal fun DrawScope.drawCurvedText(
    text: String,
    atTop: Boolean,
    textSize: Float,
    color: Color,
    font: Typeface,
) {
    val radius = (if (atTop) 156f else 172f) * unit
    val oval = RectF(center.x - radius, center.y - radius, center.x + radius, center.y + radius)
    val path = Path().apply { addArc(oval, 180f, if (atTop) 180f else -180f) }
    val paint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize * unit
            textAlign = Paint.Align.CENTER
            typeface = font
        }
    // Un titre long s'arrête avant de rejoindre les boutons.
    val shown = TextUtils.ellipsize(text, paint, radius * 2.1f, TextUtils.TruncateAt.END).toString()
    drawIntoCanvas {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 7f * unit
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = Ink.toArgb()
        it.nativeCanvas.drawTextOnPath(shown, path, 0f, 0f, paint)
        paint.style = Paint.Style.FILL
        paint.color = color.toArgb()
        it.nativeCanvas.drawTextOnPath(shown, path, 0f, 0f, paint)
    }
}
