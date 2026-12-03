package org.vander.android.vinylify.feature.player

import android.text.format.DateFormat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.delay
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperSoft
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import org.vander.spotify.android.NowPlaying
import java.time.Instant
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin


/**
 * Mode nuit (page Lecteur paysage, planches « Épuré nuit » et « Nuit 1 » à « Nuit 5 ») : six
 * écrans parcourus d'un balayage vertical, en rouleau. Un potentiomètre LUMIÈRE, à la même place
 * sur tous, règle un voile noir posé sur tout l'écran.
 *
 * Le voile ne dépasse jamais [NIGHT_DIM_MAX] : l'heure reste lisible au plus sombre. Le
 * potentiomètre, au-dessus du voile, reste éclairé pour qu'on puisse toujours remonter. Le voile
 * appartient à cet écran : en le quittant, la luminosité redevient normale. L'écran reste allumé.
 */
@Composable
internal fun NightPlayer(
    dim: Float,
    onDimChange: (Float) -> Unit,
    screen: NightScreen,
    nowPlaying: NowPlaying,
    sounding: Boolean,
    sleep: SleepTimerState,
    onSleepMinutes: (Int) -> Unit,
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    swipe: Modifier,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val roll = rememberDrumRoll(screen) { from, to -> cycleStep(from, to) }
    Box(modifier) {
        // Le potentiomètre LUMIÈRE, posé à part au-dessus du voile, garde sa place sur tous les écrans.
        val content = Modifier.fillMaxSize().drumRoll(roll, RollAxis.Horizontal).padding(end = KNOB_SIZE + VotDimens.space20)
        when (roll.shown) {
            NightScreen.Deck -> NightDeck(turntable, titleRow, keys, swipe, content)
            NightScreen.Clock -> NightClock(nowPlaying, swipe, content)
            NightScreen.SleepTimer -> NightSleepTimer(sleep, onSleepMinutes, titleRow, keys, swipe, content)
            NightScreen.Amp -> NightAmp(nowPlaying, sounding, titleRow, keys, swipe, content)
            NightScreen.Tuner -> NightTuner(nowPlaying, titleRow, keys, swipe, content)
            NightScreen.Sleeve -> NightSleeve(nowPlaying, swipe, content)
        }
        NightVeil(dim, Modifier.matchParentSize().zIndex(1f))
        val floor = 1f - NIGHT_DIM_MAX
        val light = 1f - dim
        val position = ((light - floor) / NIGHT_DIM_MAX).coerceIn(0f, 1f)
        Knob(
            position = position,
            detents = DIMMER_DETENTS,
            label = stringResource(R.string.night_light),
            value = "${(light * 100).roundToInt()} %",
            onPositionChange = { onDimChange(NIGHT_DIM_MAX * (1f - it)) },
            modifier =
                Modifier
                    .zIndex(2f)
                    .align(Alignment.CenterEnd)
                    .padding(end = VotDimens.space14)
                    // Il s'assombrit avec la pièce sans descendre sous KNOB_MIN_ALPHA : c'est lui qu'il faut retrouver pour rallumer.
                    .graphicsLayer { alpha = KNOB_MIN_ALPHA + (1f - KNOB_MIN_ALPHA) * position },
        )
    }
}

/** Le voile déborde sur les marges de l'encoche et des barres, que l'écran laisse libres. */
@Composable
private fun NightVeil(
    dim: Float,
    modifier: Modifier,
) {
    val insets = WindowInsets.displayCutout.union(WindowInsets.systemBars).asPaddingValues()
    val direction = LocalLayoutDirection.current
    Box(
        modifier
            .layout { measurable, constraints ->
                val left = insets.calculateLeftPadding(direction).roundToPx()
                val top = insets.calculateTopPadding().roundToPx()
                val right = insets.calculateRightPadding(direction).roundToPx()
                val bottom = insets.calculateBottomPadding().roundToPx()
                val veil = measurable.measure(Constraints.fixed(constraints.maxWidth + left + right, constraints.maxHeight + top + bottom))
                layout(constraints.maxWidth, constraints.maxHeight) { veil.place(-left, -top) }
            }.background(Color.Black.copy(alpha = dim.coerceIn(0f, NIGHT_DIM_MAX))),
    )
}

/** Épuré nuit : la platine sur son socle, le titre, l'heure en rouleaux et les touches. */
@Composable
private fun NightDeck(
    turntable: TurntableSlot,
    titleRow: PartSlot,
    keys: PartSlot,
    swipe: Modifier,
    modifier: Modifier,
) {
    Row(
        modifier.padding(start = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space20),
    ) {
        Box(Modifier.fillMaxHeight().plinth().padding(horizontal = 12.dp, vertical = 12.dp)) {
            ClearedDeck(turntable, Modifier, Modifier.fillMaxHeight())
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .then(swipe)
                .padding(bottom = VotDimens.space8),
        ) {
            titleRow(Modifier)
            Spacer(Modifier.weight(1f))
            DrumClock(ClockDrumWidth, ClockDrumHeight, ClockDigitSize, Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.weight(1f))
            keys(Modifier)
        }
    }
}

internal val KNOB_SIZE = 72.dp
private val ClockDrumWidth = 52.dp
private val ClockDrumHeight = 80.dp
private val ClockDigitSize = 40.dp

/** L'heure murale, relue à chaque seconde pile. */
@Composable
internal fun rememberWallClock(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            now = System.currentTimeMillis()
        }
    }
    return now
}

/** L'heure et la minute à afficher, au format 12 ou 24 h du téléphone. */
@Composable
internal fun rememberClockTime(): Pair<Int, Int> {
    val time = Instant.ofEpochMilli(rememberWallClock()).atZone(ZoneId.systemDefault()).toLocalTime()
    val is24 = DateFormat.is24HourFormat(LocalContext.current)
    val hour = if (is24) time.hour else (time.hour % 12).let { if (it == 0) 12 else it }
    return hour to time.minute
}

/** L'heure sur quatre rouleaux. */
@Composable
internal fun DrumClock(
    drumWidth: Dp,
    drumHeight: Dp,
    digitSize: Dp,
    modifier: Modifier = Modifier,
) {
    val (hour, minute) = rememberClockTime()
    val spoken = stringResource(R.string.night_clock, "%d:%02d".format(hour, minute))
    DrumReadout(hour, minute, spoken, drumWidth, drumHeight, digitSize, modifier)
}

/** Deux paires de rouleaux séparées par deux points : « [left]:[right] ». */
@Composable
internal fun DrumReadout(
    left: Int,
    right: Int,
    spoken: String,
    drumWidth: Dp,
    drumHeight: Dp,
    digitSize: Dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(4.dp)
    val separator = with(LocalDensity.current) { (digitSize * 0.75f).toSp() }
    Row(
        modifier
            .background(Color.Black, shape)
            .border(1.dp, VinylArmMetalDim, shape)
            .padding(horizontal = drumWidth * 0.15f, vertical = drumHeight * 0.04f)
            .clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(drumWidth * 0.08f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Drum(left / 10, drumWidth, drumHeight, digitSize)
        Drum(left % 10, drumWidth, drumHeight, digitSize)
        Text(":", style = DeckLabelTextStyle.copy(fontSize = separator, lineHeight = separator), color = ClockSeparator)
        Drum(right / 10, drumWidth, drumHeight, digitSize)
        Drum(right % 10, drumWidth, drumHeight, digitSize)
    }
}

private val ClockSeparator = Color(0xFFAAAAAA)
private val KnobLight = Color(0xFFCED5DF)
private val KnobDark = Color(0xFF828B9C)
private val DetentOff = Color(0xFF33404F)
private val Amber = Color(0xFFF3BE96)

/** Course d'un potentiomètre : de -135° à +135°, en crans. */
private const val SWEEP_DEGREES = 270f
private const val DIMMER_DETENTS = 11

/** Opacité du potentiomètre LUMIÈRE au plancher : assez bas pour ne pas éblouir, assez haut pour le retrouver. */
private const val KNOB_MIN_ALPHA = 0.25f

/** Glisser sur cette hauteur parcourt toute la course. */
private val FULL_TURN_DRAG = 160.dp

/**
 * Potentiomètre façon façade hi-fi : on le tourne en glissant vers le haut ou le bas.
 * [position] va de 0 à 1 ; les [detents] crans s'allument jusqu'à elle.
 */
@Composable
internal fun Knob(
    position: Float,
    detents: Int,
    label: String,
    value: String,
    onPositionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentPosition by rememberUpdatedState(position)
    val currentChange by rememberUpdatedState(onPositionChange)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(VotDimens.space6)) {
        Canvas(
            Modifier
                .size(KNOB_SIZE)
                .pointerInput(Unit) {
                    val span = FULL_TURN_DRAG.toPx()
                    var start = 0f
                    var travelled = 0f
                    detectVerticalDragGestures(
                        onDragStart = {
                            start = currentPosition
                            travelled = 0f
                        },
                        onVerticalDrag = { change, delta ->
                            change.consume()
                            travelled -= delta
                            currentChange((start + travelled / span).coerceIn(0f, 1f))
                        },
                    )
                }.semantics {
                    contentDescription = label
                    stateDescription = value
                    progressBarRangeInfo = ProgressBarRangeInfo(position, 0f..1f, detents - 2)
                    setProgress { target ->
                        currentChange(target.coerceIn(0f, 1f))
                        true
                    }
                },
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f
            for (i in 0 until detents) {
                val at = i / (detents - 1f)
                val angle = ((-90f - SWEEP_DEGREES / 2f + at * SWEEP_DEGREES) * PI / 180f).toFloat()
                val dot = center + Offset(cos(angle), sin(angle)) * (outer - 3.dp.toPx())
                drawCircle(if (at <= position + 0.001f) Amber else DetentOff, radius = 2.dp.toPx(), center = dot)
            }
            val knob = outer - 10.dp.toPx()
            drawCircle(VinylInk, radius = knob + 2.dp.toPx(), center = center + Offset(0f, 2.dp.toPx()))
            drawCircle(Brush.linearGradient(listOf(KnobLight, KnobDark), start = center - Offset(knob, knob), end = center + Offset(knob, knob)), knob, center)
            drawCircle(Brush.linearGradient(listOf(KnobDark, KnobLight), start = center - Offset(knob, knob), end = center + Offset(knob, knob)), knob * 0.78f, center)
            rotate(-SWEEP_DEGREES / 2f + position * SWEEP_DEGREES, center) {
                drawLine(VinylCopper, center - Offset(0f, knob * 0.35f), center - Offset(0f, knob * 0.92f), strokeWidth = 3.dp.toPx())
            }
        }
        Text(label.uppercase(), style = DeckLabelTextStyle, color = VinylCopperSoft)
        Text(value, style = DeckLabelTextStyle, color = VinylTextMuted, modifier = Modifier.height(12.dp))
    }
}
