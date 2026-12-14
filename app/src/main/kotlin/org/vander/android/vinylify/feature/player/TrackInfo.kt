package org.vander.android.vinylify.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import org.vander.android.vinylify.R
import org.vander.android.vinylify.designsystem.DeckLabelTextStyle
import org.vander.android.vinylify.designsystem.DeckTitleTextStyle
import org.vander.android.vinylify.designsystem.VinylOutline
import org.vander.android.vinylify.designsystem.VinylSurfaceHigh
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.android.NowPlaying

/**
 * Ce que le titre en cours dit de lui hors du lecteur : année de l'album, avatar et genres.
 * Chaque champ reste vide tant qu'il n'est pas lu, ou si Spotify le refuse.
 */
data class TrackInfo(
    val year: Int? = null,
    val avatarUrl: String? = null,
    val genres: List<String> = emptyList(),
)

/** L'artiste du titre : libellé, avatar rond et nom, un toucher sur l'avatar ou le nom ouvre sa page. */
@Composable
internal fun ArtistCard(
    nowPlaying: NowPlaying,
    info: TrackInfo,
    onOpenArtist: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Inerte tant que l'ID manque (fichier local, publicité) : rien vers quoi naviguer.
    val artistId = nowPlaying.artistId
    Row(modifier, verticalAlignment = Alignment.Top) {
        // Aligné sur le haut de l'avatar, pas sur le centre de l'ensemble.
        Text(
            stringResource(R.string.track_fact_artist),
            style = DeckLabelTextStyle,
            color = VinylTextMuted,
            modifier = Modifier.width(FactLabelWidth).padding(top = (AvatarSize - LabelHeight) / 2),
        )
        // Le nom sous l'avatar : à côté, la colonne des valeurs est trop étroite pour lui.
        Column(
            Modifier.weight(1f).clickable(enabled = artistId != null) { artistId?.let(onOpenArtist) },
            verticalArrangement = Arrangement.spacedBy(VotDimens.space6),
        ) {
            ArtistAvatar(nowPlaying, info)
            Text(
                nowPlaying.artist,
                style = MaterialTheme.typography.titleMedium,
                color = VinylTextEmphasis,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArtistAvatar(
    nowPlaying: NowPlaying,
    info: TrackInfo,
) {
    val avatar = Modifier.size(AvatarSize).clip(CircleShape).background(VinylSurfaceHigh).border(1.dp, VinylOutline, CircleShape)
    val url = spotifyImageUrl(info.avatarUrl)
    if (url != null) {
        AsyncImage(model = url, contentDescription = null, contentScale = ContentScale.Crop, modifier = avatar)
    } else {
        Box(avatar, contentAlignment = Alignment.Center) {
            Text(nowPlaying.artist.take(1).uppercase(), style = DeckTitleTextStyle, color = VinylTextMuted)
        }
    }
}

/** Album et année, comme à gauche de la maquette ; l'album ouvre sa page. */
@Composable
internal fun TrackFacts(
    nowPlaying: NowPlaying,
    info: TrackInfo,
    onOpenAlbum: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val albumId = nowPlaying.albumId
    Column(modifier, verticalArrangement = Arrangement.spacedBy(VotDimens.space8)) {
        Fact(R.string.track_fact_album) {
            Text(
                nowPlaying.album,
                style = FactValueStyle(),
                color = VinylTextEmphasis,
                modifier = Modifier.clickable(enabled = albumId != null) { albumId?.let(onOpenAlbum) },
            )
        }
        info.year?.let { year ->
            Fact(R.string.track_fact_year) { Text(year.toString(), style = FactValueStyle(), color = VinylTextEmphasis) }
        }
        if (info.genres.isNotEmpty()) {
            Fact(R.string.track_fact_genre) {
                Text(info.genres.joinToString(", "), style = FactValueStyle(), color = VinylTextEmphasis)
            }
        }
    }
}

@Composable
private fun Fact(
    label: Int,
    value: @Composable () -> Unit,
) {
    Row(verticalAlignment = Alignment.Top) {
        Text(stringResource(label), style = DeckLabelTextStyle, color = VinylTextMuted, modifier = Modifier.width(FactLabelWidth))
        Box(Modifier.weight(1f)) { value() }
    }
}

@Composable
private fun FactValueStyle() = MaterialTheme.typography.bodySmall

private val AvatarSize = 56.dp
private val LabelHeight = 14.dp
private val FactLabelWidth = 76.dp
