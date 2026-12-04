package org.vander.android.vinylify.feature.widget

import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import org.vander.spotify.SpotifyClient
import org.vander.spotify.android.NowPlaying
import org.vander.spotify.android.PlayerConnection
import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject
import javax.inject.Singleton

enum class WidgetAction { Refresh, TogglePlayPause, Next, Previous, ToggleSave }

/** Ce que le widget montre. */
sealed interface WidgetState {
    data class Playing(
        val nowPlaying: NowPlaying,
    ) : WidgetState

    /** Spotify est relié mais n'annonce aucun titre. */
    data object Idle : WidgetState

    /** Spotify ne répond pas. */
    data object Disconnected : WidgetState
}

/**
 * Un appui sur le widget, application ouverte ou non : ouvrir la liaison, agir, relire l'état,
 * puis rendre la liaison. Tout tient sous [TOTAL_TIMEOUT_MS], Android ne laissant qu'une dizaine
 * de secondes à un récepteur.
 */
@Singleton
class WidgetController
    @Inject
    constructor(
        private val player: SpotifyPlayer,
        private val link: PlayerLink,
        private val spotify: SpotifyClient,
    ) {
        /** Deux appuis rapprochés se suivent au lieu de se croiser. */
        private val mutex = Mutex()

        /** Vrai quand l'application tient la liaison : le widget recevra la suite sans être touché. */
        val followed: Boolean
            get() = link.held && player.connection.value is PlayerConnection.Connected

        suspend fun run(action: WidgetAction): WidgetState =
            mutex.withLock {
                link.retain()
                try {
                    withTimeoutOrNull(TOTAL_TIMEOUT_MS) { perform(action) } ?: WidgetState.Disconnected
                } finally {
                    link.release()
                }
            }

        /**
         * Met Spotify en pause si un titre joue, application fermée ou non : appelé quand l'utilisateur
         * retire l'application des applications récentes. Même liaison partagée que le widget.
         */
        suspend fun pauseIfPlaying() {
            mutex.withLock {
                link.retain()
                try {
                    withTimeoutOrNull(TOTAL_TIMEOUT_MS) {
                        if (player.connect().isFailure) return@withTimeoutOrNull
                        val playing = withTimeoutOrNull(STATE_TIMEOUT_MS) { player.nowPlaying.filterNotNull().first() }
                        if (playing != null && !playing.isPaused) player.pause()
                    }
                } finally {
                    link.release()
                }
            }
        }

        private suspend fun perform(action: WidgetAction): WidgetState {
            if (player.connect().isFailure) return WidgetState.Disconnected
            // Le premier état arrive juste après la connexion, par l'abonnement.
            val before =
                withTimeoutOrNull(STATE_TIMEOUT_MS) { player.nowPlaying.filterNotNull().first() }
                    ?: return WidgetState.Idle
            val result =
                when (action) {
                    WidgetAction.Refresh -> return WidgetState.Playing(before)
                    WidgetAction.ToggleSave -> {
                        toggleSave(before)
                        return WidgetState.Playing(before)
                    }
                    WidgetAction.TogglePlayPause -> if (before.isPaused) player.resume() else player.pause()
                    WidgetAction.Next -> player.skipNext()
                    WidgetAction.Previous -> player.skipPrevious()
                }
            if (result.isFailure) return WidgetState.Playing(before)
            val after =
                withTimeoutOrNull(STATE_TIMEOUT_MS) {
                    player.nowPlaying.filterNotNull().first { it.answers(action, before) }
                }
            return WidgetState.Playing(after ?: player.nowPlaying.value ?: before)
        }

        /** État « liké » inconnu : rien n'est écrit, comme dans le Lecteur. */
        private suspend fun toggleSave(playing: NowPlaying) {
            val track = playing.track ?: return
            val saved = spotify.isSaved(track).getOrNull() ?: return
            spotify.setSaved(track, !saved)
        }

        /** Cet état montre-t-il l'effet de [action] ? « Précédent » peut seulement redémarrer le titre. */
        private fun NowPlaying.answers(
            action: WidgetAction,
            before: NowPlaying,
        ): Boolean =
            when (action) {
                WidgetAction.Refresh, WidgetAction.ToggleSave -> true
                WidgetAction.TogglePlayPause -> isPaused != before.isPaused
                WidgetAction.Next -> track != before.track
                WidgetAction.Previous -> track != before.track || positionMs < before.positionMs
            }

        private companion object {
            const val TOTAL_TIMEOUT_MS = 8_000L
            const val STATE_TIMEOUT_MS = 2_000L
        }
    }
