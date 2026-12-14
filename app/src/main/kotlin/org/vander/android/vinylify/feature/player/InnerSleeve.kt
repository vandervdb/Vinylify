package org.vander.android.vinylify.feature.player

import org.vander.android.vinylify.feature.link
import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.feature.albumLink
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.VinylCopperDim
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.spotify.model.Track
import org.vander.spotify.model.TrackId

private val Paper = Color(0xFFEFE6D2)
private val PaperInk = Color(0xFF2A2118)
private val PaperInkSoft = Color(0xFF6D5F4A)
private val PaperRule = Color(0xFFA8987C)
private val PaperShape = RoundedCornerShape(3.dp)
private val THUMB_SIZE = 36.dp
private val HEART_SIZE = 14.dp

/**
 * La sous-pochette imprimée : la feuille de papier glissée derrière la pochette, qui porte les
 * titres à suivre. Rentrée, seul son bord dépasse ; [progress] (0 à 1) la fait sortir.
 *
 * Elle remplit la taille que lui donne [modifier] ; son déplacement est fait par l'appelant.
 */
@Composable
fun InnerSleeve(
    tracks: List<Track>,
    savedById: Map<TrackId, Boolean>,
    progress: () -> Float,
    open: Boolean,
    onClose: () -> Unit,
    onPlay: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val heading = stringResource(R.string.sleeve_up_next)
    Box(modifier.shadow(10.dp, PaperShape).background(Paper, PaperShape).clip(PaperShape)) {
        // Sur le bord qui dépasse, écrit de haut en bas.
        Box(
            Modifier.fillMaxSize().graphicsLayer { alpha = 1f - progress() },
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(Modifier.size(width = 16.dp, height = 140.dp), contentAlignment = Alignment.Center) {
                Text(
                    heading,
                    style = DeckLabelTextStyle,
                    color = PaperInk,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.wrapContentWidth(unbounded = true).rotate(90f),
                )
            }
        }
        if (open) {
            Column(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = progress() }
                    .padding(start = VotDimens.space14, top = VotDimens.space6, end = VotDimens.space8, bottom = VotDimens.space8),
            ) {
                val close = stringResource(R.string.sleeve_close)
                Text(
                    heading,
                    style = DeckLabelTextStyle.copy(fontSize = 9.sp),
                    color = PaperInk,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = close, onClick = onClose)
                            .drawBehind {
                                drawLine(
                                    PaperRule,
                                    Offset(0f, size.height),
                                    Offset(size.width, size.height),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                                )
                            }.padding(vertical = VotDimens.space8),
                )
                if (tracks.isEmpty()) {
                    Text(
                        stringResource(R.string.sleeve_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = PaperInkSoft,
                        modifier = Modifier.padding(top = VotDimens.space12),
                    )
                } else {
                    val measurer = rememberTextMeasurer()
                    val style = durationStyle()
                    val density = LocalDensity.current
                    // La colonne des durées épouse la plus longue de la file : les cœurs la serrent de près.
                    val durationWidth =
                        remember(tracks, style, density) {
                            with(density) { tracks.maxOf { measurer.measure(formatTime(it.durationMs), style).size.width }.toDp() }
                        }
                    LazyColumn(
                        Modifier.fillMaxSize().padding(top = VotDimens.space4),
                        verticalArrangement = Arrangement.spacedBy(VotDimens.space2),
                    ) {
                        // Un même titre peut revenir plusieurs fois dans la file : la place fait l'identité.
                        itemsIndexed(tracks) { index, track ->
                            SleeveRow(track, liked = savedById[track.id] == true, durationWidth, onClick = { onPlay(index) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SleeveRow(
    track: Track,
    liked: Boolean,
    durationWidth: Dp,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(onClick = onClick).padding(end = VotDimens.space6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VotDimens.space10),
    ) {
        AsyncImage(
            // La plus petite image de l'album : la vignette n'en montre pas davantage.
            model = track.album?.images?.lastOrNull()?.url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(THUMB_SIZE).clip(RoundedCornerShape(2.dp)).background(PaperRule),
        )
        Column(Modifier.weight(1f)) {
            Text(
                track.name,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 16.sp, letterSpacing = 0.sp),
                color = PaperInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.link(albumLink(track.album?.id)),
            )
            val detail = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp)
            Row {
                Text(
                    track.artistNames,
                    style = detail,
                    color = PaperInkSoft,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).link(artistLink(track.artists.firstOrNull()?.id)),
                )
                // À part : des artistes nombreux sont tronqués, pas l'année.
                track.album?.releaseYear?.let { Text(" · $it", style = detail, color = PaperInkSoft, maxLines = 1) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(VotDimens.space4)) {
            // Place gardée même sans cœur, et durées de même largeur : les cœurs s'alignent en colonne.
            Box(Modifier.size(HEART_SIZE)) {
                if (liked) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = stringResource(R.string.content_desc_liked),
                        tint = VinylCopperDim,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            Text(
                formatTime(track.durationMs),
                style = durationStyle(),
                color = PaperInkSoft,
                textAlign = TextAlign.End,
                maxLines = 1,
                modifier = Modifier.width(durationWidth),
            )
        }
    }
}

@Composable
private fun durationStyle() = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, letterSpacing = 0.sp)

/**
 * Toucher [region] (repère du nœud, en pixels) appelle [onTap]. Seul un appui sans déplacement
 * compte : un glissement parti de là reste à la pochette. À poser après le geste du bras sur le
 * même nœud, pour que le bras, s'il est saisi, passe en premier.
 */
fun Modifier.sleeveTap(
    enabled: Boolean,
    region: (width: Float) -> Rect,
    onTap: () -> Unit,
): Modifier =
    if (!enabled) {
        this
    } else {
        composed {
            val currentTap by rememberUpdatedState(onTap)
            pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Initial)
                    if (!region(size.width.toFloat()).contains(down.position)) return@awaitEachGesture
                    while (true) {
                        val change =
                            awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id }
                                ?: return@awaitEachGesture
                        if (change.isConsumed) return@awaitEachGesture
                        if ((change.position - down.position).getDistance() > viewConfiguration.touchSlop) return@awaitEachGesture
                        if (!change.pressed) {
                            change.consume()
                            currentTap()
                            return@awaitEachGesture
                        }
                    }
                }
            }
        }
    }
