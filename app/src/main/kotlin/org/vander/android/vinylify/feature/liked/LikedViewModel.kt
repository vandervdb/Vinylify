package org.vander.android.vinylify.feature.liked

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.vander.android.vinylify.feature.startIndex
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.model.Track
import javax.inject.Inject

/**
 * @property total nombre de titres likés, connu à la première page.
 * @property nextOffset rang de la page à demander, `null` quand tout est chargé.
 * @property failed la dernière demande a échoué ; les titres déjà chargés restent affichés.
 */
data class LikedUiState(
    val tracks: List<Track> = emptyList(),
    val total: Int = 0,
    val nextOffset: Int? = 0,
    val loading: Boolean = false,
    val failed: Boolean = false,
)

/** Titres likés, chargés page par page au fil du défilement : il peut y en avoir des milliers. */
@HiltViewModel
class LikedViewModel
    @Inject
    constructor(
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
    ) : ViewModel() {
        private val _state = MutableStateFlow(LikedUiState())
        val state: StateFlow<LikedUiState> = _state.asStateFlow()

        init {
            loadMore()
        }

        /** Demande la page suivante ; sans effet pendant une demande ou après la dernière page. */
        fun loadMore() {
            val current = _state.value
            val offset = current.nextOffset ?: return
            if (current.loading) return
            _state.update { it.copy(loading = true, failed = false) }
            viewModelScope.launch {
                spotify.savedTracks(offset = offset).fold(
                    onSuccess = { page ->
                        _state.update {
                            it.copy(tracks = it.tracks + page.tracks, total = page.total, nextOffset = page.nextOffset, loading = false)
                        }
                    },
                    onFailure = { _state.update { it.copy(loading = false, failed = true) } },
                )
            }
        }

        /** Avec l'aléa, le départ est tiré dans toute la collection, pas dans les seules pages chargées. */
        fun playAll() {
            val current = _state.value
            if (current.tracks.isEmpty()) return
            val index = startIndex(current.tracks, player.nowPlaying.value, total = current.total)
            viewModelScope.launch { player.playLikedTracks(index) }
        }

        fun playTrack(track: Track) {
            viewModelScope.launch { player.play(track.id) }
        }
    }
