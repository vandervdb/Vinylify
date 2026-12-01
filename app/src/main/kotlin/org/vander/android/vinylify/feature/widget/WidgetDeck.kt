package org.vander.android.vinylify.feature.widget

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.vander.android.vinylify.designsystem.VinylDiscBase
import org.vander.android.vinylify.designsystem.VinylDiscGroove
import org.vander.android.vinylify.designsystem.VinylGradEnd
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import org.vander.android.vinylify.designsystem.component.drawTonearm
import org.vander.android.vinylify.designsystem.component.needleRadiusAt
import org.vander.android.vinylify.feature.player.drawPlatter

/** Largeur de l'image, en pixels : nette sur un widget, sans alourdir l'envoi au lanceur. */
private const val IMAGE_WIDTH = 720

/** Marges autour de la platine, en cotes de [Deck] : le contrepoids du bras en déborde. */
private const val MARGIN_TOP = 36f
private const val MARGIN_END = 8f

/** Étiquette et axe, puis la languette : ce qu'elle cache sous la pochette et ce qui en dépasse. */
private const val LABEL_RADIUS = 32f
private const val AXLE_RADIUS = 5f
private const val TAB_UNDER = 10f
private const val TAB_OUT = 24f
private const val TAB_INSET = 8f
private const val TAB_TEXT = 13f
private const val TAB_INK = 0xFF2A2118.toInt()

private val GROOVES = listOf(46f, 58f, 70f, 82f, 94f)

/**
 * La platine entière du Lecteur, figée : plateau, disque, pochette et bras.
 *
 * @param progress avancement du titre, `null` : bras au repos, repères éteints.
 */
internal fun widgetDeck(
    cover: Bitmap?,
    progress: Float?,
    tab: String,
    tabFont: Typeface?,
    linked: Boolean = true,
): Bitmap {
    val unit = IMAGE_WIDTH / (Deck.WIDTH + MARGIN_END)
    val image = ImageBitmap(IMAGE_WIDTH, ((Deck.HEIGHT + MARGIN_TOP) * unit).toInt())
    val size = Size(image.width.toFloat(), image.height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), size) {
        // La zone restante a les proportions de [Deck], dont se déduisent les cotes du bras.
        inset(left = 0f, top = MARGIN_TOP * unit, right = MARGIN_END * unit, bottom = 0f) {
            drawPlatter(drift = 0f, playing = progress != null)
            val radius = Deck.DISC / 2f * unit
            val center = Offset(Deck.DISC_RIGHT * unit - radius, Deck.DISC_BOTTOM * unit - radius)
            drawCircle(VinylDiscBase, Deck.VINYL / 2f * unit, center)
            for (groove in GROOVES) drawCircle(VinylDiscGroove, groove * unit, center, style = Stroke(unit))
            val vinyl = Deck.VINYL / 2f * unit
            drawArc(
                Color(SHEEN),
                SHEEN_START,
                SHEEN_SWEEP,
                useCenter = true,
                topLeft = center - Offset(vinyl, vinyl),
                size = Size(vinyl * 2f, vinyl * 2f),
            )
            drawIntoCanvas { drawRecordLabel(it.nativeCanvas, center.x, center.y, LABEL_RADIUS * unit, AXLE_RADIUS * unit, linked) }

            val side = Deck.COVER * unit
            val top = (Deck.COVER_BOTTOM - Deck.COVER) * unit
            val sleeve = Path().apply { addRoundRect(RoundRect(0f, top, side, top + side, CornerRadius(4f * unit))) }
            // La languette de la sous-pochette, avec son titre écrit de haut en bas.
            drawRoundRect(
                Color(SLEEVE_PAPER),
                topLeft = Offset(side - TAB_UNDER * unit, top + TAB_INSET * unit),
                size = Size((TAB_UNDER + TAB_OUT) * unit, side - 2f * TAB_INSET * unit),
                cornerRadius = CornerRadius(4f * unit),
            )
            drawIntoCanvas {
                val text =
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = TAB_INK
                        textSize = TAB_TEXT * unit
                        textAlign = Paint.Align.CENTER
                        letterSpacing = 0.15f
                        typeface = tabFont
                    }
                val x = side + TAB_OUT / 2f * unit
                val y = top + side / 2f
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.rotate(90f, x, y)
                // La ligne de base est placée pour que les capitales tombent au milieu de la languette.
                canvas.drawText(tab, x, y + TAB_TEXT * unit * 0.36f, text)
                canvas.restore()
            }
            clipPath(sleeve) {
                if (cover != null) {
                    drawImage(
                        cover.asImageBitmap(),
                        dstOffset = IntOffset(0, top.toInt()),
                        dstSize = IntSize(side.toInt(), side.toInt()),
                    )
                } else {
                    drawRect(VinylGradEnd, Offset(0f, top), Size(side, side))
                }
            }
            drawTonearm(needleRadiusAt(progress), lift = if (progress == null) 1f else 0f)
        }
    }
    return image.asAndroidBitmap()
}
