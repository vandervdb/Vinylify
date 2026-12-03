package org.vander.android.vinylify.feature.playlist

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
import org.vander.spotify.model.PlaylistDetail
import org.vander.spotify.model.PlaylistId
import org.vander.spotify.model.Track
import javax.inject.Inject

/** Détail d'une playlist. Même mécanique que `AlbumViewModel`. */
@HiltViewModel
class PlaylistViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
        logger: Logger,
    ) : ViewModel() {
        private val log = logger.withTag("PlaylistViewModel")

        private val playlistId = PlaylistId(checkNotNull(savedStateHandle[PlaylistRoute.ARG_ID]))

        private val _state = MutableStateFlow<DetailState<PlaylistDetail>>(DetailState.Loading)
        val state: StateFlow<DetailState<PlaylistDetail>> = _state.asStateFlow()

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
                        spotify.playlist(playlistId).logFailure(log) { "Playlist ${playlistId.value} failed to load" }.fold(
                            onSuccess = { DetailState.Loaded(it) },
                            onFailure = { DetailState.Failed },
                        )
                }
        }

        fun playPlaylist() {
            val detail = (state.value as? DetailState.Loaded)?.value ?: return
            val index = startIndex(detail.tracks, player.nowPlaying.value)
            viewModelScope.launch {
                player.playPlaylist(detail.playlist, index).logFailure(log) { "Play playlist ${playlistId.value} failed" }
            }
        }

        fun playTrack(track: Track) {
            viewModelScope.launch { player.play(track.id).logFailure(log) { "Play track ${track.id.value} failed" } }
        }
    }
