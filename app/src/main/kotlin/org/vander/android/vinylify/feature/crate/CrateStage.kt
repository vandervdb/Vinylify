package org.vander.android.vinylify.feature.crate

import org.vander.android.vinylify.navigation.CRATE_TO_PLAYER_MS
import org.vander.android.vinylify.navigation.CRATE_COVER_KEY
import org.vander.android.vinylify.navigation.PLAYER_DISC_KEY
import org.vander.android.vinylify.navigation.sharedCover
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import coil.compose.AsyncImage
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.designsystem.GrooveFontFamily
import org.vander.android.vinylify.designsystem.VinylArmMetal
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylDiscBase
import org.vander.android.vinylify.designsystem.VinylDiscGroove
import org.vander.android.vinylify.designsystem.VinylDiscGrooveHi
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.util.largeCoverRequest

private val STAGE_WIDTH = 320.dp
private val STAGE_HEIGHT = 200.dp
internal val SLEEVE = 176.dp
private val SLEEVE_X = 12.dp
private val SLEEVE_Y = 16.dp
private val DISC = 170.dp

/** Sortie du disque hors de sa pochette. */
internal val DISC_SLIDE = 120.dp
private val RIM_Y = 178.dp
private val RIM_HEIGHT = 16.dp
private val RimShadow = 5.dp
private val SleeveShape = RoundedCornerShape(4.dp)
private val RimShape = RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
private val BronzeLight = Color(0xFF96603A)
private val BronzeDark = Color(0xFF633F29)
private val BronzeRing = Color(0xFF9A6A45)
private val Cardboard = Brush.linearGradient(listOf(Color(0xFF4A3F35), Color(0xFF2B241F)))
private val CardboardInk = Color(0xFFFFF6EA)

/** Pochettes rangées derrière la première, de la plus lointaine à la plus proche. */
private val BACK_SLEEVES =
    listOf(
        Triple(30.dp, 0.dp, Color(0xFF33242C)),
        Triple(24.dp, 5.dp, Color(0xFF1D3A2F)),
        Triple(18.dp, 10.dp, Color(0xFF5A3320)),
    )

/**
 * Le bac et ses mouvements : le tirage feuilleté, et le doigt qui rabat ou relève une pochette.
 *
 * @param riffle pochettes du tirage en cours, voir [CrateUiState.riffle].
 * @param onDrawn appelé une fois la dernière pochette révélée et le disque ressorti.
 * @param motion mouvements du bac, tenus par l'écran pour qu'il puisse tirer le disque avant d'ouvrir le Lecteur.
 * @param onStep le doigt a feuilleté d'un disque, en avant (1) ou en arrière (-1).
 */
@Composable
internal fun CrateStage(
    records: List<CrateRecord>,
    current: CrateRecord?,
    riffle: List<CrateRecord>?,
    onDrawn: () -> Unit,
    onStep: (Int) -> Unit,
    motion: CrateMotion,
    modifier: Modifier = Modifier,
) {
    CrateMotionEffects(motion, records, current, riffle, onDrawn)
    CrateFrame(current, modifier, discOut = { motion.discOut.value }) { placed ->
        FlippingSleeve(motion, records, current, riffle != null, onStep, placed)
    }
}

/**
 * Le bac : des pochettes dressées derrière une barre argentée, la première laissant sortir son
 * disque. Dessiné à une taille fixe, réduit d'un bloc sur les écrans plus étroits.
 *
 * @param record le disque posé ; `null` laisse le bac sans pochette devant.
 * @param discOut part du disque sortie de sa pochette, de 0 à 1.
 * @param sleeve ce qui occupe la place de la première pochette.
 */
@Composable
private fun CrateFrame(
    record: CrateRecord?,
    modifier: Modifier,
    discOut: () -> Float,
    sleeve: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        val scale = min(maxWidth, STAGE_WIDTH) / STAGE_WIDTH
        Box(Modifier.height(STAGE_HEIGHT * scale), contentAlignment = Alignment.TopCenter) {
            Box(
                Modifier
                    .wrapContentSize(Alignment.TopCenter, unbounded = true)
                    .size(STAGE_WIDTH, STAGE_HEIGHT)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    },
            ) {
                BACK_SLEEVES.forEach { (x, y, color) -> Box(Modifier.offset(x, y).size(SLEEVE).background(color, SleeveShape)) }
                if (record != null) {
                    Disc(
                        Modifier
                            .offset(SLEEVE_X + (SLEEVE - DISC) / 2, SLEEVE_Y + (SLEEVE - DISC) / 2)
                            // En décalage de mise en page et non en `graphicsLayer` : la position partagée avec le Lecteur
                            // est celle du disque sorti, pas celle du disque encore dans sa pochette.
                            .offset { IntOffset((DISC_SLIDE.toPx() * discOut()).roundToInt(), 0) }
                            .sharedCover(PLAYER_DISC_KEY, CRATE_TO_PLAYER_MS)
                            .size(DISC),
                    )
                }
                sleeve(Modifier.offset(SLEEVE_X, SLEEVE_Y).sharedCover(CRATE_COVER_KEY, CRATE_TO_PLAYER_MS).size(SLEEVE))
                Rim()
            }
        }
    }
}

/** La barre argentée qui retient les pochettes, avec son ombre noire. */
@Composable
private fun Rim() {
    Box(Modifier.offset(y = RIM_Y + RimShadow).fillMaxWidth().height(RIM_HEIGHT).background(Color.Black, RimShape))
    Box(
        Modifier
            .offset(y = RIM_Y)
            .fillMaxWidth()
            .height(RIM_HEIGHT)
            .background(Brush.verticalGradient(listOf(VinylArmMetal, VinylArmMetalDim)), RimShape),
    )
}

/** La face d'une pochette : la pochette de l'album, ou un carton portant le titre s'il n'y en a pas. */
@Composable
internal fun Sleeve(
    record: CrateRecord,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    Box(modifier.shadow(8.dp, SleeveShape).clip(SleeveShape).background(Cardboard)) {
        // Sous l'image : visible tant qu'elle manque, hors ligne par exemple.
        Text(
            record.title,
            fontFamily = GrooveFontFamily,
            color = CardboardInk,
            maxLines = 4,
            modifier = Modifier.padding(12.dp),
        )
        if (record.coverUrl != null) {
            AsyncImage(
                model = largeCoverRequest(context, record.coverUrl),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** Disque noir à étiquette bronze. */
@Composable
private fun Disc(modifier: Modifier) {
    Canvas(modifier) {
        val unit = size.minDimension / DISC.value
        val radius = size.minDimension / 2
        drawCircle(VinylDiscBase, radius)
        drawCircle(VinylDiscGrooveHi, radius - unit / 2, style = Stroke(unit))
        listOf(74f, 63f, 52f, 42f).forEach { drawCircle(VinylDiscGroove, it * unit, style = Stroke(unit)) }
        // Reflet fixe, qui rend visible la sortie du disque.
        drawArc(Color.White.copy(alpha = 0.08f), startAngle = -48f, sweepAngle = 34f, useCenter = true)
        val label = Brush.radialGradient(listOf(BronzeLight, BronzeDark), center - Offset(8 * unit, 12 * unit), 46 * unit)
        drawCircle(label, 31 * unit)
        drawCircle(BronzeRing.copy(alpha = 0.55f), 27 * unit, style = Stroke(unit))
        drawCircle(VinylArmMetal, 4 * unit)
        drawCircle(VinylInk, 1.5f * unit)
    }
}
