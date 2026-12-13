package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.vander.android.vinylify.designsystem.VinylDiscGroove
import org.vander.android.vinylify.designsystem.VinylDiscRim
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh

private val PlinthShape = RoundedCornerShape(12.dp)

/**
 * Socle en relief : il pose sur une épaisseur sombre de 6 dp et porte une ombre large ;
 * l'arête du haut accroche la lumière.
 */
fun Modifier.plinth(): Modifier =
    drawBehind {
        val radius = CornerRadius(12.dp.toPx())
        drawRoundRect(VinylInk, topLeft = Offset(0f, 6.dp.toPx()), size = size, cornerRadius = radius)
    }.shadow(18.dp, PlinthShape, clip = false, ambientColor = Color.Black, spotColor = Color.Black)
        .background(Brush.verticalGradient(listOf(VinylDiscGroove, VinylSurfaceHigh)), PlinthShape)
        .border(1.dp, VinylDiscRim, PlinthShape)
        .drawWithContent {
            drawContent()
            val inset = 12.dp.toPx()
            drawLine(Color.White.copy(alpha = 0.12f), Offset(inset, 1.dp.toPx()), Offset(size.width - inset, 1.dp.toPx()), 1.dp.toPx())
        }
