package org.vander.android.vinylify.feature.artist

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
import org.vander.android.vinylify.util.logFailure
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.model.ArtistDetail
import org.vander.spotify.model.Track
import javax.inject.Inject

/** Détail d'un artiste (maquette écran 08). Même mécanique que `AlbumViewModel`. */
@HiltViewModel
class ArtistViewModel
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
        logger: Logger,
    ) : ViewModel() {
        private val log = logger.withTag("ArtistViewModel")

        private val artistId: String = checkNotNull(savedStateHandle[ArtistRoute.ARG_ID])

        private val _state = MutableStateFlow<DetailState<ArtistDetail>>(DetailState.Loading)
        val state: StateFlow<DetailState<ArtistDetail>> = _state.asStateFlow()

        /** `null` tant que l'état « suivi » n'est pas connu : le bouton n'est pas affiché. */
        private val _isFollowing = MutableStateFlow<Boolean?>(null)
        val isFollowing: StateFlow<Boolean?> = _isFollowing.asStateFlow()

        /** Vrai quand Spotify a refusé de modifier le suivi (droit manquant, réseau). */
        private val _followFailed = MutableStateFlow(false)
        val followFailed: StateFlow<Boolean> = _followFailed.asStateFlow()

        private var loadJob: Job? = null
        private var followJob: Job? = null

        init {
            load()
            viewModelScope.launch {
                _isFollowing.value =
                    spotify.isFollowingArtist(artistId).logFailure(log) { "Follow state of $artistId failed to load" }.getOrNull()
            }
        }

        fun toggleFollow() {
            // Un second appui pendant la requête partirait avec le même état de départ et annulerait le premier.
            if (followJob?.isActive == true) return
            val target = _isFollowing.value?.not() ?: return
            followJob =
                viewModelScope.launch {
                    _followFailed.value = false
                    spotify.setFollowingArtist(artistId, target).logFailure(log) { "Set following=$target on $artistId failed" }.fold(
                        onSuccess = {
                            _isFollowing.value = target
                            // Accueil, Bibliothèque et Réglages lisent `followedArtists` : on les met à jour.
                            spotify.refreshFollowedArtists()
                        },
                        onFailure = { _followFailed.value = true },
                    )
                }
        }

        fun load() {
            // Deux « Réessayer » rapprochés : la réponse de la première ne doit pas écraser celle de la seconde.
            loadJob?.cancel()
            _state.value = DetailState.Loading
            loadJob =
                viewModelScope.launch {
                    _state.value =
                        spotify.artist(artistId).logFailure(log) { "Artist $artistId failed to load" }.fold(
                            onSuccess = { DetailState.Loaded(it) },
                            onFailure = { DetailState.Failed },
                        )
                }
        }

        fun playArtist() {
            val detail = (state.value as? DetailState.Loaded)?.value ?: return
            viewModelScope.launch { player.playArtist(detail.artist).logFailure(log) { "Play artist $artistId failed" } }
        }

        fun playTrack(track: Track) {
            viewModelScope.launch { player.play(track.id).logFailure(log) { "Play track ${track.id.value} failed" } }
        }
    }
