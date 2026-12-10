package org.vander.android.vinylify.wear

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material.Text
import kotlinx.coroutines.delay
import org.vander.android.vinylify.wearprotocol.WearCommand
import org.vander.android.vinylify.wearprotocol.WearState
import org.vander.android.vinylify.wearprotocol.WearStatus

/** 33 tours un tiers ralentis de moitié, comme la maquette : un tour en 4 secondes. */
private const val DEGREES_PER_MS = 0.09f

@Composable
fun PlayerScreen(
    ui: PlayerUi,
    send: (WearCommand) -> Unit,
    openLyrics: () -> Unit,
) {
    val playing = ui.state?.takeIf { it.status == WearStatus.Playing && ui.error == null }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight) / DESIGN_SIZE
        val position = positionOf(playing, ui.receivedAtMs)
        val resources = LocalContext.current.resources
        // Les polices de l'application : Righteous pour les titres, Michroma façon façade hi-fi.
        val titleFont = remember { resources.getFont(R.font.righteous) }
        val labelFont = remember { resources.getFont(R.font.michroma) }

        Canvas(
            Modifier.fillMaxSize().semantics {
                contentDescription = playing?.let { "${it.title}, ${it.artist}" } ?: "Vinylify"
            },
        ) {
            drawRecord()
            val duration = playing?.durationMs ?: 0
            drawProgress(if (duration > 0) position.toFloat() / duration else 0f)
            if (playing != null) {
                drawCurvedText(playing.title, atTop = true, textSize = 30f, color = TextPrimary, font = titleFont)
                drawCurvedText(playing.artist.uppercase(), atTop = false, textSize = 14f, color = CopperSoft, font = labelFont)
            }
        }

        SpinningLabel(spinning = playing != null && !playing.isPaused)

        if (playing == null) {
            Box(
                Modifier
                    .align(Alignment.Center)
                    .size(unit * 158)
                    .clip(CircleShape)
                    .clickable { send(WearCommand.Refresh) }
                    .padding(unit * 16),
                contentAlignment = Alignment.Center,
            ) {
                // Taille liée au disque : le réglage de police de la montre ferait déborder l'étiquette.
                val size = with(LocalDensity.current) { (unit * 22).toSp() }
                Text(
                    messageFor(ui),
                    color = Ink,
                    fontSize = size,
                    lineHeight = size * 1.2f,
                    fontFamily = FontFamily(Font(R.font.righteous)),
                    textAlign = TextAlign.Center,
                )
            }
            return@BoxWithConstraints
        }

        // Le titre gravé en haut ouvre aussi les paroles, sur toute la largeur d'un titre long.
        Box(
            Modifier
                .offset(unit * 60, unit * 0)
                .size(unit * 280, unit * 112)
                .clickable(onClickLabel = "Voir les paroles", onClick = openLyrics),
        )

        val toggle = if (playing.isPaused) "Lecture" else "Pause"
        RoundButton(unit, 115f, 115f, 170f, toggle, onClick = { send(WearCommand.TogglePlayPause) }, framed = false) {
            if (playing.isPaused) drawPlay() else drawPause()
        }
        RoundButton(unit, 42f, 170f, 60f, "Titre précédent", onClick = { send(WearCommand.Previous) }) { drawSkip(forward = false) }
        RoundButton(unit, 298f, 170f, 60f, "Titre suivant", onClick = { send(WearCommand.Next) }) { drawSkip(forward = true) }
        val heart = if (playing.saved == true) "Retirer des titres likés" else "Ajouter aux titres likés"
        RoundButton(unit, 210f, 296f, 52f, "Voir les paroles", onClick = openLyrics) { drawLines() }
        RoundButton(unit, 138f, 296f, 52f, heart, onClick = { send(WearCommand.ToggleSave) }) {
            drawHeart(filled = playing.saved == true, color = if (playing.saved == null) Rim else Copper)
        }

        Canvas(Modifier.fillMaxSize()) { drawTonearm() }
    }
}

private fun messageFor(ui: PlayerUi): String =
    when {
        ui.busy -> "…"
        ui.error != null -> ui.error
        ui.state?.status == WearStatus.Idle -> "Aucun titre"
        ui.state?.status == WearStatus.Disconnected -> "Spotify ne répond pas"
        else -> "Toucher pour réessayer"
    }

/** La position avance sur la montre entre deux nouvelles du téléphone. */
@Composable
internal fun positionOf(
    state: WearState?,
    receivedAtMs: Long,
): Long {
    var position by remember { mutableLongStateOf(0L) }
    LaunchedEffect(state, receivedAtMs) {
        while (state != null) {
            position = state.positionAfter(SystemClock.elapsedRealtime() - receivedAtMs)
            if (state.isPaused) break
            delay(1_000)
        }
    }
    return if (state == null) 0 else position
}

@Composable
private fun SpinningLabel(spinning: Boolean) {
    var angle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spinning) {
        if (!spinning) return@LaunchedEffect
        var last = withFrameMillis { it }
        while (true) {
            withFrameMillis {
                angle = (angle + (it - last) * DEGREES_PER_MS) % 360f
                last = it
            }
        }
    }
    Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = angle }) { drawLabel() }
}

@Composable
private fun RoundButton(
    unit: Dp,
    x: Float,
    y: Float,
    diameter: Float,
    description: String,
    onClick: () -> Unit,
    framed: Boolean = true,
    icon: DrawScope.() -> Unit,
) {
    val frame = if (framed) Modifier.background(Ink).border(1.dp, Rim, CircleShape) else Modifier
    Box(
        Modifier
            .offset(unit * x, unit * y)
            .size(unit * diameter)
            .clip(CircleShape)
            .then(frame)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(unit * if (framed) 26f else 60f), onDraw = icon)
    }
}

/** Les icônes sont tracées sur une grille de 24, comme dans la maquette. */
private fun DrawScope.shape(
    color: Color,
    vararg points: Pair<Float, Float>,
) {
    val unit = size.width / 24f
    val path = Path()
    points.forEachIndexed { index, (x, y) ->
        if (index == 0) path.moveTo(x * unit, y * unit) else path.lineTo(x * unit, y * unit)
    }
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawPlay() = shape(Ink, 8f to 5f, 19f to 12f, 8f to 19f)

private fun DrawScope.drawPause() {
    shape(Ink, 7f to 5f, 11f to 5f, 11f to 19f, 7f to 19f)
    shape(Ink, 13f to 5f, 17f to 5f, 17f to 19f, 13f to 19f)
}

private fun DrawScope.drawSkip(forward: Boolean) {
    fun x(value: Float) = if (forward) value else 24f - value
    shape(TextPrimary, x(16f) to 5f, x(18f) to 5f, x(18f) to 19f, x(16f) to 19f)
    shape(TextPrimary, x(4f) to 5f, x(15f) to 12f, x(4f) to 19f)
}

private fun DrawScope.drawLines() {
    shape(TextPrimary, 4f to 6f, 20f to 6f, 20f to 8f, 4f to 8f)
    shape(TextPrimary, 4f to 11f, 20f to 11f, 20f to 13f, 4f to 13f)
    shape(TextPrimary, 4f to 16f, 14f to 16f, 14f to 18f, 4f to 18f)
}

private fun DrawScope.drawHeart(
    filled: Boolean,
    color: Color,
) {
    val u = size.width / 24f
    val path =
        Path().apply {
            moveTo(12 * u, 20 * u)
            cubicTo(9 * u, 18 * u, 4 * u, 14 * u, 4 * u, 9 * u)
            cubicTo(4 * u, 4.5f * u, 10 * u, 3 * u, 12 * u, 6.5f * u)
            cubicTo(14 * u, 3 * u, 20 * u, 4.5f * u, 20 * u, 9 * u)
            cubicTo(20 * u, 14 * u, 15 * u, 18 * u, 12 * u, 20 * u)
            close()
        }
    if (filled) drawPath(path, color) else drawPath(path, color, style = Stroke(2 * u))
}
