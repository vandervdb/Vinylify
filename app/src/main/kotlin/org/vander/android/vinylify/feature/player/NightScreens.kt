package org.vander.android.vinylify.feature.player

import org.vander.android.vinylify.feature.link
import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.feature.albumLink
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylDiscDeep
import org.vander.android.vinylify.designsystem.VinylDiscGrooveHi
import org.vander.android.vinylify.designsystem.VinylDiscHole
import org.vander.android.vinylify.designsystem.VinylDiscRim
import org.vander.android.vinylify.designsystem.VinylSurface
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextPrimary
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.util.largeCoverRequest
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.android.NowPlaying
import kotlin.math.roundToInt

// Les cinq écrans nuit de la maquette (« Nuit 1 » à « Nuit 5 », page Lecteur paysage). Chacun
// laisse à droite la place du potentiomètre LUMIÈRE, posé par NightPlayer.

/** Nuit 1 : l'heure seule, sur quatre rouleaux géants, et le titre dans un bandeau en bas. */
@Composable
internal fun NightClock(
    nowPlaying: NowPlaying,
    swipe: Modifier,
    modifier: Modifier,
) {
    Column(
        modifier.then(swipe).padding(start = 24.dp, top = 16.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Quatre rouleaux, les deux points et les marges du boîtier tiennent dans la largeur.
            val drumWidth = minOf(maxHeight * 0.9f * DRUM_RATIO, maxWidth / 5.2f)
            val drumHeight = drumWidth / DRUM_RATIO
            DrumClock(drumWidth, drumHeight, drumHeight * 0.52f)
        }
        Spacer(Modifier.height(VotDimens.space12))
        NowPlayingBand(nowPlaying, Modifier.fillMaxWidth())
    }
}

/** Largeur sur hauteur d'un rouleau de l'horloge. */
private const val DRUM_RATIO = 0.6f

/** Le boîtier entier mesuré en rouleaux : les quatre, les deux points et les marges. */
private const val CLOCK_WIDTH_IN_DRUMS = 4.8f
private const val CLOCK_HEIGHT_IN_DRUMS = 1.08f

@Composable
private fun NowPlayingBand(
    nowPlaying: NowPlaying,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier
            .height(44.dp)
            .background(VinylSurface, shape)
            .border(1.dp, BandOutline, shape)
            .padding(horizontal = VotDimens.space14),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space14),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).shadow(6.dp, CircleShape, ambientColor = VinylCopper, spotColor = VinylCopper).background(VinylCopperSoft, CircleShape))
        Text(
            nowPlaying.title.uppercase(),
            style = DeckLabelTextStyle.copy(fontSize = 11.sp, letterSpacing = 1.4.sp),
            color = VinylTextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).link(albumLink(nowPlaying.albumId)),
        )
        Text(
            nowPlaying.artist.uppercase(),
            style = DeckLabelTextStyle.copy(fontSize = 9.sp, letterSpacing = 1.2.sp),
            color = VinylTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.link(artistLink(nowPlaying.artistId)),
        )
    }
}

private val BandOutline = Color(0xFF252D3A)

/**
 * Nuit 2 : minuterie de veille. Le potentiomètre DURÉE va d'arrêtée à 60 min par crans de 5 ;
 * le tourner relance le compte à rebours. À zéro, la lecture se met en pause (voir [SleepTimer]).
 */
@Composable
internal fun NightSleepTimer(
    sleep: SleepTimerState,
    onSleepMinutes: (Int) -> Unit,
    titleRow: PartSlot,
    keys: PartSlot,
    swipe: Modifier,
    modifier: Modifier,
) {
    Row(
        modifier.padding(start = 24.dp, top = 12.dp, bottom = VotDimens.space8),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space20),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).fillMaxHeight().then(swipe)) {
            Row(horizontalArrangement = Arrangement.spacedBy(VotDimens.space14), verticalAlignment = Alignment.CenterVertically) {
                val running = sleep.endsAtMs != null
                val now = rememberWallClock()
                val remaining = sleep.endsAtMs?.let { ((it - now + 999) / 1_000).coerceAtLeast(0) } ?: 0L
                val minutes = (remaining / 60).toInt().coerceAtMost(99)
                val seconds = (remaining % 60).toInt()
                Column {
                    Text(
                        stringResource(if (running) R.string.night_sleep_in else R.string.night_sleep_off).uppercase(),
                        style = DeckLabelTextStyle,
                        color = VinylCopperSoft,
                    )
                    Spacer(Modifier.height(VotDimens.space6))
                    DrumReadout(
                        minutes,
                        seconds,
                        if (running) stringResource(R.string.night_sleep_remaining, minutes, seconds) else stringResource(R.string.night_sleep_off),
                        drumWidth = 22.dp,
                        drumHeight = 34.dp,
                        digitSize = 17.dp,
                    )
                }
                titleRow(Modifier.weight(1f))
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(vertical = VotDimens.space12), contentAlignment = Alignment.Center) {
                // Largeur et hauteur se règlent séparément : les rouleaux remplissent toute la place.
                val drumWidth = maxWidth / CLOCK_WIDTH_IN_DRUMS
                val drumHeight = maxHeight / CLOCK_HEIGHT_IN_DRUMS
                DrumClock(drumWidth, drumHeight, minOf(drumHeight * 0.6f, drumWidth * 0.87f))
            }
            keys(Modifier)
        }
        val steps = SleepTimer.MAX_MINUTES / SleepTimer.STEP_MINUTES
        Knob(
            position = sleep.minutes / SleepTimer.MAX_MINUTES.toFloat(),
            detents = steps + 1,
            label = stringResource(R.string.night_duration),
            value = if (sleep.minutes == 0) stringResource(R.string.night_sleep_none) else stringResource(R.string.night_minutes, sleep.minutes),
            onPositionChange = { position ->
                val minutes = (position * steps).roundToInt() * SleepTimer.STEP_MINUTES
                if (minutes != sleep.minutes) onSleepMinutes(minutes)
            },
        )
    }
}

/** Nuit 3 : façade d'ampli dans le noir, les deux VU en grand et l'heure en petits rouleaux au-dessus. */
@Composable
internal fun NightAmp(
    nowPlaying: NowPlaying,
    sounding: Boolean,
    titleRow: PartSlot,
    keys: PartSlot,
    swipe: Modifier,
    modifier: Modifier,
) {
    Column(
        modifier.then(swipe).padding(start = 24.dp, top = 10.dp, bottom = VotDimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DrumClock(26.dp, 40.dp, 20.dp)
        Spacer(Modifier.height(VotDimens.space8))
        val vu = rememberVuMeterState(playing = !nowPlaying.isPaused, sounding = sounding, track = nowPlaying.track)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            // VuDials prend toute la largeur donnée : on la borne pour que la hauteur tienne aussi.
            val aspect = vuDialsAspect(BOTH_CHANNELS.size, VU_TALL_FACE)
            VuDials(vu, BOTH_CHANNELS, Modifier.width(minOf(maxWidth, maxHeight * aspect)), faceHeight = VU_TALL_FACE)
        }
        Spacer(Modifier.height(VotDimens.space12))
        BottomBar(titleRow, keys)
    }
}

/** Le titre à gauche, les touches à droite, sur une ligne. */
@Composable
private fun BottomBar(
    titleRow: PartSlot,
    keys: PartSlot,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(VotDimens.space20), verticalAlignment = Alignment.Bottom) {
        titleRow(Modifier.weight(0.8f))
        keys(Modifier.weight(1.2f))
    }
}

/**
 * Nuit 4 : cadran de tuner. L'aiguille parcourt l'échelle de fréquence au fil du titre ; l'heure
 * est en chiffres ambre de radio-réveil.
 */
@Composable
internal fun NightTuner(
    nowPlaying: NowPlaying,
    titleRow: PartSlot,
    keys: PartSlot,
    swipe: Modifier,
    modifier: Modifier,
) {
    Column(
        modifier.then(swipe).padding(start = 24.dp, top = 12.dp, bottom = VotDimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RadioClock()
        Spacer(Modifier.weight(1f))
        val position = rememberLivePosition(nowPlaying)
        val duration = nowPlaying.durationMs.coerceAtLeast(1)
        // Un écart de plus avec le potentiomètre LUMIÈRE, que le cadran frôlait.
        val dialWidth = Modifier.fillMaxWidth().padding(end = VotDimens.space20)
        TunerDial((position.toFloat() / duration).coerceIn(0f, 1f), dialWidth.height(64.dp))
        Spacer(Modifier.height(VotDimens.space6))
        Row(dialWidth, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(position), style = DeckLabelTextStyle, color = VinylTextSecondary)
            Text(stringResource(R.string.night_tuner_band), style = DeckLabelTextStyle, color = VinylTextSecondary)
            Text(formatTime(duration), style = DeckLabelTextStyle, color = VinylTextSecondary)
        }
        Spacer(Modifier.weight(1f))
        BottomBar(titleRow, keys)
    }
}

@Composable
private fun RadioClock() {
    val (hour, minute) = rememberClockTime()
    val time = "%02d:%02d".format(hour, minute)
    val spoken = stringResource(R.string.night_clock, "%d:%02d".format(hour, minute))
    val shape = RoundedCornerShape(4.dp)
    Text(
        time,
        style =
            DeckLabelTextStyle.copy(
                fontSize = 52.sp,
                lineHeight = 64.sp,
                letterSpacing = 2.sp,
                shadow = Shadow(RadioGlow, blurRadius = 24f),
            ),
        color = RadioAmber,
        modifier =
            Modifier
                .background(RadioFace, shape)
                .border(1.dp, RadioRim, shape)
                .padding(horizontal = VotDimens.space14, vertical = 2.dp)
                .clearAndSetSemantics { contentDescription = spoken },
    )
}

private val RadioAmber = Color(0xFFFF8A3D)
private val RadioGlow = Color(0xB3FF7828)
private val RadioFace = Color(0xFF120A06)
private val RadioRim = Color(0xFF3A2414)
private val TunerScale = Color(0xFFC98A3E)
private val TunerNeedle = Color(0xFFFF5A2A)

/** Les fréquences de l'échelle, de 88 à 108 MHz : un décor, l'aiguille suit le titre. */
private val Frequencies = (88..108 step 2).toList()

@Composable
private fun TunerDial(
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val labelStyle = DeckLabelTextStyle.copy(fontSize = 9.sp, color = VinylCopperSoft)
    val labels = remember(measurer) { Frequencies.map { measurer.measure(it.toString(), labelStyle) } }
    val shape = RoundedCornerShape(4.dp)
    Canvas(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(TunerTop, TunerBottom)))
            .border(1.dp, VinylDiscRim, shape)
            .semantics { contentDescription = "${(progress * 100).roundToInt()} %" },
    ) {
        val inset = 18.dp.toPx()
        val width = size.width - 2 * inset
        val base = size.height * 0.42f
        for (i in 0..50) {
            val x = inset + width * i / 50f
            val tall = if (i % 5 == 0) 14.dp.toPx() else 7.dp.toPx()
            drawLine(TunerScale, Offset(x, base - tall), Offset(x, base), strokeWidth = 1.dp.toPx())
        }
        labels.forEachIndexed { i, label ->
            val x = inset + width * i / (labels.size - 1f)
            drawText(label, topLeft = Offset(x - label.size.width / 2f, base + 6.dp.toPx()))
        }
        val needle = inset + width * progress
        drawLine(TunerNeedle.copy(alpha = 0.35f), Offset(needle, 4.dp.toPx()), Offset(needle, size.height - 4.dp.toPx()), strokeWidth = 6.dp.toPx())
        drawLine(TunerNeedle, Offset(needle, 4.dp.toPx()), Offset(needle, size.height - 4.dp.toPx()), strokeWidth = 2.dp.toPx())
    }
}

private val TunerTop = Color(0xFF1A120C)
private val TunerBottom = Color(0xFF0F0A07)

/**
 * Nuit 5 : la pochette en grand, désaturée, le disque qui en dépasse et tourne lentement pendant
 * la lecture ; l'heure discrète dans un coin.
 */
@Composable
internal fun NightSleeve(
    nowPlaying: NowPlaying,
    swipe: Modifier,
    modifier: Modifier,
) {
    Row(modifier.then(swipe).padding(start = 24.dp, top = 16.dp, bottom = 16.dp)) {
        Box(Modifier.fillMaxHeight().aspectRatio(SLEEVE_AND_DISC, matchHeightConstraintsFirst = true)) {
            SpinningDisc(playing = !nowPlaying.isPaused, Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true).align(Alignment.CenterEnd))
            // Désaturée et assombrie : une pochette blanche éclairerait la pièce.
            val desaturate =
                remember {
                    val dimmed = ColorMatrix().apply { setToScale(SLEEVE_BRIGHTNESS, SLEEVE_BRIGHTNESS, SLEEVE_BRIGHTNESS, 1f) }
                    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(SLEEVE_SATURATION) }.apply { timesAssign(dimmed) })
                }
            AsyncImage(
                model = largeCoverRequest(LocalContext.current, spotifyImageUrl(nowPlaying.coverImageUri)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = desaturate,
                modifier =
                    Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f, matchHeightConstraintsFirst = true)
                        .shadow(18.dp, RoundedCornerShape(4.dp), ambientColor = Color.Black, spotColor = Color.Black)
                        .clip(RoundedCornerShape(4.dp))
                        .background(VinylDiscDeep),
            )
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxHeight().width(150.dp), horizontalAlignment = Alignment.End) {
            val (hour, minute) = rememberClockTime()
            Text(
                "%02d:%02d".format(hour, minute),
                style = DeckLabelTextStyle.copy(fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = 2.sp),
                color = VinylTextPrimary.copy(alpha = 0.55f),
                modifier = Modifier.clearAndSetSemantics { },
            )
            Spacer(Modifier.weight(1f))
            Text(
                nowPlaying.title,
                style = MaterialTheme.typography.titleMedium,
                color = VinylTextEmphasis,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.link(albumLink(nowPlaying.albumId)),
            )
            Text(nowPlaying.artist, style = MaterialTheme.typography.bodySmall, color = VinylTextSecondary, textAlign = TextAlign.End, maxLines = 1, modifier = Modifier.link(artistLink(nowPlaying.artistId)))
        }
    }
}

/** La pochette et le disque qui en dépasse de moitié. */
private const val SLEEVE_AND_DISC = 1.5f
private const val SLEEVE_SATURATION = 0.45f
private const val SLEEVE_BRIGHTNESS = 0.75f

/** Un tour en huit secondes : bien plus lent qu'un 33 tours, pour ne pas attirer l'œil la nuit. */
private const val DISC_TURN_MS = 8_000

@Composable
private fun SpinningDisc(
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    val turn = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) {
            turn.animateTo(turn.value + 360f, tween(DISC_TURN_MS, easing = LinearEasing))
        }
    }
    Canvas(modifier.clearAndSetSemantics { }) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f
        drawCircle(VinylDiscDeep, radius, center)
        var groove = radius * 0.36f
        while (groove < radius * 0.95f) {
            drawCircle(VinylDiscGrooveHi, groove, center, style = Stroke(1f))
            groove += radius * 0.055f
        }
        rotate(turn.value, center) {
            drawCircle(VinylCopper.copy(alpha = 0.75f), radius * 0.28f, center)
            // Un repère sur l'étiquette, pour voir le disque tourner.
            drawCircle(VinylArmMetalDim, radius * 0.03f, center + Offset(0f, -radius * 0.2f))
        }
        drawCircle(VinylDiscHole, radius * 0.02f, center)
    }
}
