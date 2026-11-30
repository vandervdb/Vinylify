package org.vander.android.vinylify.feature.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.imageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.vander.android.vinylify.designsystem.DurationTextStyle
import org.vander.android.vinylify.util.largeCoverRequest
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

/** Durée d'une rotation complète ; au relâchement elle raccourcit avec le chemin déjà fait. */
private const val FLIP_MS = 900
private const val MIN_REMAINING = 0.35f

/** Part de la largeur de la pochette à parcourir pour changer de titre. */
private const val COMMIT_FRACTION = 0.35f

/** Course du doigt, en largeurs de pochette, pour une rotation complète. */
private const val DRAG_SPAN = 0.85f

private const val MAX_ANGLE = 125f
private const val FADE_FROM = 0.7f
private const val MOVING_SHADE = 0.45f
private const val UNDER_SHADE = 0.4f
private const val UNDER_SCALE = 0.96f
private const val WAIT_NEW_TRACK_MS = 1_500L
private const val CORRECTION_MS = 250

private val EASE_OUT = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
private val SleeveShape = RoundedCornerShape(4.dp)
private val CardboardLight = Color(0xFF4A3F35)
private val CardboardDark = Color(0xFF2B241F)
private val CardboardInk = Color(0xFFD9CDBD)

/** Attitude de la pochette qui tourne ; [turned] va de 0 (posée dans le bac) à 1 (sortie). */
internal data class FlipPose(
    val angle: Float,
    val alpha: Float,
    val shade: Float,
) {
    /** Passé la tranche, c'est le dos que l'on voit. */
    val showsBack: Boolean get() = abs(angle) > 90f
}

internal fun flipPose(turned: Float): FlipPose {
    val t = turned.coerceIn(0f, 1f)
    val alpha = if (t < FADE_FROM) 1f else 1f - (t - FADE_FROM) / (1f - FADE_FROM)
    return FlipPose(angle = -MAX_ANGLE * t, alpha = alpha.coerceIn(0f, 1f), shade = MOVING_SHADE * t)
}

/** Vrai si un doigt relâché à [dragPx] de son départ change de titre. */
internal fun commitsFlip(
    dragPx: Float,
    widthPx: Float,
): Boolean = widthPx > 0f && abs(dragPx) >= widthPx * COMMIT_FRACTION

/** Une rotation en cours, de [from] vers [to] (`null` : pochette inconnue, donc vierge). */
private data class Flip(
    val from: Sleeve,
    val to: Sleeve?,
    val forward: Boolean,
)

/**
 * La pochette comme un disque que l'on feuillette dans un bac : charnière à gauche, elle tourne et
 * découvre celle du dessous.
 *
 * Vers la gauche (« suivant ») la pochette courante part ; vers la droite (« précédent ») celle
 * d'avant revient se poser par-dessus. La même rotation est jouée quand le titre change sans
 * balayage (boutons, enchaînement automatique), [skipAnimation] donnant le sens.
 *
 * La destination d'un balayage est une **prévision** ([neighbors]) : si Spotify joue autre chose,
 * la pochette se corrige en fondu ; s'il ne change pas de titre, elle revient en place.
 *
 * [slideFraction] reçoit la part de pochette soulevée (0 au repos), pour l'ombre portée sur le disque.
 */
@Composable
fun CrateFlip(
    current: Sleeve,
    neighbors: CoverNeighbors,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    skipAnimation: SkipAnimationState,
    slideFraction: MutableFloatState,
    modifier: Modifier = Modifier,
    riffle: List<Sleeve>? = null,
    front: @Composable (Sleeve) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(0f) }
    val correction = remember { Animatable(0f) }
    var shown by remember { mutableStateOf(current) }
    var flip by remember { mutableStateOf<Flip?>(null) }
    var corrected by remember { mutableStateOf<Sleeve?>(null) }
    // Un balayage validé pilote la rotation jusqu'au bout, changement de titre compris.
    var settling by remember { mutableStateOf(false) }
    val latest by rememberUpdatedState(current)
    val currentNeighbors by rememberUpdatedState(neighbors)
    val currentNext by rememberUpdatedState(onNext)
    val currentPrevious by rememberUpdatedState(onPrevious)
    val riffling by rememberUpdatedState(riffle != null)

    // Chargées d'avance, pour que la pochette découverte soit là dès le début du geste.
    val context = LocalContext.current
    LaunchedEffect(neighbors) {
        listOfNotNull(neighbors.next?.coverUrl, neighbors.previous?.coverUrl).forEach {
            context.imageLoader.enqueue(largeCoverRequest(context, it))
        }
    }

    suspend fun turnTo(target: Float) {
        val remaining = abs(target - progress.value).coerceAtLeast(MIN_REMAINING)
        progress.animateTo(target, tween((FLIP_MS * remaining).roundToInt(), easing = EASE_OUT))
    }

    fun rest(sleeve: Sleeve) {
        shown = sleeve
        flip = null
        corrected = null
    }

    suspend fun release(dragPx: Float, widthPx: Float) {
        val running = flip ?: return
        settling = true
        try {
            if (!commitsFlip(dragPx, widthPx)) {
                turnTo(0f)
                rest(latest)
                return
            }
            val startKey = latest.trackKey
            if (running.forward) currentNext() else currentPrevious()
            turnTo(1f)
            val changed =
                withTimeoutOrNull(WAIT_NEW_TRACK_MS) { snapshotFlow { latest.trackKey }.first { it != startKey } } != null
            if (!changed) {
                turnTo(0f)
            } else if (latest.coverUrl != running.to?.coverUrl) {
                correction.snapTo(0f)
                corrected = latest
                correction.animateTo(1f, tween(CORRECTION_MS))
            }
            rest(latest)
        } finally {
            settling = false
        }
    }

    // Saut dans la file : les pochettes du trajet sont feuilletées d'une traite, à durée fixe.
    LaunchedEffect(riffle) {
        val covers = riffle ?: return@LaunchedEffect
        covers.forEach { cover -> cover.coverUrl?.let { context.imageLoader.enqueue(largeCoverRequest(context, it)) } }
        delay(RIFFLE_DELAY_MS.toLong())
        val durations = riffleDurations(covers.size)
        covers.forEachIndexed { index, cover ->
            progress.snapTo(0f)
            flip = Flip(from = shown, to = cover, forward = true)
            val easing = if (index == covers.lastIndex) EASE_OUT else LinearEasing
            progress.animateTo(1f, tween(durations[index], easing = easing))
            rest(cover)
        }
    }

    // Titre changé d'ailleurs que du doigt, ou simples détails du titre courant arrivés après coup.
    // La fin d'un saut le relance aussi : s'il a échoué, la pochette revient au titre joué.
    LaunchedEffect(current, riffle == null) {
        if (settling || riffle != null) return@LaunchedEffect
        if (current.trackKey == shown.trackKey) {
            if (flip == null) shown = current
            return@LaunchedEffect
        }
        // Un saut peut s'achever un instant avant sa dernière rotation : on la termine au lieu de la rejouer.
        if (flip?.forward == true && flip?.to?.trackKey == current.trackKey) {
            turnTo(1f)
            rest(current)
            return@LaunchedEffect
        }
        // L'indice de SkipAnimationState vaut +1 pour « précédent ».
        val forward = skipAnimation.consume() <= 0f
        progress.snapTo(0f)
        flip = Flip(from = shown, to = current, forward = forward)
        turnTo(1f)
        rest(current)
    }

    LaunchedEffect(slideFraction) {
        snapshotFlow { if (flip == null) 0f else sin(PI * progress.value).toFloat() }
            .collect { slideFraction.floatValue = it.coerceIn(0f, 1f) }
    }

    Box(
        modifier.pointerInput(Unit) {
            var dragPx = 0f
            var accepted = false
            detectHorizontalDragGestures(
                onDragStart = {
                    dragPx = 0f
                    accepted = !settling && !riffling && flip == null
                },
                onHorizontalDrag = { change, delta ->
                    change.consume()
                    if (!accepted) return@detectHorizontalDragGestures
                    dragPx += delta
                    val forward = dragPx < 0f
                    val to = if (forward) currentNeighbors.next else currentNeighbors.previous
                    // Aussi quand la pochette n'arrive qu'en cours de geste.
                    if (flip?.forward != forward || (flip?.to == null && to != null)) {
                        flip = Flip(from = shown, to = to, forward = forward)
                    }
                    val target = (abs(dragPx) / (size.width * DRAG_SPAN)).coerceIn(0f, 1f)
                    scope.launch { progress.snapTo(target) }
                },
                onDragEnd = { if (accepted) scope.launch { release(dragPx, size.width.toFloat()) } },
                onDragCancel = { if (accepted) scope.launch { release(0f, size.width.toFloat()) } },
            )
        },
    ) {
        val running = flip
        if (running == null) {
            key(shown.coverUrl) { Box(Modifier.fillMaxSize()) { front(shown) } }
        } else {
            val destination = running.to ?: Sleeve(null, null, "", "", "")
            // Vers l'avant la pochette de départ tourne ; vers l'arrière c'est celle qui revient.
            val moving = if (running.forward) running.from else destination
            val under = if (running.forward) destination else running.from
            val turned = { if (running.forward) progress.value else 1f - progress.value }

            key(under.coverUrl) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val t = turned()
                            val scale = UNDER_SCALE + (1f - UNDER_SCALE) * t
                            scaleX = scale
                            scaleY = scale
                            translationY = -8.dp.toPx() * (1f - t)
                        }.shaded { UNDER_SHADE * (1f - turned()) },
                ) { SleeveFront(under, front) }
            }
            // Même album des deux côtés : il faut deux clés distinctes.
            key(if (moving.coverUrl == under.coverUrl) "moving" to moving.coverUrl else moving.coverUrl) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val pose = flipPose(turned())
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            rotationY = pose.angle
                            alpha = pose.alpha
                            cameraDistance = 14f * density
                        }.shaded { flipPose(turned()).shade },
                ) {
                    // Les deux faces restent composées : seule l'opacité bascule, sans recharger l'image.
                    Box(Modifier.graphicsLayer { alpha = if (flipPose(turned()).showsBack) 0f else 1f }) {
                        SleeveFront(moving, front)
                    }
                    SleeveBack(
                        moving,
                        Modifier.graphicsLayer {
                            alpha = if (flipPose(turned()).showsBack) 1f else 0f
                            // Retourné par la rotation : remis à l'endroit pour que le texte se lise.
                            scaleX = -1f
                        },
                    )
                }
            }
            corrected?.let {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = correction.value }) { front(it) }
            }
        }
    }
}

/** Voile noir sur la pochette, lu au dessin. */
private fun Modifier.shaded(alpha: () -> Float): Modifier =
    drawWithContent {
        drawContent()
        drawRect(Color.Black, alpha = alpha().coerceIn(0f, 1f))
    }

@Composable
private fun SleeveFront(
    sleeve: Sleeve,
    front: @Composable (Sleeve) -> Unit,
) {
    if (sleeve.coverUrl == null) SleeveBack(sleeve, Modifier) else front(sleeve)
}

/** Le carton : dos d'une pochette, ou face d'une pochette inconnue. */
@Composable
private fun SleeveBack(
    sleeve: Sleeve,
    modifier: Modifier,
) {
    Column(
        modifier
            .fillMaxSize()
            .background(Brush.linearGradient(listOf(CardboardLight, CardboardDark)), SleeveShape)
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(sleeve.album, sleeve.title, sleeve.artist).filter { it.isNotBlank() }.forEach {
            Text(it.uppercase(), style = DurationTextStyle, color = CardboardInk, maxLines = 2)
        }
    }
}
