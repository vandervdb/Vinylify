package org.vander.android.vinylify.feature.playlist

import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.feature.albumLink
import org.vander.android.vinylify.component.LandscapeCoverSize
import org.vander.android.vinylify.component.DetailLandscapeFrame
import org.vander.android.vinylify.component.DetailLandscape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxHeight
import android.content.res.Configuration
import androidx.compose.foundation.layout.padding
import org.vander.android.vinylify.feature.ContentKind
import org.vander.android.vinylify.navigation.sharedCoverKey
import org.vander.android.vinylify.navigation.sharedCover
import org.vander.android.vinylify.navigation.LocalDestinationScope
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.toRoute
import org.vander.android.vinylify.designsystem.withNumerals
import org.vander.android.vinylify.designsystem.component.MarqueeLazyColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.SpotifyTrackCover
import org.vander.android.vinylify.component.TrackLine
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.feature.DetailState
import org.vander.android.vinylify.feature.album.FailedMessage
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.model.PlaylistDetail
import org.vander.spotify.model.Track

@Serializable
data class PlaylistRoute(
    val id: String,
    /** Pochette déjà affichée par l'écran d'où l'on vient : elle reste visible pendant le chargement. */
    val cover: String? = null,
) {
    companion object {
        const val ARG_ID = "id"
    }
}

fun NavGraphBuilder.playlistNavGraph(onBack: () -> Unit) {
    composable<PlaylistRoute> { entry ->
        val viewModel: PlaylistViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val route = entry.toRoute<PlaylistRoute>()
        CompositionLocalProvider(LocalDestinationScope provides this) {
            PlaylistScreen(
                state = state,
                onBack = onBack,
                onRetry = viewModel::load,
                onPlay = viewModel::playPlaylist,
                onTrackClick = viewModel::playTrack,
                modifier = Modifier.fillMaxSize(),
                coverUrl = route.cover,
                coverKey = sharedCoverKey(ContentKind.Playlist, route.id),
            )
        }
    }
}

@Composable
fun PlaylistScreen(
    state: DetailState<PlaylistDetail>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    coverKey: String? = null,
) {
    // Un seul modificateur, du chargement à la page chargée : la pochette partagée ne change pas de clé en route.
    val cover = if (coverKey != null) Modifier.sharedCover(coverKey) else Modifier
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        PlaylistLandscape(state, onBack, onRetry, onPlay, onTrackClick, cover, coverUrl, coverKey, modifier)
        return
    }
    Column(modifier.statusBarsPadding()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
        }
        when (state) {
            DetailState.Loading ->
                Column(Modifier.fillMaxSize()) {
                    // Même place que la pochette de la page chargée : elle ne bouge pas à l'arrivée du contenu.
                    if (coverUrl != null) {
                        Box(Modifier.padding(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12)) {
                            SpotifyTrackCover(cover.fillMaxWidth().aspectRatio(1f), model = coverUrl, placeholderMemoryCacheKey = coverKey)
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                    }
                }
            DetailState.Failed -> FailedMessage(onRetry)
            is DetailState.Loaded -> Loaded(state.value, onPlay, onTrackClick, cover, coverKey)
        }
    }
}

/** Paysage : voir [DetailLandscape]. */
@Composable
private fun PlaylistLandscape(
    state: DetailState<PlaylistDetail>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
    cover: Modifier,
    coverUrl: String?,
    coverKey: String?,
    modifier: Modifier,
) {
    if (state !is DetailState.Loaded) {
        DetailLandscapeFrame(onBack, modifier) {
            when (state) {
                DetailState.Failed -> FailedMessage(onRetry)
                else -> {
                    Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) {
                        SpotifyTrackCover(cover.size(LandscapeCoverSize), model = coverUrl, placeholderMemoryCacheKey = coverKey)
                    }
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                    }
                }
            }
        }
        return
    }
    val detail = state.value
    DetailLandscape(
        onBack = onBack,
        modifier = modifier,
        cover = {
            SpotifyTrackCover(
                cover.size(LandscapeCoverSize),
                model = spotifyImageUrl(detail.playlist.cover?.url),
                placeholderMemoryCacheKey = coverKey,
            )
        },
        info = {
            Text(stringResource(R.string.playlist_kind), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
            Text(detail.playlist.name, style = MaterialTheme.typography.headlineMedium, color = VinylTextEmphasis, maxLines = 3, overflow = TextOverflow.Ellipsis)
            detail.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = VinylTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis) }
            Spacer(Modifier.height(VotDimens.space12))
            Button(onClick = onPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
            Spacer(Modifier.height(VotDimens.space8))
            Text(
                pluralStringResource(R.plurals.playlist_summary, detail.totalTracks, detail.totalTracks).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        },
    ) {
        itemsIndexed(detail.tracks, key = { index, track -> "$index:${track.id.value}" }) { index, track ->
            TrackLine(index + 1, track.name, track.artistNames, track.durationMs, { onTrackClick(track) }, onTitleClick = albumLink(track.album?.id), onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
    }
}

@Composable
private fun Loaded(
    detail: PlaylistDetail,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
    coverModifier: Modifier,
    coverKey: String?,
) {
    MarqueeLazyColumn(
        contentPadding = PaddingValues(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12),
        verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        item(key = "cover") {
            SpotifyTrackCover(
                coverModifier.fillMaxWidth().aspectRatio(1f),
                model = spotifyImageUrl(detail.playlist.cover?.url),
                placeholderMemoryCacheKey = coverKey,
            )
        }
        item(key = "title") {
            Column {
                Spacer(Modifier.height(VotDimens.space8))
                Text(stringResource(R.string.playlist_kind), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
                Text(detail.playlist.name, style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis)
                detail.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = VinylTextSecondary) }
            }
        }
        item(key = "play") {
            Button(onClick = onPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
        }
        item(key = "summary") {
            Text(
                pluralStringResource(R.plurals.playlist_summary, detail.totalTracks, detail.totalTracks).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        }
        // Index dans la clé : un même titre peut figurer plusieurs fois dans une playlist.
        itemsIndexed(detail.tracks, key = { index, track -> "$index:${track.id.value}" }) { index, track ->
            TrackLine(index + 1, track.name, track.artistNames, track.durationMs, { onTrackClick(track) }, onTitleClick = albumLink(track.album?.id), onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
    }
}
