package org.vander.android.vinylify.feature.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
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
internal const val ARTWORK_WIDTH = 146f
internal const val ARTWORK_HEIGHT = 98f

private const val DISC_Y = 49f
private const val DOTS = 50
private const val AMBER = 0xFFFFE08A.toInt()
private const val DOT_OFF = 0xFF151B25.toInt()

/** Reflet sur le vinyle : couleur, départ et ouverture en degrés. */
internal const val SHEEN = 0x17FFFFFF
internal const val SHEEN_START = -48f
internal const val SHEEN_SWEEP = 34f

/** Papier crème de la sous-pochette. */
internal const val SLEEVE_PAPER = 0xFFE6DECB.toInt()

/**
 * La pochette et le disque, en image : un widget ne sait ni les dessiner ni les animer.
 * Les repères éclairés ne le sont qu'en lecture.
 *
 * @param hasTrack sans titre, le disque est montré seul, au milieu.
 * @param linked Spotify répond ; sinon l'étiquette du disque est grise.
 */
internal fun widgetArtwork(
    cover: Bitmap?,
    playing: Boolean,
    density: Float,
    hasTrack: Boolean = true,
    linked: Boolean = true,
): Bitmap {
    val bitmap =
        Bitmap.createBitmap((ARTWORK_WIDTH * density).toInt(), (ARTWORK_HEIGHT * density).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val discX = if (hasTrack) 97f else ARTWORK_WIDTH / 2f

    fun disc(
        radius: Float,
        color: Int,
    ) {
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawCircle(discX, DISC_Y, radius, paint)
    }
    disc(48f, VinylArmMetalDim.toArgb())
    disc(41f, VinylDiscBase.toArgb())
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    paint.color = VinylDiscGroove.toArgb()
    for (radius in listOf(33f, 23f)) canvas.drawCircle(discX, DISC_Y, radius, paint)
    paint.style = Paint.Style.FILL
    paint.color = SHEEN
    canvas.drawArc(RectF(discX - 41f, DISC_Y - 41f, discX + 41f, DISC_Y + 41f), SHEEN_START, SHEEN_SWEEP, true, paint)
    drawRecordLabel(canvas, discX, DISC_Y, radius = 14f, axle = 3f, linked = linked)

    for (dot in 0 until DOTS) {
        val angle = dot * 2f * PI.toFloat() / DOTS
        // La lampe éclaire le bord en bas à droite.
        val lit = playing && cos(angle - 0.55f) > 0.7f
        paint.color = if (lit) AMBER else DOT_OFF
        canvas.drawCircle(discX + cos(angle) * 44.5f, DISC_Y + sin(angle) * 44.5f, if (lit) 1.6f else 1.3f, paint)
    }
    if (!hasTrack) return bitmap

    // La languette de la sous-pochette dépasse de la pochette.
    paint.color = SLEEVE_PAPER
    canvas.drawRoundRect(RectF(72f, 11f, 81f, 87f), 2f, 2f, paint)

    val sleeve = RectF(1f, 10f, 77f, 88f)
    canvas.save()
    canvas.clipPath(Path().apply { addRoundRect(sleeve, 3f, 3f, Path.Direction.CW) })
    if (cover != null) {
        paint.color = -1
        canvas.drawBitmap(cover, null, sleeve, paint)
    } else {
        paint.color = VinylGradEnd.toArgb()
        canvas.drawRect(sleeve, paint)
        paint.color = VinylCopper.toArgb()
        canvas.drawCircle(54f, 36f, 18f, paint)
    }
    canvas.restore()
    return bitmap
}
