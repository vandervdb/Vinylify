package org.vander.android.vinylify.feature.player

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylOutlineStrong
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VotDimens

private val DRUM_WIDTH = 18.dp
private val DRUM_HEIGHT = 20.dp
private val DRUM_DIGIT_SIZE = 12.dp
private val LAMP_SIZE = 7.dp
private val LampOff = Color(0xFF33404F)
private val DrumDigit = Color(0xFFF3EFE6)
private val DrumSeparator = Color(0xFFAAAAAA)
private val CapShape = RoundedCornerShape(2.dp)

/** Un rouleau dépasse un peu son chiffre avant de s'y caler. */
private val DRUM_EASING = CubicBezierEasing(0.3f, 1.5f, 0.5f, 1f)
private const val DRUM_ROLL_MS = 350

private val DrumBackground = Brush.verticalGradient(0f to Color.Black, 0.45f to Color(0xFF363F4C), 1f to Color.Black)

/** Ombre et reflet par-dessus le chiffre, pour que le rouleau paraisse bombé. */
private val DrumGloss =
    Brush.verticalGradient(
        0f to Color.Black.copy(alpha = 0.8f),
        0.22f to Color.Black.copy(alpha = 0.25f),
        0.38f to Color.White.copy(alpha = 0.13f),
        0.52f to Color.White.copy(alpha = 0.03f),
        0.76f to Color.Black.copy(alpha = 0.28f),
        1f to Color.Black.copy(alpha = 0.8f),
    )

/**
 * Chiffres des rouleaux pour [ms] : les minutes sur deux chiffres au moins, davantage pour un
 * titre de plus de 99 minutes, puis les secondes sur deux.
 */
internal fun counterDigits(ms: Long): Pair<List<Int>, List<Int>> {
    val totalSeconds = ms.coerceAtLeast(0) / 1_000
    fun digits(value: Long) = value.toString().padStart(2, '0').map { it.digitToInt() }
    return digits(totalSeconds / 60) to digits(totalSeconds % 60)
}

/** Voyant d'état, compteur à rouleaux du temps écoulé et durée du titre. */
@Composable
fun TapeCounterRow(
    positionMs: Long,
    duration: String,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Deux côtés de même poids : le compteur reste au centre quelle que soit leur largeur.
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            Row(
                Modifier.background(VinylSurfaceHigh, CapShape).padding(horizontal = VotDimens.space6, vertical = VotDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space6),
            ) {
                Lamp(lit = playing)
                Text(
                    stringResource(if (playing) R.string.deck_state_playing else R.string.deck_state_paused),
                    style = DeckLabelTextStyle,
                    color = VinylTextMuted,
                    maxLines = 1,
                )
            }
        }
        TapeCounter(positionMs)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            Text(
                duration,
                style = DeckLabelTextStyle,
                color = VinylTextMuted,
                modifier = Modifier.background(VinylSurfaceHigh, CapShape).padding(horizontal = VotDimens.space6, vertical = VotDimens.space4),
            )
        }
    }
}

@Composable
private fun Lamp(lit: Boolean) {
    Box(
        Modifier
            .size(LAMP_SIZE)
            .drawBehind { if (lit) drawCircle(VinylCopper.copy(alpha = 0.45f), radius = size.width) }
            .background(if (lit) VinylCopperSoft else LampOff, CircleShape),
    )
}

@Composable
private fun TapeCounter(positionMs: Long) {
    val (minutes, seconds) = counterDigits(positionMs)
    val spoken = stringResource(R.string.deck_elapsed, formatTime(positionMs))
    val shape = RoundedCornerShape(3.dp)
    Row(
        Modifier
            .background(Color.Black, shape)
            .border(1.dp, VinylArmMetalDim, shape)
            .padding(horizontal = 5.dp, vertical = 1.dp)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        minutes.forEach { Drum(it) }
        Text(":", style = DeckLabelTextStyle, color = DrumSeparator)
        seconds.forEach { Drum(it) }
    }
}

/** Un rouleau : les chiffres défilent verticalement jusqu'à [digit]. Taille du compteur par défaut, plus grande pour l'horloge. */
@Composable
internal fun Drum(
    digit: Int,
    width: Dp = DRUM_WIDTH,
    height: Dp = DRUM_HEIGHT,
    digitSize: Dp = DRUM_DIGIT_SIZE,
) {
    val turned by animateFloatAsState(digit.toFloat(), tween(DRUM_ROLL_MS, easing = DRUM_EASING), label = "drum")
    // Taille liée au rouleau et non à la police du système : un chiffre agrandi déborderait.
    val fontSize = with(LocalDensity.current) { digitSize.toSp() }
    Box(
        Modifier
            .size(width, height)
            .clipToBounds()
            .background(DrumBackground)
            .drawWithContent {
                drawContent()
                drawRect(DrumGloss)
            }.border(0.5.dp, VinylOutlineStrong),
        contentAlignment = Alignment.Center,
    ) {
        for (value in 0..9) {
            // Seuls les chiffres voisins de la fenêtre sont composés.
            if (value - turned in -1.5f..1.5f) {
                Text(
                    value.toString(),
                    style = DeckLabelTextStyle.copy(fontSize = fontSize, lineHeight = fontSize, letterSpacing = 0.sp),
                    color = DrumDigit,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.graphicsLayer { translationY = (value - turned) * height.toPx() },
                )
            }
        }
    }
}
