package org.vander.android.vinylify.feature.player

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.MutableState
import androidx.compose.foundation.Canvas
import kotlin.random.Random
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import android.content.Context
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.DisposableEffect
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.clickable
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import android.os.SystemClock
import android.content.pm.PackageManager
import android.media.AudioManager
import android.Manifest
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import kotlinx.coroutines.delay
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// Cotes en unités de la maquette : deux cadrans côte à côte dans un bloc 310 x 56.
private const val METERS_HEIGHT = 56f
private const val DIAL_WIDTH = 152f
private const val DIAL_STEP = 158f
private const val FRAME = 4f
private const val ARC_RADIUS = 76f
private const val ARC_CENTER_Y = 93f
private const val SCALE_START = -2.3f
private const val SCALE_SWEEP = 1.46f
private const val RED_START = -1.15f
private const val SCALE_END = -0.84f

private val DialInk = Color(0xFF14202F)
private val DialRed = Color(0xFFC0392B)
private val Frame = Color(0xFF474E59)
private val Glow = Color(0x59D9783F)
private const val GLOW = 9f

/** Ombre portée par le cadre sur le cadran, surtout en haut : le cadran paraît enfoncé. */
private fun DrawScope.drawInsetShadow(
    topLeft: Offset,
    size: Size,
    unit: Float,
) {
    val top = 8f * unit
    val side = 4f * unit
    drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.6f), Color.Transparent), topLeft.y, topLeft.y + top), topLeft, Size(size.width, top))
    drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.35f), Color.Transparent), topLeft.x, topLeft.x + side), topLeft, Size(side, size.height))
    val right = topLeft.x + size.width
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.35f)), right - side, right), Offset(right - side, topLeft.y), Size(side, size.height))
}

private val LampStops =
    arrayOf(0f to Color(0xFFF2B865), 0.45f to Color(0xFFD08C40), 1f to Color(0xFF6B4A22))

/** Pas de simulation : le mouvement est le même à 60 comme à 120 images par seconde. */
private const val STEP_NANOS = 16_666_667L
private const val MAX_STEPS_PER_FRAME = 4
private const val REST_EPSILON = 0.002f

/** Un relevé du son un pas sur deux, soit une trentaine par seconde. */
private const val STEPS_PER_READ = 2

/** Course des aiguilles pour un niveau mesuré de 0 à 1. */
private const val METER_FLOOR = 0.03f
private const val METER_SPAN = 0.88f

/** Retient que la permission a déjà été proposée d'office. Fichier exclu des sauvegardes : voir `backup_rules.xml`. */
private const val VU_PREFS = "vu_meters"
private const val PERMISSION_OFFERED = "permission_offered"

/** Silence marqué entre deux titres : le temps que les aiguilles retombent à zéro. */
private const val TRACK_GAP_MS = 900L

/**
 * Balistique d'un VU-mètre réel : l'aiguille atteint 99 % d'un échelon en 300 ms et le dépasse de
 * 1,3 %. Coefficients calés par simulation, à 60 pas par seconde.
 */
private const val NEEDLE_PULL = 0.054f
private const val NEEDLE_DAMPING = 0.708f

/** Aiguille lourde : elle rejoint sa cible en 300 ms, presque sans la dépasser. */
internal class VuNeedle {
    var value = 0f
        private set
    private var speed = 0f

    fun step(target: Float) {
        speed = (speed + (target - value) * NEEDLE_PULL) * NEEDLE_DAMPING
        value += speed
    }

    fun isAtRest(target: Float) = abs(target - value) < REST_EPSILON && abs(speed) < REST_EPSILON
}

/**
 * Niveau **simulé** du canal [channel] à l'instant [timeMs], faute de mesure du son.
 * Nul tant que l'aiguille n'est pas sur le disque.
 */
internal fun vuTarget(
    timeMs: Long,
    channel: Int,
    sounding: Boolean,
): Float {
    if (!sounding) return 0f
    // Ramené à une heure : au-delà, un Float ne distinguerait plus deux images voisines.
    val t = (timeMs % 3_600_000L).toFloat()
    val beat = max(0f, sin(t / 238f + channel * 0.4f)).pow(6)
    return (0.34f + 0.3f * beat + 0.14f * sin(t / (131f + channel * 37f)) + 0.08f * sin(t / 67f + channel)).coerceIn(0f, 1f)
}

/**
 * Position visée par une aiguille quand le son est mesuré : le niveau commun, écarté par la
 * variation [jitter] propre au cadran. Un silence ramène les deux aiguilles à zéro.
 */
internal fun meteredTarget(
    level: Float,
    jitter: Float,
): Float = if (level <= 0f) 0f else ((METER_FLOOR + METER_SPAN * level) * jitter).coerceIn(0f, 1f)

/**
 * Deux VU-mètres à aiguille, rétroéclairés en ambre. La lampe chauffe en douceur quand la lecture
 * démarre et reste en veilleuse sinon. L'animation s'arrête quand tout est au repos.
 *
 * Les aiguilles suivent le son réel une fois la permission accordée, proposée d'office à la première
 * lecture puis en touchant les cadrans ; sans elle, ou quand le son sort d'un autre appareil, elles
 * sont simulées.
 *
 * @param playing la lecture est en cours : la lampe s'allume.
 * @param sounding l'aiguille du bras est posée : les aiguilles simulées bougent. Le son mesuré, lui,
 *   les fait bouger dès la lecture.
 * @param track titre joué : à chaque changement, les aiguilles simulées repassent par zéro ; mesurées,
 *   elles suivent le vrai silence entre les titres.
 */
@Composable
fun VuMeters(
    playing: Boolean,
    sounding: Boolean,
    track: Any?,
    modifier: Modifier = Modifier,
) {
    VuDials(rememberVuMeterState(playing, sounding, track), BOTH_CHANNELS, modifier)
}

/** Les deux canaux, gauche puis droit. */
val BOTH_CHANNELS = listOf(0, 1)

/**
 * Aiguilles, lampe et mesure du son, partagées par les cadrans qui les montrent : le Lecteur à
 * trois colonnes pose un cadran de chaque côté de la platine, sans ouvrir deux mesures.
 */
@Stable
class VuMeterState internal constructor(
    internal val needles: List<VuNeedle>,
    internal val lamp: FloatArray,
    private val frameState: State<Long>,
    private val allowedState: State<Boolean>,
    internal val onEnable: () -> Unit,
) {
    internal val frame get() = frameState.value
    internal val allowed get() = allowedState.value
}

/** Reçoit vrai tant que la demande de permission micro attend une réponse : un écran qui se referme seul patiente. */
val LocalVuPermissionPending = staticCompositionLocalOf<MutableState<Boolean>?> { null }

/** Voir [VuMeters] pour [playing], [sounding] et [track]. Montre aussi la demande de permission. */
@Composable
fun rememberVuMeterState(
    playing: Boolean,
    sounding: Boolean,
    track: Any?,
): VuMeterState {
    val needles = remember { listOf(VuNeedle(), VuNeedle()) }
    val lamp = remember { floatArrayOf(if (playing) 1f else 0f) }
    val frame = remember { mutableLongStateOf(0L) }
    val isPlaying by rememberUpdatedState(playing)
    // Titre dont le silence d'entrée est passé ; faux dès l'image où le titre change.
    var settled by remember { mutableStateOf(track) }
    LaunchedEffect(track) {
        if (settled == track) return@LaunchedEffect
        delay(TRACK_GAP_MS)
        settled = track
    }
    val audible = sounding && settled == track
    val isSounding by rememberUpdatedState(audible)

    val context = LocalContext.current
    val allowedState = remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var explaining by remember { mutableStateOf(false) }
    var requesting by rememberSaveable { mutableStateOf(false) }
    val request =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            allowedState.value = it
            requesting = false
        }
    val pending = LocalVuPermissionPending.current
    val waiting = explaining || requesting
    DisposableEffect(pending, waiting) {
        pending?.value = waiting
        onDispose { pending?.value = false }
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inFront = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val prefs = remember { context.getSharedPreferences(VU_PREFS, Context.MODE_PRIVATE) }
    LaunchedEffect(playing, inFront) {
        if (playing && inFront && !allowedState.value && !prefs.getBoolean(PERMISSION_OFFERED, false)) explaining = true
    }
    // Retenu à la réponse et non à l'affichage : une rotation ne fait pas perdre la question.
    val answer = {
        explaining = false
        prefs.edit { putBoolean(PERMISSION_OFFERED, true) }
    }
    // La mesure n'est ouverte que pendant la lecture, écran au premier plan.
    val listening = allowedState.value && playing && inFront
    var meter by remember { mutableStateOf<AudioLevelMeter?>(null) }
    DisposableEffect(listening) {
        val audio = context.getSystemService(AudioManager::class.java)
        meter =
            if (listening) {
                AudioLevelMeter.open {
                    outputDelayMs(audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type })
                }
            } else {
                null
            }
        onDispose {
            meter?.release()
            meter = null
        }
    }
    val jitters = remember { List(2) { ChannelJitter(Random(it + SystemClock.elapsedRealtime())) } }

    LaunchedEffect(playing, audible, meter) {
        // Son mesuré : les aiguilles le suivent dès la lecture, sans attendre que le bras se pose
        // (2 s) ni le silence marqué entre deux titres. Ces attentes ne règlent que la simulation.
        val metered = meter != null
        var level: Float? = null
        var steps = 0
        var previous = withFrameNanos { it }
        var pending = 0L
        var resting = false
        while (!resting) {
            val now = withFrameNanos { it }
            pending = (pending + now - previous).coerceAtMost(STEP_NANOS * MAX_STEPS_PER_FRAME)
            previous = now
            val lampTarget = if (isPlaying) 1f else 0f
            while (pending >= STEP_NANOS) {
                pending -= STEP_NANOS
                if (steps++ % STEPS_PER_READ == 0) level = meter?.read(now / 1_000_000)
                needles.forEachIndexed { channel, needle ->
                    val measured = level
                    needle.step(
                        when {
                            measured != null && isPlaying -> meteredTarget(measured, jitters[channel].next())
                            !isSounding -> 0f
                            else -> vuTarget(now / 1_000_000, channel, sounding = true)
                        },
                    )
                }
                lamp[0] += (lampTarget - lamp[0]) * 0.05f
            }
            frame.longValue = now
            resting = !isSounding && !(metered && isPlaying) && needles.all { it.isAtRest(0f) } && abs(lampTarget - lamp[0]) < REST_EPSILON
        }
    }

    if (explaining) {
        AlertDialog(
            onDismissRequest = answer,
            title = { Text(stringResource(R.string.vu_permission_title)) },
            text = { Text(stringResource(R.string.vu_permission_text)) },
            confirmButton = {
                TextButton(onClick = {
                    answer()
                    requesting = true
                    request.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text(stringResource(R.string.vu_permission_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = answer) { Text(stringResource(R.string.vu_permission_dismiss)) }
            },
        )
    }

    return remember { VuMeterState(needles, lamp, frame, allowedState) { explaining = true } }
}

/** Largeur sur hauteur de [count] cadrans côte à côte. */
internal fun vuDialsAspect(
    count: Int,
    faceHeight: Float = METERS_HEIGHT,
): Float = (DIAL_WIDTH + (count - 1) * DIAL_STEP) / faceHeight

/** Cadran plus haut, aux proportions de la maquette « Nuit 3 » : même échelle, plus de cadran autour. */
internal const val VU_TALL_FACE = 84f

/** Les cadrans des canaux [channels] de [state], côte à côte, hauts de [faceHeight] unités de maquette. */
@Composable
fun VuDials(
    state: VuMeterState,
    channels: List<Int>,
    modifier: Modifier = Modifier,
    faceHeight: Float = METERS_HEIGHT,
) {
    val measurer = rememberTextMeasurer()
    val labels = listOf(stringResource(R.string.vu_left), stringResource(R.string.vu_right))
    val enable = stringResource(R.string.vu_enable)
    // Décor sans information : TalkBack ne l'annonce que tant qu'il y a quelque chose à activer.
    val access =
        if (state.allowed) {
            Modifier.clearAndSetSemantics {}
        } else {
            Modifier.clickable(onClickLabel = enable, onClick = state.onEnable).semantics { contentDescription = enable }
        }
    val width = DIAL_WIDTH + (channels.size - 1) * DIAL_STEP
    Canvas(modifier.fillMaxWidth().aspectRatio(vuDialsAspect(channels.size, faceHeight)).then(access)) {
        // Lu pour redessiner à chaque image de la simulation.
        state.frame
        val unit = size.width / width
        channels.forEachIndexed { index, channel ->
            val style = DeckLabelTextStyle.copy(color = DialInk, fontSize = (8f * unit).toSp(), lineHeight = (10f * unit).toSp())
            drawDial(unit, index * DIAL_STEP * unit, faceHeight, state.needles[channel].value, measurer.measure(labels[channel], style))
        }
    }
}

private fun DrawScope.drawDial(
    unit: Float,
    left: Float,
    height: Float,
    level: Float,
    label: TextLayoutResult,
) {
    // Maquette « Nuit 3 » : cadre sombre et halo cuivré autour, comme une lampe qui déborde du boîtier.
    drawIntoCanvas { canvas ->
        val paint =
            android.graphics.Paint().apply {
                color = Frame.toArgb()
                setShadowLayer(GLOW * unit, 0f, 0f, Glow.toArgb())
            }
        canvas.nativeCanvas.drawRect(left, 0f, left + DIAL_WIDTH * unit, height * unit, paint)
    }
    val faceTopLeft = Offset(left + FRAME * unit, FRAME * unit)
    val faceSize = Size((DIAL_WIDTH - 2 * FRAME) * unit, (height - 2 * FRAME) * unit)
    // Un cadran plus haut garde l'échelle au milieu : tout le dessin descend de la moitié du surplus.
    val shift = (height - METERS_HEIGHT) / 2f
    val middle = left + DIAL_WIDTH / 2f * unit
    clipRect(faceTopLeft.x, faceTopLeft.y, faceTopLeft.x + faceSize.width, faceTopLeft.y + faceSize.height) {
        // Un ambre chaud, éclairé par-dessous, qui s'éteint en brun vers les bords.
        drawRect(
            Brush.radialGradient(
                colorStops = LampStops,
                center = Offset(middle, faceTopLeft.y + faceSize.height * 0.7f),
                radius = faceSize.width * 0.62f,
            ),
            faceTopLeft,
            faceSize,
        )
        drawInsetShadow(faceTopLeft, faceSize, unit)

        val center = Offset(middle, (ARC_CENTER_Y + shift) * unit)
        fun at(
            angle: Float,
            radius: Float,
        ) = center + Offset(cos(angle), sin(angle)) * (radius * unit)

        fun arc(
            from: Float,
            to: Float,
            color: Color,
        ) {
            val radius = ARC_RADIUS * unit
            drawArc(
                color = color,
                startAngle = from * 180f / PI.toFloat(),
                sweepAngle = (to - from) * 180f / PI.toFloat(),
                useCenter = false,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(2.5f * unit),
            )
        }
        // L'arc reste sombre d'un bout à l'autre ; ce sont les derniers repères qui rougissent.
        arc(SCALE_START, SCALE_END, DialInk)
        for (tick in 0..8) {
            val angle = SCALE_START + tick * SCALE_SWEEP / 8f
            drawLine(if (angle >= RED_START) DialRed else DialInk, at(angle, ARC_RADIUS), at(angle, ARC_RADIUS + 9f), strokeWidth = 1.5f * unit)
        }
        val angle = SCALE_START + SCALE_SWEEP * level.coerceIn(0f, 1f)
        drawLine(DialInk, center, at(angle, 87f), strokeWidth = 1.5f * unit)
        drawText(label, topLeft = Offset(middle - label.size.width / 2f, (38f + shift) * unit))
    }
}
