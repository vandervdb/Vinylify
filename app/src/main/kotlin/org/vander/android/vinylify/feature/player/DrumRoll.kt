package org.vander.android.vinylify.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/** Axe du rouleau : horizontal pour un balayage vertical, vertical pour un balayage horizontal. */
enum class RollAxis { Horizontal, Vertical }

/**
 * Valeur montrée pendant un changement en rouleau : l'ancienne tourne d'un quart de tour et
 * disparaît sur la tranche, la nouvelle arrive par l'autre tranche, comme les faces d'un rouleau
 * de compteur. [shown] ne passe à la nouvelle valeur qu'à mi-course, face cachée.
 */
@Stable
class DrumRollState<T> internal constructor(
    initial: T,
) {
    var shown by mutableStateOf(initial)
        internal set
    internal val angle = Animatable(0f)
}

/**
 * Suit [target] en rouleau. [step] dit le sens : 1 si la nouvelle valeur suit l'ancienne dans
 * son cycle (balayage vers le haut ou la gauche), -1 sinon.
 */
@Composable
fun <T> rememberDrumRoll(
    target: T,
    step: (from: T, to: T) -> Int,
): DrumRollState<T> {
    val state = remember { DrumRollState(target) }
    LaunchedEffect(target) {
        if (state.shown == target) return@LaunchedEffect
        val sign = step(state.shown, target).toFloat()
        state.angle.animateTo(QUARTER * sign, tween(HALF_ROLL_MS, easing = FastOutLinearInEasing))
        state.shown = target
        state.angle.snapTo(-QUARTER * sign)
        state.angle.animateTo(0f, tween(HALF_ROLL_MS, easing = LinearOutSlowInEasing))
    }
    return state
}

/** Sens d'un pas dans un cycle d'énumération : 1 vers la suivante, -1 vers la précédente. */
internal inline fun <reified E : Enum<E>> cycleStep(
    from: E,
    to: E,
): Int = if (from.cycle(1) == to) 1 else -1

/** Fait tourner le contenu avec [roll], autour de [axis]. */
fun Modifier.drumRoll(
    roll: DrumRollState<*>,
    axis: RollAxis,
): Modifier =
    graphicsLayer {
        val angle = roll.angle.value
        // Vers le haut, la face s'en va par le haut : son bas vient vers l'œil.
        if (axis == RollAxis.Horizontal) rotationX = angle else rotationY = -angle
        cameraDistance = CAMERA_DISTANCE * density
    }

private const val QUARTER = 90f
private const val HALF_ROLL_MS = 180

/** Assez loin pour que le quart de tour ne déforme pas trop la face, assez près pour qu'il se voie. */
private const val CAMERA_DISTANCE = 14f
