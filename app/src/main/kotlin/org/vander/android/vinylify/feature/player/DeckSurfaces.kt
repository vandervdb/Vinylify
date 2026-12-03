package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

// Habillages des maquettes paysage C à H (canevas, page « Lecteur paysage »).
private val Metal = Color(0xFF828B9C)
private val PanelEdge = Color(0xFF252D3A)

private val PlinthShape = RoundedCornerShape(12.dp)
private val PanelShape = RoundedCornerShape(10.dp)
private val RingShape = RoundedCornerShape(12.dp)

/** Arête métal brossé : claire en haut à gauche, sombre au milieu, reprise en bas à droite. */
private val MetalRing = Brush.linearGradient(0f to Metal, 0.55f to VinylSurfaceHigh, 1f to VinylDiscRim)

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

/**
 * Panneau en creux : fond noir, ombre portée vers l'intérieur depuis le haut. [outlined] le cercle
 * d'une arête de métal (G, H) au lieu d'un simple filet.
 */
fun Modifier.recessed(outlined: Boolean): Modifier {
    val frame =
        if (outlined) {
            background(MetalRing, RingShape).padding(2.dp)
        } else {
            border(1.dp, PanelEdge, PanelShape)
        }
    return frame
        .clip(PanelShape)
        .background(VinylInk)
        .drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.85f), 1f to Color.Transparent, endY = 12.dp.toPx()))
        }
}

/** Rail métal vertical entre la platine et le reste (C, D). */
@Composable
fun MetalRail(modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(4.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
            .background(Brush.horizontalGradient(listOf(VinylSurfaceHigh, Metal, VinylSurfaceHigh)), RoundedCornerShape(2.dp)),
    )
}
