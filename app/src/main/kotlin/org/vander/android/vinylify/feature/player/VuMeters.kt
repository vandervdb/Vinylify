package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.Canvas
import kotlin.random.Random
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.core.content.ContextCompat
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
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// Cotes en unités de la maquette : deux cadrans côte à côte dans un bloc 310 x 56.
private const val METERS_WIDTH = 310f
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

private val Dial = Color(0xFFECEEF2)
private val DialInk = Color(0xFF14202F)
private val DialRed = Color(0xFFC0392B)
private val LampVeil = Color(0xFF301C0C)
private val LampColors =
    arrayOf(0f to Color(0xFFFFF8DC), 0.4f to Color(0xFFFFDF8E), 0.75f to Color(0xFFEDAE4C), 1f to Color(0xFFA96A24))

/** Pas de simulation : le mouvement est le même à 60 comme à 120 images par seconde. */
private const val STEP_NANOS = 16_666_667L
private const val MAX_STEPS_PER_FRAME = 4
private const val REST_EPSILON = 0.002f

/** Un relevé du son un pas sur deux, soit une trentaine par seconde. */
private const val STEPS_PER_READ = 2

/** Course des aiguilles pour un niveau mesuré de 0 à 1. */
private const val METER_FLOOR = 0.03f
private const val METER_SPAN = 0.88f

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
 * Les aiguilles suivent le son réel une fois la permission accordée, en touchant les cadrans ; sans
 * elle, ou quand le son sort d'un autre appareil, elles sont simulées.
 *
 * @param playing la lecture est en cours : la lampe s'allume.
 * @param sounding l'aiguille du bras est posée : les aiguilles bougent.
 * @param track titre joué : à chaque changement, les aiguilles repassent par zéro.
 */
@Composable
fun VuMeters(
    playing: Boolean,
    sounding: Boolean,
    track: Any?,
    modifier: Modifier = Modifier,
) {
    val needles = remember { listOf(VuNeedle(), VuNeedle()) }
    val lamp = remember { floatArrayOf(if (playing) 1f else 0f) }
    var frame by remember { mutableLongStateOf(0L) }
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
    var allowed by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    var explaining by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    // La mesure n'est ouverte que pendant la lecture, écran au premier plan.
    val listening = allowed && playing && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var meter by remember { mutableStateOf<AudioLevelMeter?>(null) }
    DisposableEffect(listening) {
        val audio = context.getSystemService(AudioManager::class.java)
        meter =
            if (listening) {
                AudioLevelMeter.open(SystemClock.elapsedRealtime()) {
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
                            !isSounding -> 0f
                            measured != null -> meteredTarget(measured, jitters[channel].next())
                            else -> vuTarget(now / 1_000_000, channel, sounding = true)
                        },
                    )
                }
                lamp[0] += (lampTarget - lamp[0]) * 0.05f
            }
            frame = now
            resting = !isSounding && needles.all { it.isAtRest(0f) } && abs(lampTarget - lamp[0]) < REST_EPSILON
        }
    }

    val measurer = rememberTextMeasurer()
    val labels = listOf(stringResource(R.string.vu_left), stringResource(R.string.vu_right))
    if (explaining) {
        AlertDialog(
            onDismissRequest = { explaining = false },
            title = { Text(stringResource(R.string.vu_permission_title)) },
            text = { Text(stringResource(R.string.vu_permission_text)) },
            confirmButton = {
                TextButton(onClick = {
                    explaining = false
                    request.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text(stringResource(R.string.vu_permission_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { explaining = false }) { Text(stringResource(R.string.vu_permission_dismiss)) }
            },
        )
    }

    val enable = stringResource(R.string.vu_enable)
    // Décor sans information : TalkBack ne l'annonce que tant qu'il y a quelque chose à activer.
    val access =
        if (allowed) {
            Modifier.clearAndSetSemantics {}
        } else {
            Modifier.clickable(onClickLabel = enable) { explaining = true }.semantics { contentDescription = enable }
        }
    Canvas(modifier.fillMaxWidth().aspectRatio(METERS_WIDTH / METERS_HEIGHT).then(access)) {
        // Lu pour redessiner à chaque image de la simulation.
        frame
        val unit = size.width / METERS_WIDTH
        needles.forEachIndexed { channel, needle ->
            val style = DeckLabelTextStyle.copy(color = DialInk, fontSize = (8f * unit).toSp(), lineHeight = (10f * unit).toSp())
            drawDial(unit, channel * DIAL_STEP * unit, needle.value, lamp[0], measurer.measure(labels[channel], style))
        }
    }
}

private fun DrawScope.drawDial(
    unit: Float,
    left: Float,
    level: Float,
    warmth: Float,
    label: TextLayoutResult,
) {
    drawRect(VinylArmMetalDim, Offset(left, 0f), Size(DIAL_WIDTH * unit, METERS_HEIGHT * unit))
    val faceTopLeft = Offset(left + FRAME * unit, FRAME * unit)
    val faceSize = Size((DIAL_WIDTH - 2 * FRAME) * unit, (METERS_HEIGHT - 2 * FRAME) * unit)
    val middle = left + DIAL_WIDTH / 2f * unit
    clipRect(faceTopLeft.x, faceTopLeft.y, faceTopLeft.x + faceSize.width, faceTopLeft.y + faceSize.height) {
        drawRect(Dial, faceTopLeft, faceSize)
        // L'ampoule est sous le cadran : les coins restent plus sombres.
        drawRect(
            Brush.radialGradient(colorStops = LampColors, center = Offset(middle, 60f * unit), radius = 96f * unit),
            faceTopLeft,
            faceSize,
        )
        drawRect(LampVeil.copy(alpha = 0.5f * (1f - warmth.coerceIn(0f, 1f))), faceTopLeft, faceSize)

        val center = Offset(middle, ARC_CENTER_Y * unit)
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
        arc(SCALE_START, RED_START, DialInk)
        arc(RED_START, SCALE_END, DialRed)
        for (tick in 0..8) {
            val angle = SCALE_START + tick * SCALE_SWEEP / 8f
            drawLine(DialInk, at(angle, ARC_RADIUS), at(angle, ARC_RADIUS + 9f), strokeWidth = unit)
        }
        val angle = SCALE_START + SCALE_SWEEP * level.coerceIn(0f, 1f)
        drawLine(DialInk, center, at(angle, 87f), strokeWidth = 1.5f * unit)
        drawText(label, topLeft = Offset(middle - label.size.width / 2f, 38f * unit))
    }
}
