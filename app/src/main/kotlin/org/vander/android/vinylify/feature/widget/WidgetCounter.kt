package org.vander.android.vinylify.feature.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import org.vander.android.vinylify.designsystem.VinylArmMetalDim

/** Cotes du compteur, en dp, reprises dans `widget_counter.xml`. */
internal const val COUNTER_WIDTH = 92f
internal const val COUNTER_HEIGHT = 22f
private const val DRUM_WIDTH = 16f
private const val DRUM_HEIGHT = 18f

/**
 * Centres des quatre rouleaux, comptés depuis le milieu du compteur. Ils suivent les chiffres que
 * le `Chronometer` pose par-dessus : un widget n'accepte pas les polices de l'application, d'où la
 * police à chasse fixe du système (0,6 cadratin). Corps de 12 dp et interlettrage de 0,858
 * donnent un pas de 17,5 dp, deux-points compris.
 */
private val DRUM_CENTERS = floatArrayOf(-35f, -17.5f, 17.5f, 35f)

/** De haut en bas : ombre, reflet gris-bleu, creux, puis le bord bas qui accroche un peu la lumière. */
private val DrumColors = intArrayOf(0xFF000000.toInt(), 0xFF17191F.toInt(), 0xFF46505A.toInt(), 0xFF272935.toInt(), 0xFF0B0C10.toInt(), 0xFF26272D.toInt(), 0xFF050506.toInt())
private val DrumStops = floatArrayOf(0f, 0.14f, 0.36f, 0.56f, 0.8f, 0.93f, 1f)

/** Le boîtier et ses quatre rouleaux vides : les chiffres sont écrits par le widget. */
internal fun widgetCounterBackground(density: Float): Bitmap {
    val bitmap = Bitmap.createBitmap((COUNTER_WIDTH * density).toInt(), (COUNTER_HEIGHT * density).toInt(), Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap).apply { scale(density, density) }
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    val box = RectF(0.5f, 0.5f, COUNTER_WIDTH - 0.5f, COUNTER_HEIGHT - 0.5f)
    paint.color = 0xFF000000.toInt()
    canvas.drawRoundRect(box, 4f, 4f, paint)
    val top = (COUNTER_HEIGHT - DRUM_HEIGHT) / 2f
    for (center in DRUM_CENTERS) {
        val left = COUNTER_WIDTH / 2f + center - DRUM_WIDTH / 2f
        // Opaque : l'opacité des reflets du rouleau précédent atténuerait le dégradé.
        paint.color = 0xFF000000.toInt()
        paint.shader = LinearGradient(0f, top, 0f, top + DRUM_HEIGHT, DrumColors, DrumStops, Shader.TileMode.CLAMP)
        canvas.drawRect(left, top, left + DRUM_WIDTH, top + DRUM_HEIGHT, paint)
        paint.shader = null
        // Reflets sur les deux bords.
        paint.color = 0x3DA0ACBE
        canvas.drawRect(left, top, left + 1f, top + DRUM_HEIGHT, paint)
        paint.color = 0x24A0ACBE
        canvas.drawRect(left + DRUM_WIDTH - 1f, top, left + DRUM_WIDTH, top + DRUM_HEIGHT, paint)
    }
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1f
    paint.color = VinylArmMetalDim.toArgb()
    canvas.drawRoundRect(box, 4f, 4f, paint)
    return bitmap
}
