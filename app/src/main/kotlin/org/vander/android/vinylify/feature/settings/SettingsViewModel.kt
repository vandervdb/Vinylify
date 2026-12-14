package org.vander.android.vinylify.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.vander.android.vinylify.data.crate.CrateStore
import org.vander.android.vinylify.data.history.ListeningStats
import org.vander.android.vinylify.data.history.STATS_MONTH_MS
import org.vander.android.vinylify.data.history.STATS_WEEK_MS
import org.vander.android.vinylify.data.history.listeningStats
import org.vander.android.vinylify.data.history.PlayHistoryStore
import org.vander.android.vinylify.util.logFailure
import org.vander.android.vinylify.util.spotifyImageUrl
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.SpotifyPlayer
import org.vander.spotify.auth.SessionState
import org.vander.spotify.model.User
import javax.inject.Inject

/**
 * @property userName `null` tant que le profil n'est pas chargé.
 * @property isPremium `null` si l'offre est inconnue ; la mention « Premium » n'est alors pas affichée.
 * @property likedCount `null` tant que le total n'est pas connu : un « 0 » mentirait. Même chose pour [albumCount] et [followingCount].
 * @property weekStats écoutes des 7 derniers jours, `null` tant que l'historique n'est pas lu. Même chose pour [monthStats] (30 jours).
 */
data class SettingsUiState(
    val userName: String? = null,
    val avatarUrl: String? = null,
    val isPremium: Boolean? = null,
    val albumCount: Int? = null,
    val likedCount: Int? = null,
    val followingCount: Int? = null,
    val weekStats: ListeningStats? = null,
    val monthStats: ListeningStats? = null,
)

/**
 * Réglages, avec le profil en tête. La déconnexion met d'abord la lecture en pause, puis efface le jeton et les collections gardées, et ramène la session à `SignedOut` ; c'est `AppRoot`,
 * qui observe la session, qui renvoie ensuite vers l'écran de connexion — ce ViewModel ne navigue pas.
 */
@HiltViewModel
class SettingsViewModel
    @Inject
    constructor(
        private val spotify: SpotifyClient,
        private val player: SpotifyPlayer,
        private val crate: CrateStore,
        private val history: PlayHistoryStore,
        logger: Logger,
    ) : ViewModel() {
        private val log = logger.withTag("SettingsViewModel")

        private val user = MutableStateFlow<User?>(null)
        private val likedCount = MutableStateFlow<Int?>(null)
        private val collectionsLoaded = MutableStateFlow(false)

        private val profile =
            combine(user, likedCount, spotify.savedAlbums, spotify.followedArtists, collectionsLoaded) { user, liked, albums, artists, loaded ->
                SettingsUiState(
                    userName = user?.displayName ?: user?.id?.value,
                    avatarUrl = spotifyImageUrl(user?.avatar?.url),
                    isPremium = user?.product?.let { user.isPremium },
                    albumCount = albums.total.takeIf { loaded },
                    likedCount = liked,
                    followingCount = artists.total.takeIf { loaded },
                )
            }

        // Les statistiques sont calculées sur l'historique gardé sur l'appareil, et recalculées dès qu'il change.
        val state: StateFlow<SettingsUiState> =
            combine(profile, history.history) { profile, plays ->
                val now = System.currentTimeMillis()
                profile.copy(
                    weekStats = listeningStats(plays, sinceMs = now - STATS_WEEK_MS),
                    monthStats = listeningStats(plays, sinceMs = now - STATS_MONTH_MS),
                )
            }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

        init {
            viewModelScope.launch {
                spotify.session.first { it is SessionState.Authorized }
                // Demandés ici : ils ne sont chargés ailleurs que si la Bibliothèque a été ouverte.
                val collections =
                    listOf(
                        launch { spotify.refreshSavedAlbums() },
                        launch { spotify.refreshFollowedArtists() },
                    )
                launch {
                    collections.joinAll()
                    collectionsLoaded.value = true
                }
                launch {
                    likedCount.value = spotify.savedTracksTotal().logFailure(log) { "Liked tracks total failed to load" }.getOrNull()
                }
                user.value = spotify.currentUser().logFailure(log) { "Current user failed to load" }.getOrNull()
            }
        }

        fun signOut() {
            log.i { "Signing out" }
            viewModelScope.launch {
                // D'abord : la déconnexion fait quitter MainGraph, ce qui ferme la liaison App Remote
                // (`PlayerViewModel.onCleared`) et rendrait la pause impossible. Sans liaison ouverte elle
                // échoue sans conséquence, et le délai évite qu'elle retarde la déconnexion.
                withTimeoutOrNull(PAUSE_TIMEOUT_MS) { player.pause() }
                spotify.signOut()
                // Les collections et l'historique gardés sont ceux de ce compte : le suivant ne doit pas
                // les voir. Hors d'annulation : la déconnexion ramène à l'écran de connexion, ce qui détruit
                // ce ViewModel, et l'effacement ne doit pas s'arrêter à mi-chemin.
                withContext(NonCancellable) {
                    crate.clear()
                    history.clear()
                }
            }
        }

        private companion object {
            const val PAUSE_TIMEOUT_MS = 2_000L
        }
    }
