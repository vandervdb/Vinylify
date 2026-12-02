package org.vander.android.vinylify.feature.crate

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import coil.imageLoader
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.vander.android.vinylify.R
import org.vander.android.vinylify.data.crate.CrateRecord
import org.vander.android.vinylify.data.crate.step
import org.vander.android.vinylify.util.largeCoverRequest
import kotlin.math.abs
import kotlin.math.min

/** Inclinaison d'une pochette rabattue : au-delà elle montrerait son dos. */
private const val FLAT_ANGLE = 88f
private const val ANGLE_PER_DP = 0.7f

/** Course du doigt, en dp, au-delà de laquelle la pochette change : un quart de son côté. */
private const val COMMIT_DP = 44f

private const val DISC_MS = 320

/** Du toucher de « PIOCHER » à la première pochette, le temps que le disque rentre. */
private const val RIFFLE_DELAY_MS = 360L
private const val FLIP_MS = 420
private const val FLIP_GAP_MS = 50L
private const val SETTLE_MS = 250
private const val DISC_TUCK_MS = 140
private const val DISC_PULL_MS = 350

/** Le disque sorti au repos (1) glisse encore d'autant avant que le Lecteur ne s'ouvre. */
private const val DISC_PULLED = 1.6f

/** Durée de chaque rabat du tirage, en part de [FLIP_MS] : vif au début, posé à la fin. */
private val PACE = listOf(0.45f, 0.45f, 0.55f, 0.7f, 1f)

/** La pochette part doucement puis tombe. */
private val FALL = CubicBezierEasing(0.45f, 0.05f, 0.75f, 0.6f)

private const val FALLING_SHADE = 0.5f
private const val UNDER_SHADE = 0.4f

/** Recul de la caméra : plus il est court, plus le haut de la pochette grossit en approchant. */
private const val CAMERA_DISTANCE = 12f

/** Ce qui est à l'écran pendant un mouvement : [front] se rabat sur [under], absente au repos. */
internal data class Flip(
    val front: CrateRecord,
    val under: CrateRecord? = null,
)

@Stable
internal class CrateMotion {
    val angle = Animatable(0f)
    val discOut = Animatable(1f)

    /** `null` : rien ne bouge, le disque du bac est montré tel quel. */
    var flip by mutableStateOf<Flip?>(null)

    /** Un geste relâché se termine : le suivant attend. */
    var settling by mutableStateOf(false)
}

@Composable
internal fun rememberCrateMotion(): CrateMotion = remember { CrateMotion() }

/** Tire le disque hors de sa pochette : le Lecteur part de là, et le disque se pose de lui-même sur la platine. */
internal suspend fun CrateMotion.pullDisc() {
    discOut.animateTo(DISC_PULLED, tween(DISC_PULL_MS, easing = EaseInOut))
}

/** Vrai quand l'utilisateur a coupé les animations du système. */
@Composable
private fun rememberReducedMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}

@Composable
internal fun CrateMotionEffects(
    motion: CrateMotion,
    records: List<CrateRecord>,
    current: CrateRecord?,
    riffle: List<CrateRecord>?,
    onDrawn: () -> Unit,
) {
    val reduced = rememberReducedMotion()
    val drawn by rememberUpdatedState(onDrawn)
    val from by rememberUpdatedState(current)

    // Chargées d'avance : une pochette découverte est là dès le début du mouvement.
    val context = LocalContext.current
    LaunchedEffect(records, current?.key, riffle) {
        val coming = riffle.orEmpty() + listOfNotNull(records.step(current?.key, 1), records.step(current?.key, -1))
        coming.mapNotNull { it.coverUrl }.distinct().forEach { context.imageLoader.enqueue(largeCoverRequest(context, it)) }
    }

    // Le disque du bac a changé, ou le tirage est fini : le mouvement n'a plus lieu d'être.
    LaunchedEffect(current?.key, riffle == null) {
        if (riffle != null) return@LaunchedEffect
        motion.flip = null
        motion.angle.snapTo(0f)
    }

    LaunchedEffect(riffle) {
        if (riffle == null) return@LaunchedEffect
        var front = from
        // Sans animations, le disque tiré remplace simplement le précédent.
        if (reduced || front == null) {
            drawn()
            return@LaunchedEffect
        }
        motion.angle.snapTo(0f)
        launch { motion.discOut.animateTo(0f, tween(DISC_MS, easing = EaseInOut)) }
        delay(RIFFLE_DELAY_MS)
        riffle.forEachIndexed { index, next ->
            motion.angle.snapTo(0f)
            motion.flip = Flip(checkNotNull(front), next)
            val duration = (FLIP_MS * PACE[min(index, PACE.lastIndex)]).toInt()
            motion.angle.animateTo(FLAT_ANGLE, tween(duration, easing = FALL))
            front = next
            motion.angle.snapTo(0f)
            motion.flip = Flip(next)
            delay(FLIP_GAP_MS)
        }
        motion.discOut.animateTo(1f, tween(DISC_MS, easing = EaseInOut))
        drawn()
    }
}

/**
 * La première pochette. Le doigt qui descend la rabat et découvre la suivante ; celui qui monte
 * relève la précédente. Les mêmes gestes sont proposés comme actions d'accessibilité.
 */
@Composable
internal fun FlippingSleeve(
    motion: CrateMotion,
    records: List<CrateRecord>,
    current: CrateRecord?,
    riffling: Boolean,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (current == null) return
    val scope = rememberCoroutineScope()
    val latestRecords by rememberUpdatedState(records)
    val latest by rememberUpdatedState(current)
    val busy by rememberUpdatedState(riffling)
    val step by rememberUpdatedState(onStep)
    val description = stringResource(R.string.content_desc_crate_sleeve, current.title)
    val next = stringResource(R.string.content_desc_crate_next)
    val previous = stringResource(R.string.content_desc_crate_previous)

    suspend fun release(dragDp: Float) {
        val moving = motion.flip
        motion.settling = true
        try {
            val commit = abs(dragDp) > COMMIT_DP
            val forward = dragDp > 0
            if (moving != null) {
                motion.angle.animateTo(if (forward == commit) FLAT_ANGLE else 0f, tween(SETTLE_MS))
                val target = if (forward) moving.under else moving.front
                if (commit && target != null) {
                    motion.angle.snapTo(0f)
                    motion.flip = Flip(target)
                    step(if (forward) 1 else -1)
                } else {
                    motion.angle.snapTo(0f)
                    motion.flip = null
                }
            }
            motion.discOut.animateTo(1f, tween(DISC_MS, easing = EaseInOut))
        } finally {
            motion.settling = false
        }
    }

    Box(
        modifier
            .semantics {
                contentDescription = description
                if (latestRecords.size > 1 && !busy) {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(next) {
                                step(1)
                                true
                            },
                            CustomAccessibilityAction(previous) {
                                step(-1)
                                true
                            },
                        )
                }
            }.pointerInput(Unit) {
                var dragDp = 0f
                var accepted = false
                detectVerticalDragGestures(
                    onDragStart = {
                        dragDp = 0f
                        accepted = !busy && !motion.settling && latestRecords.size > 1
                        if (accepted) scope.launch { motion.discOut.animateTo(0f, tween(DISC_TUCK_MS)) }
                    },
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        if (!accepted) return@detectVerticalDragGestures
                        dragDp += delta.toDp().value
                        val forward = dragDp > 0
                        val other = latestRecords.step(latest.key, if (forward) 1 else -1) ?: return@detectVerticalDragGestures
                        motion.flip = if (forward) Flip(latest, other) else Flip(other, latest)
                        val travelled = min(FLAT_ANGLE, abs(dragDp) * ANGLE_PER_DP)
                        scope.launch { motion.angle.snapTo(if (forward) travelled else FLAT_ANGLE - travelled) }
                    },
                    onDragEnd = { if (accepted) scope.launch { release(dragDp) } },
                    onDragCancel = { if (accepted) scope.launch { release(0f) } },
                )
            }
            // Charnière : rien ne dépasse sous le bas de la pochette, elle s'enfonce dans le bac.
            .drawWithContent {
                clipRect(left = -size.width, top = -size.height, right = size.width * 2, bottom = size.height) {
                    this@drawWithContent.drawContent()
                }
            },
    ) {
        val flip = motion.flip
        if (flip == null) {
            key(current.key) { Sleeve(current, Modifier.fillMaxSize()) }
        } else {
            flip.under?.let { under ->
                key("under" to under.key) {
                    Sleeve(under, Modifier.fillMaxSize().shaded { UNDER_SHADE * (1f - motion.angle.value / FLAT_ANGLE) })
                }
            }
            key(flip.front.key) {
                Sleeve(
                    flip.front,
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 1f)
                            // Le haut vient vers l'utilisateur.
                            rotationX = -motion.angle.value
                            cameraDistance = CAMERA_DISTANCE * density
                        }.shaded { FALLING_SHADE * motion.angle.value / FLAT_ANGLE },
                )
            }
        }
    }
}

/** Voile noir, lu au dessin. */
private fun Modifier.shaded(alpha: () -> Float): Modifier =
    drawWithContent {
        drawContent()
        drawRect(Color.Black, alpha = alpha().coerceIn(0f, 1f))
    }
