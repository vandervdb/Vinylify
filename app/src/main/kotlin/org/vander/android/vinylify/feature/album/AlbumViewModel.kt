package org.vander.android.vinylify.feature.album

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.vander.android.vinylify.feature.DetailState
import org.vander.android.vinylify.feature.startIndex
import org.vander.android.vinylify.util.logFailure
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.model.AlbumDetail
import org.vander.spotify.model.Track
import javax.inject.Inject

/**
 * Détail d'un album (maquette écran 05). L'identifiant vient des arguments de la route, que
 * Navigation recopie dans le `SavedStateHandle` sous le nom de la propriété (`id`).
 */
@HiltViewModel
class AlbumViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
        logger: Logger,
    ) : ViewModel() {
        private val log = logger.withTag("AlbumViewModel")

        private val albumId: String = checkNotNull(savedStateHandle[AlbumRoute.ARG_ID])

        private val _state = MutableStateFlow<DetailState<AlbumDetail>>(DetailState.Loading)
        val state: StateFlow<DetailState<AlbumDetail>> = _state.asStateFlow()

        private var loadJob: Job? = null

        init {
            load()
        }

        fun load() {
            // Deux « Réessayer » rapprochés : la réponse de la première ne doit pas écraser celle de la seconde.
            loadJob?.cancel()
            _state.value = DetailState.Loading
            loadJob =
                viewModelScope.launch {
                    _state.value =
                        spotify.album(albumId).logFailure(log) { "Album $albumId failed to load" }.fold(
                            onSuccess = { DetailState.Loaded(it) },
                            onFailure = { DetailState.Failed },
                        )
                }
        }

        fun playAlbum() {
            val detail = (state.value as? DetailState.Loaded)?.value ?: return
            val index = startIndex(detail.tracks, player.nowPlaying.value)
            viewModelScope.launch { player.playAlbum(detail.album, index).logFailure(log) { "Play album $albumId failed" } }
        }

        fun playTrack(track: Track) {
            viewModelScope.launch { player.play(track.id).logFailure(log) { "Play track ${track.id.value} failed" } }
        }
    }
