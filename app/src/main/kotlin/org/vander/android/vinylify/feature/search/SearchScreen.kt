package org.vander.android.vinylify.feature.search

import org.vander.android.vinylify.feature.artistLink
import org.vander.android.vinylify.feature.albumLink
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Row
import org.vander.android.vinylify.designsystem.component.MarqueeLazyGrid
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import android.content.res.Configuration
import org.vander.android.vinylify.designsystem.component.MarqueeLazyColumn
import org.vander.android.vinylify.feature.ContentKind
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable
import org.vander.android.vinylify.R
import org.vander.android.vinylify.component.ContentRow
import org.vander.android.vinylify.navigation.LocalDestinationScope
import org.vander.android.vinylify.navigation.sharedCover
import org.vander.android.vinylify.navigation.sharedCoverKey
import org.vander.android.vinylify.component.TrackLine
import org.vander.android.vinylify.designsystem.AndroidAppTheme
import org.vander.android.vinylify.designsystem.VinylTextEmphasis
import org.vander.android.vinylify.designsystem.component.VinylFilterChipRow
import org.vander.android.vinylify.designsystem.VinylTextMuted
import org.vander.android.vinylify.designsystem.VinylTextSecondary
import org.vander.android.vinylify.designsystem.VotDimens
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.model.Album
import org.vander.spotify.model.Artist
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.SearchResults

@Serializable
object SearchRoute

fun NavGraphBuilder.searchNavGraph(
    onOpen: (ContentKind, String, cover: String?) -> Unit,
) {
    composable<SearchRoute> {
        val viewModel: SearchViewModel = hiltViewModel()
        val state by viewModel.state.collectAsStateWithLifecycle()
        CompositionLocalProvider(LocalDestinationScope provides this) {
            SearchContent(
                state = state,
                onQueryChange = viewModel::onQueryChange,
                onFilterSelect = viewModel::onFilterSelect,
                // La pochette part avec l'identifiant : l'Album l'affiche avant d'avoir chargé, pour que la même grandisse.
                onAlbumClick = { onOpen(ContentKind.Album, it.id, spotifyImageUrl(it.cover?.url)) },
                onArtistClick = { onOpen(ContentKind.Artist, it.id, spotifyImageUrl(it.cover?.url)) },
                onPlaylistClick = { onOpen(ContentKind.Playlist, it.id.value, spotifyImageUrl(it.cover?.url)) },
                onTrackClick = viewModel::onTrackClick,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun SearchContent(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onFilterSelect: (SearchFilter) -> Unit,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onTrackClick: (org.vander.spotify.model.Track) -> Unit,
    modifier: Modifier = Modifier,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    Column(modifier.statusBarsPadding()) {
        val title = @Composable {
            Text(
                stringResource(R.string.search_title),
                style = MaterialTheme.typography.headlineLarge,
                color = VinylTextEmphasis,
            )
        }
        val field = @Composable { m: Modifier ->
            val keyboard = LocalSoftwareKeyboardController.current
            val focus = LocalFocusManager.current
            val imeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            OutlinedTextField(
                value = state.query,
                onValueChange = onQueryChange,
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                // En paysage le clavier couvre presque tout l'écran : une flèche, dans le champ, le referme.
                trailingIcon =
                    if (imeVisible) {
                        {
                            IconButton(onClick = { focus.clearFocus(); keyboard?.hide() }) {
                                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.content_desc_hide_keyboard))
                            }
                        }
                    } else {
                        null
                    },
                placeholder = { Text(stringResource(R.string.search_hint)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = m,
            )
        }
        // En paysage, le titre et le champ tiennent sur une ligne : la hauteur est pour les résultats.
        if (landscape) {
            Row(
                Modifier.padding(horizontal = VotDimens.screenPadding, vertical = VotDimens.space8),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(VotDimens.space20),
            ) {
                title()
                field(Modifier.weight(1f))
            }
        } else {
            Box(Modifier.padding(start = VotDimens.screenPadding, top = VotDimens.space20, bottom = VotDimens.space12)) { title() }
            field(Modifier.fillMaxWidth().padding(horizontal = VotDimens.screenPadding))
        }
        // Les mêmes pastilles que l'Accueil : le genre choisi part dans le paramètre `type` de Spotify.
        VinylFilterChipRow(
            options = SearchFilter.entries,
            selected = state.filter,
            label = { stringResource(it.labelRes) },
            onSelect = onFilterSelect,
            modifier = Modifier.padding(top = if (landscape) VotDimens.space4 else VotDimens.space12),
        )

        when {
            state.status == SearchStatus.Failed -> Message(stringResource(R.string.search_error))
            state.status == SearchStatus.Loading && state.results.isEmpty -> Message(stringResource(R.string.detail_loading))
            state.status == SearchStatus.Idle -> Message(stringResource(R.string.search_empty_hint))
            state.status == SearchStatus.Done && state.results.isEmpty ->
                Message(stringResource(R.string.search_no_results, state.query))
            else -> Results(state.results, state.filter == SearchFilter.All, onAlbumClick, onArtistClick, onPlaylistClick, onTrackClick)
        }
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize().padding(VotDimens.screenPadding), contentAlignment = Alignment.TopCenter) {
        Text(text, color = VinylTextMuted, modifier = Modifier.padding(top = VotDimens.space32))
    }
}

@Composable
private fun Results(
    results: SearchResults,
    showHeaders: Boolean,
    onAlbumClick: (Album) -> Unit,
    onArtistClick: (Artist) -> Unit,
    onPlaylistClick: (Playlist) -> Unit,
    onTrackClick: (org.vander.spotify.model.Track) -> Unit,
) {
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val padding = PaddingValues(horizontal = VotDimens.screenPadding, vertical = VotDimens.space14)
    if (landscape) {
        // Deux colonnes, les en-têtes de section sur toute la largeur.
        MarqueeLazyGrid(
            columns = GridCells.Fixed(2),
            contentPadding = padding,
            verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
            horizontalArrangement = Arrangement.spacedBy(VotDimens.space20),
        ) {
            gridSection(R.string.search_section_albums, show = showHeaders && results.albums.isNotEmpty())
            gridItems(results.albums, key = { "album:${it.id}" }) { AlbumResult(it, onAlbumClick) }
            gridSection(R.string.search_section_artists, show = showHeaders && results.artists.isNotEmpty())
            gridItems(results.artists, key = { "artist:${it.id}" }) { ArtistResult(it, onArtistClick) }
            gridSection(R.string.search_section_playlists, show = showHeaders && results.playlists.isNotEmpty())
            gridItems(results.playlists, key = { "playlist:${it.id.value}" }) { PlaylistResult(it, onPlaylistClick) }
            gridSection(R.string.search_section_tracks, show = showHeaders && results.tracks.isNotEmpty())
            gridItems(results.tracks, key = { "track:${it.id.value}" }) { TrackResult(it, onTrackClick) }
        }
        return
    }
    MarqueeLazyColumn(
        contentPadding = padding,
        verticalArrangement = Arrangement.spacedBy(VotDimens.space12),
    ) {
        section(R.string.search_section_albums, show = showHeaders && results.albums.isNotEmpty())
        items(results.albums, key = { "album:${it.id}" }) { AlbumResult(it, onAlbumClick) }
        section(R.string.search_section_artists, show = showHeaders && results.artists.isNotEmpty())
        items(results.artists, key = { "artist:${it.id}" }) { ArtistResult(it, onArtistClick) }
        section(R.string.search_section_playlists, show = showHeaders && results.playlists.isNotEmpty())
        items(results.playlists, key = { "playlist:${it.id.value}" }) { PlaylistResult(it, onPlaylistClick) }
        section(R.string.search_section_tracks, show = showHeaders && results.tracks.isNotEmpty())
        items(results.tracks, key = { "track:${it.id.value}" }) { TrackResult(it, onTrackClick) }
    }
}

@Composable
private fun AlbumResult(
    album: Album,
    onClick: (Album) -> Unit,
) {
    ContentRow(
        title = album.name,
        subtitle = stringResource(R.string.library_sub_album, album.artistNames),
        coverUrl = spotifyImageUrl(album.cover?.url),
        round = false,
        onClick = { onClick(album) },
        coverModifier = Modifier.sharedCover(sharedCoverKey(ContentKind.Album, album.id)),
        // L'Album s'en sert de placeholder : sa pochette pleine taille n'est pas encore en cache.
        coverCacheKey = sharedCoverKey("album", album.id),
        onSubtitleClick = artistLink(album.artists.firstOrNull()?.id),
    )
}

@Composable
private fun ArtistResult(
    artist: Artist,
    onClick: (Artist) -> Unit,
) {
    ContentRow(
        artist.name,
        stringResource(R.string.search_artist_sub),
        spotifyImageUrl(artist.cover?.url),
        true,
        { onClick(artist) },
        coverModifier = Modifier.sharedCover(sharedCoverKey(ContentKind.Artist, artist.id)),
        coverCacheKey = sharedCoverKey(ContentKind.Artist, artist.id),
    )
}

@Composable
private fun PlaylistResult(
    playlist: Playlist,
    onClick: (Playlist) -> Unit,
) {
    ContentRow(
        playlist.name,
        androidx.compose.ui.res.pluralStringResource(R.plurals.library_sub_playlist, playlist.trackCount, playlist.trackCount),
        spotifyImageUrl(playlist.cover?.url),
        false,
        { onClick(playlist) },
        coverModifier = Modifier.sharedCover(sharedCoverKey(ContentKind.Playlist, playlist.id.value)),
        coverCacheKey = sharedCoverKey(ContentKind.Playlist, playlist.id.value),
    )
}

@Composable
private fun TrackResult(
    track: org.vander.spotify.model.Track,
    onClick: (org.vander.spotify.model.Track) -> Unit,
) {
    TrackLine(
        null,
        track.name,
        track.artistNames,
        track.durationMs,
        { onClick(track) },
        onTitleClick = albumLink(track.album?.id),
        onSubtitleClick = artistLink(track.artists.firstOrNull()?.id),
    )
}

/** Le pendant de [section] pour la grille : l'en-tête prend toute la largeur. */
private fun androidx.compose.foundation.lazy.grid.LazyGridScope.gridSection(
    titleRes: Int,
    show: Boolean = true,
) {
    if (!show) return
    item(key = "header:$titleRes", span = { GridItemSpan(maxLineSpan) }) {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, color = VinylTextSecondary)
    }
}

/** En-tête de section, omis quand la section est vide. */
private fun androidx.compose.foundation.lazy.LazyListScope.section(
    titleRes: Int,
    show: Boolean = true,
) {
    if (!show) return
    item(key = "header:$titleRes") {
        Text(stringResource(titleRes), style = MaterialTheme.typography.titleMedium, color = VinylTextSecondary)
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF0B0D12, heightDp = 700)
@Composable
private fun SearchContentPreview() {
    AndroidAppTheme {
        SearchContent(
            state =
                SearchUiState(
                    query = "elia",
                    status = SearchStatus.Done,
                    results =
                        SearchResults(
                            albums = listOf(Album("a1", "Nuits blanches", artists = listOf(Artist("r1", "Elia Faure")))),
                            artists = listOf(Artist("r1", "Elia Faure")),
                            playlists = listOf(Playlist(PlaylistId("p1"), "Sillons", trackCount = 38)),
                        ),
                ),
            onQueryChange = {},
            onFilterSelect = {},
            onAlbumClick = {},
            onArtistClick = {},
            onPlaylistClick = {},
            onTrackClick = {},
        )
    }
}
