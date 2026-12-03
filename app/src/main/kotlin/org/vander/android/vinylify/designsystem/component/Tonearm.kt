package org.vander.android.vinylify.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import org.vander.android.vinylify.designsystem.AndroidAppTheme
import org.vander.android.vinylify.designsystem.VinylArmMetal
import org.vander.android.vinylify.designsystem.VinylArmMetalDim
import org.vander.android.vinylify.designsystem.VinylArmShadow
import org.vander.android.vinylify.designsystem.VinylInk
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VotDimens.Deck
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Course du bras entre repos et lecture, en ms. Même valeur que [VinylMiniTurntable]. */
private const val ARM_TRAVEL_MS = 600

/** Descente amortie, comme avec un lève-bras hydraulique, une fois le bras arrivé au-dessus du sillon. */
private const val ARM_DROP_MS = 1_400

/** Même courbe que les bras de [VinylLoader] et [VinylMiniTurntable] : les platines bougent pareil. */
private val ARM_EASING = CubicBezierEasing(0.34f, 0.06f, 0.2f, 1f)

/** Rayon du sillon où se pose l'aiguille au début du titre, en fraction du rayon du disque. */
private const val START_RADIUS = 0.93f

/** Rayon atteint en fin de titre. Pas plus près du centre : le sillon serait caché sous la pochette. */
private const val END_RADIUS = 0.40f

/**
 * Bras relevé : l'aiguille est juste au-delà du bord du disque. Plus loin, la cellule sortirait de
 * l'écran : le disque est calé à droite, à la marge près.
 */
private const val REST_RADIUS = 1.1f

/** Longueur pivot → aiguille, en rayons de disque. */
private const val ARM_LENGTH_RADII = 1.3f

/** Pivot : distance au bord droit du bloc, puis hauteur au-dessus du sommet du disque (fraction du côté de la pochette). */
private const val PIVOT_INSET = 0.03f
private const val PIVOT_RISE = 0.06f

/**
 * Point de la pointe de lecture : l'intersection du cercle de rayon [armLength] centré sur
 * [pivot] (le bras) et du cercle de rayon [needleRadius] centré sur [center] (le sillon).
 *
 * Deux solutions, de part et d'autre de la droite pivot → centre ; on prend la plus à droite,
 * celle qui retombe sur la partie visible du disque. Hors portée (aucune intersection), la
 * pointe est ramenée sur la droite pivot → centre plutôt que de planter.
 */
internal fun solveNeedle(
    pivot: Offset,
    center: Offset,
    armLength: Float,
    needleRadius: Float,
): Offset {
    val dx = center.x - pivot.x
    val dy = center.y - pivot.y
    val d = sqrt(dx * dx + dy * dy)
    if (d == 0f) return pivot
    val ux = dx / d
    val uy = dy / d
    // Distance, le long de pivot → centre, jusqu'au pied de la perpendiculaire menée à la pointe.
    val a = (armLength * armLength + d * d - needleRadius * needleRadius) / (2f * d)
    val h = sqrt((armLength * armLength - a * a).coerceAtLeast(0f))
    val foot = Offset(pivot.x + ux * a, pivot.y + uy * a)
    val first = Offset(foot.x - uy * h, foot.y + ux * h)
    val second = Offset(foot.x + uy * h, foot.y - ux * h)
    return if (first.x >= second.x) first else second
}

/** Zone de prise autour du bras, plus large que son trait : un tube ne se vise pas au doigt. */
private val GRAB_SLOP = 24.dp

/** La prise commence à cette part du bras : près du pivot, l'angle du doigt varie trop vite pour viser. */
private const val GRAB_FROM = 0.35f

/** Cotes de la platine déduites de la taille du bloc, communes au dessin et au geste. */
internal class ArmGeometry(
    size: Size,
) {
    private val unit = size.width / Deck.WIDTH

    /** Diamètre du disque, unité de toutes les cotes du bras. */
    val side = Deck.DISC * unit
    val discRadius = side / 2f
    private val right = Deck.DISC_RIGHT * unit
    private val top = Deck.DISC_BOTTOM * unit - side
    val center = Offset(right - discRadius, top + discRadius)
    val pivot = Offset(right - PIVOT_INSET * side, top - PIVOT_RISE * side)
    val length = ARM_LENGTH_RADII * discRadius

    /** Pointe de lecture à l'avancement [progress] ; `null` : bras au repos, hors du disque. */
    fun needleAt(progress: Float?): Offset = solveNeedle(pivot, center, length, needleRadiusAt(progress) * discRadius)

    /**
     * Inverse de [needleAt] : avancement du titre quand le bras vise [point]. Seule la direction
     * depuis le pivot compte ; hors des sillons, le résultat est borné à 0 ou 1.
     */
    fun progressAt(point: Offset): Float {
        val aim = point - pivot
        val distance = aim.getDistance()
        if (distance == 0f) return 0f
        val axis = center - pivot
        // De l'autre côté de la droite pivot → centre, le rayon remonte : le bras a dépassé la fin.
        if (axis.x * aim.y - axis.y * aim.x >= 0f) return 1f
        val needle = pivot + aim * (length / distance)
        val radius = (needle - center).getDistance() / discRadius
        return ((START_RADIUS - radius) / (START_RADIUS - END_RADIUS)).coerceIn(0f, 1f)
    }

    /** Vrai si [point] est à moins de [slop] de la partie saisissable du bras. */
    fun grabs(
        point: Offset,
        progress: Float?,
        slop: Float,
    ): Boolean {
        val tip = needleAt(progress)
        val from = pivot + (tip - pivot) * GRAB_FROM
        val segment = tip - from
        val toPoint = point - from
        val along = ((toPoint.x * segment.x + toPoint.y * segment.y) / segment.getDistanceSquared()).coerceIn(0f, 1f)
        return (toPoint - segment * along).getDistance() <= slop
    }
}

internal fun needleRadiusAt(progress: Float?): Float =
    if (progress == null) REST_RADIUS else START_RADIUS + (END_RADIUS - START_RADIUS) * progress.coerceIn(0f, 1f)

private fun Offset.rotatedBy(radians: Float): Offset {
    val c = cos(radians)
    val s = sin(radians)
    return Offset(x * c - y * s, x * s + y * c)
}

private fun Offset.angle(): Float = atan2(y, x)

/**
 * Déplacement du bras au doigt. À poser sur le **parent** de [Tonearm], de même taille : un calque
 * captant les gestes par-dessus la pochette la rendrait sourde au balayage.
 *
 * Le geste n'est pris que s'il part du bras ; il est alors consommé dès l'appui, avant les enfants,
 * pour que ni le balayage de la pochette ni le glissement vertical ne réagissent. L'écart entre le
 * doigt et la pointe est conservé : le bras ne saute pas à la prise. Un simple appui ne déplace rien ;
 * il est rendu à [onTap], pour ce que le bras recouvre.
 *
 * @param progress avancement montré par le bras, `null` s'il est au repos ; lu à l'appui.
 * @param onDrag avancement visé, à chaque mouvement.
 * @param onRelease le doigt est levé après un déplacement.
 * @param onCancel le geste est interrompu après un déplacement.
 * @param onTap appui relâché sans déplacement, à la position donnée.
 */
fun Modifier.tonearmDrag(
    enabled: Boolean,
    key: Any?,
    progress: () -> Float?,
    onDrag: (Float) -> Unit,
    onRelease: () -> Unit,
    onCancel: () -> Unit,
    onTap: (Offset) -> Unit = {},
): Modifier {
    if (!enabled) return this
    return pointerInput(key) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val geometry = ArmGeometry(size.toSize())
            val start = progress()
            if (!geometry.grabs(down.position, start, GRAB_SLOP.toPx())) return@awaitEachGesture
            down.consume()
            val grabOffset = (geometry.needleAt(start) - geometry.pivot).angle() - (down.position - geometry.pivot).angle()
            var moved = false
            var released = false
            try {
                while (!released) {
                    val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                    moved = moved || (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                    released = !change.pressed
                    change.consume()
                    if (moved && !released) {
                        onDrag(geometry.progressAt(geometry.pivot + (change.position - geometry.pivot).rotatedBy(grabOffset)))
                    }
                }
            } finally {
                if (moved) {
                    if (released) onRelease() else onCancel()
                } else if (released) {
                    onTap(down.position)
                }
            }
        }
    }
}

/**
 * Vrai quand l'aiguille est posée sur le disque. [down] la fait descendre ; le contact suit au bout
 * de la course du bras, et cesse dès qu'elle se relève.
 *
 * Calculé à part du dessin : certains écrans montrent les VU-mètres sans le bras (paroles en
 * paysage, écrans de nuit), et les aiguilles ne doivent pas dépendre de sa présence.
 */
@Composable
fun rememberNeedleContact(down: Boolean): Boolean {
    var contact by remember { mutableStateOf(down) }
    LaunchedEffect(down) {
        if (down && !contact) delay((ARM_TRAVEL_MS + ARM_DROP_MS).toLong())
        contact = down
    }
    return down && contact
}

/**
 * Bras de platine posé par-dessus un disque qui dépasse d'une pochette (voir le Lecteur).
 *
 * La géométrie se déduit de la largeur du bloc, aux proportions de [Deck]. Le composant ne dessine
 * rien d'autre que le bras et son socle, et ne capte aucun geste : voir [tonearmDrag].
 *
 * - [playing] : l'aiguille descend sur le disque et avance vers l'intérieur avec [progress].
 * - [held] : à l'arrêt, le bras reste en l'air au-dessus du sillon [progress] au lieu de repartir
 *   au repos.
 * - [progress] : de 0 à 1, avancement du titre.
 * - [dragged] : le bras est tenu au doigt, levé, et suit [progress] sans animation.
 */
@Composable
fun Tonearm(
    progress: Float,
    playing: Boolean,
    modifier: Modifier = Modifier,
    held: Boolean = false,
    dragged: Boolean = false,
) {
    val onGroove = playing || held || dragged
    val down = playing && !dragged
    val needleRadius by animateFloatAsState(
        targetValue = needleRadiusAt(progress.takeIf { onGroove }),
        animationSpec = if (dragged) snap() else tween(ARM_TRAVEL_MS, easing = ARM_EASING),
        label = "needleRadius",
    )
    val haptic = LocalHapticFeedback.current
    val liftState = animateFloatAsState(
        targetValue = if (down) 0f else 1f,
        animationSpec =
            if (down) {
                tween(ARM_DROP_MS, delayMillis = ARM_TRAVEL_MS, easing = LinearOutSlowInEasing)
            } else {
                tween(ARM_TRAVEL_MS, easing = ARM_EASING)
            },
        label = "lift",
        // Le contact de l'aiguille avec le disque.
        finishedListener = { if (it == 0f) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
    )
    val lift by liftState

    Canvas(modifier) { drawTonearm(needleRadius, lift) }
}

/**
 * Dessine le bras, aux proportions de [Deck], la pointe au rayon [needleRadius] (fraction du
 * disque) et levé de [lift] (0 posé, 1 relevé). Sert aussi à l'image du widget.
 */
internal fun DrawScope.drawTonearm(
    needleRadius: Float,
    lift: Float,
) {
    val geometry = ArmGeometry(size)
    val u = geometry.side
    val pivot = geometry.pivot
    val length = geometry.length
    val needle = solveNeedle(pivot, geometry.center, length, needleRadius * geometry.discRadius)
    val angle = atan2(needle.y - pivot.y, needle.x - pivot.x) * 180f / PI.toFloat()

    // Le socle ne se soulève pas : son ombre reste fixe. Celle du bras s'écarte avec la hauteur.
    translate(left = 0.012f * u, top = 0.02f * u) { drawBase(pivot, u, flat = Color.Black.copy(alpha = 0.38f)) }
    val shadow = Color.Black.copy(alpha = 0.55f - 0.27f * lift)
    translate(left = (0.012f + 0.06f * lift) * u, top = (0.02f + 0.09f * lift) * u) {
        drawArm(pivot, u, length, angle, flat = shadow)
    }
    // Levé, le bras paraît un peu plus proche.
    scale(1f + 0.05f * lift, pivot) { drawArm(pivot, u, length, angle, flat = null) }
    drawBase(pivot, u, flat = null)
}

private fun fill(
    brush: Brush,
    flat: Color?,
): Brush = flat?.let { SolidColor(it) } ?: brush

/**
 * Le bras, dessiné à plat le long de +x depuis le pivot puis tourné de [angleDegrees].
 * [flat] non nul : silhouette unie, pour l'ombre.
 */
private fun DrawScope.drawArm(
    pivot: Offset,
    u: Float,
    length: Float,
    angleDegrees: Float,
    flat: Color?,
) {
    rotate(degrees = angleDegrees, pivot = pivot) {
        fun cylinder(
            fromX: Float,
            toX: Float,
            thickness: Float,
            top: Color,
            bottom: Color,
        ) {
            val y0 = pivot.y - thickness / 2f
            drawRoundRect(
                brush = fill(Brush.verticalGradient(listOf(top, bottom), startY = y0, endY = y0 + thickness), flat),
                topLeft = Offset(pivot.x + fromX, y0),
                size = Size(toX - fromX, thickness),
                cornerRadius = CornerRadius(thickness * 0.35f),
            )
        }
        // Contrepoids, derrière le pivot, puis tige qui le relie.
        cylinder(-0.07f * u, 0f, 0.02f * u, VinylArmMetal, VinylArmMetalDim)
        cylinder(-0.21f * u, -0.07f * u, 0.095f * u, VinylArmMetalDim, VinylArmShadow)
        // Tube principal.
        cylinder(0f, length - 0.07f * u, 0.024f * u, VinylArmMetal, VinylArmMetalDim)
        // Cellule : un corps plus épais, puis la pointe accent qui touche le sillon en (length, 0).
        cylinder(length - 0.085f * u, length - 0.02f * u, 0.05f * u, VinylArmMetal, VinylArmMetalDim)
        drawRoundRect(
            brush = fill(SolidColor(VinylCopper), flat),
            topLeft = Offset(pivot.x + length - 0.035f * u, pivot.y - 0.013f * u),
            size = Size(0.04f * u, 0.026f * u),
            cornerRadius = CornerRadius(0.008f * u),
        )
    }
}

/** Socle du pivot : embase, anneau, capuchon. Dessiné après le bras, donc par-dessus. */
private fun DrawScope.drawBase(
    pivot: Offset,
    u: Float,
    flat: Color?,
) {
    fun disc(
        radius: Float,
        top: Color,
        bottom: Color,
    ) = drawCircle(
        brush =
            fill(
                Brush.linearGradient(
                    listOf(top, bottom),
                    start = Offset(pivot.x - radius, pivot.y - radius),
                    end = Offset(pivot.x + radius, pivot.y + radius),
                ),
                flat,
            ),
        radius = radius,
        center = pivot,
    )
    disc(0.07f * u, VinylArmMetal, VinylArmMetalDim)
    disc(0.05f * u, VinylArmShadow, VinylArmMetalDim)
    disc(0.032f * u, VinylArmMetal, VinylArmMetalDim)
    if (flat == null) drawCircle(VinylInk, radius = 0.009f * u, center = pivot)
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0D12, widthDp = 360)
@Composable
private fun TonearmPreview() {
    AndroidAppTheme {
        Tonearm(progress = 0.3f, playing = true, modifier = Modifier.fillMaxWidth().aspectRatio(Deck.WIDTH / Deck.HEIGHT))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0D12, widthDp = 360, name = "Relevé")
@Composable
private fun TonearmRestPreview() {
    AndroidAppTheme {
        Tonearm(progress = 0.3f, playing = false, modifier = Modifier.fillMaxWidth().aspectRatio(Deck.WIDTH / Deck.HEIGHT))
    }
}
