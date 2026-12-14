package org.vander.android.vinylify.feature.artist

import org.vander.android.vinylify.feature.albumLink
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import android.content.res.Configuration
import org.vander.android.vinylify.feature.ContentKind
import androidx.navigation.toRoute
import org.vander.android.vinylify.designsystem.withNumerals
import org.vander.android.vinylify.designsystem.component.MarqueeLazyColumn
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.SpotifyTrackCover
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.navigation.sharedCover
import org.vander.android.vinylify.navigation.sharedCoverKey
import org.vander.android.vinylify.component.TrackLine
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.feature.DetailState
import org.vander.android.vinylify.feature.album.FailedMessage
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.model.Album
import org.vander.spotify.model.ArtistDetail
import org.vander.spotify.model.Track

@Serializable
data class ArtistRoute(
    val id: String,
    /** Photo déjà affichée par l'écran d'où l'on vient : elle reste visible pendant le chargement. */
    val cover: String? = null,
) {
    companion object {
        const val ARG_ID = "id"
    }
}

fun NavGraphBuilder.artistNavGraph(
    onBack: () -> Unit,
    onOpenAlbum: (id: String, cover: String?) -> Unit,
) {
    composable<ArtistRoute> { entry ->
        val viewModel: ArtistViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val isFollowing by viewModel.isFollowing.collectAsStateWithLifecycle()
        val followFailed by viewModel.followFailed.collectAsStateWithLifecycle()
        val route = entry.toRoute<ArtistRoute>()
        CompositionLocalProvider(LocalDestinationScope provides this) {
        ArtistScreen(
            state = state,
            isFollowing = isFollowing,
            followFailed = followFailed,
            onToggleFollow = viewModel::toggleFollow,
            onBack = onBack,
            onRetry = viewModel::load,
            onPlayArtist = viewModel::playArtist,
            onTrackClick = viewModel::playTrack,
            onAlbumClick = { onOpenAlbum(it.id, spotifyImageUrl(it.cover?.url)) },
            modifier = Modifier.fillMaxSize(),
            coverUrl = route.cover,
            coverKey = sharedCoverKey(ContentKind.Artist, route.id),
        )
        }
    }
}

@Composable
fun ArtistScreen(
    state: DetailState<ArtistDetail>,
    isFollowing: Boolean?,
    followFailed: Boolean,
    onToggleFollow: () -> Unit,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayArtist: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onAlbumClick: (Album) -> Unit,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    coverKey: String? = null,
) {
    // Un seul modificateur, du chargement à la page chargée : la photo partagée ne change pas de clé en route.
    val cover = if (coverKey != null) Modifier.sharedCover(coverKey) else Modifier
    BackFrame(modifier, onBack) {
        when (state) {
            DetailState.Loading ->
                Column(Modifier.fillMaxSize()) {
                    // Même place que l'en-tête de la page chargée : la photo ne bouge pas à l'arrivée du contenu.
                    if (coverUrl != null) {
                        Box(
                            Modifier.fillMaxWidth().padding(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            SpotifyTrackCover(cover.size(160.dp).clip(CircleShape), model = coverUrl, placeholderMemoryCacheKey = coverKey)
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                    }
                }
            DetailState.Failed -> FailedMessage(onRetry)
            is DetailState.Loaded -> Loaded(state.value, isFollowing, followFailed, onToggleFollow, onPlayArtist, onTrackClick, onAlbumClick, cover, coverKey)
        }
    }
}

/** Le retour au-dessus du contenu en portrait ; à gauche en paysage, où la hauteur manque. */
@Composable
private fun BackFrame(
    modifier: Modifier,
    onBack: () -> Unit,
    content: @Composable () -> Unit,
) {
    val back = @Composable {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
        }
    }
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(modifier.statusBarsPadding()) {
            back()
            content()
        }
    } else {
        Column(modifier.statusBarsPadding()) {
            back()
            content()
        }
    }
}

@Composable
private fun Loaded(
    detail: ArtistDetail,
    isFollowing: Boolean?,
    followFailed: Boolean,
    onToggleFollow: () -> Unit,
    onPlayArtist: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onAlbumClick: (Album) -> Unit,
    coverModifier: Modifier,
    coverKey: String?,
) {
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        // Paysage : la photo, le nom et les boutons à gauche, les titres et les albums à droite.
        Row(Modifier.fillMaxSize().padding(bottom = VotDimens.space8)) {
            Column(
                Modifier.weight(1f).fillMaxHeight().padding(horizontal = VotDimens.screenPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ArtistHeader(detail, coverModifier, coverKey, photoSize = 100.dp)
                Spacer(Modifier.height(VotDimens.space12))
                ArtistActions(isFollowing, followFailed, onToggleFollow, onPlayArtist)
            }
            MarqueeLazyColumn(
                modifier = Modifier.weight(1.2f).fillMaxHeight(),
                contentPadding = PaddingValues(end = VotDimens.screenPadding, bottom = VotDimens.space12),
                verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
            ) { artistLists(detail, onTrackClick, onAlbumClick) }
        }
        return
    }
    MarqueeLazyColumn(
        contentPadding = PaddingValues(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12),
        verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        item(key = "header") { ArtistHeader(detail, coverModifier, coverKey, photoSize = 160.dp) }
        item(key = "play") { ArtistActions(isFollowing, followFailed, onToggleFollow, onPlayArtist) }
        artistLists(detail, onTrackClick, onAlbumClick)
    }
}

@Composable
private fun ArtistHeader(
    detail: ArtistDetail,
    coverModifier: Modifier,
    coverKey: String?,
    photoSize: Dp,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        SpotifyTrackCover(
            coverModifier.size(photoSize).clip(CircleShape),
            model = spotifyImageUrl(detail.artist.cover?.url),
            placeholderMemoryCacheKey = coverKey,
        )
        Text(detail.artist.name, style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis, modifier = Modifier.padding(top = VotDimens.space14))
        if (detail.albums.isNotEmpty()) {
            Text(
                pluralStringResource(R.plurals.artist_albums_count, detail.albums.size, detail.albums.size).withNumerals(),
                style = MaterialTheme.typography.bodyMedium,
                color = VinylTextSecondary,
            )
        }
    }
}

@Composable
private fun ArtistActions(
    isFollowing: Boolean?,
    followFailed: Boolean,
    onToggleFollow: () -> Unit,
    onPlayArtist: () -> Unit,
) {
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(VotDimens.space12), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onPlayArtist) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
            if (isFollowing != null) {
                OutlinedButton(onClick = onToggleFollow) {
                    Text(stringResource(if (isFollowing) R.string.artist_following else R.string.artist_follow), color = VinylTextEmphasis)
                }
            }
        }
        if (followFailed) {
            Text(stringResource(R.string.artist_follow_failed), style = MaterialTheme.typography.bodySmall, color = VinylTextMuted)
        }
    }
}

/** Titres populaires puis albums : sous les boutons en portrait, dans la colonne de droite en paysage. */
private fun androidx.compose.foundation.lazy.LazyListScope.artistLists(
    detail: ArtistDetail,
    onTrackClick: (Track) -> Unit,
    onAlbumClick: (Album) -> Unit,
) {
    if (detail.topTracks.isNotEmpty()) {
        item(key = "top-header") { Text(stringResource(R.string.artist_top_tracks), style = MaterialTheme.typography.titleMedium, color = VinylTextEmphasis) }
        itemsIndexed(detail.topTracks.take(TOP_TRACKS_SHOWN), key = { _, t -> "top:${t.id.value}" }) { index, track ->
            TrackLine(index + 1, track.name, track.album?.name, track.durationMs, { onTrackClick(track) }, onTitleClick = albumLink(track.album?.id), onSubtitleClick = albumLink(track.album?.id))
        }
    }
    if (detail.albums.isNotEmpty()) {
        item(key = "albums-header") { Text(stringResource(R.string.artist_albums), style = MaterialTheme.typography.titleMedium, color = VinylTextEmphasis) }
        item(key = "albums") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(VotDimens.space14)) {
                items(detail.albums, key = { it.id }) { album ->
                    Column(Modifier.width(120.dp).clickable { onAlbumClick(album) }) {
                        SpotifyTrackCover(
                            Modifier.sharedCover(sharedCoverKey("album", album.id)).size(120.dp),
                            model = spotifyImageUrl(album.cover?.url),
                            memoryCacheKey = sharedCoverKey("album", album.id),
                        )
                        Text(album.name, style = MaterialTheme.typography.bodySmall, color = VinylTextEmphasis, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

private const val TOP_TRACKS_SHOWN = 5
