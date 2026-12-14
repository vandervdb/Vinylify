package org.vander.android.vinylify.feature.liked

import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.feature.albumLink
import org.vander.android.vinylify.component.LandscapeCoverSize
import org.vander.android.vinylify.component.DetailLandscapeFrame
import org.vander.android.vinylify.component.DetailLandscape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.TrackLine
import org.vander.android.vinylify.designsystem.VinylCopper
import org.vander.android.vinylify.designsystem.VinylCopperDim
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.designsystem.component.MarqueeLazyColumn
import org.vander.android.vinylify.designsystem.withNumerals
import org.vander.android.vinylify.feature.album.FailedMessage
import org.vander.spotify.model.Track

@Serializable
object LikedRoute

fun NavGraphBuilder.likedNavGraph(onBack: () -> Unit) {
    composable<LikedRoute> {
        val viewModel: LikedViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        LikedScreen(
            state = state,
            onBack = onBack,
            onLoadMore = viewModel::loadMore,
            onPlay = viewModel::playAll,
            onTrackClick = viewModel::playTrack,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

@Composable
fun LikedScreen(
    state: LikedUiState,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        LikedLandscape(state, onBack, onLoadMore, onPlay, onTrackClick, modifier)
        return
    }
    Column(modifier.statusBarsPadding()) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
        }
        when {
            state.tracks.isEmpty() && state.failed -> FailedMessage(onLoadMore)
            state.tracks.isEmpty() && state.loading ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                }
            else -> Loaded(state, onLoadMore, onPlay, onTrackClick)
        }
    }
}

/** Paysage : voir [DetailLandscape]. La suite se charge comme en portrait, avant d'atteindre le bas. */
@Composable
private fun LikedLandscape(
    state: LikedUiState,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
    modifier: Modifier,
) {
    if (state.tracks.isEmpty()) {
        DetailLandscapeFrame(onBack, modifier) {
            if (state.failed) {
                FailedMessage(onLoadMore)
            } else {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                }
            }
        }
        return
    }
    DetailLandscape(
        onBack = onBack,
        modifier = modifier,
        cover = {
            Box(
                Modifier.size(LandscapeCoverSize).background(VinylCopperDim, RoundedCornerShape(VotDimens.radiusSleeve)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = VinylCopper, modifier = Modifier.size(LandscapeCoverSize / 3))
            }
        },
        info = {
            Text(stringResource(R.string.playlist_kind), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
            Text(stringResource(R.string.library_liked_title), style = MaterialTheme.typography.headlineMedium, color = VinylTextEmphasis, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(VotDimens.space12))
            Button(onClick = onPlay) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
            Spacer(Modifier.height(VotDimens.space8))
            Text(
                pluralStringResource(R.plurals.playlist_summary, state.total, state.total).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        },
    ) {
        itemsIndexed(state.tracks, key = { index, track -> "$index:${track.id.value}" }) { index, track ->
            if (index >= state.tracks.lastIndex - LOAD_AHEAD) {
                LaunchedEffect(state.tracks.size) { onLoadMore() }
            }
            TrackLine(index + 1, track.name, track.artistNames, track.durationMs, { onTrackClick(track) }, numberWidth = NUMBER_WIDTH, onTitleClick = albumLink(track.album?.id), onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
        if (state.failed) {
            item(key = "retry") { Button(onClick = onLoadMore) { Text(stringResource(R.string.snack_retry)) } }
        }
    }
}

@Composable
private fun Loaded(
    state: LikedUiState,
    onLoadMore: () -> Unit,
    onPlay: () -> Unit,
    onTrackClick: (Track) -> Unit,
) {
    MarqueeLazyColumn(
        contentPadding = PaddingValues(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12),
        verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        item(key = "cover") {
            Box(
                Modifier.size(COVER_SIZE).background(VinylCopperDim, RoundedCornerShape(VotDimens.radiusSleeve)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Favorite, contentDescription = null, tint = VinylCopper, modifier = Modifier.size(COVER_SIZE / 3))
            }
        }
        item(key = "title") {
            Column {
                Spacer(Modifier.height(VotDimens.space8))
                Text(stringResource(R.string.playlist_kind), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
                Text(stringResource(R.string.library_liked_title), style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis)
            }
        }
        item(key = "play") {
            Button(onClick = onPlay, enabled = state.tracks.isNotEmpty()) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
        }
        item(key = "summary") {
            Text(
                pluralStringResource(R.plurals.playlist_summary, state.total, state.total).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        }
        itemsIndexed(state.tracks, key = { index, track -> "$index:${track.id.value}" }) { index, track ->
            // La suite est demandée avant d'atteindre le bas. Après un échec, seul le bouton la redemande.
            if (index >= state.tracks.lastIndex - LOAD_AHEAD) {
                LaunchedEffect(state.tracks.size) { onLoadMore() }
            }
            TrackLine(index + 1, track.name, track.artistNames, track.durationMs, { onTrackClick(track) }, numberWidth = NUMBER_WIDTH, onTitleClick = albumLink(track.album?.id), onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
        if (state.failed) {
            item(key = "retry") { Button(onClick = onLoadMore) { Text(stringResource(R.string.snack_retry)) } }
        }
    }
}

private val COVER_SIZE = 160.dp

/** Quatre chiffres : la collection en compte vite des milliers. */
private val NUMBER_WIDTH = 40.dp

/** Nombre de lignes restantes à partir duquel la page suivante est demandée. */
private const val LOAD_AHEAD = 10
