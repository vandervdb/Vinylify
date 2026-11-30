package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

private const val STROBE_DOTS = 68

/** La lampe éclaire le bord autour de cet angle (radians, 0 à droite, sens horaire). */
private const val LAMP_ANGLE = 0.75f
private const val LAMP_REACH = 0.62f

/** Rayons d'un repère éteint, puis d'un repère au cœur de la lumière, et portée de son halo. */
private const val DOT_RADIUS = 2.1f
private const val LIT_DOT_RADIUS = 3.2f
private const val DOT_HALO_RADIUS = 6.5f
private const val PILOT_HALO_RADIUS = 8f

/** Gain de vitesse du plateau, par seconde : assez lent pour voir les repères défiler. */
private const val SPIN_UP_RATE = 1.1f
private const val SPIN_DOWN_RATE = 1.1f

/**
 * Défilement des repères tant que le plateau n'a pas sa vitesse ; le plus rapide, à mi-vitesse,
 * est le quart de ces valeurs, en radians par seconde. Il reste sous un demi-intervalle entre
 * repères par image à 60 images par seconde : au-delà, ils paraîtraient reculer.
 */
private const val SPIN_UP_DRIFT = 10f
private const val SPIN_DOWN_DRIFT = 5f

/**
 * Va-et-vient des repères à vitesse établie, comme une platine qui tourne tantôt un peu trop vite,
 * tantôt un peu trop lentement : deux oscillations de périodes sans rapport simple, pour qu'il ne
 * paraisse pas mécanique. Amplitudes en radians : jusqu'à deux intervalles entre repères de chaque côté.
 */
private const val SLOW_WOBBLE = 0.15f
private const val SLOW_WOBBLE_S = 13f
private const val FAST_WOBBLE = 0.035f
private const val FAST_WOBBLE_S = 5.3f

/** Décalage des repères dû à ce va-et-vient, [seconds] après le début de la rotation. */
internal fun strobeWobble(seconds: Float): Float =
    SLOW_WOBBLE * sin(2f * PI.toFloat() * seconds / SLOW_WOBBLE_S) +
        FAST_WOBBLE * sin(2f * PI.toFloat() * seconds / FAST_WOBBLE_S)

private val Amber = Color(0xFFFFE08A)
private val DotOff = Color(0xFF26222C)
private val PilotSocket = Color(0xFF1A1720)
private val PilotOff = Color(0xFF4A4453)

/** Vitesse angulaire à 33 tours ⅓, en radians par seconde. */
private const val NOMINAL_SPEED = 3.49f

/** Ouverture du reflet, en degrés, et son opacité. */
private const val SHEEN_SWEEP = 30f
private const val SHEEN_ALPHA = 0.11f

/** Mouvement du plateau, lu au dessin par [Platter] et [PlatterSheen]. */
@Stable
class PlatterMotion {
    /** Décalage des repères stroboscopiques, en radians. */
    var drift by mutableFloatStateOf(0f)

    /** Angle du reflet, en radians. */
    var angle by mutableFloatStateOf(0f)
}

/**
 * Fait tourner le plateau : il prend sa vitesse en lecture et la perd avec son inertie à la pause.
 * Il part à l'arrêt, pour que la mise en vitesse se voie aussi à l'ouverture de l'écran.
 */
@Composable
fun rememberPlatterMotion(playing: Boolean): PlatterMotion {
    val motion = remember { PlatterMotion() }
    // Part de la vitesse nominale, conservée d'une lecture à la pause : c'est l'inertie.
    val speed = remember { floatArrayOf(0f) }

    val elapsed = remember { floatArrayOf(0f) }

    LaunchedEffect(playing) {
        val target = if (playing) 1f else 0f
        var previous = withFrameNanos { it }
        while (playing || speed[0] > 0.01f) {
            val now = withFrameNanos { it }
            val seconds = min(0.05f, (now - previous) / 1e9f)
            previous = now
            speed[0] += (target - speed[0]) * min(1f, seconds * if (playing) SPIN_UP_RATE else SPIN_DOWN_RATE)
            val before = strobeWobble(elapsed[0])
            elapsed[0] += seconds
            // Le va-et-vient ne s'installe qu'à l'approche de la vitesse établie.
            val wobble = (strobeWobble(elapsed[0]) - before) * speed[0].pow(4)
            val scroll = speed[0] * (1f - speed[0]) * if (playing) SPIN_UP_DRIFT else SPIN_DOWN_DRIFT
            motion.drift += scroll * seconds + wobble
            motion.angle += speed[0] * NOMINAL_SPEED * seconds
        }
        speed[0] = 0f
    }
    return motion
}

/**
 * Le plateau sous le disque, à la taille du bloc de la platine : jante métallique, repères
 * stroboscopiques et voyant. Les repères défilent pendant que le plateau prend ou perd sa vitesse,
 * puis paraissent presque figés à vitesse établie.
 */
@Composable
fun Platter(
    motion: PlatterMotion,
    playing: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val unit = size.width / Deck.WIDTH
        val radius = Deck.DISC / 2f * unit
        val center = Offset(Deck.DISC_RIGHT * unit - radius, Deck.DISC_BOTTOM * unit - radius)
        drawCircle(VinylArmMetalDim, radius, center)
        val ring = radius - Deck.PLATTER_RIM / 2f * unit
        fun glow(
            at: Offset,
            reach: Float,
            alpha: Float,
        ) = drawCircle(Brush.radialGradient(listOf(Amber.copy(alpha = alpha), Color.Transparent), at, reach), reach, at)
        for (dot in 0 until STROBE_DOTS) {
            val angle = dot * 2f * PI.toFloat() / STROBE_DOTS + motion.drift
            val at = center + Offset(cos(angle), sin(angle)) * ring
            val light = if (playing) lampLight(angle) else 0f
            if (light > 0f) {
                glow(at, DOT_HALO_RADIUS * unit, 0.75f * light)
                val core = DOT_RADIUS + (LIT_DOT_RADIUS - DOT_RADIUS) * light
                drawCircle(lerp(Amber, Color.White, 0.55f * light), core * unit, at)
            } else {
                drawCircle(DotOff, DOT_RADIUS * unit, at)
            }
        }
        val pilot = Offset(center.x + radius - 18f * unit, 262f * unit)
        drawCircle(PilotSocket, 7f * unit, pilot)
        if (playing) glow(pilot, PILOT_HALO_RADIUS * unit, 0.7f)
        drawCircle(if (playing) Amber else PilotOff, 3f * unit, pilot)
    }
}

/** Éclairement d'un repère à l'angle [angle] : 1 face à la lampe, 0 hors de sa portée. */
internal fun lampLight(angle: Float): Float = ((cos(angle - LAMP_ANGLE) - LAMP_REACH) / (1f - LAMP_REACH)).coerceIn(0f, 1f)

/** Le reflet de la lampe sur le vinyle, qui tourne avec le plateau. */
@Composable
fun PlatterSheen(
    motion: PlatterMotion,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier) {
        val unit = size.width / Deck.WIDTH
        val platter = Deck.DISC / 2f * unit
        val center = Offset(Deck.DISC_RIGHT * unit - platter, Deck.DISC_BOTTOM * unit - platter)
        val radius = (Deck.VINYL / 2f - 2f) * unit
        drawArc(
            color = Color.White.copy(alpha = SHEEN_ALPHA),
            startAngle = motion.angle * 180f / PI.toFloat(),
            sweepAngle = SHEEN_SWEEP,
            useCenter = true,
            topLeft = center - Offset(radius, radius),
            size = Size(radius * 2f, radius * 2f),
        )
    }
}
