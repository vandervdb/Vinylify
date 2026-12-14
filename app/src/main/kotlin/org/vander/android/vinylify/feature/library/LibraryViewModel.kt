package org.vander.android.vinylify.feature.library

import co.touchlab.kermit.Logger
import org.vander.android.vinylify.feature.ContentKind
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import org.vander.android.vinylify.feature.home.HomeFilter
import org.vander.android.vinylify.util.logFailure
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.SpotifyClient
import org.vander.spotify.auth.SessionState
import javax.inject.Inject

/**
 * @property detail artistes d'un album ; `null` pour les autres genres.
 * @property trackCount nombre de titres d'une playlist ; `0` pour les autres genres.
 */
data class LibraryRow(
    val id: String,
    val kind: ContentKind,
    val title: String,
    val coverUrl: String?,
    val detail: String? = null,
    val trackCount: Int = 0,
    val artistId: String? = null,
)

/**
 * @property likedCount `null` tant que le total n'est pas connu : la ligne « Titres likés »
 *   n'est alors pas dessinée plutôt que d'afficher un faux « 0 titre ».
 */
data class LibraryUiState(
    /** Les lignes du filtre choisi. */
    val rows: List<LibraryRow> = emptyList(),
    /** Les lignes de chaque filtre : le balayage horizontal montre la page voisine avant qu'elle ne soit choisie. */
    val rowsByFilter: Map<HomeFilter, List<LibraryRow>> = emptyMap(),
    val likedCount: Int? = null,
    val selectedFilter: HomeFilter = HomeFilter.All,
    /** Faux tant que les trois listes n'ont pas répondu : une liste vide n'est alors pas encore « vide ». */
    val isLoaded: Boolean = false,
)

/**
 * Bibliothèque (maquette écran 04) : les mêmes données que l'Accueil, en liste.
 *
 * Il demande lui-même tout ce qu'il liste : l'Accueil, onglet de départ, ne charge au mieux que
 * les playlists. Les `StateFlow` de la lib remplissent la liste à mesure des réponses.
 */
@HiltViewModel
class LibraryViewModel
    @Inject
    constructor(
        private val spotify: SpotifyClient,
        logger: Logger,
    ) : ViewModel() {
        private val log = logger.withTag("LibraryViewModel")

        private val filter = MutableStateFlow(HomeFilter.All)
        private val likedCount = MutableStateFlow<Int?>(null)
        private val loaded = MutableStateFlow(false)
        private val selection = combine(filter, likedCount, loaded) { f, liked, done -> Triple(f, liked, done) }

        val state: StateFlow<LibraryUiState> =
            combine(
                spotify.savedAlbums,
                spotify.playlists,
                spotify.followedArtists,
                selection,
            ) { albums, playlists, artists, (selected, liked, done) ->
                val albumRows =
                    albums.items.map {
                        LibraryRow(it.id, ContentKind.Album, it.name, spotifyImageUrl(it.cover?.url), detail = it.artistNames, artistId = it.artists.firstOrNull()?.id)
                    }
                val playlistRows =
                    playlists.items.map {
                        LibraryRow(it.id.value, ContentKind.Playlist, it.name, spotifyImageUrl(it.cover?.url), trackCount = it.trackCount)
                    }
                val artistRows =
                    artists.items.map { LibraryRow(it.id, ContentKind.Artist, it.name, spotifyImageUrl(it.cover?.url)) }
                val byFilter =
                    mapOf(
                        HomeFilter.All to albumRows + playlistRows + artistRows,
                        HomeFilter.Albums to albumRows,
                        HomeFilter.Playlists to playlistRows,
                        HomeFilter.Artists to artistRows,
                    )
                LibraryUiState(
                    rows = byFilter.getValue(selected),
                    rowsByFilter = byFilter,
                    likedCount = liked,
                    selectedFilter = selected,
                    isLoaded = done,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LibraryUiState())

        init {
            viewModelScope.launch {
                spotify.session.first { it is SessionState.Authorized }
                listOf(
                    launch { spotify.refreshSavedAlbums() },
                    launch { spotify.refreshPlaylists() },
                    launch { spotify.refreshFollowedArtists() },
                ).joinAll()
                loaded.value = true
                likedCount.value = spotify.savedTracksTotal().logFailure(log) { "Liked tracks total failed to load" }.getOrNull()
            }
        }

        fun onFilterSelect(value: HomeFilter) = filter.update { value }

        private companion object {
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }
