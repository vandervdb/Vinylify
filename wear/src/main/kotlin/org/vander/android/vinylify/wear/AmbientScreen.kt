package org.vander.android.vinylify.wear

import android.graphics.Paint
import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.wearprotocol.WearState
import org.vander.android.vinylify.wearprotocol.WearStatus
import java.util.Date

/** Décalages successifs, pour qu'aucun trait ne reste allumé au même endroit (marquage de l'écran). */
private val BURN_IN_SHIFTS = listOf(0 to 0, 3 to 0, 3 to 3, 0 to 3)

/**
 * La montre assoupie : fond noir, quelques sillons en filaire, l'heure et le titre.
 * [minute] change à chaque réveil d'une minute accordé par le système, et redessine l'heure.
 */
@Composable
fun AmbientScreen(
    state: WearState?,
    minute: Int,
) {
    val context = LocalContext.current
    val time = remember(minute) { DateFormat.getTimeFormat(context).format(Date()) }
    val titleFont = remember { context.resources.getFont(R.font.righteous) }
    val labelFont = remember { context.resources.getFont(R.font.michroma) }
    val playing = state?.takeIf { it.status == WearStatus.Playing }
    val (x, y) = BURN_IN_SHIFTS[minute % BURN_IN_SHIFTS.size]

    Canvas(Modifier.fillMaxSize().background(Color.Black).offset(x.dp, y.dp)) {
        val unit = size.width / DESIGN_SIZE
        listOf(195f, 130f, 116f).forEach { drawCircle(Groove, it * unit, style = Stroke(unit)) }
        drawCircle(Rim, 96f * unit, style = Stroke(unit))
        if (playing != null) {
            drawCurvedText(playing.title, atTop = true, textSize = 24f, color = Muted, font = titleFont)
            drawCurvedText(playing.artist.uppercase(), atTop = false, textSize = 12f, color = Muted, font = labelFont)
        }
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = 36f * unit
                textAlign = Paint.Align.CENTER
                typeface = labelFont
                color = TextPrimary.toArgb()
            }
        drawIntoCanvas { it.nativeCanvas.drawText(time, center.x, center.y + 13f * unit, paint) }
    }
}
