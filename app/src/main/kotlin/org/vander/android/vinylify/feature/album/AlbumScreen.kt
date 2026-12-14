package org.vander.android.vinylify.feature.album

import org.vander.android.vinylify.feature.link
import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.component.LandscapeCoverSize
import org.vander.android.vinylify.component.DetailLandscapeFrame
import org.vander.android.vinylify.component.DetailLandscape
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import android.content.res.Configuration
import org.vander.android.vinylify.designsystem.ListTitleTextStyle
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.SpotifyTrackCover
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.navigation.sharedCover
import org.vander.android.vinylify.navigation.sharedCoverKey
import org.vander.android.vinylify.component.TrackLine
import org.vander.android.vinylify.feature.DetailState
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.model.AlbumDetail

/** `id` est lu par [AlbumViewModel] dans le `SavedStateHandle` : le nom de la propriété fait la clé. */
@Serializable
data class AlbumRoute(
    val id: String,
    /** Pochette déjà affichée par l'écran d'où l'on vient : elle reste visible pendant le chargement. */
    val cover: String? = null,
) {
    companion object {
        const val ARG_ID = "id"
    }
}

fun NavGraphBuilder.albumNavGraph(onBack: () -> Unit) {
    composable<AlbumRoute> { entry ->
        val viewModel: AlbumViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        val route = entry.toRoute<AlbumRoute>()
        CompositionLocalProvider(LocalDestinationScope provides this) {
            AlbumScreen(
                state = state,
                onBack = onBack,
                onRetry = viewModel::load,
                onPlayAlbum = viewModel::playAlbum,
                onTrackClick = viewModel::playTrack,
                modifier = Modifier.fillMaxSize(),
                coverUrl = route.cover,
                coverKey = sharedCoverKey("album", route.id),
            )
        }
    }
}

@Composable
fun AlbumScreen(
    state: DetailState<AlbumDetail>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayAlbum: () -> Unit,
    onTrackClick: (org.vander.spotify.model.Track) -> Unit,
    modifier: Modifier = Modifier,
    coverUrl: String? = null,
    coverKey: String? = null,
) {
    // Un seul modificateur, du chargement à l'album chargé : la pochette partagée ne change pas de clé en route.
    val cover = if (coverKey != null) Modifier.sharedCover(coverKey) else Modifier
    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        AlbumLandscape(state, onBack, onRetry, onPlayAlbum, onTrackClick, cover, coverUrl, coverKey, modifier)
        return
    }
    Column(modifier.statusBarsPadding()) {
        // `‹` : registre push (on dépile), pas le `⌄` d'une modale.
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.content_desc_back), tint = VinylTextEmphasis)
        }
        when (state) {
            DetailState.Loading ->
                Column(Modifier.fillMaxSize()) {
                    // Même place que la première ligne de l'album chargé : la pochette ne bouge pas à l'arrivée du contenu.
                    if (coverUrl != null) {
                        Box(Modifier.padding(horizontal = VotDimens.screenPadding, vertical = VotDimens.space12)) {
                            SpotifyTrackCover(
                                cover.fillMaxWidth().aspectRatio(1f),
                                model = coverUrl,
                                placeholderMemoryCacheKey = coverKey,
                            )
                        }
                    }
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.detail_loading), color = VinylTextMuted)
                    }
                }
            DetailState.Failed -> FailedMessage(onRetry)
            is DetailState.Loaded -> Loaded(state.value, onPlayAlbum, onTrackClick, cover, coverKey)
        }
    }
}

/** Paysage : voir [DetailLandscape]. */
@Composable
private fun AlbumLandscape(
    state: DetailState<AlbumDetail>,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayAlbum: () -> Unit,
    onTrackClick: (org.vander.spotify.model.Track) -> Unit,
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
                model = spotifyImageUrl(detail.album.cover?.url),
                placeholderMemoryCacheKey = coverKey,
            )
        },
        info = {
            val kicker = listOfNotNull(stringResource(R.string.album_kind), detail.album.releaseYear?.toString()).joinToString(" · ")
            Text(kicker.withNumerals(), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
            Text(detail.album.name, style = MaterialTheme.typography.headlineMedium, color = VinylTextEmphasis, maxLines = 3, overflow = TextOverflow.Ellipsis)
            Text(detail.album.artistNames, style = ListTitleTextStyle, color = VinylTextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.link(artistLink(detail.album.artists.firstOrNull()?.id)))
            Spacer(Modifier.height(VotDimens.space12))
            Button(onClick = onPlayAlbum) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
            Spacer(Modifier.height(VotDimens.space8))
            val minutes = (detail.durationMs / 60_000).toInt()
            Text(
                pluralStringResource(R.plurals.album_summary, detail.tracks.size, detail.tracks.size, minutes).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        },
    ) {
        items(detail.tracks, key = { it.id.value }) { track ->
            TrackLine(track.trackNumber, track.name, track.artistNames.takeIf { it != detail.album.artistNames }, track.durationMs, { onTrackClick(track) }, onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
    }
}

@Composable
private fun Loaded(
    detail: AlbumDetail,
    onPlayAlbum: () -> Unit,
    onTrackClick: (org.vander.spotify.model.Track) -> Unit,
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
                model = spotifyImageUrl(detail.album.cover?.url),
                placeholderMemoryCacheKey = coverKey,
            )
        }
        item(key = "title") {
            Column {
                Spacer(Modifier.height(VotDimens.space8))
                val kicker = listOfNotNull(stringResource(R.string.album_kind), detail.album.releaseYear?.toString()).joinToString(" · ")
                Text(kicker.withNumerals(), style = MaterialTheme.typography.labelLarge, color = VinylTextSecondary)
                Text(detail.album.name, style = MaterialTheme.typography.headlineLarge, color = VinylTextEmphasis)
                Text(detail.album.artistNames, style = ListTitleTextStyle, color = VinylTextSecondary, modifier = Modifier.link(artistLink(detail.album.artists.firstOrNull()?.id)))
            }
        }
        item(key = "play") {
            Button(onClick = onPlayAlbum) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Text(stringResource(R.string.action_listen))
            }
        }
        item(key = "summary") {
            val minutes = (detail.durationMs / 60_000).toInt()
            Text(
                pluralStringResource(R.plurals.album_summary, detail.tracks.size, detail.tracks.size, minutes).withNumerals(),
                style = MaterialTheme.typography.bodySmall,
                color = VinylTextSecondary,
            )
        }
        items(detail.tracks, key = { it.id.value }) { track ->
            TrackLine(track.trackNumber, track.name, track.artistNames.takeIf { it != detail.album.artistNames }, track.durationMs, { onTrackClick(track) }, onSubtitleClick = artistLink(track.artists.firstOrNull()?.id))
        }
    }
}

@Composable
internal fun FailedMessage(onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(VotDimens.screenPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(stringResource(R.string.detail_error), color = VinylTextMuted)
        Spacer(Modifier.height(VotDimens.space12))
        Button(onClick = onRetry) { Text(stringResource(R.string.snack_retry)) }
    }
}
