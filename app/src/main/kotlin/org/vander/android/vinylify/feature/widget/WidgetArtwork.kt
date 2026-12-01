package org.vander.android.vinylify.feature.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylDiscBase
import org.vander.android.vinylify.designsystem.VinylDiscGroove
import org.vander.android.vinylify.designsystem.VinylGradEnd
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Cotes du dessin, en dp : un disque qui sort à droite de sa pochette. */
internal const val ARTWORK_WIDTH = 138f
internal const val ARTWORK_HEIGHT = 98f

private const val DOTS = 50
private val Amber = Color(0xFFFFE08A)
private val DotOff = Color(0xFF232830)

/**
 * La pochette et le disque, en image : un widget ne sait ni les dessiner ni les animer.
 * Les repères éclairés ne le sont qu'en lecture.
 */
internal fun widgetArtwork(
    cover: Bitmap?,
    playing: Boolean,
    density: Float,
): Bitmap {
    val bitmap =
        Bitmap.createBitmap((ARTWORK_WIDTH * density).toInt(), (ARTWORK_HEIGHT * density).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    fun disc(
        radius: Float,
        color: Color,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color.toArgb()
        canvas.drawCircle(88f, 49f, radius, paint)
    }
    disc(48f, VinylArmMetalDim)
    disc(41f, VinylDiscBase)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    paint.color = VinylDiscGroove.toArgb()
    for (radius in listOf(33f, 25f)) canvas.drawCircle(88f, 49f, radius, paint)

    paint.style = Paint.Style.FILL
    for (dot in 0 until DOTS) {
        val angle = dot * 2f * PI.toFloat() / DOTS
        // La lampe éclaire le bord en bas à droite.
        val lit = playing && cos(angle - 0.55f) > 0.7f
        paint.color = (if (lit) Amber else DotOff).toArgb()
        canvas.drawCircle(88f + cos(angle) * 44.5f, 49f + sin(angle) * 44.5f, if (lit) 1.7f else 1.2f, paint)
    }

    val sleeve = RectF(1f, 3f, 93f, 95f)
    canvas.save()
    canvas.clipPath(Path().apply { addRoundRect(sleeve, 4f, 4f, Path.Direction.CW) })
    if (cover != null) {
        canvas.drawBitmap(cover, null, sleeve, paint)
    } else {
        paint.color = VinylGradEnd.toArgb()
        canvas.drawRect(sleeve, paint)
        paint.color = VinylCopper.toArgb()
        canvas.drawCircle(65f, 34f, 22f, paint)
    }
    canvas.restore()
    return bitmap
}
