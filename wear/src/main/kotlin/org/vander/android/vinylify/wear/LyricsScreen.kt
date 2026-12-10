package org.vander.android.vinylify.wear

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.wear.compose.material.Text
import org.vander.android.vinylify.wearprotocol.WearLyrics
import org.vander.android.vinylify.wearprotocol.WearLyricsStatus

/**
 * La ligne chantée sur une grande étiquette, la précédente et la suivante gravées autour.
 * Un tap sur l'étiquette ramène au lecteur.
 */
@Composable
fun LyricsScreen(
    ui: PlayerUi,
    load: () -> Unit,
    close: () -> Unit,
) {
    val title = ui.state?.title
    LaunchedEffect(title) { load() }
    val lyrics = ui.lyrics?.takeIf { it.title == title }
    val position = positionOf(ui.state, ui.receivedAtMs)
    val index = lyrics?.lineIndexAt(position) ?: -1
    val resources = LocalContext.current.resources
    val font = remember { resources.getFont(R.font.righteous) }

    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
        val unit = minOf(maxWidth, maxHeight) / DESIGN_SIZE
        Canvas(Modifier.fillMaxSize()) {
            drawRecord()
            lyrics?.lines?.getOrNull(index - 1)?.let { drawCurvedText(it.text, atTop = true, textSize = 20f, color = Muted, font = font) }
            lyrics?.lines?.getOrNull(index + 1)?.let { drawCurvedText(it.text, atTop = false, textSize = 20f, color = Muted, font = font) }
        }
        Box(
            Modifier
                .align(Alignment.Center)
                .size(unit * 250)
                .clip(CircleShape)
                .background(Copper)
                .clickable(onClickLabel = "Retour au lecteur", onClick = close)
                .padding(unit * 24),
            contentAlignment = Alignment.Center,
        ) {
            val size = with(LocalDensity.current) { (unit * 26).toSp() }
            Text(
                textFor(lyrics, index),
                color = Ink,
                fontSize = size,
                lineHeight = size * 1.2f,
                fontFamily = FontFamily(Font(R.font.righteous)),
                textAlign = TextAlign.Center,
                maxLines = 5,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Une ligne vide marque un passage instrumental, comme l'attente de la première. */
private fun textFor(
    lyrics: WearLyrics?,
    index: Int,
): String =
    when (lyrics?.status) {
        null -> "…"
        WearLyricsStatus.Synced -> lyrics.lines.getOrNull(index)?.text?.ifBlank { null } ?: "♪"
        WearLyricsStatus.NotSynced -> "Paroles non synchronisées"
        WearLyricsStatus.Instrumental -> "Instrumental"
        WearLyricsStatus.NotFound -> "Pas de paroles"
        WearLyricsStatus.Failed -> "Paroles indisponibles"
    }
